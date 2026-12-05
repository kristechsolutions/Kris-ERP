package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BalanceSide
import com.example.data.Godown
import com.example.data.HrmsFormatters
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.StockGroup
import com.example.data.StockUnit
import com.example.data.VoucherType
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun StockGroupFormDialog(
    initial: StockGroup?,
    onDismiss: () -> Unit,
    onSave: (name: String, parentGroup: String, hsnPrefix: String, defaultGstPercent: Int, notes: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var parentGroup by remember { mutableStateOf(initial?.parentGroup?.ifBlank { "Primary" } ?: "Primary") }
    var hsnPrefix by remember { mutableStateOf(initial?.hsnPrefix ?: "") }
    var gstText by remember { mutableStateOf((initial?.defaultGstPercent ?: 18).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val gstSlabs = remember { listOf(0, 5, 12, 18, 28) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Stock Group" else "Edit Stock Group") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Group Name *") },
                    placeholder = { Text("e.g. Electronics, Raw Materials") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_group_name_input")
                )
                OutlinedTextField(
                    value = parentGroup,
                    onValueChange = { parentGroup = it; errorText = null },
                    label = { Text("Under Parent Group") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hsnPrefix,
                        onValueChange = { hsnPrefix = it; errorText = null },
                        label = { Text("HSN / SAC") },
                        placeholder = { Text("8471") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it; errorText = null },
                        label = { Text("GST %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(gstSlabs) { slab ->
                        FilterChip(
                            selected = gstText.trim().toIntOrNull() == slab,
                            onClick = { gstText = slab.toString(); errorText = null },
                            label = { Text("$slab% GST") }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it; errorText = null },
                    label = { Text("Notes") },
                    minLines = 2,
                    maxLines = 3,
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
                    val cleanName = name.trim()
                    val gst = gstText.trim().toIntOrNull()
                    when {
                        cleanName.length !in 2..80 -> errorText = "Group name must be 2 to 80 characters."
                        gst == null || gst !in 0..50 -> errorText = "GST % must be between 0 and 50."
                        else -> onSave(cleanName, parentGroup.trim().ifBlank { "Primary" }, hsnPrefix.trim(), gst, notes.trim())
                    }
                },
                modifier = Modifier.testTag("stock_group_save_button")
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
fun StockUnitFormDialog(
    initial: StockUnit?,
    onDismiss: () -> Unit,
    onSave: (symbol: String, formalName: String, uqcCode: String, decimalPlaces: Int) -> Unit
) {
    var symbol by remember { mutableStateOf(initial?.symbol ?: "") }
    var formalName by remember { mutableStateOf(initial?.formalName ?: "") }
    var uqcCode by remember { mutableStateOf(initial?.uqcCode ?: "") }
    var decimals by remember { mutableStateOf(initial?.decimalPlaces ?: 0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val presets = remember {
        listOf(
            Triple("PCS", "Pieces", "PCS-PIECES"),
            Triple("NOS", "Numbers", "NOS-NUMBERS"),
            Triple("KG", "Kilograms", "KGS-KILOGRAMS"),
            Triple("BOX", "Boxes", "BOX-BOX"),
            Triple("LTR", "Litres", "LTR-LITRES"),
            Triple("MTR", "Metres", "MTR-METERS")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Unit of Measure" else "Edit Unit of Measure") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    Text(
                        text = "Quick GST UQC Presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { (sym, formal, uqc) ->
                            FilterChip(
                                selected = symbol.equals(sym, ignoreCase = true),
                                onClick = {
                                    symbol = sym
                                    formalName = formal
                                    uqcCode = uqc
                                    decimals = if (sym == "KG" || sym == "LTR" || sym == "MTR") 2 else 0
                                    errorText = null
                                },
                                label = { Text(sym) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it; errorText = null },
                    label = { Text("Unit Symbol *") },
                    placeholder = { Text("e.g. PCS, KG, BOX") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_unit_symbol_input")
                )
                OutlinedTextField(
                    value = formalName,
                    onValueChange = { formalName = it; errorText = null },
                    label = { Text("Formal Name *") },
                    placeholder = { Text("e.g. Pieces, Kilograms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = uqcCode,
                    onValueChange = { uqcCode = it; errorText = null },
                    label = { Text("GST UQC Code") },
                    placeholder = { Text("e.g. PCS-PIECES") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Decimal Places",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..3).forEach { d ->
                        FilterChip(
                            selected = decimals == d,
                            onClick = { decimals = d },
                            label = { Text(d.toString()) }
                        )
                    }
                }
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanSymbol = symbol.trim().uppercase()
                    val cleanFormal = formalName.trim()
                    when {
                        cleanSymbol.length !in 1..16 -> errorText = "Symbol must be 1 to 16 characters."
                        cleanFormal.length !in 2..60 -> errorText = "Formal name must be 2 to 60 characters."
                        else -> onSave(cleanSymbol, cleanFormal, uqcCode.trim().uppercase(), decimals)
                    }
                },
                modifier = Modifier.testTag("stock_unit_save_button")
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
fun GodownFormDialog(
    initial: Godown?,
    onDismiss: () -> Unit,
    onSave: (code: String, name: String, location: String, managerName: String, capacityUnits: Int, notes: String) -> Unit
) {
    var code by remember { mutableStateOf(initial?.code ?: "GDW-01") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var managerName by remember { mutableStateOf(initial?.managerName ?: "") }
    var capacityText by remember { mutableStateOf((initial?.capacityUnits ?: 1000).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Godown / Warehouse" else "Edit Godown") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; errorText = null },
                        label = { Text("Code *") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it; errorText = null },
                        label = { Text("Capacity") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.1f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Godown / Warehouse Name *") },
                    placeholder = { Text("e.g. Mumbai Main Warehouse") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("godown_name_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it; errorText = null },
                    label = { Text("Address / Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = managerName,
                    onValueChange = { managerName = it; errorText = null },
                    label = { Text("Warehouse In-Charge") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it; errorText = null },
                    label = { Text("Notes") },
                    minLines = 2,
                    maxLines = 3,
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
                    val cleanCode = code.trim().uppercase()
                    val cleanName = name.trim()
                    val capacity = capacityText.trim().toIntOrNull()
                    when {
                        cleanCode.length !in 2..24 -> errorText = "Code must be 2 to 24 characters."
                        cleanName.length !in 2..80 -> errorText = "Godown name must be 2 to 80 characters."
                        capacity == null || capacity < 0 -> errorText = "Enter a valid non-negative capacity."
                        else -> onSave(cleanCode, cleanName, location.trim(), managerName.trim(), capacity, notes.trim())
                    }
                },
                modifier = Modifier.testTag("godown_save_button")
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
fun LedgerFormDialog(
    initial: LedgerAccount?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var selectedGroup by remember { mutableStateOf(initial?.groupEnum() ?: LedgerGroupType.SUNDRY_DEBTORS) }
    var gstin by remember { mutableStateOf(initial?.gstin ?: "") }
    var openingText by remember {
        mutableStateOf(
            if (initial != null) String.format(Locale.US, "%.2f", initial.openingBalanceCents / 100.0) else "0"
        )
    }
    var balanceSide by remember { mutableStateOf(initial?.openingSideEnum() ?: selectedGroup.defaultSide) }
    var contactPhone by remember { mutableStateOf(initial?.contactPhone ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Ledger Master" else "Edit Ledger Master") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Ledger Name *") },
                    placeholder = { Text("e.g. HDFC Bank A/c, Reliance Traders") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ledger_name_input")
                )
                Text(
                    text = "Under Account Group",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LedgerGroupType.entries) { grp ->
                        FilterChip(
                            selected = selectedGroup == grp,
                            onClick = {
                                selectedGroup = grp
                                if (initial == null) {
                                    balanceSide = grp.defaultSide
                                }
                            },
                            label = { Text(grp.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { openingText = it; errorText = null },
                        label = { Text("Opening Bal (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it; errorText = null },
                        label = { Text("GSTIN (Optional)") },
                        placeholder = { Text("29ABCDE1234F1Z5") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceSide.entries.forEach { side ->
                        FilterChip(
                            selected = balanceSide == side,
                            onClick = { balanceSide = side },
                            label = { Text(side.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it; errorText = null },
                    label = { Text("Phone / Contact") },
                    placeholder = { Text("+91 98765 43210") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it; errorText = null },
                    label = { Text("Notes / Bank Details") },
                    minLines = 2,
                    maxLines = 3,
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
                    val cleanName = name.trim()
                    val opening = openingText.trim().ifBlank { "0" }.toDoubleOrNull()
                    when {
                        cleanName.length !in 2..100 -> errorText = "Ledger name must be 2 to 100 characters."
                        opening == null || opening < 0.0 -> errorText = "Enter a valid non-negative opening balance in ₹."
                        else -> onSave(
                            cleanName,
                            selectedGroup,
                            gstin.trim().uppercase(),
                            (opening * 100.0).roundToLong(),
                            balanceSide,
                            contactPhone.trim(),
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("ledger_save_button")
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
fun VoucherFormDialog(
    ledgers: List<LedgerAccount>,
    preselectedLedger: LedgerAccount?,
    onDismiss: () -> Unit,
    onPost: (
        voucherNumber: String,
        voucherType: VoucherType,
        voucherDate: String,
        linkedLedger: LedgerAccount?,
        manualLedgerName: String,
        entrySide: BalanceSide,
        amountCents: Long,
        referenceNo: String,
        narration: String,
        contraLedger: LedgerAccount?
    ) -> Unit
) {
    var voucherType by remember { mutableStateOf(VoucherType.RECEIPT) }
    var voucherNumber by remember {
        val suffix = (System.currentTimeMillis() % 10000L).toString().padStart(4, '0')
        mutableStateOf("${VoucherType.RECEIPT.prefix}-$suffix")
    }
    var voucherDate by remember { mutableStateOf(HrmsFormatters.todayDateKey()) }
    var selectedLedger by remember { mutableStateOf(preselectedLedger ?: ledgers.firstOrNull()) }
    var selectedContraLedger by remember { mutableStateOf<LedgerAccount?>(null) }
    var manualLedgerName by remember { mutableStateOf(preselectedLedger?.name ?: "") }
    var entrySide by remember { mutableStateOf(VoucherType.RECEIPT.defaultSide) }
    var amountText by remember { mutableStateOf("") }
    var referenceNo by remember { mutableStateOf("") }
    var narration by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Accounting Voucher") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Voucher Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VoucherType.entries) { vt ->
                        FilterChip(
                            selected = voucherType == vt,
                            onClick = {
                                voucherType = vt
                                entrySide = vt.defaultSide
                                val suffix = voucherNumber.substringAfterLast("-", "1001")
                                voucherNumber = "${vt.prefix}-$suffix"
                            },
                            label = { Text(vt.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = voucherNumber,
                        onValueChange = { voucherNumber = it; errorText = null },
                        label = { Text("Voucher # *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = voucherDate,
                        onValueChange = { voucherDate = it; errorText = null },
                        label = { Text("Date *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (ledgers.isNotEmpty()) {
                    Text(
                        text = "Select Ledger Account (auto-updates balance)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ledgers, key = { it.id }) { ledger ->
                            FilterChip(
                                selected = selectedLedger?.id == ledger.id,
                                onClick = {
                                    selectedLedger = ledger
                                    manualLedgerName = ledger.name
                                    errorText = null
                                },
                                label = { Text(ledger.name) }
                            )
                        }
                    }
                    val contraCandidates = ledgers.filter { it.id != selectedLedger?.id }
                    if (contraCandidates.isNotEmpty()) {
                        Text(
                            text = "Contra Account (Optional Double-Entry — auto-posts opposite ${if (entrySide == BalanceSide.DR) "Cr" else "Dr"})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedContraLedger == null,
                                    onClick = { selectedContraLedger = null },
                                    label = { Text("Single-Leg") }
                                )
                            }
                            items(contraCandidates, key = { "contra_${it.id}" }) { ledger ->
                                FilterChip(
                                    selected = selectedContraLedger?.id == ledger.id,
                                    onClick = { selectedContraLedger = ledger },
                                    label = { Text(ledger.name) }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = manualLedgerName,
                        onValueChange = { manualLedgerName = it; errorText = null },
                        label = { Text("Account / Party Name *") },
                        placeholder = { Text("Create a Ledger Master to auto-track balance") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorText = null },
                        label = { Text("Amount (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("voucher_amount_input")
                    )
                    OutlinedTextField(
                        value = referenceNo,
                        onValueChange = { referenceNo = it; errorText = null },
                        label = { Text("Ref / UTR #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceSide.entries.forEach { side ->
                        FilterChip(
                            selected = entrySide == side,
                            onClick = { entrySide = side },
                            label = { Text(side.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it; errorText = null },
                    label = { Text("Narration") },
                    placeholder = { Text("Being amount received/paid towards…") },
                    minLines = 2,
                    maxLines = 3,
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
                    val cleanNo = voucherNumber.trim().uppercase()
                    val cleanDate = voucherDate.trim()
                    val cleanName = (selectedLedger?.name ?: manualLedgerName).trim()
                    val amount = amountText.trim().toDoubleOrNull()
                    when {
                        cleanNo.length !in 2..32 -> errorText = "Voucher # must be 2 to 32 characters."
                        cleanDate.length !in 8..20 -> errorText = "Use YYYY-MM-DD date format."
                        cleanName.length !in 2..100 -> errorText = "Select a ledger or enter an account name."
                        amount == null || amount <= 0.0 -> errorText = "Enter an amount greater than ₹0."
                        else -> onPost(
                            cleanNo,
                            voucherType,
                            cleanDate,
                            selectedLedger,
                            cleanName,
                            entrySide,
                            (amount * 100.0).roundToLong(),
                            referenceNo.trim(),
                            narration.trim(),
                            selectedContraLedger
                        )
                    }
                },
                modifier = Modifier.testTag("voucher_save_button")
            ) {
                Text("Post")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
