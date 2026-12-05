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

class MastersRepository(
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

    fun observeStockGroups(userId: String): Flow<List<StockGroup>> = flow {
        val path = "users/$userId/stockGroups"
        emitAll(
            userDoc(userId).collection("stockGroups")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StockGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeStockUnits(userId: String): Flow<List<StockUnit>> = flow {
        val path = "users/$userId/stockUnits"
        emitAll(
            userDoc(userId).collection("stockUnits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StockUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.symbol.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeGodowns(userId: String): Flow<List<Godown>> = flow {
        val path = "users/$userId/godowns"
        emitAll(
            userDoc(userId).collection("godowns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Godown::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeLedgers(userId: String): Flow<List<LedgerAccount>> = flow {
        val path = "users/$userId/ledgers"
        emitAll(
            userDoc(userId).collection("ledgers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeVouchers(userId: String): Flow<List<LedgerVoucher>> = flow {
        val path = "users/$userId/vouchers"
        emitAll(
            userDoc(userId).collection("vouchers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerVoucher::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observePaymentMappingRules(userId: String): Flow<List<PaymentMappingRule>> = flow {
        val path = "users/$userId/paymentMappingRules"
        emitAll(
            userDoc(userId).collection("paymentMappingRules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentMappingRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<PaymentMappingRule> { it.matchCount }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    // --- STOCK GROUPS CRUD ---

    suspend fun createStockGroup(
        name: String,
        parentGroup: String,
        hsnPrefix: String,
        defaultGstPercent: Int,
        notes: String
    ) {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("stockGroups").document()
        val path = "users/$uid/stockGroups/${ref.id}"
        try {
            val payload = hashMapOf(
                "userId" to uid,
                "name" to name.trim().take(80),
                "parentGroup" to parentGroup.trim().ifBlank { "Primary" }.take(80),
                "hsnPrefix" to hsnPrefix.trim().take(16),
                "defaultGstPercent" to defaultGstPercent.coerceIn(0, 50),
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateStockGroup(
        groupId: String,
        name: String,
        parentGroup: String,
        hsnPrefix: String,
        defaultGstPercent: Int,
        notes: String
    ) {
        val uid = requireUserId()
        val path = "users/$uid/stockGroups/$groupId"
        try {
            userDoc(uid).collection("stockGroups").document(groupId)
                .update(
                    mapOf(
                        "name" to name.trim().take(80),
                        "parentGroup" to parentGroup.trim().ifBlank { "Primary" }.take(80),
                        "hsnPrefix" to hsnPrefix.trim().take(16),
                        "defaultGstPercent" to defaultGstPercent.coerceIn(0, 50),
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun deleteStockGroup(groupId: String) {
        val uid = requireUserId()
        val path = "users/$uid/stockGroups/$groupId"
        try {
            userDoc(uid).collection("stockGroups").document(groupId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    // --- STOCK UNITS CRUD ---

    suspend fun createStockUnit(
        symbol: String,
        formalName: String,
        uqcCode: String,
        decimalPlaces: Int
    ) {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("stockUnits").document()
        val path = "users/$uid/stockUnits/${ref.id}"
        try {
            val payload = hashMapOf(
                "userId" to uid,
                "symbol" to symbol.trim().uppercase().take(16),
                "formalName" to formalName.trim().take(60),
                "uqcCode" to uqcCode.trim().uppercase().take(32),
                "decimalPlaces" to decimalPlaces.coerceIn(0, 4),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateStockUnit(
        unitId: String,
        symbol: String,
        formalName: String,
        uqcCode: String,
        decimalPlaces: Int
    ) {
        val uid = requireUserId()
        val path = "users/$uid/stockUnits/$unitId"
        try {
            userDoc(uid).collection("stockUnits").document(unitId)
                .update(
                    mapOf(
                        "symbol" to symbol.trim().uppercase().take(16),
                        "formalName" to formalName.trim().take(60),
                        "uqcCode" to uqcCode.trim().uppercase().take(32),
                        "decimalPlaces" to decimalPlaces.coerceIn(0, 4),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun deleteStockUnit(unitId: String) {
        val uid = requireUserId()
        val path = "users/$uid/stockUnits/$unitId"
        try {
            userDoc(uid).collection("stockUnits").document(unitId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    // --- GODOWNS CRUD ---

    suspend fun createGodown(
        code: String,
        name: String,
        location: String,
        managerName: String,
        capacityUnits: Int,
        notes: String
    ) {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("godowns").document()
        val path = "users/$uid/godowns/${ref.id}"
        try {
            val payload = hashMapOf(
                "userId" to uid,
                "code" to code.trim().uppercase().take(24),
                "name" to name.trim().take(80),
                "location" to location.trim().take(120),
                "managerName" to managerName.trim().take(80),
                "capacityUnits" to capacityUnits.coerceIn(0, 10_000_000),
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateGodown(
        godownId: String,
        code: String,
        name: String,
        location: String,
        managerName: String,
        capacityUnits: Int,
        notes: String
    ) {
        val uid = requireUserId()
        val path = "users/$uid/godowns/$godownId"
        try {
            userDoc(uid).collection("godowns").document(godownId)
                .update(
                    mapOf(
                        "code" to code.trim().uppercase().take(24),
                        "name" to name.trim().take(80),
                        "location" to location.trim().take(120),
                        "managerName" to managerName.trim().take(80),
                        "capacityUnits" to capacityUnits.coerceIn(0, 10_000_000),
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun deleteGodown(godownId: String) {
        val uid = requireUserId()
        val path = "users/$uid/godowns/$godownId"
        try {
            userDoc(uid).collection("godowns").document(godownId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    // --- LEDGERS CRUD ---

    suspend fun createLedger(
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) {
        createLedgerAndReturn(
            name = name,
            groupType = groupType,
            gstin = gstin,
            openingBalanceCents = openingBalanceCents,
            balanceSide = balanceSide,
            contactPhone = contactPhone,
            notes = notes
        )
    }

    suspend fun createLedgerAndReturn(
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ): LedgerAccount {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("ledgers").document()
        val path = "users/$uid/ledgers/${ref.id}"
        val cleanName = name.trim().take(100)
        val cleanGstin = gstin.trim().uppercase().take(20)
        val cleanPhone = contactPhone.trim().take(30)
        val cleanNotes = notes.trim().take(400)
        val clampedOpening = openingBalanceCents.coerceIn(0L, 100_000_000_000L)
        try {
            val payload = hashMapOf(
                "userId" to uid,
                "name" to cleanName,
                "groupType" to groupType.name,
                "gstin" to cleanGstin,
                "openingBalanceCents" to clampedOpening,
                "balanceType" to balanceSide.name,
                "currentBalanceCents" to clampedOpening,
                "currentBalanceType" to balanceSide.name,
                "contactPhone" to cleanPhone,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            return LedgerAccount(
                id = ref.id,
                userId = uid,
                name = cleanName,
                groupType = groupType.name,
                gstin = cleanGstin,
                openingBalanceCents = clampedOpening,
                balanceType = balanceSide.name,
                currentBalanceCents = clampedOpening,
                currentBalanceType = balanceSide.name,
                contactPhone = cleanPhone,
                notes = cleanNotes
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateLedger(
        ledger: LedgerAccount,
        name: String,
        groupType: LedgerGroupType,
        gstin: String,
        openingBalanceCents: Long,
        balanceSide: BalanceSide,
        contactPhone: String,
        notes: String
    ) {
        val uid = requireUserId()
        val path = "users/$uid/ledgers/${ledger.id}"
        val clampedOpening = openingBalanceCents.coerceIn(0L, 100_000_000_000L)
        // Adjust current balance by delta between old opening and new opening
        val oldOpeningSigned = if (ledger.openingSideEnum() == BalanceSide.DR) {
            ledger.openingBalanceCents
        } else {
            -ledger.openingBalanceCents
        }
        val newOpeningSigned = if (balanceSide == BalanceSide.DR) clampedOpening else -clampedOpening
        val oldCurrentSigned = if (ledger.currentSideEnum() == BalanceSide.DR) {
            ledger.currentBalanceCents
        } else {
            -ledger.currentBalanceCents
        }
        val newCurrentSigned = oldCurrentSigned + (newOpeningSigned - oldOpeningSigned)
        val updatedCurrentMagnitude = kotlin.math.abs(newCurrentSigned).coerceIn(0L, 100_000_000_000L)
        val updatedCurrentSide = if (newCurrentSigned >= 0L) BalanceSide.DR else BalanceSide.CR

        try {
            userDoc(uid).collection("ledgers").document(ledger.id)
                .update(
                    mapOf(
                        "name" to name.trim().take(100),
                        "groupType" to groupType.name,
                        "gstin" to gstin.trim().uppercase().take(20),
                        "openingBalanceCents" to clampedOpening,
                        "balanceType" to balanceSide.name,
                        "currentBalanceCents" to updatedCurrentMagnitude,
                        "currentBalanceType" to updatedCurrentSide.name,
                        "contactPhone" to contactPhone.trim().take(30),
                        "notes" to notes.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun deleteLedger(ledgerId: String) {
        val uid = requireUserId()
        val path = "users/$uid/ledgers/$ledgerId"
        try {
            userDoc(uid).collection("ledgers").document(ledgerId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    // --- VOUCHERS / DAY BOOK (ATOMIC POSTING WITH LEDGER BALANCE UPDATE) ---

    suspend fun postVoucher(
        voucherNumber: String,
        voucherType: VoucherType,
        voucherDate: String,
        linkedLedger: LedgerAccount?,
        manualLedgerName: String,
        entrySide: BalanceSide,
        amountCents: Long,
        referenceNo: String,
        narration: String,
        contraLedger: LedgerAccount? = null,
        manualContraLedgerName: String = ""
    ) {
        val uid = requireUserId()
        val voucherRef = userDoc(uid).collection("vouchers").document()
        val path = "users/$uid/vouchers/${voucherRef.id}"
        val clampedAmount = amountCents.coerceIn(1L, 100_000_000_000L)
        val resolvedLedgerName = (linkedLedger?.name ?: manualLedgerName).trim().take(100)
        val resolvedContraName = (contraLedger?.name ?: manualContraLedgerName).trim().take(100)
        val resolvedDate = voucherDate.trim().ifBlank { HrmsFormatters.todayDateKey() }.take(20)

        try {
            val voucherPayload = hashMapOf<String, Any>(
                "userId" to uid,
                "voucherNumber" to voucherNumber.trim().uppercase().take(32),
                "voucherType" to voucherType.name,
                "voucherDate" to resolvedDate,
                "ledgerId" to (linkedLedger?.id ?: ""),
                "ledgerName" to resolvedLedgerName,
                "contraLedgerId" to (contraLedger?.id ?: ""),
                "contraLedgerName" to resolvedContraName,
                "entrySide" to entrySide.name,
                "amountCents" to clampedAmount,
                "referenceNo" to referenceNo.trim().take(60),
                "narration" to narration.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val hasPrimary = linkedLedger != null && linkedLedger.id.isNotBlank()
            val hasContra = contraLedger != null && contraLedger.id.isNotBlank() && contraLedger.id != linkedLedger?.id

            if (hasPrimary || hasContra) {
                val batch = db.batch()
                batch.set(voucherRef, voucherPayload)
                if (hasPrimary && linkedLedger != null) {
                    val (newBalanceCents, newSide) = AccountingMath.applyEntry(
                        currentBalanceCents = linkedLedger.currentBalanceCents,
                        currentSide = linkedLedger.currentSideEnum(),
                        entryAmountCents = clampedAmount,
                        entrySide = entrySide
                    )
                    val ledgerRef = userDoc(uid).collection("ledgers").document(linkedLedger.id)
                    batch.update(
                        ledgerRef,
                        mapOf(
                            "currentBalanceCents" to newBalanceCents,
                            "currentBalanceType" to newSide.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (hasContra && contraLedger != null) {
                    val contraSide = if (entrySide == BalanceSide.DR) BalanceSide.CR else BalanceSide.DR
                    val (newContraBalance, newContraSide) = AccountingMath.applyEntry(
                        currentBalanceCents = contraLedger.currentBalanceCents,
                        currentSide = contraLedger.currentSideEnum(),
                        entryAmountCents = clampedAmount,
                        entrySide = contraSide
                    )
                    val contraRef = userDoc(uid).collection("ledgers").document(contraLedger.id)
                    batch.update(
                        contraRef,
                        mapOf(
                            "currentBalanceCents" to newContraBalance,
                            "currentBalanceType" to newContraSide.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                voucherRef.set(voucherPayload).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun deleteVoucher(voucherId: String) {
        val uid = requireUserId()
        val path = "users/$uid/vouchers/$voucherId"
        try {
            userDoc(uid).collection("vouchers").document(voucherId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    // --- SELF-LEARNING UPI & BANK PAYMENT MAPPING RULES ---

    /**
     * Learns a new mapping rule or reinforces an existing rule in Firestore.
     * Increments `matchCount` every time the user confirms/edits a pattern so future
     * UPI screenshots and bank statements map with higher confidence automatically.
     */
    suspend fun learnOrReinforcePaymentRule(
        existingRule: PaymentMappingRule?,
        patternKey: String,
        displayPattern: String,
        paymentMode: PaymentMode,
        direction: PaymentDirection,
        targetLedgerName: String,
        targetLedgerGroup: LedgerGroupType,
        preferredVoucherType: VoucherType,
        lastNarrationSample: String
    ) {
        val uid = requireUserId()
        val cleanKey = patternKey.trim().lowercase().take(120)
        val cleanDisplay = displayPattern.trim().take(120)
        val cleanLedger = targetLedgerName.trim().take(100)
        val cleanSample = lastNarrationSample.trim().take(240)
        if (cleanKey.length < 2 || cleanDisplay.length < 2 || cleanLedger.length < 2) return

        if (existingRule != null && existingRule.id.isNotBlank()) {
            val path = "users/$uid/paymentMappingRules/${existingRule.id}"
            val nextCount = (existingRule.matchCount + 1).coerceIn(1, 100_000)
            try {
                userDoc(uid).collection("paymentMappingRules").document(existingRule.id)
                    .update(
                        mapOf(
                            "displayPattern" to cleanDisplay,
                            "paymentMode" to paymentMode.name,
                            "direction" to direction.name,
                            "targetLedgerName" to cleanLedger,
                            "targetLedgerGroup" to targetLedgerGroup.name,
                            "preferredVoucherType" to preferredVoucherType.name,
                            "matchCount" to nextCount,
                            "lastNarrationSample" to cleanSample,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, path)
                throw e
            }
        } else {
            val ref = userDoc(uid).collection("paymentMappingRules").document()
            val path = "users/$uid/paymentMappingRules/${ref.id}"
            try {
                val payload = hashMapOf(
                    "userId" to uid,
                    "patternKey" to cleanKey,
                    "displayPattern" to cleanDisplay,
                    "paymentMode" to paymentMode.name,
                    "direction" to direction.name,
                    "targetLedgerName" to cleanLedger,
                    "targetLedgerGroup" to targetLedgerGroup.name,
                    "preferredVoucherType" to preferredVoucherType.name,
                    "matchCount" to 1,
                    "lastNarrationSample" to cleanSample,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
                throw e
            }
        }
    }

    suspend fun deletePaymentMappingRule(ruleId: String) {
        val uid = requireUserId()
        val path = "users/$uid/paymentMappingRules/$ruleId"
        try {
            userDoc(uid).collection("paymentMappingRules").document(ruleId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }
}
