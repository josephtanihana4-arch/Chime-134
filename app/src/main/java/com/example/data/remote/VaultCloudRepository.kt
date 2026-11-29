package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ForbiddenSiteEntity
import com.example.data.db.SavingsDepositEntity
import com.example.data.db.SecurityEventEntity
import com.example.security.VaultSecurityConfig
import com.google.firebase.Firebase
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
import java.security.MessageDigest

class VaultCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun stableDocId(prefix: String, rawKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return "${prefix}_$digest"
    }

    fun observeUserVaultProfile(): Flow<CloudUserVaultProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        CloudUserVaultProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavingsDeposits(): Flow<List<CloudSavingsDeposit>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("savingsDeposits")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSavingsDeposit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBankingHabits(): Flow<List<CloudBankingHabit>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("bankingHabits")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudBankingHabit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlockedApps(): Flow<List<CloudBlockedAppRecord>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("blockedApps")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudBlockedAppRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSecurityEvents(): Flow<List<CloudSecurityEvent>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("securityEvents")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSecurityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncUserVaultProfile(
        config: VaultSecurityConfig,
        totalBlockedAttempts: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val currentUser = auth.currentUser
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val cleanName = (currentUser?.displayName ?: "").trim().take(120)
            val cleanEmail = (currentUser?.email ?: "").trim().take(200)
            val cleanBrowser = config.preferredBrowserPackage.trim().take(200)
            val safeCycle = config.lockCycleNumber.coerceIn(1, 10000)
            val safeCalAbleCycle = config.calAbleLockCycleNumber.coerceIn(1, 10000)
            val safeAttempts = totalBlockedAttempts.coerceAtLeast(0).toLong()

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName.takeIf { it.isNotEmpty() },
                    "email" to cleanEmail.takeIf { it.isNotEmpty() },
                    "lockCycleNumber" to safeCycle,
                    "calAbleLockCycleNumber" to safeCalAbleCycle,
                    "lockStartMillis" to config.lockStartMillis.coerceAtLeast(0L),
                    "lockEndMillis" to config.lockEndMillis.coerceAtLeast(0L),
                    "calAbleLockStartMillis" to config.calAbleLockStartMillis.coerceAtLeast(0L),
                    "calAbleLockEndMillis" to config.calAbleLockEndMillis.coerceAtLeast(0L),
                    "autoRelockThreeMonths" to config.autoRelockEveryThreeMonths,
                    "autoRelockCalAbleThreeMonths" to config.autoRelockCalAbleEveryThreeMonths,
                    "protectionActive" to config.isProtectionActive,
                    "tamperGuardEnabled" to config.isTamperGuardEnabled,
                    "onlineBankingWebBlockerEnabled" to config.isOnlineBankingWebBlockerEnabled,
                    "aiStudioWebBlockerEnabled" to config.isAiStudioWebBlockerEnabled,
                    "calAbleGovSavingsBlockerEnabled" to config.isCalAbleGovSavingsBlockerEnabled,
                    "preferredBrowserPackage" to cleanBrowser.takeIf { it.isNotEmpty() },
                    "totalBlockedAttempts" to safeAttempts,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "lockCycleNumber" to safeCycle,
                    "calAbleLockCycleNumber" to safeCalAbleCycle,
                    "lockStartMillis" to config.lockStartMillis.coerceAtLeast(0L),
                    "lockEndMillis" to config.lockEndMillis.coerceAtLeast(0L),
                    "calAbleLockStartMillis" to config.calAbleLockStartMillis.coerceAtLeast(0L),
                    "calAbleLockEndMillis" to config.calAbleLockEndMillis.coerceAtLeast(0L),
                    "autoRelockThreeMonths" to config.autoRelockEveryThreeMonths,
                    "autoRelockCalAbleThreeMonths" to config.autoRelockCalAbleEveryThreeMonths,
                    "protectionActive" to config.isProtectionActive,
                    "tamperGuardEnabled" to config.isTamperGuardEnabled,
                    "onlineBankingWebBlockerEnabled" to config.isOnlineBankingWebBlockerEnabled,
                    "aiStudioWebBlockerEnabled" to config.isAiStudioWebBlockerEnabled,
                    "calAbleGovSavingsBlockerEnabled" to config.isCalAbleGovSavingsBlockerEnabled,
                    "preferredBrowserPackage" to cleanBrowser,
                    "totalBlockedAttempts" to safeAttempts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanName.isNotEmpty()) updatePayload["displayName"] = cleanName
                if (cleanEmail.isNotEmpty()) updatePayload["email"] = cleanEmail
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSavingsDeposit(deposit: SavingsDepositEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savingsDeposits"
        return try {
            val uid = requireUserId()
            require(deposit.amountCents > 0L) { "Savings deposit amount must be positive" }
            val docId = stableDocId("dep", "${deposit.createdAt}_${deposit.monthNumber}_${deposit.amountCents}_${deposit.note}")
            val docRef = db.collection("users").document(uid)
                .collection("savingsDeposits").document(docId)
            docPath = docRef.path

            val safeNote = deposit.note.trim().take(300)
            val safeMonth = deposit.monthNumber.coerceIn(1, 3)
            val safeAmount = deposit.amountCents.coerceIn(1L, 100_000_000_000L)

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "amountCents" to safeAmount,
                    "note" to safeNote,
                    "monthNumber" to safeMonth,
                    "clientCreatedMillis" to deposit.createdAt.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "amountCents" to safeAmount,
                        "note" to safeNote,
                        "monthNumber" to safeMonth,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsDeposit(deposit: SavingsDepositEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savingsDeposits"
        return try {
            val uid = requireUserId()
            val docId = stableDocId("dep", "${deposit.createdAt}_${deposit.monthNumber}_${deposit.amountCents}_${deposit.note}")
            val docRef = db.collection("users").document(uid)
                .collection("savingsDeposits").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBankingHabit(
        portalUrl: String,
        habitName: String,
        category: String,
        blocked: Boolean = true,
        hitCount: Int = 1
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bankingHabits"
        return try {
            val uid = requireUserId()
            val cleanUrl = portalUrl.trim().take(500)
            val cleanName = habitName.trim().ifBlank { cleanUrl }.take(200)
            val cleanCategory = category.trim().ifBlank { "BANK_PORTAL" }.take(64)
            require(cleanUrl.isNotEmpty()) { "Portal URL must not be blank" }

            val docId = stableDocId("habit", cleanUrl.lowercase())
            val docRef = db.collection("users").document(uid)
                .collection("bankingHabits").document(docId)
            docPath = docRef.path

            val safeHits = hitCount.coerceAtLeast(0).toLong()
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "portalUrl" to cleanUrl,
                    "habitName" to cleanName,
                    "category" to cleanCategory,
                    "blocked" to blocked,
                    "hitCount" to safeHits,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "portalUrl" to cleanUrl,
                        "habitName" to cleanName,
                        "category" to cleanCategory,
                        "blocked" to blocked,
                        "hitCount" to safeHits,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBlockedApp(app: BlockedAppEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/blockedApps"
        return try {
            val uid = requireUserId()
            val cleanPkg = app.packageName.trim().take(200)
            val cleanDisplay = app.displayName.trim().ifBlank { cleanPkg }.take(160)
            val cleanCategory = app.category.trim().ifBlank { "BANK" }.take(64)
            require(cleanPkg.isNotEmpty()) { "Package name must not be blank" }

            val docId = stableDocId("app", cleanPkg.lowercase())
            val docRef = db.collection("users").document(uid)
                .collection("blockedApps").document(docId)
            docPath = docRef.path

            val safeAttempts = app.blockAttemptsCount.coerceAtLeast(0).toLong()
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "packageName" to cleanPkg,
                    "displayName" to cleanDisplay,
                    "category" to cleanCategory,
                    "blocked" to app.isBlocked,
                    "customEntry" to app.isCustom,
                    "blockAttemptsCount" to safeAttempts,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to cleanDisplay,
                        "category" to cleanCategory,
                        "blocked" to app.isBlocked,
                        "customEntry" to app.isCustom,
                        "blockAttemptsCount" to safeAttempts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logSecurityEvent(event: SecurityEventEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/securityEvents"
        return try {
            val uid = requireUserId()
            val cleanType = event.eventType.trim().ifBlank { "EVENT" }.take(64)
            val cleanTitle = event.title.trim().ifBlank { cleanType }.take(200)
            val cleanDetail = event.detail.trim().take(1000)
            val cleanPkg = event.packageName?.trim()?.take(256)?.takeIf { it.isNotEmpty() }

            val docId = stableDocId("evt", "${event.createdAt}_${cleanType}_${cleanTitle}")
            val docRef = db.collection("users").document(uid)
                .collection("securityEvents").document(docId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "eventType" to cleanType,
                    "title" to cleanTitle,
                    "detail" to cleanDetail,
                    "packageName" to cleanPkg,
                    "clientCreatedMillis" to event.createdAt.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "detail" to cleanDetail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncBatchToCloud(
        config: VaultSecurityConfig,
        totalBlockedAttempts: Int,
        deposits: List<SavingsDepositEntity>,
        blockedApps: List<BlockedAppEntity>,
        forbiddenSites: List<ForbiddenSiteEntity>,
        securityEvents: List<SecurityEventEntity>
    ): Result<Unit> {
        return try {
            syncUserVaultProfile(config, totalBlockedAttempts).getOrThrow()
            deposits.take(50).forEach { deposit ->
                upsertSavingsDeposit(deposit).getOrThrow()
            }
            // Sync custom blocked apps and top active blocked apps
            blockedApps
                .filter { it.isCustom || it.blockAttemptsCount > 0 || it.isBlocked }
                .take(40)
                .forEach { app ->
                    upsertBlockedApp(app).getOrThrow()
                }
            // Sync learned / custom forbidden banking portals
            forbiddenSites
                .filter { it.blockedCount > 0 || it.region == "LEARNED" || it.source.contains("USER", ignoreCase = true) || it.source.contains("LEARNED", ignoreCase = true) }
                .plus(
                    config.customBlockedUrls.map { url ->
                        ForbiddenSiteEntity(
                            rule = url,
                            institutionName = url,
                            category = "BANK_PORTAL",
                            source = "USER_BLOCKED",
                            region = "LEARNED",
                            blockedCount = 1
                        )
                    }
                )
                .distinctBy { it.rule.lowercase() }
                .take(40)
                .forEach { site ->
                    upsertBankingHabit(
                        portalUrl = site.rule,
                        habitName = site.institutionName,
                        category = site.category,
                        blocked = true,
                        hitCount = site.blockedCount.coerceAtLeast(1)
                    ).getOrThrow()
                }
            securityEvents.take(25).forEach { event ->
                logSecurityEvent(event).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
