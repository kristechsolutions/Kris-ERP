package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CommerceHelpers
import com.example.data.HrmsFormatters
import com.example.data.InventoryCategory
import com.example.data.InventoryItem
import com.example.data.InvoiceStatus
import com.example.data.Lead
import com.example.data.OrderStatus
import com.example.data.QuotationStatus
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToLong

private fun parseDollarsToCents(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isEmpty()) return 0L
    val value = clean.toDoubleOrNull() ?: return null
    if (value < 0.0) return null
    return (value * 100.0).roundToLong()
}

@Composable
internal fun InventoryFormDialog(
    initialItem: InventoryItem?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onSave: (
        sku: String,
        name: String,
        category: InventoryCategory,
        unitPriceCents: Long,
        quantityOnHand: Long,
        reorderLevel: Long,
        unitLabel: String,
        notes: String
    ) -> Unit
) {
    val isEditing = initialItem != null
    var sku by remember {
        mutableStateOf(initialItem?.sku ?: "SKU-${(1001 + existingCount)}")
    }
    var name by remember { mutableStateOf(initialItem?.name.orEmpty()) }
    var category by remember { mutableStateOf(initialItem?.categoryEnum() ?: InventoryCategory.HARDWARE) }
    var priceDollars by remember {
        mutableStateOf(
            if (initialItem != null) (initialItem.unitPriceCents / 100.0).toString() else ""
        )
    }
    var qtyText by remember { mutableStateOf(initialItem?.quantityOnHand?.toString() ?: "10") }
    var reorderText by remember { mutableStateOf(initialItem?.reorderLevel?.toString() ?: "5") }
    var unitLabel by remember { mutableStateOf(initialItem?.unitLabel ?: "pcs") }
    var notes by remember { mutableStateOf(initialItem?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Inventory SKU" else "Add Inventory SKU") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it; errorText = null },
                        label = { Text("SKU *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("inventory_sku_input")
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it; errorText = null },
                        label = { Text("Unit *") },
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Item Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inventory_name_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InventoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = priceDollars,
                    onValueChange = { priceDollars = it; errorText = null },
                    label = { Text("Unit Price (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("inventory_price_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it; errorText = null },
                        label = { Text("On Hand *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("inventory_qty_input")
                    )
                    OutlinedTextField(
                        value = reorderText,
                        onValueChange = { reorderText = it; errorText = null },
                        label = { Text("Reorder At") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanSku = sku.trim()
                    val cleanName = name.trim()
                    val cleanUnit = unitLabel.trim()
                    val priceCents = parseDollarsToCents(priceDollars)
                    val qty = qtyText.trim().toLongOrNull()
                    val reorder = reorderText.trim().toLongOrNull() ?: 0L
                    when {
                        cleanSku.length !in 2..32 -> errorText = "SKU must be 2 to 32 characters."
                        cleanName.length !in 2..100 -> errorText = "Name must be 2 to 100 characters."
                        cleanUnit.length !in 1..20 -> errorText = "Unit label must be 1 to 20 characters."
                        priceCents == null || priceCents > 10_000_000_000L -> errorText = "Enter a valid unit price."
                        qty == null || qty !in 0L..1_000_000L -> errorText = "Quantity must be 0 to 1,000,000."
                        reorder !in 0L..1_000_000L -> errorText = "Reorder level is out of range."
                        else -> onSave(cleanSku, cleanName, category, priceCents, qty, reorder, cleanUnit, notes.trim())
                    }
                },
                modifier = Modifier.testTag("inventory_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
internal fun QuotationFormDialog(
    existingCount: Int,
    leads: List<Lead>,
    inventory: List<InventoryItem>,
    onDismiss: () -> Unit,
    onSave: (
        quoteNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        subtotalCents: Long,
        taxCents: Long,
        discountCents: Long,
        validUntil: String,
        status: QuotationStatus,
        notes: String
    ) -> Unit
) {
    var quoteNumber by remember { mutableStateOf(CommerceHelpers.generateCode("QT", existingCount)) }
    var customerName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var itemSummary by remember { mutableStateOf("") }
    var subtotalDollars by remember { mutableStateOf("") }
    var taxDollars by remember { mutableStateOf("0") }
    var discountDollars by remember { mutableStateOf("0") }
    var validUntil by remember { mutableStateOf(CommerceHelpers.dateOffsetDays(14)) }
    var status by remember { mutableStateOf(QuotationStatus.DRAFT) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewSub = parseDollarsToCents(subtotalDollars) ?: 0L
    val previewTax = parseDollarsToCents(taxDollars) ?: 0L
    val previewDisc = parseDollarsToCents(discountDollars) ?: 0L
    val previewTotal = (previewSub + previewTax - previewDisc).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Quotation") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leads.isNotEmpty()) {
                    Text("Quick-fill from Lead", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        leads.take(8).forEach { lead ->
                            FilterChip(
                                selected = customerName == lead.fullName && companyName == lead.companyName,
                                onClick = {
                                    customerName = lead.fullName
                                    companyName = lead.companyName
                                    if (lead.estimatedValueCents > 0L && subtotalDollars.isBlank()) {
                                        subtotalDollars = (lead.estimatedValueCents / 100.0).toString()
                                    }
                                },
                                label = { Text("${lead.fullName} (${lead.companyName})") }
                            )
                        }
                    }
                }
                if (inventory.isNotEmpty()) {
                    Text("Quick-add SKU", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        inventory.take(8).forEach { sku ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    itemSummary = if (itemSummary.isBlank()) "1x ${sku.name}" else "$itemSummary, 1x ${sku.name}"
                                    val newSub = (parseDollarsToCents(subtotalDollars) ?: 0L) + sku.unitPriceCents
                                    subtotalDollars = (newSub / 100.0).toString()
                                },
                                label = { Text("+ ${sku.name}") }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quoteNumber,
                        onValueChange = { quoteNumber = it; errorText = null },
                        label = { Text("Quote # *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = validUntil,
                        onValueChange = { validUntil = it; errorText = null },
                        label = { Text("Valid Until") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; errorText = null },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quote_customer_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it; errorText = null },
                    label = { Text("Company *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quote_company_input")
                )
                OutlinedTextField(
                    value = itemSummary,
                    onValueChange = { itemSummary = it; errorText = null },
                    label = { Text("Items / Scope *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("quote_items_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subtotalDollars,
                        onValueChange = { subtotalDollars = it; errorText = null },
                        label = { Text("Subtotal (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("quote_subtotal_input")
                    )
                    OutlinedTextField(
                        value = taxDollars,
                        onValueChange = { taxDollars = it; errorText = null },
                        label = { Text("Tax (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = discountDollars,
                        onValueChange = { discountDollars = it; errorText = null },
                        label = { Text("Disc (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Text(
                    text = "Quote Total: ${HrmsFormatters.formatCurrencyCents(previewTotal)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(QuotationStatus.DRAFT, QuotationStatus.SENT).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Terms / Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sub = parseDollarsToCents(subtotalDollars)
                    val tax = parseDollarsToCents(taxDollars)
                    val disc = parseDollarsToCents(discountDollars)
                    when {
                        quoteNumber.trim().length !in 2..32 -> errorText = "Quote number must be 2 to 32 characters."
                        customerName.trim().length !in 2..80 -> errorText = "Customer name must be 2 to 80 characters."
                        companyName.trim().length !in 1..80 -> errorText = "Company name is required."
                        itemSummary.trim().length !in 2..240 -> errorText = "Items summary must be 2 to 240 characters."
                        validUntil.trim().length !in 8..20 -> errorText = "Use YYYY-MM-DD for Valid Until."
                        sub == null || tax == null || disc == null -> errorText = "Enter valid currency amounts."
                        (sub + tax - disc) < 0L -> errorText = "Discount cannot exceed subtotal plus tax."
                        else -> onSave(
                            quoteNumber.trim(), customerName.trim(), companyName.trim(),
                            itemSummary.trim(), sub, tax, disc, validUntil.trim(), status, notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("quote_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
internal fun OrderFormDialog(
    existingCount: Int,
    leads: List<Lead>,
    inventory: List<InventoryItem>,
    onDismiss: () -> Unit,
    onSave: (
        orderNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        itemCount: Long,
        totalCents: Long,
        orderDate: String,
        status: OrderStatus,
        notes: String
    ) -> Unit
) {
    var orderNumber by remember { mutableStateOf(CommerceHelpers.generateCode("ORD", existingCount)) }
    var customerName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var itemSummary by remember { mutableStateOf("") }
    var itemCountText by remember { mutableStateOf("1") }
    var totalDollars by remember { mutableStateOf("") }
    var orderDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var status by remember { mutableStateOf(OrderStatus.PENDING) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Sales Order") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leads.isNotEmpty()) {
                    Text("Quick-fill Customer", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        leads.take(8).forEach { lead ->
                            FilterChip(
                                selected = customerName == lead.fullName && companyName == lead.companyName,
                                onClick = {
                                    customerName = lead.fullName
                                    companyName = lead.companyName
                                },
                                label = { Text("${lead.fullName} (${lead.companyName})") }
                            )
                        }
                    }
                }
                if (inventory.isNotEmpty()) {
                    Text("Quick-add SKU", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        inventory.take(8).forEach { sku ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    itemSummary = if (itemSummary.isBlank()) "1x ${sku.name}" else "$itemSummary, 1x ${sku.name}"
                                    val newTotal = (parseDollarsToCents(totalDollars) ?: 0L) + sku.unitPriceCents
                                    totalDollars = (newTotal / 100.0).toString()
                                },
                                label = { Text("+ ${sku.name}") }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = orderNumber,
                        onValueChange = { orderNumber = it; errorText = null },
                        label = { Text("Order # *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = orderDate,
                        onValueChange = { orderDate = it; errorText = null },
                        label = { Text("Order Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; errorText = null },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_customer_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it; errorText = null },
                    label = { Text("Company *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_company_input")
                )
                OutlinedTextField(
                    value = itemSummary,
                    onValueChange = { itemSummary = it; errorText = null },
                    label = { Text("Order Items *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("order_items_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = itemCountText,
                        onValueChange = { itemCountText = it; errorText = null },
                        label = { Text("Qty *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = totalDollars,
                        onValueChange = { totalDollars = it; errorText = null },
                        label = { Text("Order Total (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.3f).testTag("order_total_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(OrderStatus.PENDING, OrderStatus.CONFIRMED).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Delivery / Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val count = itemCountText.trim().toLongOrNull()
                    val total = parseDollarsToCents(totalDollars)
                    when {
                        orderNumber.trim().length !in 2..32 -> errorText = "Order number must be 2 to 32 characters."
                        customerName.trim().length !in 2..80 -> errorText = "Customer name must be 2 to 80 characters."
                        companyName.trim().length !in 1..80 -> errorText = "Company name is required."
                        itemSummary.trim().length !in 2..240 -> errorText = "Order items must be 2 to 240 characters."
                        orderDate.trim().length !in 8..20 -> errorText = "Use YYYY-MM-DD for order date."
                        count == null || count !in 1L..100_000L -> errorText = "Quantity must be at least 1."
                        total == null -> errorText = "Enter a valid non-negative order total."
                        else -> onSave(
                            orderNumber.trim(), customerName.trim(), companyName.trim(),
                            itemSummary.trim(), count, total, orderDate.trim(), status, notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("order_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
internal fun InvoiceFormDialog(
    existingCount: Int,
    leads: List<Lead>,
    settings: com.example.data.BusinessSettings = com.example.data.BusinessSettings(),
    onDismiss: () -> Unit,
    onSave: (
        invoiceNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        subtotalCents: Long,
        taxCents: Long,
        issueDate: String,
        dueDate: String,
        status: InvoiceStatus,
        notes: String,
        partyGstin: String,
        hsnCode: String,
        cgstCents: Long,
        sgstCents: Long,
        igstCents: Long
    ) -> Unit
) {
    var invoiceNumber by remember {
        mutableStateOf(CommerceHelpers.generateCode(settings.invoicePrefix.ifBlank { "INV" }, existingCount))
    }
    var customerName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var partyGstin by remember { mutableStateOf("") }
    var hsnCode by remember { mutableStateOf("") }
    var itemSummary by remember { mutableStateOf("") }
    var subtotalDollars by remember { mutableStateOf("") }
    var gstRateText by remember { mutableStateOf(settings.defaultGstPercent.toString()) }
    var issueDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var dueDate by remember { mutableStateOf(CommerceHelpers.dateOffsetDays(15)) }
    var status by remember { mutableStateOf(InvoiceStatus.SENT) }
    var notes by remember { mutableStateOf(settings.termsAndConditions.take(160)) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val subCents = parseDollarsToCents(subtotalDollars) ?: 0L
    val gstPercent = gstRateText.toIntOrNull()?.coerceIn(0, 50) ?: 0
    val gstSplit = com.example.data.GstTaxEngine.computeGstSplitFromRate(
        taxableCents = subCents,
        gstPercent = gstPercent,
        companyGstinOrState = settings.gstin.ifBlank { settings.stateCode },
        partyGstin = partyGstin
    )
    val previewTotal = subCents + gstSplit.totalTaxCents

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create GST Tax Invoice") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leads.isNotEmpty()) {
                    Text("Quick-fill Customer", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        leads.take(8).forEach { lead ->
                            FilterChip(
                                selected = customerName == lead.fullName && companyName == lead.companyName,
                                onClick = {
                                    customerName = lead.fullName
                                    companyName = lead.companyName
                                },
                                label = { Text("${lead.fullName} (${lead.companyName})") }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = invoiceNumber,
                    onValueChange = { invoiceNumber = it; errorText = null },
                    label = { Text("Invoice # *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; errorText = null },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invoice_customer_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it; errorText = null },
                    label = { Text("Company *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invoice_company_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = partyGstin,
                        onValueChange = { partyGstin = it.uppercase().take(15) },
                        label = { Text("Party GSTIN") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = hsnCode,
                        onValueChange = { hsnCode = it.take(12) },
                        label = { Text("HSN/SAC") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = itemSummary,
                    onValueChange = { itemSummary = it; errorText = null },
                    label = { Text("Line Items Summary *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("invoice_items_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subtotalDollars,
                        onValueChange = { subtotalDollars = it; errorText = null },
                        label = { Text("Taxable (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.2f).testTag("invoice_subtotal_input")
                    )
                    OutlinedTextField(
                        value = gstRateText,
                        onValueChange = { gstRateText = it.filter { ch -> ch.isDigit() }.take(2); errorText = null },
                        label = { Text("GST %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Text(
                    text = if (gstSplit.isInterState) {
                        "${gstSplit.supplyLabel}: IGST ${HrmsFormatters.formatCurrencyCents(gstSplit.igstCents)}"
                    } else {
                        "${gstSplit.supplyLabel}: CGST ${HrmsFormatters.formatCurrencyCents(gstSplit.cgstCents)} + SGST ${HrmsFormatters.formatCurrencyCents(gstSplit.sgstCents)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Grand Total: ${HrmsFormatters.formatCurrencyCents(previewTotal)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = issueDate,
                        onValueChange = { issueDate = it; errorText = null },
                        label = { Text("Issue Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it; errorText = null },
                        label = { Text("Due Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(InvoiceStatus.DRAFT, InvoiceStatus.SENT).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Payment Instructions") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sub = parseDollarsToCents(subtotalDollars)
                    when {
                        invoiceNumber.trim().length !in 2..32 -> errorText = "Invoice number must be 2 to 32 characters."
                        customerName.trim().length !in 2..80 -> errorText = "Customer name must be 2 to 80 characters."
                        companyName.trim().length !in 1..80 -> errorText = "Company name is required."
                        itemSummary.trim().length !in 2..240 -> errorText = "Line items summary is required."
                        issueDate.trim().length !in 8..20 || dueDate.trim().length !in 8..20 -> errorText = "Use YYYY-MM-DD dates."
                        sub == null -> errorText = "Enter a valid non-negative taxable amount."
                        else -> onSave(
                            invoiceNumber.trim(),
                            customerName.trim(),
                            companyName.trim(),
                            itemSummary.trim(),
                            sub,
                            gstSplit.totalTaxCents,
                            issueDate.trim(),
                            dueDate.trim(),
                            status,
                            notes.trim(),
                            partyGstin.trim().uppercase(),
                            hsnCode.trim(),
                            gstSplit.cgstCents,
                            gstSplit.sgstCents,
                            gstSplit.igstCents
                        )
                    }
                },
                modifier = Modifier.testTag("invoice_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
