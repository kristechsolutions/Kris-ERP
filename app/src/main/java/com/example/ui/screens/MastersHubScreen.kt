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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BalanceSide
import com.example.data.Godown
import com.example.data.HrmsFormatters
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.LedgerVoucher
import com.example.data.StockGroup
import com.example.data.StockUnit
import com.example.data.VoucherType
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.MastersViewModel
import com.example.ui.viewmodel.UiState

enum class MastersTab(val labelRes: Int, val testTag: String) {
    STOCK_MASTERS(R.string.masters_tab_stock, "masters_tab_stock"),
    LEDGERS(R.string.masters_tab_ledgers, "masters_tab_ledgers"),
    VOUCHERS(R.string.masters_tab_vouchers, "masters_tab_vouchers")
}

private enum class StockMasterSubTab(val label: String) {
    GROUPS("Stock Groups"),
    UNITS("Units (UQC)"),
    GODOWNS("Godowns")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MastersHubScreen(
    selectedTab: MastersTab,
    onSelectTab: (MastersTab) -> Unit,
    stockGroupsState: UiState<List<StockGroup>>,
    stockUnitsState: UiState<List<StockUnit>>,
    godownsState: UiState<List<Godown>>,
    ledgersState: UiState<List<LedgerAccount>>,
    vouchersState: UiState<List<LedgerVoucher>>,
    inventoryItemCount: Int,
    onOpenStockItems: () -> Unit,
    mastersViewModel: MastersViewModel,
    openGstImportOnEntry: Boolean = false,
    onGstImportEntryConsumed: () -> Unit = {},
    onOpenCashBook: () -> Unit = {},
    onOpenUpiBankRecon: () -> Unit = {}
) {
    val context = LocalContext.current
    val stockGroups = (stockGroupsState as? UiState.Success)?.data.orEmpty()
    val stockUnits = (stockUnitsState as? UiState.Success)?.data.orEmpty()
    val godowns = (godownsState as? UiState.Success)?.data.orEmpty()
    val ledgers = (ledgersState as? UiState.Success)?.data.orEmpty()
    val vouchers = (vouchersState as? UiState.Success)?.data.orEmpty()
    val gstImportState by mastersViewModel.gstImportState.collectAsStateWithLifecycle()

    var stockSubTab by rememberSaveable { mutableStateOf(StockMasterSubTab.GROUPS) }
    var ledgerSearch by rememberSaveable { mutableStateOf("") }
    var selectedLedgerGroup by rememberSaveable { mutableStateOf<LedgerGroupType?>(null) }
    var selectedVoucherFilter by rememberSaveable { mutableStateOf<VoucherType?>(null) }

    // Dialog states
    var showGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<StockGroup?>(null) }

    var showUnitDialog by remember { mutableStateOf(false) }
    var editingUnit by remember { mutableStateOf<StockUnit?>(null) }

    var showGodownDialog by remember { mutableStateOf(false) }
    var editingGodown by remember { mutableStateOf<Godown?>(null) }

    var showLedgerDialog by remember { mutableStateOf(false) }
    var editingLedger by remember { mutableStateOf<LedgerAccount?>(null) }

    var showGstImportDialog by remember { mutableStateOf(false) }

    var showVoucherDialog by remember { mutableStateOf(false) }
    var preselectedVoucherLedger by remember { mutableStateOf<LedgerAccount?>(null) }

    LaunchedEffect(openGstImportOnEntry) {
        if (openGstImportOnEntry) {
            mastersViewModel.resetGstImportState()
            showGstImportDialog = true
            onGstImportEntryConsumed()
        }
    }

    val primaryActionLabel = when (selectedTab) {
        MastersTab.STOCK_MASTERS -> when (stockSubTab) {
            StockMasterSubTab.GROUPS -> stringResource(R.string.action_add_stock_group)
            StockMasterSubTab.UNITS -> stringResource(R.string.action_add_stock_unit)
            StockMasterSubTab.GODOWNS -> stringResource(R.string.action_add_godown)
        }
        MastersTab.LEDGERS -> stringResource(R.string.action_add_ledger)
        MastersTab.VOUCHERS -> stringResource(R.string.action_post_voucher)
    }

    val firstError = listOf(stockGroupsState, stockUnitsState, godownsState, ledgersState, vouchersState)
        .filterIsInstance<UiState.Error>()
        .firstOrNull()?.message

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.masters_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.masters_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = {
                    when (selectedTab) {
                        MastersTab.STOCK_MASTERS -> when (stockSubTab) {
                            StockMasterSubTab.GROUPS -> {
                                editingGroup = null
                                showGroupDialog = true
                            }
                            StockMasterSubTab.UNITS -> {
                                editingUnit = null
                                showUnitDialog = true
                            }
                            StockMasterSubTab.GODOWNS -> {
                                editingGodown = null
                                showGodownDialog = true
                            }
                        }
                        MastersTab.LEDGERS -> {
                            editingLedger = null
                            showLedgerDialog = true
                        }
                        MastersTab.VOUCHERS -> {
                            preselectedVoucherLedger = null
                            showVoucherDialog = true
                        }
                    }
                },
                modifier = Modifier
                    .height(44.dp)
                    .testTag("masters_primary_action_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(primaryActionLabel, maxLines = 1)
            }
        }

        // Tabs
        PrimaryTabRow(
            selectedTabIndex = MastersTab.entries.indexOf(selectedTab),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            MastersTab.entries.forEach { tab ->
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

        if (firstError != null) {
            BoxWithPadding { InlineErrorBanner(message = firstError) }
        }

        when (selectedTab) {
            MastersTab.STOCK_MASTERS -> StockMastersTabContent(
                subTab = stockSubTab,
                onSelectSubTab = { stockSubTab = it },
                groupsState = stockGroupsState,
                unitsState = stockUnitsState,
                godownsState = godownsState,
                inventoryItemCount = inventoryItemCount,
                onOpenStockItems = onOpenStockItems,
                onAddGroup = { editingGroup = null; showGroupDialog = true },
                onEditGroup = { editingGroup = it; showGroupDialog = true },
                onDeleteGroup = mastersViewModel::deleteStockGroup,
                onAddUnit = { editingUnit = null; showUnitDialog = true },
                onEditUnit = { editingUnit = it; showUnitDialog = true },
                onDeleteUnit = mastersViewModel::deleteStockUnit,
                onAddGodown = { editingGodown = null; showGodownDialog = true },
                onEditGodown = { editingGodown = it; showGodownDialog = true },
                onDeleteGodown = mastersViewModel::deleteGodown
            )

            MastersTab.LEDGERS -> LedgersTabContent(
                ledgersState = ledgersState,
                searchQuery = ledgerSearch,
                onSearchChange = { ledgerSearch = it },
                selectedGroup = selectedLedgerGroup,
                onSelectGroup = { selectedLedgerGroup = it },
                onUploadGstCertificate = {
                    mastersViewModel.resetGstImportState()
                    showGstImportDialog = true
                },
                onAddLedger = { editingLedger = null; showLedgerDialog = true },
                onEditLedger = { editingLedger = it; showLedgerDialog = true },
                onPostVoucherForLedger = { ledger ->
                    preselectedVoucherLedger = ledger
                    showVoucherDialog = true
                },
                onDeleteLedger = mastersViewModel::deleteLedger
            )

            MastersTab.VOUCHERS -> VouchersTabContent(
                vouchersState = vouchersState,
                selectedType = selectedVoucherFilter,
                onSelectType = { selectedVoucherFilter = it },
                onOpenCashBook = onOpenCashBook,
                onOpenUpiBankRecon = onOpenUpiBankRecon,
                onPostVoucher = {
                    preselectedVoucherLedger = null
                    showVoucherDialog = true
                },
                onDeleteVoucher = mastersViewModel::deleteVoucher
            )
        }
    }

    // Dialogs
    if (showGroupDialog) {
        StockGroupFormDialog(
            initial = editingGroup,
            onDismiss = { showGroupDialog = false; editingGroup = null },
            onSave = { name, parent, hsn, gst, notes ->
                val existing = editingGroup
                if (existing == null) {
                    mastersViewModel.addStockGroup(name, parent, hsn, gst, notes)
                } else {
                    mastersViewModel.updateStockGroup(existing.id, name, parent, hsn, gst, notes)
                }
                showGroupDialog = false
                editingGroup = null
            }
        )
    }

    if (showUnitDialog) {
        StockUnitFormDialog(
            initial = editingUnit,
            onDismiss = { showUnitDialog = false; editingUnit = null },
            onSave = { symbol, formal, uqc, dec ->
                val existing = editingUnit
                if (existing == null) {
                    mastersViewModel.addStockUnit(symbol, formal, uqc, dec)
                } else {
                    mastersViewModel.updateStockUnit(existing.id, symbol, formal, uqc, dec)
                }
                showUnitDialog = false
                editingUnit = null
            }
        )
    }

    if (showGodownDialog) {
        GodownFormDialog(
            initial = editingGodown,
            onDismiss = { showGodownDialog = false; editingGodown = null },
            onSave = { code, name, loc, mgr, cap, notes ->
                val existing = editingGodown
                if (existing == null) {
                    mastersViewModel.addGodown(code, name, loc, mgr, cap, notes)
                } else {
                    mastersViewModel.updateGodown(existing.id, code, name, loc, mgr, cap, notes)
                }
                showGodownDialog = false
                editingGodown = null
            }
        )
    }

    if (showLedgerDialog) {
        LedgerFormDialog(
            initial = editingLedger,
            onDismiss = { showLedgerDialog = false; editingLedger = null },
            onSave = { name, grp, gstin, openCents, side, phone, notes ->
                val existing = editingLedger
                if (existing == null) {
                    mastersViewModel.addLedger(name, grp, gstin, openCents, side, phone, notes)
                } else {
                    mastersViewModel.updateLedger(existing, name, grp, gstin, openCents, side, phone, notes)
                }
                showLedgerDialog = false
                editingLedger = null
            }
        )
    }

    if (showGstImportDialog) {
        GstCertificateImportDialog(
            state = gstImportState,
            onSelectFile = { uri, targetGroup, autoSave ->
                mastersViewModel.processGstCertificate(
                    context = context,
                    uri = uri,
                    targetGroup = targetGroup,
                    autoSaveImmediately = autoSave
                )
            },
            onSaveReviewed = { extracted, previewBitmap, name, grp, gstin, openCents, side, phone, notes ->
                mastersViewModel.saveReviewedGstLedger(
                    extracted = extracted,
                    previewBitmap = previewBitmap,
                    name = name,
                    groupType = grp,
                    gstin = gstin,
                    openingBalanceCents = openCents,
                    balanceSide = side,
                    contactPhone = phone,
                    notes = notes
                )
            },
            onReset = mastersViewModel::resetGstImportState,
            onDismiss = {
                showGstImportDialog = false
                mastersViewModel.resetGstImportState()
            }
        )
    }

    if (showVoucherDialog) {
        VoucherFormDialog(
            ledgers = ledgers,
            preselectedLedger = preselectedVoucherLedger,
            onDismiss = { showVoucherDialog = false; preselectedVoucherLedger = null },
            onPost = { vNo, vType, vDate, linked, manualName, side, amountCents, refNo, narr, contra ->
                mastersViewModel.postVoucher(
                    voucherNumber = vNo,
                    voucherType = vType,
                    voucherDate = vDate,
                    linkedLedger = linked,
                    manualLedgerName = manualName,
                    entrySide = side,
                    amountCents = amountCents,
                    referenceNo = refNo,
                    narration = narr,
                    contraLedger = contra
                )
                showVoucherDialog = false
                preselectedVoucherLedger = null
            }
        )
    }
}

@Composable
private fun BoxWithPadding(content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        content()
    }
}

@Composable
private fun StockMastersTabContent(
    subTab: StockMasterSubTab,
    onSelectSubTab: (StockMasterSubTab) -> Unit,
    groupsState: UiState<List<StockGroup>>,
    unitsState: UiState<List<StockUnit>>,
    godownsState: UiState<List<Godown>>,
    inventoryItemCount: Int,
    onOpenStockItems: () -> Unit,
    onAddGroup: () -> Unit,
    onEditGroup: (StockGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onAddUnit: () -> Unit,
    onEditUnit: (StockUnit) -> Unit,
    onDeleteUnit: (String) -> Unit,
    onAddGodown: () -> Unit,
    onEditGodown: (Godown) -> Unit,
    onDeleteGodown: (String) -> Unit
) {
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val units = (unitsState as? UiState.Success)?.data.orEmpty()
    val godowns = (godownsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Direct link to Stock Items / Inventory Catalog
        item {
            Surface(
                onClick = onOpenStockItems,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("masters_open_stock_items_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Stock Items Master ($inventoryItemCount SKUs)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Create & manage individual stock items, pricing in ₹ & reorder levels",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Stock Items",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Sub-Master switcher chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = subTab == StockMasterSubTab.GROUPS,
                        onClick = { onSelectSubTab(StockMasterSubTab.GROUPS) },
                        label = { Text("Stock Groups (${groups.size})") },
                        modifier = Modifier.testTag("stock_subtab_groups")
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == StockMasterSubTab.UNITS,
                        onClick = { onSelectSubTab(StockMasterSubTab.UNITS) },
                        label = { Text("Units (${units.size})") },
                        modifier = Modifier.testTag("stock_subtab_units")
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == StockMasterSubTab.GODOWNS,
                        onClick = { onSelectSubTab(StockMasterSubTab.GODOWNS) },
                        label = { Text("Godowns (${godowns.size})") },
                        modifier = Modifier.testTag("stock_subtab_godowns")
                    )
                }
            }
        }

        when (subTab) {
            StockMasterSubTab.GROUPS -> {
                if (groupsState is UiState.Loading) {
                    item { LoadingPanel() }
                } else if (groups.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Category,
                            title = "No stock groups yet",
                            description = "Create stock categories with HSN codes and default GST slabs (e.g. 5%, 12%, 18%, 28%).",
                            actionLabel = stringResource(R.string.action_add_stock_group),
                            onActionClick = onAddGroup,
                            actionTestTag = "empty_add_stock_group"
                        )
                    }
                } else {
                    items(groups, key = { it.id }) { group ->
                        StockGroupCard(
                            group = group,
                            onEdit = { onEditGroup(group) },
                            onDelete = { onDeleteGroup(group.id) }
                        )
                    }
                }
            }

            StockMasterSubTab.UNITS -> {
                if (unitsState is UiState.Loading) {
                    item { LoadingPanel() }
                } else if (units.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Straighten,
                            title = "No units of measure yet",
                            description = "Define GST-compliant units such as PCS, KG, BOX, or LTR with UQC codes and decimal precision.",
                            actionLabel = stringResource(R.string.action_add_stock_unit),
                            onActionClick = onAddUnit,
                            actionTestTag = "empty_add_stock_unit"
                        )
                    }
                } else {
                    items(units, key = { it.id }) { unit ->
                        StockUnitCard(
                            unit = unit,
                            onEdit = { onEditUnit(unit) },
                            onDelete = { onDeleteUnit(unit.id) }
                        )
                    }
                }
            }

            StockMasterSubTab.GODOWNS -> {
                if (godownsState is UiState.Loading) {
                    item { LoadingPanel() }
                } else if (godowns.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Warehouse,
                            title = "No godowns or warehouses yet",
                            description = "Register physical godowns, storage hubs, and warehouse managers to organize inventory locations.",
                            actionLabel = stringResource(R.string.action_add_godown),
                            onActionClick = onAddGodown,
                            actionTestTag = "empty_add_godown"
                        )
                    }
                } else {
                    items(godowns, key = { it.id }) { godown ->
                        GodownCard(
                            godown = godown,
                            onEdit = { onEditGodown(godown) },
                            onDelete = { onDeleteGodown(godown.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StockGroupCard(
    group: StockGroup,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Under: ${group.parentGroup.ifBlank { "Primary" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = "GST ${group.defaultGstPercent}%", tone = BadgeTone.INFO)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (group.hsnPrefix.isNotBlank()) "HSN/SAC: ${group.hsnPrefix}" else "HSN not set",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (group.notes.isNotBlank()) {
                Text(
                    text = group.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StockUnitCard(
    unit: StockUnit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = unit.symbol,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Column {
                    Text(
                        text = unit.formalName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            if (unit.uqcCode.isNotBlank()) append("UQC: ${unit.uqcCode} • ")
                            append("${unit.decimalPlaces} decimals")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_item),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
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
private fun GodownCard(
    godown: Godown,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = godown.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = godown.location.ifBlank { "Location not specified" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = godown.code, tone = BadgeTone.NEUTRAL)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Cap: ${godown.capacityUnits} units")
                        if (godown.managerName.isNotBlank()) append(" • In-charge: ${godown.managerName}")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgersTabContent(
    ledgersState: UiState<List<LedgerAccount>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedGroup: LedgerGroupType?,
    onSelectGroup: (LedgerGroupType?) -> Unit,
    onUploadGstCertificate: () -> Unit,
    onAddLedger: () -> Unit,
    onEditLedger: (LedgerAccount) -> Unit,
    onPostVoucherForLedger: (LedgerAccount) -> Unit,
    onDeleteLedger: (String) -> Unit
) {
    val allLedgers = (ledgersState as? UiState.Success)?.data.orEmpty()
    val totalDebitCents = remember(allLedgers) {
        allLedgers.filter { it.currentSideEnum() == BalanceSide.DR }.sumOf { it.currentBalanceCents }
    }
    val totalCreditCents = remember(allLedgers) {
        allLedgers.filter { it.currentSideEnum() == BalanceSide.CR }.sumOf { it.currentBalanceCents }
    }
    val filtered = remember(allLedgers, searchQuery, selectedGroup) {
        val q = searchQuery.trim().lowercase()
        allLedgers.filter { item ->
            val matchesGroup = selectedGroup == null || item.groupEnum() == selectedGroup
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.gstin.lowercase().contains(q) ||
                item.groupEnum().label.lowercase().contains(q)
            matchesGroup && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onUploadGstCertificate)
                    .testTag("ledgers_upload_gst_banner"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = stringResource(R.string.gst_upload_title),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.gst_upload_banner_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.gst_upload_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    title = "Total Debit (Dr)",
                    value = HrmsFormatters.formatCompactCurrencyCents(totalDebitCents),
                    subtitle = "${allLedgers.count { it.currentSideEnum() == BalanceSide.DR }} accounts",
                    icon = Icons.Rounded.AccountBalance,
                    tone = BadgeTone.INFO,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Total Credit (Cr)",
                    value = HrmsFormatters.formatCompactCurrencyCents(totalCreditCents),
                    subtitle = "${allLedgers.count { it.currentSideEnum() == BalanceSide.CR }} accounts",
                    icon = Icons.Rounded.AccountBalance,
                    tone = BadgeTone.POSITIVE,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search ledger name, GSTIN, or group…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { onSelectGroup(null) },
                        label = { Text("All (${allLedgers.size})") }
                    )
                }
                items(LedgerGroupType.entries) { grp ->
                    FilterChip(
                        selected = selectedGroup == grp,
                        onClick = { onSelectGroup(if (selectedGroup == grp) null else grp) },
                        label = { Text(grp.label) }
                    )
                }
            }
        }

        if (ledgersState is UiState.Loading) {
            item { LoadingPanel() }
        } else if (allLedgers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.AccountBalance,
                    title = "No ledgers created yet",
                    description = "Create party ledgers (Sundry Debtors/Creditors), Bank & Cash accounts, GST Duties & Taxes, and Expense ledgers.",
                    actionLabel = stringResource(R.string.action_add_ledger),
                    onActionClick = onAddLedger,
                    actionTestTag = "empty_add_ledger"
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Search,
                    title = "No matching ledgers",
                    description = "Try clearing the search text or selecting All account groups.",
                    actionLabel = "Reset Filters",
                    onActionClick = { onSearchChange(""); onSelectGroup(null) }
                )
            }
        } else {
            items(filtered, key = { it.id }) { ledger ->
                LedgerCard(
                    ledger = ledger,
                    onPostVoucher = { onPostVoucherForLedger(ledger) },
                    onEdit = { onEditLedger(ledger) },
                    onDelete = { onDeleteLedger(ledger.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LedgerCard(
    ledger: LedgerAccount,
    onPostVoucher: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val side = ledger.currentSideEnum()
    val balanceTone = if (side == BalanceSide.DR) BadgeTone.INFO else BadgeTone.POSITIVE

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ledger.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = ledger.groupEnum().label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${HrmsFormatters.formatCurrencyCents(ledger.currentBalanceCents)} ${side.shortLabel}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusBadge(label = "Closing ${side.shortLabel}", tone = balanceTone)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Opening: ${HrmsFormatters.formatCurrencyCents(ledger.openingBalanceCents)} ${ledger.openingSideEnum().shortLabel}")
                        if (ledger.gstin.isNotBlank()) append(" • GSTIN: ${ledger.gstin}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (ledger.notes.isNotBlank()) {
                Text(
                    text = ledger.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPostVoucher) {
                    Icon(Icons.Rounded.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post Voucher")
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VouchersTabContent(
    vouchersState: UiState<List<LedgerVoucher>>,
    selectedType: VoucherType?,
    onSelectType: (VoucherType?) -> Unit,
    onOpenCashBook: () -> Unit,
    onOpenUpiBankRecon: () -> Unit,
    onPostVoucher: () -> Unit,
    onDeleteVoucher: (String) -> Unit
) {
    val allVouchers = (vouchersState as? UiState.Success)?.data.orEmpty()
    val totalDrCents = remember(allVouchers) {
        allVouchers.filter { it.sideEnum() == BalanceSide.DR }.sumOf { it.amountCents }
    }
    val totalCrCents = remember(allVouchers) {
        allVouchers.filter { it.sideEnum() == BalanceSide.CR }.sumOf { it.amountCents }
    }
    val filtered = remember(allVouchers, selectedType) {
        if (selectedType == null) allVouchers else allVouchers.filter { it.typeEnum() == selectedType }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCashBook)
                    .testTag("vouchers_open_cashbook_banner"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = stringResource(R.string.cashbook_title),
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cashbook_banner_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.cashbook_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenUpiBankRecon)
                    .testTag("vouchers_open_upi_recon_banner"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = stringResource(R.string.upi_recon_title),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.upi_recon_banner_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.upi_recon_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    title = "Day Book Debit",
                    value = HrmsFormatters.formatCompactCurrencyCents(totalDrCents),
                    subtitle = "${allVouchers.count { it.sideEnum() == BalanceSide.DR }} entries",
                    icon = Icons.Rounded.Receipt,
                    tone = BadgeTone.INFO,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Day Book Credit",
                    value = HrmsFormatters.formatCompactCurrencyCents(totalCrCents),
                    subtitle = "${allVouchers.count { it.sideEnum() == BalanceSide.CR }} entries",
                    icon = Icons.Rounded.Receipt,
                    tone = BadgeTone.POSITIVE,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { onSelectType(null) },
                        label = { Text("All (${allVouchers.size})") }
                    )
                }
                items(VoucherType.entries) { vt ->
                    FilterChip(
                        selected = selectedType == vt,
                        onClick = { onSelectType(if (selectedType == vt) null else vt) },
                        label = { Text(vt.label) }
                    )
                }
            }
        }

        if (vouchersState is UiState.Loading) {
            item { LoadingPanel() }
        } else if (allVouchers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Receipt,
                    title = "Day book is empty",
                    description = "Post Receipt, Payment, Contra, Journal, Sales, or Purchase vouchers to automatically update linked ledger balances.",
                    actionLabel = stringResource(R.string.action_post_voucher),
                    onActionClick = onPostVoucher,
                    actionTestTag = "empty_post_voucher"
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Receipt,
                    title = "No ${selectedType?.label} vouchers",
                    description = "Switch filter back to All or post a new voucher entry.",
                    actionLabel = "Show All",
                    onActionClick = { onSelectType(null) }
                )
            }
        } else {
            items(filtered, key = { it.id }) { voucher ->
                VoucherCard(
                    voucher = voucher,
                    onDelete = { onDeleteVoucher(voucher.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun VoucherCard(
    voucher: LedgerVoucher,
    onDelete: () -> Unit
) {
    val side = voucher.sideEnum()
    val tone = when (voucher.typeEnum()) {
        VoucherType.RECEIPT, VoucherType.SALES -> BadgeTone.POSITIVE
        VoucherType.PAYMENT, VoucherType.PURCHASE -> BadgeTone.WARNING
        VoucherType.CONTRA, VoucherType.JOURNAL -> BadgeTone.INFO
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(label = voucher.typeEnum().label, tone = tone)
                    Text(
                        text = voucher.voucherNumber,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${HrmsFormatters.formatCurrencyCents(voucher.amountCents)} ${side.shortLabel}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = voucher.ledgerName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append(voucher.voucherDate)
                            if (voucher.referenceNo.isNotBlank()) append(" • Ref: ${voucher.referenceNo}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (voucher.narration.isNotBlank()) {
                Text(
                    text = voucher.narration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
