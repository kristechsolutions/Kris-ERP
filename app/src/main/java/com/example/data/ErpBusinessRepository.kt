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

class ErpBusinessRepository(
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

    // --- BUSINESS SETTINGS ---

    fun observeBusinessSettings(userId: String): Flow<BusinessSettings> = flow {
        val path = "users/$userId/businessSettings/default"
        emitAll(
            userDoc(userId).collection("businessSettings").document("default")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            BusinessSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: BusinessSettings(userId = userId)
                    } else {
                        BusinessSettings(userId = userId)
                    }
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId); throw error }
        )
    }

    suspend fun saveBusinessSettings(settings: BusinessSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businessSettings/default"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("businessSettings").document("default")
            path = ref.path

            val cleanLegal = settings.companyLegalName.trim().ifBlank { "My Business Enterprise" }.take(120)
            val cleanGstin = settings.gstin.trim().uppercase().take(20)
            val resolvedStateCode = settings.stateCode.trim().ifBlank { GstTaxEngine.extractStateCode(cleanGstin) }.take(4)
            val resolvedStateName = settings.stateName.trim().ifBlank { GstTaxEngine.stateNameForCode(resolvedStateCode) }.take(60)

            val commonFields = mutableMapOf<String, Any>(
                "companyLegalName" to cleanLegal,
                "tradeName" to settings.tradeName.trim().take(120),
                "gstin" to cleanGstin,
                "stateCode" to resolvedStateCode,
                "stateName" to resolvedStateName,
                "address" to settings.address.trim().take(300),
                "phone" to settings.phone.trim().take(30),
                "email" to settings.email.trim().take(120),
                "bankName" to settings.bankName.trim().take(80),
                "bankAccountNo" to settings.bankAccountNo.trim().take(40),
                "bankIfsc" to settings.bankIfsc.trim().uppercase().take(20),
                "upiId" to settings.upiId.trim().take(80),
                "financialYear" to settings.financialYear.trim().ifBlank { "FY 2026-27" }.take(20),
                "invoicePrefix" to settings.invoicePrefix.trim().ifBlank { "INV" }.take(20),
                "purchasePrefix" to settings.purchasePrefix.trim().ifBlank { "PUR" }.take(20),
                "creditNotePrefix" to settings.creditNotePrefix.trim().ifBlank { "CN" }.take(20),
                "debitNotePrefix" to settings.debitNotePrefix.trim().ifBlank { "DN" }.take(20),
                "defaultGstPercent" to settings.defaultGstPercent.coerceIn(0, 50),
                "termsAndConditions" to settings.termsAndConditions.trim().take(400),
                "autoPostToLedger" to settings.autoPostToLedger,
                "autoAdjustStock" to settings.autoAdjustStock,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(commonFields).await()
            } else {
                commonFields["userId"] = uid
                commonFields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(commonFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PURCHASE BILLS & ITC ---

    fun observePurchaseBills(userId: String): Flow<List<PurchaseBill>> = flow {
        val path = "users/$userId/purchaseBills"
        emitAll(
            userDoc(userId).collection("purchaseBills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PurchaseBill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    suspend fun addPurchaseBill(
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
        postedToLedger: Boolean,
        notes: String
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchaseBills"
        return try {
            val uid = requireUserId()
            val cleanBillNo = billNumber.trim().take(40)
            val cleanVendor = vendorName.trim().take(100)
            val cleanGstin = vendorGstin.trim().uppercase().take(20)
            val cleanDate = billDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20)
            val cleanDue = dueDate.trim().ifBlank { CommerceHelpers.dateOffsetDays(15) }.take(20)
            val cleanSummary = itemSummary.trim().take(300)
            val cleanHsn = hsnCode.trim().take(16)
            val cleanNotes = notes.trim().take(400)

            val safeTaxable = taxableCents.coerceIn(0L, 10_000_000_000L)
            val safeCgst = cgstCents.coerceIn(0L, 5_000_000_000L)
            val safeSgst = sgstCents.coerceIn(0L, 5_000_000_000L)
            val safeIgst = igstCents.coerceIn(0L, 5_000_000_000L)
            val totalCents = safeTaxable + safeCgst + safeSgst + safeIgst
            val safePaid = paidAmountCents.coerceIn(0L, totalCents)
            val status = when {
                safePaid >= totalCents && totalCents > 0L -> PurchaseBillStatus.PAID
                safePaid > 0L -> PurchaseBillStatus.PARTIAL
                else -> PurchaseBillStatus.UNPAID
            }

            require(cleanBillNo.isNotEmpty()) { "Bill number is required." }
            require(cleanVendor.length >= 2) { "Vendor name must be at least 2 characters." }
            require(cleanSummary.length >= 2) { "Item or expense description is required." }
            require(totalCents >= 1L) { "Bill total must be greater than zero." }

            val docRef = userDoc(uid).collection("purchaseBills").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "billNumber" to cleanBillNo,
                    "vendorName" to cleanVendor,
                    "vendorGstin" to cleanGstin,
                    "billDate" to cleanDate,
                    "dueDate" to cleanDue,
                    "itemSummary" to cleanSummary,
                    "hsnCode" to cleanHsn,
                    "taxableCents" to safeTaxable,
                    "cgstCents" to safeCgst,
                    "sgstCents" to safeSgst,
                    "igstCents" to safeIgst,
                    "totalCents" to totalCents,
                    "paidAmountCents" to safePaid,
                    "status" to status.name,
                    "category" to category.name,
                    "itcEligible" to itcEligible,
                    "postedToLedger" to postedToLedger,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPurchasePayment(
        billId: String,
        newPaidCents: Long,
        totalCents: Long
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchaseBills/$billId"
        return try {
            val uid = requireUserId()
            require(billId.isNotBlank()) { "Bill ID is required." }
            val clampedPaid = newPaidCents.coerceIn(0L, totalCents)
            val nextStatus = when {
                clampedPaid >= totalCents -> PurchaseBillStatus.PAID
                clampedPaid > 0L -> PurchaseBillStatus.PARTIAL
                else -> PurchaseBillStatus.UNPAID
            }
            val docRef = userDoc(uid).collection("purchaseBills").document(billId)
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

    suspend fun deletePurchaseBill(billId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchaseBills/$billId"
        return try {
            val uid = requireUserId()
            require(billId.isNotBlank()) { "Bill ID is required." }
            val docRef = userDoc(uid).collection("purchaseBills").document(billId)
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

    // --- CREDIT & DEBIT NOTES ---

    fun observeCreditDebitNotes(userId: String): Flow<List<CreditDebitNote>> = flow {
        val path = "users/$userId/creditDebitNotes"
        emitAll(
            userDoc(userId).collection("creditDebitNotes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CreditDebitNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    suspend fun addCreditDebitNote(
        noteNumber: String,
        noteType: NoteType,
        partyName: String,
        partyGstin: String,
        originalDocNumber: String,
        noteDate: String,
        reason: String,
        taxableCents: Long,
        taxCents: Long,
        notes: String
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creditDebitNotes"
        return try {
            val uid = requireUserId()
            val cleanNo = noteNumber.trim().take(32)
            val cleanParty = partyName.trim().take(100)
            val cleanGstin = partyGstin.trim().uppercase().take(20)
            val cleanOrig = originalDocNumber.trim().take(40)
            val cleanDate = noteDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20)
            val cleanReason = reason.trim().take(240)
            val cleanNotes = notes.trim().take(400)
            val safeTaxable = taxableCents.coerceIn(0L, 10_000_000_000L)
            val safeTax = taxCents.coerceIn(0L, 5_000_000_000L)
            val totalCents = safeTaxable + safeTax

            require(cleanNo.length >= 2) { "Note number must be at least 2 characters." }
            require(cleanParty.length >= 2) { "Party name must be at least 2 characters." }
            require(cleanReason.length >= 2) { "Reason for return/adjustment is required." }
            require(totalCents >= 1L) { "Total amount must be greater than zero." }

            val docRef = userDoc(uid).collection("creditDebitNotes").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "noteNumber" to cleanNo,
                    "noteType" to noteType.name,
                    "partyName" to cleanParty,
                    "partyGstin" to cleanGstin,
                    "originalDocNumber" to cleanOrig,
                    "noteDate" to cleanDate,
                    "reason" to cleanReason,
                    "taxableCents" to safeTaxable,
                    "taxCents" to safeTax,
                    "totalCents" to totalCents,
                    "status" to NoteStatus.ISSUED.name,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCreditDebitNoteStatus(
        noteId: String,
        status: NoteStatus,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creditDebitNotes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID is required." }
            val docRef = userDoc(uid).collection("creditDebitNotes").document(noteId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "notes" to notes.trim().take(400),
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

    suspend fun deleteCreditDebitNote(noteId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creditDebitNotes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID is required." }
            val docRef = userDoc(uid).collection("creditDebitNotes").document(noteId)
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
