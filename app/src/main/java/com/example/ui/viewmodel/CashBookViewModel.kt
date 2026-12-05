package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CashBookAiExtractor
import com.example.ai.CashBookSide
import com.example.ai.ExtractedCashBookEntry
import com.example.ai.ExtractionConfidence
import com.example.data.AccountingMath
import com.example.data.BalanceSide
import com.example.data.HrmsFormatters
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.MastersRepository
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

private const val TAG = "CashBookViewModel"

enum class CashBookEntryStatus {
    PENDING,
    BOOKING,
    BOOKED,
    FAILED
}

data class CashBookDraftEntry(
    val id: String = UUID.randomUUID().toString(),
    val side: CashBookSide,
    val entryDate: String,
    val ledgerName: String,
    val suggestedLedgerGroup: LedgerGroupType,
    val amountCents: Long,
    val referenceNo: String,
    val narration: String,
    val confidence: ExtractionConfidence,
    val status: CashBookEntryStatus = CashBookEntryStatus.PENDING,
    val bookedVoucherNumber: String? = null,
    val ledgerAutoCreated: Boolean = false,
    val errorMessage: String? = null
) {
    fun voucherType(): VoucherType =
        if (side == CashBookSide.RECEIPT) VoucherType.RECEIPT else VoucherType.PAYMENT

    /**
     * Double-entry accounting side for the counterparty / expense ledger:
     * - Left-hand Cash Book RECEIPT -> Cash Dr, Party/Income Cr
     * - Right-hand Cash Book PAYMENT -> Party/Expense Dr, Cash Cr
     */
    fun partyEntrySide(): BalanceSide =
        if (side == CashBookSide.RECEIPT) BalanceSide.CR else BalanceSide.DR
}

enum class CashBookPhase {
    IDLE,
    ANALYZING,
    REVIEWING,
    ERROR
}

data class CashBookSessionState(
    val phase: CashBookPhase = CashBookPhase.IDLE,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val previewBitmaps: List<Bitmap> = emptyList(),
    val bookTitle: String = "",
    val summaryMessage: String = "",
    val openingBalanceCents: Long? = null,
    val closingBalanceCents: Long? = null,
    val entries: List<CashBookDraftEntry> = emptyList(),
    val isBatchBooking: Boolean = false,
    val batchProgressText: String? = null
) {
    val totalReceiptsCents: Long
        get() = entries.filter { it.side == CashBookSide.RECEIPT }.sumOf { it.amountCents }

    val totalPaymentsCents: Long
        get() = entries.filter { it.side == CashBookSide.PAYMENT }.sumOf { it.amountCents }

    val receiptCount: Int
        get() = entries.count { it.side == CashBookSide.RECEIPT }

    val paymentCount: Int
        get() = entries.count { it.side == CashBookSide.PAYMENT }

    val pendingCount: Int
        get() = entries.count {
            it.status == CashBookEntryStatus.PENDING || it.status == CashBookEntryStatus.FAILED
        }

    val bookedCount: Int
        get() = entries.count { it.status == CashBookEntryStatus.BOOKED }
}

class CashBookViewModel(
    private val repository: MastersRepository,
    private val extractor: CashBookAiExtractor = CashBookAiExtractor()
) : ViewModel() {

    private val _state = MutableStateFlow(CashBookSessionState())
    val state: StateFlow<CashBookSessionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var voucherSequenceCounter = 100

    fun resetSession() {
        _state.value = CashBookSessionState()
    }

    fun analyzeCashBookFile(
        context: Context,
        uri: Uri,
        existingLedgers: List<LedgerAccount>
    ) {
        viewModelScope.launch {
            var bitmaps: List<Bitmap> = emptyList()
            _state.value = CashBookSessionState(
                phase = CashBookPhase.ANALYZING,
                statusMessage = "Loading Cash Book page(s)…"
            )
            try {
                bitmaps = extractor.loadCashBookBitmaps(context.applicationContext, uri)
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.ANALYZING,
                    statusMessage = "Understanding Left (Receipts) & Right (Payments) entries with Gemini AI…",
                    previewBitmaps = bitmaps
                )
                val existingNames = existingLedgers.map { it.name }
                val result = extractor.extractFromBitmaps(bitmaps, existingNames)

                if (!result.isValidCashBook || result.entries.isEmpty()) {
                    val reason = result.summaryMessage.ifBlank {
                        "No receipt or payment entries could be read from this page. Please upload a clearer Cash Book photo or PDF."
                    }
                    _state.value = CashBookSessionState(
                        phase = CashBookPhase.ERROR,
                        errorMessage = reason,
                        previewBitmaps = bitmaps
                    )
                    return@launch
                }

                val drafts = result.entries.map { it.toDraftEntry() }
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.REVIEWING,
                    previewBitmaps = bitmaps,
                    bookTitle = result.bookTitle,
                    summaryMessage = result.summaryMessage.ifBlank {
                        "Extracted ${drafts.size} entries (${drafts.count { it.side == CashBookSide.RECEIPT }} receipts, ${drafts.count { it.side == CashBookSide.PAYMENT }} payments). Review and book."
                    },
                    openingBalanceCents = result.openingBalanceCents,
                    closingBalanceCents = result.closingBalanceCents,
                    entries = drafts
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cash book extraction timed out", e)
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.ERROR,
                    errorMessage = "Cash Book analysis timed out. Try uploading one page at a time or a sharper photo.",
                    previewBitmaps = bitmaps
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to extract cash book", e)
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Failed to read the Cash Book document.",
                    previewBitmaps = bitmaps
                )
            }
        }
    }

    fun analyzeCashBookText(
        rawText: String,
        existingLedgers: List<LedgerAccount>
    ) {
        viewModelScope.launch {
            _state.value = CashBookSessionState(
                phase = CashBookPhase.ANALYZING,
                statusMessage = "Parsing Cash Book Receipts & Payments with Gemini AI…"
            )
            try {
                val existingNames = existingLedgers.map { it.name }
                val result = extractor.extractFromText(rawText, existingNames)
                if (!result.isValidCashBook || result.entries.isEmpty()) {
                    val reason = result.summaryMessage.ifBlank {
                        "Could not detect any receipt or payment rows in the pasted text."
                    }
                    _state.value = CashBookSessionState(
                        phase = CashBookPhase.ERROR,
                        errorMessage = reason
                    )
                    return@launch
                }

                val drafts = result.entries.map { it.toDraftEntry() }
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.REVIEWING,
                    bookTitle = result.bookTitle,
                    summaryMessage = result.summaryMessage.ifBlank {
                        "Parsed ${drafts.size} Cash Book entries ready for review."
                    },
                    openingBalanceCents = result.openingBalanceCents,
                    closingBalanceCents = result.closingBalanceCents,
                    entries = drafts
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cash book text parsing timed out", e)
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.ERROR,
                    errorMessage = "Parsing timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse cash book text", e)
                _state.value = CashBookSessionState(
                    phase = CashBookPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Failed to parse Cash Book text."
                )
            }
        }
    }

    fun addManualDraftEntry(
        side: CashBookSide,
        entryDate: String,
        ledgerName: String,
        suggestedLedgerGroup: LedgerGroupType,
        amountCents: Long,
        referenceNo: String,
        narration: String
    ) {
        val cleanName = ledgerName.trim().take(100)
        if (cleanName.length < 2 || amountCents <= 0L) return
        val newDraft = CashBookDraftEntry(
            side = side,
            entryDate = entryDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20),
            ledgerName = cleanName,
            suggestedLedgerGroup = suggestedLedgerGroup,
            amountCents = amountCents.coerceIn(1L, 100_000_000_000L),
            referenceNo = referenceNo.trim().take(60),
            narration = narration.trim().ifBlank {
                if (side == CashBookSide.RECEIPT) "Cash received from $cleanName" else "Cash paid to $cleanName"
            }.take(400),
            confidence = ExtractionConfidence.HIGH,
            status = CashBookEntryStatus.PENDING
        )
        _state.update { current ->
            current.copy(
                phase = CashBookPhase.REVIEWING,
                bookTitle = current.bookTitle.ifBlank { "Cash Book Review" },
                entries = listOf(newDraft) + current.entries
            )
        }
    }

    fun updateDraftEntry(
        entryId: String,
        side: CashBookSide,
        entryDate: String,
        ledgerName: String,
        suggestedLedgerGroup: LedgerGroupType,
        amountCents: Long,
        referenceNo: String,
        narration: String
    ) {
        val cleanName = ledgerName.trim().take(100)
        if (cleanName.length < 2 || amountCents <= 0L) return
        _state.update { current ->
            current.copy(
                entries = current.entries.map { entry ->
                    if (entry.id == entryId && entry.status != CashBookEntryStatus.BOOKED) {
                        entry.copy(
                            side = side,
                            entryDate = entryDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20),
                            ledgerName = cleanName,
                            suggestedLedgerGroup = suggestedLedgerGroup,
                            amountCents = amountCents.coerceIn(1L, 100_000_000_000L),
                            referenceNo = referenceNo.trim().take(60),
                            narration = narration.trim().take(400),
                            confidence = ExtractionConfidence.HIGH,
                            status = CashBookEntryStatus.PENDING,
                            errorMessage = null
                        )
                    } else {
                        entry
                    }
                }
            )
        }
    }

    fun deleteDraftEntry(entryId: String) {
        _state.update { current ->
            val remaining = current.entries.filterNot { it.id == entryId }
            current.copy(entries = remaining)
        }
        _events.tryEmit("Entry removed from Cash Book review queue")
    }

    fun acceptAndBookEntry(entryId: String, existingLedgers: List<LedgerAccount>) {
        val target = _state.value.entries.firstOrNull { it.id == entryId } ?: return
        if (target.status == CashBookEntryStatus.BOOKED || target.status == CashBookEntryStatus.BOOKING) return

        viewModelScope.launch {
            val ledgerCache = existingLedgers
                .associateBy { normalizeLedgerKey(it.name) }
                .toMutableMap()

            val result = bookSingleEntryInternal(target, ledgerCache)
            if (result != null) {
                val (voucherNo, createdLedger) = result
                val msg = if (createdLedger) {
                    "Created ledger '${target.ledgerName}' & booked $voucherNo"
                } else {
                    "Booked ${target.side.label} $voucherNo to '${target.ledgerName}'"
                }
                _events.tryEmit(msg)
            }
        }
    }

    fun acceptAndBookAllPending(existingLedgers: List<LedgerAccount>) {
        if (_state.value.isBatchBooking) return
        val pendingEntries = _state.value.entries.filter {
            it.status == CashBookEntryStatus.PENDING || it.status == CashBookEntryStatus.FAILED
        }
        if (pendingEntries.isEmpty()) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isBatchBooking = true,
                    batchProgressText = "Booking 0 of ${pendingEntries.size} entries…"
                )
            }

            // Maintain an up-to-date map so newly auto-created ledgers and running closing balances
            // stay 100% consistent if the same ledger appears multiple times on one Cash Book page.
            val ledgerCache = existingLedgers
                .associateBy { normalizeLedgerKey(it.name) }
                .toMutableMap()

            var booked = 0
            var ledgersCreated = 0
            var failed = 0

            try {
                pendingEntries.forEachIndexed { index, entry ->
                    _state.update {
                        it.copy(
                            batchProgressText = "Booking ${index + 1} of ${pendingEntries.size}: ${entry.ledgerName}…"
                        )
                    }
                    val outcome = bookSingleEntryInternal(entry, ledgerCache)
                    if (outcome != null) {
                        booked++
                        if (outcome.second) ledgersCreated++
                    } else {
                        failed++
                    }
                }
            } finally {
                _state.update { it.copy(isBatchBooking = false, batchProgressText = null) }
            }

            val summary = buildString {
                append("Booked $booked Cash Book ${if (booked == 1) "entry" else "entries"}")
                if (ledgersCreated > 0) {
                    append(" • Auto-created $ledgersCreated ${if (ledgersCreated == 1) "ledger" else "ledgers"}")
                }
                if (failed > 0) {
                    append(" • $failed failed (tap Retry)")
                }
            }
            _events.tryEmit(summary)
        }
    }

    /**
     * Books a single entry:
     * 1. Looks up the ledger in [ledgerCache] (case-insensitive trimmed match).
     * 2. If not available, creates it in Firestore first via [MastersRepository.createLedgerAndReturn].
     * 3. Posts the RECEIPT (Cr party) or PAYMENT (Dr party) voucher atomically updating the ledger's balance.
     * 4. Updates [ledgerCache] with the new closing balance for subsequent entries in a batch.
     *
     * Returns Pair(voucherNumber, wasLedgerAutoCreated) on success, or null on failure.
     */
    private suspend fun bookSingleEntryInternal(
        entry: CashBookDraftEntry,
        ledgerCache: MutableMap<String, LedgerAccount>
    ): Pair<String, Boolean>? {
        updateRow(entry.id) { it.copy(status = CashBookEntryStatus.BOOKING, errorMessage = null) }
        return try {
            val key = normalizeLedgerKey(entry.ledgerName)
            var ledger = ledgerCache[key]
            var createdNewLedger = false

            if (ledger == null) {
                ledger = repository.createLedgerAndReturn(
                    name = entry.ledgerName,
                    groupType = entry.suggestedLedgerGroup,
                    gstin = "",
                    openingBalanceCents = 0L,
                    balanceSide = entry.suggestedLedgerGroup.defaultSide,
                    contactPhone = "",
                    notes = "Auto-created from Cash Book (${entry.entryDate})"
                )
                ledgerCache[key] = ledger
                createdNewLedger = true
            }

            val voucherType = entry.voucherType()
            val entrySide = entry.partyEntrySide()
            val voucherNo = nextVoucherNumber(voucherType)
            val fullNarration = buildString {
                append("Cash Book (${if (entry.side == CashBookSide.RECEIPT) "Left/Receipt" else "Right/Payment"})")
                if (entry.narration.isNotBlank()) {
                    append(" — ")
                    append(entry.narration)
                }
            }.take(400)

            repository.postVoucher(
                voucherNumber = voucherNo,
                voucherType = voucherType,
                voucherDate = entry.entryDate,
                linkedLedger = ledger,
                manualLedgerName = ledger.name,
                entrySide = entrySide,
                amountCents = entry.amountCents,
                referenceNo = entry.referenceNo.ifBlank { "CASHBOOK" },
                narration = fullNarration
            )

            // Reflect updated closing balance in local batch cache
            val (updatedBal, updatedSide) = AccountingMath.applyEntry(
                currentBalanceCents = ledger.currentBalanceCents,
                currentSide = ledger.currentSideEnum(),
                entryAmountCents = entry.amountCents,
                entrySide = entrySide
            )
            ledgerCache[key] = ledger.copy(
                currentBalanceCents = updatedBal,
                currentBalanceType = updatedSide.name
            )

            updateRow(entry.id) {
                it.copy(
                    status = CashBookEntryStatus.BOOKED,
                    bookedVoucherNumber = voucherNo,
                    ledgerAutoCreated = createdNewLedger,
                    errorMessage = null
                )
            }
            voucherNo to createdNewLedger
        } catch (e: CancellationException) {
            updateRow(entry.id) { it.copy(status = CashBookEntryStatus.PENDING) }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to book cash book entry '${entry.ledgerName}'", e)
            updateRow(entry.id) {
                it.copy(
                    status = CashBookEntryStatus.FAILED,
                    errorMessage = e.localizedMessage ?: "Failed to book entry"
                )
            }
            null
        }
    }

    private fun updateRow(entryId: String, transform: (CashBookDraftEntry) -> CashBookDraftEntry) {
        _state.update { current ->
            current.copy(
                entries = current.entries.map { row ->
                    if (row.id == entryId) transform(row) else row
                }
            )
        }
    }

    private fun nextVoucherNumber(type: VoucherType): String {
        voucherSequenceCounter += 1
        val stamp = (System.currentTimeMillis() / 1000L) % 10_000L
        return "CB-${type.prefix}-$stamp-$voucherSequenceCounter".take(32)
    }

    private fun ExtractedCashBookEntry.toDraftEntry(): CashBookDraftEntry =
        CashBookDraftEntry(
            side = side,
            entryDate = entryDate,
            ledgerName = ledgerName,
            suggestedLedgerGroup = suggestedLedgerGroup,
            amountCents = amountCents,
            referenceNo = referenceNo,
            narration = narration,
            confidence = confidence
        )

    companion object {
        fun normalizeLedgerKey(name: String): String =
            name.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
