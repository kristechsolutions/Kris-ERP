package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.data.HrmsFormatters
import com.example.data.LedgerGroupType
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

private const val TAG = "CashBookAiExtractor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_BITMAP_DIMENSION = 1800
private const val MAX_PDF_PAGES = 4

private val CB_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val CB_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val CB_TRANSIENT_PHRASES = listOf(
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

enum class CashBookSide(val label: String, val sideHint: String) {
    RECEIPT("Receipt", "Left Hand • Dr Cash"),
    PAYMENT("Payment", "Right Hand • Cr Cash");

    companion object {
        fun fromString(raw: String): CashBookSide =
            if (raw.trim().equals("PAYMENT", ignoreCase = true)) PAYMENT else RECEIPT
    }
}

enum class ExtractionConfidence(val label: String) {
    HIGH("High"),
    MEDIUM("Check"),
    LOW("Verify");

    companion object {
        fun fromString(raw: String): ExtractionConfidence = when (raw.trim().uppercase()) {
            "HIGH" -> HIGH
            "LOW" -> LOW
            else -> MEDIUM
        }
    }
}

data class ExtractedCashBookEntry(
    val side: CashBookSide,
    val entryDate: String,
    val ledgerName: String,
    val suggestedLedgerGroup: LedgerGroupType,
    val amountCents: Long,
    val referenceNo: String,
    val narration: String,
    val confidence: ExtractionConfidence
)

data class ExtractedCashBookResult(
    val isValidCashBook: Boolean,
    val bookTitle: String,
    val openingBalanceCents: Long?,
    val closingBalanceCents: Long?,
    val summaryMessage: String,
    val entries: List<ExtractedCashBookEntry>
)

class CashBookAiExtractor {

    private val ledgerGroupNames = LedgerGroupType.entries.map { it.name }

    private val entrySchema: Schema = Schema.obj(
        properties = mapOf(
            "side" to Schema.enumeration(
                values = listOf("RECEIPT", "PAYMENT"),
                description = "RECEIPT for entries on the LEFT-HAND side of the cash book (money received / 'To ...'); PAYMENT for entries on the RIGHT-HAND side (money paid / 'By ...')."
            ),
            "entryDate" to Schema.string(
                description = "Transaction date in YYYY-MM-DD format. If only day/month is shown, use page header year or current year."
            ),
            "ledgerName" to Schema.string(
                description = "Clean counterparty or account ledger name (e.g. 'Sharma Traders', 'Office Rent', 'Cash Sales', 'Staff Salary'). Strip leading 'To ', 'By ', 'Paid to ', 'Recd from ' prefixes."
            ),
            "suggestedLedgerGroup" to Schema.enumeration(
                values = ledgerGroupNames,
                description = "Best Indian accounting ledger group if this ledger needs to be auto-created."
            ),
            "amountRupees" to Schema.double(
                description = "Transaction amount in Indian Rupees (positive number, e.g. 12500.50)."
            ),
            "referenceNo" to Schema.string(
                description = "Voucher number, receipt number, folio/L.F., bill or cheque reference if visible; else empty."
            ),
            "narration" to Schema.string(
                description = "Concise accounting narration describing the cash receipt or payment."
            ),
            "confidence" to Schema.enumeration(
                values = listOf("HIGH", "MEDIUM", "LOW"),
                description = "Legibility and parsing confidence for this row."
            )
        ),
        optionalProperties = listOf("referenceNo", "narration", "confidence")
    )

    private val cashBookSchema: Schema = Schema.obj(
        properties = mapOf(
            "isValidCashBook" to Schema.boolean(
                description = "True if the image/document/text contains cash book, day book, or receipt/payment ledger entries."
            ),
            "bookTitle" to Schema.string(
                description = "Short descriptive title for this cash book page (e.g. 'Cash Book - Dec 2026')."
            ),
            "openingBalanceRupees" to Schema.double(
                description = "Opening cash balance ('To Balance b/d' or 'Opening Balance') if shown, else -1.",
                nullable = true
            ),
            "closingBalanceRupees" to Schema.double(
                description = "Closing cash balance ('By Balance c/d' or 'Closing Balance') if shown, else -1.",
                nullable = true
            ),
            "summaryMessage" to Schema.string(
                description = "1-sentence summary of what was read from the left (receipt) and right (payment) sides, or why it was unreadable."
            ),
            "entries" to Schema.array(
                items = entrySchema,
                description = "Every individual receipt (left-hand) and payment (right-hand) transaction row. Exclude opening/closing balance lines and column totals."
            )
        ),
        optionalProperties = listOf("openingBalanceRupees", "closingBalanceRupees", "bookTitle")
    )

    private val systemPrompt = content {
        text(
            """
            You are a senior Indian Chartered Accountant and double-entry Cash Book OCR specialist.
            The user has a traditional two-sided Cash Book:
            - LEFT-HAND SIDE = RECEIPTS (cash inflows, often prefixed with 'To ...', Debit side of Cash Book). Set side = "RECEIPT".
            - RIGHT-HAND SIDE = PAYMENTS (cash outflows, often prefixed with 'By ...', Credit side of Cash Book). Set side = "PAYMENT".

            Strict extraction rules:
            1. Read EVERY individual transaction row on BOTH the left-hand (Receipt) side and the right-hand (Payment) side.
            2. NEVER include "Balance b/d", "Opening Balance", "Balance c/d", "Closing Balance", "Total", "Sub Total", or "Grand Total" rows in `entries`. Record Opening / Closing balances only in `openingBalanceRupees` / `closingBalanceRupees`.
            3. Clean `ledgerName` into a proper ledger title: remove accounting prefixes like "To ", "By ", "Recd from ", "Received from ", "Paid to ", "Cash paid for ".
            4. If an existing ledger name from the workspace matches the row (even with slight spelling/abbreviation differences), reuse that exact existing ledger name so duplicate ledgers are avoided.
            5. Classify `suggestedLedgerGroup` accurately for Indian accounting:
               - Customer receipts -> SUNDRY_DEBTORS
               - Cash sales -> SALES_ACCOUNT
               - Capital introduced / Owner drawings -> CAPITAL_ACCOUNT
               - Supplier payments -> SUNDRY_CREDITORS
               - Cash purchases -> PURCHASE_ACCOUNT
               - Bank deposit / withdrawal -> BANK_ACCOUNT
               - Freight, wages, labour, loading, carriage -> DIRECT_EXPENSES
               - Rent, electricity, tea/refreshment, salary, printing, stationery, telephone, petrol, repairs, misc office expenses -> INDIRECT_EXPENSES
               - GST, TDS, income tax, professional tax -> DUTIES_TAXES
            6. Parse Indian number formatting accurately (e.g., 1,25,000/- means 125000.0). Ignore "/-" or "Rs." or "₹" symbols.
            7. If a handwritten entry is partially unclear, still include it with your best reading and set confidence = "LOW" or "MEDIUM" so the user can edit it on the review page.
            8. Never fabricate entries that are not present in the document or text.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = cashBookSchema
        // Up to 8192 for multi-row structured lists (shared with thinking tokens).
        maxOutputTokens = 8192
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
            if ("app check" in msg || CB_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return CB_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                CB_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary cash book extractor timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary cash book extractor hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun loadCashBookBitmaps(context: Context, uri: Uri): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val isPdf = mimeType.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")
            if (isPdf) {
                renderPdfPages(context, uri)
            } else {
                listOf(decodeScaledImage(context, uri))
            }
        }

    suspend fun extractFromBitmaps(
        bitmaps: List<Bitmap>,
        existingLedgerNames: List<String>
    ): ExtractedCashBookResult {
        require(bitmaps.isNotEmpty()) { "No readable cash book pages were found." }
        val today = HrmsFormatters.todayDateKey()
        val existingHint = if (existingLedgerNames.isEmpty()) {
            "None created yet."
        } else {
            existingLedgerNames.take(60).joinToString(", ")
        }

        val multimodalPrompt = content {
            bitmaps.take(MAX_PDF_PAGES).forEach { page ->
                image(page)
            }
            text(
                """
                Today's date is $today.
                Existing ledgers in the user's books: $existingHint

                Analyze this two-sided Cash Book (LEFT-HAND = Receipts, RIGHT-HAND = Payments).
                Extract every receipt entry and every payment entry into the JSON schema, reusing matching existing ledger names where appropriate and suggesting the right LedgerGroupType for any new ledger.
                """.trimIndent()
            )
        }

        val rawJson = streamResponse(multimodalPrompt)
        return parseCashBookJson(rawJson, today)
    }

    suspend fun extractFromText(
        rawCashBookText: String,
        existingLedgerNames: List<String>
    ): ExtractedCashBookResult {
        val cleaned = rawCashBookText.trim()
        require(cleaned.length >= 4) { "Please paste or type at least one cash book entry." }
        val today = HrmsFormatters.todayDateKey()
        val existingHint = if (existingLedgerNames.isEmpty()) {
            "None created yet."
        } else {
            existingLedgerNames.take(60).joinToString(", ")
        }

        val prompt = content {
            text(
                """
                Today's date is $today.
                Existing ledgers in the user's books: $existingHint

                Parse the following Cash Book notes/register text (remember: Left-hand / 'To' / received = RECEIPT; Right-hand / 'By' / paid = PAYMENT):

                $cleaned
                """.trimIndent()
            )
        }

        val rawJson = streamResponse(prompt)
        return parseCashBookJson(rawJson, today)
    }

    private suspend fun streamResponse(prompt: com.google.firebase.ai.type.Content): String {
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response while reading the Cash Book.")
        }
        return rawJson
    }

    private fun parseCashBookJson(jsonString: String, fallbackDate: String): ExtractedCashBookResult {
        val obj = JSONObject(jsonString)
        val isValid = obj.optBoolean("isValidCashBook", false)
        val bookTitle = obj.optString("bookTitle", "").trim().ifBlank { "Cash Book Import" }
        val openingRupees = if (obj.isNull("openingBalanceRupees")) null else obj.optDouble("openingBalanceRupees", -1.0)
        val closingRupees = if (obj.isNull("closingBalanceRupees")) null else obj.optDouble("closingBalanceRupees", -1.0)
        val summary = obj.optString("summaryMessage", "").trim()

        val entriesArray = obj.optJSONArray("entries")
        val parsedEntries = buildList {
            if (entriesArray != null) {
                for (i in 0 until entriesArray.length()) {
                    val item = entriesArray.optJSONObject(i) ?: continue
                    val rawLedger = cleanLedgerName(item.optString("ledgerName", ""))
                    val amountRupees = item.optDouble("amountRupees", 0.0)
                    val amountCents = (amountRupees * 100.0).roundToLong()
                    if (rawLedger.length < 2 || amountCents <= 0L) continue

                    val side = CashBookSide.fromString(item.optString("side", "RECEIPT"))
                    val rawDate = item.optString("entryDate", "").trim().ifBlank { fallbackDate }.take(20)
                    val group = LedgerGroupType.fromString(item.optString("suggestedLedgerGroup", ""))
                    val refNo = item.optString("referenceNo", "").trim().take(60)
                    val narration = item.optString("narration", "").trim().take(400)
                    val confidence = ExtractionConfidence.fromString(item.optString("confidence", "MEDIUM"))

                    add(
                        ExtractedCashBookEntry(
                            side = side,
                            entryDate = rawDate,
                            ledgerName = rawLedger,
                            suggestedLedgerGroup = group,
                            amountCents = amountCents.coerceIn(1L, 100_000_000_000L),
                            referenceNo = refNo,
                            narration = narration.ifBlank {
                                if (side == CashBookSide.RECEIPT) "Cash received from $rawLedger" else "Cash paid to $rawLedger"
                            },
                            confidence = confidence
                        )
                    )
                }
            }
        }

        return ExtractedCashBookResult(
            isValidCashBook = isValid || parsedEntries.isNotEmpty(),
            bookTitle = bookTitle,
            openingBalanceCents = openingRupees?.takeIf { it >= 0.0 }?.let { (it * 100.0).roundToLong() },
            closingBalanceCents = closingRupees?.takeIf { it >= 0.0 }?.let { (it * 100.0).roundToLong() },
            summaryMessage = summary,
            entries = parsedEntries
        )
    }

    private fun cleanLedgerName(raw: String): String {
        var name = raw.trim()
        val prefixes = listOf("To ", "By ", "to ", "by ", "TO ", "BY ")
        prefixes.forEach { prefix ->
            if (name.startsWith(prefix) && name.length > prefix.length + 1) {
                name = name.removePrefix(prefix).trim()
            }
        }
        return name.take(100)
    }

    private fun renderPdfPages(context: Context, uri: Uri): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open the selected PDF file.")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageCount = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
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
        } ?: throw IllegalStateException("Failed to decode the cash book image.")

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
