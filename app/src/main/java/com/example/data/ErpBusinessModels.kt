package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToLong

enum class PurchaseBillStatus(val label: String) {
    UNPAID("Unpaid"),
    PARTIAL("Partial"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PurchaseBillStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class PurchaseCategory(val label: String, val ledgerGroup: LedgerGroupType) {
    INVENTORY_PURCHASE("Inventory Purchase", LedgerGroupType.PURCHASE_ACCOUNT),
    RAW_MATERIAL("Raw Material", LedgerGroupType.PURCHASE_ACCOUNT),
    DIRECT_EXPENSE("Direct Expense", LedgerGroupType.DIRECT_EXPENSES),
    INDIRECT_EXPENSE("Indirect Expense", LedgerGroupType.INDIRECT_EXPENSES),
    ASSET("Capital Asset", LedgerGroupType.CAPITAL_ACCOUNT);

    companion object {
        fun fromRaw(raw: String?): PurchaseCategory =
            entries.firstOrNull { it.name == raw } ?: INVENTORY_PURCHASE
    }
}

enum class NoteType(val label: String, val shortLabel: String) {
    CREDIT_NOTE("Credit Note (Sales Return)", "Credit Note"),
    DEBIT_NOTE("Debit Note (Purchase Return)", "Debit Note");

    companion object {
        fun fromRaw(raw: String?): NoteType =
            entries.firstOrNull { it.name == raw } ?: CREDIT_NOTE
    }
}

enum class NoteStatus(val label: String) {
    ISSUED("Issued"),
    ADJUSTED("Adjusted");

    companion object {
        fun fromRaw(raw: String?): NoteStatus =
            entries.firstOrNull { it.name == raw } ?: ISSUED
    }
}

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val companyLegalName: String = "My Business Enterprise",
    val tradeName: String = "",
    val gstin: String = "",
    val stateCode: String = "",
    val stateName: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankIfsc: String = "",
    val upiId: String = "",
    val financialYear: String = "FY 2026-27",
    val invoicePrefix: String = "INV",
    val purchasePrefix: String = "PUR",
    val creditNotePrefix: String = "CN",
    val debitNotePrefix: String = "DN",
    val defaultGstPercent: Int = 18,
    val termsAndConditions: String = "Payment due within 15 days. Goods once sold will not be taken back without prior approval.",
    val autoPostToLedger: Boolean = true,
    val autoAdjustStock: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayCompanyName(): String = tradeName.ifBlank { companyLegalName.ifBlank { "My Business" } }
    fun resolvedStateCode(): String = stateCode.ifBlank { GstTaxEngine.extractStateCode(gstin) }
    fun resolvedStateName(): String = stateName.ifBlank { GstTaxEngine.stateNameForCode(resolvedStateCode()) }
}

@Keep
@IgnoreExtraProperties
data class PurchaseBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val vendorName: String = "",
    val vendorGstin: String = "",
    val billDate: String = "",
    val dueDate: String = "",
    val itemSummary: String = "",
    val hsnCode: String = "",
    val taxableCents: Long = 0L,
    val cgstCents: Long = 0L,
    val sgstCents: Long = 0L,
    val igstCents: Long = 0L,
    val totalCents: Long = 0L,
    val paidAmountCents: Long = 0L,
    val status: String = PurchaseBillStatus.UNPAID.name,
    val category: String = PurchaseCategory.INVENTORY_PURCHASE.name,
    val itcEligible: Boolean = true,
    val postedToLedger: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): PurchaseBillStatus = PurchaseBillStatus.fromRaw(status)
    fun categoryEnum(): PurchaseCategory = PurchaseCategory.fromRaw(category)
    fun totalTaxCents(): Long = cgstCents + sgstCents + igstCents
    fun balanceDueCents(): Long = (totalCents - paidAmountCents).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class CreditDebitNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val noteNumber: String = "",
    val noteType: String = NoteType.CREDIT_NOTE.name,
    val partyName: String = "",
    val partyGstin: String = "",
    val originalDocNumber: String = "",
    val noteDate: String = "",
    val reason: String = "",
    val taxableCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val status: String = NoteStatus.ISSUED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): NoteType = NoteType.fromRaw(noteType)
    fun statusEnum(): NoteStatus = NoteStatus.fromRaw(status)
}

data class GstBreakdown(
    val cgstCents: Long,
    val sgstCents: Long,
    val igstCents: Long,
    val totalTaxCents: Long,
    val isInterState: Boolean,
    val supplyLabel: String
)

object GstTaxEngine {
    val indianStateCodes: Map<String, String> = mapOf(
        "01" to "Jammu & Kashmir",
        "02" to "Himachal Pradesh",
        "03" to "Punjab",
        "04" to "Chandigarh",
        "05" to "Uttarakhand",
        "06" to "Haryana",
        "07" to "Delhi",
        "08" to "Rajasthan",
        "09" to "Uttar Pradesh",
        "10" to "Bihar",
        "11" to "Sikkim",
        "12" to "Arunachal Pradesh",
        "13" to "Nagaland",
        "14" to "Manipur",
        "15" to "Mizoram",
        "16" to "Tripura",
        "17" to "Meghalaya",
        "18" to "Assam",
        "19" to "West Bengal",
        "20" to "Jharkhand",
        "21" to "Odisha",
        "22" to "Chhattisgarh",
        "23" to "Madhya Pradesh",
        "24" to "Gujarat",
        "25" to "Daman & Diu",
        "26" to "Dadra & Nagar Haveli",
        "27" to "Maharashtra",
        "28" to "Andhra Pradesh (Old)",
        "29" to "Karnataka",
        "30" to "Goa",
        "31" to "Lakshadweep",
        "32" to "Kerala",
        "33" to "Tamil Nadu",
        "34" to "Puducherry",
        "35" to "Andaman & Nicobar",
        "36" to "Telangana",
        "37" to "Andhra Pradesh",
        "38" to "Ladakh"
    )

    fun extractStateCode(gstin: String): String {
        val clean = gstin.trim().uppercase()
        if (clean.length < 2) return ""
        val prefix = clean.substring(0, 2)
        return if (indianStateCodes.containsKey(prefix)) prefix else ""
    }

    fun stateNameForCode(stateCode: String): String =
        indianStateCodes[stateCode.trim()] ?: ""

    fun isInterStateSupply(companyGstinOrState: String, partyGstin: String): Boolean {
        val companyCode = if (companyGstinOrState.trim().length == 2) {
            companyGstinOrState.trim()
        } else {
            extractStateCode(companyGstinOrState)
        }
        val partyCode = extractStateCode(partyGstin)
        return companyCode.isNotBlank() && partyCode.isNotBlank() && companyCode != partyCode
    }

    fun computeGstSplitFromRate(
        taxableCents: Long,
        gstPercent: Int,
        companyGstinOrState: String,
        partyGstin: String
    ): GstBreakdown {
        val safeTaxable = taxableCents.coerceAtLeast(0L)
        val safeRate = gstPercent.coerceIn(0, 50)
        val totalTax = ((safeTaxable * safeRate) / 100.0).roundToLong()
        return splitTaxAmount(totalTax, companyGstinOrState, partyGstin)
    }

    fun splitTaxAmount(
        totalTaxCents: Long,
        companyGstinOrState: String,
        partyGstin: String
    ): GstBreakdown {
        val safeTax = totalTaxCents.coerceAtLeast(0L)
        val interState = isInterStateSupply(companyGstinOrState, partyGstin)
        return if (interState) {
            GstBreakdown(
                cgstCents = 0L,
                sgstCents = 0L,
                igstCents = safeTax,
                totalTaxCents = safeTax,
                isInterState = true,
                supplyLabel = "Inter-State (IGST)"
            )
        } else {
            val cgst = safeTax / 2L
            val sgst = safeTax - cgst
            GstBreakdown(
                cgstCents = cgst,
                sgstCents = sgst,
                igstCents = 0L,
                totalTaxCents = safeTax,
                isInterState = false,
                supplyLabel = "Intra-State (CGST + SGST)"
            )
        }
    }
}
