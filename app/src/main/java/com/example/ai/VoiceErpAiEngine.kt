package com.example.ai

import android.util.Log
import com.example.data.HrmsFormatters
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VoiceErpAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

class VoiceErpAiEngine {

    private val actionSchema: Schema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = VoiceActionType.entries.map { it.name },
                description = "The exact ERP action to perform based on the user's voice or text command."
            ),
            "spokenReply" to Schema.string(
                description = "A concise, natural, friendly response (1-3 sentences) using Indian Rupees (₹) to speak back to the user."
            ),
            "summaryTitle" to Schema.string(
                description = "Short title describing the action or answer (3-8 words)."
            ),
            "customerOrPartyName" to Schema.string(
                description = "Customer, contact, lead, or ledger account name when applicable."
            ),
            "companyName" to Schema.string(
                description = "Company or business name when applicable."
            ),
            "itemSummary" to Schema.string(
                description = "Product/item description or activity subject."
            ),
            "quantity" to Schema.integer(
                description = "Quantity or item count (default 1)."
            ),
            "amountRupees" to Schema.double(
                description = "Monetary amount in Indian Rupees (₹, not paise). For example 1.5 lakh = 150000.0."
            ),
            "gstPercent" to Schema.double(
                description = "GST rate percent (e.g. 0, 5, 12, 18, 28) when applicable."
            ),
            "categoryOrGroup" to Schema.string(
                description = "Inventory category (HARDWARE, SOFTWARE, SERVICES, SUPPLIES, EQUIPMENT) or Ledger group (SUNDRY_DEBTORS, SUNDRY_CREDITORS, SALES_ACCOUNT, PURCHASE_ACCOUNT, BANK_ACCOUNT, CASH_IN_HAND, DIRECT_EXPENSES, INDIRECT_EXPENSES, DUTIES_TAXES, CAPITAL_ACCOUNT) or Activity type (CALL, EMAIL, MEETING, DEMO, FOLLOW_UP)."
            ),
            "balanceSide" to Schema.enumeration(
                values = listOf("DR", "CR"),
                description = "Debit (DR) or Credit (CR) for ledger opening balance or voucher entry."
            ),
            "voucherType" to Schema.enumeration(
                values = listOf("RECEIPT", "PAYMENT", "CONTRA", "JOURNAL", "SALES", "PURCHASE"),
                description = "Accounting voucher type when actionType is POST_VOUCHER."
            ),
            "dateString" to Schema.string(
                description = "YYYY-MM-DD date string if specified or inferred from today's date."
            ),
            "notes" to Schema.string(
                description = "Extra details, narration, or SKU code if mentioned."
            ),
            "calculationExpression" to Schema.string(
                description = "Clear formula/expression for CALCULATE actions."
            ),
            "calculationResultText" to Schema.string(
                description = "Exact computed result formatted nicely (with ₹ for money) for CALCULATE actions."
            ),
            "navTarget" to Schema.enumeration(
                values = VoiceNavTarget.entries.map { it.name },
                description = "Target screen to navigate to when actionType is NAVIGATE, or related screen for executed actions."
            )
        ),
        optionalProperties = listOf(
            "customerOrPartyName",
            "companyName",
            "itemSummary",
            "quantity",
            "amountRupees",
            "gstPercent",
            "categoryOrGroup",
            "balanceSide",
            "voucherType",
            "dateString",
            "notes",
            "calculationExpression",
            "calculationResultText",
            "navTarget"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are PeopleDesk Voice AI Copilot — a sharp, reliable Indian ERP, Accounting, Commerce, Inventory, CRM, and HRMS voice assistant.
            Always use Indian Rupees (₹) and understand Indian numbering words (e.g. 1 thousand = 1000, 1 lakh = 100000, 1 crore = 10000000).
            Your job is to interpret the user's spoken or typed command into ONE structured JSON action using the provided schema.
            
            Action selection rules:
            - PLACE_ORDER: User wants to place/create a sales order. Fill customerOrPartyName, companyName (default to customerOrPartyName if omitted), itemSummary, quantity (>=1), amountRupees (total order value in ₹), dateString (YYYY-MM-DD), navTarget = ORDERS.
            - CREATE_INVOICE: User wants to create/generate a bill or GST invoice. Fill customerOrPartyName, companyName, itemSummary, amountRupees (subtotal in ₹ before GST, or total if GST is 0), gstPercent (e.g. 18 if GST mentioned), dateString, navTarget = INVOICES.
            - CREATE_QUOTATION: User wants to make a price quote or estimate. Fill customerOrPartyName, companyName, itemSummary, amountRupees (subtotal in ₹), gstPercent, dateString, navTarget = QUOTES.
            - ADD_INVENTORY_ITEM: User wants to add a stock item / SKU to inventory. Fill itemSummary (item name), quantity (stock on hand), amountRupees (unit price in ₹), categoryOrGroup (HARDWARE/SOFTWARE/SUPPLIES/SERVICES/MERCHANDISE/OTHER), notes (SKU if mentioned), navTarget = INVENTORY.
            - CREATE_LEDGER: User wants to create an accounting ledger master. Fill customerOrPartyName (ledger name), categoryOrGroup (one of SUNDRY_DEBTORS, SUNDRY_CREDITORS, SALES_ACCOUNT, PURCHASE_ACCOUNT, BANK_ACCOUNT, CASH_IN_HAND, DIRECT_EXPENSES, INDIRECT_EXPENSES, DUTIES_TAXES, CAPITAL_ACCOUNT), amountRupees (opening balance), balanceSide (DR or CR), navTarget = LEDGERS.
            - POST_VOUCHER: User wants to post a receipt, payment, contra, journal, sales, or purchase voucher. Fill customerOrPartyName (ledger/party name), voucherType, amountRupees (>0), balanceSide (DR or CR), dateString, notes (narration), navTarget = VOUCHERS.
            - CREATE_LEAD: User wants to add a CRM sales lead/prospect. Fill customerOrPartyName (contact name), companyName, amountRupees (estimated deal value in ₹), notes, navTarget = CRM_LEADS.
            - LOG_ACTIVITY: User wants to schedule a call, meeting, demo, email, or follow-up. Fill itemSummary (subject), customerOrPartyName (related client/company), categoryOrGroup (CALL/EMAIL/MEETING/DEMO/FOLLOW_UP), dateString, notes, navTarget = CRM_ACTIVITIES.
            - CALCULATE: User asks for math, GST calculation, profit margin, loan EMI, percentage, or unit conversion. Compute accurately, put formula in calculationExpression, formatted answer in calculationResultText, and clear spoken answer in spokenReply. Set navTarget = CALCULATOR.
            - NAVIGATE: User asks to open or go to a module/screen (e.g. "open barcode scanner", "show ledgers", "go to payroll"). Set navTarget to the matching screen.
            - ANSWER_ONLY: User asks about their workspace metrics, stock value, orders, invoices, ledgers, staff, or general business advice. Ground your answer strictly in the provided Live Workspace Context.
            
            Keep spokenReply crisp, helpful, and ready to be read aloud cleanly without markdown asterisks or bullet symbols.
            """.trimIndent()
        )
    }

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = actionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildGenerationConfig(level),
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (never MINIMAL) for low-latency structured JSON.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun interpretCommand(
        userPrompt: String,
        workspaceContext: WorkspaceLiveContext,
        recentHistory: List<AssistantChatMessage>
    ): ParsedAiAction {
        val promptPayload = buildString {
            appendLine("=== LIVE WORKSPACE CONTEXT ===")
            appendLine(workspaceContext.toPromptContext())
            if (recentHistory.isNotEmpty()) {
                appendLine("=== RECENT CONVERSATION ===")
                recentHistory.takeLast(4).forEach { msg ->
                    val role = if (msg.isUser) "User" else "Assistant"
                    appendLine("$role: ${msg.text}")
                }
            }
            appendLine("=== CURRENT COMMAND ===")
            append(userPrompt.trim())
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptPayload).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        return parseActionJson(rawJson)
    }

    private fun parseActionJson(jsonString: String): ParsedAiAction {
        val obj = JSONObject(jsonString)
        val actionType = VoiceActionType.fromString(obj.optString("actionType", "ANSWER_ONLY"))
        val spokenReply = obj.optString("spokenReply", "Done.").trim()
            .ifBlank { "I processed your request." }
        val summaryTitle = obj.optString("summaryTitle", actionType.label).trim()
            .ifBlank { actionType.label }

        return ParsedAiAction(
            actionType = actionType,
            spokenReply = spokenReply,
            summaryTitle = summaryTitle,
            customerOrPartyName = obj.optString("customerOrPartyName", "").trim(),
            companyName = obj.optString("companyName", "").trim(),
            itemSummary = obj.optString("itemSummary", "").trim(),
            quantity = obj.optLong("quantity", 1L).coerceAtLeast(1L),
            amountRupees = obj.optDouble("amountRupees", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it },
            gstPercent = obj.optDouble("gstPercent", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it.coerceAtMost(50.0) },
            categoryOrGroup = obj.optString("categoryOrGroup", "").trim(),
            balanceSide = obj.optString("balanceSide", "DR").trim().uppercase().let { if (it == "CR") "CR" else "DR" },
            voucherType = obj.optString("voucherType", "RECEIPT").trim().uppercase(),
            dateString = obj.optString("dateString", HrmsFormatters.todayDateKey()).trim()
                .ifBlank { HrmsFormatters.todayDateKey() },
            notes = obj.optString("notes", "").trim(),
            calculationExpression = obj.optString("calculationExpression", "").trim(),
            calculationResultText = obj.optString("calculationResultText", "").trim(),
            navTarget = VoiceNavTarget.fromString(obj.optString("navTarget", "NONE"))
        )
    }
}
