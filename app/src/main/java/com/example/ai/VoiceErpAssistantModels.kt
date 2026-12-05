package com.example.ai

import com.example.data.HrmsFormatters

enum class VoiceActionType(val label: String) {
    PLACE_ORDER("Place Sales Order"),
    CREATE_INVOICE("Create GST Invoice"),
    CREATE_QUOTATION("Create Quotation"),
    ADD_INVENTORY_ITEM("Add Stock Item"),
    CREATE_LEDGER("Create Ledger Master"),
    POST_VOUCHER("Post Accounting Voucher"),
    CREATE_LEAD("Add CRM Lead"),
    LOG_ACTIVITY("Schedule CRM Activity"),
    CALCULATE("Voice Calculation"),
    NAVIGATE("Open Module"),
    ANSWER_ONLY("Business Insight");

    fun isMutatingFirestore(): Boolean = this in setOf(
        PLACE_ORDER,
        CREATE_INVOICE,
        CREATE_QUOTATION,
        ADD_INVENTORY_ITEM,
        CREATE_LEDGER,
        POST_VOUCHER,
        CREATE_LEAD,
        LOG_ACTIVITY
    )

    companion object {
        fun fromString(value: String): VoiceActionType =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: ANSWER_ONLY
    }
}

enum class VoiceNavTarget(val label: String) {
    NONE("None"),
    DASHBOARD("Dashboard"),
    ORDERS("Sales Orders"),
    QUOTES("Quotations"),
    INVENTORY("Inventory & Stock Items"),
    INVOICES("Invoices"),
    STOCK_MASTERS("Stock Masters"),
    LEDGERS("Ledgers Master"),
    VOUCHERS("Vouchers / Day Book"),
    CRM_LEADS("CRM Leads"),
    CRM_CUSTOMERS("CRM Customers"),
    CRM_DEALS("CRM Deals"),
    CRM_ACTIVITIES("CRM Activities"),
    SCANNER("Barcode Scanner"),
    BARCODES("Barcode Catalog"),
    CALCULATOR("Multi Calculator"),
    PEOPLE("People Directory"),
    CHECK_IN("Attendance Check-In"),
    LEAVE("Time & Leave"),
    PAYROLL("Payroll");

    companion object {
        fun fromString(value: String): VoiceNavTarget =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: NONE
    }
}

data class ParsedAiAction(
    val actionType: VoiceActionType,
    val spokenReply: String,
    val summaryTitle: String,
    val customerOrPartyName: String = "",
    val companyName: String = "",
    val itemSummary: String = "",
    val quantity: Long = 1L,
    val amountRupees: Double = 0.0,
    val gstPercent: Double = 0.0,
    val categoryOrGroup: String = "",
    val balanceSide: String = "DR",
    val voucherType: String = "RECEIPT",
    val dateString: String = "",
    val notes: String = "",
    val calculationExpression: String = "",
    val calculationResultText: String = "",
    val navTarget: VoiceNavTarget = VoiceNavTarget.NONE
) {
    fun formattedAmount(): String =
        if (amountRupees > 0.0) HrmsFormatters.formatRupees(amountRupees) else ""
}

enum class ActionExecutionState {
    NONE,
    PENDING_CONFIRMATION,
    EXECUTING,
    EXECUTED,
    FAILED,
    DISMISSED
}

data class AssistantChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val parsedAction: ParsedAiAction? = null,
    val executionState: ActionExecutionState = ActionExecutionState.NONE,
    val executionNote: String = "",
    val isError: Boolean = false
)

data class WorkspaceLiveContext(
    val organizationName: String,
    val operatorName: String,
    val todayDate: String,
    val totalInventoryCount: Int,
    val lowStockCount: Int,
    val stockValueRupees: String,
    val topInventoryPreview: String,
    val ordersCount: Int,
    val quotesCount: Int,
    val invoicesCount: Int,
    val invoicedTotalRupees: String,
    val leadsCount: Int,
    val customersCount: Int,
    val dealsCount: Int,
    val openPipelineRupees: String,
    val ledgersCount: Int,
    val topLedgersPreview: String,
    val vouchersCount: Int,
    val activeEmployeesCount: Int,
    val pendingLeavesCount: Int
) {
    fun toPromptContext(): String = buildString {
        appendLine("Workspace: $organizationName | Operator: $operatorName | Today: $todayDate | Currency: Indian Rupee (INR ₹)")
        appendLine("Inventory: $totalInventoryCount SKUs ($lowStockCount low/out of stock), Total Value: $stockValueRupees. Sample SKUs: ${topInventoryPreview.ifBlank { "None" }}")
        appendLine("Commerce: $ordersCount Orders, $quotesCount Quotations, $invoicesCount Invoices (Total Invoiced: $invoicedTotalRupees)")
        appendLine("CRM: $leadsCount Leads, $customersCount Customers, $dealsCount Deals (Open Pipeline: $openPipelineRupees)")
        appendLine("Accounts: $ledgersCount Ledgers (${topLedgersPreview.ifBlank { "None" }}), $vouchersCount Vouchers")
        appendLine("HRMS: $activeEmployeesCount Active Staff, $pendingLeavesCount Pending Leave Requests")
    }
}
