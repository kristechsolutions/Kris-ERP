package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.InventoryStatus
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.OrderStatus
import com.example.data.Quotation
import com.example.data.QuotationStatus
import com.example.data.SalesOrder
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingPanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PeopleDeskThemeTokens
import com.example.ui.viewmodel.UiState

// --- 1. ORDERS TAB ---

@Composable
internal fun OrdersTabContent(
    ordersState: UiState<List<SalesOrder>>,
    onCreateOrder: () -> Unit,
    onUpdateStatus: (SalesOrder, OrderStatus) -> Unit,
    onGenerateInvoice: (SalesOrder) -> Unit,
    onDeleteOrder: (SalesOrder) -> Unit
) {
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }

    when (ordersState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(ordersState.message) }
        is UiState.Success -> {
            val all = ordersState.data
            val activeOrders = all.filter { it.statusEnum() == OrderStatus.PENDING || it.statusEnum() == OrderStatus.CONFIRMED }
            val volumeCents = all.filter { it.statusEnum() != OrderStatus.CANCELLED }.sumOf { it.totalCents }
            val filtered = if (statusFilter == null) all else all.filter { it.statusEnum() == statusFilter }

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("orders_tab_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Active Orders",
                            value = activeOrders.size.toString(),
                            subtitle = "${all.size} total orders",
                            icon = Icons.Rounded.ShoppingBag,
                            tone = BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Order Volume",
                            value = HrmsFormatters.formatCompactCurrencyCents(volumeCents),
                            subtitle = "${all.count { it.statusEnum() == OrderStatus.FULFILLED }} fulfilled",
                            icon = Icons.Rounded.LocalShipping,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("All (${all.size})") }
                        )
                        OrderStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text("${st.label} (${all.count { it.statusEnum() == st }})") }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.ShoppingBag,
                            title = "No sales orders yet",
                            description = "Create customer orders directly or convert an accepted quotation in one tap.",
                            actionLabel = stringResource(R.string.action_add_order),
                            onActionClick = onCreateOrder,
                            actionTestTag = "empty_add_order_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { order ->
                        SalesOrderCard(
                            order = order,
                            onUpdateStatus = { onUpdateStatus(order, it) },
                            onGenerateInvoice = { onGenerateInvoice(order) },
                            onDelete = { onDeleteOrder(order) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesOrderCard(
    order: SalesOrder,
    onUpdateStatus: (OrderStatus) -> Unit,
    onGenerateInvoice: () -> Unit,
    onDelete: () -> Unit
) {
    val status = order.statusEnum()
    val tone = when (status) {
        OrderStatus.PENDING -> BadgeTone.WARNING
        OrderStatus.CONFIRMED -> BadgeTone.INFO
        OrderStatus.FULFILLED -> BadgeTone.POSITIVE
        OrderStatus.CANCELLED -> BadgeTone.DANGER
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("order_card_${order.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = order.orderNumber,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(order.companyName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${order.customerName} • ${order.orderDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(label = status.label, tone = tone)
                    if (order.invoiced) {
                        StatusBadge(label = "Invoiced", tone = BadgeTone.POSITIVE)
                    }
                }
            }

            Text(order.itemSummary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)

            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${order.itemCount} unit${if (order.itemCount == 1L) "" else "s"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = HrmsFormatters.formatCurrencyCents(order.totalCents),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!status.isTerminal || !order.invoiced) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (status) {
                        OrderStatus.PENDING -> {
                            FilledTonalButton(
                                onClick = { onUpdateStatus(OrderStatus.CONFIRMED) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Confirm") }
                            OutlinedButton(
                                onClick = { onUpdateStatus(OrderStatus.CANCELLED) },
                                modifier = Modifier.height(48.dp)
                            ) { Text("Cancel") }
                        }
                        OrderStatus.CONFIRMED -> {
                            FilledTonalButton(
                                onClick = { onUpdateStatus(OrderStatus.FULFILLED) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Fulfill") }
                        }
                        else -> Unit
                    }
                    if (!order.invoiced && (status == OrderStatus.CONFIRMED || status == OrderStatus.FULFILLED)) {
                        Button(
                            onClick = onGenerateInvoice,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("order_invoice_${order.id}")
                        ) {
                            Text("Invoice")
                        }
                    }
                    if (!order.invoiced) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// --- 2. QUOTATIONS TAB ---

@Composable
internal fun QuotationsTabContent(
    quotationsState: UiState<List<Quotation>>,
    onCreateQuotation: () -> Unit,
    onUpdateStatus: (Quotation, QuotationStatus) -> Unit,
    onConvertToOrder: (Quotation) -> Unit,
    onShareQuotationPdf: (Quotation) -> Unit = {},
    onDeleteQuotation: (Quotation) -> Unit
) {
    var statusFilter by remember { mutableStateOf<QuotationStatus?>(null) }

    when (quotationsState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(quotationsState.message) }
        is UiState.Success -> {
            val all = quotationsState.data
            val openValueCents = all.filter { it.statusEnum() in listOf(QuotationStatus.DRAFT, QuotationStatus.SENT, QuotationStatus.ACCEPTED) }.sumOf { it.totalCents }
            val convertedCount = all.count { it.statusEnum() == QuotationStatus.CONVERTED }
            val filtered = if (statusFilter == null) all else all.filter { it.statusEnum() == statusFilter }

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("quotes_tab_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Open Quotes",
                            value = HrmsFormatters.formatCompactCurrencyCents(openValueCents),
                            subtitle = "${all.size} total quotes",
                            icon = Icons.Rounded.Description,
                            tone = BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Converted",
                            value = convertedCount.toString(),
                            subtitle = "${all.count { it.statusEnum() == QuotationStatus.ACCEPTED }} awaiting order",
                            icon = Icons.Rounded.CheckCircle,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All (${all.size})") })
                        QuotationStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text("${st.label} (${all.count { it.statusEnum() == st }})") }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Description,
                            title = "No quotations yet",
                            description = "Draft customer quotes with tax and discounts, track approvals, and convert to orders in one click.",
                            actionLabel = stringResource(R.string.action_add_quote),
                            onActionClick = onCreateQuotation,
                            actionTestTag = "empty_add_quote_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { quote ->
                        QuotationCard(
                            quotation = quote,
                            onUpdateStatus = { onUpdateStatus(quote, it) },
                            onConvertToOrder = { onConvertToOrder(quote) },
                            onSharePdf = { onShareQuotationPdf(quote) },
                            onDelete = { onDeleteQuotation(quote) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuotationCard(
    quotation: Quotation,
    onUpdateStatus: (QuotationStatus) -> Unit,
    onConvertToOrder: () -> Unit,
    onSharePdf: () -> Unit,
    onDelete: () -> Unit
) {
    val status = quotation.statusEnum()
    val tone = when (status) {
        QuotationStatus.DRAFT -> BadgeTone.NEUTRAL
        QuotationStatus.SENT -> BadgeTone.INFO
        QuotationStatus.ACCEPTED -> BadgeTone.POSITIVE
        QuotationStatus.CONVERTED -> BadgeTone.POSITIVE
        QuotationStatus.DECLINED -> BadgeTone.DANGER
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("quote_card_${quotation.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(quotation.quoteNumber, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Text(quotation.companyName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${quotation.customerName} • Valid until ${quotation.validUntil}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(label = status.label, tone = tone)
            }
            Text(quotation.itemSummary, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sub ${HrmsFormatters.formatCompactCurrencyCents(quotation.subtotalCents)} • Tax ${HrmsFormatters.formatCompactCurrencyCents(quotation.taxCents)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = HrmsFormatters.formatCurrencyCents(quotation.totalCents),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                when (status) {
                    QuotationStatus.DRAFT -> {
                        FilledTonalButton(onClick = { onUpdateStatus(QuotationStatus.SENT) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Send Quote")
                        }
                    }
                    QuotationStatus.SENT -> {
                        FilledTonalButton(onClick = { onUpdateStatus(QuotationStatus.ACCEPTED) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Accept")
                        }
                        OutlinedButton(onClick = { onUpdateStatus(QuotationStatus.DECLINED) }, modifier = Modifier.height(48.dp)) {
                            Text("Decline")
                        }
                    }
                    QuotationStatus.ACCEPTED -> {
                        Button(
                            onClick = onConvertToOrder,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("quote_convert_${quotation.id}")
                        ) {
                            Text("Convert to Order")
                        }
                    }
                    else -> {
                        Spacer(Modifier.weight(1f))
                    }
                }
                OutlinedButton(onClick = onSharePdf, modifier = Modifier.height(48.dp)) {
                    Text("PDF")
                }
                if (status != QuotationStatus.CONVERTED) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// --- 3. INVENTORY TAB ---

@Composable
internal fun InventoryTabContent(
    inventoryState: UiState<List<InventoryItem>>,
    onCreateItem: () -> Unit,
    onEditItem: (InventoryItem) -> Unit,
    onAdjustStock: (InventoryItem, Long) -> Unit,
    onDeleteItem: (InventoryItem) -> Unit
) {
    var statusFilter by remember { mutableStateOf<InventoryStatus?>(null) }

    when (inventoryState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(inventoryState.message) }
        is UiState.Success -> {
            val all = inventoryState.data
            val totalValueCents = all.sumOf { it.totalValueCents() }
            val alertCount = all.count { it.statusEnum() != InventoryStatus.IN_STOCK }
            val filtered = if (statusFilter == null) all else all.filter { it.statusEnum() == statusFilter }

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("inventory_tab_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Stock Value",
                            value = HrmsFormatters.formatCompactCurrencyCents(totalValueCents),
                            subtitle = "${all.size} catalog SKUs",
                            icon = Icons.Rounded.Inventory2,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Stock Alerts",
                            value = alertCount.toString(),
                            subtitle = "Low or out of stock",
                            icon = Icons.Rounded.WarningAmber,
                            tone = if (alertCount > 0) BadgeTone.WARNING else BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All (${all.size})") })
                        InventoryStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text("${st.label} (${all.count { it.statusEnum() == st }})") }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Inventory2,
                            title = "No inventory SKUs yet",
                            description = "Add products or service packages to track unit pricing, live quantities, and reorder thresholds.",
                            actionLabel = stringResource(R.string.action_add_inventory),
                            onActionClick = onCreateItem,
                            actionTestTag = "empty_add_inventory_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        InventoryItemCard(
                            item = item,
                            onAdjustStock = { delta -> onAdjustStock(item, delta) },
                            onEdit = { onEditItem(item) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    onAdjustStock: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = item.statusEnum()
    val tone = when (status) {
        InventoryStatus.IN_STOCK -> BadgeTone.POSITIVE
        InventoryStatus.LOW_STOCK -> BadgeTone.WARNING
        InventoryStatus.OUT_OF_STOCK -> BadgeTone.DANGER
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("inventory_card_${item.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${item.sku} • ${item.categoryEnum().label}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Unit price: ${HrmsFormatters.formatCurrencyCents(item.unitPriceCents)} / ${item.unitLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(label = status.label, tone = tone)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { onAdjustStock(-1L) },
                        enabled = item.quantityOnHand > 0L,
                        modifier = Modifier.size(48.dp).testTag("inventory_dec_${item.id}")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease stock")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${item.quantityOnHand} ${item.unitLabel}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                        )
                        Text("Min ${item.reorderLevel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = { onAdjustStock(1L) },
                        modifier = Modifier.size(48.dp).testTag("inventory_inc_${item.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase stock")
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_item), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// --- 4. INVOICES TAB ---

@Composable
internal fun InvoicesTabContent(
    invoicesState: UiState<List<Invoice>>,
    onCreateInvoice: () -> Unit,
    onUpdateStatus: (Invoice, InvoiceStatus) -> Unit,
    onRecordPayment: (Invoice) -> Unit = {},
    onSharePdf: (Invoice) -> Unit = {},
    onSendReminder: (Invoice) -> Unit = {},
    onDeleteInvoice: (Invoice) -> Unit
) {
    var statusFilter by remember { mutableStateOf<InvoiceStatus?>(null) }

    when (invoicesState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> Column(Modifier.padding(20.dp)) { InlineErrorBanner(invoicesState.message) }
        is UiState.Success -> {
            val all = invoicesState.data
            val outstandingCents = all.filter { it.statusEnum() != InvoiceStatus.DRAFT }.sumOf { it.balanceDueCents() }
            val collectedCents = all.sumOf { it.effectivePaidCents() }
            val filtered = if (statusFilter == null) all else all.filter { it.statusEnum() == statusFilter }

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("invoices_tab_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Outstanding",
                            value = HrmsFormatters.formatCompactCurrencyCents(outstandingCents),
                            subtitle = "${all.count { it.statusEnum() == InvoiceStatus.OVERDUE }} overdue",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            tone = if (outstandingCents > 0L) BadgeTone.WARNING else BadgeTone.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Collected",
                            value = HrmsFormatters.formatCompactCurrencyCents(collectedCents),
                            subtitle = "${all.count { it.statusEnum() == InvoiceStatus.PAID }} paid • ${all.count { it.statusEnum() == InvoiceStatus.PARTIAL }} partial",
                            icon = Icons.Rounded.Payments,
                            tone = BadgeTone.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All (${all.size})") })
                        InvoiceStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text("${st.label} (${all.count { it.statusEnum() == st }})") }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = "No invoices yet",
                            description = "Bill customers with automatic CGST/SGST or IGST split, UPI QR PDFs, and partial payment tracking.",
                            actionLabel = stringResource(R.string.action_add_invoice),
                            onActionClick = onCreateInvoice,
                            actionTestTag = "empty_add_invoice_button"
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { inv ->
                        InvoiceCard(
                            invoice = inv,
                            onUpdateStatus = { onUpdateStatus(inv, it) },
                            onRecordPayment = { onRecordPayment(inv) },
                            onSharePdf = { onSharePdf(inv) },
                            onSendReminder = { onSendReminder(inv) },
                            onDelete = { onDeleteInvoice(inv) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceCard(
    invoice: Invoice,
    onUpdateStatus: (InvoiceStatus) -> Unit,
    onRecordPayment: () -> Unit,
    onSharePdf: () -> Unit,
    onSendReminder: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = PeopleDeskThemeTokens.semantic
    val status = invoice.statusEnum()
    val tone = when (status) {
        InvoiceStatus.DRAFT -> BadgeTone.NEUTRAL
        InvoiceStatus.SENT -> BadgeTone.INFO
        InvoiceStatus.PARTIAL -> BadgeTone.WARNING
        InvoiceStatus.OVERDUE -> BadgeTone.DANGER
        InvoiceStatus.PAID -> BadgeTone.POSITIVE
    }
    val paidCents = invoice.effectivePaidCents()
    val dueCents = invoice.balanceDueCents()
    val progress = if (invoice.totalCents > 0L) (paidCents.toFloat() / invoice.totalCents.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier.fillMaxWidth().testTag("invoice_card_${invoice.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(invoice.invoiceNumber, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Text(invoice.companyName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${invoice.customerName} • Due ${invoice.dueDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (invoice.partyGstin.isNotBlank()) {
                        Text("GSTIN: ${invoice.partyGstin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusBadge(label = status.label, tone = tone)
            }
            Text(invoice.itemSummary, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val gstTag = when {
                            invoice.igstCents > 0L -> "IGST ${HrmsFormatters.formatCompactCurrencyCents(invoice.igstCents)}"
                            invoice.cgstCents + invoice.sgstCents > 0L -> "CGST+SGST ${HrmsFormatters.formatCompactCurrencyCents(invoice.cgstCents + invoice.sgstCents)}"
                            invoice.taxCents > 0L -> "Tax ${HrmsFormatters.formatCompactCurrencyCents(invoice.taxCents)}"
                            else -> "Issued ${invoice.issueDate}"
                        }
                        Text(gstTag, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = HrmsFormatters.formatCurrencyCents(invoice.totalCents),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (paidCents > 0L && status != InvoiceStatus.PAID) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Paid ${HrmsFormatters.formatCompactCurrencyCents(paidCents)}", style = MaterialTheme.typography.labelSmall, color = semantic.positive)
                            Text("Due ${HrmsFormatters.formatCompactCurrencyCents(dueCents)}", style = MaterialTheme.typography.labelSmall, color = semantic.warning, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (status == InvoiceStatus.DRAFT) {
                    FilledTonalButton(onClick = { onUpdateStatus(InvoiceStatus.SENT) }, modifier = Modifier.weight(1f).height(44.dp)) {
                        Text("Send")
                    }
                } else if (status != InvoiceStatus.PAID) {
                    Button(
                        onClick = onRecordPayment,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.positive),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("invoice_pay_${invoice.id}")
                    ) {
                        Text("Pay")
                    }
                    OutlinedButton(onClick = onSendReminder, modifier = Modifier.height(44.dp)) {
                        Text("Remind")
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                OutlinedButton(onClick = onSharePdf, modifier = Modifier.height(44.dp).testTag("invoice_pdf_${invoice.id}")) {
                    Text("PDF")
                }
                if (status != InvoiceStatus.PAID) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
