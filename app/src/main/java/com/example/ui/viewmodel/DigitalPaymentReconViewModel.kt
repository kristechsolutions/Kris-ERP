package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DigitalPaymentAiExtractor
import com.example.ai.ExtractedDigitalTransaction
import com.example.ai.ExtractionConfidence
import com.example.data.AccountingMath
import com.example.data.BalanceSide
import com.example.data.CommerceRepository
import com.example.data.HrmsFormatters
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.LedgerVoucher
import com.example.data.MastersRepository
import com.example.data.PaymentDirection
import com.example.data.PaymentMappingRule
import com.example.data.PaymentMode
import com.example.data.SalesOrder
import com.example.data.VoucherType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "DigitalPayReconVM"

enum class SuggestionOrigin(val label: String) {
    LEARNED_RULE("Learned Rule"),
    INVOICE_MATCH("Invoice Match"),
    LEDGER_MATCH("Ledger Match"),
    AI_SUGGESTION("AI Suggested"),
    USER_EDITED("User Mapped")
}

enum class ReconRowStatus {
    PENDING,
    BOOKING,
    BOOKED,
    FAILED
}

data class DigitalReconDraft(
    val id: String = UUID.randomUUID().toString(),
    val direction: PaymentDirection,
    val paymentMode: PaymentMode,
    val transactionDate: String,
    val amountCents: Long,
    val counterpartyName: String,
    val upiId: String,
    val utrOrRefNo: String,
    val bankDescription: String,
    val targetLedgerName: String,
    val targetLedgerGroup: LedgerGroupType,
    val voucherType: VoucherType,
    val confidence: ExtractionConfidence,
    val suggestionOrigin: SuggestionOrigin,
    val suggestionReason: String,
    val matchedRuleId: String? = null,
    val matchedRuleUses: Int = 0,
    val linkedInvoiceId: String? = null,
    val linkedInvoiceNumber: String? = null,
    val linkedInvoiceCustomer: String? = null,
    val markInvoicePaid: Boolean = false,
    val relatedOrderNumber: String? = null,
    val duplicateWarning: String? = null,
    val learnMapping: Boolean = true,
    val status: ReconRowStatus = ReconRowStatus.PENDING,
    val bookedVoucherNumber: String? = null,
    val ledgerAutoCreated: Boolean = false,
    val invoiceMarkedPaid: Boolean = false,
    val ruleLearnedLabel: String? = null,
    val errorMessage: String? = null
) {
    fun partyEntrySide(): BalanceSide = when (voucherType) {
        VoucherType.RECEIPT -> BalanceSide.CR
        VoucherType.PAYMENT -> BalanceSide.DR
        VoucherType.CONTRA -> if (direction == PaymentDirection.CREDIT) BalanceSide.CR else BalanceSide.DR
        else -> if (direction == PaymentDirection.CREDIT) BalanceSide.CR else BalanceSide.DR
    }

    fun derivedPatternKeyAndDisplay(): Pair<String, String> {
        if (upiId.trim().length >= 3 && upiId.contains("@")) {
            val clean = upiId.trim().lowercase()
            return clean to clean
        }
        val cp = counterpartyName.trim()
        if (cp.length >= 2) {
            return normalizePatternKey(cp) to cp.take(120)
        }
        val desc = bankDescription.trim().take(60)
        return normalizePatternKey(desc) to desc
    }

    companion object {
        fun normalizePatternKey(raw: String): String =
            raw.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9@._\\-\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(120)
    }
}

enum class DigitalReconPhase {
    IDLE,
    ANALYZING,
    REVIEWING,
    ERROR
}

data class DigitalReconSessionState(
    val phase: DigitalReconPhase = DigitalReconPhase.IDLE,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val previewBitmaps: List<Bitmap> = emptyList(),
    val documentTitle: String = "",
    val bankOrAppName: String = "",
    val summaryMessage: String = "",
    val rows: List<DigitalReconDraft> = emptyList(),
    val isBatchBooking: Boolean = false,
    val batchProgressText: String? = null
) {
    val totalCreditsCents: Long
        get() = rows.filter { it.direction == PaymentDirection.CREDIT }.sumOf { it.amountCents }

    val totalDebitsCents: Long
        get() = rows.filter { it.direction == PaymentDirection.DEBIT }.sumOf { it.amountCents }

    val creditCount: Int
        get() = rows.count { it.direction == PaymentDirection.CREDIT }

    val debitCount: Int
        get() = rows.count { it.direction == PaymentDirection.DEBIT }

    val learnedHitsCount: Int
        get() = rows.count { it.suggestionOrigin == SuggestionOrigin.LEARNED_RULE }

    val invoiceMatchesCount: Int
        get() = rows.count { !it.linkedInvoiceId.isNullOrBlank() }

    val pendingCount: Int
        get() = rows.count { it.status == ReconRowStatus.PENDING || it.status == ReconRowStatus.FAILED }

    val bookedCount: Int
        get() = rows.count { it.status == ReconRowStatus.BOOKED }
}

class DigitalPaymentReconViewModel(
    private val mastersRepository: MastersRepository,
    private val commerceRepository: CommerceRepository,
    currentUserId: String,
    private val extractor: DigitalPaymentAiExtractor = DigitalPaymentAiExtractor()
) : ViewModel() {

    val learnedRules: StateFlow<UiState<List<PaymentMappingRule>>> =
        mastersRepository.observePaymentMappingRules(currentUserId)
            .map<List<PaymentMappingRule>, UiState<List<PaymentMappingRule>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load learned mapping rules")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _session = MutableStateFlow(DigitalReconSessionState())
    val session: StateFlow<DigitalReconSessionState> = _session.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var seqCounter = 200

    fun resetSession() {
        _session.value = DigitalReconSessionState()
    }

    fun analyzeDocument(
        context: Context,
        uri: Uri,
        existingLedgers: List<LedgerAccount>,
        existingVouchers: List<LedgerVoucher>,
        invoices: List<Invoice>,
        orders: List<SalesOrder>
    ) {
        viewModelScope.launch {
            var bitmaps: List<Bitmap> = emptyList()
            _session.value = DigitalReconSessionState(
                phase = DigitalReconPhase.ANALYZING,
                statusMessage = "Loading UPI screenshot / Bank statement…"
            )
            try {
                bitmaps = extractor.loadDocumentBitmaps(context.applicationContext, uri)
                val activeRules = (learnedRules.value as? UiState.Success)?.data.orEmpty()
                val openInvoices = invoices.filter { it.statusEnum() != InvoiceStatus.PAID }

                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.ANALYZING,
                    statusMessage = "Extracting transactions, searching ledgers & invoices, and applying ${activeRules.size} learned rules…",
                    previewBitmaps = bitmaps
                )

                val extracted = extractor.extractFromBitmaps(
                    bitmaps = bitmaps,
                    existingLedgerNames = existingLedgers.map { it.name },
                    learnedRules = activeRules,
                    openInvoices = openInvoices
                )

                if (!extracted.isValidPaymentDoc || extracted.transactions.isEmpty()) {
                    val reason = extracted.summaryMessage.ifBlank {
                        "No UPI or bank transactions could be read from this upload. Try a clearer screenshot or statement PDF."
                    }
                    _session.value = DigitalReconSessionState(
                        phase = DigitalReconPhase.ERROR,
                        errorMessage = reason,
                        previewBitmaps = bitmaps
                    )
                    return@launch
                }

                val enriched = extracted.transactions.map { tx ->
                    enrichTransaction(
                        tx = tx,
                        learnedRules = activeRules,
                        existingLedgers = existingLedgers,
                        existingVouchers = existingVouchers,
                        invoices = invoices,
                        orders = orders
                    )
                }

                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.REVIEWING,
                    previewBitmaps = bitmaps,
                    documentTitle = extracted.documentTitle,
                    bankOrAppName = extracted.bankOrAppName,
                    summaryMessage = extracted.summaryMessage.ifBlank {
                        "Found ${enriched.size} digital payment transactions ready for mapping."
                    },
                    rows = enriched
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Digital payment extraction timed out", e)
                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.ERROR,
                    errorMessage = "Analysis timed out. Please try a smaller PDF or sharper screenshot.",
                    previewBitmaps = bitmaps
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to analyze UPI/bank document", e)
                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Failed to read UPI screenshot or bank statement.",
                    previewBitmaps = bitmaps
                )
            }
        }
    }

    fun analyzePastedText(
        rawText: String,
        existingLedgers: List<LedgerAccount>,
        existingVouchers: List<LedgerVoucher>,
        invoices: List<Invoice>,
        orders: List<SalesOrder>
    ) {
        viewModelScope.launch {
            val activeRules = (learnedRules.value as? UiState.Success)?.data.orEmpty()
            val openInvoices = invoices.filter { it.statusEnum() != InvoiceStatus.PAID }
            _session.value = DigitalReconSessionState(
                phase = DigitalReconPhase.ANALYZING,
                statusMessage = "Parsing bank SMS / statement text & matching against ${activeRules.size} learned rules…"
            )
            try {
                val extracted = extractor.extractFromText(
                    rawText = rawText,
                    existingLedgerNames = existingLedgers.map { it.name },
                    learnedRules = activeRules,
                    openInvoices = openInvoices
                )
                if (!extracted.isValidPaymentDoc || extracted.transactions.isEmpty()) {
                    _session.value = DigitalReconSessionState(
                        phase = DigitalReconPhase.ERROR,
                        errorMessage = extracted.summaryMessage.ifBlank {
                            "No UPI or bank transactions were detected in the pasted text."
                        }
                    )
                    return@launch
                }

                val enriched = extracted.transactions.map { tx ->
                    enrichTransaction(
                        tx = tx,
                        learnedRules = activeRules,
                        existingLedgers = existingLedgers,
                        existingVouchers = existingVouchers,
                        invoices = invoices,
                        orders = orders
                    )
                }

                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.REVIEWING,
                    documentTitle = extracted.documentTitle,
                    bankOrAppName = extracted.bankOrAppName,
                    summaryMessage = extracted.summaryMessage.ifBlank {
                        "Parsed ${enriched.size} transactions ready for review."
                    },
                    rows = enriched
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Text parsing timed out", e)
                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.ERROR,
                    errorMessage = "Parsing timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse pasted bank text", e)
                _session.value = DigitalReconSessionState(
                    phase = DigitalReconPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Failed to parse statement text."
                )
            }
        }
    }

    fun updateDraftRow(
        rowId: String,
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
    ) {
        val cleanLedger = targetLedgerName.trim().take(100)
        if (cleanLedger.length < 2 || amountCents <= 0L) return
        _session.update { current ->
            current.copy(
                rows = current.rows.map { row ->
                    if (row.id == rowId && row.status != ReconRowStatus.BOOKED) {
                        row.copy(
                            direction = direction,
                            paymentMode = paymentMode,
                            voucherType = voucherType,
                            targetLedgerName = cleanLedger,
                            targetLedgerGroup = targetLedgerGroup,
                            amountCents = amountCents.coerceIn(1L, 100_000_000_000L),
                            transactionDate = transactionDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20),
                            utrOrRefNo = utrOrRefNo.trim().take(60),
                            bankDescription = bankDescription.trim().take(240),
                            linkedInvoiceId = linkedInvoice?.id,
                            linkedInvoiceNumber = linkedInvoice?.invoiceNumber,
                            linkedInvoiceCustomer = linkedInvoice?.customerName,
                            markInvoicePaid = linkedInvoice != null && markInvoicePaid,
                            learnMapping = learnMapping,
                            suggestionOrigin = SuggestionOrigin.USER_EDITED,
                            suggestionReason = if (learnMapping) {
                                "Edited by you — will save & learn this rule on Accept"
                            } else {
                                "Edited by you for this transaction only"
                            },
                            confidence = ExtractionConfidence.HIGH,
                            status = ReconRowStatus.PENDING,
                            errorMessage = null
                        )
                    } else {
                        row
                    }
                }
            )
        }
    }

    fun deleteDraftRow(rowId: String) {
        _session.update { current ->
            current.copy(rows = current.rows.filterNot { it.id == rowId })
        }
        _events.tryEmit("Transaction removed from reconciliation queue")
    }

    fun acceptAndMapRow(
        rowId: String,
        existingLedgers: List<LedgerAccount>
    ) {
        val target = _session.value.rows.firstOrNull { it.id == rowId } ?: return
        if (target.status == ReconRowStatus.BOOKED || target.status == ReconRowStatus.BOOKING) return

        viewModelScope.launch {
            val ledgerCache = existingLedgers
                .associateBy { CashBookViewModel.normalizeLedgerKey(it.name) }
                .toMutableMap()
            val ruleCache = (learnedRules.value as? UiState.Success)?.data
                .orEmpty()
                .associateBy { "${it.patternKey}|${it.direction}" }
                .toMutableMap()

            val outcome = mapAndBookSingleRow(target, ledgerCache, ruleCache)
            if (outcome != null) {
                // Immediately propagate newly learned rule to remaining pending rows in this statement!
                if (target.learnMapping) {
                    propagateLearnedRuleToPendingRows(target, outcome.ruleUses)
                }
                val summary = buildString {
                    append("Mapped ${outcome.voucherNo} -> ${target.targetLedgerName}")
                    if (outcome.invoicePaid) append(" • Invoice Paid")
                    if (outcome.ruleSaved) append(" • Rule learned")
                }
                _events.tryEmit(summary)
            }
        }
    }

    fun acceptAndMapAllPending(existingLedgers: List<LedgerAccount>) {
        if (_session.value.isBatchBooking) return
        val pending = _session.value.rows.filter {
            it.status == ReconRowStatus.PENDING || it.status == ReconRowStatus.FAILED
        }
        if (pending.isEmpty()) return

        viewModelScope.launch {
            _session.update {
                it.copy(
                    isBatchBooking = true,
                    batchProgressText = "Mapping 0 of ${pending.size} transactions…"
                )
            }

            val ledgerCache = existingLedgers
                .associateBy { CashBookViewModel.normalizeLedgerKey(it.name) }
                .toMutableMap()
            val ruleCache = (learnedRules.value as? UiState.Success)?.data
                .orEmpty()
                .associateBy { "${it.patternKey}|${it.direction}" }
                .toMutableMap()

            var mapped = 0
            var rulesLearned = 0
            var invoicesPaid = 0
            var failed = 0

            try {
                pending.forEachIndexed { idx, row ->
                    _session.update {
                        it.copy(
                            batchProgressText = "Mapping ${idx + 1} of ${pending.size}: ${row.targetLedgerName}…"
                        )
                    }
                    // Fetch freshest row state in case an earlier row in this batch learned a rule for it
                    val freshRow = _session.value.rows.firstOrNull { it.id == row.id } ?: row
                    val outcome = mapAndBookSingleRow(freshRow, ledgerCache, ruleCache)
                    if (outcome != null) {
                        mapped++
                        if (outcome.ruleSaved) {
                            rulesLearned++
                            propagateLearnedRuleToPendingRows(freshRow, outcome.ruleUses)
                        }
                        if (outcome.invoicePaid) invoicesPaid++
                    } else {
                        failed++
                    }
                }
            } finally {
                _session.update { it.copy(isBatchBooking = false, batchProgressText = null) }
            }

            val msg = buildString {
                append("Mapped $mapped ${if (mapped == 1) "transaction" else "transactions"}")
                if (invoicesPaid > 0) append(" • $invoicesPaid invoice(s) marked Paid")
                if (rulesLearned > 0) append(" • $rulesLearned rule(s) learned")
                if (failed > 0) append(" • $failed failed")
            }
            _events.tryEmit(msg)
        }
    }

    fun deleteLearnedRule(ruleId: String) {
        viewModelScope.launch {
            try {
                mastersRepository.deletePaymentMappingRule(ruleId)
                _events.tryEmit("Learned mapping rule deleted")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Failed to delete rule")
            }
        }
    }

    private data class RowBookingOutcome(
        val voucherNo: String,
        val ledgerCreated: Boolean,
        val invoicePaid: Boolean,
        val ruleSaved: Boolean,
        val ruleUses: Int
    )

    private suspend fun mapAndBookSingleRow(
        row: DigitalReconDraft,
        ledgerCache: MutableMap<String, LedgerAccount>,
        ruleCache: MutableMap<String, PaymentMappingRule>
    ): RowBookingOutcome? {
        updateRow(row.id) { it.copy(status = ReconRowStatus.BOOKING, errorMessage = null) }
        return try {
            val ledgerKey = CashBookViewModel.normalizeLedgerKey(row.targetLedgerName)
            var ledger = ledgerCache[ledgerKey]
            var ledgerCreated = false

            if (ledger == null) {
                ledger = mastersRepository.createLedgerAndReturn(
                    name = row.targetLedgerName,
                    groupType = row.targetLedgerGroup,
                    gstin = "",
                    openingBalanceCents = 0L,
                    balanceSide = row.targetLedgerGroup.defaultSide,
                    contactPhone = "",
                    notes = buildString {
                        append("Auto-created via ${row.paymentMode.label}")
                        if (row.upiId.isNotBlank()) append(" • UPI: ${row.upiId}")
                    }.take(400)
                )
                ledgerCache[ledgerKey] = ledger
                ledgerCreated = true
            }

            val voucherNo = nextVoucherNo(row.paymentMode, row.voucherType)
            val entrySide = row.partyEntrySide()
            val refText = row.utrOrRefNo.ifBlank { row.upiId.ifBlank { row.paymentMode.name } }.take(60)
            val narration = buildString {
                append("${row.paymentMode.label} ${if (row.direction == PaymentDirection.CREDIT) "Credit" else "Debit"}")
                if (row.upiId.isNotBlank()) append(" (${row.upiId})")
                if (!row.linkedInvoiceNumber.isNullOrBlank()) append(" • Agst ${row.linkedInvoiceNumber}")
                if (row.bankDescription.isNotBlank()) append(" — ${row.bankDescription}")
            }.take(400)

            mastersRepository.postVoucher(
                voucherNumber = voucherNo,
                voucherType = row.voucherType,
                voucherDate = row.transactionDate,
                linkedLedger = ledger,
                manualLedgerName = ledger.name,
                entrySide = entrySide,
                amountCents = row.amountCents,
                referenceNo = refText,
                narration = narration
            )

            // Update local balance cache so subsequent entries in the same statement stay accurate
            val (newBal, newSide) = AccountingMath.applyEntry(
                currentBalanceCents = ledger.currentBalanceCents,
                currentSide = ledger.currentSideEnum(),
                entryAmountCents = row.amountCents,
                entrySide = entrySide
            )
            ledgerCache[ledgerKey] = ledger.copy(
                currentBalanceCents = newBal,
                currentBalanceType = newSide.name
            )

            // Mark linked invoice as PAID if selected
            var invoicePaid = false
            if (!row.linkedInvoiceId.isNullOrBlank() && row.markInvoicePaid) {
                val res = commerceRepository.updateInvoiceStatus(row.linkedInvoiceId, InvoiceStatus.PAID)
                invoicePaid = res.isSuccess
            }

            // Self-learning step: persist or reinforce mapping rule in Firestore
            var ruleSaved = false
            var ruleUses = 1
            var learnedLabel: String? = null
            if (row.learnMapping) {
                val (patternKey, displayPattern) = row.derivedPatternKeyAndDisplay()
                if (patternKey.length >= 2) {
                    val cacheKey = "$patternKey|${row.direction.name}"
                    val existingRule = ruleCache[cacheKey]
                        ?: (learnedRules.value as? UiState.Success)?.data.orEmpty().firstOrNull {
                            it.patternKey.equals(patternKey, ignoreCase = true) &&
                                (it.direction == row.direction.name || it.direction == PaymentDirection.ANY.name)
                        }
                    mastersRepository.learnOrReinforcePaymentRule(
                        existingRule = existingRule,
                        patternKey = patternKey,
                        displayPattern = displayPattern,
                        paymentMode = row.paymentMode,
                        direction = row.direction,
                        targetLedgerName = ledger.name,
                        targetLedgerGroup = row.targetLedgerGroup,
                        preferredVoucherType = row.voucherType,
                        lastNarrationSample = row.bankDescription.ifBlank { row.counterpartyName }
                    )
                    ruleUses = (existingRule?.matchCount ?: 0) + 1
                    ruleSaved = true
                    learnedLabel = "$displayPattern → ${ledger.name} (${ruleUses}x)"
                    if (existingRule != null) {
                        ruleCache[cacheKey] = existingRule.copy(
                            targetLedgerName = ledger.name,
                            targetLedgerGroup = row.targetLedgerGroup.name,
                            preferredVoucherType = row.voucherType.name,
                            matchCount = ruleUses
                        )
                    }
                }
            }

            updateRow(row.id) {
                it.copy(
                    status = ReconRowStatus.BOOKED,
                    bookedVoucherNumber = voucherNo,
                    ledgerAutoCreated = ledgerCreated,
                    invoiceMarkedPaid = invoicePaid,
                    ruleLearnedLabel = learnedLabel,
                    errorMessage = null
                )
            }
            RowBookingOutcome(
                voucherNo = voucherNo,
                ledgerCreated = ledgerCreated,
                invoicePaid = invoicePaid,
                ruleSaved = ruleSaved,
                ruleUses = ruleUses
            )
        } catch (e: CancellationException) {
            updateRow(row.id) { it.copy(status = ReconRowStatus.PENDING) }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to book UPI/Bank transaction '${row.counterpartyName}'", e)
            updateRow(row.id) {
                it.copy(
                    status = ReconRowStatus.FAILED,
                    errorMessage = e.localizedMessage ?: "Failed to map transaction"
                )
            }
            null
        }
    }

    /**
     * Immediately applies a newly learned rule to any other PENDING rows in the current
     * bank statement that share the same UPI ID or counterparty pattern!
     */
    private fun propagateLearnedRuleToPendingRows(sourceRow: DigitalReconDraft, ruleUses: Int) {
        val (patternKey, displayPattern) = sourceRow.derivedPatternKeyAndDisplay()
        if (patternKey.length < 3) return
        _session.update { current ->
            current.copy(
                rows = current.rows.map { candidate ->
                    if (candidate.id != sourceRow.id &&
                        candidate.status == ReconRowStatus.PENDING &&
                        candidate.suggestionOrigin != SuggestionOrigin.USER_EDITED &&
                        candidate.direction == sourceRow.direction
                    ) {
                        val candidateUpi = candidate.upiId.trim().lowercase()
                        val candidateCp = DigitalReconDraft.normalizePatternKey(candidate.counterpartyName)
                        val candidateDesc = DigitalReconDraft.normalizePatternKey(candidate.bankDescription)
                        val matches = (candidateUpi.isNotBlank() && candidateUpi == patternKey) ||
                            candidateCp == patternKey ||
                            (patternKey.length >= 4 && candidateDesc.contains(patternKey))
                        if (matches) {
                            candidate.copy(
                                targetLedgerName = sourceRow.targetLedgerName,
                                targetLedgerGroup = sourceRow.targetLedgerGroup,
                                voucherType = sourceRow.voucherType,
                                suggestionOrigin = SuggestionOrigin.LEARNED_RULE,
                                suggestionReason = "Auto-updated from just-learned rule '$displayPattern'",
                                matchedRuleUses = ruleUses,
                                confidence = ExtractionConfidence.HIGH
                            )
                        } else {
                            candidate
                        }
                    } else {
                        candidate
                    }
                }
            )
        }
    }

    private fun enrichTransaction(
        tx: ExtractedDigitalTransaction,
        learnedRules: List<PaymentMappingRule>,
        existingLedgers: List<LedgerAccount>,
        existingVouchers: List<LedgerVoucher>,
        invoices: List<Invoice>,
        orders: List<SalesOrder>
    ): DigitalReconDraft {
        val upiNorm = tx.upiId.trim().lowercase()
        val cpNorm = DigitalReconDraft.normalizePatternKey(tx.counterpartyName)
        val descNorm = DigitalReconDraft.normalizePatternKey(tx.bankDescription)

        // 1. Search Learned Rules (highest priority)
        val bestRule = findBestLearnedRule(
            rules = learnedRules,
            direction = tx.direction,
            upiNorm = upiNorm,
            cpNorm = cpNorm,
            descNorm = descNorm
        )

        // 2. Search Open Unpaid Invoices (for CREDIT receipts)
        val openInvoices = invoices.filter { it.statusEnum() != InvoiceStatus.PAID }
        val matchedInvoice = if (tx.direction == PaymentDirection.CREDIT) {
            findBestMatchingInvoice(openInvoices, tx.amountCents, cpNorm, descNorm)
        } else {
            null
        }

        // 3. Search Active Sales Orders for extra context
        val matchedOrder = if (tx.direction == PaymentDirection.CREDIT) {
            findBestMatchingOrder(orders, tx.amountCents, cpNorm, descNorm)
        } else {
            null
        }

        // 4. Search Existing Day Book Vouchers for Duplicate UTR / Reference No.
        val duplicateVoucher = findDuplicateVoucher(existingVouchers, tx)

        // 5. Search Existing Ledgers
        val matchedLedger = findBestMatchingLedger(
            existingLedgers = existingLedgers,
            preferredName = bestRule?.targetLedgerName
                ?: matchedInvoice?.first?.companyName?.ifBlank { matchedInvoice.first.customerName }
                ?: tx.suggestedLedgerName,
            counterpartyName = tx.counterpartyName
        )

        // Combine signals into the sharpest suggestion
        val finalLedgerName: String
        val finalLedgerGroup: LedgerGroupType
        val finalVoucherType: VoucherType
        val origin: SuggestionOrigin
        val reason: String
        val finalConfidence: ExtractionConfidence

        when {
            bestRule != null -> {
                finalLedgerName = bestRule.targetLedgerName
                finalLedgerGroup = bestRule.groupEnum()
                finalVoucherType = bestRule.voucherTypeEnum()
                origin = SuggestionOrigin.LEARNED_RULE
                reason = "Matched learned rule '${bestRule.displayPattern}' (used ${bestRule.matchCount}x)"
                finalConfidence = ExtractionConfidence.HIGH
            }
            matchedInvoice != null -> {
                val (inv, invReason) = matchedInvoice
                finalLedgerName = matchedLedger?.name
                    ?: inv.companyName.ifBlank { inv.customerName }.take(100)
                finalLedgerGroup = matchedLedger?.groupEnum() ?: LedgerGroupType.SUNDRY_DEBTORS
                finalVoucherType = VoucherType.RECEIPT
                origin = SuggestionOrigin.INVOICE_MATCH
                reason = "$invReason (${inv.invoiceNumber})"
                finalConfidence = ExtractionConfidence.HIGH
            }
            matchedLedger != null -> {
                finalLedgerName = matchedLedger.name
                finalLedgerGroup = matchedLedger.groupEnum()
                finalVoucherType = tx.suggestedVoucherType
                origin = SuggestionOrigin.LEDGER_MATCH
                reason = "Matched existing ledger '${matchedLedger.name}' (${matchedLedger.groupEnum().label})"
                finalConfidence = if (tx.confidence == ExtractionConfidence.LOW) ExtractionConfidence.MEDIUM else ExtractionConfidence.HIGH
            }
            else -> {
                finalLedgerName = tx.suggestedLedgerName
                finalLedgerGroup = tx.suggestedLedgerGroup
                finalVoucherType = tx.suggestedVoucherType
                origin = SuggestionOrigin.AI_SUGGESTION
                reason = tx.aiReasoning.ifBlank {
                    "New ledger suggested under ${tx.suggestedLedgerGroup.label}"
                }
                finalConfidence = tx.confidence
            }
        }

        return DigitalReconDraft(
            direction = tx.direction,
            paymentMode = tx.paymentMode,
            transactionDate = tx.transactionDate,
            amountCents = tx.amountCents,
            counterpartyName = tx.counterpartyName,
            upiId = tx.upiId,
            utrOrRefNo = tx.utrOrRefNo,
            bankDescription = tx.bankDescription,
            targetLedgerName = finalLedgerName,
            targetLedgerGroup = finalLedgerGroup,
            voucherType = finalVoucherType,
            confidence = finalConfidence,
            suggestionOrigin = origin,
            suggestionReason = reason,
            matchedRuleId = bestRule?.id,
            matchedRuleUses = bestRule?.matchCount ?: 0,
            linkedInvoiceId = matchedInvoice?.first?.id,
            linkedInvoiceNumber = matchedInvoice?.first?.invoiceNumber,
            linkedInvoiceCustomer = matchedInvoice?.first?.customerName,
            markInvoicePaid = matchedInvoice != null && matchedInvoice.first.totalCents == tx.amountCents,
            relatedOrderNumber = matchedOrder?.orderNumber,
            duplicateWarning = duplicateVoucher?.let {
                "Possible duplicate: already in Day Book (${it.voucherNumber} on ${it.voucherDate})"
            },
            learnMapping = true
        )
    }

    private fun findBestLearnedRule(
        rules: List<PaymentMappingRule>,
        direction: PaymentDirection,
        upiNorm: String,
        cpNorm: String,
        descNorm: String
    ): PaymentMappingRule? {
        var best: PaymentMappingRule? = null
        var bestScore = 0
        for (rule in rules) {
            if (rule.direction != direction.name && rule.direction != PaymentDirection.ANY.name) continue
            val key = rule.patternKey.trim().lowercase()
            if (key.length < 2) continue
            val score = when {
                upiNorm.isNotBlank() && upiNorm == key -> 100
                cpNorm.isNotBlank() && cpNorm == key -> 92
                upiNorm.isNotBlank() && key.length >= 4 && upiNorm.contains(key) -> 85
                cpNorm.isNotBlank() && key.length >= 4 && (cpNorm.contains(key) || key.contains(cpNorm)) -> 80
                descNorm.isNotBlank() && key.length >= 4 && descNorm.contains(key) -> 72
                else -> 0
            }
            if (score > bestScore || (score == bestScore && score > 0 && rule.matchCount > (best?.matchCount ?: 0))) {
                bestScore = score
                best = rule
            }
        }
        return best
    }

    private fun findBestMatchingInvoice(
        openInvoices: List<Invoice>,
        amountCents: Long,
        cpNorm: String,
        descNorm: String
    ): Pair<Invoice, String>? {
        var best: Pair<Invoice, String>? = null
        var bestScore = 0
        for (inv in openInvoices) {
            val invNoNorm = inv.invoiceNumber.trim().lowercase()
            val custNorm = DigitalReconDraft.normalizePatternKey(inv.customerName)
            val compNorm = DigitalReconDraft.normalizePatternKey(inv.companyName)
            val exactAmount = inv.totalCents == amountCents
            val mentionsInvNo = invNoNorm.length >= 4 && descNorm.contains(invNoNorm)
            val nameOverlap = hasTokenOverlap(cpNorm, custNorm) ||
                hasTokenOverlap(cpNorm, compNorm) ||
                hasTokenOverlap(descNorm, custNorm) ||
                hasTokenOverlap(descNorm, compNorm)

            val (score, reason) = when {
                mentionsInvNo && exactAmount -> 100 to "Exact invoice # & amount match"
                exactAmount && nameOverlap -> 95 to "Exact amount & customer match"
                mentionsInvNo -> 88 to "Invoice number referenced in narration"
                exactAmount -> 75 to "Exact open invoice amount match"
                else -> 0 to ""
            }
            if (score > bestScore) {
                bestScore = score
                best = inv to reason
            }
        }
        return best
    }

    private fun findBestMatchingOrder(
        orders: List<SalesOrder>,
        amountCents: Long,
        cpNorm: String,
        descNorm: String
    ): SalesOrder? {
        return orders.firstOrNull { ord ->
            val ordNo = ord.orderNumber.trim().lowercase()
            val custNorm = DigitalReconDraft.normalizePatternKey(ord.customerName)
            val compNorm = DigitalReconDraft.normalizePatternKey(ord.companyName)
            (ordNo.length >= 4 && descNorm.contains(ordNo)) ||
                (ord.totalCents == amountCents && (hasTokenOverlap(cpNorm, custNorm) || hasTokenOverlap(cpNorm, compNorm)))
        }
    }

    private fun findDuplicateVoucher(
        existingVouchers: List<LedgerVoucher>,
        tx: ExtractedDigitalTransaction
    ): LedgerVoucher? {
        val cleanUtr = tx.utrOrRefNo.trim()
        if (cleanUtr.length >= 6) {
            val byRef = existingVouchers.firstOrNull {
                it.referenceNo.equals(cleanUtr, ignoreCase = true)
            }
            if (byRef != null) return byRef
        }
        return existingVouchers.firstOrNull {
            it.amountCents == tx.amountCents &&
                it.voucherDate == tx.transactionDate &&
                hasTokenOverlap(
                    DigitalReconDraft.normalizePatternKey(it.ledgerName),
                    DigitalReconDraft.normalizePatternKey(tx.counterpartyName)
                )
        }
    }

    private fun findBestMatchingLedger(
        existingLedgers: List<LedgerAccount>,
        preferredName: String,
        counterpartyName: String
    ): LedgerAccount? {
        val prefKey = CashBookViewModel.normalizeLedgerKey(preferredName)
        val cpKey = CashBookViewModel.normalizeLedgerKey(counterpartyName)
        existingLedgers.firstOrNull {
            val k = CashBookViewModel.normalizeLedgerKey(it.name)
            k == prefKey || (cpKey.isNotBlank() && k == cpKey)
        }?.let { return it }

        return existingLedgers.firstOrNull { ledger ->
            val k = DigitalReconDraft.normalizePatternKey(ledger.name)
            hasTokenOverlap(k, prefKey) || hasTokenOverlap(k, cpKey)
        }
    }

    private fun hasTokenOverlap(a: String, b: String): Boolean {
        if (a.length < 3 || b.length < 3) return false
        if (a.contains(b) || b.contains(a)) return true
        val stopWords = setOf("pvt", "ltd", "private", "limited", "india", "traders", "enterprises", "bank", "upi", "pay", "payment")
        val tokensA = a.split(" ").filter { it.length >= 4 && it !in stopWords }.toSet()
        val tokensB = b.split(" ").filter { it.length >= 4 && it !in stopWords }.toSet()
        return tokensA.any { it in tokensB }
    }

    private fun updateRow(rowId: String, transform: (DigitalReconDraft) -> DigitalReconDraft) {
        _session.update { current ->
            current.copy(
                rows = current.rows.map { if (it.id == rowId) transform(it) else it }
            )
        }
    }

    private fun nextVoucherNo(mode: PaymentMode, type: VoucherType): String {
        seqCounter += 1
        val stamp = (System.currentTimeMillis() / 1000L) % 10_000L
        val modeTag = if (mode == PaymentMode.UPI) "UPI" else "BNK"
        return "$modeTag-${type.prefix}-$stamp-$seqCounter".take(32)
    }
}
