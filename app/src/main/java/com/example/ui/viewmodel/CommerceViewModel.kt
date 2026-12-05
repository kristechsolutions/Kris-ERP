package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BalanceSide
import com.example.data.BusinessSettings
import com.example.data.CommerceHelpers
import com.example.data.CommerceRepository
import com.example.data.HrmsFormatters
import com.example.data.InventoryCategory
import com.example.data.InventoryItem
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerGroupType
import com.example.data.MastersRepository
import com.example.data.OrderStatus
import com.example.data.Quotation
import com.example.data.QuotationStatus
import com.example.data.SalesOrder
import com.example.data.VoucherType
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

class CommerceViewModel(
    private val repository: CommerceRepository,
    currentUserId: String,
    private val mastersRepository: MastersRepository? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val inventory: StateFlow<UiState<List<InventoryItem>>> =
        repository.observeInventory(currentUserId).toUiState("inventory")

    val quotations: StateFlow<UiState<List<Quotation>>> =
        repository.observeQuotations(currentUserId).toUiState("quotations")

    val orders: StateFlow<UiState<List<SalesOrder>>> =
        repository.observeOrders(currentUserId).toUiState("orders")

    val invoices: StateFlow<UiState<List<Invoice>>> =
        repository.observeInvoices(currentUserId).toUiState("invoices")

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun emitFeedback(result: Result<Unit>, successMessage: String) {
        result.fold(
            onSuccess = { _events.tryEmit(successMessage) },
            onFailure = { err ->
                _events.tryEmit(err.localizedMessage ?: "Operation failed. Please try again.")
            }
        )
    }

    // --- INVENTORY ---

    fun addInventoryItem(
        sku: String,
        name: String,
        category: InventoryCategory,
        unitPriceCents: Long,
        quantityOnHand: Long,
        reorderLevel: Long,
        unitLabel: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addInventoryItem(
                sku, name, category, unitPriceCents, quantityOnHand, reorderLevel, unitLabel, notes
            )
            emitFeedback(res, "Added $name to inventory")
        }
    }

    fun updateInventoryItem(
        itemId: String,
        sku: String,
        name: String,
        category: InventoryCategory,
        unitPriceCents: Long,
        quantityOnHand: Long,
        reorderLevel: Long,
        unitLabel: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateInventoryItem(
                itemId, sku, name, category, unitPriceCents, quantityOnHand, reorderLevel, unitLabel, notes
            )
            emitFeedback(res, "Updated $name")
        }
    }

    fun adjustInventoryStock(item: InventoryItem, delta: Long) {
        val nextQty = (item.quantityOnHand + delta).coerceAtLeast(0L)
        if (nextQty == item.quantityOnHand) return
        viewModelScope.launch {
            val res = repository.adjustInventoryStock(item.id, nextQty, item.reorderLevel)
            emitFeedback(res, "${item.sku} stock updated to $nextQty ${item.unitLabel}")
        }
    }

    fun deleteInventoryItem(itemId: String, name: String) {
        viewModelScope.launch {
            val res = repository.deleteInventoryItem(itemId)
            emitFeedback(res, "Removed $name from inventory")
        }
    }

    // --- QUOTATIONS ---

    fun addQuotation(
        quoteNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        subtotalCents: Long,
        taxCents: Long,
        discountCents: Long,
        validUntil: String,
        status: QuotationStatus,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addQuotation(
                quoteNumber, customerName, companyName, itemSummary,
                subtotalCents, taxCents, discountCents, validUntil, status, notes
            )
            emitFeedback(res, "Created quotation $quoteNumber")
        }
    }

    fun updateQuotationStatus(quotationId: String, quoteNumber: String, status: QuotationStatus) {
        viewModelScope.launch {
            val res = repository.updateQuotationStatus(quotationId, status)
            emitFeedback(res, "$quoteNumber marked as ${status.label}")
        }
    }

    fun convertQuotationToOrder(quotation: Quotation) {
        val currentCount = (orders.value as? UiState.Success)?.data?.size ?: 0
        val orderCode = CommerceHelpers.generateCode("ORD", currentCount)
        viewModelScope.launch {
            val res = repository.convertQuotationToOrder(quotation, orderCode)
            emitFeedback(res, "Converted ${quotation.quoteNumber} → $orderCode")
        }
    }

    fun deleteQuotation(quotationId: String, quoteNumber: String) {
        viewModelScope.launch {
            val res = repository.deleteQuotation(quotationId)
            emitFeedback(res, "Deleted quotation $quoteNumber")
        }
    }

    // --- ORDERS ---

    fun addSalesOrder(
        orderNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        itemCount: Long,
        totalCents: Long,
        orderDate: String,
        status: OrderStatus,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addSalesOrder(
                orderNumber, customerName, companyName, itemSummary,
                itemCount, totalCents, orderDate, status, notes
            )
            emitFeedback(res, "Created order $orderNumber")
        }
    }

    fun updateOrderStatus(orderId: String, orderNumber: String, status: OrderStatus) {
        viewModelScope.launch {
            val res = repository.updateOrderStatus(orderId, status)
            emitFeedback(res, "$orderNumber marked as ${status.label}")
        }
    }

    fun generateInvoiceFromOrder(order: SalesOrder) {
        val currentCount = (invoices.value as? UiState.Success)?.data?.size ?: 0
        val invoiceCode = CommerceHelpers.generateCode("INV", currentCount)
        val dueDate = CommerceHelpers.dateOffsetDays(30)
        viewModelScope.launch {
            val res = repository.createInvoiceFromOrder(order, invoiceCode, dueDate)
            emitFeedback(res, "Generated invoice $invoiceCode from ${order.orderNumber}")
        }
    }

    fun deleteSalesOrder(orderId: String, orderNumber: String) {
        viewModelScope.launch {
            val res = repository.deleteSalesOrder(orderId)
            emitFeedback(res, "Deleted order $orderNumber")
        }
    }

    // --- INVOICES ---

    fun addInvoice(
        invoiceNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        subtotalCents: Long,
        taxCents: Long,
        issueDate: String,
        dueDate: String,
        status: InvoiceStatus,
        notes: String,
        partyGstin: String = "",
        hsnCode: String = "",
        cgstCents: Long = 0L,
        sgstCents: Long = 0L,
        igstCents: Long = 0L,
        settings: BusinessSettings = BusinessSettings(),
        existingLedgers: List<LedgerAccount> = emptyList()
    ) {
        viewModelScope.launch {
            val res = repository.addInvoice(
                invoiceNumber = invoiceNumber,
                customerName = customerName,
                companyName = companyName,
                itemSummary = itemSummary,
                subtotalCents = subtotalCents,
                taxCents = taxCents,
                issueDate = issueDate,
                dueDate = dueDate,
                status = status,
                notes = notes,
                partyGstin = partyGstin,
                hsnCode = hsnCode,
                cgstCents = cgstCents,
                sgstCents = sgstCents,
                igstCents = igstCents
            )
            res.fold(
                onSuccess = {
                    val extras = mutableListOf<String>()
                    val totalCents = subtotalCents + taxCents
                    if (status == InvoiceStatus.SENT && settings.autoPostToLedger && mastersRepository != null && totalCents > 0L) {
                        runCatching {
                            val partyName = companyName.ifBlank { customerName }.trim()
                            val debtor = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = partyName,
                                group = LedgerGroupType.SUNDRY_DEBTORS,
                                gstin = partyGstin
                            )
                            val salesLedger = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = "Sales Account",
                                group = LedgerGroupType.SALES_ACCOUNT,
                                gstin = ""
                            )
                            mastersRepository.postVoucher(
                                voucherNumber = "SLS-${invoiceNumber.takeLast(8)}".take(32),
                                voucherType = VoucherType.SALES,
                                voucherDate = issueDate.ifBlank { HrmsFormatters.todayDateKey() },
                                linkedLedger = debtor,
                                manualLedgerName = debtor.name,
                                entrySide = BalanceSide.DR,
                                amountCents = totalCents,
                                referenceNo = invoiceNumber,
                                narration = "Sales Invoice $invoiceNumber: $itemSummary".take(400),
                                contraLedger = salesLedger,
                                manualContraLedgerName = salesLedger.name
                            )
                            extras.add("posted to ledger")
                        }
                    }

                    if (status == InvoiceStatus.SENT && settings.autoAdjustStock) {
                        val currentInv = (inventory.value as? UiState.Success)?.data.orEmpty()
                        val matched = currentInv.firstOrNull { item ->
                            item.name.length >= 3 && itemSummary.contains(item.name, ignoreCase = true) ||
                                (item.sku.length >= 2 && itemSummary.contains(item.sku, ignoreCase = true))
                        }
                        if (matched != null && matched.quantityOnHand > 0L) {
                            val qtyRegex = Regex("(\\d+)\\s*[xX]\\s*${Regex.escape(matched.name)}", RegexOption.IGNORE_CASE)
                            val qtyToDeduct = qtyRegex.find(itemSummary)?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceIn(1L, matched.quantityOnHand) ?: 1L
                            repository.adjustInventoryStock(
                                itemId = matched.id,
                                newQuantity = (matched.quantityOnHand - qtyToDeduct).coerceAtLeast(0L),
                                reorderLevel = matched.reorderLevel
                            )
                            extras.add("-$qtyToDeduct ${matched.unitLabel} stock")
                        }
                    }
                    val suffix = if (extras.isNotEmpty()) " (${extras.joinToString(", ")})" else ""
                    _events.tryEmit("Created invoice $invoiceNumber$suffix")
                },
                onFailure = { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to create invoice")
                }
            )
        }
    }

    fun recordInvoicePayment(
        invoice: Invoice,
        paymentCents: Long,
        paymentAccountLedger: LedgerAccount?,
        settings: BusinessSettings,
        existingLedgers: List<LedgerAccount>
    ) {
        viewModelScope.launch {
            if (paymentCents <= 0L) {
                _events.tryEmit("Enter a payment amount greater than zero")
                return@launch
            }
            val newPaid = (invoice.effectivePaidCents() + paymentCents).coerceAtMost(invoice.totalCents)
            val res = repository.recordInvoicePayment(invoice.id, newPaid, invoice.totalCents)
            res.fold(
                onSuccess = {
                    if (settings.autoPostToLedger && mastersRepository != null) {
                        runCatching {
                            val partyName = invoice.companyName.ifBlank { invoice.customerName }.trim()
                            val debtor = findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = partyName,
                                group = LedgerGroupType.SUNDRY_DEBTORS,
                                gstin = invoice.partyGstin
                            )
                            val bankOrCash = paymentAccountLedger ?: existingLedgers.firstOrNull {
                                it.groupEnum() == LedgerGroupType.BANK_ACCOUNT || it.groupEnum() == LedgerGroupType.CASH_IN_HAND
                            } ?: findOrCreateLedger(
                                existingLedgers = existingLedgers,
                                targetName = "Cash Account",
                                group = LedgerGroupType.CASH_IN_HAND,
                                gstin = ""
                            )
                            mastersRepository.postVoucher(
                                voucherNumber = "RCP-${System.currentTimeMillis() % 100000}",
                                voucherType = VoucherType.RECEIPT,
                                voucherDate = HrmsFormatters.todayDateKey(),
                                linkedLedger = debtor,
                                manualLedgerName = debtor.name,
                                entrySide = BalanceSide.CR,
                                amountCents = paymentCents,
                                referenceNo = invoice.invoiceNumber,
                                narration = "Payment received against ${invoice.invoiceNumber} into ${bankOrCash.name}",
                                contraLedger = bankOrCash,
                                manualContraLedgerName = bankOrCash.name
                            )
                        }
                    }
                    _events.tryEmit("Recorded ${HrmsFormatters.formatCurrencyCents(paymentCents)} on ${invoice.invoiceNumber}")
                },
                onFailure = { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to record payment")
                }
            )
        }
    }

    fun updateInvoiceStatus(invoiceId: String, invoiceNumber: String, status: InvoiceStatus) {
        viewModelScope.launch {
            val res = repository.updateInvoiceStatus(invoiceId, status)
            emitFeedback(res, "$invoiceNumber marked as ${status.label}")
        }
    }

    fun deleteInvoice(invoiceId: String, invoiceNumber: String) {
        viewModelScope.launch {
            val res = repository.deleteInvoice(invoiceId)
            emitFeedback(res, "Deleted invoice $invoiceNumber")
        }
    }

    private suspend fun findOrCreateLedger(
        existingLedgers: List<LedgerAccount>,
        targetName: String,
        group: LedgerGroupType,
        gstin: String
    ): LedgerAccount {
        val clean = targetName.trim()
        val found = existingLedgers.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: existingLedgers.firstOrNull { gstin.length == 15 && it.gstin.equals(gstin, ignoreCase = true) }
        if (found != null) return found
        return mastersRepository!!.createLedgerAndReturn(
            name = clean,
            groupType = group,
            gstin = gstin,
            openingBalanceCents = 0L,
            balanceSide = group.defaultSide,
            contactPhone = "",
            notes = "Auto-created from Invoice posting"
        )
    }

    private companion object {
        const val TAG = "CommerceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
