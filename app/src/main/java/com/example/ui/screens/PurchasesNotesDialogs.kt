package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.ExtractedPurchaseBill
import com.example.data.BusinessSettings
import com.example.data.CommerceHelpers
import com.example.data.GstTaxEngine
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.LedgerAccount
import com.example.data.NoteType
import com.example.data.PurchaseCategory
import kotlin.math.roundToLong

data class PurchaseBillFormSubmission(
    val billNumber: String,
    val vendorName: String,
    val vendorGstin: String,
    val billDate: String,
    val dueDate: String,
    val itemSummary: String,
    val hsnCode: String,
    val taxableCents: Long,
    val cgstCents: Long,
    val sgstCents: Long,
    val igstCents: Long,
    val paidAmountCents: Long,
    val category: PurchaseCategory,
    val itcEligible: Boolean,
    val notes: String,
    val stockInItemId: String?,
    val stockInQuantity: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchaseBillFormDialog(
    settings: BusinessSettings,
    existingCount: Int,
    prefill: ExtractedPurchaseBill?,
    inventory: List<InventoryItem>,
    onDismiss: () -> Unit,
    onConfirm: (PurchaseBillFormSubmission) -> Unit
) {
    var billNumber by remember {
        mutableStateOf(
            prefill?.billNumber ?: CommerceHelpers.generateCode(settings.purchasePrefix.ifBlank { "PUR" }, existingCount)
        )
    }
    var vendorName by remember { mutableStateOf(prefill?.vendorName ?: "") }
    var vendorGstin by remember { mutableStateOf(prefill?.vendorGstin ?: "") }
    var billDate by remember { mutableStateOf(prefill?.billDate ?: HrmsFormatters.todayDateKey()) }
    var dueDate by remember { mutableStateOf(prefill?.dueDate ?: CommerceHelpers.dateOffsetDays(15)) }
    var itemSummary by remember { mutableStateOf(prefill?.itemSummary ?: "") }
    var hsnCode by remember { mutableStateOf(prefill?.hsnCode ?: "") }
    var taxableStr by remember {
        mutableStateOf(prefill?.let { String.format(java.util.Locale.US, "%.2f", it.taxableCents / 100.0) } ?: "")
    }
    var gstRateStr by remember {
        mutableStateOf(
            if (prefill != null && prefill.taxableCents > 0L) {
                val tax = prefill.cgstCents + prefill.sgstCents + prefill.igstCents
                ((tax * 100.0) / prefill.taxableCents).roundToLong().toString()
            } else settings.defaultGstPercent.toString()
        )
    }
    var paidStr by remember { mutableStateOf("0") }
    var category by remember { mutableStateOf(prefill?.category ?: PurchaseCategory.INVENTORY_PURCHASE) }
    var itcEligible by remember { mutableStateOf(prefill?.itcEligible ?: true) }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }
    var selectedStockItemId by remember { mutableStateOf<String?>(null) }
    var stockInQtyStr by remember { mutableStateOf("0") }

    val taxableCents = ((taxableStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val gstPercent = gstRateStr.toIntOrNull()?.coerceIn(0, 50) ?: 0
    val split = GstTaxEngine.computeGstSplitFromRate(
        taxableCents = taxableCents,
        gstPercent = gstPercent,
        companyGstinOrState = settings.gstin.ifBlank { settings.stateCode },
        partyGstin = vendorGstin
    )
    val grandTotal = taxableCents + split.totalTaxCents

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (prefill != null) "Review & Edit Scanned Bill" else "New Purchase Bill") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = billNumber,
                    onValueChange = { billNumber = it },
                    label = { Text("Bill / Invoice No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vendorName,
                    onValueChange = { vendorName = it },
                    label = { Text("Vendor / Supplier Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("purchase_vendor_input")
                )
                OutlinedTextField(
                    value = vendorGstin,
                    onValueChange = { vendorGstin = it.uppercase().take(15) },
                    label = { Text("Vendor GSTIN (Optional)") },
                    supportingText = { Text("Auto-split: ${split.supplyLabel}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = itemSummary,
                    onValueChange = { itemSummary = it },
                    label = { Text("Items / Expense Description") },
                    modifier = Modifier.fillMaxWidth().testTag("purchase_summary_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxableStr,
                        onValueChange = { taxableStr = it },
                        label = { Text("Taxable ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("purchase_taxable_input")
                    )
                    OutlinedTextField(
                        value = gstRateStr,
                        onValueChange = { gstRateStr = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Text(
                    text = if (split.isInterState) {
                        "IGST: ${HrmsFormatters.formatCurrencyCents(split.igstCents)}  •  Grand Total: ${HrmsFormatters.formatCurrencyCents(grandTotal)}"
                    } else {
                        "CGST: ${HrmsFormatters.formatCurrencyCents(split.cgstCents)} + SGST: ${HrmsFormatters.formatCurrencyCents(split.sgstCents)}  •  Total: ${HrmsFormatters.formatCurrencyCents(grandTotal)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hsnCode,
                        onValueChange = { hsnCode = it.take(12) },
                        label = { Text("HSN/SAC") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text("Paid Now ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = billDate,
                        onValueChange = { billDate = it },
                        label = { Text("Bill Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Due Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PurchaseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Eligible for GST Input Tax Credit (ITC)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = itcEligible, onCheckedChange = { itcEligible = it })
                }

                if (inventory.isNotEmpty() && settings.autoAdjustStock) {
                    Text("Optional Stock-In to Inventory", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedStockItemId == null,
                            onClick = { selectedStockItemId = null },
                            label = { Text("None") }
                        )
                        inventory.take(6).forEach { inv ->
                            FilterChip(
                                selected = selectedStockItemId == inv.id,
                                onClick = { selectedStockItemId = inv.id },
                                label = { Text(inv.name.take(18)) }
                            )
                        }
                    }
                    if (selectedStockItemId != null) {
                        OutlinedTextField(
                            value = stockInQtyStr,
                            onValueChange = { stockInQtyStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Quantity to Add to Stock") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = vendorName.trim().length >= 2 && itemSummary.trim().length >= 2 && grandTotal >= 100L,
                onClick = {
                    val paidCents = ((paidStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceIn(0L, grandTotal)
                    onConfirm(
                        PurchaseBillFormSubmission(
                            billNumber = billNumber.trim(),
                            vendorName = vendorName.trim(),
                            vendorGstin = vendorGstin.trim().uppercase(),
                            billDate = billDate.trim(),
                            dueDate = dueDate.trim(),
                            itemSummary = itemSummary.trim(),
                            hsnCode = hsnCode.trim(),
                            taxableCents = taxableCents,
                            cgstCents = split.cgstCents,
                            sgstCents = split.sgstCents,
                            igstCents = split.igstCents,
                            paidAmountCents = paidCents,
                            category = category,
                            itcEligible = itcEligible,
                            notes = notes.trim(),
                            stockInItemId = selectedStockItemId,
                            stockInQuantity = stockInQtyStr.toLongOrNull() ?: 0L
                        )
                    )
                },
                modifier = Modifier.testTag("save_purchase_bill_button")
            ) {
                Text("Save Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordPaymentAmountDialog(
    title: String,
    partyName: String,
    totalCents: Long,
    alreadyPaidCents: Long,
    paymentAccounts: List<LedgerAccount>,
    onDismiss: () -> Unit,
    onConfirm: (Long, LedgerAccount?) -> Unit
) {
    val balanceDue = (totalCents - alreadyPaidCents).coerceAtLeast(0L)
    var amountStr by remember {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", balanceDue / 100.0))
    }
    var selectedAccount by remember { mutableStateOf(paymentAccounts.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$partyName • Balance Due: ${HrmsFormatters.formatCurrencyCents(balanceDue)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Payment Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("record_payment_amount_input")
                )
                if (paymentAccounts.isNotEmpty()) {
                    Text("Bank / Cash Account (Auto-Contra)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        paymentAccounts.take(6).forEach { acct ->
                            FilterChip(
                                selected = selectedAccount?.id == acct.id,
                                onClick = { selectedAccount = acct },
                                label = { Text(acct.name.take(20)) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = ((amountStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceIn(0L, balanceDue)
                    if (cents > 0L) onConfirm(cents, selectedAccount)
                },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("Record Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreditDebitNoteFormDialog(
    settings: BusinessSettings,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (
        noteNumber: String,
        noteType: NoteType,
        partyName: String,
        partyGstin: String,
        originalDocNumber: String,
        noteDate: String,
        reason: String,
        taxableCents: Long,
        taxCents: Long,
        notes: String
    ) -> Unit
) {
    var noteType by remember { mutableStateOf(NoteType.CREDIT_NOTE) }
    var noteNumber by remember {
        mutableStateOf(CommerceHelpers.generateCode(settings.creditNotePrefix.ifBlank { "CN" }, existingCount))
    }
    var partyName by remember { mutableStateOf("") }
    var partyGstin by remember { mutableStateOf("") }
    var originalDoc by remember { mutableStateOf("") }
    var noteDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var reason by remember { mutableStateOf("") }
    var taxableStr by remember { mutableStateOf("") }
    var taxStr by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue Credit / Debit Note") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteType.entries.forEach { t ->
                        FilterChip(
                            selected = noteType == t,
                            onClick = {
                                noteType = t
                                val prefix = if (t == NoteType.CREDIT_NOTE) settings.creditNotePrefix else settings.debitNotePrefix
                                noteNumber = CommerceHelpers.generateCode(prefix.ifBlank { "CN" }, existingCount)
                            },
                            label = { Text(t.shortLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = noteNumber,
                    onValueChange = { noteNumber = it },
                    label = { Text("Note Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text(if (noteType == NoteType.CREDIT_NOTE) "Customer Name" else "Vendor Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = partyGstin,
                    onValueChange = { partyGstin = it.uppercase().take(15) },
                    label = { Text("Party GSTIN (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = originalDoc,
                    onValueChange = { originalDoc = it },
                    label = { Text("Original Invoice / Bill No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (e.g., Sales return, Rate difference)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxableStr,
                        onValueChange = { taxableStr = it },
                        label = { Text("Taxable ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxStr,
                        onValueChange = { taxStr = it },
                        label = { Text("GST ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = noteDate,
                    onValueChange = { noteDate = it },
                    label = { Text("Note Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val taxable = ((taxableStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
            val tax = ((taxStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
            Button(
                enabled = partyName.trim().length >= 2 && reason.trim().length >= 2 && (taxable + tax) >= 100L,
                onClick = {
                    onConfirm(
                        noteNumber.trim(),
                        noteType,
                        partyName.trim(),
                        partyGstin.trim().uppercase(),
                        originalDoc.trim(),
                        noteDate.trim(),
                        reason.trim(),
                        taxable,
                        tax,
                        notes.trim()
                    )
                },
                modifier = Modifier.testTag("save_credit_debit_note_button")
            ) {
                Text("Issue Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
