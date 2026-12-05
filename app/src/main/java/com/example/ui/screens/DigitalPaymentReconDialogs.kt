package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.example.data.HrmsFormatters
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.PaymentDirection
import com.example.data.PaymentMode
import com.example.data.VoucherType
import com.example.ui.viewmodel.CashBookViewModel
import com.example.ui.viewmodel.DigitalReconDraft
import kotlin.math.roundToLong

@Composable
fun DigitalPaymentEditDialog(
    initial: DigitalReconDraft,
    existingLedgers: List<LedgerAccount>,
    openInvoices: List<Invoice>,
    onDismiss: () -> Unit,
    onSave: (
        direction: PaymentDirection,
        paymentMode: PaymentMode,
        voucherType: VoucherType,
        targetLedgerName: String,
        targetLedgerGroup: LedgerGroupType,
        amountCents: Long,
        transactionDate: String,
        utrOrRefNo: String,
        bankDescription: String,
        linkedInvoice: Invoice?,
        markInvoicePaid: Boolean,
        learnMapping: Boolean
    ) -> Unit
) {
    var direction by remember(initial.id) { mutableStateOf(initial.direction) }
    var paymentMode by remember(initial.id) { mutableStateOf(initial.paymentMode) }
    var voucherType by remember(initial.id) { mutableStateOf(initial.voucherType) }
    var targetLedgerName by remember(initial.id) { mutableStateOf(initial.targetLedgerName) }
    var targetLedgerGroup by remember(initial.id) { mutableStateOf(initial.targetLedgerGroup) }
    var amountText by remember(initial.id) {
        mutableStateOf(
            if (initial.amountCents % 100L == 0L) (initial.amountCents / 100L).toString()
            else String.format(java.util.Locale.US, "%.2f", initial.amountCents / 100.0)
        )
    }
    var txDate by remember(initial.id) { mutableStateOf(initial.transactionDate) }
    var utrRef by remember(initial.id) { mutableStateOf(initial.utrOrRefNo) }
    var bankDesc by remember(initial.id) { mutableStateOf(initial.bankDescription) }
    var selectedInvoiceId by remember(initial.id) { mutableStateOf(initial.linkedInvoiceId) }
    var markInvoicePaid by remember(initial.id) { mutableStateOf(initial.markInvoicePaid) }
    var learnMapping by remember(initial.id) { mutableStateOf(initial.learnMapping) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val matchedExisting = remember(targetLedgerName, existingLedgers) {
        val key = CashBookViewModel.normalizeLedgerKey(targetLedgerName)
        existingLedgers.firstOrNull { CashBookViewModel.normalizeLedgerKey(it.name) == key }
    }
    val unpaidInvoices = remember(openInvoices) {
        openInvoices.filter { it.statusEnum() != InvoiceStatus.PAID }
    }
    val selectedInvoice = remember(selectedInvoiceId, unpaidInvoices) {
        unpaidInvoices.firstOrNull { it.id == selectedInvoiceId }
    }
    val (_, patternDisplay) = remember(initial.id) { initial.derivedPatternKeyAndDisplay() }

    val allowedModes = remember {
        listOf(
            PaymentMode.UPI,
            PaymentMode.NEFT,
            PaymentMode.IMPS,
            PaymentMode.RTGS,
            PaymentMode.BANK_TRANSFER,
            PaymentMode.CARD,
            PaymentMode.CHEQUE
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Transaction Mapping") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Direction & Voucher Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = direction == PaymentDirection.CREDIT && voucherType == VoucherType.RECEIPT,
                        onClick = {
                            direction = PaymentDirection.CREDIT
                            voucherType = VoucherType.RECEIPT
                        },
                        label = { Text("Credit • Receipt") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = direction == PaymentDirection.DEBIT && voucherType == VoucherType.PAYMENT,
                        onClick = {
                            direction = PaymentDirection.DEBIT
                            voucherType = VoucherType.PAYMENT
                        },
                        label = { Text("Debit • Payment") },
                        modifier = Modifier.weight(1f)
                    )
                }
                FilterChip(
                    selected = voucherType == VoucherType.CONTRA,
                    onClick = { voucherType = VoucherType.CONTRA },
                    label = { Text("Self / Bank Contra Transfer") }
                )

                Text(
                    text = "Payment Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedModes) { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = targetLedgerName,
                    onValueChange = {
                        targetLedgerName = it
                        validationError = null
                    },
                    label = { Text("Map to Ledger *") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            if (matchedExisting != null) {
                                "Existing ledger (${matchedExisting.groupEnum().label})"
                            } else {
                                "Will auto-create under ${targetLedgerGroup.label}"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("dp_edit_ledger_name")
                )

                if (existingLedgers.isNotEmpty()) {
                    Text(
                        text = "Pick Existing Ledger",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(existingLedgers.take(18), key = { it.id }) { existing ->
                            FilterChip(
                                selected = CashBookViewModel.normalizeLedgerKey(existing.name) ==
                                    CashBookViewModel.normalizeLedgerKey(targetLedgerName),
                                onClick = {
                                    targetLedgerName = existing.name
                                    targetLedgerGroup = existing.groupEnum()
                                },
                                label = { Text(existing.name) }
                            )
                        }
                    }
                }

                if (matchedExisting == null) {
                    Text(
                        text = "Account Group (Auto-Create)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LedgerGroupType.entries) { grp ->
                            FilterChip(
                                selected = targetLedgerGroup == grp,
                                onClick = { targetLedgerGroup = grp },
                                label = { Text(grp.label) }
                            )
                        }
                    }
                }

                // Link to open unpaid invoice (especially useful for UPI Credit receipts)
                if (direction == PaymentDirection.CREDIT && unpaidInvoices.isNotEmpty()) {
                    Text(
                        text = "Link Open Invoice (Optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedInvoiceId == null,
                                onClick = {
                                    selectedInvoiceId = null
                                    markInvoicePaid = false
                                },
                                label = { Text("None") }
                            )
                        }
                        items(unpaidInvoices.take(15), key = { it.id }) { inv ->
                            FilterChip(
                                selected = selectedInvoiceId == inv.id,
                                onClick = {
                                    selectedInvoiceId = inv.id
                                    markInvoicePaid = true
                                },
                                label = {
                                    Text("${inv.invoiceNumber} • ${HrmsFormatters.formatCompactCurrencyCents(inv.totalCents)}")
                                }
                            )
                        }
                    }
                    if (selectedInvoice != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mark ${selectedInvoice.invoiceNumber} as Paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = markInvoicePaid,
                                onCheckedChange = { markInvoicePaid = it }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            validationError = null
                        },
                        label = { Text("Amount (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("dp_edit_amount")
                    )
                    OutlinedTextField(
                        value = txDate,
                        onValueChange = { txDate = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = utrRef,
                    onValueChange = { utrRef = it },
                    label = { Text("UTR / UPI Ref No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = bankDesc,
                    onValueChange = { bankDesc = it },
                    label = { Text("Bank Particulars / Narration") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                // Self-Learning Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Learn & Remember Rule",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Auto-map '$patternDisplay' → this ledger in future uploads",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = learnMapping,
                        onCheckedChange = { learnMapping = it },
                        modifier = Modifier.testTag("dp_edit_learn_switch")
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = targetLedgerName.trim()
                    val parsed = amountText.trim().replace(",", "").toDoubleOrNull()
                    val cents = parsed?.let { (it * 100.0).roundToLong() } ?: 0L
                    when {
                        cleanName.length < 2 -> validationError = "Enter a valid ledger name."
                        cents <= 0L -> validationError = "Enter an amount greater than ₹0."
                        else -> onSave(
                            direction,
                            paymentMode,
                            voucherType,
                            cleanName,
                            matchedExisting?.groupEnum() ?: targetLedgerGroup,
                            cents,
                            txDate.trim().ifBlank { HrmsFormatters.todayDateKey() },
                            utrRef.trim(),
                            bankDesc.trim(),
                            selectedInvoice,
                            markInvoicePaid,
                            learnMapping
                        )
                    }
                },
                modifier = Modifier.testTag("dp_edit_save_button")
            ) {
                Text("Save Mapping")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DigitalPaymentPasteTextDialog(
    onDismiss: () -> Unit,
    onAnalyze: (String) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste UPI SMS or Statement Text") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste UPI credit/debit SMS alerts or bank statement rows. AI searches your invoices, ledgers, and learned rules to suggest mappings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        error = null
                    },
                    label = { Text("Bank SMS / Statement rows") },
                    placeholder = {
                        Text(
                            "Rs.15,000 credited via UPI/CR/431299001122/SHARMA TRADERS (sharma@okicici)\nRs.1,850 debited via UPI/DR/431299004455/BESCOM ELECTRICITY"
                        )
                    },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                        .testTag("dp_paste_text_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (rawText.trim().length < 6) {
                        error = "Please paste at least one UPI or bank transaction line."
                    } else {
                        onAnalyze(rawText)
                    }
                },
                modifier = Modifier.testTag("dp_paste_analyze_button")
            ) {
                Text("Analyze & Suggest")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
