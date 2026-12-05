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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CrmActivity
import com.example.data.CrmActivityStatus
import com.example.data.CrmCustomer
import com.example.data.CrmCustomerStatus
import com.example.data.CrmDeal
import com.example.data.CrmDealStage
import com.example.data.Employee
import com.example.data.HrmsFormatters
import com.example.data.Lead
import com.example.data.LeadPriority
import com.example.data.LeadSource
import com.example.data.LeadStatus
import com.example.data.WorkspaceProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.OpsCrmViewModel
import com.example.ui.viewmodel.UiState

enum class CrmTab(val labelRes: Int, val testTag: String) {
    LEADS(R.string.crm_tab_leads, "crm_tab_leads"),
    CUSTOMERS(R.string.crm_tab_customers, "crm_tab_customers"),
    DEALS(R.string.crm_tab_deals, "crm_tab_deals"),
    ACTIVITIES(R.string.crm_tab_activities, "crm_tab_activities")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrmHubScreen(
    selectedTab: CrmTab,
    onSelectTab: (CrmTab) -> Unit,
    profileState: UiState<WorkspaceProfile?>,
    employeesState: UiState<List<Employee>>,
    leadsState: UiState<List<Lead>>,
    customersState: UiState<List<CrmCustomer>>,
    dealsState: UiState<List<CrmDeal>>,
    activitiesState: UiState<List<CrmActivity>>,
    fallbackUserName: String,
    onAddLead: (String, String, String, String, LeadSource, LeadStatus, LeadPriority, Long, String, String, String, String) -> Unit,
    onUpdateLead: (String, String, String, String, String, LeadSource, LeadStatus, LeadPriority, Long, String, String, String, String) -> Unit,
    onUpdateLeadStatus: (String, String, LeadStatus) -> Unit,
    onDeleteLead: (String, String) -> Unit,
    opsCrmViewModel: OpsCrmViewModel
) {
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val defaultOwner = (profileState as? UiState.Success)?.data?.displayName?.ifBlank { fallbackUserName }
        ?: fallbackUserName.ifBlank { "Account Owner" }

    var showAddCustomer by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CrmCustomer?>(null) }
    var showAddDeal by remember { mutableStateOf(false) }
    var showAddActivity by remember { mutableStateOf(false) }

    val fabDesc = when (selectedTab) {
        CrmTab.LEADS -> stringResource(R.string.action_add_lead)
        CrmTab.CUSTOMERS -> stringResource(R.string.action_add_customer)
        CrmTab.DEALS -> stringResource(R.string.action_add_deal)
        CrmTab.ACTIVITIES -> stringResource(R.string.action_add_activity)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab != CrmTab.LEADS) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            CrmTab.CUSTOMERS -> showAddCustomer = true
                            CrmTab.DEALS -> showAddDeal = true
                            CrmTab.ACTIVITIES -> showAddActivity = true
                            CrmTab.LEADS -> Unit
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("crm_fab_${selectedTab.name.lowercase()}")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = fabDesc)
                }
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
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.crm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.crm_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(
                selectedTabIndex = CrmTab.entries.indexOf(selectedTab),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                CrmTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = stringResource(tab.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }

            when (selectedTab) {
                CrmTab.LEADS -> LeadsScreen(
                    profileState = profileState,
                    employeesState = employeesState,
                    leadsState = leadsState,
                    fallbackUserName = fallbackUserName,
                    onAddLead = onAddLead,
                    onUpdateLead = onUpdateLead,
                    onUpdateLeadStatus = onUpdateLeadStatus,
                    onDeleteLead = onDeleteLead
                )

                CrmTab.CUSTOMERS -> CrmCustomersTab(
                    state = customersState,
                    onAdd = { showAddCustomer = true },
                    onEdit = { editingCustomer = it },
                    onDelete = opsCrmViewModel::deleteCrmCustomer
                )

                CrmTab.DEALS -> CrmDealsTab(
                    state = dealsState,
                    onAdd = { showAddDeal = true },
                    onAdvanceStage = opsCrmViewModel::advanceDealStage,
                    onDelete = opsCrmViewModel::deleteCrmDeal
                )

                CrmTab.ACTIVITIES -> CrmActivitiesTab(
                    state = activitiesState,
                    onAdd = { showAddActivity = true },
                    onUpdateStatus = opsCrmViewModel::updateActivityStatus,
                    onDelete = opsCrmViewModel::deleteCrmActivity
                )
            }
        }
    }

    if (showAddCustomer) {
        CrmCustomerFormDialog(
            leads = leads,
            defaultOwner = defaultOwner,
            onDismiss = { showAddCustomer = false },
            onSave = { account, contact, email, phone, ind, tier, st, ltv, owner, notes ->
                opsCrmViewModel.addCrmCustomer(account, contact, email, phone, ind, tier, st, ltv, owner, notes)
                showAddCustomer = false
            }
        )
    }

    editingCustomer?.let { cust ->
        CrmCustomerFormDialog(
            initial = cust,
            leads = leads,
            defaultOwner = defaultOwner,
            onDismiss = { editingCustomer = null },
            onSave = { account, contact, email, phone, ind, tier, st, ltv, owner, notes ->
                opsCrmViewModel.updateCrmCustomer(cust.id, account, contact, email, phone, ind, tier, st, ltv, owner, notes)
                editingCustomer = null
            }
        )
    }

    if (showAddDeal) {
        CrmDealFormDialog(
            customers = customers,
            defaultOwner = defaultOwner,
            onDismiss = { showAddDeal = false },
            onSave = { title, custId, custName, stage, valCents, prob, closeDate, owner, notes ->
                opsCrmViewModel.addCrmDeal(title, custId, custName, stage, valCents, prob, closeDate, owner, notes)
                showAddDeal = false
            }
        )
    }

    if (showAddActivity) {
        CrmActivityFormDialog(
            customers = customers,
            defaultOwner = defaultOwner,
            onDismiss = { showAddActivity = false },
            onSave = { type, subject, related, dueDate, owner, notes ->
                opsCrmViewModel.addCrmActivity(type, subject, related, dueDate, owner, notes)
                showAddActivity = false
            }
        )
    }
}

@Composable
private fun CrmCustomersTab(
    state: UiState<List<CrmCustomer>>,
    onAdd: () -> Unit,
    onEdit: (CrmCustomer) -> Unit,
    onDelete: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<CrmCustomerStatus?>(null) }

    when (state) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(state.message) }
        is UiState.Success -> {
            val all = state.data
            val totalLtv = remember(all) { all.sumOf { it.lifetimeValueCents } }
            val activeCount = remember(all) { all.count { it.statusEnum() == CrmCustomerStatus.ACTIVE } }
            val filtered = remember(all, query, statusFilter) {
                val q = query.trim().lowercase()
                all.filter { c ->
                    val matchStatus = statusFilter == null || c.statusEnum() == statusFilter
                    val matchQ = q.isEmpty() ||
                        c.accountName.lowercase().contains(q) ||
                        c.contactName.lowercase().contains(q) ||
                        c.email.lowercase().contains(q)
                    matchStatus && matchQ
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Accounts",
                            value = all.size.toString(),
                            subtitle = "$activeCount active",
                            icon = Icons.Rounded.Business,
                            tone = BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Total LTV",
                            value = HrmsFormatters.formatCompactCurrencyCents(totalLtv),
                            subtitle = "Account portfolio",
                            icon = Icons.Rounded.TrendingUp,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search account, contact, or email…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All") })
                        }
                        items(CrmCustomerStatus.entries) { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Business,
                            title = "No CRM customers yet",
                            description = "Add customer accounts or convert leads to track lifetime value, tiers, and account health.",
                            actionLabel = "Add Customer",
                            onActionClick = onAdd,
                            actionTestTag = "empty_add_crm_customer"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { cust ->
                        val tone = when (cust.statusEnum()) {
                            CrmCustomerStatus.ACTIVE -> BadgeTone.POSITIVE
                            CrmCustomerStatus.PROSPECT -> BadgeTone.INFO
                            CrmCustomerStatus.AT_RISK -> BadgeTone.WARNING
                            CrmCustomerStatus.CHURNED -> BadgeTone.DANGER
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.accountName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${cust.contactName} • ${cust.tierEnum().label} • ${cust.industryEnum().label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(label = cust.statusEnum().label, tone = tone)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "LTV ${HrmsFormatters.formatCurrencyCents(cust.lifetimeValueCents)}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row {
                                        IconButton(onClick = { onEdit(cust) }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_item))
                                        }
                                        IconButton(onClick = { onDelete(cust.id) }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrmDealsTab(
    state: UiState<List<CrmDeal>>,
    onAdd: () -> Unit,
    onAdvanceStage: (String, CrmDealStage) -> Unit,
    onDelete: (String) -> Unit
) {
    when (state) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(state.message) }
        is UiState.Success -> {
            val deals = state.data
            val weightedCents = remember(deals) {
                deals.filter { it.stageEnum() != CrmDealStage.CLOSED_LOST }.sumOf { it.weightedValueCents() }
            }
            val wonCents = remember(deals) {
                deals.filter { it.stageEnum() == CrmDealStage.CLOSED_WON }.sumOf { it.valueCents }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Weighted Forecast",
                            value = HrmsFormatters.formatCompactCurrencyCents(weightedCents),
                            subtitle = "${deals.size} total deals",
                            icon = Icons.Rounded.Handshake,
                            tone = BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Closed Won",
                            value = HrmsFormatters.formatCompactCurrencyCents(wonCents),
                            subtitle = "Booked revenue",
                            icon = Icons.Rounded.TrendingUp,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (deals.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Handshake,
                            title = "No CRM deals in pipeline",
                            description = "Track multi-stage sales opportunities, close probabilities, and weighted revenue forecasts.",
                            actionLabel = "New Deal",
                            onActionClick = onAdd,
                            actionTestTag = "empty_add_crm_deal"
                        )
                    }
                } else {
                    items(deals, key = { it.id }) { deal ->
                        val st = deal.stageEnum()
                        val nextStage = when (st) {
                            CrmDealStage.DISCOVERY -> CrmDealStage.QUALIFICATION
                            CrmDealStage.QUALIFICATION -> CrmDealStage.PROPOSAL
                            CrmDealStage.PROPOSAL -> CrmDealStage.NEGOTIATION
                            CrmDealStage.NEGOTIATION -> CrmDealStage.CLOSED_WON
                            else -> null
                        }
                        val tone = when (st) {
                            CrmDealStage.CLOSED_WON -> BadgeTone.POSITIVE
                            CrmDealStage.CLOSED_LOST -> BadgeTone.DANGER
                            CrmDealStage.NEGOTIATION -> BadgeTone.WARNING
                            else -> BadgeTone.INFO
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(deal.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${deal.customerName}${if (deal.expectedCloseDate.isNotBlank()) " • Close ${deal.expectedCloseDate}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(label = st.label, tone = tone)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        HrmsFormatters.formatCurrencyCents(deal.valueCents),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "${deal.probabilityPercent}% • Weighted ${HrmsFormatters.formatCompactCurrencyCents(deal.weightedValueCents())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { deal.probabilityPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                                if (st != CrmDealStage.CLOSED_WON) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (nextStage != null) {
                                            Button(
                                                onClick = { onAdvanceStage(deal.id, nextStage) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Move to ${nextStage.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Spacer(Modifier.size(6.dp))
                                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(onClick = { onDelete(deal.id) }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrmActivitiesTab(
    state: UiState<List<CrmActivity>>,
    onAdd: () -> Unit,
    onUpdateStatus: (String, CrmActivityStatus) -> Unit,
    onDelete: (String) -> Unit
) {
    when (state) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(state.message) }
        is UiState.Success -> {
            val activities = state.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activities.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.EventNote,
                            title = "No CRM activities logged",
                            description = "Schedule customer calls, product demos, meetings, and follow-ups in one timeline.",
                            actionLabel = "Log Activity",
                            onActionClick = onAdd,
                            actionTestTag = "empty_add_crm_activity"
                        )
                    }
                } else {
                    items(activities, key = { it.id }) { act ->
                        val st = act.statusEnum()
                        val tone = when (st) {
                            CrmActivityStatus.COMPLETED -> BadgeTone.POSITIVE
                            CrmActivityStatus.SCHEDULED -> BadgeTone.INFO
                            CrmActivityStatus.CANCELLED -> BadgeTone.NEUTRAL
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(act.subject, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${act.typeEnum().label} • ${act.relatedEntityName}${if (act.dueDate.isNotBlank()) " • Due ${act.dueDate}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(label = st.label, tone = tone)
                                }
                                if (act.notes.isNotBlank()) {
                                    Text(act.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (st == CrmActivityStatus.SCHEDULED) {
                                        Button(
                                            onClick = { onUpdateStatus(act.id, CrmActivityStatus.COMPLETED) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text("Mark Completed")
                                        }
                                        OutlinedButton(
                                            onClick = { onUpdateStatus(act.id, CrmActivityStatus.CANCELLED) }
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                    IconButton(onClick = { onDelete(act.id) }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
