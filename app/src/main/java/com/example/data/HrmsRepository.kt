package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HrmsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- OBSERVATION FLOWS ---

    fun observeWorkspaceProfile(userId: String): Flow<WorkspaceProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WorkspaceProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId); throw error }
        )
    }

    fun observeEmployees(userId: String): Flow<List<Employee>> = flow {
        val path = "users/$userId/employees"
        emitAll(
            userDoc(userId).collection("employees")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Employee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
        val path = "users/$userId/attendance"
        emitAll(
            userDoc(userId).collection("attendance")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.clockInMillis }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeLeaveRequests(userId: String): Flow<List<LeaveRequest>> = flow {
        val path = "users/$userId/leaveRequests"
        emitAll(
            userDoc(userId).collection("leaveRequests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observePayroll(userId: String): Flow<List<PayrollRecord>> = flow {
        val path = "users/$userId/payroll"
        emitAll(
            userDoc(userId).collection("payroll")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PayrollRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<PayrollRecord> { it.payPeriod }
                            .thenBy { it.employeeName.lowercase() }
                    )
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeAnnouncements(userId: String): Flow<List<Announcement>> = flow {
        val path = "users/$userId/announcements"
        emitAll(
            userDoc(userId).collection("announcements")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Announcement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeCheckIns(userId: String): Flow<List<EmployeeCheckIn>> = flow {
        val path = "users/$userId/checkIns"
        emitAll(
            userDoc(userId).collection("checkIns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EmployeeCheckIn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.checkInTimestamp?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeLeads(userId: String): Flow<List<Lead>> = flow {
        val path = "users/$userId/leads"
        emitAll(
            userDoc(userId).collection("leads")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Lead::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    private fun logFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- WORKSPACE PROFILE ---

    suspend fun registerWorkspaceProfile(
        displayName: String,
        email: String,
        organizationName: String,
        jobTitle: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "HR Manager" }.take(80)
            val safeEmail = email.trim().ifBlank { "hr@peopledesk.local" }.take(120)
            val safeOrg = organizationName.trim().ifBlank { "PeopleDesk HQ" }.take(80)
            val safeTitle = jobTitle.trim().ifBlank { "People Operations Lead" }.take(80)

            require(safeName.length in 1..80) { "Display name must be 1 to 80 characters." }
            require(safeEmail.length in 3..120) { "Email must be 3 to 120 characters." }
            require(safeOrg.length in 1..80) { "Organization name must be 1 to 80 characters." }
            require(safeTitle.length in 1..80) { "Job title must be 1 to 80 characters." }

            val docRef = userDoc(uid)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "organizationName" to safeOrg,
                    "jobTitle" to safeTitle,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "organizationName" to safeOrg,
                        "jobTitle" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceProfile(
        displayName: String,
        organizationName: String,
        jobTitle: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            val cleanOrg = organizationName.trim()
            val cleanTitle = jobTitle.trim()
            require(cleanName.length in 1..80) { "Display name must be 1 to 80 characters." }
            require(cleanOrg.length in 1..80) { "Organization name must be 1 to 80 characters." }
            require(cleanTitle.length in 1..80) { "Job title must be 1 to 80 characters." }

            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "organizationName" to cleanOrg,
                    "jobTitle" to cleanTitle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EMPLOYEES ---

    suspend fun addEmployee(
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/employees"
        return try {
            val uid = requireUserId()
            val code = employeeCode.trim()
            val name = fullName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phone.trim()
            val role = roleTitle.trim()
            val location = workLocation.trim()
            val joined = joinDate.trim()

            require(code.length in 2..24) { "Employee code must be 2 to 24 characters." }
            require(name.length in 2..80) { "Full name must be 2 to 80 characters." }
            require(cleanEmail.length in 3..120) { "Email must be 3 to 120 characters." }
            require(cleanPhone.length <= 30) { "Phone must be at most 30 characters." }
            require(role.length in 2..80) { "Role title must be 2 to 80 characters." }
            require(location.length in 1..60) { "Work location must be 1 to 60 characters." }
            require(monthlySalaryCents in 0L..1_000_000_000L) { "Salary is out of range." }
            require(joined.length in 4..20) { "Join date must be 4 to 20 characters." }

            val docRef = userDoc(uid).collection("employees").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeCode" to code,
                "fullName" to name,
                "email" to cleanEmail,
                "phone" to cleanPhone,
                "department" to department.name,
                "roleTitle" to role,
                "workLocation" to location,
                "employmentStatus" to employmentStatus.name,
                "monthlySalaryCents" to monthlySalaryCents,
                "joinDate" to joined,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployee(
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/employees/$employeeId"
        return try {
            val uid = requireUserId()
            require(employeeId.isNotBlank()) { "Employee ID is required." }
            val code = employeeCode.trim()
            val name = fullName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phone.trim()
            val role = roleTitle.trim()
            val location = workLocation.trim()
            val joined = joinDate.trim()

            require(code.length in 2..24) { "Employee code must be 2 to 24 characters." }
            require(name.length in 2..80) { "Full name must be 2 to 80 characters." }
            require(cleanEmail.length in 3..120) { "Email must be 3 to 120 characters." }
            require(cleanPhone.length <= 30) { "Phone must be at most 30 characters." }
            require(role.length in 2..80) { "Role title must be 2 to 80 characters." }
            require(location.length in 1..60) { "Work location must be 1 to 60 characters." }
            require(monthlySalaryCents in 0L..1_000_000_000L) { "Salary is out of range." }
            require(joined.length in 4..20) { "Join date must be 4 to 20 characters." }

            val docRef = userDoc(uid).collection("employees").document(employeeId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "employeeCode" to code,
                    "fullName" to name,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "department" to department.name,
                    "roleTitle" to role,
                    "workLocation" to location,
                    "employmentStatus" to employmentStatus.name,
                    "monthlySalaryCents" to monthlySalaryCents,
                    "joinDate" to joined,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployeeStatus(
        employeeId: String,
        status: EmploymentStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/employees/$employeeId"
        return try {
            val uid = requireUserId()
            require(employeeId.isNotBlank()) { "Employee ID is required." }
            val docRef = userDoc(uid).collection("employees").document(employeeId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "employmentStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(employeeId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/employees/$employeeId"
        return try {
            val uid = requireUserId()
            require(employeeId.isNotBlank()) { "Employee ID is required." }
            val docRef = userDoc(uid).collection("employees").document(employeeId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE ---

    suspend fun clockIn(
        employeeName: String,
        workMode: WorkMode,
        note: String = ""
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance"
        return try {
            val uid = requireUserId()
            val cleanName = employeeName.trim().ifBlank { "HR Manager" }.take(80)
            val cleanNote = note.trim().take(240)
            require(cleanName.length >= 2) { "Employee name must be at least 2 characters." }

            val docRef = userDoc(uid).collection("attendance").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeName" to cleanName,
                "dateKey" to HrmsFormatters.todayDateKey(),
                "clockInMillis" to System.currentTimeMillis(),
                "durationMinutes" to 0L,
                "workMode" to workMode.name,
                "status" to AttendanceStatus.CLOCKED_IN.name,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clockOut(
        record: AttendanceRecord,
        note: String = record.note
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance/${record.id}"
        return try {
            val uid = requireUserId()
            require(record.id.isNotBlank()) { "Attendance record ID is required." }
            val nowMillis = System.currentTimeMillis().coerceAtLeast(record.clockInMillis)
            val durationMins = ((nowMillis - record.clockInMillis) / 60_000L).coerceIn(0L, 1440L)
            val cleanNote = note.trim().take(240)

            val docRef = userDoc(uid).collection("attendance").document(record.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "clockOutMillis" to nowMillis,
                    "durationMinutes" to durationMins,
                    "status" to AttendanceStatus.COMPLETED.name,
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logManualShift(
        employeeName: String,
        dateKey: String,
        durationMinutes: Long,
        workMode: WorkMode,
        note: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance"
        return try {
            val uid = requireUserId()
            val cleanName = employeeName.trim()
            val cleanDate = dateKey.trim()
            val cleanNote = note.trim()
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanDate.length in 8..16) { "Date must be in YYYY-MM-DD format." }
            require(durationMinutes in 1L..1440L) { "Duration must be between 1 and 1440 minutes." }
            require(cleanNote.length <= 240) { "Note must be at most 240 characters." }

            val nowMillis = System.currentTimeMillis()
            val clockInMillis = (nowMillis - durationMinutes * 60_000L).coerceAtLeast(1L)

            val docRef = userDoc(uid).collection("attendance").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeName" to cleanName,
                "dateKey" to cleanDate,
                "clockInMillis" to clockInMillis,
                "clockOutMillis" to nowMillis,
                "durationMinutes" to durationMinutes,
                "workMode" to workMode.name,
                "status" to AttendanceStatus.COMPLETED.name,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendance(recordId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank()) { "Record ID is required." }
            val docRef = userDoc(uid).collection("attendance").document(recordId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LEAVE REQUESTS ---

    suspend fun submitLeaveRequest(
        employeeId: String,
        employeeName: String,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        daysCount: Long,
        reason: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leaveRequests"
        return try {
            val uid = requireUserId()
            val cleanName = employeeName.trim()
            val cleanStart = startDate.trim()
            val cleanEnd = endDate.trim()
            val cleanReason = reason.trim()
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanStart.length in 8..16) { "Start date must be YYYY-MM-DD." }
            require(cleanEnd.length in 8..16) { "End date must be YYYY-MM-DD." }
            require(daysCount in 1L..365L) { "Leave days must be between 1 and 365." }
            require(cleanReason.length in 2..400) { "Reason must be 2 to 400 characters." }

            val docRef = userDoc(uid).collection("leaveRequests").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeId" to employeeId.trim().take(128),
                "employeeName" to cleanName,
                "leaveType" to leaveType.name,
                "startDate" to cleanStart,
                "endDate" to cleanEnd,
                "daysCount" to daysCount,
                "reason" to cleanReason,
                "status" to LeaveStatus.PENDING.name,
                "reviewerNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewLeaveRequest(
        requestId: String,
        decision: LeaveStatus,
        reviewerNote: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leaveRequests/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "Leave request ID is required." }
            require(decision == LeaveStatus.APPROVED || decision == LeaveStatus.REJECTED) {
                "Decision must be APPROVED or REJECTED."
            }
            val cleanNote = reviewerNote.trim().take(240)
            val docRef = userDoc(uid).collection("leaveRequests").document(requestId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to decision.name,
                    "reviewerNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLeaveRequest(requestId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leaveRequests/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "Leave request ID is required." }
            val docRef = userDoc(uid).collection("leaveRequests").document(requestId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PAYROLL ---

    suspend fun addPayrollRecord(
        employeeId: String,
        employeeName: String,
        department: Department,
        payPeriod: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payroll"
        return try {
            val uid = requireUserId()
            val cleanEmpId = employeeId.trim().ifBlank { "manual" }.take(128)
            val cleanName = employeeName.trim()
            val cleanPeriod = payPeriod.trim()
            val cleanNotes = notes.trim().take(240)
            val netPayCents = baseSalaryCents + bonusCents - deductionsCents

            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanPeriod.length in 4..20) { "Pay period must be 4 to 20 characters." }
            require(baseSalaryCents in 0L..1_000_000_000L) { "Base salary is out of range." }
            require(bonusCents in 0L..1_000_000_000L) { "Bonus is out of range." }
            require(deductionsCents in 0L..1_000_000_000L) { "Deductions are out of range." }
            require(netPayCents in 0L..2_000_000_000L) { "Net pay cannot be negative." }

            val docRef = userDoc(uid).collection("payroll").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeId" to cleanEmpId,
                "employeeName" to cleanName,
                "department" to department.name,
                "payPeriod" to cleanPeriod,
                "baseSalaryCents" to baseSalaryCents,
                "bonusCents" to bonusCents,
                "deductionsCents" to deductionsCents,
                "netPayCents" to netPayCents,
                "status" to PayrollStatus.DRAFT.name,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDraftPayroll(
        payrollId: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payroll/$payrollId"
        return try {
            val uid = requireUserId()
            require(payrollId.isNotBlank()) { "Payroll ID is required." }
            val netPayCents = baseSalaryCents + bonusCents - deductionsCents
            require(baseSalaryCents in 0L..1_000_000_000L) { "Base salary is out of range." }
            require(bonusCents in 0L..1_000_000_000L) { "Bonus is out of range." }
            require(deductionsCents in 0L..1_000_000_000L) { "Deductions are out of range." }
            require(netPayCents in 0L..2_000_000_000L) { "Net pay cannot be negative." }

            val docRef = userDoc(uid).collection("payroll").document(payrollId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "baseSalaryCents" to baseSalaryCents,
                    "bonusCents" to bonusCents,
                    "deductionsCents" to deductionsCents,
                    "netPayCents" to netPayCents,
                    "notes" to notes.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advancePayrollStatus(
        payrollId: String,
        nextStatus: PayrollStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payroll/$payrollId"
        return try {
            val uid = requireUserId()
            require(payrollId.isNotBlank()) { "Payroll ID is required." }
            require(nextStatus == PayrollStatus.PROCESSING || nextStatus == PayrollStatus.PAID) {
                "Invalid target payroll status."
            }
            val docRef = userDoc(uid).collection("payroll").document(payrollId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePayrollRecord(payrollId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payroll/$payrollId"
        return try {
            val uid = requireUserId()
            require(payrollId.isNotBlank()) { "Payroll ID is required." }
            val docRef = userDoc(uid).collection("payroll").document(payrollId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---

    suspend fun postAnnouncement(
        title: String,
        body: String,
        priority: AnnouncementPriority,
        authorName: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/announcements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            val cleanAuthor = authorName.trim().ifBlank { "HR Team" }.take(80)
            require(cleanTitle.length in 2..120) { "Headline must be 2 to 120 characters." }
            require(cleanBody.length in 2..600) { "Message must be 2 to 600 characters." }
            require(cleanAuthor.length >= 2) { "Author name must be at least 2 characters." }

            val docRef = userDoc(uid).collection("announcements").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "body" to cleanBody,
                "priority" to priority.name,
                "authorName" to cleanAuthor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/announcements/$announcementId"
        return try {
            val uid = requireUserId()
            require(announcementId.isNotBlank()) { "Announcement ID is required." }
            val docRef = userDoc(uid).collection("announcements").document(announcementId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- EMPLOYEE CHECK-INS ---

    suspend fun checkInEmployee(
        employeeId: String,
        employeeName: String,
        designation: String,
        department: Department,
        workMode: WorkMode,
        note: String = ""
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkIns"
        return try {
            val uid = requireUserId()
            val cleanEmpId = employeeId.trim().ifBlank { "SELF" }.take(128)
            val cleanName = employeeName.trim().ifBlank { "HR Manager" }.take(80)
            val cleanDesignation = designation.trim().take(80)
            val cleanNote = note.trim().take(240)
            require(cleanEmpId.length in 1..128) { "Employee ID is required." }
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }

            val docRef = userDoc(uid).collection("checkIns").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "employeeId" to cleanEmpId,
                "employeeName" to cleanName,
                "designation" to cleanDesignation,
                "department" to department.name,
                "dateKey" to HrmsFormatters.todayDateKey(),
                "workMode" to workMode.name,
                "status" to CheckInStatus.CHECKED_IN.name,
                "checkInTimestamp" to FieldValue.serverTimestamp(),
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkOutEmployee(
        checkInId: String,
        note: String = ""
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkIns/$checkInId"
        return try {
            val uid = requireUserId()
            require(checkInId.isNotBlank()) { "Check-in ID is required." }
            val cleanNote = note.trim().take(240)

            val docRef = userDoc(uid).collection("checkIns").document(checkInId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to CheckInStatus.CHECKED_OUT.name,
                    "checkOutTimestamp" to FieldValue.serverTimestamp(),
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCheckIn(checkInId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkIns/$checkInId"
        return try {
            val uid = requireUserId()
            require(checkInId.isNotBlank()) { "Check-in ID is required." }
            val docRef = userDoc(uid).collection("checkIns").document(checkInId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LEADS (CRM PIPELINE) ---

    suspend fun addLead(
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leads"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanCompany = companyName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phone.trim()
            val cleanEmpId = assignedEmployeeId.trim().take(128)
            val cleanEmpName = assignedEmployeeName.trim().take(80)
            val cleanFollowUp = nextFollowUpDate.trim().take(20)
            val cleanNotes = notes.trim().take(600)
            val initialStatus = if (status in LeadStatus.creatableStages) status else LeadStatus.NEW

            require(cleanName.length in 2..80) { "Contact name must be 2 to 80 characters." }
            require(cleanCompany.length in 1..80) { "Company name must be 1 to 80 characters." }
            require(cleanEmail.length <= 120) { "Email must be at most 120 characters." }
            require(cleanPhone.length <= 30) { "Phone must be at most 30 characters." }
            require(estimatedValueCents in 0L..10_000_000_000L) { "Estimated value is out of range." }

            val docRef = userDoc(uid).collection("leads").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "fullName" to cleanName,
                "companyName" to cleanCompany,
                "email" to cleanEmail,
                "phone" to cleanPhone,
                "source" to source.name,
                "status" to initialStatus.name,
                "priority" to priority.name,
                "estimatedValueCents" to estimatedValueCents,
                "assignedEmployeeId" to cleanEmpId,
                "assignedEmployeeName" to cleanEmpName,
                "nextFollowUpDate" to cleanFollowUp,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLead(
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leads/$leadId"
        return try {
            val uid = requireUserId()
            require(leadId.isNotBlank()) { "Lead ID is required." }
            val cleanName = fullName.trim()
            val cleanCompany = companyName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phone.trim()
            val cleanEmpId = assignedEmployeeId.trim().take(128)
            val cleanEmpName = assignedEmployeeName.trim().take(80)
            val cleanFollowUp = nextFollowUpDate.trim().take(20)
            val cleanNotes = notes.trim().take(600)

            require(cleanName.length in 2..80) { "Contact name must be 2 to 80 characters." }
            require(cleanCompany.length in 1..80) { "Company name must be 1 to 80 characters." }
            require(cleanEmail.length <= 120) { "Email must be at most 120 characters." }
            require(cleanPhone.length <= 30) { "Phone must be at most 30 characters." }
            require(estimatedValueCents in 0L..10_000_000_000L) { "Estimated value is out of range." }

            val docRef = userDoc(uid).collection("leads").document(leadId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "companyName" to cleanCompany,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "source" to source.name,
                    "status" to status.name,
                    "priority" to priority.name,
                    "estimatedValueCents" to estimatedValueCents,
                    "assignedEmployeeId" to cleanEmpId,
                    "assignedEmployeeName" to cleanEmpName,
                    "nextFollowUpDate" to cleanFollowUp,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLeadStatus(
        leadId: String,
        status: LeadStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leads/$leadId"
        return try {
            val uid = requireUserId()
            require(leadId.isNotBlank()) { "Lead ID is required." }
            val docRef = userDoc(uid).collection("leads").document(leadId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLead(leadId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leads/$leadId"
        return try {
            val uid = requireUserId()
            require(leadId.isNotBlank()) { "Lead ID is required." }
            val docRef = userDoc(uid).collection("leads").document(leadId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
