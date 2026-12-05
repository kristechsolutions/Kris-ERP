package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CrmActivityType
import com.example.data.CrmCustomer
import com.example.data.CrmCustomerStatus
import com.example.data.CrmDealStage
import com.example.data.CrmIndustry
import com.example.data.CrmTier
import com.example.data.HrmsFormatters
import com.example.data.Lead

@Composable
fun CrmCustomerFormDialog(
    initial: CrmCustomer? = null,
    leads: List<Lead>,
    defaultOwner: String,
    onDismiss: () -> Unit,
    onSave: (
        accountName: String,
        contactName: String,
        email: String,
        phone: String,
        industry: CrmIndustry,
        tier: CrmTier,
        status: CrmCustomerStatus,
        lifetimeValueCents: Long,
        ownerName: String,
        notes: String
    ) -> Unit
) {
    var accountName by remember { mutableStateOf(initial?.accountName ?: "") }
    var contactName by remember { mutableStateOf(initial?.contactName ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var industry by remember { mutableStateOf(initial?.industryEnum() ?: CrmIndustry.TECHNOLOGY) }
    var tier by remember { mutableStateOf(initial?.tierEnum() ?: CrmTier.SMB) }
    var status by remember { mutableStateOf(initial?.statusEnum() ?: CrmCustomerStatus.ACTIVE) }
    var ltvDollars by remember {
        mutableStateOf(
            if (initial != null && initial.lifetimeValueCents > 0) (initial.lifetimeValueCents / 100.0).toString() else ""
        )
    }
    var ownerName by remember { mutableStateOf(initial?.ownerName?.ifBlank { defaultOwner } ?: defaultOwner) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add CRM Customer" else "Edit Customer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null && leads.isNotEmpty()) {
                    Text(
                        text = "Quick-fill from Lead",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(leads.take(8), key = { it.id }) { lead ->
                            FilterChip(
                                selected = accountName == lead.companyName,
                                onClick = {
                                    accountName = lead.companyName
                                    contactName = lead.fullName
                                    email = lead.email
                                    phone = lead.phone
                                    if (lead.estimatedValueCents > 0) {
                                        ltvDollars = (lead.estimatedValueCents / 100.0).toString()
                                    }
                                    errorText = null
                                },
                                label = { Text(lead.companyName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it; errorText = null },
                    label = { Text("Account / Company Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("crm_customer_account_input")
                )
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it; errorText = null },
                    label = { Text("Primary Contact Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("crm_customer_contact_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ltvDollars,
                    onValueChange = { ltvDollars = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Lifetime Value (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Industry", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CrmIndustry.entries) { ind ->
                        FilterChip(selected = industry == ind, onClick = { industry = ind }, label = { Text(ind.label) })
                    }
                }
                Text("Account Tier", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CrmTier.entries) { t ->
                        FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.label) })
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CrmCustomerStatus.entries) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Account Owner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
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
                    val cleanAccount = accountName.trim()
                    val cleanContact = contactName.trim()
                    val ltvCents = ((ltvDollars.toDoubleOrNull() ?: 0.0) * 100).toLong().coerceAtLeast(0L)
                    when {
                        cleanAccount.length !in 2..100 -> errorText = "Account name must be 2 to 100 characters."
                        cleanContact.length !in 2..80 -> errorText = "Contact name must be 2 to 80 characters."
                        else -> onSave(
                            cleanAccount, cleanContact, email.trim(), phone.trim(),
                            industry, tier, status, ltvCents, ownerName.trim(), notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("crm_customer_save_button")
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
fun CrmDealFormDialog(
    customers: List<CrmCustomer>,
    defaultOwner: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        customerId: String,
        customerName: String,
        stage: CrmDealStage,
        valueCents: Long,
        probabilityPercent: Int,
        expectedCloseDate: String,
        ownerName: String,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(CrmDealStage.DISCOVERY) }
    var valueDollars by remember { mutableStateOf("") }
    var expectedCloseDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var ownerName by remember { mutableStateOf(defaultOwner) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val openStages = remember {
        listOf(
            CrmDealStage.DISCOVERY,
            CrmDealStage.QUALIFICATION,
            CrmDealStage.PROPOSAL,
            CrmDealStage.NEGOTIATION
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Sales Deal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customers.isNotEmpty()) {
                    Text("Pick Customer Account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customers, key = { it.id }) { cust ->
                            FilterChip(
                                selected = customerId == cust.id,
                                onClick = {
                                    customerId = cust.id
                                    customerName = cust.accountName
                                    errorText = null
                                },
                                label = { Text(cust.accountName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Deal Title") },
                    placeholder = { Text("e.g. Annual Enterprise License") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("crm_deal_title_input")
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; errorText = null },
                    label = { Text("Customer / Account Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = valueDollars,
                    onValueChange = { valueDollars = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Deal Value (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Initial Stage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(openStages) { st ->
                        FilterChip(
                            selected = stage == st,
                            onClick = { stage = st },
                            label = { Text("${st.label} (${st.defaultProbability}%)") }
                        )
                    }
                }
                OutlinedTextField(
                    value = expectedCloseDate,
                    onValueChange = { expectedCloseDate = it },
                    label = { Text("Expected Close Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Deal Owner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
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
                    val cleanTitle = title.trim()
                    val cleanCustomer = customerName.trim()
                    val valueCents = ((valueDollars.toDoubleOrNull() ?: 0.0) * 100).toLong().coerceAtLeast(0L)
                    when {
                        cleanTitle.length !in 2..120 -> errorText = "Deal title must be 2 to 120 characters."
                        cleanCustomer.length !in 2..100 -> errorText = "Customer name must be 2 to 100 characters."
                        else -> onSave(
                            cleanTitle, customerId, cleanCustomer, stage, valueCents,
                            stage.defaultProbability, expectedCloseDate.trim(), ownerName.trim(), notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("crm_deal_save_button")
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
fun CrmActivityFormDialog(
    customers: List<CrmCustomer>,
    defaultOwner: String,
    onDismiss: () -> Unit,
    onSave: (
        activityType: CrmActivityType,
        subject: String,
        relatedEntityName: String,
        dueDate: String,
        ownerName: String,
        notes: String
    ) -> Unit
) {
    var activityType by remember { mutableStateOf(CrmActivityType.CALL) }
    var subject by remember { mutableStateOf("") }
    var relatedEntityName by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var ownerName by remember { mutableStateOf(defaultOwner) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log CRM Activity") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Activity Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CrmActivityType.entries) { t ->
                        FilterChip(selected = activityType == t, onClick = { activityType = t }, label = { Text(t.label) })
                    }
                }
                if (customers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customers.take(8), key = { it.id }) { cust ->
                            FilterChip(
                                selected = relatedEntityName == cust.accountName,
                                onClick = { relatedEntityName = cust.accountName; errorText = null },
                                label = { Text(cust.accountName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; errorText = null },
                    label = { Text("Subject") },
                    placeholder = { Text("e.g. Quarterly renewal check-in") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("crm_activity_subject_input")
                )
                OutlinedTextField(
                    value = relatedEntityName,
                    onValueChange = { relatedEntityName = it; errorText = null },
                    label = { Text("Customer / Lead Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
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
                    val cleanSubject = subject.trim()
                    val cleanRelated = relatedEntityName.trim()
                    when {
                        cleanSubject.length !in 2..140 -> errorText = "Subject must be 2 to 140 characters."
                        cleanRelated.length !in 1..100 -> errorText = "Related customer or lead is required."
                        else -> onSave(activityType, cleanSubject, cleanRelated, dueDate.trim(), ownerName.trim(), notes.trim())
                    }
                },
                modifier = Modifier.testTag("crm_activity_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
