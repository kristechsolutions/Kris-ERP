package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BarcodeCategory
import com.example.data.BarcodeFormatType
import com.example.data.BarcodeRecord
import com.example.data.BarcodeStatus
import com.example.data.CrmActivity
import com.example.data.CrmActivityStatus
import com.example.data.CrmActivityType
import com.example.data.CrmCustomer
import com.example.data.CrmCustomerStatus
import com.example.data.CrmDeal
import com.example.data.CrmDealStage
import com.example.data.CrmIndustry
import com.example.data.CrmTier
import com.example.data.InventoryItem
import com.example.data.OpsCrmRepository
import com.example.data.ScanActionType
import com.example.data.ScanLog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OpsCrmViewModel(
    private val repository: OpsCrmRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val barcodes: StateFlow<UiState<List<BarcodeRecord>>> =
        repository.observeBarcodes(currentUserId).toUiState("Unable to load barcodes.")

    val scanLogs: StateFlow<UiState<List<ScanLog>>> =
        repository.observeScanLogs(currentUserId).toUiState("Unable to load scan history.")

    val crmCustomers: StateFlow<UiState<List<CrmCustomer>>> =
        repository.observeCrmCustomers(currentUserId).toUiState("Unable to load CRM customers.")

    val crmDeals: StateFlow<UiState<List<CrmDeal>>> =
        repository.observeCrmDeals(currentUserId).toUiState("Unable to load CRM deals.")

    val crmActivities: StateFlow<UiState<List<CrmActivity>>> =
        repository.observeCrmActivities(currentUserId).toUiState("Unable to load CRM activities.")

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).localizedMessage ?: fallbackMessage))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private fun emitOutcome(result: Result<*>, successMessage: String) {
        result.fold(
            onSuccess = { _events.tryEmit(successMessage) },
            onFailure = { e -> _events.tryEmit(e.localizedMessage ?: "Operation failed.") }
        )
    }

    // --- BARCODE ACTIONS ---

    fun addBarcode(
        codeValue: String,
        format: BarcodeFormatType,
        label: String,
        linkedInventoryId: String,
        linkedSku: String,
        category: BarcodeCategory,
        batchOrBin: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addBarcode(
                codeValue, format, label, linkedInventoryId, linkedSku, category, batchOrBin, notes
            )
            emitOutcome(res, "Barcode created")
        }
    }

    fun updateBarcode(
        barcodeId: String,
        codeValue: String,
        format: BarcodeFormatType,
        label: String,
        linkedInventoryId: String,
        linkedSku: String,
        category: BarcodeCategory,
        batchOrBin: String,
        status: BarcodeStatus,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateBarcode(
                barcodeId, codeValue, format, label, linkedInventoryId, linkedSku, category, batchOrBin, status, notes
            )
            emitOutcome(res, "Barcode updated")
        }
    }

    fun toggleBarcodeStatus(barcode: BarcodeRecord) {
        viewModelScope.launch {
            val next = if (barcode.statusEnum() == BarcodeStatus.ACTIVE) {
                BarcodeStatus.ARCHIVED
            } else {
                BarcodeStatus.ACTIVE
            }
            val res = repository.toggleBarcodeStatus(barcode.id, next)
            emitOutcome(res, "Barcode marked ${next.label}")
        }
    }

    fun deleteBarcode(barcodeId: String) {
        viewModelScope.launch {
            emitOutcome(repository.deleteBarcode(barcodeId), "Barcode deleted")
        }
    }

    // --- SCAN MANAGEMENT ACTIONS ---

    fun recordScan(
        codeValue: String,
        format: String,
        matchedBarcodeId: String,
        matchedInventoryItem: InventoryItem?,
        matchedLabel: String,
        actionType: ScanActionType,
        quantity: Int,
        operatorName: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.recordScanEvent(
                codeValue, format, matchedBarcodeId, matchedInventoryItem,
                matchedLabel, actionType, quantity, operatorName, notes
            )
            val msg = if (matchedInventoryItem != null && (actionType == ScanActionType.STOCK_IN || actionType == ScanActionType.STOCK_OUT)) {
                "Scan logged & inventory stock updated"
            } else {
                "Scan logged (${actionType.label})"
            }
            emitOutcome(res, msg)
        }
    }

    fun deleteScanLog(scanId: String) {
        viewModelScope.launch {
            emitOutcome(repository.deleteScanLog(scanId), "Scan entry removed")
        }
    }

    // --- CRM ACTIONS ---

    fun addCrmCustomer(
        accountName: String,
        contactName: String,
        email: String,
        phone: String,
        industry: CrmIndustry,
        tier: CrmTier,
        status: CrmCustomerStatus,
        lifetimeValueCents: Long,
        ownerName: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addCrmCustomer(
                accountName, contactName, email, phone, industry, tier, status, lifetimeValueCents, ownerName, notes
            )
            emitOutcome(res, "Customer account added")
        }
    }

    fun updateCrmCustomer(
        customerId: String,
        accountName: String,
        contactName: String,
        email: String,
        phone: String,
        industry: CrmIndustry,
        tier: CrmTier,
        status: CrmCustomerStatus,
        lifetimeValueCents: Long,
        ownerName: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateCrmCustomer(
                customerId, accountName, contactName, email, phone, industry, tier, status, lifetimeValueCents, ownerName, notes
            )
            emitOutcome(res, "Customer updated")
        }
    }

    fun deleteCrmCustomer(customerId: String) {
        viewModelScope.launch {
            emitOutcome(repository.deleteCrmCustomer(customerId), "Customer deleted")
        }
    }

    fun addCrmDeal(
        title: String,
        customerId: String,
        customerName: String,
        stage: CrmDealStage,
        valueCents: Long,
        probabilityPercent: Int,
        expectedCloseDate: String,
        ownerName: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addCrmDeal(
                title, customerId, customerName, stage, valueCents, probabilityPercent, expectedCloseDate, ownerName, notes
            )
            emitOutcome(res, "Deal added to pipeline")
        }
    }

    fun advanceDealStage(dealId: String, nextStage: CrmDealStage) {
        viewModelScope.launch {
            val res = repository.updateDealStage(dealId, nextStage)
            emitOutcome(res, "Deal moved to ${nextStage.label}")
        }
    }

    fun deleteCrmDeal(dealId: String) {
        viewModelScope.launch {
            emitOutcome(repository.deleteCrmDeal(dealId), "Deal removed")
        }
    }

    fun addCrmActivity(
        activityType: CrmActivityType,
        subject: String,
        relatedEntityName: String,
        dueDate: String,
        ownerName: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addCrmActivity(
                activityType, subject, relatedEntityName, dueDate, ownerName, notes
            )
            emitOutcome(res, "Activity scheduled")
        }
    }

    fun updateActivityStatus(activityId: String, status: CrmActivityStatus) {
        viewModelScope.launch {
            val res = repository.updateCrmActivityStatus(activityId, status)
            emitOutcome(res, "Activity marked ${status.label}")
        }
    }

    fun deleteCrmActivity(activityId: String) {
        viewModelScope.launch {
            emitOutcome(repository.deleteCrmActivity(activityId), "Activity deleted")
        }
    }
}
