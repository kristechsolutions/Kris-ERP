package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CommerceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun logFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- REAL-TIME OBSERVATION FLOWS ---

    fun observeInventory(userId: String): Flow<List<InventoryItem>> = flow {
        val path = "users/$userId/inventory"
        emitAll(
            userDoc(userId).collection("inventory")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InventoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeQuotations(userId: String): Flow<List<Quotation>> = flow {
        val path = "users/$userId/quotations"
        emitAll(
            userDoc(userId).collection("quotations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Quotation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeOrders(userId: String): Flow<List<SalesOrder>> = flow {
        val path = "users/$userId/orders"
        emitAll(
            userDoc(userId).collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SalesOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
        val path = "users/$userId/invoices"
        emitAll(
            userDoc(userId).collection("invoices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Invoice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    // --- INVENTORY CRUD ---

    suspend fun addInventoryItem(
        sku: String,
        name: String,
        category: InventoryCategory,
        unitPriceCents: Long,
        quantityOnHand: Long,
        reorderLevel: Long,
        unitLabel: String,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory"
        return try {
            val uid = requireUserId()
            val cleanSku = sku.trim().uppercase()
            val cleanName = name.trim()
            val cleanUnit = unitLabel.trim().ifBlank { "pcs" }
            val cleanNotes = notes.trim().take(300)

            require(cleanSku.length in 2..32) { "SKU must be 2 to 32 characters." }
            require(cleanName.length in 2..100) { "Item name must be 2 to 100 characters." }
            require(unitPriceCents in 0L..10_000_000_000L) { "Unit price is out of range." }
            require(quantityOnHand in 0L..1_000_000L) { "Quantity must be between 0 and 1,000,000." }
            require(reorderLevel in 0L..1_000_000L) { "Reorder level must be between 0 and 1,000,000." }
            require(cleanUnit.length in 1..20) { "Unit label must be 1 to 20 characters." }

            val status = InventoryStatus.compute(quantityOnHand, reorderLevel)
            val docRef = userDoc(uid).collection("inventory").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "sku" to cleanSku,
                    "name" to cleanName,
                    "category" to category.name,
                    "unitPriceCents" to unitPriceCents,
                    "quantityOnHand" to quantityOnHand,
                    "reorderLevel" to reorderLevel,
                    "unitLabel" to cleanUnit,
                    "status" to status.name,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInventoryItem(
        itemId: String,
        sku: String,
        name: String,
        category: InventoryCategory,
        unitPriceCents: Long,
        quantityOnHand: Long,
        reorderLevel: Long,
        unitLabel: String,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            val cleanSku = sku.trim().uppercase()
            val cleanName = name.trim()
            val cleanUnit = unitLabel.trim().ifBlank { "pcs" }
            val cleanNotes = notes.trim().take(300)

            require(cleanSku.length in 2..32) { "SKU must be 2 to 32 characters." }
            require(cleanName.length in 2..100) { "Item name must be 2 to 100 characters." }
            require(unitPriceCents in 0L..10_000_000_000L) { "Unit price is out of range." }
            require(quantityOnHand in 0L..1_000_000L) { "Quantity must be between 0 and 1,000,000." }
            require(reorderLevel in 0L..1_000_000L) { "Reorder level must be between 0 and 1,000,000." }
            require(cleanUnit.length in 1..20) { "Unit label must be 1 to 20 characters." }

            val status = InventoryStatus.compute(quantityOnHand, reorderLevel)
            val docRef = userDoc(uid).collection("inventory").document(itemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "sku" to cleanSku,
                    "name" to cleanName,
                    "category" to category.name,
                    "unitPriceCents" to unitPriceCents,
                    "quantityOnHand" to quantityOnHand,
                    "reorderLevel" to reorderLevel,
                    "unitLabel" to cleanUnit,
                    "status" to status.name,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryStock(
        itemId: String,
        newQuantity: Long,
        reorderLevel: Long
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            val safeQty = newQuantity.coerceIn(0L, 1_000_000L)
            val nextStatus = InventoryStatus.compute(safeQty, reorderLevel)

            val docRef = userDoc(uid).collection("inventory").document(itemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "quantityOnHand" to safeQty,
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            val docRef = userDoc(uid).collection("inventory").document(itemId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUOTATION CRUD ---

    suspend fun addQuotation(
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotations"
        return try {
            val uid = requireUserId()
            val cleanCode = quoteNumber.trim()
            val cleanCustomer = customerName.trim()
            val cleanCompany = companyName.trim()
            val cleanSummary = itemSummary.trim()
            val cleanValidUntil = validUntil.trim()
            val cleanNotes = notes.trim().take(400)
            val totalCents = subtotalCents + taxCents - discountCents
            val safeStatus = if (status == QuotationStatus.SENT) QuotationStatus.SENT else QuotationStatus.DRAFT

            require(cleanCode.length in 2..32) { "Quote number must be 2 to 32 characters." }
            require(cleanCustomer.length in 2..80) { "Customer name must be 2 to 80 characters." }
            require(cleanCompany.length in 1..80) { "Company name must be 1 to 80 characters." }
            require(cleanSummary.length in 2..240) { "Item summary must be 2 to 240 characters." }
            require(subtotalCents in 0L..10_000_000_000L) { "Subtotal is out of range." }
            require(taxCents in 0L..5_000_000_000L) { "Tax is out of range." }
            require(discountCents in 0L..5_000_000_000L) { "Discount is out of range." }
            require(totalCents in 0L..15_000_000_000L) { "Total cannot be negative." }
            require(cleanValidUntil.length in 8..20) { "Valid until date must be YYYY-MM-DD." }

            val docRef = userDoc(uid).collection("quotations").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "quoteNumber" to cleanCode,
                    "customerName" to cleanCustomer,
                    "companyName" to cleanCompany,
                    "itemSummary" to cleanSummary,
                    "subtotalCents" to subtotalCents,
                    "taxCents" to taxCents,
                    "discountCents" to discountCents,
                    "totalCents" to totalCents,
                    "validUntil" to cleanValidUntil,
                    "status" to safeStatus.name,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateQuotationStatus(
        quotationId: String,
        status: QuotationStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotations/$quotationId"
        return try {
            val uid = requireUserId()
            require(quotationId.isNotBlank()) { "Quotation ID is required." }
            val docRef = userDoc(uid).collection("quotations").document(quotationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun convertQuotationToOrder(
        quotation: Quotation,
        orderNumber: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            require(quotation.id.isNotBlank()) { "Quotation ID is required." }
            val orderRef = userDoc(uid).collection("orders").document()
            val quoteRef = userDoc(uid).collection("quotations").document(quotation.id)
            path = orderRef.path

            val batch = db.batch()
            batch.set(
                orderRef,
                mapOf(
                    "userId" to uid,
                    "orderNumber" to orderNumber.trim().take(32),
                    "quotationId" to quotation.id,
                    "customerName" to quotation.customerName,
                    "companyName" to quotation.companyName,
                    "itemSummary" to quotation.itemSummary,
                    "itemCount" to 1L,
                    "totalCents" to quotation.totalCents,
                    "orderDate" to HrmsFormatters.todayDateKey(),
                    "status" to OrderStatus.CONFIRMED.name,
                    "invoiced" to false,
                    "notes" to "Converted from ${quotation.quoteNumber}".take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                quoteRef,
                mapOf(
                    "status" to QuotationStatus.CONVERTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuotation(quotationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotations/$quotationId"
        return try {
            val uid = requireUserId()
            require(quotationId.isNotBlank()) { "Quotation ID is required." }
            val docRef = userDoc(uid).collection("quotations").document(quotationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SALES ORDER CRUD ---

    suspend fun addSalesOrder(
        orderNumber: String,
        customerName: String,
        companyName: String,
        itemSummary: String,
        itemCount: Long,
        totalCents: Long,
        orderDate: String,
        status: OrderStatus,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            val cleanCode = orderNumber.trim()
            val cleanCustomer = customerName.trim()
            val cleanCompany = companyName.trim()
            val cleanSummary = itemSummary.trim()
            val cleanDate = orderDate.trim()
            val cleanNotes = notes.trim().take(400)
            val safeStatus = if (status == OrderStatus.CONFIRMED) OrderStatus.CONFIRMED else OrderStatus.PENDING

            require(cleanCode.length in 2..32) { "Order number must be 2 to 32 characters." }
            require(cleanCustomer.length in 2..80) { "Customer name must be 2 to 80 characters." }
            require(cleanCompany.length in 1..80) { "Company name must be 1 to 80 characters." }
            require(cleanSummary.length in 2..240) { "Items summary must be 2 to 240 characters." }
            require(itemCount in 1L..100_000L) { "Item count must be at least 1." }
            require(totalCents in 0L..15_000_000_000L) { "Order total is out of range." }
            require(cleanDate.length in 8..20) { "Order date must be YYYY-MM-DD." }

            val docRef = userDoc(uid).collection("orders").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "orderNumber" to cleanCode,
                    "quotationId" to "",
                    "customerName" to cleanCustomer,
                    "companyName" to cleanCompany,
                    "itemSummary" to cleanSummary,
                    "itemCount" to itemCount,
                    "totalCents" to totalCents,
                    "orderDate" to cleanDate,
                    "status" to safeStatus.name,
                    "invoiced" to false,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        orderId: String,
        status: OrderStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            val docRef = userDoc(uid).collection("orders").document(orderId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createInvoiceFromOrder(
        order: SalesOrder,
        invoiceNumber: String,
        dueDate: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank()) { "Order ID is required." }
            val invoiceRef = userDoc(uid).collection("invoices").document()
            val orderRef = userDoc(uid).collection("orders").document(order.id)
            path = invoiceRef.path

            val subtotal = order.totalCents.coerceIn(0L, 10_000_000_000L)
            val batch = db.batch()
            batch.set(
                invoiceRef,
                mapOf(
                    "userId" to uid,
                    "invoiceNumber" to invoiceNumber.trim().take(32),
                    "orderId" to order.id,
                    "customerName" to order.customerName,
                    "companyName" to order.companyName,
                    "itemSummary" to order.itemSummary,
                    "subtotalCents" to subtotal,
                    "taxCents" to 0L,
                    "totalCents" to subtotal,
                    "paidAmountCents" to 0L,
                    "partyGstin" to "",
                    "hsnCode" to "",
                    "cgstCents" to 0L,
                    "sgstCents" to 0L,
                    "igstCents" to 0L,
                    "issueDate" to HrmsFormatters.todayDateKey(),
                    "dueDate" to dueDate.trim(),
                    "status" to InvoiceStatus.SENT.name,
                    "notes" to "Generated from ${order.orderNumber}".take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                orderRef,
                mapOf(
                    "invoiced" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSalesOrder(orderId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            val docRef = userDoc(uid).collection("orders").document(orderId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INVOICING CRUD ---

    suspend fun addInvoice(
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
        igstCents: Long = 0L
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices"
        return try {
            val uid = requireUserId()
            val cleanCode = invoiceNumber.trim()
            val cleanCustomer = customerName.trim()
            val cleanCompany = companyName.trim()
            val cleanSummary = itemSummary.trim()
            val cleanIssue = issueDate.trim()
            val cleanDue = dueDate.trim()
            val cleanNotes = notes.trim().take(400)
            val cleanGstin = partyGstin.trim().uppercase().take(20)
            val cleanHsn = hsnCode.trim().take(16)
            val totalCents = subtotalCents + taxCents
            val safeStatus = if (status == InvoiceStatus.SENT) InvoiceStatus.SENT else InvoiceStatus.DRAFT

            require(cleanCode.length in 2..32) { "Invoice number must be 2 to 32 characters." }
            require(cleanCustomer.length in 2..80) { "Customer name must be 2 to 80 characters." }
            require(cleanCompany.length in 1..80) { "Company name must be 1 to 80 characters." }
            require(cleanSummary.length in 2..240) { "Line items summary must be 2 to 240 characters." }
            require(subtotalCents in 0L..10_000_000_000L) { "Subtotal is out of range." }
            require(taxCents in 0L..5_000_000_000L) { "Tax is out of range." }
            require(totalCents in 0L..15_000_000_000L) { "Total is out of range." }
            require(cleanIssue.length in 8..20 && cleanDue.length in 8..20) { "Use YYYY-MM-DD dates." }

            val docRef = userDoc(uid).collection("invoices").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "invoiceNumber" to cleanCode,
                    "orderId" to "",
                    "customerName" to cleanCustomer,
                    "companyName" to cleanCompany,
                    "itemSummary" to cleanSummary,
                    "subtotalCents" to subtotalCents,
                    "taxCents" to taxCents,
                    "totalCents" to totalCents,
                    "paidAmountCents" to 0L,
                    "partyGstin" to cleanGstin,
                    "hsnCode" to cleanHsn,
                    "cgstCents" to cgstCents.coerceIn(0L, 5_000_000_000L),
                    "sgstCents" to sgstCents.coerceIn(0L, 5_000_000_000L),
                    "igstCents" to igstCents.coerceIn(0L, 5_000_000_000L),
                    "issueDate" to cleanIssue,
                    "dueDate" to cleanDue,
                    "status" to safeStatus.name,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordInvoicePayment(
        invoiceId: String,
        newPaidAmountCents: Long,
        totalCents: Long
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices/$invoiceId"
        return try {
            val uid = requireUserId()
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            val clampedPaid = newPaidAmountCents.coerceIn(0L, totalCents)
            val nextStatus = when {
                clampedPaid >= totalCents -> InvoiceStatus.PAID
                clampedPaid > 0L -> InvoiceStatus.PARTIAL
                else -> InvoiceStatus.SENT
            }
            val docRef = userDoc(uid).collection("invoices").document(invoiceId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "paidAmountCents" to clampedPaid,
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInvoiceStatus(
        invoiceId: String,
        status: InvoiceStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices/$invoiceId"
        return try {
            val uid = requireUserId()
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            val docRef = userDoc(uid).collection("invoices").document(invoiceId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices/$invoiceId"
        return try {
            val uid = requireUserId()
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            val docRef = userDoc(uid).collection("invoices").document(invoiceId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
