package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.data.CommerceHelpers
import com.example.data.HrmsFormatters
import com.example.data.PurchaseCategory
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
import kotlin.math.roundToLong

private const val PB_TAG = "PurchaseBillAiExtractor"
private const val PB_PRIMARY_TIMEOUT_MS = 25_000L
private const val PB_FALLBACK_TIMEOUT_MS = 35_000L
private const val PB_MAX_BITMAP_DIM = 1800

private val PB_TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val PB_NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val PB_TRANSIENT_PHRASES = listOf(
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

data class ExtractedPurchaseBill(
    val isValidBill: Boolean,
    val billNumber: String,
    val vendorName: String,
    val vendorGstin: String,
    val billDate: String,
    val dueDate: String,
    val itemSummary: String,
    val hsnCode: String,
    val taxableCents: Long,
    val cgstCents: Long,
    val sgstCents: Long,
    val igstCents: Long,
    val totalCents: Long,
    val category: PurchaseCategory,
    val itcEligible: Boolean,
    val notes: String,
    val summaryMessage: String
)

class PurchaseBillAiExtractor {

    private val schema: Schema = Schema.obj(
        properties = mapOf(
            "isValidBill" to Schema.boolean("True if this image or PDF is a supplier invoice, purchase bill, tax invoice, or expense receipt."),
            "billNumber" to Schema.string("Supplier invoice or receipt number (e.g., INV/26-27/104). Empty if unreadable."),
            "vendorName" to Schema.string("Supplier / vendor business name."),
            "vendorGstin" to Schema.string("15-character Indian GSTIN of the supplier if visible, uppercase, else empty string."),
            "billDate" to Schema.string("Bill date normalized to YYYY-MM-DD, else empty string."),
            "dueDate" to Schema.string("Payment due date normalized to YYYY-MM-DD if stated, else empty string."),
            "itemSummary" to Schema.string("Concise summary of purchased goods or expense items (max 220 chars)."),
            "hsnCode" to Schema.string("Primary HSN or SAC code if shown, else empty string."),
            "taxableRupees" to Schema.double("Taxable subtotal amount before GST in INR (e.g. 12500.00). 0 if unknown."),
            "cgstRupees" to Schema.double("CGST tax amount in INR. 0 if inter-state or no CGST."),
            "sgstRupees" to Schema.double("SGST/UTGST tax amount in INR. 0 if inter-state or no SGST."),
            "igstRupees" to Schema.double("IGST tax amount in INR. 0 if intra-state or no IGST."),
            "totalRupees" to Schema.double("Grand total bill amount in INR including taxes."),
            "category" to Schema.enumeration(
                listOf("INVENTORY_PURCHASE", "RAW_MATERIAL", "DIRECT_EXPENSE", "INDIRECT_EXPENSE", "ASSET"),
                "Best matching accounting category for this supplier bill or receipt."
            ),
            "itcEligible" to Schema.boolean("True if supplier GSTIN and GST tax are present and eligible for Input Tax Credit."),
            "notes" to Schema.string("Any key payment terms, PO number, or transport details (max 250 chars)."),
            "summaryMessage" to Schema.string("One-sentence summary of what was extracted for user review.")
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { buildModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    suspend fun extractFromUri(context: Context, uri: Uri): Result<ExtractedPurchaseBill> =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeDocumentToBitmap(context, uri)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Could not open the selected image or PDF. Try a clearer photo or standard PDF.")
                    )

                val prompt = """
                    You are an expert Indian GST accountant and OCR specialist.
                    Inspect this supplier tax invoice, purchase bill, or expense receipt carefully.
                    Extract exact vendor details, 15-character GSTIN (if visible), bill number, dates (YYYY-MM-DD),
                    HSN/SAC code, taxable value, CGST, SGST, IGST, and Grand Total in INR.
                    Ensure totalRupees matches taxableRupees + cgstRupees + sgstRupees + igstRupees as closely as possible.
                    If GST is not charged (unregistered vendor or plain receipt), set CGST/SGST/IGST to 0 and taxableRupees = totalRupees, itcEligible = false.
                    Return ONLY JSON matching the schema.
                """.trimIndent()

                val rawJson = executeWithFailover(prompt, bitmap)
                val parsed = parseExtractedBill(rawJson)
                Result.success(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(PB_TAG, "Purchase bill extraction failed", e)
                Result.failure(e)
            }
        }

    private suspend fun executeWithFailover(prompt: String, bitmap: Bitmap): String {
        val primaryResult = runCatching {
            withTimeout(PB_PRIMARY_TIMEOUT_MS) {
                streamJson(primaryModel, prompt, bitmap)
            }
        }
        primaryResult.getOrNull()?.let { return it }

        val firstErr = primaryResult.exceptionOrNull()
        if (firstErr is CancellationException && firstErr !is TimeoutCancellationException) {
            throw firstErr
        }
        if (firstErr != null && !isRetryable(firstErr)) {
            throw firstErr
        }
        Log.w(PB_TAG, "Primary model failed (${firstErr?.message}), falling back to gemini-3.5-flash-lite")

        return withTimeout(PB_FALLBACK_TIMEOUT_MS) {
            streamJson(fallbackModel, prompt, bitmap)
        }
    }

    private suspend fun streamJson(model: GenerativeModel, prompt: String, bitmap: Bitmap): String {
        val input = content {
            image(bitmap)
            text(prompt)
        }
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.let { sb.append(it) }
        }
        val text = sb.toString().trim()
        require(text.isNotBlank()) { "AI returned an empty response for this bill." }
        return text
    }

    private fun isRetryable(t: Throwable): Boolean {
        if (t is TimeoutCancellationException || t is RequestTimeoutException || t is QuotaExceededException || t is ServerException) {
            return true
        }
        val msg = (t.message ?: "").lowercase()
        if (PB_NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
        if (PB_TRANSIENT_HTTP.containsMatchIn(msg)) return true
        return PB_TRANSIENT_PHRASES.any { msg.contains(it) }
    }

    private fun parseExtractedBill(raw: String): ExtractedPurchaseBill {
        val clean = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val json = JSONObject(clean)
        val isValid = json.optBoolean("isValidBill", true)
        val billNumber = json.optString("billNumber", "").trim().ifBlank { "BILL-${System.currentTimeMillis() % 10000}" }.take(40)
        val vendorName = json.optString("vendorName", "").trim().ifBlank { "Unknown Supplier" }.take(100)
        val vendorGstin = json.optString("vendorGstin", "").trim().uppercase().take(20)
        val today = HrmsFormatters.todayDateKey()
        val billDate = json.optString("billDate", "").trim().takeIf { it.length in 8..20 } ?: today
        val dueDate = json.optString("dueDate", "").trim().takeIf { it.length in 8..20 } ?: CommerceHelpers.dateOffsetDays(15)
        val itemSummary = json.optString("itemSummary", "").trim().ifBlank { "Supplier purchase items" }.take(300)
        val hsnCode = json.optString("hsnCode", "").trim().take(16)

        val cgstCents = (json.optDouble("cgstRupees", 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val sgstCents = (json.optDouble("sgstRupees", 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val igstCents = (json.optDouble("igstRupees", 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val taxSum = cgstCents + sgstCents + igstCents
        val rawTaxable = (json.optDouble("taxableRupees", 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val rawTotal = (json.optDouble("totalRupees", 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()

        val taxableCents = when {
            rawTaxable > 0L -> rawTaxable
            rawTotal > taxSum -> rawTotal - taxSum
            else -> rawTotal
        }
        val totalCents = (taxableCents + taxSum).coerceAtLeast(100L)

        val category = PurchaseCategory.fromRaw(json.optString("category", PurchaseCategory.INVENTORY_PURCHASE.name))
        val itcEligible = json.optBoolean("itcEligible", vendorGstin.length == 15 && taxSum > 0L)
        val notes = json.optString("notes", "").trim().take(400)
        val summary = json.optString("summaryMessage", "").trim()
            .ifBlank { "Extracted bill $billNumber from $vendorName for ${HrmsFormatters.formatCurrencyCents(totalCents)}." }

        return ExtractedPurchaseBill(
            isValidBill = isValid,
            billNumber = billNumber,
            vendorName = vendorName,
            vendorGstin = vendorGstin,
            billDate = billDate,
            dueDate = dueDate,
            itemSummary = itemSummary,
            hsnCode = hsnCode,
            taxableCents = taxableCents,
            cgstCents = cgstCents,
            sgstCents = sgstCents,
            igstCents = igstCents,
            totalCents = totalCents,
            category = category,
            itcEligible = itcEligible,
            notes = notes,
            summaryMessage = summary
        )
    }

    private fun decodeDocumentToBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase() ?: ""
        val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

        return if (isPdf) {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val scale = minOf(
                            PB_MAX_BITMAP_DIM.toFloat() / max(1, page.width),
                            PB_MAX_BITMAP_DIM.toFloat() / max(1, page.height),
                            2.2f
                        ).coerceAtLeast(1.0f)
                        val w = (page.width * scale).roundToInt().coerceIn(300, PB_MAX_BITMAP_DIM)
                        val h = (page.height * scale).roundToInt().coerceIn(300, PB_MAX_BITMAP_DIM)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > PB_MAX_BITMAP_DIM) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    }
}
