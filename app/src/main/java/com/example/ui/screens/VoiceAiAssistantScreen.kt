package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.ActionExecutionState
import com.example.ai.AssistantChatMessage
import com.example.ai.ParsedAiAction
import com.example.ai.VoiceActionType
import com.example.ai.VoiceNavTarget
import com.example.ai.VoiceSpeechManager
import com.example.ai.WorkspaceLiveContext
import com.example.data.LedgerAccount
import com.example.ui.components.BadgeTone
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.VoiceAiViewModel

private val QUICK_VOICE_PROMPTS = listOf(
    "Place order for Sharma Traders for 5 laptops worth 2,50,000 rupees",
    "Create invoice for Tata Retail for 40,000 rupees plus 18% GST",
    "Calculate 18% GST on 85,000 rupees",
    "Add 30 barcode scanners to inventory at 2,200 rupees each",
    "Create Sundry Debtor ledger for Mehta Sons with 50,000 debit",
    "Post receipt voucher of 25,000 rupees from HDFC Bank",
    "Give me a live summary of my business metrics",
    "Open barcode scanner"
)

@Composable
fun VoiceAiAssistantScreen(
    workspaceContext: WorkspaceLiveContext,
    existingLedgers: List<LedgerAccount>,
    voiceAiViewModel: VoiceAiViewModel,
    onNavigateTarget: (VoiceNavTarget) -> Unit
) {
    val context = LocalContext.current
    val messages by voiceAiViewModel.messages.collectAsStateWithLifecycle()
    val isThinking by voiceAiViewModel.isThinking.collectAsStateWithLifecycle()
    val autoExecute by voiceAiViewModel.autoExecute.collectAsStateWithLifecycle()
    val speakReplies by voiceAiViewModel.speakReplies.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var micPermissionDenied by remember { mutableStateOf(false) }

    // Keep latest context/ledgers accessible inside SpeechRecognizer callback
    val latestContext = remember { mutableStateOf(workspaceContext) }
    val latestLedgers = remember { mutableStateOf(existingLedgers) }
    latestContext.value = workspaceContext
    latestLedgers.value = existingLedgers

    val speechManager = remember(context) {
        VoiceSpeechManager(
            context = context,
            onFinalTranscript = { spoken ->
                voiceAiViewModel.submitCommand(
                    rawCommand = spoken,
                    workspaceContext = latestContext.value,
                    existingLedgers = latestLedgers.value
                )
            }
        )
    }

    val isListening by speechManager.isListening.collectAsStateWithLifecycle()
    val partialText by speechManager.partialText.collectAsStateWithLifecycle()
    val rmsLevel by speechManager.rmsLevel.collectAsStateWithLifecycle()
    val speechError by speechManager.speechError.collectAsStateWithLifecycle()

    DisposableEffect(speechManager) {
        onDispose {
            speechManager.release()
        }
    }

    LaunchedEffect(voiceAiViewModel, speechManager) {
        voiceAiViewModel.spokenEvents.collect { textToSpeak ->
            speechManager.speak(textToSpeak)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            speechManager.startListening()
        } else {
            micPermissionDenied = true
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isThinking) {
        val targetIndex = (messages.size + if (isThinking) 1 else 0 - 1).coerceAtLeast(0)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val pulseScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (rmsLevel * 0.24f) else 1f,
        label = "voice_orb_pulse"
    )

    val triggerMicToggle = {
        if (isListening) {
            speechManager.stopListening()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                micPermissionDenied = false
                speechManager.startListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val sendInput = {
        val query = inputText.trim()
        if (query.isNotEmpty() && !isThinking) {
            inputText = ""
            speechManager.clearError()
            voiceAiViewModel.submitCommand(
                rawCommand = query,
                workspaceContext = workspaceContext,
                existingLedgers = existingLedgers
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.voice_ai_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.voice_ai_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row {
                IconButton(
                    onClick = {
                        val next = !speakReplies
                        voiceAiViewModel.setSpeakReplies(next)
                        if (!next) speechManager.stopSpeaking()
                    },
                    modifier = Modifier.testTag("voice_toggle_tts_button")
                ) {
                    Icon(
                        imageVector = if (speakReplies) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = stringResource(R.string.cd_voice_toggle_tts),
                        tint = if (speakReplies) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        speechManager.stopSpeaking()
                        voiceAiViewModel.clearConversation()
                    },
                    modifier = Modifier.testTag("voice_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_voice_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Control Bar: Auto-Execute Toggle & Live Engine Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = autoExecute,
                onClick = { voiceAiViewModel.setAutoExecute(!autoExecute) },
                leadingIcon = {
                    Icon(
                        imageVector = if (autoExecute) Icons.Rounded.Check else Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        if (autoExecute) "Auto-Execute Orders & ERP" else "Review Before Saving"
                    )
                },
                modifier = Modifier.testTag("voice_auto_execute_toggle")
            )
            StatusBadge(
                label = when {
                    isListening -> "Listening…"
                    isThinking -> "AI Working…"
                    else -> "Gemini Ready"
                },
                tone = when {
                    isListening -> BadgeTone.DANGER
                    isThinking -> BadgeTone.WARNING
                    else -> BadgeTone.POSITIVE
                }
            )
        }

        if (micPermissionDenied) {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                InlineErrorBanner(
                    message = "Microphone permission denied. Grant mic access to speak commands, or type/tap a prompt below."
                )
            }
        } else if (speechError != null) {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                InlineErrorBanner(message = speechError!!)
            }
        }

        // Chat & Action Cards Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                AssistantMessageItem(
                    message = msg,
                    onReplaySpeech = { speechManager.speak(msg.text) },
                    onConfirmAction = {
                        voiceAiViewModel.confirmPendingAction(
                            messageId = msg.id,
                            operatorName = workspaceContext.operatorName,
                            existingLedgers = existingLedgers
                        )
                    },
                    onDismissAction = { voiceAiViewModel.dismissPendingAction(msg.id) },
                    onOpenModule = onNavigateTarget
                )
            }

            if (isThinking) {
                item(key = "thinking_indicator") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Understanding command & executing ERP workflow…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Live listening waveform banner
        if (isListening) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = partialText.ifBlank { "Listening… Speak your order, invoice, calculation, or ERP request" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Starter Prompts Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(QUICK_VOICE_PROMPTS) { prompt ->
                SuggestionChip(
                    onClick = {
                        if (!isThinking) {
                            voiceAiViewModel.submitCommand(
                                rawCommand = prompt,
                                workspaceContext = workspaceContext,
                                existingLedgers = existingLedgers
                            )
                        }
                    },
                    label = {
                        Text(
                            text = prompt,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Bottom Voice Orb + Text Input Dock
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pulsing Mic Button
                Box(contentAlignment = Alignment.Center) {
                    if (isListening) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .scale(pulseScale)
                                .background(
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
                                    CircleShape
                                )
                        )
                    }
                    FilledIconButton(
                        onClick = triggerMicToggle,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (isListening) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            }
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("voice_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_voice_mic),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.voice_ai_input_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendInput() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_text_input")
                )

                FilledIconButton(
                    onClick = sendInput,
                    enabled = inputText.isNotBlank() && !isThinking,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_voice_send),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageItem(
    message: AssistantChatMessage,
    onReplaySpeech: () -> Unit,
    onConfirmAction: () -> Unit,
    onDismissAction: () -> Unit,
    onOpenModule: (VoiceNavTarget) -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 4.dp
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(0.95f),
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (message.isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                }
            ),
            border = BorderStroke(
                1.dp,
                if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (!message.isError) {
                        IconButton(
                            onClick = onReplaySpeech,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Replay voice reply",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                val action = message.parsedAction
                if (action != null && action.actionType != VoiceActionType.ANSWER_ONLY) {
                    ParsedActionSummaryCard(
                        action = action,
                        executionState = message.executionState,
                        executionNote = message.executionNote,
                        onConfirm = onConfirmAction,
                        onDismiss = onDismissAction,
                        onOpenModule = onOpenModule
                    )
                }
            }
        }
    }
}

@Composable
private fun ParsedActionSummaryCard(
    action: ParsedAiAction,
    executionState: ActionExecutionState,
    executionNote: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onOpenModule: (VoiceNavTarget) -> Unit
) {
    val badgeTone = when (executionState) {
        ActionExecutionState.EXECUTED -> BadgeTone.POSITIVE
        ActionExecutionState.PENDING_CONFIRMATION -> BadgeTone.WARNING
        ActionExecutionState.EXECUTING -> BadgeTone.INFO
        ActionExecutionState.FAILED -> BadgeTone.DANGER
        ActionExecutionState.DISMISSED, ActionExecutionState.NONE -> BadgeTone.NEUTRAL
    }
    val badgeText = when (executionState) {
        ActionExecutionState.EXECUTED -> "Executed"
        ActionExecutionState.PENDING_CONFIRMATION -> "Confirm Action"
        ActionExecutionState.EXECUTING -> "Saving…"
        ActionExecutionState.FAILED -> "Failed"
        ActionExecutionState.DISMISSED -> "Cancelled"
        ActionExecutionState.NONE -> action.actionType.label
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = action.summaryTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                StatusBadge(label = badgeText, tone = badgeTone)
            }

            if (action.actionType == VoiceActionType.CALCULATE) {
                if (action.calculationExpression.isNotBlank()) {
                    Text(
                        text = action.calculationExpression,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (action.calculationResultText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = action.calculationResultText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                val details = buildList {
                    if (action.customerOrPartyName.isNotBlank()) add("Party: ${action.customerOrPartyName}")
                    if (action.itemSummary.isNotBlank()) add("Details: ${action.itemSummary}")
                    if (action.quantity > 1L) add("Qty: ${action.quantity}")
                    if (action.amountRupees > 0.0) {
                        val gstSuffix = if (action.gstPercent > 0.0) " + ${action.gstPercent.toInt()}% GST" else ""
                        add("Amount: ${action.formattedAmount()}$gstSuffix")
                    }
                    if (action.categoryOrGroup.isNotBlank()) add("Group/Type: ${action.categoryOrGroup}")
                }
                if (details.isNotEmpty()) {
                    Text(
                        text = details.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (executionNote.isNotBlank()) {
                Text(
                    text = executionNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (executionState == ActionExecutionState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            if (executionState == ActionExecutionState.PENDING_CONFIRMATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("voice_confirm_action_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Confirm & Save")
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("voice_dismiss_action_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel")
                    }
                }
            } else if (executionState == ActionExecutionState.EXECUTED && action.navTarget != VoiceNavTarget.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { onOpenModule(action.navTarget) },
                        modifier = Modifier.testTag("voice_open_module_button")
                    ) {
                        Text("Open ${action.navTarget.label}")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
