package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class HabitCategory {
    PREPAID_LOGIN,
    WEB_PORTAL_LOGIN,
    SEARCH_HABIT,
    FORM_LOGIN_HABIT,
    APP_LAUNCH_HABIT;

    companion object {
        fun fromRaw(raw: String?): HabitCategory {
            return entries.firstOrNull { it.name == raw } ?: WEB_PORTAL_LOGIN
        }
    }
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserVaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val lockCycleNumber: Long = 1L,
    val savingsGoalCents: Long = 0L,
    val protectionActive: Boolean = true,
    val learnedPortalCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LearnedBankPortal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val portalRule: String = "",
    val habitTerm: String = "",
    val habitCategory: String = HabitCategory.WEB_PORTAL_LOGIN.name,
    val attemptCount: Long = 1L,
    val peakHour: Long = 12L,
    val autoBlocked: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: HabitCategory
        get() = HabitCategory.fromRaw(habitCategory)
}

@Keep
@IgnoreExtraProperties
data class BankHabitEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val title: String = "",
    val detail: String = "",
    val targetPortal: String = "",
    val habitPattern: String = "",
    val hourOfDay: Long = 12L,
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
    val monthNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
