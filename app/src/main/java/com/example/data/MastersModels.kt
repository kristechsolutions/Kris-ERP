package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.abs

enum class LedgerGroupType(val label: String, val defaultSide: BalanceSide) {
    SUNDRY_DEBTORS("Sundry Debtors", BalanceSide.DR),
    SUNDRY_CREDITORS("Sundry Creditors", BalanceSide.CR),
    SALES_ACCOUNT("Sales Accounts", BalanceSide.CR),
    PURCHASE_ACCOUNT("Purchase Accounts", BalanceSide.DR),
    BANK_ACCOUNT("Bank Accounts", BalanceSide.DR),
    CASH_IN_HAND("Cash-in-Hand", BalanceSide.DR),
    DIRECT_EXPENSES("Direct Expenses", BalanceSide.DR),
    INDIRECT_EXPENSES("Indirect Expenses", BalanceSide.DR),
    DUTIES_TAXES("Duties & Taxes (GST)", BalanceSide.CR),
    CAPITAL_ACCOUNT("Capital Account", BalanceSide.CR);

    companion object {
        fun fromString(value: String): LedgerGroupType =
            entries.firstOrNull { it.name == value } ?: SUNDRY_DEBTORS
    }
}

enum class BalanceSide(val label: String, val shortLabel: String) {
    DR("Debit (Dr)", "Dr"),
    CR("Credit (Cr)", "Cr");

    companion object {
        fun fromString(value: String): BalanceSide =
            entries.firstOrNull { it.name == value } ?: DR
    }
}

enum class VoucherType(val label: String, val prefix: String, val defaultSide: BalanceSide) {
    RECEIPT("Receipt", "RCP", BalanceSide.CR),
    PAYMENT("Payment", "PAY", BalanceSide.DR),
    CONTRA("Contra", "CNT", BalanceSide.DR),
    JOURNAL("Journal", "JRN", BalanceSide.DR),
    SALES("Sales", "SLS", BalanceSide.CR),
    PURCHASE("Purchase", "PUR", BalanceSide.DR);

    companion object {
        fun fromString(value: String): VoucherType =
            entries.firstOrNull { it.name == value } ?: RECEIPT
    }
}

@Keep
@IgnoreExtraProperties
data class StockGroup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val parentGroup: String = "Primary",
    val hsnPrefix: String = "",
    val defaultGstPercent: Int = 18,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val formalName: String = "",
    val uqcCode: String = "",
    val decimalPlaces: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Godown(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val name: String = "",
    val location: String = "",
    val managerName: String = "",
    val capacityUnits: Int = 0,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LedgerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val groupType: String = LedgerGroupType.SUNDRY_DEBTORS.name,
    val gstin: String = "",
    val openingBalanceCents: Long = 0L,
    val balanceType: String = BalanceSide.DR.name,
    val currentBalanceCents: Long = 0L,
    val currentBalanceType: String = BalanceSide.DR.name,
    val contactPhone: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun groupEnum(): LedgerGroupType = LedgerGroupType.fromString(groupType)
    fun openingSideEnum(): BalanceSide = BalanceSide.fromString(balanceType)
    fun currentSideEnum(): BalanceSide = BalanceSide.fromString(currentBalanceType)
}

@Keep
@IgnoreExtraProperties
data class LedgerVoucher(
    @DocumentId val id: String = "",
    val userId: String = "",
    val voucherNumber: String = "",
    val voucherType: String = VoucherType.RECEIPT.name,
    val voucherDate: String = "",
    val ledgerId: String = "",
    val ledgerName: String = "",
    val contraLedgerId: String = "",
    val contraLedgerName: String = "",
    val entrySide: String = BalanceSide.DR.name,
    val amountCents: Long = 0L,
    val referenceNo: String = "",
    val narration: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun typeEnum(): VoucherType = VoucherType.fromString(voucherType)
    fun sideEnum(): BalanceSide = BalanceSide.fromString(entrySide)
}

object AccountingMath {
    /**
     * Computes updated ledger balance magnitude and side (Dr/Cr) after posting a voucher entry.
     * Convention: Dr is positive (+), Cr is negative (-).
     */
    fun applyEntry(
        currentBalanceCents: Long,
        currentSide: BalanceSide,
        entryAmountCents: Long,
        entrySide: BalanceSide
    ): Pair<Long, BalanceSide> {
        val currentSigned = if (currentSide == BalanceSide.DR) currentBalanceCents else -currentBalanceCents
        val deltaSigned = if (entrySide == BalanceSide.DR) entryAmountCents else -entryAmountCents
        val updatedSigned = currentSigned + deltaSigned
        val clampedMagnitude = abs(updatedSigned).coerceAtMost(100_000_000_000L)
        val updatedSide = if (updatedSigned >= 0L) BalanceSide.DR else BalanceSide.CR
        return clampedMagnitude to updatedSide
    }
}

enum class PaymentMode(val label: String) {
    UPI("UPI"),
    NEFT("NEFT"),
    IMPS("IMPS"),
    RTGS("RTGS"),
    CARD("Card"),
    CHEQUE("Cheque"),
    BANK_TRANSFER("Bank Transfer"),
    ANY("Any");

    companion object {
        fun fromString(value: String): PaymentMode =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: UPI
    }
}

enum class PaymentDirection(val label: String) {
    CREDIT("Credit (Received)"),
    DEBIT("Debit (Paid)"),
    ANY("Any");

    companion object {
        fun fromString(value: String): PaymentDirection =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: CREDIT
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentMappingRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patternKey: String = "",
    val displayPattern: String = "",
    val paymentMode: String = PaymentMode.UPI.name,
    val direction: String = PaymentDirection.CREDIT.name,
    val targetLedgerName: String = "",
    val targetLedgerGroup: String = LedgerGroupType.SUNDRY_DEBTORS.name,
    val preferredVoucherType: String = VoucherType.RECEIPT.name,
    val matchCount: Int = 1,
    val lastNarrationSample: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun modeEnum(): PaymentMode = PaymentMode.fromString(paymentMode)
    fun directionEnum(): PaymentDirection = PaymentDirection.fromString(direction)
    fun groupEnum(): LedgerGroupType = LedgerGroupType.fromString(targetLedgerGroup)
    fun voucherTypeEnum(): VoucherType = VoucherType.fromString(preferredVoucherType)
}

