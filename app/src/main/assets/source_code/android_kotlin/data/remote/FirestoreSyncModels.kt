package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserVaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val lockCycleNumber: Int = 1,
    val calAbleLockCycleNumber: Int = 1,
    val lockStartMillis: Long = 0L,
    val lockEndMillis: Long = 0L,
    val calAbleLockStartMillis: Long = 0L,
    val calAbleLockEndMillis: Long = 0L,
    val autoRelockThreeMonths: Boolean = true,
    val autoRelockCalAbleThreeMonths: Boolean = true,
    val protectionActive: Boolean = false,
    val tamperGuardEnabled: Boolean = true,
    val onlineBankingWebBlockerEnabled: Boolean = true,
    val aiStudioWebBlockerEnabled: Boolean = true,
    val calAbleGovSavingsBlockerEnabled: Boolean = true,
    val preferredBrowserPackage: String = "",
    val totalBlockedAttempts: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavingsDeposit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountCents: Long = 0L,
    val note: String = "",
    val monthNumber: Int = 1,
    val clientCreatedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBankingHabit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val portalUrl: String = "",
    val habitName: String = "",
    val category: String = "",
    val blocked: Boolean = true,
    val hitCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBlockedAppRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageName: String = "",
    val displayName: String = "",
    val category: String = "",
    val blocked: Boolean = true,
    val customEntry: Boolean = false,
    val blockAttemptsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val title: String = "",
    val detail: String = "",
    val packageName: String? = null,
    val clientCreatedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudSyncUiState {
    data object Loading : CloudSyncUiState
    data class Synced(
        val depositCount: Int = 0,
        val habitCount: Int = 0,
        val blockedAppCount: Int = 0,
        val eventCount: Int = 0,
        val lastSyncedAtMillis: Long = 0L,
        val message: String = "Connected to Firebase Firestore"
    ) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}
