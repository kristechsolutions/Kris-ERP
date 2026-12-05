package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BusinessSettings
import com.example.data.GstTaxEngine
import com.example.export.ErpExportManager
import com.example.ui.theme.PeopleDeskThemeTokens

@Composable
fun BusinessSettingsScreen(
    settings: BusinessSettings,
    onSave: (BusinessSettings) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }

    var legalName by remember(settings.companyLegalName) { mutableStateOf(settings.companyLegalName) }
    var tradeName by remember(settings.tradeName) { mutableStateOf(settings.tradeName) }
    var gstin by remember(settings.gstin) { mutableStateOf(settings.gstin) }
    var stateCode by remember(settings.stateCode) { mutableStateOf(settings.resolvedStateCode()) }
    var stateName by remember(settings.stateName) { mutableStateOf(settings.resolvedStateName()) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var email by remember(settings.email) { mutableStateOf(settings.email) }
    var bankName by remember(settings.bankName) { mutableStateOf(settings.bankName) }
    var bankAccountNo by remember(settings.bankAccountNo) { mutableStateOf(settings.bankAccountNo) }
    var bankIfsc by remember(settings.bankIfsc) { mutableStateOf(settings.bankIfsc) }
    var upiId by remember(settings.upiId) { mutableStateOf(settings.upiId) }
    var financialYear by remember(settings.financialYear) { mutableStateOf(settings.financialYear) }
    var invoicePrefix by remember(settings.invoicePrefix) { mutableStateOf(settings.invoicePrefix) }
    var purchasePrefix by remember(settings.purchasePrefix) { mutableStateOf(settings.purchasePrefix) }
    var creditNotePrefix by remember(settings.creditNotePrefix) { mutableStateOf(settings.creditNotePrefix) }
    var debitNotePrefix by remember(settings.debitNotePrefix) { mutableStateOf(settings.debitNotePrefix) }
    var defaultGstPercent by remember(settings.defaultGstPercent) { mutableStateOf(settings.defaultGstPercent.toString()) }
    var terms by remember(settings.termsAndConditions) { mutableStateOf(settings.termsAndConditions) }
    var autoPostToLedger by remember(settings.autoPostToLedger) { mutableStateOf(settings.autoPostToLedger) }
    var autoAdjustStock by remember(settings.autoAdjustStock) { mutableStateOf(settings.autoAdjustStock) }

    LaunchedEffect(gstin) {
        val detected = GstTaxEngine.extractStateCode(gstin)
        if (detected.isNotBlank()) {
            stateCode = detected
            stateName = GstTaxEngine.stateNameForCode(detected)
        }
    }

    val upiPreviewBitmap = remember(upiId, tradeName, legalName) {
        if (upiId.trim().contains("@")) {
            ErpExportManager.generateUpiQrBitmap(
                upiId = upiId.trim(),
                payeeName = tradeName.ifBlank { legalName },
                sizePx = 220
            )
        } else null
    }

    val semantic = PeopleDeskThemeTokens.semantic

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Business & GST Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Powers CGST/SGST vs IGST engine, PDF invoices, UPI QR & auto-posting",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Company & GST Profile
            item {
                SettingsSectionCard(
                    title = "Company & GST Registration",
                    icon = Icons.Default.Business
                ) {
                    OutlinedTextField(
                        value = legalName,
                        onValueChange = { legalName = it },
                        label = { Text("Legal Company Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_legal_name_input")
                    )
                    OutlinedTextField(
                        value = tradeName,
                        onValueChange = { tradeName = it },
                        label = { Text("Trade / Brand Name (Printed on PDFs)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase().take(15) },
                        label = { Text("Company GSTIN (15 characters)") },
                        supportingText = {
                            if (stateCode.isNotBlank() && stateName.isNotBlank()) {
                                Text(
                                    text = "Auto-detected Place of Supply: $stateName (Code $stateCode)",
                                    color = semantic.positive
                                )
                            } else {
                                Text("Used to auto-split intra-state CGST+SGST vs inter-state IGST")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_gstin_input")
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Registered Business Address") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Bank & UPI QR Settings
            item {
                SettingsSectionCard(
                    title = "Bank & UPI QR Payment Details",
                    icon = Icons.Default.AccountBalance
                ) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = bankAccountNo,
                            onValueChange = { bankAccountNo = it },
                            label = { Text("Account Number") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = bankIfsc,
                            onValueChange = { bankIfsc = it.uppercase().take(15) },
                            label = { Text("IFSC Code") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it.trim() },
                        label = { Text("Business UPI ID (e.g. myshop@hdfcbank)") },
                        leadingIcon = { Icon(Icons.Default.QrCode2, contentDescription = null) },
                        supportingText = { Text("Automatically prints a scannable Pay-by-UPI QR on every GST Invoice PDF") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_upi_input")
                    )

                    if (upiPreviewBitmap != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                bitmap = upiPreviewBitmap.asImageBitmap(),
                                contentDescription = "Live Business UPI QR Code Preview",
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Invoice UPI QR Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.positive
                                )
                                Text(
                                    text = "Customers can scan this QR directly on your shared PDF invoices to pay the exact balance due.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 3. Numbering, Financial Year & Tax Defaults
            item {
                SettingsSectionCard(
                    title = "Financial Year, Prefixes & Defaults",
                    icon = Icons.Default.ReceiptLong
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = financialYear,
                            onValueChange = { financialYear = it },
                            label = { Text("Financial Year") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = defaultGstPercent,
                            onValueChange = { defaultGstPercent = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Default GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = invoicePrefix,
                            onValueChange = { invoicePrefix = it.uppercase().take(12) },
                            label = { Text("Invoice Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = purchasePrefix,
                            onValueChange = { purchasePrefix = it.uppercase().take(12) },
                            label = { Text("Purchase Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = creditNotePrefix,
                            onValueChange = { creditNotePrefix = it.uppercase().take(12) },
                            label = { Text("Credit Note Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = debitNotePrefix,
                            onValueChange = { debitNotePrefix = it.uppercase().take(12) },
                            label = { Text("Debit Note Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = terms,
                        onValueChange = { terms = it.take(400) },
                        label = { Text("Invoice Terms & Conditions") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. Cross-Module ERP Automation
            item {
                SettingsSectionCard(
                    title = "Cross-Module Accounting & Stock Automation",
                    icon = Icons.Default.AutoAwesome
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Auto-Post Double-Entry Vouchers",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Automatically posts Sales, Purchase, Receipt, Payment & Return vouchers to ledgers whenever invoices or bills are saved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoPostToLedger,
                            onCheckedChange = { autoPostToLedger = it },
                            modifier = Modifier.testTag("settings_autopost_switch")
                        )
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Auto-Sync Inventory Stock",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Automatically increases stock on Purchase Bills and deducts matched SKU/item stock when issuing Invoices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoAdjustStock,
                            onCheckedChange = { autoAdjustStock = it },
                            modifier = Modifier.testTag("settings_autostock_switch")
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSave(
                            settings.copy(
                                companyLegalName = legalName.trim().ifBlank { "My Business Enterprise" },
                                tradeName = tradeName.trim(),
                                gstin = gstin.trim().uppercase(),
                                stateCode = stateCode.trim(),
                                stateName = stateName.trim(),
                                address = address.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                bankName = bankName.trim(),
                                bankAccountNo = bankAccountNo.trim(),
                                bankIfsc = bankIfsc.trim().uppercase(),
                                upiId = upiId.trim(),
                                financialYear = financialYear.trim().ifBlank { "FY 2026-27" },
                                invoicePrefix = invoicePrefix.trim().ifBlank { "INV" },
                                purchasePrefix = purchasePrefix.trim().ifBlank { "PUR" },
                                creditNotePrefix = creditNotePrefix.trim().ifBlank { "CN" },
                                debitNotePrefix = debitNotePrefix.trim().ifBlank { "DN" },
                                defaultGstPercent = defaultGstPercent.toIntOrNull()?.coerceIn(0, 50) ?: 18,
                                termsAndConditions = terms.trim(),
                                autoPostToLedger = autoPostToLedger,
                                autoAdjustStock = autoAdjustStock
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Save Business & GST Settings")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}
