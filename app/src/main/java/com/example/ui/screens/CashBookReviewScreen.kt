package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.CashBookSide
import com.example.ai.ExtractionConfidence
import com.example.data.HrmsFormatters
import com.example.data.LedgerAccount
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.CashBookDraftEntry
import com.example.ui.viewmodel.CashBookEntryStatus
import com.example.ui.viewmodel.CashBookPhase
import com.example.ui.viewmodel.CashBookSessionState
import com.example.ui.viewmodel.CashBookViewModel
import com.example.ui.viewmodel.UiState

private enum class CashBookFilter(val label: String) {
    ALL("All"),
    RECEIPTS("Left: Receipts"),
    PAYMENTS("Right: Payments"),
    PENDING("Pending"),
    BOOKED("Booked")
}

@Composable
fun CashBookReviewScreen(
    ledgersState: UiState<List<LedgerAccount>>,
    cashBookViewModel: CashBookViewModel,
    onNavigateBack: () -> Unit,
    onOpenLedgers: () -> Unit,
    onOpenDayBook: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val session by cashBookViewModel.state.collectAsStateWithLifecycle()
    val existingLedgers = (ledgersState as? UiState.Success)?.data.orEmpty()

    val existingLedgerLookup = remember(existingLedgers) {
        existingLedgers.associateBy { CashBookViewModel.normalizeLedgerKey(it.name) }
    }

    var selectedFilter by rememberSaveable { mutableStateOf(CashBookFilter.ALL) }
    var showPreviewPages by rememberSaveable { mutableStateOf(true) }
    var editingEntry by remember { mutableStateOf<CashBookDraftEntry?>(null) }
    var showAddManualDialog by remember { mutableStateOf(false) }
    var showPasteTextDialog by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for Cash Book page photos / screenshots
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cashBookViewModel.analyzeCashBookFile(context, uri, existingLedgers)
        }
    }

    // Zero-permission SAF Document Picker for Cash Book PDFs or images
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            cashBookViewModel.analyzeCashBookFile(context, uri, existingLedgers)
        }
    }

    val filteredEntries = remember(session.entries, selectedFilter) {
        when (selectedFilter) {
            CashBookFilter.ALL -> session.entries
            CashBookFilter.RECEIPTS -> session.entries.filter { it.side == CashBookSide.RECEIPT }
            CashBookFilter.PAYMENTS -> session.entries.filter { it.side == CashBookSide.PAYMENT }
            CashBookFilter.PENDING -> session.entries.filter {
                it.status == CashBookEntryStatus.PENDING || it.status == CashBookEntryStatus.FAILED
            }
            CashBookFilter.BOOKED -> session.entries.filter { it.status == CashBookEntryStatus.BOOKED }
        }
    }

    val missingLedgerNames = remember(session.entries, existingLedgerLookup) {
        session.entries
            .filter { it.status != CashBookEntryStatus.BOOKED }
            .map { it.ledgerName.trim() }
            .filter { name ->
                name.length >= 2 && !existingLedgerLookup.containsKey(CashBookViewModel.normalizeLedgerKey(name))
            }
            .distinctBy { CashBookViewModel.normalizeLedgerKey(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("cashbook_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_cashbook_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cashbook_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.cashbook_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (session.phase == CashBookPhase.REVIEWING || session.phase == CashBookPhase.ERROR) {
                    TextButton(
                        onClick = { cashBookViewModel.resetSession() },
                        modifier = Modifier.testTag("cashbook_new_scan_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (session.phase) {
                CashBookPhase.IDLE -> {
                    item {
                        CashBookHeroUploadCard(
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickPdfOrFile = {
                                documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                            },
                            onPasteText = { showPasteTextDialog = true },
                            onAddManual = { showAddManualDialog = true }
                        )
                    }
                    item {
                        CashBookMappingLegendCard(existingLedgersCount = existingLedgers.size)
                    }
                    item {
                        QuickBookLinksRow(
                            onOpenLedgers = onOpenLedgers,
                            onOpenDayBook = onOpenDayBook
                        )
                    }
                }

                CashBookPhase.ANALYZING -> {
                    item {
                        CashBookAnalyzingCard(
                            statusMessage = session.statusMessage,
                            previewBitmap = session.previewBitmaps.firstOrNull()
                        )
                    }
                }

                CashBookPhase.ERROR -> {
                    item {
                        CashBookErrorCard(
                            message = session.errorMessage ?: "Could not read Cash Book.",
                            previewBitmap = session.previewBitmaps.firstOrNull(),
                            onRetryPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRetryPdf = {
                                documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                            },
                            onPasteText = { showPasteTextDialog = true }
                        )
                    }
                }

                CashBookPhase.REVIEWING -> {
                    // T-Account Summary Card
                    item {
                        CashBookSummaryCard(
                            session = session,
                            missingLedgersCount = missingLedgerNames.size,
                            onAddManual = { showAddManualDialog = true },
                            onBookAll = { cashBookViewModel.acceptAndBookAllPending(existingLedgers) }
                        )
                    }

                    // Collapsible uploaded page preview strip
                    if (session.previewBitmaps.isNotEmpty()) {
                        item {
                            CashBookPreviewStrip(
                                bitmaps = session.previewBitmaps,
                                expanded = showPreviewPages,
                                onToggle = { showPreviewPages = !showPreviewPages }
                            )
                        }
                    }

                    // Missing Ledgers Preview Banner
                    if (missingLedgerNames.isNotEmpty()) {
                        item {
                            MissingLedgersNoticeCard(missingLedgerNames = missingLedgerNames)
                        }
                    }

                    // Filter Chips
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CashBookFilter.entries) { filter ->
                                val count = when (filter) {
                                    CashBookFilter.ALL -> session.entries.size
                                    CashBookFilter.RECEIPTS -> session.receiptCount
                                    CashBookFilter.PAYMENTS -> session.paymentCount
                                    CashBookFilter.PENDING -> session.pendingCount
                                    CashBookFilter.BOOKED -> session.bookedCount
                                }
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier.testTag("cb_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }

                    if (filteredEntries.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.MenuBook,
                                title = if (session.entries.isEmpty()) "Review queue is empty" else "No entries in this filter",
                                description = if (session.entries.isEmpty()) {
                                    "Scan another Cash Book page or add an entry manually."
                                } else {
                                    "Switch to All to see the remaining Cash Book entries."
                                },
                                actionLabel = if (session.entries.isEmpty()) "Scan Cash Book" else "Show All",
                                onActionClick = {
                                    if (session.entries.isEmpty()) cashBookViewModel.resetSession()
                                    else selectedFilter = CashBookFilter.ALL
                                }
                            )
                        }
                    } else {
                        itemsIndexed(filteredEntries, key = { _, item -> item.id }) { index, entry ->
                            val matchedLedger = existingLedgerLookup[
                                CashBookViewModel.normalizeLedgerKey(entry.ledgerName)
                            ]
                            CashBookReviewRowCard(
                                index = index,
                                entry = entry,
                                matchedLedger = matchedLedger,
                                batchBusy = session.isBatchBooking,
                                onAcceptAndBook = {
                                    cashBookViewModel.acceptAndBookEntry(entry.id, existingLedgers)
                                },
                                onEdit = { editingEntry = entry },
                                onDelete = { cashBookViewModel.deleteDraftEntry(entry.id) }
                            )
                        }
                    }

                    // Bottom quick links to inspect created Ledgers and Day Book Vouchers
                    item {
                        QuickBookLinksRow(
                            onOpenLedgers = onOpenLedgers,
                            onOpenDayBook = onOpenDayBook
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (editingEntry != null) {
        val current = editingEntry
        CashBookEntryEditDialog(
            initial = current,
            existingLedgers = existingLedgers,
            onDismiss = { editingEntry = null },
            onSave = { side, date, name, grp, cents, refNo, narr ->
                if (current != null) {
                    cashBookViewModel.updateDraftEntry(
                        entryId = current.id,
                        side = side,
                        entryDate = date,
                        ledgerName = name,
                        suggestedLedgerGroup = grp,
                        amountCents = cents,
                        referenceNo = refNo,
                        narration = narr
                    )
                }
                editingEntry = null
            }
        )
    }

    if (showAddManualDialog) {
        CashBookEntryEditDialog(
            initial = null,
            existingLedgers = existingLedgers,
            onDismiss = { showAddManualDialog = false },
            onSave = { side, date, name, grp, cents, refNo, narr ->
                cashBookViewModel.addManualDraftEntry(
                    side = side,
                    entryDate = date,
                    ledgerName = name,
                    suggestedLedgerGroup = grp,
                    amountCents = cents,
                    referenceNo = refNo,
                    narration = narr
                )
                showAddManualDialog = false
            }
        )
    }

    if (showPasteTextDialog) {
        CashBookTextInputDialog(
            onDismiss = { showPasteTextDialog = false },
            onAnalyzeText = { raw ->
                showPasteTextDialog = false
                cashBookViewModel.analyzeCashBookText(raw, existingLedgers)
            }
        )
    }
}

@Composable
private fun CashBookHeroUploadCard(
    onPickPhoto: () -> Unit,
    onPickPdfOrFile: () -> Unit,
    onPasteText: () -> Unit,
    onAddManual: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp).size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Upload Your Cash Book",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Scan a handwritten or printed two-sided Cash Book page. AI reads Left (Receipts) & Right (Payments), flags missing ledgers, and lets you Accept, Edit, or Delete every row before booking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onPickPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cashbook_upload_photo_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload Cash Book Photo / Screenshot")
            }

            OutlinedButton(
                onClick = onPickPdfOrFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cashbook_upload_pdf_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload Cash Book PDF / Document")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPasteText,
                    modifier = Modifier.weight(1f).testTag("cashbook_paste_text_button")
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste Text", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddManual,
                    modifier = Modifier.weight(1f).testTag("cashbook_add_manual_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual Row", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CashBookMappingLegendCard(existingLedgersCount: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Two-Sided Cash Book Double-Entry Rules",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        StatusBadge(label = "LEFT HAND", tone = BadgeTone.POSITIVE)
                        Text(
                            text = "Receipts (To…)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Posts Receipt voucher & Credits party/income ledger.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        StatusBadge(label = "RIGHT HAND", tone = BadgeTone.WARNING)
                        Text(
                            text = "Payments (By…)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Posts Payment voucher & Debits expense/supplier ledger.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = "Matches against your $existingLedgersCount existing ledgers automatically. Any missing ledger is auto-created when you Accept & Book.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CashBookAnalyzingCard(
    statusMessage: String,
    previewBitmap: Bitmap?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Cash Book page being analyzed",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            CircularProgressIndicator()
            Text(
                text = statusMessage.ifBlank { "Reading Cash Book entries…" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Separating Left-Hand Receipts and Right-Hand Payments & identifying ledgers…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CashBookErrorCard(
    message: String,
    previewBitmap: Bitmap?,
    onRetryPhoto: () -> Unit,
    onRetryPdf: () -> Unit,
    onPasteText: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                    text = "Could Not Read Cash Book",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Uploaded cash book preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onRetryPhoto, modifier = Modifier.weight(1f)) {
                    Text("Try Photo")
                }
                OutlinedButton(onClick = onRetryPdf, modifier = Modifier.weight(1f)) {
                    Text("Try PDF")
                }
                TextButton(onClick = onPasteText) {
                    Text("Paste")
                }
            }
        }
    }
}

@Composable
private fun CashBookSummaryCard(
    session: CashBookSessionState,
    missingLedgersCount: Int,
    onAddManual: () -> Unit,
    onBookAll: () -> Unit
) {
    val netCents = session.totalReceiptsCents - session.totalPaymentsCents
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.bookTitle.ifBlank { "Cash Book Review" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (session.summaryMessage.isNotBlank()) {
                        Text(
                            text = session.summaryMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onAddManual,
                    modifier = Modifier.testTag("cashbook_review_add_row")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add manual entry",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Left vs Right T-Account Totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "LEFT • RECEIPTS (${session.receiptCount})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(session.totalReceiptsCents),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "RIGHT • PAYMENTS (${session.paymentCount})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(session.totalPaymentsCents),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Net & Opening/Closing metadata row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        val sign = if (netCents >= 0L) "+" else "-"
                        append("Net Cash Flow: $sign${HrmsFormatters.formatCurrencyCents(kotlin.math.abs(netCents))}")
                        session.openingBalanceCents?.let {
                            append(" • Op: ${HrmsFormatters.formatCompactCurrencyCents(it)}")
                        }
                        session.closingBalanceCents?.let {
                            append(" • Cl: ${HrmsFormatters.formatCompactCurrencyCents(it)}")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(
                    label = "${session.bookedCount}/${session.entries.size} Booked",
                    tone = if (session.pendingCount == 0 && session.entries.isNotEmpty()) BadgeTone.POSITIVE else BadgeTone.INFO
                )
            }

            if (session.isBatchBooking) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = session.batchProgressText ?: "Booking Cash Book entries…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (session.pendingCount > 0) {
                Button(
                    onClick = onBookAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cashbook_accept_all_button")
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (missingLedgersCount > 0) {
                            "Accept & Book All (${session.pendingCount}) • +$missingLedgersCount Ledgers"
                        } else {
                            "Accept & Book All Pending (${session.pendingCount})"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CashBookPreviewStrip(
    bitmaps: List<Bitmap>,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Scanned Cash Book (${bitmaps.size} ${if (bitmaps.size == 1) "page" else "pages"})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onToggle) {
                    Text(if (expanded) "Hide" else "Show")
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (expanded) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(bitmaps) { idx, bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Cash book page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(220.dp)
                                .height(130.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingLedgersNoticeCard(missingLedgerNames: List<String>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${missingLedgerNames.size} new ${if (missingLedgerNames.size == 1) "ledger" else "ledgers"} will be auto-created on booking:",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = missingLedgerNames.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CashBookReviewRowCard(
    index: Int,
    entry: CashBookDraftEntry,
    matchedLedger: LedgerAccount?,
    batchBusy: Boolean,
    onAcceptAndBook: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isReceipt = entry.side == CashBookSide.RECEIPT
    val accentColor = if (isReceipt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val isBooked = entry.status == CashBookEntryStatus.BOOKED
    val isBooking = entry.status == CashBookEntryStatus.BOOKING

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cb_review_card_$index"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isBooked) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isBooked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left vertical accent stripe (Teal/Primary for Receipt, Rose/Error for Payment)
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(148.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top pills: Side + Ledger match status + Confidence
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            label = if (isReceipt) "LEFT • RECEIPT" else "RIGHT • PAYMENT",
                            tone = if (isReceipt) BadgeTone.POSITIVE else BadgeTone.WARNING
                        )
                        if (!isBooked) {
                            StatusBadge(
                                label = if (matchedLedger != null) "Existing Ledger" else "Auto-Create Ledger",
                                tone = if (matchedLedger != null) BadgeTone.INFO else BadgeTone.NEUTRAL
                            )
                        }
                    }
                    if (!isBooked && entry.confidence != ExtractionConfidence.HIGH) {
                        StatusBadge(
                            label = entry.confidence.label,
                            tone = BadgeTone.WARNING
                        )
                    }
                }

                // Ledger Name & Amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.ledgerName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(matchedLedger?.groupEnum() ?: entry.suggestedLedgerGroup).label} • ${entry.partyEntrySide().label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = HrmsFormatters.formatCurrencyCents(entry.amountCents),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor
                    )
                }

                // Date, Ref & Narration
                Text(
                    text = buildString {
                        append(entry.entryDate)
                        if (entry.referenceNo.isNotBlank()) append(" • Ref: ${entry.referenceNo}")
                        if (entry.narration.isNotBlank()) append(" • ${entry.narration}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (entry.status == CashBookEntryStatus.FAILED && !entry.errorMessage.isNullOrBlank()) {
                    Text(
                        text = entry.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Status or Accept / Edit / Delete Action Row
                when (entry.status) {
                    CashBookEntryStatus.BOOKING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Creating ledger & booking voucher…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    CashBookEntryStatus.BOOKED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Booked",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    append("Booked ${entry.bookedVoucherNumber.orEmpty()}")
                                    if (entry.ledgerAutoCreated) append(" • Ledger auto-created")
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    CashBookEntryStatus.PENDING, CashBookEntryStatus.FAILED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onAcceptAndBook,
                                enabled = !batchBusy,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("cb_accept_$index")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (entry.status == CashBookEntryStatus.FAILED) "Retry Book" else "Accept & Book")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = onEdit,
                                    enabled = !batchBusy,
                                    modifier = Modifier.testTag("cb_edit_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_item),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onDelete,
                                    enabled = !batchBusy,
                                    modifier = Modifier.testTag("cb_delete_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_item),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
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
private fun QuickBookLinksRow(
    onOpenLedgers: () -> Unit,
    onOpenDayBook: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onOpenLedgers,
            modifier = Modifier.weight(1f).testTag("cashbook_goto_ledgers")
        ) {
            Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("View Ledgers", maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
        }
        OutlinedButton(
            onClick = onOpenDayBook,
            modifier = Modifier.weight(1f).testTag("cashbook_goto_vouchers")
        ) {
            Icon(Icons.Rounded.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Day Book", maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
        }
    }
}
