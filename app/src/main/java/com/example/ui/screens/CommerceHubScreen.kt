package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InventoryItem
import com.example.data.Invoice
import com.example.data.Lead
import com.example.data.Quotation
import com.example.data.SalesOrder
import com.example.ui.viewmodel.CommerceViewModel
import com.example.ui.viewmodel.UiState

enum class CommerceTab(val labelRes: Int, val testTag: String) {
    ORDERS(R.string.commerce_tab_orders, "commerce_tab_orders"),
    QUOTES(R.string.commerce_tab_quotes, "commerce_tab_quotes"),
    INVENTORY(R.string.commerce_tab_inventory, "commerce_tab_inventory"),
    INVOICES(R.string.commerce_tab_invoices, "commerce_tab_invoices")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommerceHubScreen(
    selectedTab: CommerceTab,
    onSelectTab: (CommerceTab) -> Unit,
    inventoryState: UiState<List<InventoryItem>>,
    quotationsState: UiState<List<Quotation>>,
    ordersState: UiState<List<SalesOrder>>,
    invoicesState: UiState<List<Invoice>>,
    leadsState: UiState<List<Lead>>,
    commerceViewModel: CommerceViewModel,
    businessSettings: com.example.data.BusinessSettings = com.example.data.BusinessSettings(),
    ledgers: List<com.example.data.LedgerAccount> = emptyList(),
    onShowMessage: (String) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val inventoryList = (inventoryState as? UiState.Success)?.data.orEmpty()
    val quotationsList = (quotationsState as? UiState.Success)?.data.orEmpty()
    val ordersList = (ordersState as? UiState.Success)?.data.orEmpty()
    val invoicesList = (invoicesState as? UiState.Success)?.data.orEmpty()
    val leadsList = (leadsState as? UiState.Success)?.data.orEmpty()

    var showCreateOrder by remember { mutableStateOf(false) }
    var showCreateQuote by remember { mutableStateOf(false) }
    var showCreateInventory by remember { mutableStateOf(false) }
    var editingInventory by remember { mutableStateOf<InventoryItem?>(null) }
    var showCreateInvoice by remember { mutableStateOf(false) }
    var paymentTargetInvoice by remember { mutableStateOf<Invoice?>(null) }

    val fabDesc = when (selectedTab) {
        CommerceTab.ORDERS -> stringResource(R.string.action_add_order)
        CommerceTab.QUOTES -> stringResource(R.string.action_add_quote)
        CommerceTab.INVENTORY -> stringResource(R.string.action_add_inventory)
        CommerceTab.INVOICES -> stringResource(R.string.action_add_invoice)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        CommerceTab.ORDERS -> showCreateOrder = true
                        CommerceTab.QUOTES -> showCreateQuote = true
                        CommerceTab.INVENTORY -> showCreateInventory = true
                        CommerceTab.INVOICES -> showCreateInvoice = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("commerce_fab_${selectedTab.name.lowercase()}")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = fabDesc)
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.commerce_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.commerce_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                CommerceTab.entries.forEach { tab ->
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
                CommerceTab.ORDERS -> OrdersTabContent(
                    ordersState = ordersState,
                    onCreateOrder = { showCreateOrder = true },
                    onUpdateStatus = { order, next ->
                        commerceViewModel.updateOrderStatus(order.id, order.orderNumber, next)
                    },
                    onGenerateInvoice = { order ->
                        commerceViewModel.generateInvoiceFromOrder(order)
                    },
                    onDeleteOrder = { order ->
                        commerceViewModel.deleteSalesOrder(order.id, order.orderNumber)
                    }
                )

                CommerceTab.QUOTES -> QuotationsTabContent(
                    quotationsState = quotationsState,
                    onCreateQuotation = { showCreateQuote = true },
                    onUpdateStatus = { quote, next ->
                        commerceViewModel.updateQuotationStatus(quote.id, quote.quoteNumber, next)
                    },
                    onConvertToOrder = { quote ->
                        commerceViewModel.convertQuotationToOrder(quote)
                    },
                    onShareQuotationPdf = { quote ->
                        com.example.export.ErpExportManager.exportQuotationPdf(context, quote, businessSettings).fold(
                            onSuccess = { file ->
                                com.example.export.ErpExportManager.shareFile(context, file, "application/pdf", "Share Quotation PDF")
                            },
                            onFailure = { onShowMessage(it.localizedMessage ?: "PDF export failed") }
                        )
                    },
                    onDeleteQuotation = { quote ->
                        commerceViewModel.deleteQuotation(quote.id, quote.quoteNumber)
                    }
                )

                CommerceTab.INVENTORY -> InventoryTabContent(
                    inventoryState = inventoryState,
                    onCreateItem = { showCreateInventory = true },
                    onEditItem = { editingInventory = it },
                    onAdjustStock = { item, delta ->
                        commerceViewModel.adjustInventoryStock(item, delta)
                    },
                    onDeleteItem = { item ->
                        commerceViewModel.deleteInventoryItem(item.id, item.name)
                    }
                )

                CommerceTab.INVOICES -> InvoicesTabContent(
                    invoicesState = invoicesState,
                    onCreateInvoice = { showCreateInvoice = true },
                    onUpdateStatus = { inv, next ->
                        commerceViewModel.updateInvoiceStatus(inv.id, inv.invoiceNumber, next)
                    },
                    onRecordPayment = { inv -> paymentTargetInvoice = inv },
                    onSharePdf = { inv ->
                        com.example.export.ErpExportManager.exportTaxInvoicePdf(context, inv, businessSettings).fold(
                            onSuccess = { file ->
                                com.example.export.ErpExportManager.shareFile(context, file, "application/pdf", "Share GST Tax Invoice PDF")
                            },
                            onFailure = { onShowMessage(it.localizedMessage ?: "PDF export failed") }
                        )
                    },
                    onSendReminder = { inv ->
                        com.example.export.ErpExportManager.sharePaymentReminderText(
                            context = context,
                            partyName = inv.companyName.ifBlank { inv.customerName },
                            docNumber = inv.invoiceNumber,
                            balanceDueCents = inv.balanceDueCents(),
                            dueDate = inv.dueDate,
                            settings = businessSettings
                        )
                    },
                    onDeleteInvoice = { inv ->
                        commerceViewModel.deleteInvoice(inv.id, inv.invoiceNumber)
                    }
                )
            }
        }
    }

    if (showCreateInventory) {
        InventoryFormDialog(
            initialItem = null,
            existingCount = inventoryList.size,
            onDismiss = { showCreateInventory = false },
            onSave = { sku, name, cat, price, qty, reorder, unit, notes ->
                commerceViewModel.addInventoryItem(sku, name, cat, price, qty, reorder, unit, notes)
                showCreateInventory = false
            }
        )
    }

    editingInventory?.let { target ->
        InventoryFormDialog(
            initialItem = target,
            existingCount = inventoryList.size,
            onDismiss = { editingInventory = null },
            onSave = { sku, name, cat, price, qty, reorder, unit, notes ->
                commerceViewModel.updateInventoryItem(target.id, sku, name, cat, price, qty, reorder, unit, notes)
                editingInventory = null
            }
        )
    }

    if (showCreateQuote) {
        QuotationFormDialog(
            existingCount = quotationsList.size,
            leads = leadsList,
            inventory = inventoryList,
            onDismiss = { showCreateQuote = false },
            onSave = { code, cust, comp, items, sub, tax, disc, valid, status, notes ->
                commerceViewModel.addQuotation(code, cust, comp, items, sub, tax, disc, valid, status, notes)
                showCreateQuote = false
            }
        )
    }

    if (showCreateOrder) {
        OrderFormDialog(
            existingCount = ordersList.size,
            leads = leadsList,
            inventory = inventoryList,
            onDismiss = { showCreateOrder = false },
            onSave = { code, cust, comp, items, count, total, date, status, notes ->
                commerceViewModel.addSalesOrder(code, cust, comp, items, count, total, date, status, notes)
                showCreateOrder = false
            }
        )
    }

    if (showCreateInvoice) {
        InvoiceFormDialog(
            existingCount = invoicesList.size,
            leads = leadsList,
            settings = businessSettings,
            onDismiss = { showCreateInvoice = false },
            onSave = { code, cust, comp, items, sub, tax, issue, due, status, notes, gstin, hsn, cgst, sgst, igst ->
                commerceViewModel.addInvoice(
                    invoiceNumber = code,
                    customerName = cust,
                    companyName = comp,
                    itemSummary = items,
                    subtotalCents = sub,
                    taxCents = tax,
                    issueDate = issue,
                    dueDate = due,
                    status = status,
                    notes = notes,
                    partyGstin = gstin,
                    hsnCode = hsn,
                    cgstCents = cgst,
                    sgstCents = sgst,
                    igstCents = igst,
                    settings = businessSettings,
                    existingLedgers = ledgers
                )
                showCreateInvoice = false
            }
        )
    }

    paymentTargetInvoice?.let { inv ->
        RecordPaymentAmountDialog(
            title = "Record Receipt for ${inv.invoiceNumber}",
            partyName = inv.companyName.ifBlank { inv.customerName },
            totalCents = inv.totalCents,
            alreadyPaidCents = inv.effectivePaidCents(),
            paymentAccounts = ledgers.filter {
                it.groupEnum() == com.example.data.LedgerGroupType.BANK_ACCOUNT ||
                    it.groupEnum() == com.example.data.LedgerGroupType.CASH_IN_HAND
            },
            onDismiss = { paymentTargetInvoice = null },
            onConfirm = { amountCents, accountLedger ->
                commerceViewModel.recordInvoicePayment(inv, amountCents, accountLedger, businessSettings, ledgers)
                paymentTargetInvoice = null
            }
        )
    }
}
