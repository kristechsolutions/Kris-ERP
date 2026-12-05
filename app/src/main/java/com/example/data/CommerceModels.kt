package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class InventoryCategory(val label: String) {
    HARDWARE("Hardware"),
    SOFTWARE("Software"),
    SERVICES("Services"),
    SUPPLIES("Supplies"),
    EQUIPMENT("Equipment");

    companion object {
        fun fromRaw(raw: String?): InventoryCategory =
            entries.firstOrNull { it.name == raw } ?: HARDWARE
    }
}

enum class InventoryStatus(val label: String) {
    IN_STOCK("In Stock"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock");

    companion object {
        fun compute(quantityOnHand: Long, reorderLevel: Long): InventoryStatus = when {
            quantityOnHand <= 0L -> OUT_OF_STOCK
            quantityOnHand <= reorderLevel -> LOW_STOCK
            else -> IN_STOCK
        }

        fun fromRaw(raw: String?): InventoryStatus =
            entries.firstOrNull { it.name == raw } ?: IN_STOCK
    }
}

enum class QuotationStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Sent"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CONVERTED("Converted");

    val isEditable: Boolean get() = this == DRAFT || this == SENT
    val isTerminal: Boolean get() = this == CONVERTED || this == DECLINED

    companion object {
        fun fromRaw(raw: String?): QuotationStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    FULFILLED("Fulfilled"),
    CANCELLED("Cancelled");

    val isTerminal: Boolean get() = this == CANCELLED

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class InvoiceStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Sent"),
    PARTIAL("Partial"),
    PAID("Paid"),
    OVERDUE("Overdue");

    val isTerminal: Boolean get() = this == PAID

    companion object {
        fun fromRaw(raw: String?): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sku: String = "",
    val name: String = "",
    val category: String = InventoryCategory.HARDWARE.name,
    val unitPriceCents: Long = 0L,
    val quantityOnHand: Long = 0L,
    val reorderLevel: Long = 5L,
    val unitLabel: String = "pcs",
    val status: String = InventoryStatus.IN_STOCK.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): InventoryCategory = InventoryCategory.fromRaw(category)
    fun statusEnum(): InventoryStatus = InventoryStatus.fromRaw(status)
    fun totalValueCents(): Long = unitPriceCents * quantityOnHand.coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class Quotation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quoteNumber: String = "",
    val customerName: String = "",
    val companyName: String = "",
    val itemSummary: String = "",
    val subtotalCents: Long = 0L,
    val taxCents: Long = 0L,
    val discountCents: Long = 0L,
    val totalCents: Long = 0L,
    val validUntil: String = "",
    val status: String = QuotationStatus.DRAFT.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): QuotationStatus = QuotationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SalesOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val quotationId: String = "",
    val customerName: String = "",
    val companyName: String = "",
    val itemSummary: String = "",
    val itemCount: Long = 1L,
    val totalCents: Long = 0L,
    val orderDate: String = "",
    val status: String = OrderStatus.PENDING.name,
    val invoiced: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val orderId: String = "",
    val customerName: String = "",
    val companyName: String = "",
    val itemSummary: String = "",
    val subtotalCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val paidAmountCents: Long = 0L,
    val partyGstin: String = "",
    val hsnCode: String = "",
    val cgstCents: Long = 0L,
    val sgstCents: Long = 0L,
    val igstCents: Long = 0L,
    val issueDate: String = "",
    val dueDate: String = "",
    val status: String = InvoiceStatus.DRAFT.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): InvoiceStatus = InvoiceStatus.fromRaw(status)
    fun effectivePaidCents(): Long = if (statusEnum() == InvoiceStatus.PAID) totalCents else paidAmountCents.coerceIn(0L, totalCents)
    fun balanceDueCents(): Long = (totalCents - effectivePaidCents()).coerceAtLeast(0L)
}

object CommerceHelpers {
    fun dateOffsetDays(daysFromToday: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun generateCode(prefix: String, existingCount: Int): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val seq = (existingCount + 1).toString().padStart(3, '0')
        return "$prefix-$year-$seq"
    }
}
