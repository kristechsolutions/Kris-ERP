package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.Department
import com.example.data.Employee
import com.example.data.EmploymentStatus
import com.example.data.HrmsFormatters
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.SearchableEmployeeList
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(
    employeesState: UiState<List<Employee>>,
    onAddEmployee: (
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
    ) -> Unit,
    onUpdateEmployee: (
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
    ) -> Unit,
    onUpdateStatus: (String, EmploymentStatus) -> Unit,
    onDeleteEmployee: (String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDepartment by remember { mutableStateOf<Department?>(null) }
    var selectedEmployee by remember { mutableStateOf<Employee?>(null) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showAddForm by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedEmployee != null || showAddForm || editingEmployee != null) {
        when {
            editingEmployee != null -> editingEmployee = null
            showAddForm -> showAddForm = false
            selectedEmployee != null -> selectedEmployee = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_employee_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_employee))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = stringResource(R.string.employees_directory_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)
            )

            SearchableEmployeeList(
                employeesState = employeesState,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                selectedDepartment = selectedDepartment,
                onDepartmentChange = { selectedDepartment = it },
                onEmployeeClick = { selectedEmployee = it },
                onAddEmployeeClick = { showAddForm = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Employee Detail Bottom Sheet
    selectedEmployee?.let { emp ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedEmployee = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            EmployeeDetailSheetContent(
                employee = emp,
                onStatusChange = { newStatus ->
                    onUpdateStatus(emp.id, newStatus)
                    selectedEmployee = emp.copy(employmentStatus = newStatus.name)
                },
                onEdit = {
                    selectedEmployee = null
                    editingEmployee = emp
                },
                onDelete = {
                    onDeleteEmployee(emp.id, emp.fullName)
                    selectedEmployee = null
                }
            )
        }
    }

    if (showAddForm) {
        val nextCodeNumber = ((employeesState as? UiState.Success)?.data?.size ?: 0) + 101
        EmployeeFormDialog(
            initial = null,
            suggestedCode = "EMP-$nextCodeNumber",
            onDismiss = { showAddForm = false },
            onSave = { code, name, email, phone, dept, role, location, status, salaryCents, joinDate ->
                onAddEmployee(code, name, email, phone, dept, role, location, status, salaryCents, joinDate)
                showAddForm = false
            }
        )
    }

    editingEmployee?.let { emp ->
        EmployeeFormDialog(
            initial = emp,
            suggestedCode = emp.employeeCode,
            onDismiss = { editingEmployee = null },
            onSave = { code, name, email, phone, dept, role, location, status, salaryCents, joinDate ->
                onUpdateEmployee(emp.id, code, name, email, phone, dept, role, location, status, salaryCents, joinDate)
                editingEmployee = null
            }
        )
    }
}

@Composable
private fun EmployeeDetailSheetContent(
    employee: Employee,
    onStatusChange: (EmploymentStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(name = employee.fullName, department = employee.departmentEnum(), size = 56.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = employee.fullName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${employee.roleTitle} • ${employee.departmentEnum().label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${employee.employeeCode} • Joined ${employee.joinDate}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        DetailLine(icon = Icons.Rounded.Email, label = "Work Email", value = employee.email)
        if (employee.phone.isNotBlank()) {
            DetailLine(icon = Icons.Rounded.Phone, label = "Phone", value = employee.phone)
        }
        DetailLine(icon = Icons.Rounded.LocationOn, label = "Location", value = employee.workLocation)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Monthly Base Salary", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = HrmsFormatters.formatCurrencyCents(employee.monthlySalaryCents),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text("Employment Status", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EmploymentStatus.entries) { status ->
                FilterChip(
                    selected = employee.statusEnum() == status,
                    onClick = { onStatusChange(status) },
                    label = { Text(status.label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("delete_employee_button")
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_delete))
            }
            Button(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edit_employee_button")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_edit))
            }
        }
    }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun EmployeeFormDialog(
    initial: Employee?,
    suggestedCode: String,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var code by remember { mutableStateOf(initial?.employeeCode ?: suggestedCode) }
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var department by remember { mutableStateOf(initial?.departmentEnum() ?: Department.ENGINEERING) }
    var roleTitle by remember { mutableStateOf(initial?.roleTitle ?: "") }
    var workLocation by remember { mutableStateOf(initial?.workLocation ?: "Headquarters") }
    var status by remember { mutableStateOf(initial?.statusEnum() ?: EmploymentStatus.ACTIVE) }
    var salaryDollars by remember {
        mutableStateOf(
            if (initial != null) (initial.monthlySalaryCents / 100.0).let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } else "6500"
        )
    }
    var joinDate by remember { mutableStateOf(initial?.joinDate?.ifBlank { HrmsFormatters.todayDateKey() } ?: HrmsFormatters.todayDateKey()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Employee" else "Edit Employee") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorText = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; errorText = null },
                        label = { Text("Staff ID *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = salaryDollars,
                        onValueChange = { salaryDollars = it; errorText = null },
                        label = { Text("Monthly (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = roleTitle,
                    onValueChange = { roleTitle = it; errorText = null },
                    label = { Text("Designation / Role Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_role_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorText = null },
                    label = { Text("Work Email *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("employee_email_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = joinDate,
                        onValueChange = { joinDate = it },
                        label = { Text("Join Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = workLocation,
                    onValueChange = { workLocation = it; errorText = null },
                    label = { Text("Work Location *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Department", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Department.entries) { dept ->
                        FilterChip(
                            selected = department == dept,
                            onClick = { department = dept },
                            label = { Text(dept.label) }
                        )
                    }
                }

                Text("Status", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EmploymentStatus.entries) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanCode = code.trim()
                    val cleanRole = roleTitle.trim()
                    val cleanEmail = email.trim()
                    val cleanLoc = workLocation.trim()
                    val cleanJoin = joinDate.trim()
                    val salaryParsed = salaryDollars.trim().toDoubleOrNull()
                    when {
                        cleanName.length !in 2..80 -> errorText = "Full name must be 2 to 80 characters."
                        cleanCode.length !in 2..24 -> errorText = "Staff ID must be 2 to 24 characters."
                        cleanRole.length !in 2..80 -> errorText = "Role title must be 2 to 80 characters."
                        cleanEmail.length !in 3..120 || !cleanEmail.contains("@") -> errorText = "Enter a valid work email."
                        cleanLoc.length !in 1..60 -> errorText = "Work location is required."
                        cleanJoin.length !in 4..20 -> errorText = "Join date should be YYYY-MM-DD."
                        salaryParsed == null || salaryParsed < 0.0 || salaryParsed > 10_000_000.0 ->
                            errorText = "Enter a valid monthly salary amount."
                        else -> onSave(
                            cleanCode,
                            cleanName,
                            cleanEmail,
                            phone.trim().take(30),
                            department,
                            cleanRole,
                            cleanLoc,
                            status,
                            (salaryParsed * 100.0).roundToLong(),
                            cleanJoin
                        )
                    }
                },
                modifier = Modifier.testTag("employee_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
