package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Employee
import com.example.data.HrmsFormatters
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.WorkMode
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PeopleDeskThemeTokens
import com.example.ui.viewmodel.UiState

@Composable
fun TimeLeaveScreen(
    employeesState: UiState<List<Employee>>,
    leaveState: UiState<List<LeaveRequest>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    fallbackUserName: String,
    onSubmitLeave: (
        employeeId: String,
        employeeName: String,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        daysCount: Long,
        reason: String
    ) -> Unit,
    onReviewLeave: (String, LeaveStatus, String) -> Unit,
    onDeleteLeave: (String) -> Unit,
    onLogManualShift: (
        employeeName: String,
        dateKey: String,
        durationMinutes: Long,
        workMode: WorkMode,
        note: String
    ) -> Unit,
    onDeleteAttendance: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Leave, 1 = Attendance
    var statusFilter by remember { mutableStateOf<LeaveStatus?>(null) }
    var showLeaveForm by remember { mutableStateOf(false) }
    var showManualShiftForm by remember { mutableStateOf(false) }
    var reviewingLeave by remember { mutableStateOf<Pair<LeaveRequest, LeaveStatus>?>(null) }

    val employees = (employeesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showLeaveForm = true else showManualShiftForm = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag(if (selectedTab == 0) "request_leave_fab" else "log_shift_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (selectedTab == 0) {
                        stringResource(R.string.action_request_leave)
                    } else {
                        stringResource(R.string.action_log_shift)
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Time & Leave",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_leave_requests")
                    ) {
                        Text("Leave Requests")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_attendance_log")
                    ) {
                        Text("Attendance Log")
                    }
                }
            }

            if (selectedTab == 0) {
                LeaveRequestsContent(
                    leaveState = leaveState,
                    statusFilter = statusFilter,
                    onFilterChange = { statusFilter = it },
                    onOpenRequestForm = { showLeaveForm = true },
                    onApprove = { req -> reviewingLeave = req to LeaveStatus.APPROVED },
                    onReject = { req -> reviewingLeave = req to LeaveStatus.REJECTED },
                    onDelete = onDeleteLeave
                )
            } else {
                AttendanceLogContent(
                    attendanceState = attendanceState,
                    onOpenManualShiftForm = { showManualShiftForm = true },
                    onDelete = onDeleteAttendance
                )
            }
        }
    }

    if (showLeaveForm) {
        SubmitLeaveDialog(
            employees = employees,
            fallbackUserName = fallbackUserName,
            onDismiss = { showLeaveForm = false },
            onSubmit = { empId, empName, type, start, end, days, reason ->
                onSubmitLeave(empId, empName, type, start, end, days, reason)
                showLeaveForm = false
            }
        )
    }

    if (showManualShiftForm) {
        LogShiftDialog(
            employees = employees,
            fallbackUserName = fallbackUserName,
            onDismiss = { showManualShiftForm = false },
            onSave = { name, date, durationMins, mode, note ->
                onLogManualShift(name, date, durationMins, mode, note)
                showManualShiftForm = false
            }
        )
    }

    reviewingLeave?.let { (request, decision) ->
        ReviewLeaveDialog(
            request = request,
            decision = decision,
            onDismiss = { reviewingLeave = null },
            onConfirm = { note ->
                onReviewLeave(request.id, decision, note)
                reviewingLeave = null
            }
        )
    }
}

@Composable
private fun LeaveRequestsContent(
    leaveState: UiState<List<LeaveRequest>>,
    statusFilter: LeaveStatus?,
    onFilterChange: (LeaveStatus?) -> Unit,
    onOpenRequestForm: () -> Unit,
    onApprove: (LeaveRequest) -> Unit,
    onReject: (LeaveRequest) -> Unit,
    onDelete: (String) -> Unit
) {
    when (leaveState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(leaveState.message) }
        is UiState.Success -> {
            val allRequests = leaveState.data
            val approvedAnnual = allRequests
                .filter { it.statusEnum() == LeaveStatus.APPROVED && it.leaveTypeEnum() == LeaveType.ANNUAL }
                .sumOf { it.daysCount }
            val approvedSick = allRequests
                .filter { it.statusEnum() == LeaveStatus.APPROVED && it.leaveTypeEnum() == LeaveType.SICK }
                .sumOf { it.daysCount }
            val approvedPersonal = allRequests
                .filter { it.statusEnum() == LeaveStatus.APPROVED && it.leaveTypeEnum() == LeaveType.PERSONAL }
                .sumOf { it.daysCount }

            val filtered = remember(allRequests, statusFilter) {
                if (statusFilter == null) allRequests
                else allRequests.filter { it.statusEnum() == statusFilter }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            LeaveBalanceStat("Annual Used", "${approvedAnnual}d", "of ${LeaveType.ANNUAL.annualAllowanceDays}d")
                            LeaveBalanceStat("Sick Used", "${approvedSick}d", "of ${LeaveType.SICK.annualAllowanceDays}d")
                            LeaveBalanceStat("Personal Used", "${approvedPersonal}d", "of ${LeaveType.PERSONAL.annualAllowanceDays}d")
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { onFilterChange(null) },
                                label = { Text("All (${allRequests.size})") }
                            )
                        }
                        items(LeaveStatus.entries) { status ->
                            val count = allRequests.count { it.statusEnum() == status }
                            FilterChip(
                                selected = statusFilter == status,
                                onClick = { onFilterChange(if (statusFilter == status) null else status) },
                                label = { Text("${status.label} ($count)") }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.EventAvailable,
                            title = "No leave requests",
                            description = "Submit employee time-off requests and approve or reject them in one click.",
                            actionLabel = stringResource(R.string.action_request_leave),
                            onActionClick = onOpenRequestForm,
                            actionTestTag = "empty_request_leave_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { req ->
                        LeaveRequestCard(
                            request = req,
                            onApprove = { onApprove(req) },
                            onReject = { onReject(req) },
                            onDelete = { onDelete(req.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveBalanceStat(title: String, value: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LeaveRequestCard(
    request: LeaveRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val tone = when (request.statusEnum()) {
        LeaveStatus.PENDING -> BadgeTone.WARNING
        LeaveStatus.APPROVED -> BadgeTone.POSITIVE
        LeaveStatus.REJECTED -> BadgeTone.DANGER
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(request.employeeName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "${request.leaveTypeEnum().label} Leave • ${request.daysCount} day${if (request.daysCount == 1L) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(label = request.statusEnum().label, tone = tone)
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = "${request.startDate}  →  ${request.endDate}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = request.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (request.reviewerNote.isNotBlank()) {
                Text(
                    text = "Reviewer note: ${request.reviewerNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (request.statusEnum() == LeaveStatus.PENDING) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("reject_leave_${request.id}")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_reject))
                    }
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.positive),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("approve_leave_${request.id}")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_approve))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceLogContent(
    attendanceState: UiState<List<AttendanceRecord>>,
    onOpenManualShiftForm: () -> Unit,
    onDelete: (String) -> Unit
) {
    when (attendanceState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(attendanceState.message) }
        is UiState.Success -> {
            val records = attendanceState.data
            val totalMinutes = records.sumOf { it.durationMinutes }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total Recorded Hours", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    text = HrmsFormatters.formatDurationMinutes(totalMinutes),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "${records.size} shift${if (records.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (records.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Schedule,
                            title = "No attendance shifts logged",
                            description = "Clock in from Overview or log a completed shift manually.",
                            actionLabel = stringResource(R.string.action_log_shift),
                            onActionClick = onOpenManualShiftForm,
                            actionTestTag = "empty_log_shift_button"
                        )
                    }
                } else {
                    items(records, key = { it.id }) { record ->
                        AttendanceCard(record = record, onDelete = { onDelete(record.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceCard(
    record: AttendanceRecord,
    onDelete: () -> Unit
) {
    val isActive = record.statusEnum() == AttendanceStatus.CLOCKED_IN
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = record.dateKey,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge(
                        label = record.workModeEnum().label,
                        tone = BadgeTone.INFO
                    )
                    if (isActive) {
                        StatusBadge(label = "On Duty", tone = BadgeTone.WARNING)
                    }
                }
                Text(
                    text = record.employeeName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val timeRange = buildString {
                    append(HrmsFormatters.formatTimeMillis(record.clockInMillis))
                    append(" – ")
                    append(record.clockOutMillis?.let(HrmsFormatters::formatTimeMillis) ?: "Active")
                }
                Text(
                    text = timeRange,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.note.isNotBlank()) {
                    Text(record.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isActive) "LIVE" else HrmsFormatters.formatDurationMinutes(record.durationMinutes),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SubmitLeaveDialog(
    employees: List<Employee>,
    fallbackUserName: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, LeaveType, String, String, Long, String) -> Unit
) {
    var selectedEmployeeId by remember { mutableStateOf(employees.firstOrNull()?.id ?: "SELF") }
    var employeeName by remember {
        mutableStateOf(employees.firstOrNull()?.fullName ?: fallbackUserName.ifBlank { "HR Manager" })
    }
    var leaveType by remember { mutableStateOf(LeaveType.ANNUAL) }
    var startDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var endDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var daysText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Leave Request") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (employees.isNotEmpty()) {
                    Text("Select Employee", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(employees) { emp ->
                            FilterChip(
                                selected = selectedEmployeeId == emp.id,
                                onClick = {
                                    selectedEmployeeId = emp.id
                                    employeeName = emp.fullName
                                },
                                label = { Text(emp.fullName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = employeeName,
                    onValueChange = { employeeName = it; errorText = null },
                    label = { Text("Employee Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Leave Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LeaveType.entries) { type ->
                        FilterChip(
                            selected = leaveType == type,
                            onClick = { leaveType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it; errorText = null },
                        label = { Text("Start Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it; errorText = null },
                        label = { Text("End Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it; errorText = null },
                    label = { Text("Total Days *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; errorText = null },
                    label = { Text("Reason *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("leave_reason_input")
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = employeeName.trim()
                    val cleanStart = startDate.trim()
                    val cleanEnd = endDate.trim()
                    val days = daysText.trim().toLongOrNull()
                    val cleanReason = reason.trim()
                    when {
                        cleanName.length !in 2..80 -> errorText = "Employee name must be 2 to 80 characters."
                        cleanStart.length !in 8..16 || cleanEnd.length !in 8..16 -> errorText = "Use YYYY-MM-DD dates."
                        days == null || days !in 1L..365L -> errorText = "Days must be between 1 and 365."
                        cleanReason.length !in 2..400 -> errorText = "Reason must be 2 to 400 characters."
                        else -> onSubmit(selectedEmployeeId, cleanName, leaveType, cleanStart, cleanEnd, days, cleanReason)
                    }
                },
                modifier = Modifier.testTag("leave_submit_button")
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ReviewLeaveDialog(
    request: LeaveRequest,
    decision: LeaveStatus,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${decision.label} Leave Request") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${request.employeeName} • ${request.leaveTypeEnum().label} (${request.daysCount}d)",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reviewer note (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note.trim().take(240)) },
                modifier = Modifier.testTag("confirm_leave_review_button")
            ) {
                Text("Confirm ${decision.label}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun LogShiftDialog(
    employees: List<Employee>,
    fallbackUserName: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, WorkMode, String) -> Unit
) {
    var employeeName by remember {
        mutableStateOf(employees.firstOrNull()?.fullName ?: fallbackUserName.ifBlank { "HR Manager" })
    }
    var dateKey by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var hoursText by remember { mutableStateOf("8") }
    var workMode by remember { mutableStateOf(WorkMode.OFFICE) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Manual Shift") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = employeeName,
                    onValueChange = { employeeName = it; errorText = null },
                    label = { Text("Employee Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it; errorText = null },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it; errorText = null },
                        label = { Text("Hours") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkMode.entries.forEach { mode ->
                        FilterChip(
                            selected = workMode == mode,
                            onClick = { workMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Shift note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = employeeName.trim()
                    val cleanDate = dateKey.trim()
                    val hours = hoursText.trim().toDoubleOrNull()
                    val mins = hours?.let { (it * 60.0).toLong() }
                    when {
                        cleanName.length !in 2..80 -> errorText = "Employee name must be 2 to 80 characters."
                        cleanDate.length !in 8..16 -> errorText = "Use YYYY-MM-DD format."
                        mins == null || mins !in 1L..1440L -> errorText = "Hours must be between 0.1 and 24."
                        else -> onSave(cleanName, cleanDate, mins, workMode, note.trim().take(240))
                    }
                },
                modifier = Modifier.testTag("save_manual_shift_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
