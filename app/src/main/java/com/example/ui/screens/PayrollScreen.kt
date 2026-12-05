package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.HrmsFormatters
import com.example.data.PayrollRecord
import com.example.data.PayrollStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PeopleDeskThemeTokens
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToLong

@Composable
fun PayrollScreen(
    employeesState: UiState<List<Employee>>,
    payrollState: UiState<List<PayrollRecord>>,
    onGenerateRun: (String) -> Unit,
    onAddPayroll: (
        employeeId: String,
        employeeName: String,
        department: Department,
        payPeriod: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ) -> Unit,
    onUpdateDraft: (
        payrollId: String,
        baseSalaryCents: Long,
        bonusCents: Long,
        deductionsCents: Long,
        notes: String
    ) -> Unit,
    onAdvanceStatus: (String, PayrollStatus) -> Unit,
    onDeletePayroll: (String) -> Unit
) {
    val currentPeriod = remember { HrmsFormatters.currentPayPeriod() }
    var selectedPeriod by remember { mutableStateOf(currentPeriod) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingDraft by remember { mutableStateOf<PayrollRecord?>(null) }
    var viewingPayslip by remember { mutableStateOf<PayrollRecord?>(null) }

    val employees = (employeesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_payslip_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_payslip))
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payroll & Payslips",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = { onGenerateRun(selectedPeriod) },
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("generate_payroll_run_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_generate_payroll))
                    }
                }
            }

            when (payrollState) {
                is UiState.Loading -> LoadingPanel()
                is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(payrollState.message) }
                is UiState.Success -> {
                    val allPayrolls = payrollState.data
                    val periods = remember(allPayrolls, currentPeriod) {
                        (listOf(currentPeriod) + allPayrolls.map { it.payPeriod }).distinct().sortedDescending()
                    }
                    val periodPayrolls = remember(allPayrolls, selectedPeriod) {
                        allPayrolls.filter { it.payPeriod == selectedPeriod }
                    }

                    val totalNetCents = periodPayrolls.sumOf { it.netPayCents }
                    val paidCount = periodPayrolls.count { it.statusEnum() == PayrollStatus.PAID }
                    val draftCount = periodPayrolls.count { it.statusEnum() == PayrollStatus.DRAFT }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Pay Period Selector
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(periods) { period ->
                                    FilterChip(
                                        selected = selectedPeriod == period,
                                        onClick = { selectedPeriod = period },
                                        label = {
                                            Text(
                                                text = "Cycle $period",
                                                fontFamily = MonoFontFamily
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // Executive Summary Banner
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "TOTAL NET DISBURSEMENT ($selectedPeriod)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = HrmsFormatters.formatCurrencyCents(totalNetCents),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            text = "${periodPayrolls.size} payslips",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                        )
                                        Text(
                                            text = "$paidCount paid • $draftCount draft",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }

                        if (periodPayrolls.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    title = "No payslips for $selectedPeriod",
                                    description = "Tap Generate Run to auto-build payslips from active employees, or add a custom entry.",
                                    actionLabel = stringResource(R.string.action_generate_payroll),
                                    onActionClick = { onGenerateRun(selectedPeriod) },
                                    actionTestTag = "empty_generate_payroll_button"
                                )
                            }
                        } else {
                            items(periodPayrolls, key = { it.id }) { record ->
                                PayslipCard(
                                    record = record,
                                    onInspect = { viewingPayslip = record },
                                    onEditDraft = { editingDraft = record },
                                    onAdvanceStatus = { next -> onAdvanceStatus(record.id, next) },
                                    onDelete = { onDeletePayroll(record.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPayrollDialog(
            employees = employees,
            defaultPeriod = selectedPeriod,
            onDismiss = { showAddDialog = false },
            onSave = { empId, name, dept, period, base, bonus, deductions, notes ->
                onAddPayroll(empId, name, dept, period, base, bonus, deductions, notes)
                selectedPeriod = period
                showAddDialog = false
            }
        )
    }

    editingDraft?.let { draft ->
        EditPayrollDraftDialog(
            record = draft,
            onDismiss = { editingDraft = null },
            onSave = { base, bonus, deductions, notes ->
                onUpdateDraft(draft.id, base, bonus, deductions, notes)
                editingDraft = null
            }
        )
    }

    viewingPayslip?.let { slip ->
        PayslipBreakdownDialog(
            record = slip,
            onDismiss = { viewingPayslip = null }
        )
    }
}

@Composable
private fun PayslipCard(
    record: PayrollRecord,
    onInspect: () -> Unit,
    onEditDraft: () -> Unit,
    onAdvanceStatus: (PayrollStatus) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val status = record.statusEnum()
    val tone = when (status) {
        PayrollStatus.DRAFT -> BadgeTone.NEUTRAL
        PayrollStatus.PROCESSING -> BadgeTone.WARNING
        PayrollStatus.PAID -> BadgeTone.POSITIVE
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.employeeName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "${record.departmentEnum().label} • ${record.payPeriod}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = status.label, tone = tone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniFigure("Base", HrmsFormatters.formatCurrencyCents(record.baseSalaryCents))
                MiniFigure("Bonus", "+${HrmsFormatters.formatCurrencyCents(record.bonusCents)}")
                MiniFigure("Deductions", "-${HrmsFormatters.formatCurrencyCents(record.deductionsCents)}")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Net Pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = HrmsFormatters.formatCurrencyCents(record.netPayCents),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (status == PayrollStatus.DRAFT) {
                        IconButton(onClick = onEditDraft, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_item), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = { onAdvanceStatus(PayrollStatus.PROCESSING) },
                            modifier = Modifier.height(40.dp).testTag("process_payroll_${record.id}")
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Process")
                        }
                    } else if (status == PayrollStatus.PROCESSING) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = { onAdvanceStatus(PayrollStatus.PAID) },
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.positive),
                            modifier = Modifier.height(40.dp).testTag("mark_paid_${record.id}")
                        ) {
                            Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Paid")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniFigure(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PayslipBreakdownDialog(
    record: PayrollRecord,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payslip Breakdown") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(record.employeeName, style = MaterialTheme.typography.titleMedium)
                Text("${record.departmentEnum().label} • Period ${record.payPeriod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                BreakdownRow("Base Salary", HrmsFormatters.formatCurrencyCents(record.baseSalaryCents))
                BreakdownRow("Bonus / Allowances", "+${HrmsFormatters.formatCurrencyCents(record.bonusCents)}")
                BreakdownRow("Tax & Deductions", "-${HrmsFormatters.formatCurrencyCents(record.deductionsCents)}")
                HorizontalDivider()
                BreakdownRow("Net Disbursement", HrmsFormatters.formatCurrencyCents(record.netPayCents), bold = true)
                if (record.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Notes: ${record.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun BreakdownRow(label: String, amount: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = amount,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium).copy(
                fontFamily = MonoFontFamily,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AddPayrollDialog(
    employees: List<Employee>,
    defaultPeriod: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Department, String, Long, Long, Long, String) -> Unit
) {
    val first = employees.firstOrNull()
    var employeeId by remember { mutableStateOf(first?.id ?: "manual") }
    var employeeName by remember { mutableStateOf(first?.fullName ?: "") }
    var department by remember { mutableStateOf(first?.departmentEnum() ?: Department.ENGINEERING) }
    var payPeriod by remember { mutableStateOf(defaultPeriod) }
    var baseDollars by remember {
        mutableStateOf(first?.let { (it.monthlySalaryCents / 100.0).toLong().toString() } ?: "6000")
    }
    var bonusDollars by remember { mutableStateOf("0") }
    var deductionsDollars by remember { mutableStateOf("1000") }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Payslip Draft") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (employees.isNotEmpty()) {
                    Text("Pick Employee", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(employees) { emp ->
                            FilterChip(
                                selected = employeeId == emp.id,
                                onClick = {
                                    employeeId = emp.id
                                    employeeName = emp.fullName
                                    department = emp.departmentEnum()
                                    baseDollars = (emp.monthlySalaryCents / 100L).toString()
                                    deductionsDollars = ((emp.monthlySalaryCents * 18L) / 10000L).toString()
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
                OutlinedTextField(
                    value = payPeriod,
                    onValueChange = { payPeriod = it; errorText = null },
                    label = { Text("Pay Period (YYYY-MM) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseDollars,
                    onValueChange = { baseDollars = it; errorText = null },
                    label = { Text("Base Salary (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bonusDollars,
                        onValueChange = { bonusDollars = it; errorText = null },
                        label = { Text("Bonus (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deductionsDollars,
                        onValueChange = { deductionsDollars = it; errorText = null },
                        label = { Text("Deductions (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Memo (optional)") },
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
                    val cleanPeriod = payPeriod.trim()
                    val base = baseDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    val bonus = bonusDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    val ded = deductionsDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    when {
                        cleanName.length !in 2..80 -> errorText = "Employee name must be 2 to 80 characters."
                        cleanPeriod.length !in 4..20 -> errorText = "Pay period must be 4 to 20 characters."
                        base == null || base < 0L -> errorText = "Enter valid base salary."
                        bonus == null || bonus < 0L -> errorText = "Enter valid bonus."
                        ded == null || ded < 0L -> errorText = "Enter valid deductions."
                        base + bonus - ded < 0L -> errorText = "Deductions cannot exceed gross pay."
                        else -> onSave(employeeId, cleanName, department, cleanPeriod, base, bonus, ded, notes.trim().take(240))
                    }
                },
                modifier = Modifier.testTag("save_payslip_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun EditPayrollDraftDialog(
    record: PayrollRecord,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Long, String) -> Unit
) {
    var baseDollars by remember { mutableStateOf((record.baseSalaryCents / 100.0).toLong().toString()) }
    var bonusDollars by remember { mutableStateOf((record.bonusCents / 100.0).toLong().toString()) }
    var deductionsDollars by remember { mutableStateOf((record.deductionsCents / 100.0).toLong().toString()) }
    var notes by remember { mutableStateOf(record.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Draft: ${record.employeeName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = baseDollars,
                    onValueChange = { baseDollars = it; errorText = null },
                    label = { Text("Base Salary (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bonusDollars,
                    onValueChange = { bonusDollars = it; errorText = null },
                    label = { Text("Bonus (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deductionsDollars,
                    onValueChange = { deductionsDollars = it; errorText = null },
                    label = { Text("Deductions (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Memo") },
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
                    val base = baseDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    val bonus = bonusDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    val ded = deductionsDollars.trim().toDoubleOrNull()?.times(100.0)?.roundToLong()
                    when {
                        base == null || base < 0L -> errorText = "Enter valid base salary."
                        bonus == null || bonus < 0L -> errorText = "Enter valid bonus."
                        ded == null || ded < 0L -> errorText = "Enter valid deductions."
                        base + bonus - ded < 0L -> errorText = "Net pay cannot be negative."
                        else -> onSave(base, bonus, ded, notes.trim().take(240))
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
