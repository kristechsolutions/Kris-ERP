package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ExtractedGstCertificate
import com.example.data.BalanceSide
import com.example.data.LedgerGroupType
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.GstImportState
import kotlin.math.roundToLong

@Composable
fun GstCertificateImportDialog(
    state: GstImportState,
    onSelectFile: (uri: Uri, targetGroup: LedgerGroupType, autoSave: Boolean) -> Unit,
    onSaveReviewed: (
        extracted: ExtractedGstCertificate,
        previewBitmap: Bitmap?,
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedPartyGroup by remember { mutableStateOf(LedgerGroupType.SUNDRY_DEBTORS) }
    var autoSaveImmediately by remember { mutableStateOf(true) }

    // Zero-permission Photo Picker for GST certificate photos / screenshots
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSelectFile(uri, selectedPartyGroup, autoSaveImmediately)
        }
    }

    // Zero-permission SAF Document Picker for Form GST REG-06 PDFs or image files
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSelectFile(uri, selectedPartyGroup, autoSaveImmediately)
        }
    }

    val partyGroups = remember {
        listOf(
            LedgerGroupType.SUNDRY_DEBTORS to "Customer (Debtor)",
            LedgerGroupType.SUNDRY_CREDITORS to "Supplier (Creditor)"
        )
    }

    AlertDialog(
        onDismissRequest = {
            if (state !is GstImportState.Analyzing) {
                onDismiss()
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("GST Certificate Auto-Ledger")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state) {
                    is GstImportState.Idle -> {
                        Text(
                            text = "Upload an Indian GST Registration Certificate (Form GST REG-06 PDF or Photo). Gemini AI will fetch GSTIN, Trade/Legal Name, State, Entity Type, and Address to auto-create the party ledger.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Party Account Type",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            partyGroups.forEach { (grp, label) ->
                                FilterChip(
                                    selected = selectedPartyGroup == grp,
                                    onClick = { selectedPartyGroup = grp },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Create Ledger Immediately",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Saves directly after fetching GST details",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoSaveImmediately,
                                    onCheckedChange = { autoSaveImmediately = it },
                                    modifier = Modifier.testTag("gst_auto_save_switch")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gst_pick_pdf_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Upload GST PDF or File")
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gst_pick_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Upload GST Certificate Photo")
                        }
                    }

                    is GstImportState.Analyzing -> {
                        state.previewBitmap?.let { bmp ->
                            CertificateThumbnail(bmp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                            Column {
                                Text(
                                    text = state.statusMessage,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Reading Form GST REG-06 fields…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is GstImportState.AutoCreated -> {
                        state.previewBitmap?.let { bmp ->
                            CertificateThumbnail(bmp)
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "Party Ledger Auto-Created!",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "${state.createdLedgerName} (${state.groupType.label})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        ExtractedDetailsSummary(state.extracted)
                    }

                    is GstImportState.NeedsReview -> {
                        GstReviewFormContent(
                            state = state,
                            partyGroups = partyGroups,
                            onSave = onSaveReviewed
                        )
                    }

                    is GstImportState.Error -> {
                        state.previewBitmap?.let { bmp ->
                            CertificateThumbnail(bmp)
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        Button(
                            onClick = onReset,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Try Another GST Certificate")
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                is GstImportState.AutoCreated -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("gst_done_button")
                    ) {
                        Text("Done")
                    }
                }
                else -> Unit
            }
        },
        dismissButton = {
            when (state) {
                is GstImportState.Analyzing -> Unit
                is GstImportState.AutoCreated -> {
                    TextButton(onClick = onReset) { Text("Upload Another") }
                }
                else -> {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    )
}

@Composable
private fun CertificateThumbnail(bitmap: Bitmap) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        Image(
            bitmap = imageBitmap,
            contentDescription = "Uploaded GST Certificate preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
        )
    }
}

@Composable
private fun ExtractedDetailsSummary(extracted: ExtractedGstCertificate) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fetched GST Details",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (extracted.gstin.isNotBlank()) {
                    StatusBadge(label = extracted.gstin, tone = BadgeTone.INFO)
                }
            }
            if (extracted.tradeName.isNotBlank()) {
                DetailLine("Trade Name", extracted.tradeName)
            }
            if (extracted.legalName.isNotBlank()) {
                DetailLine("Legal Name", extracted.legalName)
            }
            if (extracted.registrationType.isNotBlank() || extracted.constitutionOfBusiness.isNotBlank()) {
                val meta = listOf(extracted.registrationType, extracted.constitutionOfBusiness)
                    .filter { it.isNotBlank() }.joinToString(" • ")
                DetailLine("Registration", meta)
            }
            if (extracted.stateName.isNotBlank() || extracted.stateCode.isNotBlank()) {
                val st = buildString {
                    append(extracted.stateName.ifBlank { "State Code" })
                    if (extracted.stateCode.isNotBlank()) append(" (${extracted.stateCode})")
                }
                DetailLine("State", st)
            }
            if (extracted.registrationDate.isNotBlank()) {
                DetailLine("Valid From", extracted.registrationDate)
            }
            if (extracted.principalAddress.isNotBlank()) {
                DetailLine("Address", extracted.principalAddress)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (label == "GSTIN") MonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GstReviewFormContent(
    state: GstImportState.NeedsReview,
    partyGroups: List<Pair<LedgerGroupType, String>>,
    onSave: (
        extracted: ExtractedGstCertificate,
        previewBitmap: Bitmap?,
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) -> Unit
) {
    var name by remember(state.extracted) { mutableStateOf(state.extracted.preferredLedgerName()) }
    var gstin by remember(state.extracted) { mutableStateOf(state.extracted.gstin) }
    var group by remember(state.suggestedGroup) { mutableStateOf(state.suggestedGroup) }
    var openingText by remember { mutableStateOf("0") }
    var side by remember(state.suggestedGroup) { mutableStateOf(state.suggestedGroup.defaultSide) }
    var phone by remember(state.extracted) { mutableStateOf(state.extracted.contactPhone) }
    var notes by remember(state.extracted) { mutableStateOf(state.extracted.formattedLedgerNotes()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    state.previewBitmap?.let { bmp ->
        CertificateThumbnail(bmp)
    }

    if (state.duplicateLedgerName != null) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "GSTIN already exists on '${state.duplicateLedgerName}'. Review before creating another ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }

    OutlinedTextField(
        value = name,
        onValueChange = { name = it; errorText = null },
        label = { Text("Party Ledger Name *") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = gstin,
        onValueChange = { gstin = it.uppercase(); errorText = null },
        label = { Text("GSTIN") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        partyGroups.forEach { (grp, label) ->
            FilterChip(
                selected = group == grp,
                onClick = { group = grp; side = grp.defaultSide },
                label = { Text(label) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = openingText,
            onValueChange = { openingText = it; errorText = null },
            label = { Text("Opening (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
    OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Fetched Registration & Address") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
    errorText?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    Button(
        onClick = {
            val cleanName = name.trim()
            val opening = openingText.trim().ifBlank { "0" }.toDoubleOrNull()
            when {
                cleanName.length !in 2..100 -> errorText = "Party name must be 2 to 100 characters."
                opening == null || opening < 0.0 -> errorText = "Enter a valid non-negative opening balance in ₹."
                else -> onSave(
                    state.extracted,
                    state.previewBitmap,
                    cleanName,
                    group,
                    gstin.trim().uppercase(),
                    (opening * 100.0).roundToLong(),
                    side,
                    phone.trim(),
                    notes.trim()
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("gst_save_reviewed_button")
    ) {
        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Create Party Ledger")
    }
}
