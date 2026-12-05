package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

// --- FINANCIAL STATEMENTS ---

data class TrialBalanceRow(
    val ledgerId: String,
    val ledgerName: String,
    val groupLabel: String,
    val debitCents: Long,
    val creditCents: Long
)

data class TrialBalanceReport(
    val rows: List<TrialBalanceRow>,
    val totalDebitCents: Long,
    val totalCreditCents: Long,
    val differenceCents: Long,
    val isTallied: Boolean
)

data class ProfitAndLossReport(
    val grossSalesCents: Long,
    val salesReturnsCents: Long,
    val netSalesCents: Long,
    val grossPurchasesCents: Long,
    val purchaseReturnsCents: Long,
    val netPurchasesCents: Long,
    val directExpensesCents: Long,
    val grossProfitCents: Long,
    val indirectExpensesCents: Long,
    val payrollExpenseCents: Long,
    val netProfitCents: Long,
    val profitMarginPercent: Double
)

data class BalanceSheetReport(
    val sundryDebtorsCents: Long,
    val cashAndBankCents: Long,
    val closingStockCents: Long,
    val totalAssetsCents: Long,
    val sundryCreditorsCents: Long,
    val netGstPayableCents: Long,
    val capitalAndReservesCents: Long,
    val retainedProfitCents: Long,
    val totalLiabilitiesAndEquityCents: Long
)

// --- GST RETURNS ---

data class HsnSummaryRow(
    val hsnCode: String,
    val invoiceCount: Int,
    val taxableCents: Long,
    val cgstCents: Long,
    val sgstCents: Long,
    val igstCents: Long,
    val totalCents: Long
)

data class Gstr1Report(
    val b2bInvoices: List<Invoice>,
    val b2cInvoices: List<Invoice>,
    val creditNotes: List<CreditDebitNote>,
    val b2bTaxableCents: Long,
    val b2bTaxCents: Long,
    val b2cTaxableCents: Long,
    val b2cTaxCents: Long,
    val creditNoteTaxableCents: Long,
    val creditNoteTaxCents: Long,
    val totalCgstCents: Long,
    val totalSgstCents: Long,
    val totalIgstCents: Long,
    val hsnRows: List<HsnSummaryRow>
)

data class Gstr3bReport(
    val outwardTaxableCents: Long,
    val outputCgstCents: Long,
    val outputSgstCents: Long,
    val outputIgstCents: Long,
    val totalOutputGstCents: Long,
    val inwardTaxableCents: Long,
    val itcCgstCents: Long,
    val itcSgstCents: Long,
    val itcIgstCents: Long,
    val totalEligibleItcCents: Long,
    val netGstPayableCents: Long
)

// --- AGEING & PARTY STATEMENT ---

enum class AgeingBucket(val label: String) {
    CURRENT_0_30("0–30 Days"),
    DAYS_31_60("31–60 Days"),
    DAYS_61_90("61–90 Days"),
    OVER_90("90+ Days")
}

data class AgeingItem(
    val docId: String,
    val docNumber: String,
    val partyName: String,
    val dueDate: String,
    val balanceDueCents: Long,
    val daysOverdue: Int,
    val bucket: AgeingBucket,
    val isReceivable: Boolean
)

data class AgeingReport(
    val receivables: List<AgeingItem>,
    val payables: List<AgeingItem>,
    val receivableBucketTotals: Map<AgeingBucket, Long>,
    val payableBucketTotals: Map<AgeingBucket, Long>,
    val totalReceivableCents: Long,
    val totalPayableCents: Long
)

data class PartyStatementEntry(
    val date: String,
    val voucherNumber: String,
    val voucherType: String,
    val particulars: String,
    val debitCents: Long,
    val creditCents: Long,
    val runningBalanceCents: Long,
    val runningSide: BalanceSide
)

data class PartyStatementReport(
    val ledger: LedgerAccount,
    val openingBalanceCents: Long,
    val openingSide: BalanceSide,
    val entries: List<PartyStatementEntry>,
    val totalDebitCents: Long,
    val totalCreditCents: Long,
    val closingBalanceCents: Long,
    val closingSide: BalanceSide
)

// --- ANALYTICS ---

data class MonthlyTrendPoint(
    val monthKey: String,
    val label: String,
    val salesCents: Long,
    val purchaseAndExpenseCents: Long
)

data class TopCustomerMetric(
    val customerName: String,
    val invoiceCount: Int,
    val totalBilledCents: Long,
    val outstandingCents: Long
)

object ErpReportingEngine {

    fun computeTrialBalance(ledgers: List<LedgerAccount>): TrialBalanceReport {
        val rows = ledgers
            .filter { it.currentBalanceCents > 0L || it.openingBalanceCents > 0L }
            .sortedBy { it.groupEnum().ordinal }
            .map { ledger ->
                val isDr = ledger.currentSideEnum() == BalanceSide.DR
                TrialBalanceRow(
                    ledgerId = ledger.id,
                    ledgerName = ledger.name,
                    groupLabel = ledger.groupEnum().label,
                    debitCents = if (isDr) ledger.currentBalanceCents else 0L,
                    creditCents = if (!isDr) ledger.currentBalanceCents else 0L
                )
            }
        val totalDr = rows.sumOf { it.debitCents }
        val totalCr = rows.sumOf { it.creditCents }
        val diff = abs(totalDr - totalCr)
        return TrialBalanceReport(
            rows = rows,
            totalDebitCents = totalDr,
            totalCreditCents = totalCr,
            differenceCents = diff,
            isTallied = diff == 0L && (totalDr > 0L || rows.isEmpty())
        )
    }

    fun computeProfitAndLoss(
        invoices: List<Invoice>,
        purchaseBills: List<PurchaseBill>,
        notes: List<CreditDebitNote>,
        ledgers: List<LedgerAccount>,
        payrollRecords: List<PayrollRecord>
    ): ProfitAndLossReport {
        val invoiceSales = invoices.filter { it.statusEnum() != InvoiceStatus.DRAFT }.sumOf { it.subtotalCents }
        val ledgerSales = ledgers
            .filter { it.groupEnum() == LedgerGroupType.SALES_ACCOUNT && it.currentSideEnum() == BalanceSide.CR }
            .sumOf { it.currentBalanceCents }
        val grossSales = maxOf(invoiceSales, ledgerSales)

        val salesReturns = notes
            .filter { it.typeEnum() == NoteType.CREDIT_NOTE }
            .sumOf { it.taxableCents }
        val netSales = (grossSales - salesReturns).coerceAtLeast(0L)

        val billPurchases = purchaseBills
            .filter { it.categoryEnum() == PurchaseCategory.INVENTORY_PURCHASE || it.categoryEnum() == PurchaseCategory.RAW_MATERIAL }
            .sumOf { it.taxableCents }
        val ledgerPurchases = ledgers
            .filter { it.groupEnum() == LedgerGroupType.PURCHASE_ACCOUNT && it.currentSideEnum() == BalanceSide.DR }
            .sumOf { it.currentBalanceCents }
        val grossPurchases = maxOf(billPurchases, ledgerPurchases)

        val purchaseReturns = notes
            .filter { it.typeEnum() == NoteType.DEBIT_NOTE }
            .sumOf { it.taxableCents }
        val netPurchases = (grossPurchases - purchaseReturns).coerceAtLeast(0L)

        val directFromBills = purchaseBills
            .filter { it.categoryEnum() == PurchaseCategory.DIRECT_EXPENSE }
            .sumOf { it.taxableCents }
        val directFromLedgers = ledgers
            .filter { it.groupEnum() == LedgerGroupType.DIRECT_EXPENSES && it.currentSideEnum() == BalanceSide.DR }
            .sumOf { it.currentBalanceCents }
        val directExpenses = maxOf(directFromBills, directFromLedgers)

        val grossProfit = netSales - netPurchases - directExpenses

        val indirectFromBills = purchaseBills
            .filter { it.categoryEnum() == PurchaseCategory.INDIRECT_EXPENSE }
            .sumOf { it.taxableCents }
        val indirectFromLedgers = ledgers
            .filter { it.groupEnum() == LedgerGroupType.INDIRECT_EXPENSES && it.currentSideEnum() == BalanceSide.DR }
            .sumOf { it.currentBalanceCents }
        val indirectExpenses = maxOf(indirectFromBills, indirectFromLedgers)

        val payrollCost = payrollRecords
            .filter { it.statusEnum() == PayrollStatus.PAID }
            .sumOf { it.netPayCents }

        val netProfit = grossProfit - indirectExpenses - payrollCost
        val margin = if (netSales > 0L) (netProfit.toDouble() / netSales.toDouble()) * 100.0 else 0.0

        return ProfitAndLossReport(
            grossSalesCents = grossSales,
            salesReturnsCents = salesReturns,
            netSalesCents = netSales,
            grossPurchasesCents = grossPurchases,
            purchaseReturnsCents = purchaseReturns,
            netPurchasesCents = netPurchases,
            directExpensesCents = directExpenses,
            grossProfitCents = grossProfit,
            indirectExpensesCents = indirectExpenses,
            payrollExpenseCents = payrollCost,
            netProfitCents = netProfit,
            profitMarginPercent = margin
        )
    }

    fun computeBalanceSheet(
        ledgers: List<LedgerAccount>,
        inventory: List<InventoryItem>,
        invoices: List<Invoice>,
        purchaseBills: List<PurchaseBill>,
        pnl: ProfitAndLossReport,
        gstr3b: Gstr3bReport
    ): BalanceSheetReport {
        val ledgerDebtors = ledgers
            .filter { it.groupEnum() == LedgerGroupType.SUNDRY_DEBTORS && it.currentSideEnum() == BalanceSide.DR }
            .sumOf { it.currentBalanceCents }
        val invoiceReceivables = invoices
            .filter { it.statusEnum() != InvoiceStatus.DRAFT }
            .sumOf { it.balanceDueCents() }
        val sundryDebtors = maxOf(ledgerDebtors, invoiceReceivables)

        val cashBank = ledgers
            .filter { it.groupEnum() == LedgerGroupType.CASH_IN_HAND || it.groupEnum() == LedgerGroupType.BANK_ACCOUNT }
            .sumOf { if (it.currentSideEnum() == BalanceSide.DR) it.currentBalanceCents else -it.currentBalanceCents }
            .coerceAtLeast(0L)

        val closingStock = inventory.sumOf { it.totalValueCents() }
        val totalAssets = sundryDebtors + cashBank + closingStock

        val ledgerCreditors = ledgers
            .filter { it.groupEnum() == LedgerGroupType.SUNDRY_CREDITORS && it.currentSideEnum() == BalanceSide.CR }
            .sumOf { it.currentBalanceCents }
        val billPayables = purchaseBills.sumOf { it.balanceDueCents() }
        val sundryCreditors = maxOf(ledgerCreditors, billPayables)

        val netGstLiability = gstr3b.netGstPayableCents.coerceAtLeast(0L)

        val capital = ledgers
            .filter { it.groupEnum() == LedgerGroupType.CAPITAL_ACCOUNT && it.currentSideEnum() == BalanceSide.CR }
            .sumOf { it.currentBalanceCents }

        val totalLiabEquity = sundryCreditors + netGstLiability + capital + pnl.netProfitCents

        return BalanceSheetReport(
            sundryDebtorsCents = sundryDebtors,
            cashAndBankCents = cashBank,
            closingStockCents = closingStock,
            totalAssetsCents = totalAssets,
            sundryCreditorsCents = sundryCreditors,
            netGstPayableCents = netGstLiability,
            capitalAndReservesCents = capital,
            retainedProfitCents = pnl.netProfitCents,
            totalLiabilitiesAndEquityCents = totalLiabEquity
        )
    }

    fun computeGstr1(
        invoices: List<Invoice>,
        notes: List<CreditDebitNote>,
        settings: BusinessSettings
    ): Gstr1Report {
        val validInvoices = invoices.filter { it.statusEnum() != InvoiceStatus.DRAFT }
        val b2b = validInvoices.filter { it.partyGstin.trim().length == 15 }
        val b2c = validInvoices.filter { it.partyGstin.trim().length != 15 }
        val creditNotes = notes.filter { it.typeEnum() == NoteType.CREDIT_NOTE }

        var totalCgst = 0L
        var totalSgst = 0L
        var totalIgst = 0L

        val hsnMap = linkedMapOf<String, MutableList<Invoice>>()
        validInvoices.forEach { inv ->
            val split = resolveInvoiceGst(inv, settings)
            totalCgst += split.cgstCents
            totalSgst += split.sgstCents
            totalIgst += split.igstCents
            val code = inv.hsnCode.trim().ifBlank { "UNSPECIFIED" }
            hsnMap.getOrPut(code) { mutableListOf() }.add(inv)
        }

        val hsnRows = hsnMap.entries.map { (code, list) ->
            var cgst = 0L
            var sgst = 0L
            var igst = 0L
            list.forEach { inv ->
                val sp = resolveInvoiceGst(inv, settings)
                cgst += sp.cgstCents
                sgst += sp.sgstCents
                igst += sp.igstCents
            }
            HsnSummaryRow(
                hsnCode = code,
                invoiceCount = list.size,
                taxableCents = list.sumOf { it.subtotalCents },
                cgstCents = cgst,
                sgstCents = sgst,
                igstCents = igst,
                totalCents = list.sumOf { it.totalCents }
            )
        }.sortedByDescending { it.totalCents }

        return Gstr1Report(
            b2bInvoices = b2b,
            b2cInvoices = b2c,
            creditNotes = creditNotes,
            b2bTaxableCents = b2b.sumOf { it.subtotalCents },
            b2bTaxCents = b2b.sumOf { it.taxCents },
            b2cTaxableCents = b2c.sumOf { it.subtotalCents },
            b2cTaxCents = b2c.sumOf { it.taxCents },
            creditNoteTaxableCents = creditNotes.sumOf { it.taxableCents },
            creditNoteTaxCents = creditNotes.sumOf { it.taxCents },
            totalCgstCents = totalCgst,
            totalSgstCents = totalSgst,
            totalIgstCents = totalIgst,
            hsnRows = hsnRows
        )
    }

    fun computeGstr3b(
        invoices: List<Invoice>,
        purchaseBills: List<PurchaseBill>,
        notes: List<CreditDebitNote>,
        settings: BusinessSettings
    ): Gstr3bReport {
        val gstr1 = computeGstr1(invoices, notes, settings)
        val outwardTaxable = (gstr1.b2bTaxableCents + gstr1.b2cTaxableCents - gstr1.creditNoteTaxableCents).coerceAtLeast(0L)
        val cnTaxReduction = gstr1.creditNoteTaxCents
        val totalOut = (gstr1.totalCgstCents + gstr1.totalSgstCents + gstr1.totalIgstCents - cnTaxReduction).coerceAtLeast(0L)

        val eligibleBills = purchaseBills.filter { it.itcEligible }
        val inwardTaxable = eligibleBills.sumOf { it.taxableCents }
        val itcCgst = eligibleBills.sumOf { it.cgstCents }
        val itcSgst = eligibleBills.sumOf { it.sgstCents }
        val itcIgst = eligibleBills.sumOf { it.igstCents }
        val totalItc = itcCgst + itcSgst + itcIgst

        return Gstr3bReport(
            outwardTaxableCents = outwardTaxable,
            outputCgstCents = gstr1.totalCgstCents,
            outputSgstCents = gstr1.totalSgstCents,
            outputIgstCents = gstr1.totalIgstCents,
            totalOutputGstCents = totalOut,
            inwardTaxableCents = inwardTaxable,
            itcCgstCents = itcCgst,
            itcSgstCents = itcSgst,
            itcIgstCents = itcIgst,
            totalEligibleItcCents = totalItc,
            netGstPayableCents = totalOut - totalItc
        )
    }

    fun resolveInvoiceGst(invoice: Invoice, settings: BusinessSettings): GstBreakdown {
        val explicitSum = invoice.cgstCents + invoice.sgstCents + invoice.igstCents
        if (explicitSum > 0L) {
            return GstBreakdown(
                cgstCents = invoice.cgstCents,
                sgstCents = invoice.sgstCents,
                igstCents = invoice.igstCents,
                totalTaxCents = explicitSum,
                isInterState = invoice.igstCents > 0L,
                supplyLabel = if (invoice.igstCents > 0L) "Inter-State (IGST)" else "Intra-State (CGST + SGST)"
            )
        }
        return GstTaxEngine.splitTaxAmount(
            totalTaxCents = invoice.taxCents,
            companyGstinOrState = settings.gstin.ifBlank { settings.stateCode },
            partyGstin = invoice.partyGstin
        )
    }

    fun computeAgeing(
        invoices: List<Invoice>,
        purchaseBills: List<PurchaseBill>
    ): AgeingReport {
        val todayMillis = System.currentTimeMillis()
        val receivables = invoices
            .filter { it.statusEnum() != InvoiceStatus.DRAFT && it.balanceDueCents() > 0L }
            .map { inv ->
                val overdue = daysBetween(inv.dueDate, todayMillis)
                AgeingItem(
                    docId = inv.id,
                    docNumber = inv.invoiceNumber,
                    partyName = inv.companyName.ifBlank { inv.customerName },
                    dueDate = inv.dueDate,
                    balanceDueCents = inv.balanceDueCents(),
                    daysOverdue = overdue,
                    bucket = bucketForDays(overdue),
                    isReceivable = true
                )
            }
            .sortedByDescending { it.daysOverdue }

        val payables = purchaseBills
            .filter { it.balanceDueCents() > 0L }
            .map { bill ->
                val overdue = daysBetween(bill.dueDate, todayMillis)
                AgeingItem(
                    docId = bill.id,
                    docNumber = bill.billNumber,
                    partyName = bill.vendorName,
                    dueDate = bill.dueDate,
                    balanceDueCents = bill.balanceDueCents(),
                    daysOverdue = overdue,
                    bucket = bucketForDays(overdue),
                    isReceivable = false
                )
            }
            .sortedByDescending { it.daysOverdue }

        val recBuckets = AgeingBucket.entries.associateWith { b ->
            receivables.filter { it.bucket == b }.sumOf { it.balanceDueCents }
        }
        val payBuckets = AgeingBucket.entries.associateWith { b ->
            payables.filter { it.bucket == b }.sumOf { it.balanceDueCents }
        }

        return AgeingReport(
            receivables = receivables,
            payables = payables,
            receivableBucketTotals = recBuckets,
            payableBucketTotals = payBuckets,
            totalReceivableCents = receivables.sumOf { it.balanceDueCents },
            totalPayableCents = payables.sumOf { it.balanceDueCents }
        )
    }

    fun computePartyStatement(
        ledger: LedgerAccount,
        vouchers: List<LedgerVoucher>
    ): PartyStatementReport {
        val matching = vouchers.filter { v ->
            (v.ledgerId.isNotBlank() && v.ledgerId == ledger.id) ||
                (v.contraLedgerId.isNotBlank() && v.contraLedgerId == ledger.id) ||
                v.ledgerName.equals(ledger.name, ignoreCase = true) ||
                v.contraLedgerName.equals(ledger.name, ignoreCase = true)
        }.sortedWith(compareBy<LedgerVoucher> { it.voucherDate }.thenBy { it.createdAt?.seconds ?: 0L })

        var runBal = ledger.openingBalanceCents
        var runSide = ledger.openingSideEnum()
        var totalDr = 0L
        var totalCr = 0L

        val entries = matching.map { v ->
            val isContraMatch = v.ledgerId != ledger.id &&
                !v.ledgerName.equals(ledger.name, ignoreCase = true)
            val effectiveSide = if (isContraMatch) {
                if (v.sideEnum() == BalanceSide.DR) BalanceSide.CR else BalanceSide.DR
            } else {
                v.sideEnum()
            }
            val (nextBal, nextSide) = AccountingMath.applyEntry(runBal, runSide, v.amountCents, effectiveSide)
            runBal = nextBal
            runSide = nextSide
            val dr = if (effectiveSide == BalanceSide.DR) v.amountCents else 0L
            val cr = if (effectiveSide == BalanceSide.CR) v.amountCents else 0L
            totalDr += dr
            totalCr += cr

            val particulars = buildString {
                if (isContraMatch && v.ledgerName.isNotBlank()) {
                    append("Contra: ${v.ledgerName}")
                } else if (v.contraLedgerName.isNotBlank()) {
                    append("By/To ${v.contraLedgerName}")
                } else {
                    append(v.typeEnum().label)
                }
                if (v.narration.isNotBlank()) {
                    append(" — ${v.narration}")
                }
            }

            PartyStatementEntry(
                date = v.voucherDate,
                voucherNumber = v.voucherNumber,
                voucherType = v.typeEnum().label,
                particulars = particulars,
                debitCents = dr,
                creditCents = cr,
                runningBalanceCents = runBal,
                runningSide = runSide
            )
        }

        return PartyStatementReport(
            ledger = ledger,
            openingBalanceCents = ledger.openingBalanceCents,
            openingSide = ledger.openingSideEnum(),
            entries = entries,
            totalDebitCents = totalDr,
            totalCreditCents = totalCr,
            closingBalanceCents = runBal,
            closingSide = runSide
        )
    }

    fun computeMonthlyTrends(
        invoices: List<Invoice>,
        purchaseBills: List<PurchaseBill>
    ): List<MonthlyTrendPoint> {
        val monthSales = mutableMapOf<String, Long>()
        val monthPurchases = mutableMapOf<String, Long>()

        invoices.filter { it.statusEnum() != InvoiceStatus.DRAFT }.forEach { inv ->
            val key = inv.issueDate.take(7).ifBlank { HrmsFormatters.currentPayPeriod() }
            monthSales[key] = (monthSales[key] ?: 0L) + inv.totalCents
        }
        purchaseBills.forEach { bill ->
            val key = bill.billDate.take(7).ifBlank { HrmsFormatters.currentPayPeriod() }
            monthPurchases[key] = (monthPurchases[key] ?: 0L) + bill.totalCents
        }

        val allKeys = (monthSales.keys + monthPurchases.keys).distinct().sorted().takeLast(6)
        return allKeys.map { key ->
            MonthlyTrendPoint(
                monthKey = key,
                label = formatMonthLabel(key),
                salesCents = monthSales[key] ?: 0L,
                purchaseAndExpenseCents = monthPurchases[key] ?: 0L
            )
        }
    }

    fun computeTopCustomers(invoices: List<Invoice>): List<TopCustomerMetric> {
        return invoices
            .filter { it.statusEnum() != InvoiceStatus.DRAFT }
            .groupBy { it.companyName.ifBlank { it.customerName } }
            .map { (name, list) ->
                TopCustomerMetric(
                    customerName = name,
                    invoiceCount = list.size,
                    totalBilledCents = list.sumOf { it.totalCents },
                    outstandingCents = list.sumOf { it.balanceDueCents() }
                )
            }
            .sortedByDescending { it.totalBilledCents }
            .take(6)
    }

    private fun daysBetween(dateStr: String, todayMillis: Long): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed: Date = sdf.parse(dateStr.trim()) ?: return 0
            val diff = todayMillis - parsed.time
            TimeUnit.MILLISECONDS.toDays(diff).toInt().coerceAtLeast(0)
        } catch (_: Exception) {
            0
        }
    }

    private fun bucketForDays(daysOverdue: Int): AgeingBucket = when {
        daysOverdue <= 30 -> AgeingBucket.CURRENT_0_30
        daysOverdue <= 60 -> AgeingBucket.DAYS_31_60
        daysOverdue <= 90 -> AgeingBucket.DAYS_61_90
        else -> AgeingBucket.OVER_90
    }

    private fun formatMonthLabel(yyyyMm: String): String {
        return try {
            val input = SimpleDateFormat("yyyy-MM", Locale.US).parse(yyyyMm) ?: return yyyyMm
            SimpleDateFormat("MMM yy", Locale.US).format(input)
        } catch (_: Exception) {
            yyyyMm
        }
    }
}
