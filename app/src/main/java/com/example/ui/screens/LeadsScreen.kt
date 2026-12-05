package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Employee
import com.example.data.HrmsFormatters
import com.example.data.Lead
import com.example.data.LeadPriority
import com.example.data.LeadSource
import com.example.data.LeadStatus
import com.example.data.WorkspaceProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState

@Composable
fun LeadsScreen(
    profileState: UiState<WorkspaceProfile?>,
    employeesState: UiState<List<Employee>>,
    leadsState: UiState<List<Lead>>,
    fallbackUserName: String,
    onAddLead: (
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
    ) -> Unit,
    onUpdateLead: (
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
    ) -> Unit,
    onUpdateLeadStatus: (leadId: String, leadName: String, status: LeadStatus) -> Unit,
    onDeleteLead: (leadId: String, leadName: String) -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val allLeads = (leadsState as? UiState.Success)?.data.orEmpty()
    val selfDisplayName = profile?.displayName?.ifBlank { fallbackUserName }
        ?: fallbackUserName.ifBlank { "HR Manager" }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var stageFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var priorityFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingLead by remember { mutableStateOf<Lead?>(null) }
    var selectedLeadId by remember { mutableStateOf<String?>(null) }

    val stageFilter = stageFilterName?.let { name -> LeadStatus.entries.firstOrNull { it.name == name } }
    val priorityFilter = priorityFilterName?.let { name -> LeadPriority.entries.firstOrNull { it.name == name } }
    val selectedLead = remember(allLeads, selectedLeadId) {
        selectedLeadId?.let { id -> allLeads.firstOrNull { it.id == id } }
    }

    val openLeads = remember(allLeads) { allLeads.filter { it.statusEnum().isOpen } }
    val wonLeads = remember(allLeads) { allLeads.filter { it.statusEnum() == LeadStatus.WON } }
    val openPipelineCents = remember(openLeads) { openLeads.sumOf { it.estimatedValueCents } }
    val wonRevenueCents = remember(wonLeads) { wonLeads.sumOf { it.estimatedValueCents } }
    val conversionPercent = remember(allLeads, wonLeads) {
        if (allLeads.isEmpty()) 0 else ((wonLeads.size * 100) / allLeads.size)
    }

    val filteredLeads = remember(allLeads, searchQuery, stageFilter, priorityFilter) {
        val q = searchQuery.trim().lowercase()
        allLeads.filter { lead ->
            val matchesStage = stageFilter == null || lead.statusEnum() == stageFilter
            val matchesPriority = priorityFilter == null || lead.priorityEnum() == priorityFilter
            val matchesQuery = q.isEmpty() ||
                lead.fullName.lowercase().contains(q) ||
                lead.companyName.lowercase().contains(q) ||
                lead.email.lowercase().contains(q) ||
                lead.assignedEmployeeName.lowercase().contains(q) ||
                lead.sourceEnum().label.lowercase().contains(q)
            matchesStage && matchesPriority && matchesQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_lead_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_add_lead)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("leads_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.leads_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.leads_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Pipeline KPI Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        title = stringResource(R.string.leads_metric_pipeline),
                        value = HrmsFormatters.formatCompactCurrencyCents(openPipelineCents),
                        subtitle = "${openLeads.size} open lead${if (openLeads.size == 1) "" else "s"}",
                        icon = Icons.Rounded.TrendingUp,
                        tone = BadgeTone.INFO,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = stringResource(R.string.leads_metric_won),
                        value = HrmsFormatters.formatCompactCurrencyCents(wonRevenueCents),
                        subtitle = "${wonLeads.size} won • $conversionPercent% rate",
                        icon = Icons.Rounded.WorkspacePremium,
                        tone = BadgeTone.POSITIVE,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.leads_search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search_leads)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("leads_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leads_search_input")
                )
            }

            // Stage & Priority Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = stageFilter == null,
                            onClick = { stageFilterName = null },
                            label = { Text("${stringResource(R.string.leads_all_stages)} (${allLeads.size})") },
                            modifier = Modifier.testTag("leads_stage_all")
                        )
                        LeadStatus.entries.forEach { stage ->
                            val count = allLeads.count { it.statusEnum() == stage }
                            FilterChip(
                                selected = stageFilter == stage,
                                onClick = {
                                    stageFilterName = if (stageFilter == stage) null else stage.name
                                },
                                label = { Text("${stage.label} ($count)") },
                                modifier = Modifier.testTag("leads_stage_${stage.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = priorityFilter == null,
                            onClick = { priorityFilterName = null },
                            label = { Text(stringResource(R.string.leads_all_priorities)) },
                            modifier = Modifier.testTag("leads_priority_all")
                        )
                        LeadPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priorityFilter == p,
                                onClick = {
                                    priorityFilterName = if (priorityFilter == p) null else p.name
                                },
                                label = { Text(p.label) },
                                modifier = Modifier.testTag("leads_priority_${p.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Content State
            when (leadsState) {
                is UiState.Loading -> item { LoadingPanel() }
                is UiState.Error -> item { InlineErrorBanner(message = leadsState.message) }
                is UiState.Success -> {
                    if (allLeads.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.TrendingUp,
                                title = stringResource(R.string.leads_empty_title),
                                description = stringResource(R.string.leads_empty_description),
                                actionLabel = stringResource(R.string.action_add_lead),
                                onActionClick = { showCreateDialog = true },
                                actionTestTag = "empty_add_lead_button"
                            )
                        }
                    } else if (filteredLeads.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Search,
                                title = stringResource(R.string.leads_no_matches_title),
                                description = stringResource(R.string.leads_no_matches_description),
                                actionLabel = stringResource(R.string.leads_reset_filters),
                                onActionClick = {
                                    searchQuery = ""
                                    stageFilterName = null
                                    priorityFilterName = null
                                },
                                actionTestTag = "leads_reset_filters_button"
                            )
                        }
                    } else {
                        items(filteredLeads, key = { it.id }) { lead ->
                            LeadCard(
                                lead = lead,
                                onClick = { selectedLeadId = lead.id },
                                onAdvanceStage = { next ->
                                    onUpdateLeadStatus(lead.id, lead.fullName, next)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        LeadFormDialog(
            initialLead = null,
            employees = employees,
            selfDisplayName = selfDisplayName,
            onDismiss = { showCreateDialog = false },
            onSave = { name, company, email, phone, source, status, priority, valueCents, empId, empName, followUp, notes ->
                onAddLead(name, company, email, phone, source, status, priority, valueCents, empId, empName, followUp, notes)
                showCreateDialog = false
            }
        )
    }

    editingLead?.let { target ->
        LeadFormDialog(
            initialLead = target,
            employees = employees,
            selfDisplayName = selfDisplayName,
            onDismiss = { editingLead = null },
            onSave = { name, company, email, phone, source, status, priority, valueCents, empId, empName, followUp, notes ->
                onUpdateLead(
                    target.id,
                    name,
                    company,
                    email,
                    phone,
                    source,
                    status,
                    priority,
                    valueCents,
                    empId,
                    empName,
                    followUp,
                    notes
                )
                editingLead = null
            }
        )
    }

    selectedLead?.let { lead ->
        LeadDetailSheet(
            lead = lead,
            onDismiss = { selectedLeadId = null },
            onUpdateStage = { newStage ->
                onUpdateLeadStatus(lead.id, lead.fullName, newStage)
            },
            onEdit = {
                selectedLeadId = null
                editingLead = lead
            },
            onDelete = {
                selectedLeadId = null
                onDeleteLead(lead.id, lead.fullName)
            }
        )
    }
}

@Composable
private fun LeadCard(
    lead: Lead,
    onClick: () -> Unit,
    onAdvanceStage: (LeadStatus) -> Unit
) {
    val status = lead.statusEnum()
    val priority = lead.priorityEnum()
    val nextStage = status.nextStage()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("lead_card_${lead.id}"),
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                InitialsAvatar(name = lead.fullName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lead.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = lead.companyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusBadge(label = status.label, tone = leadStatusTone(status))
                    StatusBadge(label = priority.label, tone = leadPriorityTone(priority))
                }
            }

            // Deal Value + Source + Metadata strip
            Surface(
                shape = RoundedCornerShape(10.dp),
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
                    Text(
                        text = HrmsFormatters.formatCurrencyCents(lead.estimatedValueCents),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = lead.sourceEnum().label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Owner + Follow-up Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = lead.assignedEmployeeName.ifBlank { stringResource(R.string.leads_unassigned) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (lead.nextFollowUpDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = lead.nextFollowUpDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            if (nextStage != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FilledTonalButton(
                    onClick = { onAdvanceStage(nextStage) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lead_advance_${lead.id}")
                ) {
                    Text("Move to ${nextStage.label}")
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
