package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgeingBucket
import com.example.data.AgeingReport
import com.example.data.BalanceSheetReport
import com.example.data.BusinessSettings
import com.example.data.CreditDebitNote
import com.example.data.ErpReportingEngine
import com.example.data.Gstr1Report
import com.example.data.Gstr3bReport
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.Invoice
import com.example.data.LedgerAccount
import com.example.data.LedgerVoucher
import com.example.data.PayrollRecord
import com.example.data.ProfitAndLossReport
import com.example.data.PurchaseBill
import com.example.data.TrialBalanceReport
import com.example.export.ErpExportManager
import com.example.ui.theme.PeopleDeskThemeTokens
import kotlin.math.abs

@Composable
fun ReportsScreen(
    settings: BusinessSettings,
    invoices: List<Invoice>,
    purchaseBills: List<PurchaseBill>,
    notes: List<CreditDebitNote>,
    ledgers: List<LedgerAccount>,
    vouchers: List<LedgerVoucher>,
    inventory: List<InventoryItem>,
    payrollRecords: List<PayrollRecord>,
    onShowMessage: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val trialBalance = remember(ledgers) { ErpReportingEngine.computeTrialBalance(ledgers) }
    val pnl = remember(invoices, purchaseBills, notes, ledgers, payrollRecords) {
        ErpReportingEngine.computeProfitAndLoss(invoices, purchaseBills, notes, ledgers, payrollRecords)
    }
    val gstr1 = remember(invoices, notes, settings) { ErpReportingEngine.computeGstr1(invoices, notes, settings) }
    val gstr3b = remember(invoices, purchaseBills, notes, settings) {
        ErpReportingEngine.computeGstr3b(invoices, purchaseBills, notes, settings)
    }
    val balanceSheet = remember(ledgers, inventory, invoices, purchaseBills, pnl, gstr3b) {
        ErpReportingEngine.computeBalanceSheet(ledgers, inventory, invoices, purchaseBills, pnl, gstr3b)
    }
    val ageing = remember(invoices, purchaseBills) { ErpReportingEngine.computeAgeing(invoices, purchaseBills) }
    val trends = remember(invoices, purchaseBills) { ErpReportingEngine.computeMonthlyTrends(invoices, purchaseBills) }
    val topCustomers = remember(invoices) { ErpReportingEngine.computeTopCustomers(invoices) }

    val tabs = listOf("Financials", "GST Returns", "Ageing & Party", "Analytics", "Exports")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("reports_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reports, GST & Analytics",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${settings.displayCompanyName()} • ${settings.financialYear}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        ErpExportManager.exportFinancialSummaryPdf(context, trialBalance, pnl, gstr3b, settings)
                            .fold(
                                onSuccess = { file ->
                                    ErpExportManager.shareFile(context, file, "application/pdf", "Share Financial Summary PDF")
                                },
                                onFailure = { onShowMessage(it.localizedMessage ?: "PDF export failed") }
                            )
                    },
                    modifier = Modifier.testTag("reports_quick_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Export Financial Summary PDF")
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("reports_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> FinancialsTab(
                    trialBalance = trialBalance,
                    pnl = pnl,
                    balanceSheet = balanceSheet,
                    onExportPdf = {
                        ErpExportManager.exportFinancialSummaryPdf(context, trialBalance, pnl, gstr3b, settings)
                            .fold(
                                onSuccess = { ErpExportManager.shareFile(context, it, "application/pdf", "Share Financial Summary PDF") },
                                onFailure = { onShowMessage(it.localizedMessage ?: "Failed to export PDF") }
                            )
                    }
                )

                1 -> GstReturnsTab(
                    gstr1 = gstr1,
                    gstr3b = gstr3b,
                    onExportGstr1Csv = {
                        ErpExportManager.exportGstr1Csv(context, gstr1, settings).fold(
                            onSuccess = { ErpExportManager.shareFile(context, it, "text/csv", "Share GSTR-1 CSV") },
                            onFailure = { onShowMessage(it.localizedMessage ?: "CSV export failed") }
                        )
                    }
                )

                2 -> AgeingAndPartyTab(
                    ageing = ageing,
                    ledgers = ledgers,
                    vouchers = vouchers,
                    settings = settings,
                    onSendReminder = { item ->
                        ErpExportManager.sharePaymentReminderText(
                            context = context,
                            partyName = item.partyName,
                            docNumber = item.docNumber,
                            balanceDueCents = item.balanceDueCents,
                            dueDate = item.dueDate,
                            settings = settings
                        )
                    },
                    onExportPartyStatement = { statement ->
                        ErpExportManager.exportPartyStatementPdf(context, statement, settings).fold(
                            onSuccess = { ErpExportManager.shareFile(context, it, "application/pdf", "Share Ledger Statement PDF") },
                            onFailure = { onShowMessage(it.localizedMessage ?: "Statement export failed") }
                        )
                    }
                )

                3 -> ReportsAnalyticsTab(
                    trends = trends,
                    gstr3b = gstr3b,
                    topCustomers = topCustomers,
                    inventory = inventory
                )

                4 -> ReportsExportHubTab(
                    settings = settings,
                    trialBalance = trialBalance,
                    pnl = pnl,
                    gstr1 = gstr1,
                    gstr3b = gstr3b,
                    ageing = ageing,
                    inventory = inventory,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun FinancialsTab(
    trialBalance: TrialBalanceReport,
    pnl: ProfitAndLossReport,
    balanceSheet: BalanceSheetReport,
    onExportPdf: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profit & Loss Card
        item {
            ReportCard(title = "Profit & Loss Statement (P&L)") {
                StatementRow("Gross Sales", pnl.grossSalesCents)
                if (pnl.salesReturnsCents > 0L) {
                    StatementRow("Less: Sales Returns (Credit Notes)", -pnl.salesReturnsCents)
                }
                StatementRow("Net Sales Revenue", pnl.netSalesCents, bold = true)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow("Net Purchases (Less Debit Notes)", pnl.netPurchasesCents)
                StatementRow("Direct Expenses", pnl.directExpensesCents)
                StatementRow("Gross Profit", pnl.grossProfitCents, bold = true, accent = if (pnl.grossProfitCents >= 0L) semantic.positive else semantic.danger)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow("Indirect Expenses", pnl.indirectExpensesCents)
                StatementRow("Payroll Expense (Paid)", pnl.payrollExpenseCents)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow(
                    label = "Net Profit / (Loss)  (${String.format(java.util.Locale.US, "%.1f", pnl.profitMarginPercent)}%)",
                    cents = pnl.netProfitCents,
                    bold = true,
                    accent = if (pnl.netProfitCents >= 0L) semantic.positive else semantic.danger
                )
            }
        }

        // Balance Sheet Snapshot
        item {
            ReportCard(title = "Balance Sheet Snapshot") {
                Text("ASSETS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                StatementRow("Sundry Debtors / Receivables", balanceSheet.sundryDebtorsCents)
                StatementRow("Cash & Bank Balances", balanceSheet.cashAndBankCents)
                StatementRow("Closing Inventory Valuation", balanceSheet.closingStockCents)
                StatementRow("Total Assets", balanceSheet.totalAssetsCents, bold = true)
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text("LIABILITIES & EQUITY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                StatementRow("Sundry Creditors / Payables", balanceSheet.sundryCreditorsCents)
                StatementRow("Net GST Liability Payable", balanceSheet.netGstPayableCents)
                StatementRow("Capital & Reserves", balanceSheet.capitalAndReservesCents)
                StatementRow("Current Period Net Profit/(Loss)", balanceSheet.retainedProfitCents)
                StatementRow("Total Liabilities & Equity", balanceSheet.totalLiabilitiesAndEquityCents, bold = true)
            }
        }

        // Trial Balance
        item {
            ReportCard(
                title = "Trial Balance (${trialBalance.rows.size} Active Ledgers)",
                trailingBadge = {
                    Surface(
                        color = if (trialBalance.isTallied) semantic.positiveContainer else semantic.warningContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (trialBalance.isTallied) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (trialBalance.isTallied) semantic.positive else semantic.warning
                            )
                            Text(
                                text = if (trialBalance.isTallied) "Tallied" else "Diff ${HrmsFormatters.formatCompactCurrencyCents(trialBalance.differenceCents)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (trialBalance.isTallied) semantic.positive else semantic.warning
                            )
                        }
                    }
                }
            ) {
                if (trialBalance.rows.isEmpty()) {
                    Text(
                        "Post vouchers or set ledger opening balances to populate your Trial Balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Account", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.4f))
                        Text("Debit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(16.dp))
                        Text("Credit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                    trialBalance.rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.4f)) {
                                Text(row.ledgerName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(row.groupLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (row.debitCents > 0L) HrmsFormatters.formatCompactCurrencyCents(row.debitCents) else "-",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = if (row.creditCents > 0L) HrmsFormatters.formatCompactCurrencyCents(row.creditCents) else "-",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Dr ${HrmsFormatters.formatCurrencyCents(trialBalance.totalDebitCents)}  |  Cr ${HrmsFormatters.formatCurrencyCents(trialBalance.totalCreditCents)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(onClick = onExportPdf, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Financial Summary PDF")
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun GstReturnsTab(
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    onExportGstr1Csv: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ReportCard(title = "GSTR-3B Monthly Tax Liability & ITC Offset") {
                StatementRow("3.1 Outward Taxable Supplies", gstr3b.outwardTaxableCents)
                StatementRow("Output CGST", gstr3b.outputCgstCents)
                StatementRow("Output SGST", gstr3b.outputSgstCents)
                StatementRow("Output IGST", gstr3b.outputIgstCents)
                StatementRow("Total Output Tax Liability", gstr3b.totalOutputGstCents, bold = true)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow("4(A) Eligible Input Tax Credit (ITC CGST)", gstr3b.itcCgstCents)
                StatementRow("4(A) Eligible Input Tax Credit (ITC SGST)", gstr3b.itcSgstCents)
                StatementRow("4(A) Eligible Input Tax Credit (ITC IGST)", gstr3b.itcIgstCents)
                StatementRow("Total Eligible ITC Available", gstr3b.totalEligibleItcCents, bold = true, accent = semantic.positive)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                val payable = gstr3b.netGstPayableCents >= 0L
                StatementRow(
                    label = if (payable) "Net GST Payable in Cash" else "Excess ITC Credit Carried Forward",
                    cents = abs(gstr3b.netGstPayableCents),
                    bold = true,
                    accent = if (payable) semantic.warning else semantic.positive
                )
            }
        }

        item {
            ReportCard(title = "GSTR-1 Outward Supplies Summary") {
                StatementRow("B2B Invoices (${gstr1.b2bInvoices.size} with GSTIN) — Taxable", gstr1.b2bTaxableCents)
                StatementRow("B2B Output Tax", gstr1.b2bTaxCents)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow("B2C Invoices (${gstr1.b2cInvoices.size} unregistered) — Taxable", gstr1.b2cTaxableCents)
                StatementRow("B2C Output Tax", gstr1.b2cTaxCents)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                StatementRow("Credit Notes (${gstr1.creditNotes.size}) — Tax Reduction", gstr1.creditNoteTaxCents)
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(onClick = onExportGstr1Csv, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CA-Ready GSTR-1 CSV")
                }
            }
        }

        item {
            ReportCard(title = "HSN / SAC Summary (${gstr1.hsnRows.size} Codes)") {
                if (gstr1.hsnRows.isEmpty()) {
                    Text(
                        "Issue GST invoices with HSN/SAC codes to populate your HSN summary table.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    gstr1.hsnRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("HSN ${row.hsnCode} (${row.invoiceCount} inv)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "CGST ${HrmsFormatters.formatCompactCurrencyCents(row.cgstCents)} • SGST ${HrmsFormatters.formatCompactCurrencyCents(row.sgstCents)} • IGST ${HrmsFormatters.formatCompactCurrencyCents(row.igstCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(HrmsFormatters.formatCurrencyCents(row.totalCents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgeingAndPartyTab(
    ageing: AgeingReport,
    ledgers: List<LedgerAccount>,
    vouchers: List<LedgerVoucher>,
    settings: BusinessSettings,
    onSendReminder: (com.example.data.AgeingItem) -> Unit,
    onExportPartyStatement: (com.example.data.PartyStatementReport) -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    var showReceivables by remember { mutableStateOf(true) }
    var selectedLedgerId by remember(ledgers) { mutableStateOf(ledgers.firstOrNull()?.id ?: "") }
    val selectedLedger = ledgers.firstOrNull { it.id == selectedLedgerId }
    val statement = remember(selectedLedger, vouchers) {
        selectedLedger?.let { ErpReportingEngine.computePartyStatement(it, vouchers) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Ageing Summary
        item {
            ReportCard(title = "Receivables & Payables Ageing") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showReceivables,
                        onClick = { showReceivables = true },
                        label = { Text("Receivables (${ageing.receivables.size})") }
                    )
                    FilterChip(
                        selected = !showReceivables,
                        onClick = { showReceivables = false },
                        label = { Text("Payables (${ageing.payables.size})") }
                    )
                }
                val buckets = if (showReceivables) ageing.receivableBucketTotals else ageing.payableBucketTotals
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgeingBucket.entries.forEach { bucket ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(bucket.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    HrmsFormatters.formatCompactCurrencyCents(buckets[bucket] ?: 0L),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bucket == AgeingBucket.OVER_90 && (buckets[bucket] ?: 0L) > 0L) semantic.danger else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                val list = if (showReceivables) ageing.receivables else ageing.payables
                if (list.isEmpty()) {
                    Text(
                        if (showReceivables) "No unpaid customer invoices right now." else "No unpaid vendor purchase bills right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    list.forEach { item ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.partyName} • ${item.docNumber}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Due ${item.dueDate} • ${if (item.daysOverdue > 0) "${item.daysOverdue}d overdue" else "Current"} (${item.bucket.label})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.daysOverdue > 30) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(HrmsFormatters.formatCurrencyCents(item.balanceDueCents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                if (item.isReceivable) {
                                    IconButton(onClick = { onSendReminder(item) }) {
                                        Icon(
                                            Icons.Default.NotificationsActive,
                                            contentDescription = "Send WhatsApp or Share Reminder",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Party Ledger Running Statement
        item {
            ReportCard(title = "Party Ledger Running Statement") {
                if (ledgers.isEmpty()) {
                    Text(
                        "Create ledgers under Masters to generate party statements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ledgers.take(10).forEach { ledger ->
                            FilterChip(
                                selected = ledger.id == selectedLedgerId,
                                onClick = { selectedLedgerId = ledger.id },
                                label = { Text(ledger.name.take(20)) }
                            )
                        }
                    }
                    if (statement != null) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        StatementRow(
                            "Opening Balance (${statement.openingSide.shortLabel})",
                            statement.openingBalanceCents
                        )
                        if (statement.entries.isEmpty()) {
                            Text(
                                "No posted vouchers yet for ${statement.ledger.name}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            statement.entries.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1.3f)) {
                                        Text("${entry.date} • ${entry.voucherNumber}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        Text(entry.particulars, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        val drCrText = if (entry.debitCents > 0L) {
                                            "Dr ${HrmsFormatters.formatCompactCurrencyCents(entry.debitCents)}"
                                        } else {
                                            "Cr ${HrmsFormatters.formatCompactCurrencyCents(entry.creditCents)}"
                                        }
                                        Text(drCrText, style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            "Bal: ${HrmsFormatters.formatCompactCurrencyCents(entry.runningBalanceCents)} ${entry.runningSide.shortLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        StatementRow(
                            "Closing Balance (${statement.closingSide.shortLabel})",
                            statement.closingBalanceCents,
                            bold = true,
                            accent = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(
                            onClick = { onExportPartyStatement(statement) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share ${statement.ledger.name} Statement PDF")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
internal fun ReportCard(
    title: String,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                trailingBadge?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun StatementRow(
    label: String,
    cents: Long,
    bold: Boolean = false,
    accent: androidx.compose.ui.graphics.Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = HrmsFormatters.formatCurrencyCents(cents),
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = accent ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
