package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ActionExecutionState
import com.example.ai.AssistantChatMessage
import com.example.ai.ParsedAiAction
import com.example.ai.VoiceActionType
import com.example.ai.VoiceErpAiEngine
import com.example.ai.VoiceNavTarget
import com.example.ai.WorkspaceLiveContext
import com.example.data.BalanceSide
import com.example.data.CommerceRepository
import com.example.data.CrmActivityType
import com.example.data.HrmsFormatters
import com.example.data.HrmsRepository
import com.example.data.InventoryCategory
import com.example.data.InvoiceStatus
import com.example.data.LeadPriority
import com.example.data.LeadSource
import com.example.data.LeadStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.MastersRepository
import com.example.data.OpsCrmRepository
import com.example.data.OrderStatus
import com.example.data.QuotationStatus
import com.example.data.VoucherType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToLong

private const val TAG = "VoiceAiViewModel"

class VoiceAiViewModel(
    private val aiEngine: VoiceErpAiEngine,
    private val commerceRepository: CommerceRepository,
    private val hrmsRepository: HrmsRepository,
    private val opsCrmRepository: OpsCrmRepository,
    private val mastersRepository: MastersRepository
) : ViewModel() {

    private val _messages = MutableStateFlow<List<AssistantChatMessage>>(
        listOf(
            AssistantChatMessage(
                id = "welcome",
                isUser = false,
                text = "Namaste! I am your PeopleDesk Voice & AI Copilot. Speak or type to place sales orders, generate GST invoices, calculate margins or EMI in ₹, create ledgers & stock items, post vouchers, or ask about your live business metrics."
            )
        )
    )
    val messages: StateFlow<List<AssistantChatMessage>> = _messages.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _autoExecute = MutableStateFlow(true)
    val autoExecute: StateFlow<Boolean> = _autoExecute.asStateFlow()

    private val _speakReplies = MutableStateFlow(true)
    val speakReplies: StateFlow<Boolean> = _speakReplies.asStateFlow()

    private val _spokenEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val spokenEvents: SharedFlow<String> = _spokenEvents.asSharedFlow()

    private val _navigationEvents = MutableSharedFlow<VoiceNavTarget>(extraBufferCapacity = 8)
    val navigationEvents: SharedFlow<VoiceNavTarget> = _navigationEvents.asSharedFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun setAutoExecute(enabled: Boolean) {
        _autoExecute.value = enabled
    }

    fun setSpeakReplies(enabled: Boolean) {
        _speakReplies.value = enabled
    }

    fun clearConversation() {
        _messages.value = listOf(
            AssistantChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Conversation cleared. Ready for your next voice command or ERP question!"
            )
        )
    }

    fun submitCommand(
        rawCommand: String,
        workspaceContext: WorkspaceLiveContext,
        existingLedgers: List<LedgerAccount>
    ) {
        val cleanPrompt = rawCommand.trim()
        if (cleanPrompt.isEmpty() || _isThinking.value) return

        val userMsg = AssistantChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanPrompt
        )
        val historySnapshot = _messages.value
        _messages.update { it + userMsg }
        _isThinking.value = true

        viewModelScope.launch {
            try {
                val parsed = aiEngine.interpretCommand(
                    userPrompt = cleanPrompt,
                    workspaceContext = workspaceContext,
                    recentHistory = historySnapshot
                )

                val replyMsgId = UUID.randomUUID().toString()
                val shouldAutoRun = parsed.actionType.isMutatingFirestore() && _autoExecute.value
                val initialState = when {
                    parsed.actionType == VoiceActionType.NAVIGATE -> ActionExecutionState.EXECUTED
                    parsed.actionType == VoiceActionType.CALCULATE -> ActionExecutionState.EXECUTED
                    parsed.actionType == VoiceActionType.ANSWER_ONLY -> ActionExecutionState.NONE
                    shouldAutoRun -> ActionExecutionState.EXECUTING
                    else -> ActionExecutionState.PENDING_CONFIRMATION
                }

                val assistantMsg = AssistantChatMessage(
                    id = replyMsgId,
                    isUser = false,
                    text = parsed.spokenReply,
                    parsedAction = parsed,
                    executionState = initialState
                )
                _messages.update { it + assistantMsg }

                if (parsed.actionType == VoiceActionType.NAVIGATE && parsed.navTarget != VoiceNavTarget.NONE) {
                    _navigationEvents.tryEmit(parsed.navTarget)
                }

                if (shouldAutoRun) {
                    executeActionInternal(
                        messageId = replyMsgId,
                        action = parsed,
                        operatorName = workspaceContext.operatorName,
                        existingLedgers = existingLedgers
                    )
                } else if (_speakReplies.value) {
                    _spokenEvents.tryEmit(parsed.spokenReply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI voice command timed out after fallback", e)
                appendErrorMessage("The AI assistant timed out. Please try your command again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI voice command failed", e)
                appendErrorMessage(e.localizedMessage ?: "Failed to process AI command. Check network and Firebase App Check status.")
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun confirmPendingAction(
        messageId: String,
        operatorName: String,
        existingLedgers: List<LedgerAccount>
    ) {
        val target = _messages.value.firstOrNull { it.id == messageId } ?: return
        val action = target.parsedAction ?: return
        if (target.executionState != ActionExecutionState.PENDING_CONFIRMATION) return

        updateMessage(messageId) { it.copy(executionState = ActionExecutionState.EXECUTING) }
        viewModelScope.launch {
            executeActionInternal(
                messageId = messageId,
                action = action,
                operatorName = operatorName,
                existingLedgers = existingLedgers
            )
        }
    }

    fun dismissPendingAction(messageId: String) {
        updateMessage(messageId) {
            it.copy(
                executionState = ActionExecutionState.DISMISSED,
                executionNote = "Action cancelled by user."
            )
        }
    }

    private suspend fun executeActionInternal(
        messageId: String,
        action: ParsedAiAction,
        operatorName: String,
        existingLedgers: List<LedgerAccount>
    ) {
        try {
            val confirmationNote = performFirestoreMutation(action, operatorName, existingLedgers)
            updateMessage(messageId) {
                it.copy(
                    executionState = ActionExecutionState.EXECUTED,
                    executionNote = confirmationNote
                )
            }
            _snackbarEvents.tryEmit(confirmationNote)
            if (_speakReplies.value) {
                _spokenEvents.tryEmit(action.spokenReply)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed executing AI action ${action.actionType}", e)
            val errMsg = e.localizedMessage ?: "Could not save record to Firestore."
            updateMessage(messageId) {
                it.copy(
                    executionState = ActionExecutionState.FAILED,
                    executionNote = errMsg
                )
            }
            _snackbarEvents.tryEmit("Action failed: $errMsg")
        }
    }

    private suspend fun performFirestoreMutation(
        action: ParsedAiAction,
        operatorName: String,
        existingLedgers: List<LedgerAccount>
    ): String {
        val codeSuffix = (System.currentTimeMillis() % 10000L).toString().padStart(4, '0')
        val today = action.dateString.ifBlank { HrmsFormatters.todayDateKey() }

        return when (action.actionType) {
            VoiceActionType.PLACE_ORDER -> {
                val customer = action.customerOrPartyName.ifBlank { "Walk-in Customer" }.take(80)
                val company = action.companyName.ifBlank { customer }.take(80)
                val summary = action.itemSummary.ifBlank { "Voice Order Items" }.take(240)
                val totalCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 15_000_000_000L)
                val orderNo = "ORD-$codeSuffix"
                val result = commerceRepository.addSalesOrder(
                    orderNumber = orderNo,
                    customerName = customer,
                    companyName = company,
                    itemSummary = summary,
                    itemCount = action.quantity.coerceIn(1L, 100_000L),
                    totalCents = totalCents,
                    orderDate = today,
                    status = OrderStatus.CONFIRMED,
                    notes = action.notes.ifBlank { "Placed via Voice AI" }
                )
                result.getOrThrow()
                "Order $orderNo placed for $customer (${HrmsFormatters.formatCurrencyCents(totalCents)})"
            }

            VoiceActionType.CREATE_INVOICE -> {
                val customer = action.customerOrPartyName.ifBlank { "Walk-in Client" }.take(80)
                val company = action.companyName.ifBlank { customer }.take(80)
                val summary = action.itemSummary.ifBlank { "Billed Goods / Services" }.take(240)
                val subtotalCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 10_000_000_000L)
                val taxCents = ((subtotalCents * action.gstPercent) / 100.0).roundToLong().coerceIn(0L, 5_000_000_000L)
                val invNo = "INV-$codeSuffix"
                val result = commerceRepository.addInvoice(
                    invoiceNumber = invNo,
                    customerName = customer,
                    companyName = company,
                    itemSummary = summary,
                    subtotalCents = subtotalCents,
                    taxCents = taxCents,
                    issueDate = today,
                    dueDate = today,
                    status = InvoiceStatus.SENT,
                    notes = action.notes.ifBlank { "Created via Voice AI (${action.gstPercent.toInt()}% GST)" }
                )
                result.getOrThrow()
                "Invoice $invNo created (${HrmsFormatters.formatCurrencyCents(subtotalCents + taxCents)})"
            }

            VoiceActionType.CREATE_QUOTATION -> {
                val customer = action.customerOrPartyName.ifBlank { "Prospective Client" }.take(80)
                val company = action.companyName.ifBlank { customer }.take(80)
                val summary = action.itemSummary.ifBlank { "Quoted Items" }.take(240)
                val subtotalCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 10_000_000_000L)
                val taxCents = ((subtotalCents * action.gstPercent) / 100.0).roundToLong().coerceIn(0L, 5_000_000_000L)
                val qtNo = "QT-$codeSuffix"
                val result = commerceRepository.addQuotation(
                    quoteNumber = qtNo,
                    customerName = customer,
                    companyName = company,
                    itemSummary = summary,
                    subtotalCents = subtotalCents,
                    taxCents = taxCents,
                    discountCents = 0L,
                    validUntil = today,
                    status = QuotationStatus.SENT,
                    notes = action.notes.ifBlank { "Prepared via Voice AI" }
                )
                result.getOrThrow()
                "Quotation $qtNo created (${HrmsFormatters.formatCurrencyCents(subtotalCents + taxCents)})"
            }

            VoiceActionType.ADD_INVENTORY_ITEM -> {
                val itemName = action.itemSummary.ifBlank { action.customerOrPartyName.ifBlank { "New Stock Item" } }.take(100)
                val sku = action.notes.takeIf { it.length in 2..20 && !it.contains(" ") }?.uppercase() ?: "SKU-$codeSuffix"
                val category = InventoryCategory.fromRaw(action.categoryOrGroup.uppercase())
                val unitPriceCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 10_000_000_000L)
                val qty = action.quantity.coerceIn(0L, 1_000_000L)
                val result = commerceRepository.addInventoryItem(
                    sku = sku,
                    name = itemName,
                    category = category,
                    unitPriceCents = unitPriceCents,
                    quantityOnHand = qty,
                    reorderLevel = 5L,
                    unitLabel = "pcs",
                    notes = "Added via Voice AI"
                )
                result.getOrThrow()
                "Added $itemName ($sku) • Qty $qty @ ${HrmsFormatters.formatCurrencyCents(unitPriceCents)}"
            }

            VoiceActionType.CREATE_LEDGER -> {
                val ledgerName = action.customerOrPartyName.ifBlank { action.companyName.ifBlank { "New Account Ledger" } }.take(100)
                val group = LedgerGroupType.fromString(action.categoryOrGroup)
                val side = BalanceSide.fromString(action.balanceSide)
                val openingCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 100_000_000_000L)
                mastersRepository.createLedger(
                    name = ledgerName,
                    groupType = group,
                    gstin = "",
                    openingBalanceCents = openingCents,
                    balanceSide = side,
                    contactPhone = "",
                    notes = action.notes.ifBlank { "Created via Voice AI" }
                )
                "Ledger '$ledgerName' created under ${group.label}"
            }

            VoiceActionType.POST_VOUCHER -> {
                val vType = VoucherType.fromString(action.voucherType)
                val side = BalanceSide.fromString(action.balanceSide)
                val partyName = action.customerOrPartyName.ifBlank { action.companyName.ifBlank { "Cash Account" } }.take(100)
                val matchedLedger = existingLedgers.firstOrNull {
                    it.name.equals(partyName, ignoreCase = true) ||
                        it.name.contains(partyName, ignoreCase = true)
                }
                val amountCents = (action.amountRupees * 100.0).roundToLong().coerceIn(1L, 100_000_000_000L)
                val vNo = "${vType.prefix}-$codeSuffix"
                mastersRepository.postVoucher(
                    voucherNumber = vNo,
                    voucherType = vType,
                    voucherDate = today,
                    linkedLedger = matchedLedger,
                    manualLedgerName = matchedLedger?.name ?: partyName,
                    entrySide = side,
                    amountCents = amountCents,
                    referenceNo = "VOICE",
                    narration = action.notes.ifBlank { "Posted via Voice AI" }
                )
                val ledgerNote = if (matchedLedger != null) " & updated ${matchedLedger.name}" else ""
                "${vType.label} $vNo (${HrmsFormatters.formatCurrencyCents(amountCents)} ${side.shortLabel}) posted$ledgerNote"
            }

            VoiceActionType.CREATE_LEAD -> {
                val contact = action.customerOrPartyName.ifBlank { "New Prospect" }.take(80)
                val company = action.companyName.ifBlank { contact }.take(80)
                val valueCents = (action.amountRupees * 100.0).roundToLong().coerceIn(0L, 10_000_000_000L)
                val result = hrmsRepository.addLead(
                    fullName = contact,
                    companyName = company,
                    email = "",
                    phone = "",
                    source = LeadSource.REFERRAL,
                    status = LeadStatus.NEW,
                    priority = LeadPriority.HOT,
                    estimatedValueCents = valueCents,
                    assignedEmployeeId = "",
                    assignedEmployeeName = operatorName.take(80),
                    nextFollowUpDate = today,
                    notes = action.notes.ifBlank { "Captured via Voice AI" }
                )
                result.getOrThrow()
                "CRM Lead '$contact' ($company) added (${HrmsFormatters.formatCurrencyCents(valueCents)})"
            }

            VoiceActionType.LOG_ACTIVITY -> {
                val subject = action.itemSummary.ifBlank { "Client Follow-up" }.take(140)
                val related = action.customerOrPartyName.ifBlank { action.companyName.ifBlank { "General Account" } }.take(100)
                val actType = CrmActivityType.fromString(action.categoryOrGroup)
                val result = opsCrmRepository.addCrmActivity(
                    activityType = actType,
                    subject = subject,
                    relatedEntityName = related,
                    dueDate = today,
                    ownerName = operatorName.take(80),
                    notes = action.notes.ifBlank { "Scheduled via Voice AI" }
                )
                result.getOrThrow()
                "${actType.label} scheduled: $subject"
            }

            VoiceActionType.CALCULATE,
            VoiceActionType.NAVIGATE,
            VoiceActionType.ANSWER_ONLY -> "Completed"
        }
    }

    private fun appendErrorMessage(message: String) {
        _messages.update {
            it + AssistantChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = message,
                isError = true
            )
        }
    }

    private fun updateMessage(id: String, transform: (AssistantChatMessage) -> AssistantChatMessage) {
        _messages.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }
}
