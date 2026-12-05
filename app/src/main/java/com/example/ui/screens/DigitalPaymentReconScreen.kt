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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.example.data.HrmsFormatters
import com.example.data.Invoice
import com.example.data.LedgerAccount
import com.example.data.LedgerVoucher
import com.example.data.PaymentDirection
import com.example.data.PaymentMappingRule
import com.example.data.SalesOrder
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.CashBookViewModel
import com.example.ui.viewmodel.DigitalPaymentReconViewModel
import com.example.ui.viewmodel.DigitalReconDraft
import com.example.ui.viewmodel.DigitalReconPhase
import com.example.ui.viewmodel.DigitalReconSessionState
import com.example.ui.viewmodel.ReconRowStatus
import com.example.ui.viewmodel.SuggestionOrigin
import com.example.ui.viewmodel.UiState

private enum class DigitalReconTab(val label: String, val testTag: String) {
    RECONCILE("Reconcile & Map", "dp_tab_reconcile"),
    LEARNED_RULES("Learned Rules", "dp_tab_rules")
}

private enum class DigitalReconFilter(val label: String) {
    ALL("All"),
    CREDITS("Credits (In)"),
    DEBITS("Debits (Out)"),
    LEARNED("Learned Hits"),
    INVOICES("Invoice Match"),
    PENDING("Pending"),
    BOOKED("Mapped")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalPaymentReconScreen(
    ledgersState: UiState<List<LedgerAccount>>,
    vouchersState: UiState<List<LedgerVoucher>>,
    invoicesState: UiState<List<Invoice>>,
    ordersState: UiState<List<SalesOrder>>,
    reconViewModel: DigitalPaymentReconViewModel,
    onNavigateBack: () -> Unit,
    onOpenLedgers: () -> Unit,
    onOpenInvoices: () -> Unit,
    onOpenDayBook: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val session by reconViewModel.session.collectAsStateWithLifecycle()
    val rulesState by reconViewModel.learnedRules.collectAsStateWithLifecycle()

    val existingLedgers = (ledgersState as? UiState.Success)?.data.orEmpty()
    val existingVouchers = (vouchersState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val learnedRules = (rulesState as? UiState.Success)?.data.orEmpty()

    val existingLedgerLookup = remember(existingLedgers) {
        existingLedgers.associateBy { CashBookViewModel.normalizeLedgerKey(it.name) }
    }

    var activeTab by rememberSaveable { mutableStateOf(DigitalReconTab.RECONCILE) }
    var selectedFilter by rememberSaveable { mutableStateOf(DigitalReconFilter.ALL) }
    var ruleSearch by rememberSaveable { mutableStateOf("") }
    var showPreviewPages by rememberSaveable { mutableStateOf(true) }
    var editingRow by remember { mutableStateOf<DigitalReconDraft?>(null) }
    var showPasteDialog by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for UPI screenshots / payment images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            activeTab = DigitalReconTab.RECONCILE
            reconViewModel.analyzeDocument(
                context = context,
                uri = uri,
                existingLedgers = existingLedgers,
                existingVouchers = existingVouchers,
                invoices = invoices,
                orders = orders
            )
        }
    }

    // Zero-permission SAF Document Picker for Bank Statement PDFs or image files
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            activeTab = DigitalReconTab.RECONCILE
            reconViewModel.analyzeDocument(
                context = context,
                uri = uri,
                existingLedgers = existingLedgers,
                existingVouchers = existingVouchers,
                invoices = invoices,
                orders = orders
            )
        }
    }

    val filteredRows = remember(session.rows, selectedFilter) {
        when (selectedFilter) {
            DigitalReconFilter.ALL -> session.rows
            DigitalReconFilter.CREDITS -> session.rows.filter { it.direction == PaymentDirection.CREDIT }
            DigitalReconFilter.DEBITS -> session.rows.filter { it.direction == PaymentDirection.DEBIT }
            DigitalReconFilter.LEARNED -> session.rows.filter { it.suggestionOrigin == SuggestionOrigin.LEARNED_RULE }
            DigitalReconFilter.INVOICES -> session.rows.filter { !it.linkedInvoiceId.isNullOrBlank() }
            DigitalReconFilter.PENDING -> session.rows.filter {
                it.status == ReconRowStatus.PENDING || it.status == ReconRowStatus.FAILED
            }
            DigitalReconFilter.BOOKED -> session.rows.filter { it.status == ReconRowStatus.BOOKED }
        }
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
                    modifier = Modifier.testTag("dp_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_upi_recon_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.upi_recon_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${learnedRules.size} learned mapping ${if (learnedRules.size == 1) "rule" else "rules"} active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeTab == DigitalReconTab.RECONCILE &&
                    (session.phase == DigitalReconPhase.REVIEWING || session.phase == DigitalReconPhase.ERROR)
                ) {
                    TextButton(
                        onClick = { reconViewModel.resetSession() },
                        modifier = Modifier.testTag("dp_new_upload_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        // Tabs: Reconcile & Map | Learned Rules (N)
        PrimaryTabRow(
            selectedTabIndex = DigitalReconTab.entries.indexOf(activeTab),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            DigitalReconTab.entries.forEach { tab ->
                val title = if (tab == DigitalReconTab.LEARNED_RULES) {
                    "${tab.label} (${learnedRules.size})"
                } else {
                    tab.label
                }
                Tab(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }

        when (activeTab) {
            DigitalReconTab.RECONCILE -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (session.phase) {
                        DigitalReconPhase.IDLE -> {
                            item {
                                DigitalReconUploadCard(
                                    learnedRulesCount = learnedRules.size,
                                    onPickScreenshot = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onPickPdfStatement = {
                                        documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                                    },
                                    onPasteText = { showPasteDialog = true }
                                )
                            }
                            item {
                                SelfLearningExplainerCard(
                                    learnedRulesCount = learnedRules.size,
                                    openInvoicesCount = invoices.count { it.statusEnum() != com.example.data.InvoiceStatus.PAID },
                                    ledgersCount = existingLedgers.size,
                                    onViewRules = { activeTab = DigitalReconTab.LEARNED_RULES }
                                )
                            }
                            item {
                                ReconQuickNavRow(
                                    onOpenLedgers = onOpenLedgers,
                                    onOpenInvoices = onOpenInvoices,
                                    onOpenDayBook = onOpenDayBook
                                )
                            }
                        }

                        DigitalReconPhase.ANALYZING -> {
                            item {
                                DigitalReconAnalyzingCard(
                                    statusMessage = session.statusMessage,
                                    previewBitmap = session.previewBitmaps.firstOrNull()
                                )
                            }
                        }

                        DigitalReconPhase.ERROR -> {
                            item {
                                DigitalReconErrorCard(
                                    message = session.errorMessage ?: "Failed to read UPI screenshot or bank statement.",
                                    previewBitmap = session.previewBitmaps.firstOrNull(),
                                    onRetryPhoto = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onRetryPdf = {
                                        documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                                    },
                                    onPasteText = { showPasteDialog = true }
                                )
                            }
                        }

                        DigitalReconPhase.REVIEWING -> {
                            item {
                                DigitalReconSummaryCard(
                                    session = session,
                                    onMapAll = { reconViewModel.acceptAndMapAllPending(existingLedgers) }
                                )
                            }

                            if (session.previewBitmaps.isNotEmpty()) {
                                item {
                                    DigitalReconPreviewStrip(
                                        bitmaps = session.previewBitmaps,
                                        expanded = showPreviewPages,
                                        onToggle = { showPreviewPages = !showPreviewPages }
                                    )
                                }
                            }

                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(DigitalReconFilter.entries) { filter ->
                                        val count = when (filter) {
                                            DigitalReconFilter.ALL -> session.rows.size
                                            DigitalReconFilter.CREDITS -> session.creditCount
                                            DigitalReconFilter.DEBITS -> session.debitCount
                                            DigitalReconFilter.LEARNED -> session.learnedHitsCount
                                            DigitalReconFilter.INVOICES -> session.invoiceMatchesCount
                                            DigitalReconFilter.PENDING -> session.pendingCount
                                            DigitalReconFilter.BOOKED -> session.bookedCount
                                        }
                                        FilterChip(
                                            selected = selectedFilter == filter,
                                            onClick = { selectedFilter = filter },
                                            label = { Text("${filter.label} ($count)") },
                                            modifier = Modifier.testTag("dp_filter_${filter.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            if (filteredRows.isEmpty()) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.QrCode2,
                                        title = if (session.rows.isEmpty()) "Queue cleared" else "No matching rows",
                                        description = if (session.rows.isEmpty()) {
                                            "Upload another UPI screenshot or bank statement PDF to continue."
                                        } else {
                                            "Switch filter back to All to inspect remaining transactions."
                                        },
                                        actionLabel = if (session.rows.isEmpty()) "New Upload" else "Show All",
                                        onActionClick = {
                                            if (session.rows.isEmpty()) reconViewModel.resetSession()
                                            else selectedFilter = DigitalReconFilter.ALL
                                        }
                                    )
                                }
                            } else {
                                itemsIndexed(filteredRows, key = { _, row -> row.id }) { index, row ->
                                    val matchedLedger = existingLedgerLookup[
                                        CashBookViewModel.normalizeLedgerKey(row.targetLedgerName)
                                    ]
                                    DigitalReconRowCard(
                                        index = index,
                                        row = row,
                                        matchedLedger = matchedLedger,
                                        batchBusy = session.isBatchBooking,
                                        onAccept = { reconViewModel.acceptAndMapRow(row.id, existingLedgers) },
                                        onEdit = { editingRow = row },
                                        onDelete = { reconViewModel.deleteDraftRow(row.id) }
                                    )
                                }
                            }

                            item {
                                ReconQuickNavRow(
                                    onOpenLedgers = onOpenLedgers,
                                    onOpenInvoices = onOpenInvoices,
                                    onOpenDayBook = onOpenDayBook
                                )
                            }
                        }
                    }

                    item { Spacer(Modifier.height(20.dp)) }
                }
            }

            DigitalReconTab.LEARNED_RULES -> {
                LearnedRulesTabContent(
                    rulesState = rulesState,
                    searchQuery = ruleSearch,
                    onSearchChange = { ruleSearch = it },
                    onDeleteRule = reconViewModel::deleteLearnedRule,
                    onGoToReconcile = { activeTab = DigitalReconTab.RECONCILE }
                )
            }
        }
    }

    if (editingRow != null) {
        val current = editingRow
        if (current != null) {
            DigitalPaymentEditDialog(
                initial = current,
                existingLedgers = existingLedgers,
                openInvoices = invoices,
                onDismiss = { editingRow = null },
                onSave = { dir, mode, vType, ledgerName, grp, cents, date, utr, desc, inv, markPaid, learn ->
                    reconViewModel.updateDraftRow(
                        rowId = current.id,
                        direction = dir,
                        paymentMode = mode,
                        voucherType = vType,
                        targetLedgerName = ledgerName,
                        targetLedgerGroup = grp,
                        amountCents = cents,
                        transactionDate = date,
                        utrOrRefNo = utr,
                        bankDescription = desc,
                        linkedInvoice = inv,
                        markInvoicePaid = markPaid,
                        learnMapping = learn
                    )
                    editingRow = null
                }
            )
        }
    }

    if (showPasteDialog) {
        DigitalPaymentPasteTextDialog(
            onDismiss = { showPasteDialog = false },
            onAnalyze = { raw ->
                showPasteDialog = false
                activeTab = DigitalReconTab.RECONCILE
                reconViewModel.analyzePastedText(
                    rawText = raw,
                    existingLedgers = existingLedgers,
                    existingVouchers = existingVouchers,
                    invoices = invoices,
                    orders = orders
                )
            }
        )
    }
}

@Composable
private fun DigitalReconUploadCard(
    learnedRulesCount: Int,
    onPickScreenshot: () -> Unit,
    onPickPdfStatement: () -> Unit,
    onPasteText: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Rounded.QrCode2,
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
                            text = "Upload UPI / Bank Statement",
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
                        text = "Upload GPay, PhonePe, Paytm, NEFT/IMPS screenshots or multi-page Bank Statement PDFs. Searches your open invoices, ledgers, and $learnedRulesCount learned rules to suggest accurate mappings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onPickScreenshot,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dp_upload_screenshot_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload UPI Screenshot / Payment Image")
            }

            OutlinedButton(
                onClick = onPickPdfStatement,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dp_upload_statement_pdf_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload Bank Statement PDF / Image")
            }

            OutlinedButton(
                onClick = onPasteText,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("dp_paste_sms_button")
            ) {
                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Paste Bank SMS / Statement Text")
            }
        }
    }
}

@Composable
private fun SelfLearningExplainerCard(
    learnedRulesCount: Int,
    openInvoicesCount: Int,
    ledgersCount: Int,
    onViewRules: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Smart Search & Continuous Learning",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "• Searches $openInvoicesCount open invoices, $ledgersCount ledgers & Day Book UTRs for duplicates.\n• Every time you Accept or Edit a mapping, it saves the UPI ID / party rule so future statements map faster and closer to 100% accuracy.\n• Even inside the same bank statement, learning 1 row immediately updates matching pending rows!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (learnedRulesCount > 0) {
                TextButton(onClick = onViewRules) {
                    Text("Inspect $learnedRulesCount Learned Rules")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DigitalReconAnalyzingCard(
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
                    contentDescription = "Payment screenshot or statement being analyzed",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            CircularProgressIndicator()
            Text(
                text = statusMessage.ifBlank { "Analyzing UPI & Bank Statement…" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Extracting UTRs, UPI IDs, amounts, and cross-matching invoices & learned rules…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DigitalReconErrorCard(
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
                    text = "Could Not Read Payment Document",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Uploaded payment image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onRetryPhoto, modifier = Modifier.weight(1f)) { Text("Screenshot") }
                OutlinedButton(onClick = onRetryPdf, modifier = Modifier.weight(1f)) { Text("PDF") }
                TextButton(onClick = onPasteText) { Text("Paste") }
            }
        }
    }
}

@Composable
private fun DigitalReconSummaryCard(
    session: DigitalReconSessionState,
    onMapAll: () -> Unit
) {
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
                        text = session.documentTitle.ifBlank { "UPI / Bank Reconciliation" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (session.bankOrAppName.isNotBlank()) {
                        Text(
                            text = "Detected: ${session.bankOrAppName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                StatusBadge(
                    label = "${session.bookedCount}/${session.rows.size} Mapped",
                    tone = if (session.pendingCount == 0 && session.rows.isNotEmpty()) BadgeTone.POSITIVE else BadgeTone.INFO
                )
            }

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
                            text = "CREDITS • IN (${session.creditCount})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(session.totalCreditsCents),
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
                            text = "DEBITS • OUT (${session.debitCount})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(session.totalDebitsCents),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge(
                    label = "${session.learnedHitsCount} Learned Hits",
                    tone = if (session.learnedHitsCount > 0) BadgeTone.INFO else BadgeTone.NEUTRAL
                )
                StatusBadge(
                    label = "${session.invoiceMatchesCount} Invoice Matches",
                    tone = if (session.invoiceMatchesCount > 0) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                )
            }

            if (session.isBatchBooking) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = session.batchProgressText ?: "Mapping transactions & saving learned rules…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (session.pendingCount > 0) {
                Button(
                    onClick = onMapAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dp_accept_all_button")
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Accept & Map All Pending (${session.pendingCount})")
                }
            }
        }
    }
}

@Composable
private fun DigitalReconPreviewStrip(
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
                    text = "Uploaded Proof (${bitmaps.size} ${if (bitmaps.size == 1) "page" else "pages"})",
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
                            contentDescription = "Uploaded statement page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(200.dp)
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
private fun DigitalReconRowCard(
    index: Int,
    row: DigitalReconDraft,
    matchedLedger: LedgerAccount?,
    batchBusy: Boolean,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isCredit = row.direction == PaymentDirection.CREDIT
    val accentColor = if (isCredit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val isBooked = row.status == ReconRowStatus.BOOKED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dp_row_card_$index"),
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
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(172.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top badges: Payment Mode + Direction + Suggestion Origin (Learned / Invoice / AI)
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
                            label = "${row.paymentMode.label} • ${if (isCredit) "CR" else "DR"}",
                            tone = if (isCredit) BadgeTone.POSITIVE else BadgeTone.WARNING
                        )
                        val originLabel = if (row.suggestionOrigin == SuggestionOrigin.LEARNED_RULE && row.matchedRuleUses > 0) {
                            "Learned (${row.matchedRuleUses}x)"
                        } else {
                            row.suggestionOrigin.label
                        }
                        val originTone = when (row.suggestionOrigin) {
                            SuggestionOrigin.LEARNED_RULE -> BadgeTone.INFO
                            SuggestionOrigin.INVOICE_MATCH -> BadgeTone.POSITIVE
                            SuggestionOrigin.LEDGER_MATCH -> BadgeTone.INFO
                            SuggestionOrigin.USER_EDITED -> BadgeTone.POSITIVE
                            SuggestionOrigin.AI_SUGGESTION -> BadgeTone.NEUTRAL
                        }
                        StatusBadge(label = originLabel, tone = originTone)
                    }
                }

                // Counterparty & Amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.counterpartyName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = buildString {
                                append(row.transactionDate)
                                if (row.upiId.isNotBlank()) append(" • ${row.upiId}")
                                if (row.utrOrRefNo.isNotBlank()) append(" • UTR: ${row.utrOrRefNo}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${if (isCredit) "+" else "-"}${HrmsFormatters.formatCurrencyCents(row.amountCents)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor
                    )
                }

                // Suggested Mapping Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Map → ${row.targetLedgerName}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            StatusBadge(
                                label = if (matchedLedger != null) "Existing" else "Auto-Create",
                                tone = if (matchedLedger != null) BadgeTone.INFO else BadgeTone.NEUTRAL
                            )
                        }
                        Text(
                            text = "${row.voucherType.label} (${row.partyEntrySide().shortLabel}) • ${row.targetLedgerGroup.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (row.suggestionReason.isNotBlank()) {
                            Text(
                                text = row.suggestionReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Matched Open Invoice Callout
                if (!row.linkedInvoiceNumber.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = buildString {
                                    append("Linked Invoice: ${row.linkedInvoiceNumber}")
                                    if (!row.linkedInvoiceCustomer.isNullOrBlank()) append(" (${row.linkedInvoiceCustomer})")
                                    if (row.markInvoicePaid) append(" • Will mark PAID")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Related Sales Order Hint
                if (!row.relatedOrderNumber.isNullOrBlank() && row.linkedInvoiceNumber.isNullOrBlank()) {
                    Text(
                        text = "Related Sales Order found: ${row.relatedOrderNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                // Duplicate UTR Warning
                if (!row.duplicateWarning.isNullOrBlank() && !isBooked) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = row.duplicateWarning,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (row.status == ReconRowStatus.FAILED && !row.errorMessage.isNullOrBlank()) {
                    Text(
                        text = row.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Booking status or Accept / Edit / Delete controls
                when (row.status) {
                    ReconRowStatus.BOOKING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Mapping transaction & learning rule…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    ReconRowStatus.BOOKED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Mapped",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = buildString {
                                        append("Mapped ${row.bookedVoucherNumber.orEmpty()}")
                                        if (row.ledgerAutoCreated) append(" • Ledger created")
                                        if (row.invoiceMarkedPaid) append(" • Invoice Paid")
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!row.ruleLearnedLabel.isNullOrBlank()) {
                                Text(
                                    text = "Learned: ${row.ruleLearnedLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    ReconRowStatus.PENDING, ReconRowStatus.FAILED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onAccept,
                                enabled = !batchBusy,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("dp_accept_$index")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (row.status == ReconRowStatus.FAILED) "Retry Map" else "Accept & Map")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = onEdit,
                                    enabled = !batchBusy,
                                    modifier = Modifier.testTag("dp_edit_$index")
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
                                    modifier = Modifier.testTag("dp_delete_$index")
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
private fun LearnedRulesTabContent(
    rulesState: UiState<List<PaymentMappingRule>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onGoToReconcile: () -> Unit
) {
    val allRules = (rulesState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allRules, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allRules
        else allRules.filter { r ->
            r.displayPattern.lowercase().contains(q) ||
                r.targetLedgerName.lowercase().contains(q) ||
                r.lastNarrationSample.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search UPI ID, party pattern, or ledger…") },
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

        if (rulesState is UiState.Loading) {
            item { LoadingPanel() }
        } else if (allRules.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Psychology,
                    title = "No learned mapping rules yet",
                    description = "Upload a UPI screenshot or bank statement and click Accept & Map. Every confirmed UPI ID or merchant pattern is saved here automatically to make future mapping faster.",
                    actionLabel = "Upload Statement",
                    onActionClick = onGoToReconcile
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Search,
                    title = "No matching learned rules",
                    description = "Clear the search query to see all saved mapping patterns.",
                    actionLabel = "Clear Search",
                    onActionClick = { onSearchChange("") }
                )
            }
        } else {
            items(filtered, key = { it.id }) { rule ->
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(
                                    label = "${rule.modeEnum().label} • ${if (rule.directionEnum() == PaymentDirection.CREDIT) "CR" else "DR"}",
                                    tone = if (rule.directionEnum() == PaymentDirection.CREDIT) BadgeTone.POSITIVE else BadgeTone.WARNING
                                )
                                StatusBadge(
                                    label = "Used ${rule.matchCount}x",
                                    tone = BadgeTone.INFO
                                )
                            }
                            Text(
                                text = "${rule.displayPattern} → ${rule.targetLedgerName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${rule.groupEnum().label} • ${rule.voucherTypeEnum().label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rule.lastNarrationSample.isNotBlank()) {
                                Text(
                                    text = "Last seen: ${rule.lastNarrationSample}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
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

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ReconQuickNavRow(
    onOpenLedgers: () -> Unit,
    onOpenInvoices: () -> Unit,
    onOpenDayBook: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onOpenLedgers,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Ledgers", maxLines = 1)
        }
        OutlinedButton(
            onClick = onOpenInvoices,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Invoices", maxLines = 1)
        }
        OutlinedButton(
            onClick = onOpenDayBook,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Day Book", maxLines = 1)
        }
    }
}
