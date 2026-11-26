package com.example.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class VaultCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Cloud Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserVaultProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for profile stream." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserVaultProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeLearnedPortals(userId: String): Flow<List<LearnedBankPortal>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for learnedPortals stream." }
        val path = "users/$uid/learnedPortals"
        emitAll(
            db.collection("users").document(uid).collection("learnedPortals")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LearnedBankPortal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeHabitEvents(userId: String): Flow<List<BankHabitEvent>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for habitEvents stream." }
        val path = "users/$uid/habitEvents"
        emitAll(
            db.collection("users").document(uid).collection("habitEvents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BankHabitEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCloudDeposits(userId: String): Flow<List<CloudSavingsDeposit>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for deposits stream." }
        val path = "users/$uid/deposits"
        emitAll(
            db.collection("users").document(uid).collection("deposits")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSavingsDeposit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun syncUserProfile(
        userId: String,
        displayName: String,
        lockCycleNumber: Int,
        savingsGoalCents: Long,
        protectionActive: Boolean,
        learnedPortalCount: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanName = displayName.trim().ifBlank { "VaultLock Member" }.take(100)
            val safeCycle = lockCycleNumber.coerceIn(1, 1000).toLong()
            val safeGoal = savingsGoalCents.coerceIn(0L, 1_000_000_000_000L)
            val safePortalCount = learnedPortalCount.coerceIn(0, 100_000).toLong()

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "lockCycleNumber" to safeCycle,
                        "savingsGoalCents" to safeGoal,
                        "protectionActive" to protectionActive,
                        "learnedPortalCount" to safePortalCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "lockCycleNumber" to safeCycle,
                        "savingsGoalCents" to safeGoal,
                        "protectionActive" to protectionActive,
                        "learnedPortalCount" to safePortalCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLearnedPortalOrHabit(
        portalRule: String,
        habitTerm: String,
        habitCategory: HabitCategory,
        hourOfDay: Int
    ): Result<Unit> {
        val cleanRule = portalRule.trim().lowercase().take(256)
        val cleanTerm = habitTerm.trim().lowercase().ifBlank { cleanRule }.take(120)
        if (cleanRule.isBlank()) {
            return Result.failure(IllegalArgumentException("portalRule must not be blank"))
        }
        val docId = portalDocumentId(cleanRule)
        val uidForLog = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidForLog/learnedPortals/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("learnedPortals").document(docId)
            path = docRef.path
            val safeHour = hourOfDay.coerceIn(0, 23).toLong()
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "portalRule" to cleanRule,
                        "habitTerm" to cleanTerm,
                        "habitCategory" to habitCategory.name,
                        "attemptCount" to FieldValue.increment(1L),
                        "peakHour" to safeHour,
                        "autoBlocked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "portalRule" to cleanRule,
                        "habitTerm" to cleanTerm,
                        "habitCategory" to habitCategory.name,
                        "attemptCount" to 1L,
                        "peakHour" to safeHour,
                        "autoBlocked" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordHabitEvent(
        eventType: String,
        title: String,
        detail: String,
        targetPortal: String,
        habitPattern: String,
        hourOfDay: Int
    ): Result<Unit> {
        val uidForLog = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidForLog/habitEvents"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("habitEvents").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventType" to eventType.trim().ifBlank { "WEB_BLOCKED" }.take(64),
                "title" to title.trim().ifBlank { "Blocked Banking Habit" }.take(160),
                "detail" to detail.trim().ifBlank { "Blocked by VaultLock" }.take(500),
                "targetPortal" to targetPortal.trim().take(256),
                "habitPattern" to habitPattern.trim().take(120),
                "hourOfDay" to hourOfDay.coerceIn(0, 23).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCloudDeposit(
        amountCents: Long,
        note: String,
        monthNumber: Int
    ): Result<Unit> {
        val uidForLog = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidForLog/deposits"
        return try {
            val uid = requireUserId()
            val safeAmount = amountCents.coerceAtLeast(1L).coerceAtMost(100_000_000_000L)
            val safeMonth = monthNumber.coerceIn(1, 24).toLong()
            val safeNote = note.trim().ifBlank { "Month $safeMonth savings deposit" }.take(200)
            val docRef = db.collection("users").document(uid).collection("deposits").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "amountCents" to safeAmount,
                    "note" to safeNote,
                    "monthNumber" to safeMonth,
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

    suspend fun deleteCloudDeposit(depositId: String): Result<Unit> {
        val uidForLog = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidForLog/deposits/$depositId"
        return try {
            val uid = requireUserId()
            require(depositId.isNotBlank() && depositId.matches(VALID_ID_REGEX)) {
                "Invalid deposit document ID."
            }
            val docRef = db.collection("users").document(uid).collection("deposits").document(depositId)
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

    private fun handleFlowStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        subscribedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == subscribedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun portalDocumentId(portalRule: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest(portalRule.trim().lowercase().toByteArray(Charsets.UTF_8))
            val hex = bytes.joinToString("") { "%02x".format(it) }.take(32)
            return "portal_$hex"
        }
    }
}
