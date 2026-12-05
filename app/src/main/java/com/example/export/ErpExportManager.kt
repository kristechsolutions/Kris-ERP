package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.AgeingReport
import com.example.data.BusinessSettings
import com.example.data.ErpReportingEngine
import com.example.data.Gstr1Report
import com.example.data.Gstr3bReport
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.Invoice
import com.example.data.PartyStatementReport
import com.example.data.ProfitAndLossReport
import com.example.data.Quotation
import com.example.data.TrialBalanceReport
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

object ErpExportManager {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generateUpiQrBitmap(
        upiId: String,
        payeeName: String,
        amountCents: Long = 0L,
        note: String = "",
        sizePx: Int = 240
    ): Bitmap? {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isBlank()) return null
        return try {
            val encodedName = URLEncoder.encode(payeeName.ifBlank { "Business" }, "UTF-8")
            val encodedNote = URLEncoder.encode(note.take(40), "UTF-8")
            val uri = buildString {
                append("upi://pay?pa=").append(cleanUpi)
                append("&pn=").append(encodedName)
                if (amountCents > 0L) {
                    append("&am=").append(String.format(java.util.Locale.US, "%.2f", amountCents / 100.0))
                }
                append("&cu=INR")
                if (note.isNotBlank()) {
                    append("&tn=").append(encodedNote)
                }
            }
            val matrix = QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun exportTaxInvoicePdf(
        context: Context,
        invoice: Invoice,
        settings: BusinessSettings
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = paint(18f, Color.rgb(18, 38, 74), bold = true)
        val subHeaderPaint = paint(11f, Color.rgb(71, 85, 105), bold = false)
        val sectionPaint = paint(11f, Color.rgb(18, 38, 74), bold = true)
        val bodyPaint = paint(10f, Color.rgb(30, 41, 59), bold = false)
        val boldBodyPaint = paint(10f, Color.rgb(15, 23, 42), bold = true)
        val rightPaint = paint(10f, Color.rgb(15, 23, 42), bold = false, align = Paint.Align.RIGHT)
        val rightBoldPaint = paint(11f, Color.rgb(18, 38, 74), bold = true, align = Paint.Align.RIGHT)
        val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f }
        val accentFill = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }

        var y = MARGIN + 16f
        // Header banner
        canvas.drawText(settings.displayCompanyName(), MARGIN, y, titlePaint)
        canvas.drawText("TAX INVOICE", PAGE_WIDTH - MARGIN, y, rightBoldPaint.apply { textSize = 15f })
        rightBoldPaint.textSize = 11f
        y += 16f

        if (settings.gstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${settings.gstin}  |  State: ${settings.resolvedStateName()} (${settings.resolvedStateCode()})", MARGIN, y, subHeaderPaint)
            y += 14f
        }
        if (settings.address.isNotBlank()) {
            canvas.drawText(settings.address.take(88), MARGIN, y, subHeaderPaint)
            y += 14f
        }
        val contactLine = listOfNotNull(
            settings.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            settings.email.takeIf { it.isNotBlank() }?.let { "Email: $it" }
        ).joinToString("  |  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine, MARGIN, y, subHeaderPaint)
            y += 14f
        }

        y += 6f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        // Bill To & Invoice Metadata box
        val boxTop = y - 10f
        canvas.drawRoundRect(RectF(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + 82f), 6f, 6f, accentFill)
        canvas.drawText("BILL TO", MARGIN + 10f, y + 4f, sectionPaint)
        canvas.drawText("INVOICE DETAILS", PAGE_WIDTH / 2f + 10f, y + 4f, sectionPaint)
        y += 18f

        canvas.drawText(invoice.companyName.ifBlank { invoice.customerName }, MARGIN + 10f, y, boldBodyPaint)
        canvas.drawText("Invoice No: ${invoice.invoiceNumber}", PAGE_WIDTH / 2f + 10f, y, boldBodyPaint)
        y += 14f

        canvas.drawText("Attn: ${invoice.customerName}", MARGIN + 10f, y, bodyPaint)
        canvas.drawText("Issue Date: ${invoice.issueDate}  |  Due: ${invoice.dueDate}", PAGE_WIDTH / 2f + 10f, y, bodyPaint)
        y += 14f

        val partyGstinLabel = if (invoice.partyGstin.isNotBlank()) "Party GSTIN: ${invoice.partyGstin}" else "Unregistered / B2C Supply"
        canvas.drawText(partyGstinLabel, MARGIN + 10f, y, bodyPaint)
        canvas.drawText("Status: ${invoice.statusEnum().label}", PAGE_WIDTH / 2f + 10f, y, bodyPaint)
        y = boxTop + 102f

        // Table Header
        val tableHeaderFill = Paint().apply { color = Color.rgb(18, 38, 74); style = Paint.Style.FILL }
        val whiteBold = paint(10f, Color.WHITE, bold = true)
        val whiteRight = paint(10f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f, tableHeaderFill)
        canvas.drawText("Description of Goods / Services", MARGIN + 8f, y + 16f, whiteBold)
        canvas.drawText("HSN/SAC", 345f, y + 16f, whiteBold)
        canvas.drawText("Taxable Value", PAGE_WIDTH - MARGIN - 8f, y + 16f, whiteRight)
        y += 38f

        // Line item row (wrapped safely)
        val summaryLines = wrapText(invoice.itemSummary, 48)
        summaryLines.forEachIndexed { idx, line ->
            canvas.drawText(line, MARGIN + 8f, y, bodyPaint)
            if (idx == 0) {
                canvas.drawText(invoice.hsnCode.ifBlank { "-" }, 345f, y, bodyPaint)
                canvas.drawText(HrmsFormatters.formatCurrencyCents(invoice.subtotalCents), PAGE_WIDTH - MARGIN - 8f, y, rightPaint)
            }
            y += 15f
        }
        y += 12f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        // GST Breakdown & Totals
        val split = ErpReportingEngine.resolveInvoiceGst(invoice, settings)
        val labelX = 335f
        val valX = PAGE_WIDTH - MARGIN - 8f

        canvas.drawText("Taxable Subtotal:", labelX, y, bodyPaint)
        canvas.drawText(HrmsFormatters.formatCurrencyCents(invoice.subtotalCents), valX, y, rightPaint)
        y += 16f

        if (split.isInterState) {
            canvas.drawText("IGST (Inter-State):", labelX, y, bodyPaint)
            canvas.drawText(HrmsFormatters.formatCurrencyCents(split.igstCents), valX, y, rightPaint)
            y += 16f
        } else {
            canvas.drawText("CGST:", labelX, y, bodyPaint)
            canvas.drawText(HrmsFormatters.formatCurrencyCents(split.cgstCents), valX, y, rightPaint)
            y += 16f
            canvas.drawText("SGST:", labelX, y, bodyPaint)
            canvas.drawText(HrmsFormatters.formatCurrencyCents(split.sgstCents), valX, y, rightPaint)
            y += 16f
        }

        canvas.drawLine(labelX, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f
        canvas.drawText("GRAND TOTAL:", labelX, y, rightBoldPaint.apply { textAlign = Paint.Align.LEFT })
        rightBoldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(HrmsFormatters.formatCurrencyCents(invoice.totalCents), valX, y, rightBoldPaint)
        y += 16f

        if (invoice.effectivePaidCents() > 0L) {
            canvas.drawText("Paid to Date:", labelX, y, bodyPaint)
            canvas.drawText(HrmsFormatters.formatCurrencyCents(invoice.effectivePaidCents()), valX, y, rightPaint)
            y += 15f
            canvas.drawText("Balance Due:", labelX, y, boldBodyPaint)
            canvas.drawText(HrmsFormatters.formatCurrencyCents(invoice.balanceDueCents()), valX, y, rightBoldPaint)
            y += 20f
        }

        // Bank details + Scannable UPI QR Code
        y = maxOf(y + 18f, 520f)
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        canvas.drawText("PAYMENT & BANK DETAILS", MARGIN, y, sectionPaint)
        var bankY = y + 16f
        if (settings.bankName.isNotBlank()) {
            canvas.drawText("Bank: ${settings.bankName}", MARGIN, bankY, bodyPaint)
            bankY += 14f
        }
        if (settings.bankAccountNo.isNotBlank()) {
            canvas.drawText("A/c No: ${settings.bankAccountNo}  |  IFSC: ${settings.bankIfsc}", MARGIN, bankY, bodyPaint)
            bankY += 14f
        }
        if (settings.upiId.isNotBlank()) {
            canvas.drawText("UPI ID: ${settings.upiId}", MARGIN, bankY, boldBodyPaint)
            bankY += 14f
            val qr = generateUpiQrBitmap(
                upiId = settings.upiId,
                payeeName = settings.displayCompanyName(),
                amountCents = invoice.balanceDueCents().takeIf { it > 0L } ?: invoice.totalCents,
                note = "Inv ${invoice.invoiceNumber}",
                sizePx = 110
            )
            if (qr != null) {
                canvas.drawBitmap(qr, PAGE_WIDTH - MARGIN - 115f, y - 4f, null)
                canvas.drawText("Scan to Pay via UPI", PAGE_WIDTH - MARGIN - 110f, y + 116f, subHeaderPaint)
            }
        }

        if (settings.termsAndConditions.isNotBlank()) {
            val termsY = maxOf(bankY + 18f, y + 90f)
            canvas.drawText("Terms & Conditions:", MARGIN, termsY, sectionPaint)
            wrapText(settings.termsAndConditions, 64).take(3).forEachIndexed { i, line ->
                canvas.drawText(line, MARGIN, termsY + 14f + (i * 13f), subHeaderPaint)
            }
        }

        canvas.drawText("Authorized Signatory — ${settings.displayCompanyName()}", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 36f, rightPaint)

        doc.finishPage(page)
        val file = createExportFile(context, "Invoice_${sanitize(invoice.invoiceNumber)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun exportQuotationPdf(
        context: Context,
        quotation: Quotation,
        settings: BusinessSettings
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val titlePaint = paint(18f, Color.rgb(18, 38, 74), bold = true)
        val subPaint = paint(10.5f, Color.rgb(71, 85, 105), bold = false)
        val boldPaint = paint(11f, Color.rgb(15, 23, 42), bold = true)
        val bodyPaint = paint(10f, Color.rgb(30, 41, 59), bold = false)
        val rightPaint = paint(10f, Color.rgb(15, 23, 42), bold = false, align = Paint.Align.RIGHT)
        val rightBold = paint(12f, Color.rgb(18, 38, 74), bold = true, align = Paint.Align.RIGHT)
        val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f }

        var y = MARGIN + 18f
        canvas.drawText(settings.displayCompanyName(), MARGIN, y, titlePaint)
        canvas.drawText("QUOTATION / ESTIMATE", PAGE_WIDTH - MARGIN, y, rightBold)
        y += 18f
        if (settings.gstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${settings.gstin}  |  ${settings.phone}", MARGIN, y, subPaint)
            y += 16f
        }
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 22f

        canvas.drawText("Prepared For: ${quotation.companyName} (${quotation.customerName})", MARGIN, y, boldPaint)
        y += 16f
        canvas.drawText("Quote No: ${quotation.quoteNumber}   |   Valid Until: ${quotation.validUntil}   |   Status: ${quotation.statusEnum().label}", MARGIN, y, bodyPaint)
        y += 24f

        canvas.drawText("Scope / Items:", MARGIN, y, boldPaint)
        y += 16f
        wrapText(quotation.itemSummary, 74).forEach { line ->
            canvas.drawText(line, MARGIN, y, bodyPaint)
            y += 15f
        }
        y += 18f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        val lx = 340f
        val vx = PAGE_WIDTH - MARGIN
        canvas.drawText("Subtotal:", lx, y, bodyPaint)
        canvas.drawText(HrmsFormatters.formatCurrencyCents(quotation.subtotalCents), vx, y, rightPaint)
        y += 16f
        canvas.drawText("Estimated Tax:", lx, y, bodyPaint)
        canvas.drawText(HrmsFormatters.formatCurrencyCents(quotation.taxCents), vx, y, rightPaint)
        y += 16f
        if (quotation.discountCents > 0L) {
            canvas.drawText("Discount:", lx, y, bodyPaint)
            canvas.drawText("-${HrmsFormatters.formatCurrencyCents(quotation.discountCents)}", vx, y, rightPaint)
            y += 16f
        }
        canvas.drawLine(lx, y, vx, y, linePaint)
        y += 18f
        canvas.drawText("ESTIMATED TOTAL:", lx, y, boldPaint)
        canvas.drawText(HrmsFormatters.formatCurrencyCents(quotation.totalCents), vx, y, rightBold)

        if (quotation.notes.isNotBlank()) {
            y += 34f
            canvas.drawText("Notes:", MARGIN, y, boldPaint)
            y += 15f
            wrapText(quotation.notes, 74).forEach { line ->
                canvas.drawText(line, MARGIN, y, subPaint)
                y += 14f
            }
        }

        doc.finishPage(page)
        val file = createExportFile(context, "Quotation_${sanitize(quotation.quoteNumber)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun exportPartyStatementPdf(
        context: Context,
        statement: PartyStatementReport,
        settings: BusinessSettings
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val titlePaint = paint(16f, Color.rgb(18, 38, 74), bold = true)
        val subPaint = paint(10f, Color.rgb(71, 85, 105), bold = false)
        val boldPaint = paint(10f, Color.rgb(15, 23, 42), bold = true)
        val bodyPaint = paint(9.5f, Color.rgb(30, 41, 59), bold = false)
        val rightPaint = paint(9.5f, Color.rgb(15, 23, 42), bold = false, align = Paint.Align.RIGHT)
        val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f }

        var y = MARGIN + 14f
        canvas.drawText("${settings.displayCompanyName()} — LEDGER STATEMENT", MARGIN, y, titlePaint)
        y += 16f
        canvas.drawText("Account: ${statement.ledger.name} (${statement.ledger.groupEnum().label})", MARGIN, y, boldPaint)
        y += 14f
        val gstPart = if (statement.ledger.gstin.isNotBlank()) "GSTIN: ${statement.ledger.gstin}  |  " else ""
        canvas.drawText("${gstPart}Generated: ${HrmsFormatters.todayDateKey()}  |  ${settings.financialYear}", MARGIN, y, subPaint)
        y += 16f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 16f

        canvas.drawText("Opening Balance:", MARGIN, y, boldPaint)
        canvas.drawText(
            "${HrmsFormatters.formatCurrencyCents(statement.openingBalanceCents)} ${statement.openingSide.shortLabel}",
            PAGE_WIDTH - MARGIN,
            y,
            rightPaint
        )
        y += 18f

        // Table Header
        canvas.drawText("Date", MARGIN, y, boldPaint)
        canvas.drawText("Voucher / Particulars", 105f, y, boldPaint)
        canvas.drawText("Debit", 385f, y, paint(9.5f, Color.rgb(15, 23, 42), bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("Credit", 460f, y, paint(9.5f, Color.rgb(15, 23, 42), bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("Balance", PAGE_WIDTH - MARGIN, y, paint(9.5f, Color.rgb(15, 23, 42), bold = true, align = Paint.Align.RIGHT))
        y += 6f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        statement.entries.take(36).forEach { entry ->
            canvas.drawText(entry.date, MARGIN, y, bodyPaint)
            canvas.drawText("${entry.voucherNumber} ${entry.particulars}".take(42), 105f, y, bodyPaint)
            if (entry.debitCents > 0L) canvas.drawText(HrmsFormatters.formatCurrencyCents(entry.debitCents), 385f, y, rightPaint)
            if (entry.creditCents > 0L) canvas.drawText(HrmsFormatters.formatCurrencyCents(entry.creditCents), 460f, y, rightPaint)
            canvas.drawText(
                "${HrmsFormatters.formatCurrencyCents(entry.runningBalanceCents)} ${entry.runningSide.shortLabel}",
                PAGE_WIDTH - MARGIN,
                y,
                rightPaint
            )
            y += 15f
        }

        y += 8f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f
        canvas.drawText("Closing Balance:", MARGIN, y, boldPaint)
        canvas.drawText(
            "${HrmsFormatters.formatCurrencyCents(statement.closingBalanceCents)} ${statement.closingSide.shortLabel}",
            PAGE_WIDTH - MARGIN,
            y,
            paint(11f, Color.rgb(18, 38, 74), bold = true, align = Paint.Align.RIGHT)
        )

        doc.finishPage(page)
        val file = createExportFile(context, "Statement_${sanitize(statement.ledger.name)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun exportFinancialSummaryPdf(
        context: Context,
        trialBalance: TrialBalanceReport,
        pnl: ProfitAndLossReport,
        gstr3b: Gstr3bReport,
        settings: BusinessSettings
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val titlePaint = paint(17f, Color.rgb(18, 38, 74), bold = true)
        val sectionPaint = paint(12f, Color.rgb(18, 38, 74), bold = true)
        val bodyPaint = paint(10f, Color.rgb(30, 41, 59), bold = false)
        val rightBold = paint(10f, Color.rgb(15, 23, 42), bold = true, align = Paint.Align.RIGHT)
        val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f }

        var y = MARGIN + 16f
        canvas.drawText("${settings.displayCompanyName()} — FINANCIAL & GST SUMMARY", MARGIN, y, titlePaint)
        y += 16f
        canvas.drawText("FY: ${settings.financialYear}  |  GSTIN: ${settings.gstin.ifBlank { "Not Configured" }}  |  As on ${HrmsFormatters.todayDateKey()}", MARGIN, y, bodyPaint)
        y += 16f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 22f

        fun drawRow(label: String, value: String) {
            canvas.drawText(label, MARGIN + 8f, y, bodyPaint)
            canvas.drawText(value, PAGE_WIDTH - MARGIN, y, rightBold)
            y += 16f
        }

        canvas.drawText("1. PROFIT & LOSS STATEMENT", MARGIN, y, sectionPaint)
        y += 18f
        drawRow("Net Sales Revenue", HrmsFormatters.formatCurrencyCents(pnl.netSalesCents))
        drawRow("Net Purchases", HrmsFormatters.formatCurrencyCents(pnl.netPurchasesCents))
        drawRow("Direct Expenses", HrmsFormatters.formatCurrencyCents(pnl.directExpensesCents))
        drawRow("Gross Profit", HrmsFormatters.formatCurrencyCents(pnl.grossProfitCents))
        drawRow("Indirect Expenses", HrmsFormatters.formatCurrencyCents(pnl.indirectExpensesCents))
        drawRow("Payroll Cost (Paid)", HrmsFormatters.formatCurrencyCents(pnl.payrollExpenseCents))
        drawRow("NET PROFIT / (LOSS)", HrmsFormatters.formatCurrencyCents(pnl.netProfitCents))

        y += 14f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        canvas.drawText("2. GSTR-3B TAX LIABILITY SUMMARY", MARGIN, y, sectionPaint)
        y += 18f
        drawRow("Outward Taxable Supplies", HrmsFormatters.formatCurrencyCents(gstr3b.outwardTaxableCents))
        drawRow("Total Output GST (CGST + SGST + IGST)", HrmsFormatters.formatCurrencyCents(gstr3b.totalOutputGstCents))
        drawRow("Eligible Input Tax Credit (ITC)", HrmsFormatters.formatCurrencyCents(gstr3b.totalEligibleItcCents))
        drawRow(
            if (gstr3b.netGstPayableCents >= 0L) "Net GST Payable in Cash" else "Net Excess ITC Credit",
            HrmsFormatters.formatCurrencyCents(kotlin.math.abs(gstr3b.netGstPayableCents))
        )

        y += 14f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        canvas.drawText("3. TRIAL BALANCE SNAPSHOT", MARGIN, y, sectionPaint)
        y += 18f
        drawRow("Total Debits (${trialBalance.rows.size} accounts)", HrmsFormatters.formatCurrencyCents(trialBalance.totalDebitCents))
        drawRow("Total Credits", HrmsFormatters.formatCurrencyCents(trialBalance.totalCreditCents))
        drawRow("Status", if (trialBalance.isTallied) "TALLIED" else "Difference: ${HrmsFormatters.formatCurrencyCents(trialBalance.differenceCents)}")

        doc.finishPage(page)
        val file = createExportFile(context, "Financial_Summary_${HrmsFormatters.todayDateKey()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // --- CSV EXPORTS FOR CA / GST FILING ---

    fun exportGstr1Csv(context: Context, gstr1: Gstr1Report, settings: BusinessSettings): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Section,Invoice No,Date,Party Name,Party GSTIN,HSN,Taxable INR,CGST INR,SGST INR,IGST INR,Total INR")
        (gstr1.b2bInvoices + gstr1.b2cInvoices).forEach { inv ->
            val sec = if (inv.partyGstin.trim().length == 15) "B2B" else "B2C"
            val sp = ErpReportingEngine.resolveInvoiceGst(inv, settings)
            sb.appendLine(
                listOf(
                    sec, inv.invoiceNumber, inv.issueDate, csvEsc(inv.companyName.ifBlank { inv.customerName }),
                    inv.partyGstin, inv.hsnCode, centsToDec(inv.subtotalCents),
                    centsToDec(sp.cgstCents), centsToDec(sp.sgstCents), centsToDec(sp.igstCents),
                    centsToDec(inv.totalCents)
                ).joinToString(",")
            )
        }
        gstr1.creditNotes.forEach { cn ->
            sb.appendLine(
                listOf(
                    "CDNR", cn.noteNumber, cn.noteDate, csvEsc(cn.partyName),
                    cn.partyGstin, "", centsToDec(cn.taxableCents), "0.00", "0.00",
                    centsToDec(cn.taxCents), centsToDec(cn.totalCents)
                ).joinToString(",")
            )
        }
        writeCsv(context, "GSTR1_${HrmsFormatters.todayDateKey()}.csv", sb.toString())
    }

    fun exportTrialBalanceCsv(context: Context, report: TrialBalanceReport): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Ledger Name,Account Group,Debit INR,Credit INR")
        report.rows.forEach { row ->
            sb.appendLine("${csvEsc(row.ledgerName)},${csvEsc(row.groupLabel)},${centsToDec(row.debitCents)},${centsToDec(row.creditCents)}")
        }
        sb.appendLine("TOTAL,,${centsToDec(report.totalDebitCents)},${centsToDec(report.totalCreditCents)}")
        writeCsv(context, "TrialBalance_${HrmsFormatters.todayDateKey()}.csv", sb.toString())
    }

    fun exportOutstandingsCsv(context: Context, ageing: AgeingReport): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Type,Doc Number,Party Name,Due Date,Days Overdue,Bucket,Balance Due INR")
        (ageing.receivables + ageing.payables).forEach { item ->
            val kind = if (item.isReceivable) "Receivable" else "Payable"
            sb.appendLine(
                "$kind,${csvEsc(item.docNumber)},${csvEsc(item.partyName)},${item.dueDate},${item.daysOverdue},${csvEsc(item.bucket.label)},${centsToDec(item.balanceDueCents)}"
            )
        }
        writeCsv(context, "Ageing_Outstandings_${HrmsFormatters.todayDateKey()}.csv", sb.toString())
    }

    fun exportStockValuationCsv(context: Context, inventory: List<InventoryItem>): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("SKU,Item Name,Category,Qty On Hand,Unit,Unit Rate INR,Stock Value INR,Status")
        inventory.forEach { item ->
            sb.appendLine(
                "${csvEsc(item.sku)},${csvEsc(item.name)},${csvEsc(item.categoryEnum().label)},${item.quantityOnHand},${csvEsc(item.unitLabel)},${centsToDec(item.unitPriceCents)},${centsToDec(item.totalValueCents())},${csvEsc(item.statusEnum().label)}"
            )
        }
        writeCsv(context, "Stock_Valuation_${HrmsFormatters.todayDateKey()}.csv", sb.toString())
    }

    // --- ZERO-PERMISSION ANDROID SHARE SHEET ---

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun sharePaymentReminderText(
        context: Context,
        partyName: String,
        docNumber: String,
        balanceDueCents: Long,
        dueDate: String,
        settings: BusinessSettings
    ) {
        val amountStr = HrmsFormatters.formatCurrencyCents(balanceDueCents)
        val upiLine = if (settings.upiId.isNotBlank()) "\nYou can pay quickly via UPI: ${settings.upiId}" else ""
        val bankLine = if (settings.bankAccountNo.isNotBlank()) {
            "\nBank: ${settings.bankName} | A/c: ${settings.bankAccountNo} | IFSC: ${settings.bankIfsc}"
        } else ""
        val msg = """
            Dear $partyName,
            
            Gentle payment reminder from ${settings.displayCompanyName()}.
            Invoice: $docNumber
            Balance Due: $amountStr
            Due Date: $dueDate$upiLine$bankLine
            
            Thank you for your business!
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, msg)
        }
        context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
    }

    private fun writeCsv(context: Context, fileName: String, content: String): File {
        val file = createExportFile(context, fileName)
        file.writeText(content)
        return file
    }

    private fun createExportFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, fileName)
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36)

    private fun csvEsc(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun centsToDec(cents: Long): String =
        String.format(java.util.Locale.US, "%.2f", cents / 100.0)

    private fun paint(
        size: Float,
        color: Int,
        bold: Boolean,
        align: Paint.Align = Paint.Align.LEFT
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textAlign = align
    }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        words.forEach { w ->
            if (current.length + w.length + 1 > maxCharsPerLine && current.isNotEmpty()) {
                lines.add(current.toString())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(w)
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}
