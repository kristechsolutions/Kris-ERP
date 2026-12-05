package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "GstCertAiExtractor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_BITMAP_DIMENSION = 1800

private val GST_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val GST_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val GST_TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ExtractedGstCertificate(
    val isValidGstCertificate: Boolean,
    val gstin: String,
    val tradeName: String,
    val legalName: String,
    val constitutionOfBusiness: String,
    val registrationType: String,
    val stateName: String,
    val stateCode: String,
    val principalAddress: String,
    val registrationDate: String,
    val contactPhone: String,
    val summaryMessage: String
) {
    fun preferredLedgerName(): String =
        tradeName.trim().ifBlank { legalName.trim() }.take(100)

    fun formattedLedgerNotes(): String {
        val parts = buildList {
            if (legalName.isNotBlank() && !legalName.equals(tradeName, ignoreCase = true)) {
                add("Legal: ${legalName.trim()}")
            }
            if (registrationType.isNotBlank()) add("Type: ${registrationType.trim()}")
            if (constitutionOfBusiness.isNotBlank()) add("Entity: ${constitutionOfBusiness.trim()}")
            if (stateName.isNotBlank()) {
                val codePart = if (stateCode.isNotBlank()) " ($stateCode)" else ""
                add("State: ${stateName.trim()}$codePart")
            }
            if (registrationDate.isNotBlank()) add("Reg: ${registrationDate.trim()}")
            if (principalAddress.isNotBlank()) add("Addr: ${principalAddress.trim()}")
        }
        return parts.joinToString(" | ").take(400)
    }
}

class GstCertificateAiExtractor {

    private val gstSchema: Schema = Schema.obj(
        properties = mapOf(
            "isValidGstCertificate" to Schema.boolean(
                description = "True if the uploaded document is an Indian GST Registration Certificate (Form GST REG-06) or contains clear GSTIN business registration details."
            ),
            "gstin" to Schema.string(
                description = "15-character uppercase Indian GSTIN (e.g. 29ABCDE1234F1Z5). Empty if not visible."
            ),
            "tradeName" to Schema.string(
                description = "Trade Name, if any, printed on the GST certificate."
            ),
            "legalName" to Schema.string(
                description = "Legal Name of Business printed on the GST certificate."
            ),
            "constitutionOfBusiness" to Schema.string(
                description = "Constitution of Business (e.g. Proprietorship, Partnership, Private Limited Company, LLP)."
            ),
            "registrationType" to Schema.string(
                description = "Type of Registration (e.g. Regular, Composition, Casual Taxable Person, SEZ)."
            ),
            "stateName" to Schema.string(
                description = "Indian State or Union Territory name from address or GSTIN state code."
            ),
            "stateCode" to Schema.string(
                description = "2-digit GST State Code (first 2 digits of GSTIN, e.g. 27, 29, 07)."
            ),
            "principalAddress" to Schema.string(
                description = "Concise Principal Place of Business address (single line)."
            ),
            "registrationDate" to Schema.string(
                description = "Date of Validity / Registration date from the certificate."
            ),
            "contactPhone" to Schema.string(
                description = "Phone number if printed on the document, otherwise empty."
            ),
            "summaryMessage" to Schema.string(
                description = "Brief 1-sentence confirmation or explanation if unreadable."
            )
        ),
        optionalProperties = listOf(
            "tradeName",
            "constitutionOfBusiness",
            "registrationType",
            "stateName",
            "stateCode",
            "principalAddress",
            "registrationDate",
            "contactPhone"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert Indian GST document parser specializing in Form GST REG-06 (Certificate of Registration).
            Extract every visible party detail accurately from the provided certificate image(s).
            Rules:
            - Normalize GSTIN to uppercase with no spaces (15 alphanumeric characters).
            - Derive 2-digit stateCode from the first 2 digits of GSTIN if not explicitly printed.
            - Keep principalAddress clean on one line without line breaks.
            - If Trade Name is blank or marked 'N/A', leave tradeName empty and put the business name in legalName.
            - Never invent fake GSTINs or addresses. If the image is not a GST certificate or is completely unreadable, set isValidGstCertificate = false and explain in summaryMessage.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = gstSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (never MINIMAL).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || GST_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return GST_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                GST_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary GST extractor timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary GST extractor hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Loads up to 2 rendered pages of a PDF or a single scaled Bitmap from an image Uri.
     * Uses Android's built-in PdfRenderer and BitmapFactory with zero storage permissions.
     */
    suspend fun loadCertificateBitmaps(context: Context, uri: Uri): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val isPdf = mimeType.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

            if (isPdf) {
                renderPdfPages(context, uri)
            } else {
                listOf(decodeScaledImage(context, uri))
            }
        }

    suspend fun extractFromBitmaps(bitmaps: List<Bitmap>): ExtractedGstCertificate {
        require(bitmaps.isNotEmpty()) { "No readable certificate pages were found." }

        val multimodalPrompt = content {
            bitmaps.take(2).forEach { page ->
                image(page)
            }
            text(
                "Extract all Indian GST Registration Certificate details (GSTIN, Legal Name, Trade Name, Constitution, Registration Type, State, Address, and Registration Date) into the structured JSON schema."
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response while reading the GST certificate.")
        }

        return parseGstJson(rawJson)
    }

    private fun parseGstJson(jsonString: String): ExtractedGstCertificate {
        val obj = JSONObject(jsonString)
        val rawGstin = obj.optString("gstin", "").replace(" ", "").uppercase().take(20)
        val rawTrade = obj.optString("tradeName", "").trim().let {
            if (it.equals("N/A", ignoreCase = true) || it.equals("NA", ignoreCase = true)) "" else it
        }
        val rawLegal = obj.optString("legalName", "").trim()
        val rawStateCode = obj.optString("stateCode", "").trim().ifBlank {
            if (rawGstin.length >= 2 && rawGstin.substring(0, 2).all { it.isDigit() }) {
                rawGstin.substring(0, 2)
            } else {
                ""
            }
        }

        return ExtractedGstCertificate(
            isValidGstCertificate = obj.optBoolean("isValidGstCertificate", false),
            gstin = rawGstin,
            tradeName = rawTrade,
            legalName = rawLegal,
            constitutionOfBusiness = obj.optString("constitutionOfBusiness", "").trim(),
            registrationType = obj.optString("registrationType", "").trim(),
            stateName = obj.optString("stateName", "").trim(),
            stateCode = rawStateCode,
            principalAddress = obj.optString("principalAddress", "").replace("\n", ", ").trim(),
            registrationDate = obj.optString("registrationDate", "").trim(),
            contactPhone = obj.optString("contactPhone", "").trim().take(30),
            summaryMessage = obj.optString("summaryMessage", "").trim()
        )
    }

    private fun renderPdfPages(context: Context, uri: Uri): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open the selected PDF file.")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageCount = renderer.pageCount.coerceAtMost(2)
                require(pageCount > 0) { "The selected PDF has no pages." }
                (0 until pageCount).map { pageIndex ->
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (MAX_BITMAP_DIMENSION.toFloat() / max(page.width, page.height).toFloat())
                            .coerceIn(1f, 2.5f)
                        val width = (page.width * scale).roundToInt().coerceAtMost(MAX_BITMAP_DIMENSION)
                        val height = (page.height * scale).roundToInt().coerceAtMost(MAX_BITMAP_DIMENSION)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }
    }

    private fun decodeScaledImage(context: Context, uri: Uri): Bitmap {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: throw IllegalStateException("Unable to open the selected image.")

        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        require(rawW > 0 && rawH > 0) { "Selected file is not a valid image." }

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > MAX_BITMAP_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalStateException("Failed to decode the certificate image.")

        val maxSide = max(decoded.width, decoded.height)
        return if (maxSide > MAX_BITMAP_DIMENSION) {
            val ratio = MAX_BITMAP_DIMENSION.toFloat() / maxSide.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }
}
