package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Department
import com.example.data.Employee
import com.example.data.EmployeeCheckIn
import com.example.data.EmploymentStatus
import com.example.data.HrmsFormatters
import com.example.data.HrmsRepository
import com.example.data.Lead
import com.example.data.LeadPriority
import com.example.data.LeadSource
import com.example.data.LeadStatus
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.PendingRegistration
import com.example.data.PayrollRecord
import com.example.data.PayrollStatus
import com.example.data.WorkMode
import com.example.data.WorkspaceProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class HrmsViewModel(
    private val repository: HrmsRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    initialRegistration: PendingRegistration? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isRegisteringWorkspace = MutableStateFlow(initialRegistration != null)
    val isRegisteringWorkspace: StateFlow<Boolean> = _isRegisteringWorkspace.asStateFlow()

    val workspaceProfile: StateFlow<UiState<WorkspaceProfile?>> =
        repository.observeWorkspaceProfile(currentUserId).toUiState("workspace profile")

    val employees: StateFlow<UiState<List<Employee>>> =
        repository.observeEmployees(currentUserId).toUiState("employees")

    val attendance: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId).toUiState("attendance")

    val leaveRequests: StateFlow<UiState<List<LeaveRequest>>> =
        repository.observeLeaveRequests(currentUserId).toUiState("leave requests")

    val payrollRecords: StateFlow<UiState<List<PayrollRecord>>> =
        repository.observePayroll(currentUserId).toUiState("payroll")

    val announcements: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements(currentUserId).toUiState("announcements")

    val checkIns: StateFlow<UiState<List<EmployeeCheckIn>>> =
        repository.observeCheckIns(currentUserId).toUiState("check-ins")

    val leads: StateFlow<UiState<List<Lead>>> =
        repository.observeLeads(currentUserId).toUiState("leads")

    init {
        if (initialRegistration != null) {
            completeWorkspaceRegistration(
                displayName = initialRegistration.displayName.ifBlank { initialDisplayName },
                organizationName = initialRegistration.organizationName,
                jobTitle = initialRegistration.jobTitle
            )
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun emitFeedback(result: Result<Unit>, successMessage: String) {
        result.fold(
            onSuccess = { _events.tryEmit(successMessage) },
            onFailure = { error ->
                _events.tryEmit(error.localizedMessage ?: "Operation failed. Please try again.")
            }
        )
    }

    // --- WORKSPACE PROFILE & REGISTRATION ---

    fun completeWorkspaceRegistration(
        displayName: String,
        organizationName: String,
        jobTitle: String
    ) {
        viewModelScope.launch {
            _isRegisteringWorkspace.value = true
            val res = repository.registerWorkspaceProfile(
                displayName = displayName.ifBlank { initialDisplayName },
                email = initialEmail,
                organizationName = organizationName,
                jobTitle = jobTitle
            )
            _isRegisteringWorkspace.value = false
            emitFeedback(res, "Welcome to $organizationName on PeopleDesk")
        }
    }

    fun updateWorkspaceProfile(
        displayName: String,
        organizationName: String,
        jobTitle: String
    ) {
        viewModelScope.launch {
            val res = repository.updateWorkspaceProfile(displayName, organizationName, jobTitle)
            emitFeedback(res, "Workspace profile updated")
        }
    }

    // --- ATTENDANCE ---

    fun clockIn(workMode: WorkMode, note: String = "") {
        val currentName = (workspaceProfile.value as? UiState.Success)?.data?.displayName
            ?.ifBlank { initialDisplayName }
            ?: initialDisplayName.ifBlank { "HR Manager" }
        viewModelScope.launch {
            val res = repository.clockIn(
                employeeName = currentName,
                workMode = workMode,
                note = note
            )
            emitFeedback(res, "Clocked in (${workMode.label})")
        }
    }

    fun clockOut(record: AttendanceRecord, note: String = record.note) {
        viewModelScope.launch {
            val res = repository.clockOut(record, note)
            emitFeedback(res, "Shift completed and logged")
        }
    }

    fun logManualShift(
        employeeName: String,
        dateKey: String,
        durationMinutes: Long,
        workMode: WorkMode,
        note: String
    ) {
        viewModelScope.launch {
            val res = repository.logManualShift(employeeName, dateKey, durationMinutes, workMode, note)
            emitFeedback(res, "Attendance shift logged")
        }
    }

    fun deleteAttendance(recordId: String) {
        viewModelScope.launch {
            val res = repository.deleteAttendance(recordId)
            emitFeedback(res, "Attendance entry removed")
        }
    }

    // --- EMPLOYEES ---

    fun addEmployee(
        employeeCode: String,
        fullName: String,
        email: String,
        phone: String,
        department: Department,
        roleTitle: String,
        workLocation: String,
        employmentStatus: EmploymentStatus,
        monthlySalaryCents: Long,
        joinDate: String
    ) {
        viewModelScope.launch {
            val res = repository.addEmployee(
                employeeCode = employeeCode,
                fullName = fullName,
                email = email,
                phone = phone,
                department = department,
                roleTitle = roleTitle,
                workLocation = workLocation,
                employmentStatus = employmentStatus,
                monthlySalaryCents = monthlySalaryCents,
                joinDate = joinDate
            )
            emitFeedback(res, "Added $fullName to directory")
        }
    }

    fun updateEmployee(
        employeeId: String,
        employeeCode: String,
        fullName: String,
        email: String,
        phone: String,
        department: Department,
        roleTitle: String,
        workLocation: String,
        employmentStatus: EmploymentStatus,
        monthlySalaryCents: Long,
        joinDate: String
    ) {
        viewModelScope.launch {
            val res = repository.updateEmployee(
                employeeId = employeeId,
                employeeCode = employeeCode,
                fullName = fullName,
                email = email,
                phone = phone,
                department = department,
                roleTitle = roleTitle,
                workLocation = workLocation,
                employmentStatus = employmentStatus,
                monthlySalaryCents = monthlySalaryCents,
                joinDate = joinDate
            )
            emitFeedback(res, "Updated $fullName")
        }
    }

    fun updateEmployeeStatus(employeeId: String, status: EmploymentStatus) {
        viewModelScope.launch {
            val res = repository.updateEmployeeStatus(employeeId, status)
            emitFeedback(res, "Status updated to ${status.label}")
        }
    }

    fun deleteEmployee(employeeId: String, fullName: String) {
        viewModelScope.launch {
            val res = repository.deleteEmployee(employeeId)
            emitFeedback(res, "Removed $fullName")
        }
    }

    // --- LEAVE REQUESTS ---

    fun submitLeaveRequest(
        employeeId: String,
        employeeName: String,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        daysCount: Long,
        reason: String
    ) {
        viewModelScope.launch {
            val res = repository.submitLeaveRequest(
                employeeId = employeeId,
                employeeName = employeeName,
                leaveType = leaveType,
                startDate = startDate,
                endDate = endDate,
                daysCount = daysCount,
                reason = reason
            )
            emitFeedback(res, "Leave request submitted")
        }
    }

    fun reviewLeaveRequest(requestId: String, decision: LeaveStatus, reviewerNote: String) {
        viewModelScope.launch {
            val res = repository.reviewLeaveRequest(requestId, decision, reviewerNote)
            emitFeedback(res, "Leave request ${decision.label.lowercase()}")
        }
    }

    fun deleteLeaveRequest(requestId: String) {
        viewModelScope.launch {
            val res = repository.deleteLeaveRequest(requestId)
            emitFeedback(res, "Leave request deleted")
        }
    }

    // --- PAYROLL ---

    fun addPayrollRecord(
        employeeId: String,
        employeeName: String,
        department: Department,
        payPeriod: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addPayrollRecord(
                employeeId = employeeId,
                employeeName = employeeName,
                department = department,
                payPeriod = payPeriod,
                baseSalaryCents = baseSalaryCents,
                bonusCents = bonusCents,
                deductionsCents = deductionsCents,
                notes = notes
            )
            emitFeedback(res, "Payslip draft created for $employeeName")
        }
    }

    fun generateMonthlyPayrollRun(payPeriod: String) {
        val currentEmployees = (employees.value as? UiState.Success)?.data.orEmpty()
        val existingPayroll = (payrollRecords.value as? UiState.Success)?.data.orEmpty()
        val activeStaff = currentEmployees.filter {
            it.statusEnum() == EmploymentStatus.ACTIVE || it.statusEnum() == EmploymentStatus.ON_LEAVE
        }
        val alreadyIncludedIds = existingPayroll
            .filter { it.payPeriod == payPeriod }
            .map { it.employeeId }
            .toSet()
        val toGenerate = activeStaff.filter { it.id !in alreadyIncludedIds }

        if (activeStaff.isEmpty()) {
            _events.tryEmit("Add active employees in People first to generate a payroll run")
            return
        }
        if (toGenerate.isEmpty()) {
            _events.tryEmit("All active employees already have payslips for $payPeriod")
            return
        }

        viewModelScope.launch {
            var created = 0
            for (emp in toGenerate) {
                val estimatedTaxCents = (emp.monthlySalaryCents * 18L) / 100L
                val result = repository.addPayrollRecord(
                    employeeId = emp.id,
                    employeeName = emp.fullName,
                    department = emp.departmentEnum(),
                    payPeriod = payPeriod,
                    baseSalaryCents = emp.monthlySalaryCents,
                    bonusCents = 0L,
                    deductionsCents = estimatedTaxCents,
                    notes = "Auto-generated monthly payroll ($payPeriod)"
                )
                if (result.isSuccess) created++
            }
            _events.tryEmit("Generated $created payslip${if (created == 1) "" else "s"} for $payPeriod")
        }
    }

    fun updateDraftPayroll(
        payrollId: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateDraftPayroll(
                payrollId = payrollId,
                baseSalaryCents = baseSalaryCents,
                bonusCents = bonusCents,
                deductionsCents = deductionsCents,
                notes = notes
            )
            emitFeedback(res, "Payslip draft updated")
        }
    }

    fun advancePayrollStatus(payrollId: String, nextStatus: PayrollStatus) {
        viewModelScope.launch {
            val res = repository.advancePayrollStatus(payrollId, nextStatus)
            emitFeedback(res, "Payslip marked as ${nextStatus.label}")
        }
    }

    fun deletePayrollRecord(payrollId: String) {
        viewModelScope.launch {
            val res = repository.deletePayrollRecord(payrollId)
            emitFeedback(res, "Payslip deleted")
        }
    }

    // --- ANNOUNCEMENTS ---

    fun postAnnouncement(title: String, body: String, priority: AnnouncementPriority) {
        val author = (workspaceProfile.value as? UiState.Success)?.data?.displayName
            ?.ifBlank { initialDisplayName }
            ?: initialDisplayName.ifBlank { "HR Team" }
        viewModelScope.launch {
            val res = repository.postAnnouncement(
                title = title,
                body = body,
                priority = priority,
                authorName = author
            )
            emitFeedback(res, "Announcement published")
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            val res = repository.deleteAnnouncement(announcementId)
            emitFeedback(res, "Announcement removed")
        }
    }

    // --- EMPLOYEE CHECK-INS ---

    fun checkInEmployee(
        employeeId: String,
        employeeName: String,
        designation: String,
        department: Department,
        workMode: WorkMode,
        note: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.checkInEmployee(
                employeeId = employeeId,
                employeeName = employeeName,
                designation = designation,
                department = department,
                workMode = workMode,
                note = note
            )
            emitFeedback(res, "$employeeName checked in (${workMode.label})")
        }
    }

    fun checkOutEmployee(
        checkInId: String,
        employeeName: String,
        note: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.checkOutEmployee(checkInId = checkInId, note = note)
            emitFeedback(res, "$employeeName checked out")
        }
    }

    fun deleteCheckIn(checkInId: String) {
        viewModelScope.launch {
            val res = repository.deleteCheckIn(checkInId)
            emitFeedback(res, "Check-in entry removed")
        }
    }

    // --- LEADS (CRM PIPELINE) ---

    fun addLead(
        fullName: String,
        companyName: String,
        email: String,
        phone: String,
        source: LeadSource,
        status: LeadStatus,
        priority: LeadPriority,
        estimatedValueCents: Long,
        assignedEmployeeId: String,
        assignedEmployeeName: String,
        nextFollowUpDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addLead(
                fullName = fullName,
                companyName = companyName,
                email = email,
                phone = phone,
                source = source,
                status = status,
                priority = priority,
                estimatedValueCents = estimatedValueCents,
                assignedEmployeeId = assignedEmployeeId,
                assignedEmployeeName = assignedEmployeeName,
                nextFollowUpDate = nextFollowUpDate,
                notes = notes
            )
            emitFeedback(res, "Added lead $fullName ($companyName)")
        }
    }

    fun updateLead(
        leadId: String,
        fullName: String,
        companyName: String,
        email: String,
        phone: String,
        source: LeadSource,
        status: LeadStatus,
        priority: LeadPriority,
        estimatedValueCents: Long,
        assignedEmployeeId: String,
        assignedEmployeeName: String,
        nextFollowUpDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateLead(
                leadId = leadId,
                fullName = fullName,
                companyName = companyName,
                email = email,
                phone = phone,
                source = source,
                status = status,
                priority = priority,
                estimatedValueCents = estimatedValueCents,
                assignedEmployeeId = assignedEmployeeId,
                assignedEmployeeName = assignedEmployeeName,
                nextFollowUpDate = nextFollowUpDate,
                notes = notes
            )
            emitFeedback(res, "Updated lead $fullName")
        }
    }

    fun updateLeadStatus(leadId: String, leadName: String, status: LeadStatus) {
        viewModelScope.launch {
            val res = repository.updateLeadStatus(leadId = leadId, status = status)
            emitFeedback(res, "$leadName moved to ${status.label}")
        }
    }

    fun deleteLead(leadId: String, leadName: String) {
        viewModelScope.launch {
            val res = repository.deleteLead(leadId)
            emitFeedback(res, "Removed lead $leadName")
        }
    }

    fun activeShiftFrom(records: List<AttendanceRecord>): AttendanceRecord? =
        records.firstOrNull { it.statusEnum() == AttendanceStatus.CLOCKED_IN }

    fun currentPeriodLabel(): String = HrmsFormatters.currentPayPeriod()

    private companion object {
        const val TAG = "HrmsViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
