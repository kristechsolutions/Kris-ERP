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

class OpsCrmRepository(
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

    // --- REAL-TIME STREAMS ---

    fun observeBarcodes(userId: String): Flow<List<BarcodeRecord>> = flow {
        val path = "users/$userId/barcodes"
        emitAll(
            userDoc(userId).collection("barcodes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BarcodeRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeScanLogs(userId: String): Flow<List<ScanLog>> = flow {
        val path = "users/$userId/scanLogs"
        emitAll(
            userDoc(userId).collection("scanLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScanLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.scannedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeCrmCustomers(userId: String): Flow<List<CrmCustomer>> = flow {
        val path = "users/$userId/crmCustomers"
        emitAll(
            userDoc(userId).collection("crmCustomers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CrmCustomer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.accountName.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeCrmDeals(userId: String): Flow<List<CrmDeal>> = flow {
        val path = "users/$userId/crmDeals"
        emitAll(
            userDoc(userId).collection("crmDeals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CrmDeal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeCrmActivities(userId: String): Flow<List<CrmActivity>> = flow {
        val path = "users/$userId/crmActivities"
        emitAll(
            userDoc(userId).collection("crmActivities")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CrmActivity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    // --- BARCODE MUTATIONS ---

    suspend fun addBarcode(
        codeValue: String,
        format: BarcodeFormatType,
        label: String,
        linkedInventoryId: String,
        linkedSku: String,
        category: BarcodeCategory,
        batchOrBin: String,
        notes: String
    ): Result<String> {
        val uid = requireUserId()
        val docRef = userDoc(uid).collection("barcodes").document()
        val path = "users/$uid/barcodes/${docRef.id}"
        return try {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "codeValue" to codeValue.trim(),
                "format" to format.name,
                "label" to label.trim(),
                "linkedInventoryId" to linkedInventoryId.trim(),
                "linkedSku" to linkedSku.trim(),
                "category" to category.name,
                "batchOrBin" to batchOrBin.trim(),
                "status" to BarcodeStatus.ACTIVE.name,
                "notes" to notes.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBarcode(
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
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/barcodes/$barcodeId"
        return try {
            val updates = hashMapOf<String, Any>(
                "codeValue" to codeValue.trim(),
                "format" to format.name,
                "label" to label.trim(),
                "linkedInventoryId" to linkedInventoryId.trim(),
                "linkedSku" to linkedSku.trim(),
                "category" to category.name,
                "batchOrBin" to batchOrBin.trim(),
                "status" to status.name,
                "notes" to notes.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(uid).collection("barcodes").document(barcodeId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBarcodeStatus(barcodeId: String, status: BarcodeStatus): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/barcodes/$barcodeId"
        return try {
            userDoc(uid).collection("barcodes").document(barcodeId)
                .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBarcode(barcodeId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/barcodes/$barcodeId"
        return try {
            userDoc(uid).collection("barcodes").document(barcodeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SCAN MANAGEMENT MUTATIONS ---

    suspend fun recordScanEvent(
        codeValue: String,
        format: String,
        matchedBarcodeId: String,
        matchedInventoryItem: InventoryItem?,
        matchedLabel: String,
        actionType: ScanActionType,
        quantity: Int,
        operatorName: String,
        notes: String
    ): Result<Unit> {
        val uid = requireUserId()
        val scanRef = userDoc(uid).collection("scanLogs").document()
        val path = "users/$uid/scanLogs/${scanRef.id}"
        return try {
            val signedDelta = when (actionType) {
                ScanActionType.STOCK_IN -> kotlin.math.abs(quantity)
                ScanActionType.STOCK_OUT -> -kotlin.math.abs(quantity)
                ScanActionType.AUDIT, ScanActionType.VERIFY -> 0
            }

            val batch = db.batch()
            val scanPayload = hashMapOf<String, Any>(
                "userId" to uid,
                "codeValue" to codeValue.trim(),
                "format" to format,
                "matchedBarcodeId" to matchedBarcodeId,
                "matchedInventoryId" to (matchedInventoryItem?.id ?: ""),
                "matchedLabel" to matchedLabel.trim(),
                "actionType" to actionType.name,
                "quantityDelta" to signedDelta,
                "operatorName" to operatorName.trim().ifBlank { "Operator" },
                "notes" to notes.trim(),
                "scannedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(scanRef, scanPayload)

            if (matchedInventoryItem != null && signedDelta != 0) {
                val newQty = (matchedInventoryItem.quantityOnHand + signedDelta).coerceIn(0, 1_000_000)
                val newStatus = when {
                    newQty <= 0 -> InventoryStatus.OUT_OF_STOCK
                    newQty <= matchedInventoryItem.reorderLevel -> InventoryStatus.LOW_STOCK
                    else -> InventoryStatus.IN_STOCK
                }
                val invRef = userDoc(uid).collection("inventory").document(matchedInventoryItem.id)
                batch.update(
                    invRef,
                    mapOf(
                        "quantityOnHand" to newQty,
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScanLog(scanId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/scanLogs/$scanId"
        return try {
            userDoc(uid).collection("scanLogs").document(scanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CRM CUSTOMERS ---

    suspend fun addCrmCustomer(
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
    ): Result<String> {
        val uid = requireUserId()
        val docRef = userDoc(uid).collection("crmCustomers").document()
        val path = "users/$uid/crmCustomers/${docRef.id}"
        return try {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "accountName" to accountName.trim(),
                "contactName" to contactName.trim(),
                "email" to email.trim(),
                "phone" to phone.trim(),
                "industry" to industry.name,
                "tier" to tier.name,
                "status" to status.name,
                "lifetimeValueCents" to lifetimeValueCents.coerceAtLeast(0L),
                "ownerName" to ownerName.trim(),
                "notes" to notes.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCrmCustomer(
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
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmCustomers/$customerId"
        return try {
            val updates = hashMapOf<String, Any>(
                "accountName" to accountName.trim(),
                "contactName" to contactName.trim(),
                "email" to email.trim(),
                "phone" to phone.trim(),
                "industry" to industry.name,
                "tier" to tier.name,
                "status" to status.name,
                "lifetimeValueCents" to lifetimeValueCents.coerceAtLeast(0L),
                "ownerName" to ownerName.trim(),
                "notes" to notes.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(uid).collection("crmCustomers").document(customerId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCrmCustomer(customerId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmCustomers/$customerId"
        return try {
            userDoc(uid).collection("crmCustomers").document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CRM DEALS ---

    suspend fun addCrmDeal(
        title: String,
        customerId: String,
        customerName: String,
        stage: CrmDealStage,
        valueCents: Long,
        probabilityPercent: Int,
        expectedCloseDate: String,
        ownerName: String,
        notes: String
    ): Result<String> {
        val uid = requireUserId()
        val docRef = userDoc(uid).collection("crmDeals").document()
        val path = "users/$uid/crmDeals/${docRef.id}"
        return try {
            val initialStage = if (stage == CrmDealStage.CLOSED_WON || stage == CrmDealStage.CLOSED_LOST) {
                CrmDealStage.NEGOTIATION
            } else {
                stage
            }
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "title" to title.trim(),
                "customerId" to customerId.trim(),
                "customerName" to customerName.trim(),
                "stage" to initialStage.name,
                "valueCents" to valueCents.coerceAtLeast(0L),
                "probabilityPercent" to probabilityPercent.coerceIn(0, 100),
                "expectedCloseDate" to expectedCloseDate.trim(),
                "ownerName" to ownerName.trim(),
                "notes" to notes.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDealStage(dealId: String, stage: CrmDealStage): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmDeals/$dealId"
        return try {
            userDoc(uid).collection("crmDeals").document(dealId)
                .update(
                    mapOf(
                        "stage" to stage.name,
                        "probabilityPercent" to stage.defaultProbability,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCrmDeal(dealId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmDeals/$dealId"
        return try {
            userDoc(uid).collection("crmDeals").document(dealId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CRM ACTIVITIES ---

    suspend fun addCrmActivity(
        activityType: CrmActivityType,
        subject: String,
        relatedEntityName: String,
        dueDate: String,
        ownerName: String,
        notes: String
    ): Result<String> {
        val uid = requireUserId()
        val docRef = userDoc(uid).collection("crmActivities").document()
        val path = "users/$uid/crmActivities/${docRef.id}"
        return try {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "activityType" to activityType.name,
                "subject" to subject.trim(),
                "relatedEntityName" to relatedEntityName.trim(),
                "dueDate" to dueDate.trim(),
                "status" to CrmActivityStatus.SCHEDULED.name,
                "ownerName" to ownerName.trim(),
                "notes" to notes.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCrmActivityStatus(activityId: String, status: CrmActivityStatus): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmActivities/$activityId"
        return try {
            userDoc(uid).collection("crmActivities").document(activityId)
                .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCrmActivity(activityId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/crmActivities/$activityId"
        return try {
            userDoc(uid).collection("crmActivities").document(activityId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
