package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BarcodeCategory
import com.example.data.BarcodeFormatType
import com.example.data.BarcodeRecord
import com.example.data.BarcodeStatus
import com.example.data.InventoryItem
import com.example.ui.theme.MonoFontFamily
import com.example.util.BarcodeBitmapGenerator

@Composable
fun BarcodeFormDialog(
    initial: BarcodeRecord? = null,
    prefillCode: String = "",
    prefillFormat: BarcodeFormatType = BarcodeFormatType.CODE_128,
    inventoryItems: List<InventoryItem>,
    onDismiss: () -> Unit,
    onSave: (
        codeValue: String,
        format: BarcodeFormatType,
        label: String,
        linkedInventoryId: String,
        linkedSku: String,
        category: BarcodeCategory,
        batchOrBin: String,
        status: BarcodeStatus,
        notes: String
    ) -> Unit
) {
    var codeValue by remember { mutableStateOf(initial?.codeValue ?: prefillCode) }
    var format by remember { mutableStateOf(initial?.formatEnum() ?: prefillFormat) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var linkedInventoryId by remember { mutableStateOf(initial?.linkedInventoryId ?: "") }
    var linkedSku by remember { mutableStateOf(initial?.linkedSku ?: "") }
    var category by remember { mutableStateOf(initial?.categoryEnum() ?: BarcodeCategory.PRODUCT) }
    var batchOrBin by remember { mutableStateOf(initial?.batchOrBin ?: "") }
    val status = initial?.statusEnum() ?: BarcodeStatus.ACTIVE
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(codeValue, format) {
        if (BarcodeBitmapGenerator.validatePayload(codeValue, format) == null) {
            BarcodeBitmapGenerator.generateImageBitmap(codeValue, format)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Barcode" else "Edit Barcode") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (inventoryItems.isNotEmpty()) {
                    Text(
                        text = "Link to Inventory SKU (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = linkedInventoryId.isEmpty(),
                                onClick = { linkedInventoryId = ""; linkedSku = "" },
                                label = { Text("Custom") }
                            )
                        }
                        items(inventoryItems, key = { it.id }) { item ->
                            FilterChip(
                                selected = linkedInventoryId == item.id,
                                onClick = {
                                    linkedInventoryId = item.id
                                    linkedSku = item.sku
                                    if (codeValue.isBlank()) codeValue = item.sku
                                    if (label.isBlank()) label = item.name
                                    errorText = null
                                },
                                label = { Text(item.sku) }
                            )
                        }
                    }
                }

                Text(
                    text = "Symbology Format",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BarcodeFormatType.entries) { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt; errorText = null },
                            label = { Text(fmt.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = codeValue,
                    onValueChange = { codeValue = it; errorText = null },
                    label = { Text("Barcode Value / Payload") },
                    placeholder = {
                        Text(
                            when (format) {
                                BarcodeFormatType.EAN_13 -> "12 or 13 digits (e.g. 5901234123457)"
                                BarcodeFormatType.UPC_A -> "11 or 12 digits (e.g. 036000291452)"
                                else -> "e.g. SKU-1001 or https://..."
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("barcode_code_input")
                )

                if (previewBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Live barcode preview for $codeValue",
                                contentScale = ContentScale.Fit,
                                modifier = if (format.is2D) Modifier.size(120.dp) else Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = codeValue.trim(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = Color.Black
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it; errorText = null },
                    label = { Text("Label / Asset Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("barcode_label_input")
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BarcodeCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = batchOrBin,
                    onValueChange = { batchOrBin = it },
                    label = { Text("Batch / Warehouse Bin (optional)") },
                    placeholder = { Text("e.g. Aisle 3 • Rack B2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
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
                    val payloadErr = BarcodeBitmapGenerator.validatePayload(codeValue, format)
                    val cleanLabel = label.trim()
                    when {
                        payloadErr != null -> errorText = payloadErr
                        cleanLabel.length !in 2..100 -> errorText = "Label must be 2 to 100 characters."
                        else -> onSave(
                            codeValue.trim(),
                            format,
                            cleanLabel,
                            linkedInventoryId,
                            linkedSku,
                            category,
                            batchOrBin.trim(),
                            status,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("barcode_save_button")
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
fun BarcodeFullPreviewDialog(
    barcode: BarcodeRecord,
    onDismiss: () -> Unit
) {
    val fmt = barcode.formatEnum()
    val bitmap = remember(barcode.codeValue, fmt) {
        BarcodeBitmapGenerator.generateImageBitmap(
            content = barcode.codeValue,
            format = fmt,
            widthPx = if (fmt.is2D) 520 else 760,
            heightPx = if (fmt.is2D) 520 else 260
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(barcode.label) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Scannable ${fmt.label} for ${barcode.label}",
                                contentScale = ContentScale.Fit,
                                modifier = if (fmt.is2D) {
                                    Modifier.size(210.dp)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Unable to encode payload in ${fmt.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Red,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = barcode.codeValue,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.Black,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${fmt.label} • ${barcode.categoryEnum().label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.DarkGray
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (barcode.linkedSku.isNotBlank()) {
                        Text(
                            text = "SKU: ${barcode.linkedSku}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (barcode.batchOrBin.isNotBlank()) {
                        Text(
                            text = barcode.batchOrBin,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
