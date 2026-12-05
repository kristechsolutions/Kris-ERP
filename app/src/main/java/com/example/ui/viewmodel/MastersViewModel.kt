package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedGstCertificate
import com.example.ai.GstCertificateAiExtractor
import com.example.data.BalanceSide
import com.example.data.Godown
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.LedgerVoucher
import com.example.data.MastersRepository
import com.example.data.StockGroup
import com.example.data.StockUnit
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
import kotlinx.coroutines.launch

private const val TAG = "MastersViewModel"

sealed interface GstImportState {
    data object Idle : GstImportState
    data class Analyzing(
        val previewBitmap: Bitmap? = null,
        val statusMessage: String = "Reading GST certificate with Gemini AI…"
    ) : GstImportState

    data class AutoCreated(
        val extracted: ExtractedGstCertificate,
        val previewBitmap: Bitmap?,
        val createdLedgerName: String,
        val groupType: LedgerGroupType
    ) : GstImportState

    data class NeedsReview(
        val extracted: ExtractedGstCertificate,
        val previewBitmap: Bitmap?,
        val suggestedGroup: LedgerGroupType,
        val duplicateLedgerName: String? = null
    ) : GstImportState

    data class Error(
        val message: String,
        val previewBitmap: Bitmap? = null
    ) : GstImportState
}

class MastersViewModel(
    private val repository: MastersRepository,
    currentUserId: String,
    private val gstExtractor: GstCertificateAiExtractor = GstCertificateAiExtractor()
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _gstImportState = MutableStateFlow<GstImportState>(GstImportState.Idle)
    val gstImportState: StateFlow<GstImportState> = _gstImportState.asStateFlow()

    val stockGroups: StateFlow<UiState<List<StockGroup>>> = repository.observeStockGroups(currentUserId)
        .map<List<StockGroup>, UiState<List<StockGroup>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load stock groups")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val stockUnits: StateFlow<UiState<List<StockUnit>>> = repository.observeStockUnits(currentUserId)
        .map<List<StockUnit>, UiState<List<StockUnit>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load stock units")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val godowns: StateFlow<UiState<List<Godown>>> = repository.observeGodowns(currentUserId)
        .map<List<Godown>, UiState<List<Godown>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load godowns")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val ledgers: StateFlow<UiState<List<LedgerAccount>>> = repository.observeLedgers(currentUserId)
        .map<List<LedgerAccount>, UiState<List<LedgerAccount>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load ledgers")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val vouchers: StateFlow<UiState<List<LedgerVoucher>>> = repository.observeVouchers(currentUserId)
        .map<List<LedgerVoucher>, UiState<List<LedgerVoucher>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load vouchers")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    // --- GST CERTIFICATE AUTO-LEDGER IMPORT ---

    fun resetGstImportState() {
        _gstImportState.value = GstImportState.Idle
    }

    fun processGstCertificate(
        context: Context,
        uri: Uri,
        targetGroup: LedgerGroupType,
        autoSaveImmediately: Boolean
    ) {
        viewModelScope.launch {
            var preview: Bitmap? = null
            _gstImportState.value = GstImportState.Analyzing(
                previewBitmap = null,
                statusMessage = "Loading GST certificate document…"
            )
            try {
                val pages = gstExtractor.loadCertificateBitmaps(context.applicationContext, uri)
                preview = pages.firstOrNull()
                _gstImportState.value = GstImportState.Analyzing(
                    previewBitmap = preview,
                    statusMessage = "Fetching GSTIN, Legal/Trade Name & Address with AI…"
                )

                val extracted = gstExtractor.extractFromBitmaps(pages)
                val ledgerName = extracted.preferredLedgerName()

                if (!extracted.isValidGstCertificate || ledgerName.length < 2) {
                    val reason = extracted.summaryMessage.ifBlank {
                        "Could not read GSTIN or business name from this document. Please upload a clearer GST REG-06 PDF or photo."
                    }
                    _gstImportState.value = GstImportState.Error(reason, preview)
                    return@launch
                }

                val existingLedgers = (ledgers.value as? UiState.Success)?.data.orEmpty()
                val duplicate = extracted.gstin.takeIf { it.length >= 10 }?.let { cleanGstin ->
                    existingLedgers.firstOrNull { it.gstin.equals(cleanGstin, ignoreCase = true) }
                }

                if (autoSaveImmediately && duplicate == null) {
                    _gstImportState.value = GstImportState.Analyzing(
                        previewBitmap = preview,
                        statusMessage = "Auto-creating party ledger '$ledgerName'…"
                    )
                    repository.createLedger(
                        name = ledgerName,
                        groupType = targetGroup,
                        gstin = extracted.gstin,
                        openingBalanceCents = 0L,
                        balanceSide = targetGroup.defaultSide,
                        contactPhone = extracted.contactPhone,
                        notes = extracted.formattedLedgerNotes()
                    )
                    _gstImportState.value = GstImportState.AutoCreated(
                        extracted = extracted,
                        previewBitmap = preview,
                        createdLedgerName = ledgerName,
                        groupType = targetGroup
                    )
                    _events.tryEmit("Party ledger '$ledgerName' auto-created from GST certificate")
                } else {
                    _gstImportState.value = GstImportState.NeedsReview(
                        extracted = extracted,
                        previewBitmap = preview,
                        suggestedGroup = targetGroup,
                        duplicateLedgerName = duplicate?.name
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "GST certificate extraction timed out", e)
                _gstImportState.value = GstImportState.Error(
                    "Certificate analysis timed out. Please try again with a clearer scan.",
                    preview
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process GST certificate", e)
                _gstImportState.value = GstImportState.Error(
                    e.localizedMessage ?: "Failed to read GST certificate.",
                    preview
                )
            }
        }
    }

    fun saveReviewedGstLedger(
        extracted: ExtractedGstCertificate,
        previewBitmap: Bitmap?,
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) {
        viewModelScope.launch {
            _gstImportState.value = GstImportState.Analyzing(
                previewBitmap = previewBitmap,
                statusMessage = "Creating party ledger '$name'…"
            )
            try {
                repository.createLedger(
                    name = name,
                    groupType = groupType,
                    gstin = gstin,
                    openingBalanceCents = openingBalanceCents,
                    balanceSide = balanceSide,
                    contactPhone = contactPhone,
                    notes = notes
                )
                _gstImportState.value = GstImportState.AutoCreated(
                    extracted = extracted,
                    previewBitmap = previewBitmap,
                    createdLedgerName = name.trim(),
                    groupType = groupType
                )
                _events.tryEmit("Party ledger '${name.trim()}' created from GST certificate")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save reviewed GST ledger", e)
                _gstImportState.value = GstImportState.Error(
                    e.localizedMessage ?: "Failed to save party ledger.",
                    previewBitmap
                )
            }
        }
    }

    // --- STOCK GROUPS ---

    fun addStockGroup(
        name: String,
        parentGroup: String,
        hsnPrefix: String,
        defaultGstPercent: Int,
        notes: String
    ) = launchGuarded("Stock group created") {
        repository.createStockGroup(name, parentGroup, hsnPrefix, defaultGstPercent, notes)
    }

    fun updateStockGroup(
        groupId: String,
        name: String,
        parentGroup: String,
        hsnPrefix: String,
        defaultGstPercent: Int,
        notes: String
    ) = launchGuarded("Stock group updated") {
        repository.updateStockGroup(groupId, name, parentGroup, hsnPrefix, defaultGstPercent, notes)
    }

    fun deleteStockGroup(groupId: String) = launchGuarded("Stock group removed") {
        repository.deleteStockGroup(groupId)
    }

    // --- STOCK UNITS ---

    fun addStockUnit(
        symbol: String,
        formalName: String,
        uqcCode: String,
        decimalPlaces: Int
    ) = launchGuarded("Unit of measure created") {
        repository.createStockUnit(symbol, formalName, uqcCode, decimalPlaces)
    }

    fun updateStockUnit(
        unitId: String,
        symbol: String,
        formalName: String,
        uqcCode: String,
        decimalPlaces: Int
    ) = launchGuarded("Unit of measure updated") {
        repository.updateStockUnit(unitId, symbol, formalName, uqcCode, decimalPlaces)
    }

    fun deleteStockUnit(unitId: String) = launchGuarded("Unit of measure removed") {
        repository.deleteStockUnit(unitId)
    }

    // --- GODOWNS ---

    fun addGodown(
        code: String,
        name: String,
        location: String,
        managerName: String,
        capacityUnits: Int,
        notes: String
    ) = launchGuarded("Godown created") {
        repository.createGodown(code, name, location, managerName, capacityUnits, notes)
    }

    fun updateGodown(
        godownId: String,
        code: String,
        name: String,
        location: String,
        managerName: String,
        capacityUnits: Int,
        notes: String
    ) = launchGuarded("Godown updated") {
        repository.updateGodown(godownId, code, name, location, managerName, capacityUnits, notes)
    }

    fun deleteGodown(godownId: String) = launchGuarded("Godown removed") {
        repository.deleteGodown(godownId)
    }

    // --- LEDGERS ---

    fun addLedger(
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) = launchGuarded("Ledger account created") {
        repository.createLedger(name, groupType, gstin, openingBalanceCents, balanceSide, contactPhone, notes)
    }

    fun updateLedger(
        ledger: LedgerAccount,
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) = launchGuarded("Ledger account updated") {
        repository.updateLedger(ledger, name, groupType, gstin, openingBalanceCents, balanceSide, contactPhone, notes)
    }

    fun deleteLedger(ledgerId: String) = launchGuarded("Ledger account deleted") {
        repository.deleteLedger(ledgerId)
    }

    // --- VOUCHERS ---

    fun postVoucher(
        voucherNumber: String,
        voucherType: VoucherType,
        voucherDate: String,
        linkedLedger: LedgerAccount?,
        manualLedgerName: String,
        entrySide: BalanceSide,
        amountCents: Long,
        referenceNo: String,
        narration: String,
        contraLedger: LedgerAccount? = null
    ) = launchGuarded(
        if (contraLedger != null) "Double-entry voucher posted to both ledgers" else "Voucher posted & ledger updated"
    ) {
        repository.postVoucher(
            voucherNumber = voucherNumber,
            voucherType = voucherType,
            voucherDate = voucherDate,
            linkedLedger = linkedLedger,
            manualLedgerName = manualLedgerName,
            entrySide = entrySide,
            amountCents = amountCents,
            referenceNo = referenceNo,
            narration = narration,
            contraLedger = contraLedger,
            manualContraLedgerName = contraLedger?.name ?: ""
        )
    }

    fun deleteVoucher(voucherId: String) = launchGuarded("Voucher deleted") {
        repository.deleteVoucher(voucherId)
    }

    private fun launchGuarded(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _events.tryEmit(successMessage)
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Operation failed")
            }
        }
    }
}

