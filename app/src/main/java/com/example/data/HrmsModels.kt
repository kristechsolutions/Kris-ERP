package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Department(val label: String) {
    ENGINEERING("Engineering"),
    DESIGN("Design"),
    OPERATIONS("Operations"),
    FINANCE("Finance"),
    PEOPLE("People & HR"),
    SALES("Sales"),
    MARKETING("Marketing");

    companion object {
        fun fromRaw(raw: String?): Department =
            entries.firstOrNull { it.name == raw } ?: ENGINEERING
    }
}

enum class EmploymentStatus(val label: String) {
    ACTIVE("Active"),
    ON_LEAVE("On Leave"),
    ONBOARDING("Onboarding"),
    OFFBOARDED("Offboarded");

    companion object {
        fun fromRaw(raw: String?): EmploymentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class WorkMode(val label: String) {
    OFFICE("Office"),
    REMOTE("Remote"),
    FIELD("Field");

    companion object {
        fun fromRaw(raw: String?): WorkMode =
            entries.firstOrNull { it.name == raw } ?: OFFICE
    }
}

enum class AttendanceStatus(val label: String) {
    CLOCKED_IN("On Duty"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class LeaveType(val label: String, val annualAllowanceDays: Int) {
    ANNUAL("Annual", 18),
    SICK("Sick", 10),
    PERSONAL("Personal", 5),
    PARENTAL("Parental", 30),
    UNPAID("Unpaid", 0);

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw } ?: ANNUAL
    }
}

enum class LeaveStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PayrollStatus(val label: String) {
    DRAFT("Draft"),
    PROCESSING("Processing"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PayrollStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class AnnouncementPriority(val label: String) {
    INFO("Info"),
    IMPORTANT("Important"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class CheckInStatus(val label: String) {
    CHECKED_IN("Checked In"),
    CHECKED_OUT("Checked Out");

    companion object {
        fun fromRaw(raw: String?): CheckInStatus =
            entries.firstOrNull { it.name == raw } ?: CHECKED_IN
    }
}

enum class LeadSource(val label: String) {
    WEBSITE("Website"),
    REFERRAL("Referral"),
    LINKEDIN("LinkedIn"),
    COLD_OUTREACH("Outreach"),
    EVENT("Event"),
    PARTNER("Partner");

    companion object {
        fun fromRaw(raw: String?): LeadSource =
            entries.firstOrNull { it.name == raw } ?: WEBSITE
    }
}

enum class LeadStatus(val label: String) {
    NEW("New"),
    CONTACTED("Contacted"),
    QUALIFIED("Qualified"),
    PROPOSAL("Proposal"),
    WON("Won"),
    LOST("Lost");

    val isOpen: Boolean
        get() = this != WON && this != LOST

    fun nextStage(): LeadStatus? = when (this) {
        NEW -> CONTACTED
        CONTACTED -> QUALIFIED
        QUALIFIED -> PROPOSAL
        PROPOSAL -> WON
        WON, LOST -> null
    }

    companion object {
        val creatableStages: List<LeadStatus> = listOf(NEW, CONTACTED, QUALIFIED, PROPOSAL)

        fun fromRaw(raw: String?): LeadStatus =
            entries.firstOrNull { it.name == raw } ?: NEW
    }
}

enum class LeadPriority(val label: String) {
    HOT("Hot"),
    WARM("Warm"),
    COLD("Cold");

    companion object {
        fun fromRaw(raw: String?): LeadPriority =
            entries.firstOrNull { it.name == raw } ?: WARM
    }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val organizationName: String = "PeopleDesk Workspace",
    val jobTitle: String = "HR Manager",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PendingRegistration(
    val organizationName: String,
    val jobTitle: String,
    val displayName: String = ""
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val department: String = Department.ENGINEERING.name,
    val roleTitle: String = "",
    val workLocation: String = "",
    val employmentStatus: String = EmploymentStatus.ACTIVE.name,
    val monthlySalaryCents: Long = 0L,
    val joinDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun departmentEnum(): Department = Department.fromRaw(department)
    fun statusEnum(): EmploymentStatus = EmploymentStatus.fromRaw(employmentStatus)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeName: String = "",
    val dateKey: String = "",
    val clockInMillis: Long = 0L,
    val clockOutMillis: Long? = null,
    val durationMinutes: Long = 0L,
    val workMode: String = WorkMode.OFFICE.name,
    val status: String = AttendanceStatus.CLOCKED_IN.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun workModeEnum(): WorkMode = WorkMode.fromRaw(workMode)
    fun statusEnum(): AttendanceStatus = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val leaveType: String = LeaveType.ANNUAL.name,
    val startDate: String = "",
    val endDate: String = "",
    val daysCount: Long = 1L,
    val reason: String = "",
    val status: String = LeaveStatus.PENDING.name,
    val reviewerNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun leaveTypeEnum(): LeaveType = LeaveType.fromRaw(leaveType)
    fun statusEnum(): LeaveStatus = LeaveStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PayrollRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val department: String = Department.ENGINEERING.name,
    val payPeriod: String = "",
    val baseSalaryCents: Long = 0L,
    val bonusCents: Long = 0L,
    val deductionsCents: Long = 0L,
    val netPayCents: Long = 0L,
    val status: String = PayrollStatus.DRAFT.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun departmentEnum(): Department = Department.fromRaw(department)
    fun statusEnum(): PayrollStatus = PayrollStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = AnnouncementPriority.INFO.name,
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priorityEnum(): AnnouncementPriority = AnnouncementPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class EmployeeCheckIn(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val designation: String = "",
    val department: String = Department.ENGINEERING.name,
    val dateKey: String = "",
    val workMode: String = WorkMode.OFFICE.name,
    val status: String = CheckInStatus.CHECKED_IN.name,
    val checkInTimestamp: Timestamp? = null,
    val checkOutTimestamp: Timestamp? = null,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun departmentEnum(): Department = Department.fromRaw(department)
    fun workModeEnum(): WorkMode = WorkMode.fromRaw(workMode)
    fun statusEnum(): CheckInStatus = CheckInStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Lead(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val companyName: String = "",
    val email: String = "",
    val phone: String = "",
    val source: String = LeadSource.WEBSITE.name,
    val status: String = LeadStatus.NEW.name,
    val priority: String = LeadPriority.WARM.name,
    val estimatedValueCents: Long = 0L,
    val assignedEmployeeId: String = "",
    val assignedEmployeeName: String = "",
    val nextFollowUpDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun sourceEnum(): LeadSource = LeadSource.fromRaw(source)
    fun statusEnum(): LeadStatus = LeadStatus.fromRaw(status)
    fun priorityEnum(): LeadPriority = LeadPriority.fromRaw(priority)
}

object HrmsFormatters {
    private val indianLocale: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun formatRupees(amount: Double): String {
        val isNegative = amount < 0.0
        val absAmount = kotlin.math.abs(amount)
        val whole = absAmount.toLong()
        val paise = kotlin.math.round((absAmount - whole) * 100.0).toLong()
        val adjustedWhole = if (paise >= 100L) whole + 1L else whole
        val adjustedPaise = if (paise >= 100L) 0L else paise
        val groupedWhole = formatIndianDigits(adjustedWhole)
        val sign = if (isNegative) "-" else ""
        return String.format(indianLocale, "%s₹%s.%02d", sign, groupedWhole, adjustedPaise)
    }

    private fun formatIndianDigits(value: Long): String {
        val raw = value.toString()
        if (raw.length <= 3) return raw
        val lastThree = raw.takeLast(3)
        val remaining = raw.dropLast(3)
        val sb = StringBuilder()
        var remLen = remaining.length
        var idx = 0
        if (remLen % 2 != 0) {
            sb.append(remaining[0])
            idx = 1
            if (remLen > 1) sb.append(',')
        }
        while (idx < remLen) {
            sb.append(remaining.substring(idx, idx + 2))
            idx += 2
            if (idx < remLen) sb.append(',')
        }
        return "$sb,$lastThree"
    }

    fun formatCurrencyCents(cents: Long): String {
        return formatRupees(cents / 100.0)
    }

    fun formatCompactCurrencyCents(cents: Long): String {
        val rupees = cents / 100.0
        val absRupees = kotlin.math.abs(rupees)
        val sign = if (rupees < 0.0) "-" else ""
        return when {
            absRupees >= 10_000_000.0 -> String.format(indianLocale, "%s₹%.2f Cr", sign, absRupees / 10_000_000.0)
            absRupees >= 100_000.0 -> String.format(indianLocale, "%s₹%.2f L", sign, absRupees / 100_000.0)
            absRupees >= 10_000.0 -> String.format(indianLocale, "%s₹%.1fk", sign, absRupees / 1_000.0)
            else -> formatRupees(rupees)
        }
    }

    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentPayPeriod(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun readableTodayDate(): String =
        SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US).format(Date())

    fun formatTimeMillis(millis: Long): String =
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(millis))

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return SimpleDateFormat("MMM d • hh:mm a", Locale.US).format(date)
    }

    fun formatTimeOnly(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "--:--"
        return SimpleDateFormat("hh:mm a", Locale.US).format(date)
    }

    fun formatTimestampDuration(start: Timestamp?, end: Timestamp?): String? {
        if (start == null || end == null) return null
        val diffMillis = (end.toDate().time - start.toDate().time).coerceAtLeast(0L)
        val totalMinutes = diffMillis / 60_000L
        return if (totalMinutes < 1L) "<1m" else formatDurationMinutes(totalMinutes)
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val hours = safe / 60
        val mins = safe % 60
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }

    fun formatElapsedSeconds(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun initialsOf(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "HR"
            parts.size == 1 -> parts.first().take(2).uppercase(Locale.US)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.US)
        }
    }
}
