package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ExtractedPurchaseBill
import com.example.data.BusinessSettings
import com.example.data.CreditDebitNote
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.LedgerAccount
import com.example.data.NoteStatus
import com.example.data.NoteType
import com.example.data.PurchaseBill
import com.example.data.PurchaseBillStatus
import com.example.ui.theme.PeopleDeskThemeTokens
import com.example.ui.viewmodel.ErpSuiteViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun PurchasesNotesScreen(
    erpSuiteViewModel: ErpSuiteViewModel,
    settings: BusinessSettings,
    purchaseBillsState: UiState<List<PurchaseBill>>,
    notesState: UiState<List<CreditDebitNote>>,
    ledgers: List<LedgerAccount>,
    inventory: List<InventoryItem>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val context = LocalContext.current
    val scanState by erpSuiteViewModel.billScanState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showBillDialog by remember { mutableStateOf(false) }
    var prefillExtractedBill by remember { mutableStateOf<ExtractedPurchaseBill?>(null) }
    var paymentTargetBill by remember { mutableStateOf<PurchaseBill?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            erpSuiteViewModel.scanPurchaseBillDocument(context, uri)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            erpSuiteViewModel.scanPurchaseBillDocument(context, uri)
        }
    }

    val bills = (purchaseBillsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val semantic = PeopleDeskThemeTokens.semantic

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        prefillExtractedBill = null
                        showBillDialog = true
                    } else {
                        showNoteDialog = true
                    }
                },
                modifier = Modifier.testTag("purchases_notes_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (selectedTab == 0) "Add Purchase Bill" else "Issue Credit/Debit Note")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("purchases_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Purchases, ITC & Notes",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vendor bills, AI bill scanner, Input Tax Credit & Credit/Debit Notes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Purchase Bills (${bills.size})") },
                        modifier = Modifier.testTag("tab_purchase_bills")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Credit & Debit Notes (${notes.size})") },
                        modifier = Modifier.testTag("tab_credit_debit_notes")
                    )
                }

                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Summary Strip
                        item {
                            val totalPayable = bills.sumOf { it.balanceDueCents() }
                            val totalItc = bills.filter { it.itcEligible }.sumOf { it.totalTaxCents() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SummaryMiniTile(
                                    label = "Vendor Payable",
                                    value = HrmsFormatters.formatCompactCurrencyCents(totalPayable),
                                    accent = semantic.warning,
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryMiniTile(
                                    label = "Eligible ITC",
                                    value = HrmsFormatters.formatCompactCurrencyCents(totalItc),
                                    accent = semantic.positive,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // AI Purchase Bill Scanner Hero Card
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "AI Supplier Bill & Receipt Scanner",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "Upload any vendor invoice photo or PDF. AI extracts GSTIN, CGST/SGST/IGST, HSN & ITC eligibility — review to Accept, Edit, or Discard.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )

                                    if (scanState.isScanning) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            Text(
                                                "Extracting supplier GSTIN, taxes & line items…",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    photoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("scan_bill_photo_button")
                                            ) {
                                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Scan Photo")
                                            }
                                            FilledTonalButton(
                                                onClick = { pdfPicker.launch(arrayOf("application/pdf", "image/*")) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("scan_bill_pdf_button")
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Upload PDF")
                                            }
                                        }
                                    }

                                    scanState.errorMessage?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        // Interactive AI Review Card (Accept / Edit / Delete)
                        scanState.extractedBill?.let { extracted ->
                            item {
                                ScannedBillReviewCard(
                                    extracted = extracted,
                                    onAcceptAndBook = {
                                        erpSuiteViewModel.savePurchaseBill(
                                            billNumber = extracted.billNumber,
                                            vendorName = extracted.vendorName,
                                            vendorGstin = extracted.vendorGstin,
                                            billDate = extracted.billDate,
                                            dueDate = extracted.dueDate,
                                            itemSummary = extracted.itemSummary,
                                            hsnCode = extracted.hsnCode,
                                            taxableCents = extracted.taxableCents,
                                            cgstCents = extracted.cgstCents,
                                            sgstCents = extracted.sgstCents,
                                            igstCents = extracted.igstCents,
                                            paidAmountCents = 0L,
                                            category = extracted.category,
                                            itcEligible = extracted.itcEligible,
                                            notes = extracted.notes,
                                            existingLedgers = ledgers,
                                            existingInventory = inventory
                                        )
                                    },
                                    onEditBeforeBook = {
                                        prefillExtractedBill = extracted
                                        showBillDialog = true
                                    },
                                    onDiscard = { erpSuiteViewModel.clearScannedBill() }
                                )
                            }
                        }

                        if (bills.isEmpty()) {
                            item {
                                EmptyStateBanner(
                                    title = "No Purchase Bills Yet",
                                    subtitle = "Scan a supplier bill photo/PDF above or tap + to log a purchase and track Input Tax Credit (ITC)."
                                )
                            }
                        } else {
                            items(bills, key = { it.id }) { bill ->
                                PurchaseBillCard(
                                    bill = bill,
                                    onRecordPayment = { paymentTargetBill = bill },
                                    onDelete = { erpSuiteViewModel.deletePurchaseBill(bill) }
                                )
                            }
                        }

                        item { Spacer(Modifier.height(72.dp)) }
                    }
                } else {
                    // CREDIT & DEBIT NOTES TAB
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            val totalCn = notes.filter { it.typeEnum() == NoteType.CREDIT_NOTE }.sumOf { it.totalCents }
                            val totalDn = notes.filter { it.typeEnum() == NoteType.DEBIT_NOTE }.sumOf { it.totalCents }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SummaryMiniTile(
                                    label = "Sales Credit Notes",
                                    value = HrmsFormatters.formatCompactCurrencyCents(totalCn),
                                    accent = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryMiniTile(
                                    label = "Purchase Debit Notes",
                                    value = HrmsFormatters.formatCompactCurrencyCents(totalDn),
                                    accent = semantic.info,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (notes.isEmpty()) {
                            item {
                                EmptyStateBanner(
                                    title = "No Credit or Debit Notes",
                                    subtitle = "Tap + to issue a Sales Return Credit Note (auto-reflected in GSTR-1) or a Purchase Return Debit Note."
                                )
                            }
                        } else {
                            items(notes, key = { it.id }) { note ->
                                CreditDebitNoteCard(
                                    note = note,
                                    onMarkAdjusted = { erpSuiteViewModel.markNoteAdjusted(note) },
                                    onDelete = { erpSuiteViewModel.deleteNote(note) }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }

    if (showBillDialog) {
        PurchaseBillFormDialog(
            settings = settings,
            existingCount = bills.size,
            prefill = prefillExtractedBill,
            inventory = inventory,
            onDismiss = {
                showBillDialog = false
                prefillExtractedBill = null
            },
            onConfirm = { form ->
                erpSuiteViewModel.savePurchaseBill(
                    billNumber = form.billNumber,
                    vendorName = form.vendorName,
                    vendorGstin = form.vendorGstin,
                    billDate = form.billDate,
                    dueDate = form.dueDate,
                    itemSummary = form.itemSummary,
                    hsnCode = form.hsnCode,
                    taxableCents = form.taxableCents,
                    cgstCents = form.cgstCents,
                    sgstCents = form.sgstCents,
                    igstCents = form.igstCents,
                    paidAmountCents = form.paidAmountCents,
                    category = form.category,
                    itcEligible = form.itcEligible,
                    notes = form.notes,
                    existingLedgers = ledgers,
                    existingInventory = inventory,
                    stockInItemId = form.stockInItemId,
                    stockInQuantity = form.stockInQuantity
                )
                showBillDialog = false
                prefillExtractedBill = null
            }
        )
    }

    paymentTargetBill?.let { target ->
        RecordPaymentAmountDialog(
            title = "Pay Vendor Bill ${target.billNumber}",
            partyName = target.vendorName,
            totalCents = target.totalCents,
            alreadyPaidCents = target.paidAmountCents,
            paymentAccounts = ledgers.filter {
                it.groupEnum() == com.example.data.LedgerGroupType.BANK_ACCOUNT ||
                    it.groupEnum() == com.example.data.LedgerGroupType.CASH_IN_HAND
            },
            onDismiss = { paymentTargetBill = null },
            onConfirm = { amountCents, accountLedger ->
                erpSuiteViewModel.recordPurchaseBillPayment(target, amountCents, accountLedger, ledgers)
                paymentTargetBill = null
            }
        )
    }

    if (showNoteDialog) {
        CreditDebitNoteFormDialog(
            settings = settings,
            existingCount = notes.size,
            onDismiss = { showNoteDialog = false },
            onConfirm = { noteNo, type, party, gstin, origDoc, date, reason, taxable, tax, noteText ->
                erpSuiteViewModel.addCreditDebitNote(
                    noteNumber = noteNo,
                    noteType = type,
                    partyName = party,
                    partyGstin = gstin,
                    originalDocNumber = origDoc,
                    noteDate = date,
                    reason = reason,
                    taxableCents = taxable,
                    taxCents = tax,
                    notes = noteText,
                    existingLedgers = ledgers
                )
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun ScannedBillReviewCard(
    extracted: ExtractedPurchaseBill,
    onAcceptAndBook: () -> Unit,
    onEditBeforeBook: () -> Unit,
    onDiscard: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanned_bill_review_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI Extracted Bill — Review",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = semantic.positive
                )
                Surface(
                    color = if (extracted.itcEligible) semantic.positiveContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (extracted.itcEligible) "ITC Eligible" else "No ITC",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(extracted.summaryMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${extracted.vendorName}  •  #${extracted.billNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (extracted.vendorGstin.isNotBlank()) {
                Text("GSTIN: ${extracted.vendorGstin}  |  HSN: ${extracted.hsnCode.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
            }
            Text(extracted.itemSummary, style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Taxable: ${HrmsFormatters.formatCurrencyCents(extracted.taxableCents)}", style = MaterialTheme.typography.labelMedium)
                Text(
                    "GST: ${HrmsFormatters.formatCurrencyCents(extracted.cgstCents + extracted.sgstCents + extracted.igstCents)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    "Total: ${HrmsFormatters.formatCurrencyCents(extracted.totalCents)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAcceptAndBook,
                    modifier = Modifier.weight(1f).testTag("accept_scanned_bill_btn")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Accept & Book")
                }
                OutlinedButton(
                    onClick = onEditBeforeBook,
                    modifier = Modifier.testTag("edit_scanned_bill_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                IconButton(onClick = onDiscard, modifier = Modifier.testTag("discard_scanned_bill_btn")) {
                    Icon(Icons.Default.Delete, contentDescription = "Discard extracted bill", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PurchaseBillCard(
    bill: PurchaseBill,
    onRecordPayment: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val status = bill.statusEnum()
    val statusColor = when (status) {
        PurchaseBillStatus.PAID -> semantic.positive
        PurchaseBillStatus.PARTIAL -> semantic.info
        PurchaseBillStatus.UNPAID -> semantic.warning
    }
    val progress = if (bill.totalCents > 0L) (bill.paidAmountCents.toFloat() / bill.totalCents.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(bill.vendorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${bill.billNumber} • ${bill.categoryEnum().label} • Due ${bill.dueDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = status.label,
                        color = statusColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(bill.itemSummary, style = MaterialTheme.typography.bodySmall)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val taxLabel = if (bill.igstCents > 0L) {
                    "IGST ${HrmsFormatters.formatCurrencyCents(bill.igstCents)}"
                } else {
                    "CGST+SGST ${HrmsFormatters.formatCurrencyCents(bill.cgstCents + bill.sgstCents)}"
                }
                Text(
                    text = if (bill.itcEligible) "ITC Eligible • $taxLabel" else taxLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bill.itcEligible) semantic.positive else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = HrmsFormatters.formatCurrencyCents(bill.totalCents),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (status != PurchaseBillStatus.PAID) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Paid ${HrmsFormatters.formatCurrencyCents(bill.paidAmountCents)} • Due ${HrmsFormatters.formatCurrencyCents(bill.balanceDueCents())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(onClick = onRecordPayment) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pay")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete bill", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete bill", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditDebitNoteCard(
    note: CreditDebitNote,
    onMarkAdjusted: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val isCredit = note.typeEnum() == NoteType.CREDIT_NOTE
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Receipt,
                        contentDescription = null,
                        tint = if (isCredit) MaterialTheme.colorScheme.secondary else semantic.info
                    )
                    Column {
                        Text("${note.noteNumber} • ${note.partyName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${note.typeEnum().label} • ${note.noteDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = HrmsFormatters.formatCurrencyCents(note.totalCents),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text("Reason: ${note.reason}", style = MaterialTheme.typography.bodySmall)
            if (note.originalDocNumber.isNotBlank()) {
                Text("Ref Doc: ${note.originalDocNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (note.statusEnum() == NoteStatus.ADJUSTED) semantic.positiveContainer else semantic.warningContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = note.statusEnum().label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (note.statusEnum() != NoteStatus.ADJUSTED) {
                        FilledTonalButton(onClick = onMarkAdjusted) {
                            Text("Mark Adjusted")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun EmptyStateBanner(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
