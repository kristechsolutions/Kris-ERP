package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedPurchaseBill
import com.example.ai.PurchaseBillAiExtractor
import com.example.data.BalanceSide
import com.example.data.BusinessSettings
import com.example.data.CommerceRepository
import com.example.data.CreditDebitNote
import com.example.data.ErpBusinessRepository
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.MastersRepository
import com.example.data.NoteStatus
import com.example.data.NoteType
import com.example.data.PurchaseBill
import com.example.data.PurchaseCategory
import com.example.data.VoucherType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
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
import kotlinx.coroutines.launch

data class PurchaseBillScanUiState(
    val isScanning: Boolean = false,
    val extractedBill: ExtractedPurchaseBill? = null,
    val errorMessage: String? = null
)

class ErpSuiteViewModel(
    private val erpRepository: ErpBusinessRepository,
    private val mastersRepository: MastersRepository,
    private val commerceRepository: CommerceRepository,
    currentUserId: String,
    private val billExtractor: PurchaseBillAiExtractor = PurchaseBillAiExtractor()
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val businessSettings: StateFlow<BusinessSettings> =
        erpRepository.observeBusinessSettings(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(ERP_VM_TAG, "Error observing business settings", error)
                emit(BusinessSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = BusinessSettings(userId = currentUserId)
            )

    val purchaseBills: StateFlow<UiState<List<PurchaseBill>>> =
        erpRepository.observePurchaseBills(currentUserId).toUiState("purchaseBills")

    val creditDebitNotes: StateFlow<UiState<List<CreditDebitNote>>> =
        erpRepository.observeCreditDebitNotes(currentUserId).toUiState("creditDebitNotes")

    private val _billScanState = MutableStateFlow(PurchaseBillScanUiState())
    val billScanState: StateFlow<PurchaseBillScanUiState> = _billScanState.asStateFlow()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(ERP_VM_TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    // --- BUSINESS SETTINGS ---

    fun saveBusinessSettings(settings: BusinessSettings) {
        viewModelScope.launch {
            erpRepository.saveBusinessSettings(settings).fold(
                onSuccess = { _events.tryEmit("Business & GST settings saved") },
                onFailure = { err -> _events.tryEmit(err.localizedMessage ?: "Could not save settings") }
            )
        }
    }

    // --- AI PURCHASE BILL SCANNER ---

    fun scanPurchaseBillDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            _billScanState.value = PurchaseBillScanUiState(isScanning = true)
            billExtractor.extractFromUri(context, uri).fold(
                onSuccess = { extracted ->
                    _billScanState.value = PurchaseBillScanUiState(
                        isScanning = false,
                        extractedBill = extracted,
                        errorMessage = if (!extracted.isValidBill) {
                            "Document may not be a standard supplier bill — please review fields before booking."
                        } else null
                    )
                },
                onFailure = { err ->
                    _billScanState.value = PurchaseBillScanUiState(
                        isScanning = false,
                        errorMessage = err.localizedMessage ?: "Failed to scan supplier bill"
                    )
                }
            )
        }
    }

    fun clearScannedBill() {
        _billScanState.value = PurchaseBillScanUiState()
    }

    // --- PURCHASE BILLS WITH AUTO-POSTING & STOCK SYNC ---

    fun savePurchaseBill(
        billNumber: String,
        vendorName: String,
        vendorGstin: String,
        billDate: String,
        dueDate: String,
        itemSummary: String,
        hsnCode: String,
        taxableCents: Long,
        cgstCents: Long,
        sgstCents: Long,
        igstCents: Long,
        paidAmountCents: Long,
        category: PurchaseCategory,
        itcEligible: Boolean,
        notes: String,
        existingLedgers: List<LedgerAccount>,
        existingInventory: List<InventoryItem>,
        stockInItemId: String? = null,
        stockInQuantity: Long = 0L
    ) {
        viewModelScope.launch {
            val settings = businessSettings.value
            val totalCents = taxableCents + cgstCents + sgstCents + igstCents
            val shouldPost = settings.autoPostToLedger

            val res = erpRepository.addPurchaseBill(
                billNumber = billNumber,
                vendorName = vendorName,
                vendorGstin = vendorGstin,
                billDate = billDate,
                dueDate = dueDate,
                itemSummary = itemSummary,
                hsnCode = hsnCode,
                taxableCents = taxableCents,
                cgstCents = cgstCents,
                sgstCents = sgstCents,
                igstCents = igstCents,
                paidAmountCents = paidAmountCents,
                category = category,
                itcEligible = itcEligible,
                postedToLedger = shouldPost,
                notes = notes
            )

            res.fold(
                onSuccess = {
                    val extras = mutableListOf<String>()
                    if (shouldPost) {
                        runCatching {
                            val vendorLedger = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = vendorName.trim(),
                                group = LedgerGroupType.SUNDRY_CREDITORS,
                                gstin = vendorGstin.trim()
                            )
                            val purchaseLedgerName = when (category) {
                                PurchaseCategory.INVENTORY_PURCHASE, PurchaseCategory.RAW_MATERIAL -> "Purchase Account"
                                PurchaseCategory.DIRECT_EXPENSE -> "Direct Expenses"
                                PurchaseCategory.INDIRECT_EXPENSE -> "Indirect Expenses"
                                PurchaseCategory.ASSET -> "Fixed Assets"
                            }
                            val expenseLedger = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = purchaseLedgerName,
                                group = category.ledgerGroup,
                                gstin = ""
                            )
                            mastersRepository.postVoucher(
                                voucherNumber = "PUR-${billNumber.takeLast(8)}".take(32),
                                voucherType = VoucherType.PURCHASE,
                                voucherDate = billDate.ifBlank { HrmsFormatters.todayDateKey() },
                                linkedLedger = expenseLedger,
                                manualLedgerName = expenseLedger.name,
                                entrySide = BalanceSide.DR,
                                amountCents = totalCents,
                                referenceNo = billNumber.take(60),
                                narration = "Purchase bill from $vendorName: $itemSummary".take(400),
                                contraLedger = vendorLedger,
                                manualContraLedgerName = vendorLedger.name
                            )
                            extras.add("posted to ledger")
                        }
                    }

                    if (settings.autoAdjustStock && !stockInItemId.isNullOrBlank() && stockInQuantity > 0L) {
                        val item = existingInventory.firstOrNull { it.id == stockInItemId }
                        if (item != null) {
                            commerceRepository.adjustInventoryStock(
                                itemId = item.id,
                                newQuantity = item.quantityOnHand + stockInQuantity,
                                reorderLevel = item.reorderLevel
                            )
                            extras.add("+${stockInQuantity} ${item.unitLabel} stocked in")
                        }
                    }

                    _billScanState.value = PurchaseBillScanUiState()
                    val suffix = if (extras.isNotEmpty()) " (${extras.joinToString(", ")})" else ""
                    _events.tryEmit("Saved bill $billNumber$suffix")
                },
                onFailure = { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not save purchase bill")
                }
            )
        }
    }

    fun recordPurchaseBillPayment(
        bill: PurchaseBill,
        paymentCents: Long,
        paymentModeLedger: LedgerAccount?,
        existingLedgers: List<LedgerAccount>
    ) {
        viewModelScope.launch {
            if (paymentCents <= 0L) {
                _events.tryEmit("Enter a valid payment amount")
                return@launch
            }
            val newPaid = (bill.paidAmountCents + paymentCents).coerceAtMost(bill.totalCents)
            erpRepository.recordPurchasePayment(bill.id, newPaid, bill.totalCents).fold(
                onSuccess = {
                    if (businessSettings.value.autoPostToLedger) {
                        runCatching {
                            val vendorLedger = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = bill.vendorName,
                                group = LedgerGroupType.SUNDRY_CREDITORS,
                                gstin = bill.vendorGstin
                            )
                            val bankOrCash = paymentModeLedger ?: existingLedgers.firstOrNull {
                                it.groupEnum() == LedgerGroupType.BANK_ACCOUNT || it.groupEnum() == LedgerGroupType.CASH_IN_HAND
                            } ?: findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = "Cash Account",
                                group = LedgerGroupType.CASH_IN_HAND,
                                gstin = ""
                            )
                            mastersRepository.postVoucher(
                                voucherNumber = "PAY-${System.currentTimeMillis() % 100000}",
                                voucherType = VoucherType.PAYMENT,
                                voucherDate = HrmsFormatters.todayDateKey(),
                                linkedLedger = vendorLedger,
                                manualLedgerName = vendorLedger.name,
                                entrySide = BalanceSide.DR,
                                amountCents = paymentCents,
                                referenceNo = bill.billNumber,
                                narration = "Vendor payment against ${bill.billNumber} via ${bankOrCash.name}",
                                contraLedger = bankOrCash,
                                manualContraLedgerName = bankOrCash.name
                            )
                        }
                    }
                    _events.tryEmit("Recorded ${HrmsFormatters.formatCurrencyCents(paymentCents)} payment for ${bill.billNumber}")
                },
                onFailure = { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to record vendor payment")
                }
            )
        }
    }

    fun deletePurchaseBill(bill: PurchaseBill) {
        viewModelScope.launch {
            erpRepository.deletePurchaseBill(bill.id).fold(
                onSuccess = { _events.tryEmit("Deleted bill ${bill.billNumber}") },
                onFailure = { err -> _events.tryEmit(err.localizedMessage ?: "Failed to delete bill") }
            )
        }
    }

    // --- CREDIT & DEBIT NOTES ---

    fun addCreditDebitNote(
        noteNumber: String,
        noteType: NoteType,
        partyName: String,
        partyGstin: String,
        originalDocNumber: String,
        noteDate: String,
        reason: String,
        taxableCents: Long,
        taxCents: Long,
        notes: String,
        existingLedgers: List<LedgerAccount>
    ) {
        viewModelScope.launch {
            val totalCents = taxableCents + taxCents
            erpRepository.addCreditDebitNote(
                noteNumber = noteNumber,
                noteType = noteType,
                partyName = partyName,
                partyGstin = partyGstin,
                originalDocNumber = originalDocNumber,
                noteDate = noteDate,
                reason = reason,
                taxableCents = taxableCents,
                taxCents = taxCents,
                notes = notes
            ).fold(
                onSuccess = {
                    if (businessSettings.value.autoPostToLedger) {
                        runCatching {
                            val isCredit = noteType == NoteType.CREDIT_NOTE
                            val partyGroup = if (isCredit) LedgerGroupType.SUNDRY_DEBTORS else LedgerGroupType.SUNDRY_CREDITORS
                            val partyLedger = findOrCreateLedger(existingLedgers, partyName.trim(), partyGroup, partyGstin.trim())
                            val contraName = if (isCredit) "Sales Return A/c" else "Purchase Return A/c"
                            val contraGroup = if (isCredit) LedgerGroupType.SALES_ACCOUNT else LedgerGroupType.PURCHASE_ACCOUNT
                            val contraLedger = findOrCreateLedger(existingLedgers, contraName, contraGroup, "")
                            // Credit Note reduces Sundry Debtor (Cr Party, Dr Sales Return)
                            // Debit Note reduces Sundry Creditor (Dr Party, Cr Purchase Return)
                            mastersRepository.postVoucher(
                                voucherNumber = noteNumber.take(32),
                                voucherType = VoucherType.JOURNAL,
                                voucherDate = noteDate.ifBlank { HrmsFormatters.todayDateKey() },
                                linkedLedger = partyLedger,
                                manualLedgerName = partyLedger.name,
                                entrySide = if (isCredit) BalanceSide.CR else BalanceSide.DR,
                                amountCents = totalCents,
                                referenceNo = originalDocNumber.ifBlank { noteNumber },
                                narration = "${noteType.shortLabel}: $reason".take(400),
                                contraLedger = contraLedger,
                                manualContraLedgerName = contraLedger.name
                            )
                        }
                    }
                    _events.tryEmit("Issued ${noteType.shortLabel} $noteNumber")
                },
                onFailure = { err -> _events.tryEmit(err.localizedMessage ?: "Failed to issue note") }
            )
        }
    }

    fun markNoteAdjusted(note: CreditDebitNote) {
        viewModelScope.launch {
            erpRepository.updateCreditDebitNoteStatus(note.id, NoteStatus.ADJUSTED, note.notes).fold(
                onSuccess = { _events.tryEmit("Marked ${note.noteNumber} as Adjusted") },
                onFailure = { err -> _events.tryEmit(err.localizedMessage ?: "Failed to update note") }
            )
        }
    }

    fun deleteNote(note: CreditDebitNote) {
        viewModelScope.launch {
            erpRepository.deleteCreditDebitNote(note.id).fold(
                onSuccess = { _events.tryEmit("Deleted ${note.noteNumber}") },
                onFailure = { err -> _events.tryEmit(err.localizedMessage ?: "Failed to delete note") }
            )
        }
    }

    private suspend fun findOrCreateLedger(
        existingLedgers: List<LedgerAccount>,
        targetName: String,
        group: LedgerGroupType,
        gstin: String
    ): LedgerAccount {
        val normalized = targetName.trim()
        val matched = existingLedgers.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            ?: existingLedgers.firstOrNull { gstin.length == 15 && it.gstin.equals(gstin, ignoreCase = true) }
        if (matched != null) return matched
        return mastersRepository.createLedgerAndReturn(
            name = normalized,
            groupType = group,
            gstin = gstin,
            openingBalanceCents = 0L,
            balanceSide = group.defaultSide,
            contactPhone = "",
            notes = "Auto-created from ERP posting"
        )
    }

    companion object {
        private const val ERP_VM_TAG = "ErpSuiteViewModel"
    }
}
