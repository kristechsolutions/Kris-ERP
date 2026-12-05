package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgeingReport
import com.example.data.BusinessSettings
import com.example.data.Gstr1Report
import com.example.data.Gstr3bReport
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.InventoryStatus
import com.example.data.MonthlyTrendPoint
import com.example.data.ProfitAndLossReport
import com.example.data.TopCustomerMetric
import com.example.data.TrialBalanceReport
import com.example.export.ErpExportManager
import com.example.ui.theme.PeopleDeskThemeTokens

@Composable
fun ReportsAnalyticsTab(
    trends: List<MonthlyTrendPoint>,
    gstr3b: Gstr3bReport,
    topCustomers: List<TopCustomerMetric>,
    inventory: List<InventoryItem>
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val salesColor = MaterialTheme.colorScheme.primary
    val purchaseColor = MaterialTheme.colorScheme.secondary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Monthly Revenue vs Purchases Compose Canvas Chart
        item {
            ReportCard(title = "Monthly Sales vs. Purchases Trend") {
                if (trends.isEmpty()) {
                    Text(
                        "Create invoices or log purchase bills to view your live monthly revenue vs. expense trend chart.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(color = salesColor, label = "Sales")
                        LegendDot(color = purchaseColor, label = "Purchases & Expenses")
                    }
                    Spacer(Modifier.height(6.dp))
                    val maxVal = trends.maxOf { maxOf(it.salesCents, it.purchaseAndExpenseCents) }.coerceAtLeast(100L)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        val groupCount = trends.size.coerceAtLeast(1)
                        val groupWidth = size.width / groupCount
                        val barWidth = (groupWidth * 0.30f).coerceIn(10f, 36f)
                        val gap = 6f
                        val chartHeight = size.height - 12f

                        // Horizontal baseline
                        drawLine(
                            color = Color.Gray.copy(alpha = 0.25f),
                            start = Offset(0f, chartHeight),
                            end = Offset(size.width, chartHeight),
                            strokeWidth = 2f
                        )

                        trends.forEachIndexed { idx, point ->
                            val centerX = (idx + 0.5f) * groupWidth
                            val salesHeight = (point.salesCents.toFloat() / maxVal.toFloat()) * (chartHeight - 8f)
                            val purHeight = (point.purchaseAndExpenseCents.toFloat() / maxVal.toFloat()) * (chartHeight - 8f)

                            if (salesHeight > 0f) {
                                drawRoundRect(
                                    color = salesColor,
                                    topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - salesHeight),
                                    size = Size(barWidth, salesHeight),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                            if (purHeight > 0f) {
                                drawRoundRect(
                                    color = purchaseColor,
                                    topLeft = Offset(centerX + gap / 2f, chartHeight - purHeight),
                                    size = Size(barWidth, purHeight),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        trends.forEach { point ->
                            Text(
                                text = point.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. GST Output vs Eligible ITC Comparison
        item {
            ReportCard(title = "GST Output vs. Input Tax Credit (ITC)") {
                val maxGst = maxOf(gstr3b.totalOutputGstCents, gstr3b.totalEligibleItcCents, 100L)
                val outFraction = (gstr3b.totalOutputGstCents.toFloat() / maxGst.toFloat()).coerceIn(0f, 1f)
                val itcFraction = (gstr3b.totalEligibleItcCents.toFloat() / maxGst.toFloat()).coerceIn(0f, 1f)

                Text("Output GST Liability: ${HrmsFormatters.formatCurrencyCents(gstr3b.totalOutputGstCents)}", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { outFraction },
                    color = semantic.warning,
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text("Eligible Input Tax Credit (ITC): ${HrmsFormatters.formatCurrencyCents(gstr3b.totalEligibleItcCents)}", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { itcFraction },
                    color = semantic.positive,
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                )
            }
        }

        // 3. Top Customers Leaderboard
        item {
            ReportCard(title = "Top Customers by Billing") {
                if (topCustomers.isEmpty()) {
                    Text(
                        "Issued invoices will automatically rank your top accounts here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    topCustomers.forEachIndexed { idx, cust ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${cust.customerName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${cust.invoiceCount} invoices • Outstanding ${HrmsFormatters.formatCompactCurrencyCents(cust.outstandingCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                HrmsFormatters.formatCurrencyCents(cust.totalBilledCents),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (idx < topCustomers.lastIndex) HorizontalDivider()
                    }
                }
            }
        }

        // 4. Stock Valuation & Low Stock Alert
        item {
            val totalStockValue = inventory.sumOf { it.totalValueCents() }
            val lowStock = inventory.filter { it.statusEnum() != InventoryStatus.IN_STOCK }
            ReportCard(title = "Inventory Valuation & Reorder Watch") {
                StatementRow("Total Closing Stock Value (${inventory.size} SKUs)", totalStockValue, bold = true)
                Text(
                    text = if (lowStock.isEmpty()) "All SKUs are healthy above reorder threshold." else "${lowStock.size} items need restocking soon:",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lowStock.isEmpty()) semantic.positive else semantic.warning
                )
                lowStock.take(5).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${item.name} (${item.sku})", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${item.quantityOnHand} ${item.unitLabel} left",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.danger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ReportsExportHubTab(
    settings: BusinessSettings,
    trialBalance: TrialBalanceReport,
    pnl: ProfitAndLossReport,
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    ageing: AgeingReport,
    inventory: List<InventoryItem>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ExportActionCard(
                title = "Financial & GST Summary (PDF)",
                subtitle = "Printable A4 report containing P&L, GSTR-3B Net Liability, and Trial Balance status.",
                icon = Icons.Default.PictureAsPdf,
                buttonLabel = "Share PDF",
                testTag = "export_financial_pdf_btn",
                onClick = {
                    ErpExportManager.exportFinancialSummaryPdf(context, trialBalance, pnl, gstr3b, settings).fold(
                        onSuccess = { ErpExportManager.shareFile(context, it, "application/pdf", "Share Financial Summary PDF") },
                        onFailure = { onShowMessage(it.localizedMessage ?: "Export failed") }
                    )
                }
            )
        }
        item {
            ExportActionCard(
                title = "GSTR-1 Filing Sheet (CSV)",
                subtitle = "B2B invoices by GSTIN, B2C supplies, Credit Notes & CGST/SGST/IGST split ready for CA/GST portal.",
                icon = Icons.Default.TableChart,
                buttonLabel = "Share CSV",
                testTag = "export_gstr1_csv_btn",
                onClick = {
                    ErpExportManager.exportGstr1Csv(context, gstr1, settings).fold(
                        onSuccess = { ErpExportManager.shareFile(context, it, "text/csv", "Share GSTR-1 CSV") },
                        onFailure = { onShowMessage(it.localizedMessage ?: "Export failed") }
                    )
                }
            )
        }
        item {
            ExportActionCard(
                title = "Trial Balance Sheet (CSV)",
                subtitle = "All active ledger accounts with Debit & Credit closing columns for Excel / Tally audit.",
                icon = Icons.Default.Download,
                buttonLabel = "Share CSV",
                testTag = "export_tb_csv_btn",
                onClick = {
                    ErpExportManager.exportTrialBalanceCsv(context, trialBalance).fold(
                        onSuccess = { ErpExportManager.shareFile(context, it, "text/csv", "Share Trial Balance CSV") },
                        onFailure = { onShowMessage(it.localizedMessage ?: "Export failed") }
                    )
                }
            )
        }
        item {
            ExportActionCard(
                title = "Receivables & Payables Ageing (CSV)",
                subtitle = "Full overdue breakdown across 0–30, 31–60, 61–90 and 90+ day ageing buckets.",
                icon = Icons.Default.TableChart,
                buttonLabel = "Share CSV",
                testTag = "export_ageing_csv_btn",
                onClick = {
                    ErpExportManager.exportOutstandingsCsv(context, ageing).fold(
                        onSuccess = { ErpExportManager.shareFile(context, it, "text/csv", "Share Ageing CSV") },
                        onFailure = { onShowMessage(it.localizedMessage ?: "Export failed") }
                    )
                }
            )
        }
        item {
            ExportActionCard(
                title = "Stock Valuation Register (CSV)",
                subtitle = "Complete SKU inventory valuation with quantities, unit rates, and reorder status.",
                icon = Icons.Default.Inventory2,
                buttonLabel = "Share CSV",
                testTag = "export_stock_csv_btn",
                onClick = {
                    ErpExportManager.exportStockValuationCsv(context, inventory).fold(
                        onSuccess = { ErpExportManager.shareFile(context, it, "text/csv", "Share Stock Valuation CSV") },
                        onFailure = { onShowMessage(it.localizedMessage ?: "Export failed") }
                    )
                }
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ExportActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    ReportCard(title = title) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(buttonLabel)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
