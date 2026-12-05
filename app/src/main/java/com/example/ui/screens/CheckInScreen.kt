package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CheckInStatus
import com.example.data.Department
import com.example.data.Employee
import com.example.data.EmployeeCheckIn
import com.example.data.HrmsFormatters
import com.example.data.WorkMode
import com.example.data.WorkspaceProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PeopleDeskThemeTokens
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private enum class CheckInFilter(val labelRes: Int, val testTag: String) {
    ALL(R.string.checkin_filter_all, "checkin_filter_all"),
    ACTIVE(R.string.checkin_filter_active, "checkin_filter_active"),
    COMPLETED(R.string.checkin_filter_completed, "checkin_filter_completed"),
    TODAY(R.string.checkin_filter_today, "checkin_filter_today")
}

private data class CheckInCandidate(
    val id: String,
    val name: String,
    val designation: String,
    val department: Department,
    val isSelf: Boolean = false
)

@Composable
fun CheckInScreen(
    profileState: UiState<WorkspaceProfile?>,
    employeesState: UiState<List<Employee>>,
    checkInsState: UiState<List<EmployeeCheckIn>>,
    fallbackUserName: String,
    onCheckIn: (
        employeeId: String,
        employeeName: String,
        designation: String,
        department: Department,
        workMode: WorkMode,
        note: String
    ) -> Unit,
    onCheckOut: (checkInId: String, employeeName: String, note: String) -> Unit,
    onDeleteCheckIn: (checkInId: String) -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val allCheckIns = (checkInsState as? UiState.Success)?.data.orEmpty()

    val selfName = profile?.displayName?.ifBlank { fallbackUserName }
        ?: fallbackUserName.ifBlank { "HR Manager" }
    val selfTitle = profile?.jobTitle?.ifBlank { "HR Manager" } ?: "HR Manager"

    val candidates = remember(selfName, selfTitle, employees) {
        buildList {
            add(
                CheckInCandidate(
                    id = "SELF",
                    name = selfName,
                    designation = selfTitle,
                    department = Department.PEOPLE,
                    isSelf = true
                )
            )
            employees.forEach { emp ->
                add(
                    CheckInCandidate(
                        id = emp.id,
                        name = emp.fullName,
                        designation = emp.roleTitle,
                        department = emp.departmentEnum()
                    )
                )
            }
        }
    }

    var selectedCandidateId by rememberSaveable { mutableStateOf("SELF") }
    var selectedWorkModeName by rememberSaveable { mutableStateOf(WorkMode.OFFICE.name) }
    var selectedFilterName by rememberSaveable { mutableStateOf(CheckInFilter.ALL.name) }
    var noteInput by rememberSaveable { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val selectedCandidate = candidates.firstOrNull { it.id == selectedCandidateId } ?: candidates.first()
    val selectedWorkMode = WorkMode.fromRaw(selectedWorkModeName)
    val selectedFilter = CheckInFilter.entries.firstOrNull { it.name == selectedFilterName } ?: CheckInFilter.ALL

    val activeCheckInsByEmployee = remember(allCheckIns) {
        allCheckIns
            .filter { it.statusEnum() == CheckInStatus.CHECKED_IN }
            .associateBy { it.employeeId }
    }
    val selectedActiveCheckIn = activeCheckInsByEmployee[selectedCandidate.id]

    LaunchedEffect(selectedCandidate.id, selectedActiveCheckIn?.id) {
        noteInput = selectedActiveCheckIn?.note.orEmpty()
    }

    val todayKey = remember(nowMillis / 60_000L) { HrmsFormatters.todayDateKey() }
    val activeCount = allCheckIns.count { it.statusEnum() == CheckInStatus.CHECKED_IN }
    val checkedOutTodayCount = allCheckIns.count {
        it.dateKey == todayKey && it.statusEnum() == CheckInStatus.CHECKED_OUT
    }
    val totalTodayCount = allCheckIns.count { it.dateKey == todayKey }

    val filteredCheckIns = remember(allCheckIns, selectedFilter, todayKey) {
        when (selectedFilter) {
            CheckInFilter.ALL -> allCheckIns
            CheckInFilter.ACTIVE -> allCheckIns.filter { it.statusEnum() == CheckInStatus.CHECKED_IN }
            CheckInFilter.COMPLETED -> allCheckIns.filter { it.statusEnum() == CheckInStatus.CHECKED_OUT }
            CheckInFilter.TODAY -> allCheckIns.filter { it.dateKey == todayKey }
        }
    }

    val liveClockLabel = remember(nowMillis) {
        SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMillis))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("checkin_screen_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Live Clock
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.checkin_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.checkin_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = liveClockLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Summary KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    title = stringResource(R.string.checkin_metric_active),
                    value = activeCount.toString(),
                    subtitle = if (activeCount == 1) "1 person on duty" else "$activeCount people on duty",
                    icon = Icons.Rounded.HowToReg,
                    tone = BadgeTone.POSITIVE,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = stringResource(R.string.checkin_metric_completed_today),
                    value = checkedOutTodayCount.toString(),
                    subtitle = "$totalTodayCount logged today",
                    icon = Icons.Rounded.TaskAlt,
                    tone = BadgeTone.INFO,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Interactive Check-In / Check-Out Desk Card
        item {
            CheckInDeskCard(
                candidates = candidates,
                selectedCandidate = selectedCandidate,
                activeCheckInsByEmployee = activeCheckInsByEmployee,
                selectedActiveCheckIn = selectedActiveCheckIn,
                selectedWorkMode = selectedWorkMode,
                noteInput = noteInput,
                nowMillis = nowMillis,
                onSelectCandidate = { selectedCandidateId = it },
                onSelectWorkMode = { selectedWorkModeName = it.name },
                onNoteChanged = { noteInput = it.take(240) },
                onPrimaryAction = {
                    val active = selectedActiveCheckIn
                    if (active != null) {
                        onCheckOut(active.id, active.employeeName, noteInput.trim())
                        noteInput = ""
                    } else {
                        onCheckIn(
                            selectedCandidate.id,
                            selectedCandidate.name,
                            selectedCandidate.designation,
                            selectedCandidate.department,
                            selectedWorkMode,
                            noteInput.trim()
                        )
                        noteInput = ""
                    }
                }
            )
        }

        // Section Header + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = stringResource(R.string.checkin_log_section))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CheckInFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilterName = filter.name },
                            label = { Text(stringResource(filter.labelRes)) },
                            modifier = Modifier.testTag(filter.testTag)
                        )
                    }
                }
            }
        }

        // Check-Ins Feed State
        when (checkInsState) {
            is UiState.Loading -> {
                item { LoadingPanel() }
            }
            is UiState.Error -> {
                item { InlineErrorBanner(message = checkInsState.message) }
            }
            is UiState.Success -> {
                if (allCheckIns.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.HowToReg,
                            title = stringResource(R.string.checkin_empty_title),
                            description = stringResource(R.string.checkin_empty_description)
                        )
                    }
                } else if (filteredCheckIns.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Schedule,
                            title = stringResource(R.string.checkin_no_matches_title),
                            description = stringResource(R.string.checkin_no_matches_description),
                            actionLabel = stringResource(R.string.checkin_filter_all),
                            onActionClick = { selectedFilterName = CheckInFilter.ALL.name },
                            actionTestTag = "checkin_reset_filter_button"
                        )
                    }
                } else {
                    items(filteredCheckIns, key = { it.id }) { record ->
                        CheckInRecordCard(
                            record = record,
                            onQuickCheckOut = {
                                onCheckOut(record.id, record.employeeName, record.note)
                            },
                            onDelete = { onDeleteCheckIn(record.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CheckInDeskCard(
    candidates: List<CheckInCandidate>,
    selectedCandidate: CheckInCandidate,
    activeCheckInsByEmployee: Map<String, EmployeeCheckIn>,
    selectedActiveCheckIn: EmployeeCheckIn?,
    selectedWorkMode: WorkMode,
    noteInput: String,
    nowMillis: Long,
    onSelectCandidate: (String) -> Unit,
    onSelectWorkMode: (WorkMode) -> Unit,
    onNoteChanged: (String) -> Unit,
    onPrimaryAction: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val isCheckedIn = selectedActiveCheckIn != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checkin_desk_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.checkin_desk_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusBadge(
                    label = if (isCheckedIn) {
                        CheckInStatus.CHECKED_IN.label
                    } else {
                        "Ready"
                    },
                    tone = if (isCheckedIn) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                )
            }

            // Employee Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.checkin_select_employee),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    candidates.forEach { candidate ->
                        val isActive = activeCheckInsByEmployee.containsKey(candidate.id)
                        val isSelected = candidate.id == selectedCandidate.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectCandidate(candidate.id) },
                            label = {
                                Text(
                                    text = if (candidate.isSelf) {
                                        "${stringResource(R.string.checkin_myself_label)} (${candidate.name})"
                                    } else {
                                        candidate.name
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = if (isActive) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(semantic.positive)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("checkin_employee_chip_${candidate.id}")
                        )
                    }
                }
            }

            // Active status banner or Work Mode picker
            if (selectedActiveCheckIn != null) {
                val startMillis = selectedActiveCheckIn.checkInTimestamp?.toDate()?.time ?: nowMillis
                val elapsed = HrmsFormatters.formatElapsedSeconds(nowMillis - startMillis)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = semantic.positiveContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedActiveCheckIn.employeeName} is checked in",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = semantic.positive
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Since ${HrmsFormatters.formatTimeOnly(selectedActiveCheckIn.checkInTimestamp)} • ${selectedActiveCheckIn.workModeEnum().label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.positive
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = elapsed,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = semantic.positive
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.checkin_work_mode_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WorkMode.entries.forEach { mode ->
                            val icon = when (mode) {
                                WorkMode.OFFICE -> Icons.Rounded.Business
                                WorkMode.REMOTE -> Icons.Rounded.HomeWork
                                WorkMode.FIELD -> Icons.Rounded.Place
                            }
                            FilterChip(
                                selected = selectedWorkMode == mode,
                                onClick = { onSelectWorkMode(mode) },
                                label = { Text(mode.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("checkin_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Optional Note
            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteChanged,
                label = { Text(stringResource(R.string.checkin_note_label)) },
                placeholder = { Text(stringResource(R.string.checkin_note_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkin_note_input")
            )

            // Primary Check-In / Check-Out CTA
            Button(
                onClick = onPrimaryAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCheckedIn) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (isCheckedIn) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("checkin_primary_action_button")
            ) {
                Icon(
                    imageVector = if (isCheckedIn) {
                        Icons.AutoMirrored.Rounded.Logout
                    } else {
                        Icons.AutoMirrored.Rounded.Login
                    },
                    contentDescription = if (isCheckedIn) {
                        stringResource(R.string.cd_check_out_action)
                    } else {
                        stringResource(R.string.cd_check_in_action)
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isCheckedIn) {
                        stringResource(R.string.checkin_action_out)
                    } else {
                        stringResource(R.string.checkin_action_in)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun CheckInRecordCard(
    record: EmployeeCheckIn,
    onQuickCheckOut: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val status = record.statusEnum()
    val isActive = status == CheckInStatus.CHECKED_IN
    val durationLabel = HrmsFormatters.formatTimestampDuration(
        record.checkInTimestamp,
        record.checkOutTimestamp
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checkin_card_${record.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InitialsAvatar(
                    name = record.employeeName,
                    department = record.departmentEnum(),
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.employeeName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        if (record.designation.isNotBlank()) {
                            append(record.designation)
                            append(" • ")
                        }
                        append(record.workModeEnum().label)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    label = status.label,
                    tone = if (isActive) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                )
            }

            // Timestamp strip
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.checkin_in_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = HrmsFormatters.formatTimestamp(record.checkInTimestamp),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = stringResource(R.string.checkin_out_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isActive) {
                                stringResource(R.string.checkin_active_now)
                            } else {
                                HrmsFormatters.formatTimestamp(record.checkOutTimestamp)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (isActive) semantic.positive else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isActive) {
                    FilledTonalButton(
                        onClick = onQuickCheckOut,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("checkin_card_checkout_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.checkin_action_out_short))
                    }
                } else {
                    Text(
                        text = durationLabel?.let { "Duration: $it" } ?: record.dateKey,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("checkin_card_delete_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
