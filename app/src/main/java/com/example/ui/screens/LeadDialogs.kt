package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Employee
import com.example.data.HrmsFormatters
import com.example.data.Lead
import com.example.data.LeadPriority
import com.example.data.LeadSource
import com.example.data.LeadStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PeopleDeskThemeTokens
import kotlin.math.roundToLong

internal fun leadStatusTone(status: LeadStatus): BadgeTone = when (status) {
    LeadStatus.NEW -> BadgeTone.INFO
    LeadStatus.CONTACTED -> BadgeTone.NEUTRAL
    LeadStatus.QUALIFIED -> BadgeTone.WARNING
    LeadStatus.PROPOSAL -> BadgeTone.WARNING
    LeadStatus.WON -> BadgeTone.POSITIVE
    LeadStatus.LOST -> BadgeTone.DANGER
}

internal fun leadPriorityTone(priority: LeadPriority): BadgeTone = when (priority) {
    LeadPriority.HOT -> BadgeTone.DANGER
    LeadPriority.WARM -> BadgeTone.WARNING
    LeadPriority.COLD -> BadgeTone.INFO
}

@Composable
internal fun LeadFormDialog(
    initialLead: Lead?,
    employees: List<Employee>,
    selfDisplayName: String,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val isEditing = initialLead != null
    var fullName by remember { mutableStateOf(initialLead?.fullName.orEmpty()) }
    var companyName by remember { mutableStateOf(initialLead?.companyName.orEmpty()) }
    var email by remember { mutableStateOf(initialLead?.email.orEmpty()) }
    var phone by remember { mutableStateOf(initialLead?.phone.orEmpty()) }
    var dealValueDollars by remember {
        mutableStateOf(
            if (initialLead != null && initialLead.estimatedValueCents > 0L) {
                (initialLead.estimatedValueCents / 100.0).let { amount ->
                    if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
                }
            } else ""
        )
    }
    var source by remember { mutableStateOf(initialLead?.sourceEnum() ?: LeadSource.WEBSITE) }
    var status by remember { mutableStateOf(initialLead?.statusEnum() ?: LeadStatus.NEW) }
    var priority by remember { mutableStateOf(initialLead?.priorityEnum() ?: LeadPriority.WARM) }
    var assignedId by remember { mutableStateOf(initialLead?.assignedEmployeeId ?: "SELF") }
    var assignedName by remember {
        mutableStateOf(
            initialLead?.assignedEmployeeName ?: selfDisplayName.ifBlank { "HR Manager" }
        )
    }
    var nextFollowUpDate by remember {
        mutableStateOf(initialLead?.nextFollowUpDate.orEmpty())
    }
    var notes by remember { mutableStateOf(initialLead?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableStages = if (isEditing) LeadStatus.entries else LeadStatus.creatableStages

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Lead" else "New Lead") },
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
                    label = { Text("Contact Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lead_name_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it; errorText = null },
                    label = { Text("Company / Account *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lead_company_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorText = null },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lead_email_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; errorText = null },
                        label = { Text("Phone") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lead_phone_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dealValueDollars,
                        onValueChange = { dealValueDollars = it; errorText = null },
                        label = { Text("Est. Value (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lead_value_input")
                    )
                    OutlinedTextField(
                        value = nextFollowUpDate,
                        onValueChange = { nextFollowUpDate = it; errorText = null },
                        label = { Text("Follow-up") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lead_followup_input")
                    )
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LeadPriority.entries.forEach { item ->
                        FilterChip(
                            selected = priority == item,
                            onClick = { priority = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                Text("Pipeline Stage", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableStages.forEach { stage ->
                        FilterChip(
                            selected = status == stage,
                            onClick = { status = stage },
                            label = { Text(stage.label) }
                        )
                    }
                }

                Text("Lead Source", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LeadSource.entries.forEach { src ->
                        FilterChip(
                            selected = source == src,
                            onClick = { source = src },
                            label = { Text(src.label) }
                        )
                    }
                }

                Text("Assign Owner", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = assignedId == "SELF",
                        onClick = {
                            assignedId = "SELF"
                            assignedName = selfDisplayName.ifBlank { "HR Manager" }
                        },
                        label = { Text("Myself") }
                    )
                    FilterChip(
                        selected = assignedId.isBlank(),
                        onClick = {
                            assignedId = ""
                            assignedName = ""
                        },
                        label = { Text(stringResource(R.string.leads_unassigned)) }
                    )
                    employees.forEach { emp ->
                        FilterChip(
                            selected = assignedId == emp.id,
                            onClick = {
                                assignedId = emp.id
                                assignedName = emp.fullName
                            },
                            label = { Text(emp.fullName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(600); errorText = null },
                    label = { Text("Qualification Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lead_notes_input")
                )

                errorText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanCompany = companyName.trim()
                    val cleanEmail = email.trim()
                    val cleanPhone = phone.trim()
                    val cleanFollowUp = nextFollowUpDate.trim()
                    val parsedDollars = dealValueDollars.trim().ifBlank { "0" }.toDoubleOrNull()
                    val valueCents = parsedDollars?.let { (it * 100.0).roundToLong() }

                    when {
                        cleanName.length !in 2..80 ->
                            errorText = "Contact name must be 2 to 80 characters."
                        cleanCompany.length !in 1..80 ->
                            errorText = "Company name must be 1 to 80 characters."
                        cleanEmail.length > 120 ->
                            errorText = "Email must be 120 characters or fewer."
                        cleanPhone.length > 30 ->
                            errorText = "Phone must be 30 characters or fewer."
                        valueCents == null || valueCents !in 0L..10_000_000_000L ->
                            errorText = "Enter a valid non-negative deal value."
                        cleanFollowUp.length > 20 ->
                            errorText = "Follow-up date is too long."
                        else -> onSave(
                            cleanName,
                            cleanCompany,
                            cleanEmail,
                            cleanPhone,
                            source,
                            status,
                            priority,
                            valueCents,
                            assignedId,
                            assignedName,
                            cleanFollowUp,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("lead_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LeadDetailSheet(
    lead: Lead,
    onDismiss: () -> Unit,
    onUpdateStage: (LeadStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val status = lead.statusEnum()
    val priority = lead.priorityEnum()
    val isWon = status == LeadStatus.WON
    val semantic = PeopleDeskThemeTokens.semantic

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InitialsAvatar(name = lead.fullName, size = 54.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lead.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = lead.companyName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusBadge(label = status.label, tone = leadStatusTone(status))
                    StatusBadge(label = priority.label, tone = leadPriorityTone(priority))
                }
            }

            // Deal Value Banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Estimated Deal Value",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(lead.estimatedValueCents),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    StatusBadge(label = lead.sourceEnum().label, tone = BadgeTone.INFO)
                }
            }

            if (isWon) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = semantic.positiveContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = semantic.positive,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.leads_won_locked_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.positive
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Move Pipeline Stage",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LeadStatus.entries.forEach { target ->
                            FilterChip(
                                selected = status == target,
                                onClick = {
                                    if (status != target) onUpdateStage(target)
                                },
                                label = { Text(target.label) },
                                modifier = Modifier.testTag("lead_detail_stage_${target.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Contact & Ownership Details
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LeadDetailRow(Icons.Rounded.Business, "Company", lead.companyName)
                if (lead.email.isNotBlank()) {
                    LeadDetailRow(Icons.Rounded.Email, "Email", lead.email)
                }
                if (lead.phone.isNotBlank()) {
                    LeadDetailRow(Icons.Rounded.Phone, "Phone", lead.phone)
                }
                LeadDetailRow(
                    Icons.Rounded.Person,
                    "Owner",
                    lead.assignedEmployeeName.ifBlank { stringResource(R.string.leads_unassigned) }
                )
                if (lead.nextFollowUpDate.isNotBlank()) {
                    LeadDetailRow(Icons.Rounded.CalendarMonth, "Next Follow-up", lead.nextFollowUpDate)
                }
            }

            if (lead.notes.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = lead.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("lead_detail_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_delete))
                }
                if (!isWon) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lead_detail_edit_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_edit))
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LeadDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
