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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.CashBookSide
import com.example.data.HrmsFormatters
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.ui.viewmodel.CashBookDraftEntry
import com.example.ui.viewmodel.CashBookViewModel
import kotlin.math.roundToLong

@Composable
fun CashBookEntryEditDialog(
    initial: CashBookDraftEntry?,
    existingLedgers: List<LedgerAccount>,
    onDismiss: () -> Unit,
    onSave: (
        side: CashBookSide,
        entryDate: String,
        ledgerName: String,
        suggestedLedgerGroup: LedgerGroupType,
        amountCents: Long,
        referenceNo: String,
        narration: String
    ) -> Unit
) {
    var side by remember(initial?.id) { mutableStateOf(initial?.side ?: CashBookSide.RECEIPT) }
    var ledgerName by remember(initial?.id) { mutableStateOf(initial?.ledgerName.orEmpty()) }
    var ledgerGroup by remember(initial?.id) {
        mutableStateOf(
            initial?.suggestedLedgerGroup ?: LedgerGroupType.SUNDRY_DEBTORS
        )
    }
    var amountText by remember(initial?.id) {
        mutableStateOf(
            initial?.let {
                val rupees = it.amountCents / 100.0
                if (it.amountCents % 100L == 0L) (it.amountCents / 100L).toString()
                else String.format(java.util.Locale.US, "%.2f", rupees)
            }.orEmpty()
        )
    }
    var entryDate by remember(initial?.id) {
        mutableStateOf(initial?.entryDate?.ifBlank { HrmsFormatters.todayDateKey() } ?: HrmsFormatters.todayDateKey())
    }
    var referenceNo by remember(initial?.id) { mutableStateOf(initial?.referenceNo.orEmpty()) }
    var narration by remember(initial?.id) { mutableStateOf(initial?.narration.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val matchedExisting = remember(ledgerName, existingLedgers) {
        val key = CashBookViewModel.normalizeLedgerKey(ledgerName)
        existingLedgers.firstOrNull { CashBookViewModel.normalizeLedgerKey(it.name) == key }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Add Cash Book Entry" else "Edit Cash Book Entry")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Cash Book Side",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = side == CashBookSide.RECEIPT,
                        onClick = {
                            side = CashBookSide.RECEIPT
                            if (initial == null && ledgerGroup == LedgerGroupType.INDIRECT_EXPENSES) {
                                ledgerGroup = LedgerGroupType.SUNDRY_DEBTORS
                            }
                        },
                        label = { Text("Left • Receipt") },
                        modifier = Modifier.weight(1f).testTag("cb_edit_side_receipt")
                    )
                    FilterChip(
                        selected = side == CashBookSide.PAYMENT,
                        onClick = {
                            side = CashBookSide.PAYMENT
                            if (initial == null && ledgerGroup == LedgerGroupType.SUNDRY_DEBTORS) {
                                ledgerGroup = LedgerGroupType.INDIRECT_EXPENSES
                            }
                        },
                        label = { Text("Right • Payment") },
                        modifier = Modifier.weight(1f).testTag("cb_edit_side_payment")
                    )
                }

                OutlinedTextField(
                    value = ledgerName,
                    onValueChange = {
                        ledgerName = it
                        validationError = null
                    },
                    label = { Text("Ledger / Party Name *") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            if (matchedExisting != null) {
                                "Matches existing ledger (${matchedExisting.groupEnum().label})"
                            } else {
                                "Will auto-create this ledger under ${ledgerGroup.label} when booked"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("cb_edit_ledger_name")
                )

                if (existingLedgers.isNotEmpty()) {
                    Text(
                        text = "Or pick an existing ledger",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(existingLedgers.take(16), key = { it.id }) { existing ->
                            val isSelected = CashBookViewModel.normalizeLedgerKey(existing.name) ==
                                CashBookViewModel.normalizeLedgerKey(ledgerName)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    ledgerName = existing.name
                                    ledgerGroup = existing.groupEnum()
                                },
                                label = { Text(existing.name) }
                            )
                        }
                    }
                }

                if (matchedExisting == null) {
                    Text(
                        text = "Ledger Group (for Auto-Create)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LedgerGroupType.entries) { grp ->
                            FilterChip(
                                selected = ledgerGroup == grp,
                                onClick = { ledgerGroup = grp },
                                label = { Text(grp.label) }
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
                        modifier = Modifier.weight(1f).testTag("cb_edit_amount")
                    )
                    OutlinedTextField(
                        value = entryDate,
                        onValueChange = { entryDate = it },
                        label = { Text("Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("cb_edit_date")
                    )
                }

                OutlinedTextField(
                    value = referenceNo,
                    onValueChange = { referenceNo = it },
                    label = { Text("Voucher / Folio / Ref No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text("Narration / Particulars") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("cb_edit_narration")
                )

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
                    val cleanName = ledgerName.trim()
                    val parsedRupees = amountText.trim().replace(",", "").toDoubleOrNull()
                    val cents = parsedRupees?.let { (it * 100.0).roundToLong() } ?: 0L
                    when {
                        cleanName.length < 2 -> validationError = "Enter a valid ledger name (at least 2 characters)."
                        cents <= 0L -> validationError = "Enter an amount greater than ₹0."
                        else -> {
                            onSave(
                                side,
                                entryDate.trim().ifBlank { HrmsFormatters.todayDateKey() },
                                cleanName,
                                matchedExisting?.groupEnum() ?: ledgerGroup,
                                cents,
                                referenceNo.trim(),
                                narration.trim()
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("cb_edit_save_button")
            ) {
                Text(if (initial == null) "Add to Review" else "Save Changes")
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
fun CashBookTextInputDialog(
    onDismiss: () -> Unit,
    onAnalyzeText: (String) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste Cash Book Entries") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste rows from your Cash Book register (Left / 'To' = Receipts, Right / 'By' = Payments). AI will classify every ledger and prepare the review list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        error = null
                    },
                    label = { Text("Cash Book text") },
                    placeholder = {
                        Text(
                            "Left (Receipts):\nTo Sharma Traders 15,000\nTo Cash Sales 8,500\n\nRight (Payments):\nBy Shop Rent 12,000\nBy Tea & Staff Welfare 450"
                        )
                    },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                        .testTag("cb_paste_text_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (rawText.trim().length < 4) {
                        error = "Please enter at least one receipt or payment line."
                    } else {
                        onAnalyzeText(rawText)
                    }
                },
                modifier = Modifier.testTag("cb_paste_analyze_button")
            ) {
                Text("Analyze with AI")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
