package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BarcodeFormatType
import com.example.data.BarcodeRecord
import com.example.data.BarcodeStatus
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.ScanActionType
import com.example.data.ScanLog
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.OpsCrmViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.BarcodeBitmapGenerator

enum class BarcodeHubTab(val labelRes: Int, val testTag: String) {
    SCANNER(R.string.barcodes_tab_scanner, "barcodes_tab_scanner"),
    CATALOG(R.string.barcodes_tab_catalog, "barcodes_tab_catalog"),
    LOGS(R.string.barcodes_tab_logs, "barcodes_tab_logs")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScanHubScreen(
    selectedTab: BarcodeHubTab,
    onSelectTab: (BarcodeHubTab) -> Unit,
    barcodesState: UiState<List<BarcodeRecord>>,
    scanLogsState: UiState<List<ScanLog>>,
    inventoryState: UiState<List<InventoryItem>>,
    operatorName: String,
    opsCrmViewModel: OpsCrmViewModel
) {
    val barcodes = (barcodesState as? UiState.Success)?.data.orEmpty()
    val scanLogs = (scanLogsState as? UiState.Success)?.data.orEmpty()
    val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()

    var showCreateBarcode by remember { mutableStateOf(false) }
    var prefillBarcodeCode by remember { mutableStateOf("") }
    var prefillBarcodeFormat by remember { mutableStateOf(BarcodeFormatType.CODE_128) }
    var editingBarcode by remember { mutableStateOf<BarcodeRecord?>(null) }
    var previewingBarcode by remember { mutableStateOf<BarcodeRecord?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab == BarcodeHubTab.CATALOG) {
                FloatingActionButton(
                    onClick = {
                        prefillBarcodeCode = ""
                        prefillBarcodeFormat = BarcodeFormatType.CODE_128
                        showCreateBarcode = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("barcode_fab_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_barcode))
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
                    text = stringResource(R.string.barcodes_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.barcodes_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(
                selectedTabIndex = BarcodeHubTab.entries.indexOf(selectedTab),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                BarcodeHubTab.entries.forEach { tab ->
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
                BarcodeHubTab.SCANNER -> ScannerTabContent(
                    barcodes = barcodes,
                    inventory = inventory,
                    operatorName = operatorName,
                    onRegisterScannedCode = { code, fmt ->
                        prefillBarcodeCode = code
                        prefillBarcodeFormat = fmt
                        showCreateBarcode = true
                    },
                    onLogScan = { code, fmt, matchedBarcodeId, matchedInv, matchedLabel, actionType, qty, note ->
                        opsCrmViewModel.recordScan(
                            codeValue = code,
                            format = fmt,
                            matchedBarcodeId = matchedBarcodeId,
                            matchedInventoryItem = matchedInv,
                            matchedLabel = matchedLabel,
                            actionType = actionType,
                            quantity = qty,
                            operatorName = operatorName,
                            notes = note
                        )
                    }
                )

                BarcodeHubTab.CATALOG -> BarcodeCatalogTabContent(
                    state = barcodesState,
                    onAdd = {
                        prefillBarcodeCode = ""
                        prefillBarcodeFormat = BarcodeFormatType.CODE_128
                        showCreateBarcode = true
                    },
                    onPreview = { previewingBarcode = it },
                    onEdit = { editingBarcode = it },
                    onToggleStatus = opsCrmViewModel::toggleBarcodeStatus,
                    onDelete = opsCrmViewModel::deleteBarcode
                )

                BarcodeHubTab.LOGS -> ScanLogsTabContent(
                    state = scanLogsState,
                    onGoToScanner = { onSelectTab(BarcodeHubTab.SCANNER) },
                    onDelete = opsCrmViewModel::deleteScanLog
                )
            }
        }
    }

    if (showCreateBarcode) {
        BarcodeFormDialog(
            prefillCode = prefillBarcodeCode,
            prefillFormat = prefillBarcodeFormat,
            inventoryItems = inventory,
            onDismiss = { showCreateBarcode = false },
            onSave = { code, fmt, label, invId, sku, cat, bin, _, notes ->
                opsCrmViewModel.addBarcode(code, fmt, label, invId, sku, cat, bin, notes)
                showCreateBarcode = false
            }
        )
    }

    editingBarcode?.let { bc ->
        BarcodeFormDialog(
            initial = bc,
            inventoryItems = inventory,
            onDismiss = { editingBarcode = null },
            onSave = { code, fmt, label, invId, sku, cat, bin, status, notes ->
                opsCrmViewModel.updateBarcode(bc.id, code, fmt, label, invId, sku, cat, bin, status, notes)
                editingBarcode = null
            }
        )
    }

    previewingBarcode?.let { bc ->
        BarcodeFullPreviewDialog(
            barcode = bc,
            onDismiss = { previewingBarcode = null }
        )
    }
}

@Composable
private fun ScannerTabContent(
    barcodes: List<BarcodeRecord>,
    inventory: List<InventoryItem>,
    operatorName: String,
    onRegisterScannedCode: (String, BarcodeFormatType) -> Unit,
    onLogScan: (String, String, String, InventoryItem?, String, ScanActionType, Int, String) -> Unit
) {
    var activeCode by remember { mutableStateOf("") }
    var activeFormat by remember { mutableStateOf("CODE_128") }
    var actionType by remember { mutableStateOf(ScanActionType.VERIFY) }
    var quantityText by remember { mutableStateOf("1") }
    var scanNote by remember { mutableStateOf("") }

    val cleanCode = activeCode.trim()
    val matchedBarcode = remember(cleanCode, barcodes) {
        if (cleanCode.isEmpty()) null
        else barcodes.firstOrNull {
            it.codeValue.equals(cleanCode, ignoreCase = true) ||
                it.linkedSku.equals(cleanCode, ignoreCase = true)
        }
    }
    val matchedInventory = remember(cleanCode, matchedBarcode, inventory) {
        if (cleanCode.isEmpty()) null
        else inventory.firstOrNull { item ->
            (matchedBarcode != null && item.id == matchedBarcode.linkedInventoryId) ||
                item.sku.equals(cleanCode, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CameraBarcodeScannerCard(
                onBarcodeDetected = { rawValue, formatKey ->
                    activeCode = rawValue
                    activeFormat = formatKey
                }
            )
        }

        item {
            OutlinedTextField(
                value = activeCode,
                onValueChange = { activeCode = it },
                label = { Text("Scanned or Manual Barcode / SKU") },
                placeholder = { Text("Point camera above or type barcode / SKU…") },
                leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_manual_code_input")
            )
        }

        if (cleanCode.isNotEmpty()) {
            item {
                val isMatched = matchedBarcode != null || matchedInventory != null
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(
                        1.dp,
                        if (isMatched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = matchedBarcode?.label ?: matchedInventory?.name ?: "Unregistered Code",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$cleanCode • $activeFormat",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                label = if (isMatched) "Matched" else "Unknown",
                                tone = if (isMatched) BadgeTone.POSITIVE else BadgeTone.WARNING
                            )
                        }

                        if (matchedInventory != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "SKU ${matchedInventory.sku} • ${HrmsFormatters.formatCurrencyCents(matchedInventory.unitPriceCents)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Stock: ${matchedInventory.quantityOnHand} ${matchedInventory.unitLabel}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Scan Action",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ScanActionType.entries) { act ->
                                FilterChip(
                                    selected = actionType == act,
                                    onClick = { actionType = act },
                                    label = { Text(act.label) }
                                )
                            }
                        }

                        if (actionType == ScanActionType.STOCK_IN || actionType == ScanActionType.STOCK_OUT) {
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Quantity (${if (actionType == ScanActionType.STOCK_IN) "+" else "-"})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = scanNote,
                            onValueChange = { scanNote = it },
                            label = { Text("Scan Note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (matchedBarcode == null) {
                                OutlinedButton(
                                    onClick = {
                                        onRegisterScannedCode(
                                            cleanCode,
                                            BarcodeFormatType.fromString(activeFormat)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("scanner_register_code_button")
                                ) {
                                    Text("Register Code")
                                }
                            }
                            Button(
                                onClick = {
                                    val qty = quantityText.toIntOrNull()?.coerceIn(1, 100000) ?: 1
                                    val resolvedLabel = matchedBarcode?.label
                                        ?: matchedInventory?.name
                                        ?: "Unregistered ($cleanCode)"
                                    onLogScan(
                                        cleanCode,
                                        activeFormat,
                                        matchedBarcode?.id ?: "",
                                        matchedInventory,
                                        resolvedLabel,
                                        actionType,
                                        qty,
                                        scanNote
                                    )
                                    scanNote = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("scanner_log_event_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log Scan")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarcodeCatalogTabContent(
    state: UiState<List<BarcodeRecord>>,
    onAdd: () -> Unit,
    onPreview: (BarcodeRecord) -> Unit,
    onEdit: (BarcodeRecord) -> Unit,
    onToggleStatus: (BarcodeRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<BarcodeStatus?>(null) }

    when (state) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> BoxErrorWrapper(state.message)
        is UiState.Success -> {
            val all = state.data
            val filtered = remember(all, query, selectedStatus) {
                val q = query.trim().lowercase()
                all.filter { item ->
                    val matchStatus = selectedStatus == null || item.statusEnum() == selectedStatus
                    val matchQuery = q.isEmpty() ||
                        item.label.lowercase().contains(q) ||
                        item.codeValue.lowercase().contains(q) ||
                        item.linkedSku.lowercase().contains(q) ||
                        item.batchOrBin.lowercase().contains(q)
                    matchStatus && matchQuery
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search barcode, label, SKU, or bin…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("barcode_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedStatus == null,
                                onClick = { selectedStatus = null },
                                label = { Text("All (${all.size})") }
                            )
                        }
                        items(BarcodeStatus.entries) { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = if (selectedStatus == st) null else st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.QrCode2,
                            title = if (all.isEmpty()) "No barcodes generated yet" else "No matching barcodes",
                            description = "Generate scannable QR codes, Code 128, EAN-13, or UPC-A labels linked to your inventory SKUs.",
                            actionLabel = "New Barcode",
                            onActionClick = onAdd,
                            actionTestTag = "empty_add_barcode_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { bc ->
                        BarcodeCatalogCard(
                            barcode = bc,
                            onPreview = { onPreview(bc) },
                            onEdit = { onEdit(bc) },
                            onToggleStatus = { onToggleStatus(bc) },
                            onDelete = { onDelete(bc.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BarcodeCatalogCard(
    barcode: BarcodeRecord,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val fmt = barcode.formatEnum()
    val thumb = remember(barcode.codeValue, fmt) {
        BarcodeBitmapGenerator.generateImageBitmap(
            content = barcode.codeValue,
            format = fmt,
            widthPx = if (fmt.is2D) 220 else 360,
            heightPx = if (fmt.is2D) 220 else 110
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = barcode.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${fmt.label} • ${barcode.categoryEnum().label}${if (barcode.batchOrBin.isNotBlank()) " • ${barcode.batchOrBin}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    label = barcode.statusEnum().label,
                    tone = if (barcode.statusEnum() == BarcodeStatus.ACTIVE) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                )
            }

            if (thumb != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = thumb,
                            contentDescription = "Barcode thumbnail for ${barcode.label}",
                            contentScale = ContentScale.Fit,
                            modifier = if (fmt.is2D) Modifier.size(56.dp) else Modifier
                                .width(136.dp)
                                .height(46.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = barcode.codeValue,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = Color.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (barcode.linkedSku.isNotBlank()) {
                                Text(
                                    text = "Linked SKU: ${barcode.linkedSku}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.DarkGray
                                )
                            }
                            Text(
                                text = "Tap to expand scannable code",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_item))
                }
                IconButton(onClick = onToggleStatus, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (barcode.statusEnum() == BarcodeStatus.ACTIVE) Icons.Rounded.Archive else Icons.Rounded.Unarchive,
                        contentDescription = "Toggle archive status"
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item))
                }
            }
        }
    }
}

@Composable
private fun ScanLogsTabContent(
    state: UiState<List<ScanLog>>,
    onGoToScanner: () -> Unit,
    onDelete: (String) -> Unit
) {
    var actionFilter by remember { mutableStateOf<ScanActionType?>(null) }

    when (state) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> BoxErrorWrapper(state.message)
        is UiState.Success -> {
            val logs = state.data
            val filtered = remember(logs, actionFilter) {
                if (actionFilter == null) logs else logs.filter { it.actionEnum() == actionFilter }
            }
            val totalStockIn = remember(logs) { logs.filter { it.actionEnum() == ScanActionType.STOCK_IN }.sumOf { it.quantityDelta } }
            val totalStockOut = remember(logs) { logs.filter { it.actionEnum() == ScanActionType.STOCK_OUT }.sumOf { -it.quantityDelta } }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Scans",
                            value = logs.size.toString(),
                            subtitle = "+$totalStockIn in / -$totalStockOut out",
                            icon = Icons.Rounded.History,
                            tone = BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Stock In",
                            value = "+$totalStockIn",
                            subtitle = "Units received",
                            icon = Icons.Rounded.QrCodeScanner,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = actionFilter == null,
                                onClick = { actionFilter = null },
                                label = { Text("All") }
                            )
                        }
                        items(ScanActionType.entries) { act ->
                            FilterChip(
                                selected = actionFilter == act,
                                onClick = { actionFilter = if (actionFilter == act) null else act },
                                label = { Text(act.label) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.QrCodeScanner,
                            title = "No scan logs yet",
                            description = "Scan any QR code or barcode to verify assets or update warehouse inventory counts.",
                            actionLabel = "Open Scanner",
                            onActionClick = onGoToScanner,
                            actionTestTag = "empty_open_scanner_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { log ->
                        val tone = when (log.actionEnum()) {
                            ScanActionType.STOCK_IN -> BadgeTone.POSITIVE
                            ScanActionType.STOCK_OUT -> BadgeTone.WARNING
                            ScanActionType.AUDIT -> BadgeTone.INFO
                            ScanActionType.VERIFY -> BadgeTone.NEUTRAL
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = log.matchedLabel.ifBlank { log.codeValue },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${log.codeValue} • ${log.format}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val timeStr = log.scannedAt?.toDate()?.time?.let { HrmsFormatters.formatTimeMillis(it) } ?: "Just now"
                                    val deltaStr = when {
                                        log.quantityDelta > 0 -> " • +${log.quantityDelta} units"
                                        log.quantityDelta < 0 -> " • ${log.quantityDelta} units"
                                        else -> ""
                                    }
                                    Text(
                                        text = "$timeStr • ${log.operatorName}$deltaStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (log.notes.isNotBlank()) {
                                        Text(
                                            text = log.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                StatusBadge(label = log.actionEnum().label, tone = tone)
                                IconButton(onClick = { onDelete(log.id) }, modifier = Modifier.size(40.dp)) {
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

@Composable
private fun BoxErrorWrapper(message: String) {
    Column(modifier = Modifier.padding(20.dp)) {
        InlineErrorBanner(message = message)
    }
}
