package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class BarcodeFormatType(val label: String, val is2D: Boolean) {
    QR_CODE("QR Code", true),
    CODE_128("Code 128", false),
    EAN_13("EAN-13", false),
    CODE_39("Code 39", false),
    UPC_A("UPC-A", false),
    DATA_MATRIX("Data Matrix", true);

    companion object {
        fun fromString(raw: String): BarcodeFormatType =
            entries.firstOrNull { it.name == raw } ?: CODE_128
    }
}

enum class BarcodeCategory(val label: String) {
    PRODUCT("Product"),
    ASSET("Asset"),
    LOCATION("Location"),
    BATCH("Batch"),
    SHIPPING("Shipping");

    companion object {
        fun fromString(raw: String): BarcodeCategory =
            entries.firstOrNull { it.name == raw } ?: PRODUCT
    }
}

enum class BarcodeStatus(val label: String) {
    ACTIVE("Active"),
    ARCHIVED("Archived");

    companion object {
        fun fromString(raw: String): BarcodeStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ScanActionType(val label: String) {
    VERIFY("Verify"),
    STOCK_IN("Stock In"),
    STOCK_OUT("Stock Out"),
    AUDIT("Audit");

    companion object {
        fun fromString(raw: String): ScanActionType =
            entries.firstOrNull { it.name == raw } ?: VERIFY
    }
}

@Keep
@IgnoreExtraProperties
data class BarcodeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codeValue: String = "",
    val format: String = BarcodeFormatType.CODE_128.name,
    val label: String = "",
    val linkedInventoryId: String = "",
    val linkedSku: String = "",
    val category: String = BarcodeCategory.PRODUCT.name,
    val batchOrBin: String = "",
    val status: String = BarcodeStatus.ACTIVE.name,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun formatEnum(): BarcodeFormatType = BarcodeFormatType.fromString(format)
    fun categoryEnum(): BarcodeCategory = BarcodeCategory.fromString(category)
    fun statusEnum(): BarcodeStatus = BarcodeStatus.fromString(status)
}

@Keep
@IgnoreExtraProperties
data class ScanLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codeValue: String = "",
    val format: String = "OTHER",
    val matchedBarcodeId: String = "",
    val matchedInventoryId: String = "",
    val matchedLabel: String = "",
    val actionType: String = ScanActionType.VERIFY.name,
    val quantityDelta: Int = 0,
    val operatorName: String = "",
    val notes: String = "",
    val scannedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun actionEnum(): ScanActionType = ScanActionType.fromString(actionType)
}

// --- CRM DOMAIN MODELS ---

enum class CrmIndustry(val label: String) {
    TECHNOLOGY("Technology"),
    RETAIL("Retail"),
    MANUFACTURING("Manufacturing"),
    FINANCE("Finance"),
    HEALTHCARE("Healthcare"),
    SERVICES("Services"),
    OTHER("Other");

    companion object {
        fun fromString(raw: String): CrmIndustry =
            entries.firstOrNull { it.name == raw } ?: TECHNOLOGY
    }
}

enum class CrmTier(val label: String) {
    ENTERPRISE("Enterprise"),
    MID_MARKET("Mid-Market"),
    SMB("SMB"),
    STARTER("Starter");

    companion object {
        fun fromString(raw: String): CrmTier =
            entries.firstOrNull { it.name == raw } ?: SMB
    }
}

enum class CrmCustomerStatus(val label: String) {
    ACTIVE("Active"),
    PROSPECT("Prospect"),
    AT_RISK("At Risk"),
    CHURNED("Churned");

    companion object {
        fun fromString(raw: String): CrmCustomerStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class CrmDealStage(val label: String, val defaultProbability: Int) {
    DISCOVERY("Discovery", 20),
    QUALIFICATION("Qualification", 40),
    PROPOSAL("Proposal", 60),
    NEGOTIATION("Negotiation", 80),
    CLOSED_WON("Closed Won", 100),
    CLOSED_LOST("Closed Lost", 0);

    companion object {
        fun fromString(raw: String): CrmDealStage =
            entries.firstOrNull { it.name == raw } ?: DISCOVERY
    }
}

enum class CrmActivityType(val label: String) {
    CALL("Call"),
    EMAIL("Email"),
    MEETING("Meeting"),
    DEMO("Demo"),
    FOLLOW_UP("Follow-up");

    companion object {
        fun fromString(raw: String): CrmActivityType =
            entries.firstOrNull { it.name == raw } ?: CALL
    }
}

enum class CrmActivityStatus(val label: String) {
    SCHEDULED("Scheduled"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromString(raw: String): CrmActivityStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

@Keep
@IgnoreExtraProperties
data class CrmCustomer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountName: String = "",
    val contactName: String = "",
    val email: String = "",
    val phone: String = "",
    val industry: String = CrmIndustry.TECHNOLOGY.name,
    val tier: String = CrmTier.SMB.name,
    val status: String = CrmCustomerStatus.ACTIVE.name,
    val lifetimeValueCents: Long = 0L,
    val ownerName: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun industryEnum(): CrmIndustry = CrmIndustry.fromString(industry)
    fun tierEnum(): CrmTier = CrmTier.fromString(tier)
    fun statusEnum(): CrmCustomerStatus = CrmCustomerStatus.fromString(status)
}

@Keep
@IgnoreExtraProperties
data class CrmDeal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val stage: String = CrmDealStage.DISCOVERY.name,
    val valueCents: Long = 0L,
    val probabilityPercent: Int = 20,
    val expectedCloseDate: String = "",
    val ownerName: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun stageEnum(): CrmDealStage = CrmDealStage.fromString(stage)
    fun weightedValueCents(): Long = (valueCents * probabilityPercent) / 100L
}

@Keep
@IgnoreExtraProperties
data class CrmActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activityType: String = CrmActivityType.CALL.name,
    val subject: String = "",
    val relatedEntityName: String = "",
    val dueDate: String = "",
    val status: String = CrmActivityStatus.SCHEDULED.name,
    val ownerName: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun typeEnum(): CrmActivityType = CrmActivityType.fromString(activityType)
    fun statusEnum(): CrmActivityStatus = CrmActivityStatus.fromString(status)
}
