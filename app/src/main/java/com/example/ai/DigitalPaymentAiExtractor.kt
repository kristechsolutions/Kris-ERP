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
import com.example.data.Invoice
import com.example.data.LedgerGroupType
import com.example.data.PaymentDirection
import com.example.data.PaymentMappingRule
import com.example.data.PaymentMode
import com.example.data.VoucherType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "DigitalPayAiExtractor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_BITMAP_DIMENSION = 1800
private const val MAX_STATEMENT_PAGES = 6

private val DP_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val DP_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val DP_TRANSIENT_PHRASES = listOf(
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

data class ExtractedDigitalTransaction(
    val direction: PaymentDirection,
    val paymentMode: PaymentMode,
    val transactionDate: String,
    val amountCents: Long,
    val counterpartyName: String,
    val upiId: String,
    val utrOrRefNo: String,
    val bankDescription: String,
    val suggestedLedgerName: String,
    val suggestedLedgerGroup: LedgerGroupType,
    val suggestedVoucherType: VoucherType,
    val confidence: ExtractionConfidence,
    val aiReasoning: String
)

data class ExtractedStatementResult(
    val isValidPaymentDoc: Boolean,
    val documentTitle: String,
    val bankOrAppName: String,
    val summaryMessage: String,
    val transactions: List<ExtractedDigitalTransaction>
)

class DigitalPaymentAiExtractor {

    private val ledgerGroupNames = LedgerGroupType.entries.map { it.name }

    private val txSchema: Schema = Schema.obj(
        properties = mapOf(
            "direction" to Schema.enumeration(
                values = listOf("CREDIT", "DEBIT"),
                description = "CREDIT if money was RECEIVED/deposited into our account; DEBIT if money was PAID/withdrawn from our account."
            ),
            "paymentMode" to Schema.enumeration(
                values = listOf("UPI", "NEFT", "IMPS", "RTGS", "CARD", "CHEQUE", "BANK_TRANSFER"),
                description = "Digital payment rail used for this transaction."
            ),
            "transactionDate" to Schema.string(
                description = "Transaction date in YYYY-MM-DD format."
            ),
            "amountRupees" to Schema.double(
                description = "Transaction amount in Indian Rupees (positive number)."
            ),
            "counterpartyName" to Schema.string(
                description = "Clean payer, payee, or merchant name parsed from UPI/bank description."
            ),
            "upiId" to Schema.string(
                description = "UPI VPA handle if visible (e.g. 'sharmatraders@okicici', 'merchant@ybl'), else empty."
            ),
            "utrOrRefNo" to Schema.string(
                description = "12-digit UPI Ref / UTR / IMPS / NEFT / Cheque reference number if visible, else empty."
            ),
            "bankDescription" to Schema.string(
                description = "Original bank statement particulars / UPI note / remark."
            ),
            "suggestedLedgerName" to Schema.string(
                description = "Best matching existing ledger or learned-rule ledger name; otherwise clean new ledger name."
            ),
            "suggestedLedgerGroup" to Schema.enumeration(
                values = ledgerGroupNames,
                description = "Best Indian accounting LedgerGroupType for the suggested ledger."
            ),
            "suggestedVoucherType" to Schema.enumeration(
                values = listOf("RECEIPT", "PAYMENT", "CONTRA"),
                description = "RECEIPT for CREDIT, PAYMENT for DEBIT, or CONTRA for own-bank/cash transfers."
            ),
            "confidence" to Schema.enumeration(
                values = listOf("HIGH", "MEDIUM", "LOW"),
                description = "Confidence in parsing and ledger suggestion."
            ),
            "aiReasoning" to Schema.string(
                description = "Brief 1-line explanation of why this ledger was suggested."
            )
        ),
        optionalProperties = listOf("upiId", "utrOrRefNo", "bankDescription", "confidence", "aiReasoning")
    )

    private val statementSchema: Schema = Schema.obj(
        properties = mapOf(
            "isValidPaymentDoc" to Schema.boolean(
                description = "True if the upload is a UPI screenshot (GPay/PhonePe/Paytm/BHIM), bank transfer receipt, bank SMS, or bank statement."
            ),
            "documentTitle" to Schema.string(
                description = "Short title describing the uploaded document (e.g. 'HDFC Statement - Dec 2026' or 'PhonePe UPI Receipt')."
            ),
            "bankOrAppName" to Schema.string(
                description = "Detected app or bank name (e.g. Google Pay, PhonePe, Paytm, HDFC Bank, SBI, ICICI, Axis Bank)."
            ),
            "summaryMessage" to Schema.string(
                description = "1-sentence summary of extracted digital transactions or why the image was unreadable."
            ),
            "transactions" to Schema.array(
                items = txSchema,
                description = "Every individual credit/debit payment row extracted. Skip opening/closing balance summary lines."
            )
        ),
        optionalProperties = listOf("documentTitle", "bankOrAppName")
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert Indian Digital Payments & Bank Statement Reconciliation Assistant (Tally / GST accounting).
            You analyze:
            - UPI screenshots (Google Pay, PhonePe, Paytm, BHIM, WhatsApp Pay, Cred, Amazon Pay)
            - Bank transfer receipts (NEFT, IMPS, RTGS)
            - Multi-page Indian Bank Statements (HDFC, SBI, ICICI, Axis, Kotak, Yes Bank, IndusInd, etc.)
            - Bank SMS / transaction alerts

            Rules:
            1. Extract EVERY transaction row accurately. Skip opening balance, closing balance, and summary total lines.
            2. Determine `direction` accurately:
               - "Paid to", "Debited", "Withdrawal", "Dr" column -> DEBIT (suggestedVoucherType = "PAYMENT")
               - "Received from", "Credited", "Deposit", "Cr" column -> CREDIT (suggestedVoucherType = "RECEIPT")
               - Transfers between user's own bank accounts or ATM cash withdrawal/deposit -> CONTRA
            3. Parse Indian bank narration strings carefully (e.g. "UPI/CR/431228990112/SHARMA TRADERS/ICIC/sharma@okicici" -> counterpartyName="Sharma Traders", upiId="sharma@okicici", utrOrRefNo="431228990112", paymentMode="UPI", direction="CREDIT").
            4. PRIORITIZE LEARNED MAPPING RULES provided in the prompt! If a transaction matches a learned pattern/UPI ID, use that exact `targetLedgerName`, `targetLedgerGroup`, and `preferredVoucherType`.
            5. Also check existing ledgers and open invoices provided in the prompt to suggest the cleanest matching party/expense ledger name.
            6. Parse Indian number formatting (e.g. 1,25,000.00 -> 125000.0). Never fabricate transactions.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = statementSchema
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
            if ("app check" in msg || DP_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return DP_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                DP_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary UPI/Bank extractor timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary UPI/Bank extractor hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun loadDocumentBitmaps(context: Context, uri: Uri): List<Bitmap> =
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
        existingLedgerNames: List<String>,
        learnedRules: List<PaymentMappingRule>,
        openInvoices: List<Invoice>
    ): ExtractedStatementResult {
        require(bitmaps.isNotEmpty()) { "No readable image or PDF pages were found." }
        val today = HrmsFormatters.todayDateKey()
        val contextBlock = buildWorkspaceContextPrompt(today, existingLedgerNames, learnedRules, openInvoices)

        val prompt = content {
            bitmaps.take(MAX_STATEMENT_PAGES).forEach { page ->
                image(page)
            }
            text(
                """
                $contextBlock

                Extract all UPI, NEFT, IMPS, RTGS, Card, Cheque, or Bank Statement transactions from these image(s) into the structured JSON schema.
                """.trimIndent()
            )
        }

        val rawJson = streamResponse(prompt)
        return parseJson(rawJson, today)
    }

    suspend fun extractFromText(
        rawText: String,
        existingLedgerNames: List<String>,
        learnedRules: List<PaymentMappingRule>,
        openInvoices: List<Invoice>
    ): ExtractedStatementResult {
        val cleaned = rawText.trim()
        require(cleaned.length >= 6) { "Please paste at least one UPI alert or bank statement line." }
        val today = HrmsFormatters.todayDateKey()
        val contextBlock = buildWorkspaceContextPrompt(today, existingLedgerNames, learnedRules, openInvoices)

        val prompt = content {
            text(
                """
                $contextBlock

                Parse the following UPI / Bank SMS / Bank Statement text into structured transactions:

                $cleaned
                """.trimIndent()
            )
        }

        val rawJson = streamResponse(prompt)
        return parseJson(rawJson, today)
    }

    private fun buildWorkspaceContextPrompt(
        today: String,
        existingLedgerNames: List<String>,
        learnedRules: List<PaymentMappingRule>,
        openInvoices: List<Invoice>
    ): String {
        val rulesText = if (learnedRules.isEmpty()) {
            "None yet."
        } else {
            learnedRules.take(35).joinToString("\n") { r ->
                "- Pattern '${r.displayPattern}' (${r.direction}/${r.paymentMode}) -> Ledger '${r.targetLedgerName}' [${r.targetLedgerGroup}], Voucher=${r.preferredVoucherType} (confirmed ${r.matchCount}x)"
            }
        }
        val ledgersText = if (existingLedgerNames.isEmpty()) {
            "None yet."
        } else {
            existingLedgerNames.take(50).joinToString(", ")
        }
        val invoicesText = if (openInvoices.isEmpty()) {
            "None open."
        } else {
            openInvoices.take(25).joinToString("; ") { inv ->
                "${inv.invoiceNumber}: ${inv.customerName} (${inv.companyName}) ${HrmsFormatters.formatCurrencyCents(inv.totalCents)}"
            }
        }
        return """
            Today's date: $today
            LEARNED USER MAPPING RULES (HIGHEST PRIORITY):
            $rulesText

            EXISTING LEDGERS: $ledgersText
            OPEN UNPAID INVOICES: $invoicesText
        """.trimIndent()
    }

    private suspend fun streamResponse(prompt: Content): String {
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
            throw IllegalStateException("AI returned an empty response while analyzing the payment document.")
        }
        return rawJson
    }

    private fun parseJson(jsonString: String, fallbackDate: String): ExtractedStatementResult {
        val obj = JSONObject(jsonString)
        val isValid = obj.optBoolean("isValidPaymentDoc", false)
        val title = obj.optString("documentTitle", "").trim().ifBlank { "UPI / Bank Statement Import" }
        val bankOrApp = obj.optString("bankOrAppName", "").trim()
        val summary = obj.optString("summaryMessage", "").trim()

        val txArray = obj.optJSONArray("transactions")
        val transactions = buildList {
            if (txArray != null) {
                for (i in 0 until txArray.length()) {
                    val item = txArray.optJSONObject(i) ?: continue
                    val amountRupees = item.optDouble("amountRupees", 0.0)
                    val amountCents = (amountRupees * 100.0).roundToLong()
                    if (amountCents <= 0L) continue

                    val direction = PaymentDirection.fromString(item.optString("direction", "CREDIT"))
                    val mode = PaymentMode.fromString(item.optString("paymentMode", "UPI"))
                    val date = item.optString("transactionDate", "").trim().ifBlank { fallbackDate }.take(20)
                    val counterparty = item.optString("counterpartyName", "").trim().take(100)
                    val upiId = item.optString("upiId", "").trim().lowercase().take(100)
                    val utr = item.optString("utrOrRefNo", "").trim().take(60)
                    val bankDesc = item.optString("bankDescription", "").trim().take(240)
                    val suggestedLedger = item.optString("suggestedLedgerName", "").trim()
                        .ifBlank { counterparty.ifBlank { upiId.substringBefore("@").ifBlank { "Suspense Account" } } }
                        .take(100)
                    val suggestedGroup = LedgerGroupType.fromString(item.optString("suggestedLedgerGroup", ""))
                    val rawVoucherType = VoucherType.fromString(item.optString("suggestedVoucherType", ""))
                    val voucherType = when (rawVoucherType) {
                        VoucherType.RECEIPT, VoucherType.PAYMENT, VoucherType.CONTRA -> rawVoucherType
                        else -> if (direction == PaymentDirection.CREDIT) VoucherType.RECEIPT else VoucherType.PAYMENT
                    }
                    val confidence = ExtractionConfidence.fromString(item.optString("confidence", "MEDIUM"))
                    val reasoning = item.optString("aiReasoning", "").trim().take(180)

                    add(
                        ExtractedDigitalTransaction(
                            direction = direction,
                            paymentMode = mode,
                            transactionDate = date,
                            amountCents = amountCents.coerceIn(1L, 100_000_000_000L),
                            counterpartyName = counterparty.ifBlank { suggestedLedger },
                            upiId = upiId,
                            utrOrRefNo = utr,
                            bankDescription = bankDesc,
                            suggestedLedgerName = suggestedLedger,
                            suggestedLedgerGroup = suggestedGroup,
                            suggestedVoucherType = voucherType,
                            confidence = confidence,
                            aiReasoning = reasoning
                        )
                    )
                }
            }
        }

        return ExtractedStatementResult(
            isValidPaymentDoc = isValid || transactions.isNotEmpty(),
            documentTitle = title,
            bankOrAppName = bankOrApp,
            summaryMessage = summary,
            transactions = transactions
        )
    }

    private fun renderPdfPages(context: Context, uri: Uri): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open the selected PDF statement.")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageCount = renderer.pageCount.coerceAtMost(MAX_STATEMENT_PAGES)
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
        } ?: throw IllegalStateException("Unable to open the selected screenshot/image.")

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
        } ?: throw IllegalStateException("Failed to decode the payment screenshot.")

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
