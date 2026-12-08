package com.example.security

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

enum class PermissionSetupTarget {
    USAGE_ACCESS,
    OVERLAY,
    DEVICE_ADMIN
}

enum class DnsTransportMode(val wireValue: String, val displayLabel: String) {
    IPV6_DOH_ONLY("ipv6_doh_only", "IPv6 + Encrypted DoH (No Legacy IPv4/DNS)"),
    DUAL_STACK_DOH("dual_stack_doh", "Dual-Stack IPv6/IPv4 Tunnel + Encrypted DoH");

    companion object {
        fun fromWire(raw: String?): DnsTransportMode {
            return entries.firstOrNull { it.wireValue == raw } ?: IPV6_DOH_ONLY
        }
    }
}

data class VaultSecurityConfig(
    val isPinConfigured: Boolean = false,
    val isSeparateAppPinConfigured: Boolean = false,
    val isProtectionActive: Boolean = false,
    val isTamperGuardEnabled: Boolean = true,
    val isInstallBlockerEnabled: Boolean = false,
    val isAiStudioWebBlockerEnabled: Boolean = true,
    val isOnlineBankingWebBlockerEnabled: Boolean = true,
    val isCalAbleGovSavingsBlockerEnabled: Boolean = true,
    val autoRelockEveryTwelveHours: Boolean = true,
    val autoRelockCalAbleEveryThreeMonths: Boolean = true,
    val lockCycleNumber: Int = 1,
    val lockStartMillis: Long = 0L,
    val lockEndMillis: Long = 0L,
    val calAbleLockCycleNumber: Int = 1,
    val calAbleLockStartMillis: Long = 0L,
    val calAbleLockEndMillis: Long = 0L,
    val savingsGoalCents: Long = 0L,
    val failedPinAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val settingsGraceUntilMillis: Long = 0L,
    val oneTimePinUsedAtMillis: Long = 0L,
    val customBlockedUrls: Set<String> = DEFAULT_BLOCKED_LOGIN_URLS,
    val learnedBankPortals: Set<String> = DEFAULT_LEARNED_PORTALS,
    val learnedHabitTerms: Set<String> = DEFAULT_HABIT_TERMS,
    val learnedHabitCounts: Map<String, Int> = emptyMap(),
    val preferredBrowserPackage: String = "",
    val last24x7HeartbeatMillis: Long = 0L,
    val hostsDomainCount: Int = 0,
    val hostsEntryCount: Int = 0,
    val hostsLastSyncedMillis: Long = 0L,
    val isVpnDnsBlockerEnabled: Boolean = true,
    val vpnDnsQueriesHandled: Long = 0L,
    val vpnDnsQueriesBlocked: Long = 0L,
    val lastBlockedDnsDomain: String = "",
    val lastBlockedDnsAtMillis: Long = 0L,
    val dnsTransportMode: DnsTransportMode = DnsTransportMode.IPV6_DOH_ONLY,
    val vpnBypassPackages: Set<String> = emptySet(),
    val lastDnsUpstreamUsed: String = "DoH (cloudflare-dns.com / IPv6)"
) {
    companion object {
        val DEFAULT_BLOCKED_LOGIN_URLS: Set<String> = setOf("app.chime.com/login")
        val DEFAULT_LEARNED_PORTALS: Set<String> = setOf("app.chime.com/login", "chime.com/login")
        val DEFAULT_HABIT_TERMS: Set<String> = setOf("chime", "netspend", "greendot", "go2bank", "yahoo mail")
    }
    val isDualPinConfigured: Boolean
        get() = isPinConfigured && isSeparateAppPinConfigured

    val hasActiveTwelveHourLock: Boolean
        get() = lockStartMillis > 0L && lockEndMillis > System.currentTimeMillis()

    val isTwelveHourTermComplete: Boolean
        get() = lockEndMillis > 0L && System.currentTimeMillis() >= lockEndMillis

    /**
     * During an active 12-hourly lock unit (anchored to Monday 9:00 PM), unlocking blocked banking
     * apps and uninstalling or deactivating VaultLock itself are blocked, while installing apps remains allowed.
     * Automatically re-locks every 12 hours when [autoRelockEveryTwelveHours] is enabled.
     */
    val isUnlockForbiddenInTwelveHourUnit: Boolean
        get() = isPinConfigured && !isTwelveHourTermComplete

    val hasActiveCalAbleThreeMonthLock: Boolean
        get() = calAbleLockStartMillis > 0L && calAbleLockEndMillis > System.currentTimeMillis()

    val isCalAbleThreeMonthTermComplete: Boolean
        get() = calAbleLockEndMillis > 0L && System.currentTimeMillis() >= calAbleLockEndMillis

    /**
     * During an active 3-month lock unit, CalABLE & government savings apps and websites
     * remain locked and auto-renew every 3 months when [autoRelockCalAbleEveryThreeMonths] is enabled.
     */
    val isCalAbleUnlockForbiddenInThreeMonthUnit: Boolean
        get() = isPinConfigured && !isCalAbleThreeMonthTermComplete

    val isOneTimePinConsumed: Boolean
        get() = isUnlockForbiddenInTwelveHourUnit ||
            (oneTimePinUsedAtMillis > 0L && lockStartMillis > 0L &&
                oneTimePinUsedAtMillis >= lockStartMillis && !isTwelveHourTermComplete)

    val remainingPinUsesInCycle: Int
        get() = if (isTwelveHourTermComplete) 1 else 0
}

/**
 * Persists two distinct salted PBKDF2 PINs (Vault Master Lock PIN + Separate In-App PIN),
 * recurring 12-hourly lock timestamps (starting 9:00 PM every Monday), 3-month CalABLE lock timestamps,
 * and lockout timers.
 */
class SecurityPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyTermDurationsIfNeeded()
    }

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<VaultSecurityConfig> = _configFlow.asStateFlow()

    fun getConfig(): VaultSecurityConfig = readConfig()

    fun isPinConfigured(): Boolean {
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()
    }

    fun isSeparateAppPinConfigured(): Boolean {
        return !prefs.getString(KEY_APP_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_APP_PIN_SALT, null).isNullOrBlank()
    }

    fun isSameAsMasterPin(candidatePin: String): Boolean {
        val masterHash = prefs.getString(KEY_PIN_HASH, null).orEmpty()
        val masterSalt = prefs.getString(KEY_PIN_SALT, null).orEmpty()
        if (masterHash.isBlank() || masterSalt.isBlank()) return false
        return PinHasher.verifyPin(candidatePin, masterHash, masterSalt)
    }

    fun isSameAsSeparateAppPin(candidatePin: String): Boolean {
        val appHash = prefs.getString(KEY_APP_PIN_HASH, null).orEmpty()
        val appSalt = prefs.getString(KEY_APP_PIN_SALT, null).orEmpty()
        if (appHash.isBlank() || appSalt.isBlank()) return false
        return PinHasher.verifyPin(candidatePin, appHash, appSalt)
    }

    fun setAdminPin(pin: String) {
        val hashed = PinHasher.hashPin(pin)
        prefs.edit()
            .putString(KEY_PIN_HASH, hashed.hashBase64)
            .putString(KEY_PIN_SALT, hashed.saltBase64)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .putLong(KEY_ONE_TIME_PIN_USED_AT, 0L)
            .apply()
        emitUpdate()
    }

    /**
     * Stores both the Vault Master PIN and a strictly separate In-App PIN.
     * Returns false if both PINs are identical.
     */
    fun setDualPins(vaultMasterPin: String, separateAppPin: String): Boolean {
        if (vaultMasterPin == separateAppPin) return false
        val masterHashed = PinHasher.hashPin(vaultMasterPin)
        val appHashed = PinHasher.hashPin(separateAppPin)
        prefs.edit()
            .putString(KEY_PIN_HASH, masterHashed.hashBase64)
            .putString(KEY_PIN_SALT, masterHashed.saltBase64)
            .putString(KEY_APP_PIN_HASH, appHashed.hashBase64)
            .putString(KEY_APP_PIN_SALT, appHashed.saltBase64)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .putInt(KEY_APP_FAILED_ATTEMPTS, 0)
            .putLong(KEY_APP_LOCKOUT_UNTIL, 0L)
            .putLong(KEY_ONE_TIME_PIN_USED_AT, 0L)
            .apply()
        emitUpdate()
        return true
    }

    /**
     * Configures the Separate In-App PIN for existing installs, rejecting any PIN
     * that matches the Vault Master PIN.
     */
    fun setSeparateAppPin(separateAppPin: String): Boolean {
        if (isSameAsMasterPin(separateAppPin)) return false
        val appHashed = PinHasher.hashPin(separateAppPin)
        prefs.edit()
            .putString(KEY_APP_PIN_HASH, appHashed.hashBase64)
            .putString(KEY_APP_PIN_SALT, appHashed.saltBase64)
            .putInt(KEY_APP_FAILED_ATTEMPTS, 0)
            .putLong(KEY_APP_LOCKOUT_UNTIL, 0L)
            .apply()
        emitUpdate()
        return true
    }

    sealed interface PinCheckResult {
        data object Success : PinCheckResult
        data object OneTimePinAlreadyConsumed : PinCheckResult
        data object SamePinRejected : PinCheckResult
        data class Invalid(val remainingBeforeLockout: Int) : PinCheckResult
        data class LockedOut(val remainingSeconds: Long) : PinCheckResult
    }

    fun verifyAdminPin(pin: String, consumeOneTimePin: Boolean = false): PinCheckResult {
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        if (lockoutUntil > now) {
            val seconds = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return PinCheckResult.LockedOut(seconds)
        }

        val expectedHash = prefs.getString(KEY_PIN_HASH, null).orEmpty()
        val expectedSalt = prefs.getString(KEY_PIN_SALT, null).orEmpty()
        if (PinHasher.verifyPin(pin, expectedHash, expectedSalt)) {
            val editor = prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
            if (consumeOneTimePin) {
                editor.putLong(KEY_ONE_TIME_PIN_USED_AT, now)
            }
            editor.apply()
            emitUpdate()
            return PinCheckResult.Success
        }

        val newAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        var newLockout = 0L
        if (newAttempts >= MAX_ATTEMPTS_BEFORE_COOLDOWN) {
            val tier = (newAttempts - MAX_ATTEMPTS_BEFORE_COOLDOWN).coerceAtMost(4)
            val cooldownMs = 30_000L shl tier
            newLockout = now + cooldownMs
        }
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, newAttempts)
            .putLong(KEY_LOCKOUT_UNTIL, newLockout)
            .apply()
        emitUpdate()

        return if (newLockout > now) {
            PinCheckResult.LockedOut((newLockout - now) / 1000L)
        } else {
            PinCheckResult.Invalid((MAX_ATTEMPTS_BEFORE_COOLDOWN - newAttempts).coerceAtLeast(0))
        }
    }

    /**
     * Verifies the Separate In-App PIN required inside VaultLock screens.
     * Rejects attempts using the Vault Master PIN so the two PINs remain strictly separate.
     */
    fun verifySeparateAppPin(pin: String): PinCheckResult {
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(KEY_APP_LOCKOUT_UNTIL, 0L)
        if (lockoutUntil > now) {
            val seconds = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return PinCheckResult.LockedOut(seconds)
        }

        if (isSameAsMasterPin(pin)) {
            return recordFailedSeparateAppAttempt(now, samePinAsMaster = true)
        }

        val expectedHash = prefs.getString(KEY_APP_PIN_HASH, null).orEmpty()
        val expectedSalt = prefs.getString(KEY_APP_PIN_SALT, null).orEmpty()
        if (expectedHash.isNotBlank() && expectedSalt.isNotBlank() &&
            PinHasher.verifyPin(pin, expectedHash, expectedSalt)
        ) {
            prefs.edit()
                .putInt(KEY_APP_FAILED_ATTEMPTS, 0)
                .putLong(KEY_APP_LOCKOUT_UNTIL, 0L)
                .apply()
            emitUpdate()
            return PinCheckResult.Success
        }

        return recordFailedSeparateAppAttempt(now, samePinAsMaster = false)
    }

    private fun recordFailedSeparateAppAttempt(now: Long, samePinAsMaster: Boolean): PinCheckResult {
        val newAttempts = prefs.getInt(KEY_APP_FAILED_ATTEMPTS, 0) + 1
        var newLockout = 0L
        if (newAttempts >= MAX_ATTEMPTS_BEFORE_COOLDOWN) {
            val tier = (newAttempts - MAX_ATTEMPTS_BEFORE_COOLDOWN).coerceAtMost(4)
            val cooldownMs = 30_000L shl tier
            newLockout = now + cooldownMs
        }
        prefs.edit()
            .putInt(KEY_APP_FAILED_ATTEMPTS, newAttempts)
            .putLong(KEY_APP_LOCKOUT_UNTIL, newLockout)
            .apply()
        emitUpdate()

        return when {
            newLockout > now -> PinCheckResult.LockedOut((newLockout - now) / 1000L)
            samePinAsMaster -> PinCheckResult.SamePinRejected
            else -> PinCheckResult.Invalid((MAX_ATTEMPTS_BEFORE_COOLDOWN - newAttempts).coerceAtLeast(0))
        }
    }

    fun startTwelveHourCommitment(
        savingsGoalCents: Long = 0L,
        startTimeMillis: Long = System.currentTimeMillis()
    ) {
        val (windowStart, windowEnd) = twelveHourWindowFor(startTimeMillis)
        val threeMonthEnd = addThreeMonths(startTimeMillis)
        prefs.edit()
            .putLong(KEY_LOCK_START, windowStart)
            .putLong(KEY_LOCK_END, windowEnd)
            .putLong(KEY_SAVINGS_GOAL_CENTS, savingsGoalCents.coerceAtLeast(0L))
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .putBoolean(KEY_TAMPER_GUARD, true)
            .putBoolean(KEY_INSTALL_BLOCKER, false)
            .putBoolean(KEY_AI_STUDIO_WEB_BLOCKER, true)
            .putBoolean(KEY_ONLINE_BANKING_WEB_BLOCKER, true)
            .putBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, true)
            .putBoolean(KEY_AUTO_RELOCK_2Y, true)
            .putBoolean(KEY_AUTO_RELOCK_CALABLE_6M, true)
            .putInt(KEY_LOCK_CYCLE_NUMBER, 1)
            .putInt(KEY_CALABLE_LOCK_CYCLE_NUMBER, 1)
            .putLong(KEY_CALABLE_LOCK_START, startTimeMillis)
            .putLong(KEY_CALABLE_LOCK_END, threeMonthEnd)
            .putLong(KEY_ONE_TIME_PIN_USED_AT, 0L)
            .apply()
        emitUpdate()
    }

    fun startThreeMonthCalAbleCommitment(startTimeMillis: Long = System.currentTimeMillis()) {
        val calAbleEnd = addThreeMonths(startTimeMillis)
        prefs.edit()
            .putLong(KEY_CALABLE_LOCK_START, startTimeMillis)
            .putLong(KEY_CALABLE_LOCK_END, calAbleEnd)
            .putInt(KEY_CALABLE_LOCK_CYCLE_NUMBER, 1)
            .putBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, true)
            .putBoolean(KEY_AUTO_RELOCK_CALABLE_6M, true)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .apply()
        emitUpdate()
    }

    fun ensureThreeMonthCalAbleCycleInitializedIfArmed(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val config = readConfig()
        if (!config.isPinConfigured || !config.isCalAbleGovSavingsBlockerEnabled) return false
        if (config.calAbleLockStartMillis > 0L && config.calAbleLockEndMillis > 0L) return false
        startThreeMonthCalAbleCommitment(startTimeMillis = nowMillis)
        return true
    }

    /**
     * Automatically re-locks CalABLE & Government Savings portals/apps into the next 3-month
     * cycle unit when the current 3-month term expires and [autoRelockCalAbleEveryThreeMonths] is enabled.
     */
    fun checkAndRolloverCalAbleThreeMonthCycleIfNeeded(nowMillis: Long = System.currentTimeMillis()): Int? {
        val config = readConfig()
        if (!config.isPinConfigured || !config.autoRelockCalAbleEveryThreeMonths) return null
        if (config.calAbleLockEndMillis <= 0L || nowMillis < config.calAbleLockEndMillis) return null

        var cycleStart = config.calAbleLockEndMillis
        var cycleEnd = addThreeMonths(cycleStart)
        var cycleNum = config.calAbleLockCycleNumber + 1
        while (cycleEnd <= nowMillis) {
            cycleStart = cycleEnd
            cycleEnd = addThreeMonths(cycleStart)
            cycleNum += 1
        }

        prefs.edit()
            .putLong(KEY_CALABLE_LOCK_START, cycleStart)
            .putLong(KEY_CALABLE_LOCK_END, cycleEnd)
            .putInt(KEY_CALABLE_LOCK_CYCLE_NUMBER, cycleNum)
            .putBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, true)
            .putBoolean(KEY_AUTO_RELOCK_CALABLE_6M, true)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .apply()
        emitUpdate()
        return cycleNum
    }

    /**
     * Automatically re-locks VaultLock into the next 12-hourly Monday 9:00 PM-anchored cycle when the
     * current 12-hour term expires and [autoRelockEveryTwelveHours] is enabled.
     * Returns the new cycle number if a rollover occurred, or null otherwise.
     */
    fun checkAndRolloverTwelveHourCycleIfNeeded(nowMillis: Long = System.currentTimeMillis()): Int? {
        val config = readConfig()
        if (!config.isPinConfigured || !config.autoRelockEveryTwelveHours) return null
        if (config.lockEndMillis <= 0L || nowMillis < config.lockEndMillis) return null

        var probeMillis = config.lockEndMillis
        var cycleNum = config.lockCycleNumber
        val oneWeekMs = 7L * 24L * 60L * 60L * 1000L
        if (nowMillis - probeMillis > 2L * oneWeekMs) {
            val wholeWeeks = (nowMillis - probeMillis - oneWeekMs) / oneWeekMs
            if (wholeWeeks > 0L) {
                probeMillis += wholeWeeks * oneWeekMs
                cycleNum += (wholeWeeks * 14L).toInt()
            }
        }
        var window = twelveHourWindowFor(probeMillis)
        var cycleStart = window.first
        var cycleEnd = window.second
        cycleNum += 1
        while (cycleEnd <= nowMillis) {
            val nextProbe = if (cycleEnd > probeMillis) cycleEnd else probeMillis + TWELVE_HOURS_MS
            probeMillis = nextProbe
            window = twelveHourWindowFor(nextProbe)
            cycleStart = window.first
            cycleEnd = window.second
            cycleNum += 1
        }

        prefs.edit()
            .putLong(KEY_LOCK_START, cycleStart)
            .putLong(KEY_LOCK_END, cycleEnd)
            .putInt(KEY_LOCK_CYCLE_NUMBER, cycleNum)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .putBoolean(KEY_TAMPER_GUARD, true)
            .putBoolean(KEY_INSTALL_BLOCKER, false)
            .putBoolean(KEY_AI_STUDIO_WEB_BLOCKER, true)
            .putBoolean(KEY_ONLINE_BANKING_WEB_BLOCKER, true)
            .putLong(KEY_ONE_TIME_PIN_USED_AT, 0L)
            .apply()
        emitUpdate()
        return cycleNum
    }

    fun startNextTwelveHourPinCycle(
        newMasterPin: String,
        newSeparateAppPin: String,
        startTimeMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (newMasterPin == newSeparateAppPin) return false
        val masterHashed = PinHasher.hashPin(newMasterPin)
        val appHashed = PinHasher.hashPin(newSeparateAppPin)
        val currentCycle = prefs.getInt(KEY_LOCK_CYCLE_NUMBER, 1)
        val (windowStart, windowEnd) = twelveHourWindowFor(startTimeMillis)
        prefs.edit()
            .putString(KEY_PIN_HASH, masterHashed.hashBase64)
            .putString(KEY_PIN_SALT, masterHashed.saltBase64)
            .putString(KEY_APP_PIN_HASH, appHashed.hashBase64)
            .putString(KEY_APP_PIN_SALT, appHashed.saltBase64)
            .putLong(KEY_LOCK_START, windowStart)
            .putLong(KEY_LOCK_END, windowEnd)
            .putInt(KEY_LOCK_CYCLE_NUMBER, currentCycle + 1)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .putBoolean(KEY_TAMPER_GUARD, true)
            .putBoolean(KEY_INSTALL_BLOCKER, false)
            .putBoolean(KEY_AI_STUDIO_WEB_BLOCKER, true)
            .putBoolean(KEY_ONLINE_BANKING_WEB_BLOCKER, true)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .putInt(KEY_APP_FAILED_ATTEMPTS, 0)
            .putLong(KEY_APP_LOCKOUT_UNTIL, 0L)
            .putLong(KEY_ONE_TIME_PIN_USED_AT, 0L)
            .apply()
        emitUpdate()
        return true
    }

    fun updateSavingsGoalCents(goalCents: Long) {
        prefs.edit()
            .putLong(KEY_SAVINGS_GOAL_CENTS, goalCents.coerceAtLeast(0L))
            .apply()
        emitUpdate()
    }

    /**
     * Prevents making the VaultLock APK inactive while a 12-hour lock term is active.
     */
    fun setProtectionActive(active: Boolean): Boolean {
        if (!active && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_PROTECTION_ACTIVE, active).apply()
        emitUpdate()
        return true
    }

    fun setTamperGuardEnabled(enabled: Boolean): Boolean {
        if (!enabled && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_TAMPER_GUARD, enabled).apply()
        emitUpdate()
        return true
    }

    fun setInstallBlockerEnabled(enabled: Boolean): Boolean {
        prefs.edit().putBoolean(KEY_INSTALL_BLOCKER, enabled).apply()
        emitUpdate()
        return true
    }

    fun setAiStudioWebBlockerEnabled(enabled: Boolean): Boolean {
        if (!enabled && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_AI_STUDIO_WEB_BLOCKER, enabled).apply()
        emitUpdate()
        return true
    }

    fun setOnlineBankingWebBlockerEnabled(enabled: Boolean): Boolean {
        if (!enabled && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_ONLINE_BANKING_WEB_BLOCKER, enabled).apply()
        emitUpdate()
        return true
    }

    fun setVpnDnsBlockerEnabled(enabled: Boolean): Boolean {
        if (!enabled && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_VPN_DNS_BLOCKER_ENABLED, enabled).apply()
        emitUpdate()
        return true
    }

    fun setAutoRelockEveryTwelveHours(enabled: Boolean): Boolean {
        if (!enabled && readConfig().hasActiveTwelveHourLock) {
            return false
        }
        prefs.edit().putBoolean(KEY_AUTO_RELOCK_2Y, enabled).apply()
        emitUpdate()
        return true
    }

    fun setCalAbleGovSavingsBlockerEnabled(enabled: Boolean): Boolean {
        val cfg = readConfig()
        if (!enabled && (cfg.hasActiveCalAbleThreeMonthLock || cfg.hasActiveTwelveHourLock)) {
            return false
        }
        prefs.edit().putBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, enabled).apply()
        emitUpdate()
        return true
    }

    fun setAutoRelockCalAbleEveryThreeMonths(enabled: Boolean): Boolean {
        val cfg = readConfig()
        if (!enabled && (cfg.hasActiveCalAbleThreeMonthLock || cfg.hasActiveTwelveHourLock)) {
            return false
        }
        prefs.edit().putBoolean(KEY_AUTO_RELOCK_CALABLE_6M, enabled).apply()
        emitUpdate()
        return true
    }

    fun extendLockByTwelveHours() {
        val now = System.currentTimeMillis()
        val currentEnd = prefs.getLong(KEY_LOCK_END, 0L)
        val base = maxOf(now, currentEnd)
        val newEnd = addTwelveHours(base)
        if (prefs.getLong(KEY_LOCK_START, 0L) == 0L) {
            prefs.edit().putLong(KEY_LOCK_START, twelveHourWindowFor(now).first).apply()
        }
        prefs.edit()
            .putLong(KEY_LOCK_END, newEnd)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .apply()
        emitUpdate()
    }

    fun extendCalAbleLockByThreeMonths() {
        val now = System.currentTimeMillis()
        val base = maxOf(now, prefs.getLong(KEY_CALABLE_LOCK_END, now))
        val newEnd = addThreeMonths(base)
        if (prefs.getLong(KEY_CALABLE_LOCK_START, 0L) == 0L) {
            prefs.edit().putLong(KEY_CALABLE_LOCK_START, now).apply()
        }
        prefs.edit()
            .putLong(KEY_CALABLE_LOCK_END, newEnd)
            .putBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, true)
            .putBoolean(KEY_AUTO_RELOCK_CALABLE_6M, true)
            .putBoolean(KEY_PROTECTION_ACTIVE, true)
            .apply()
        emitUpdate()
    }

    /**
     * Settings grace window is ONLY allowed during initial OS permission onboarding
     * (before all 4 core layers are active) or after the 12-hour lock completes.
     * It is forbidden once an active 12-hour lock has all protections armed so Settings
     * uninstaller / App Info / Force Stop cannot be opened.
     */
    fun grantSettingsGraceWindow(durationMillis: Long = 45_000L, forceOnboardingSetup: Boolean = false): Boolean {
        val config = readConfig()
        if (config.hasActiveTwelveHourLock && !forceOnboardingSetup) {
            return false
        }
        prefs.edit()
            .putLong(KEY_SETTINGS_GRACE_UNTIL, System.currentTimeMillis() + durationMillis)
            .apply()
        emitUpdate()
        return true
    }

    fun grantPermissionSetupGrace(
        target: PermissionSetupTarget,
        durationMillis: Long = 45_000L
    ): Boolean {
        prefs.edit()
            .putLong(KEY_SETTINGS_GRACE_UNTIL, System.currentTimeMillis() + durationMillis)
            .putString(KEY_SETTINGS_GRACE_TARGET, target.name)
            .apply()
        emitUpdate()
        return true
    }

    fun revokeSettingsGraceWindow() {
        prefs.edit()
            .putLong(KEY_SETTINGS_GRACE_UNTIL, 0L)
            .remove(KEY_SETTINGS_GRACE_TARGET)
            .apply()
        emitUpdate()
    }

    fun getSettingsGraceTarget(): PermissionSetupTarget? {
        if (!isInSettingsGraceWindow()) return null
        val raw = prefs.getString(KEY_SETTINGS_GRACE_TARGET, null) ?: return null
        return runCatching { PermissionSetupTarget.valueOf(raw) }.getOrNull()
    }

    fun isInSettingsGraceWindow(): Boolean {
        return prefs.getLong(KEY_SETTINGS_GRACE_UNTIL, 0L) > System.currentTimeMillis()
    }

    fun grantSoftwareUpdateGraceWindow(durationMillis: Long = 180_000L) {
        prefs.edit()
            .putLong(KEY_SOFTWARE_UPDATE_GRACE_UNTIL, System.currentTimeMillis() + durationMillis)
            .apply()
    }

    fun revokeSoftwareUpdateGraceWindow() {
        prefs.edit()
            .putLong(KEY_SOFTWARE_UPDATE_GRACE_UNTIL, 0L)
            .apply()
    }

    fun isInSoftwareUpdateGraceWindow(): Boolean {
        return prefs.getLong(KEY_SOFTWARE_UPDATE_GRACE_UNTIL, 0L) > System.currentTimeMillis()
    }

    fun grantBluetoothGraceWindow(durationMillis: Long = 180_000L) {
        prefs.edit()
            .putLong(KEY_BLUETOOTH_GRACE_UNTIL, System.currentTimeMillis() + durationMillis)
            .apply()
    }

    fun revokeBluetoothGraceWindow() {
        prefs.edit()
            .putLong(KEY_BLUETOOTH_GRACE_UNTIL, 0L)
            .apply()
    }

    fun isInBluetoothGraceWindow(): Boolean {
        return prefs.getLong(KEY_BLUETOOTH_GRACE_UNTIL, 0L) > System.currentTimeMillis()
    }

    /**
     * Short-lived grace window ONLY for uninstalling OTHER apps (never VaultLock itself)
     * when launched explicitly from VaultLock's Phone Apps & Uninstaller dialog.
     */
    fun grantOtherAppUninstallGraceWindow(
        targetPackage: String,
        selfPackage: String,
        durationMillis: Long = 20_000L
    ): Boolean {
        if (targetPackage.isBlank() || targetPackage == selfPackage) {
            return false
        }
        prefs.edit()
            .putLong(KEY_OTHER_APP_UNINSTALL_GRACE_UNTIL, System.currentTimeMillis() + durationMillis)
            .apply()
        return true
    }

    fun isInOtherAppUninstallGraceWindow(): Boolean {
        return prefs.getLong(KEY_OTHER_APP_UNINSTALL_GRACE_UNTIL, 0L) > System.currentTimeMillis()
    }

    /**
     * Temporary app overrides are strictly blocked during the 12-hourly lock unit
     * and during the 3-month CalABLE & government savings lock unit.
     */
    fun grantTempAppOverride(packageName: String, durationMillis: Long = 90_000L): Boolean {
        val cfg = readConfig()
        if (cfg.hasActiveTwelveHourLock) {
            return false
        }
        if (cfg.hasActiveCalAbleThreeMonthLock &&
            com.example.data.catalog.BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(packageName, packageName)
        ) {
            return false
        }
        prefs.edit()
            .putString(KEY_TEMP_OVERRIDE_PKG, packageName)
            .putLong(KEY_TEMP_OVERRIDE_UNTIL, System.currentTimeMillis() + durationMillis)
            .apply()
        return true
    }

    fun isTempAppOverrideActive(packageName: String): Boolean {
        val cfg = readConfig()
        if (cfg.hasActiveTwelveHourLock) return false
        if (cfg.hasActiveCalAbleThreeMonthLock &&
            com.example.data.catalog.BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(packageName, packageName)
        ) {
            return false
        }
        val savedPkg = prefs.getString(KEY_TEMP_OVERRIDE_PKG, null) ?: return false
        val until = prefs.getLong(KEY_TEMP_OVERRIDE_UNTIL, 0L)
        return savedPkg == packageName && until > System.currentTimeMillis()
    }

    fun getCustomBlockedUrls(): Set<String> {
        val stored = prefs.getStringSet(KEY_CUSTOM_BLOCKED_URLS, null).orEmpty()
        return (VaultSecurityConfig.DEFAULT_BLOCKED_LOGIN_URLS + stored + getLearnedBankLoginPortals())
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun getLearnedBankLoginPortals(): Set<String> {
        val stored = prefs.getStringSet(KEY_LEARNED_BANK_PORTALS, null).orEmpty()
        return (VaultSecurityConfig.DEFAULT_LEARNED_PORTALS + stored)
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun getLearnedHabitTerms(): Set<String> {
        val stored = prefs.getStringSet(KEY_LEARNED_HABIT_TERMS, null).orEmpty()
        return (VaultSecurityConfig.DEFAULT_HABIT_TERMS + stored)
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun getLearnedHabitCounts(): Map<String, Int> {
        val stored = prefs.getStringSet(KEY_LEARNED_HABIT_COUNTS, null).orEmpty()
        val counts = mutableMapOf<String, Int>()
        for (entry in stored) {
            val idx = entry.lastIndexOf('|')
            if (idx > 0) {
                val term = entry.substring(0, idx).trim().lowercase()
                val count = entry.substring(idx + 1).toIntOrNull()
                if (term.isNotBlank() && count != null && count > 0) {
                    counts[term] = count
                }
            }
        }
        return counts
    }

    /**
     * Dynamically learns a bank login portal URL or host when a user attempts to access it.
     * Persists the learned portal rule so that next time they try to log in, it will be
     * blocked automatically.
     */
    fun autoLearnBankLoginPortal(rawUrl: String): String? {
        return recordLearnedBankingHabit(rawUrlOrPortal = rawUrl, rawQueryOrTitle = null).first
    }

    /**
     * Learns both the canonical banking login portal AND the person's banking habit term
     * (e.g., "chime", "wells fargo", or a custom regional bank name), incrementing the real
     * habit frequency counter so future variations are automatically recognized and blocked.
     */
    fun recordLearnedBankingHabit(
        rawUrlOrPortal: String?,
        rawQueryOrTitle: String? = null
    ): Pair<String?, String?> {
        val canonical = com.example.blocker.WebBlockFilter.extractCanonicalPortalRule(rawUrlOrPortal)
        val habitTerm = com.example.blocker.WebBlockFilter.extractHabitTerm(
            rawSource = rawUrlOrPortal,
            secondaryText = rawQueryOrTitle
        )?.trim()?.lowercase()?.takeIf { it.length >= 3 }

        if (canonical == null && habitTerm == null) return null to null

        val editor = prefs.edit()
        if (canonical != null) {
            val learnedSet = getLearnedBankLoginPortals().toMutableSet().apply { add(canonical) }
            val customSet = getCustomBlockedUrls().toMutableSet().apply { add(canonical) }
            editor.putStringSet(KEY_LEARNED_BANK_PORTALS, learnedSet)
            editor.putStringSet(KEY_CUSTOM_BLOCKED_URLS, customSet)
        }
        if (habitTerm != null) {
            val terms = getLearnedHabitTerms().toMutableSet().apply { add(habitTerm) }
            val counts = getLearnedHabitCounts().toMutableMap()
            counts[habitTerm] = (counts[habitTerm] ?: 0) + 1
            val serializedCounts = counts.entries.map { "${it.key}|${it.value}" }.toSet()
            editor.putStringSet(KEY_LEARNED_HABIT_TERMS, terms)
            editor.putStringSet(KEY_LEARNED_HABIT_COUNTS, serializedCounts)
        }
        editor.apply()
        emitUpdate()
        return canonical to habitTerm
    }

    fun getPreferredBrowserPackage(): String {
        return prefs.getString(KEY_PREFERRED_BROWSER_PACKAGE, null).orEmpty().trim()
    }

    fun setPreferredBrowserPackage(packageName: String) {
        prefs.edit().putString(KEY_PREFERRED_BROWSER_PACKAGE, packageName.trim()).apply()
        emitUpdate()
    }

    fun addCustomBlockedUrl(rawUrl: String): String? {
        val normalized = rawUrl.trim().lowercase()
            .substringAfter("://")
            .substringBefore('#')
            .trimEnd('/')
        if (normalized.isBlank() || !normalized.contains('.')) return null
        val updated = getCustomBlockedUrls().toMutableSet().apply { add(normalized) }
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCKED_URLS, updated).apply()
        emitUpdate()
        return normalized
    }

    fun record24x7Heartbeat(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_24_7_HEARTBEAT, timestampMillis).apply()
        emitUpdate()
    }

    fun recordHostsSyncStats(
        domainCount: Int,
        entryCount: Int,
        syncedAtMillis: Long = System.currentTimeMillis()
    ) {
        prefs.edit()
            .putInt(KEY_HOSTS_DOMAIN_COUNT, domainCount.coerceAtLeast(0))
            .putInt(KEY_HOSTS_ENTRY_COUNT, entryCount.coerceAtLeast(0))
            .putLong(KEY_HOSTS_LAST_SYNCED, syncedAtMillis)
            .apply()
        emitUpdate()
    }

    fun recordDnsStats(
        handledCount: Long,
        blockedCount: Long,
        lastBlockedDomain: String? = null,
        lastBlockedAtMillis: Long? = null,
        lastUpstreamUsed: String? = null
    ) {
        val editor = prefs.edit()
            .putLong(KEY_VPN_DNS_HANDLED, handledCount.coerceAtLeast(0L))
            .putLong(KEY_VPN_DNS_BLOCKED, blockedCount.coerceAtLeast(0L))
        if (!lastBlockedDomain.isNullOrBlank()) {
            editor.putString(KEY_VPN_LAST_BLOCKED_DOMAIN, lastBlockedDomain.trim().lowercase())
        }
        if (lastBlockedAtMillis != null && lastBlockedAtMillis > 0L) {
            editor.putLong(KEY_VPN_LAST_BLOCKED_AT, lastBlockedAtMillis)
        }
        if (!lastUpstreamUsed.isNullOrBlank()) {
            editor.putString(KEY_VPN_LAST_UPSTREAM_USED, lastUpstreamUsed.trim())
        }
        editor.apply()
        emitUpdate()
    }

    fun getDnsTransportMode(): DnsTransportMode {
        return DnsTransportMode.fromWire(prefs.getString(KEY_DNS_TRANSPORT_MODE, null))
    }

    fun setDnsTransportMode(mode: DnsTransportMode) {
        prefs.edit().putString(KEY_DNS_TRANSPORT_MODE, mode.wireValue).apply()
        emitUpdate()
    }

    fun canPackageBypassVpn(
        packageName: String,
        displayName: String = packageName,
        isKnownBlockedInDb: Boolean = false
    ): Boolean {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isBlank()) return false
        if (isKnownBlockedInDb) return false
        val catalog = com.example.data.catalog.BankingAppCatalog
        if (catalog.knownBankingApps.any { it.packageName.equals(cleanPkg, ignoreCase = true) }) {
            return false
        }
        if (catalog.isProtectedSettingsPackage(cleanPkg)) return false
        if (catalog.isLikelyBankOrMailApp(cleanPkg, displayName, learnedHabitTerms = getLearnedHabitTerms())) {
            return false
        }
        if (catalog.isLikelyCalAbleOrGovSavingsApp(cleanPkg, displayName)) return false
        if (catalog.isLikelyAiBuilderApp(cleanPkg, displayName)) return false
        return true
    }

    fun getVpnBypassPackages(): Set<String> {
        val raw = prefs.getStringSet(KEY_VPN_BYPASS_PACKAGES, null).orEmpty()
        return raw.map { it.trim() }
            .filter { it.isNotBlank() && canPackageBypassVpn(it, it) }
            .toSet()
    }

    fun addVpnBypassPackage(
        packageName: String,
        displayName: String = packageName,
        isKnownBlockedInDb: Boolean = false
    ): Boolean {
        val cleanPkg = packageName.trim()
        if (!canPackageBypassVpn(cleanPkg, displayName, isKnownBlockedInDb)) {
            return false
        }
        val updated = getVpnBypassPackages().toMutableSet().apply { add(cleanPkg) }
        prefs.edit().putStringSet(KEY_VPN_BYPASS_PACKAGES, updated).apply()
        emitUpdate()
        return true
    }

    fun removeVpnBypassPackage(packageName: String) {
        val cleanPkg = packageName.trim()
        val updated = getVpnBypassPackages().toMutableSet().apply { remove(cleanPkg) }
        prefs.edit().putStringSet(KEY_VPN_BYPASS_PACKAGES, updated).apply()
        emitUpdate()
    }

    fun setVpnBypassPackages(packages: Set<String>) {
        val sanitized = packages.map { it.trim() }
            .filter { it.isNotBlank() && canPackageBypassVpn(it, it) }
            .toSet()
        prefs.edit().putStringSet(KEY_VPN_BYPASS_PACKAGES, sanitized).apply()
        emitUpdate()
    }

    private fun migrateLegacyTermDurationsIfNeeded(nowMillis: Long = System.currentTimeMillis()) {
        val storedEnd = prefs.getLong(KEY_LOCK_END, 0L)
        var changed = false
        val editor = prefs.edit()
        if (storedEnd > nowMillis + TWELVE_HOUR_MAX_TOLERANCE_MS) {
            val (windowStart, windowEnd) = twelveHourWindowFor(nowMillis)
            editor.putLong(KEY_LOCK_START, windowStart)
            editor.putLong(KEY_LOCK_END, windowEnd)
            changed = true
        }
        val calStart = prefs.getLong(KEY_CALABLE_LOCK_START, 0L)
        val calEnd = prefs.getLong(KEY_CALABLE_LOCK_END, 0L)
        if (calStart > 0L && calEnd > addThreeMonths(calStart) + ONE_DAY_MS) {
            editor.putLong(KEY_CALABLE_LOCK_END, addThreeMonths(calStart))
            changed = true
        }
        if (changed) {
            editor.apply()
        }
    }

    private fun addTwelveHours(timeMillis: Long): Long {
        return timeMillis + TWELVE_HOURS_MS
    }

    private fun addThreeMonths(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            this.timeInMillis = timeMillis
            add(Calendar.MONTH, 3)
        }.timeInMillis
    }

    private fun emitUpdate() {
        _configFlow.value = readConfig()
    }

    private fun readConfig(): VaultSecurityConfig {
        return VaultSecurityConfig(
            isPinConfigured = isPinConfigured(),
            isSeparateAppPinConfigured = isSeparateAppPinConfigured(),
            isProtectionActive = prefs.getBoolean(KEY_PROTECTION_ACTIVE, false),
            isTamperGuardEnabled = prefs.getBoolean(KEY_TAMPER_GUARD, true),
            isInstallBlockerEnabled = prefs.getBoolean(KEY_INSTALL_BLOCKER, false),
            isAiStudioWebBlockerEnabled = prefs.getBoolean(KEY_AI_STUDIO_WEB_BLOCKER, true),
            isOnlineBankingWebBlockerEnabled = prefs.getBoolean(KEY_ONLINE_BANKING_WEB_BLOCKER, true),
            isCalAbleGovSavingsBlockerEnabled = prefs.getBoolean(KEY_CALABLE_GOV_SAVINGS_BLOCKER, true),
            autoRelockEveryTwelveHours = prefs.getBoolean(KEY_AUTO_RELOCK_2Y, true),
            autoRelockCalAbleEveryThreeMonths = prefs.getBoolean(KEY_AUTO_RELOCK_CALABLE_6M, true),
            lockCycleNumber = prefs.getInt(KEY_LOCK_CYCLE_NUMBER, 1),
            lockStartMillis = prefs.getLong(KEY_LOCK_START, 0L),
            lockEndMillis = prefs.getLong(KEY_LOCK_END, 0L),
            calAbleLockCycleNumber = prefs.getInt(KEY_CALABLE_LOCK_CYCLE_NUMBER, 1),
            calAbleLockStartMillis = prefs.getLong(KEY_CALABLE_LOCK_START, 0L),
            calAbleLockEndMillis = prefs.getLong(KEY_CALABLE_LOCK_END, 0L),
            savingsGoalCents = prefs.getLong(KEY_SAVINGS_GOAL_CENTS, 0L),
            failedPinAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockoutUntilMillis = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L),
            settingsGraceUntilMillis = prefs.getLong(KEY_SETTINGS_GRACE_UNTIL, 0L),
            oneTimePinUsedAtMillis = prefs.getLong(KEY_ONE_TIME_PIN_USED_AT, 0L),
            customBlockedUrls = getCustomBlockedUrls(),
            learnedBankPortals = getLearnedBankLoginPortals(),
            learnedHabitTerms = getLearnedHabitTerms(),
            learnedHabitCounts = getLearnedHabitCounts(),
            preferredBrowserPackage = getPreferredBrowserPackage(),
            last24x7HeartbeatMillis = prefs.getLong(KEY_LAST_24_7_HEARTBEAT, 0L),
            hostsDomainCount = prefs.getInt(KEY_HOSTS_DOMAIN_COUNT, 0),
            hostsEntryCount = prefs.getInt(KEY_HOSTS_ENTRY_COUNT, 0),
            hostsLastSyncedMillis = prefs.getLong(KEY_HOSTS_LAST_SYNCED, 0L),
            isVpnDnsBlockerEnabled = prefs.getBoolean(KEY_VPN_DNS_BLOCKER_ENABLED, true),
            vpnDnsQueriesHandled = prefs.getLong(KEY_VPN_DNS_HANDLED, 0L),
            vpnDnsQueriesBlocked = prefs.getLong(KEY_VPN_DNS_BLOCKED, 0L),
            lastBlockedDnsDomain = prefs.getString(KEY_VPN_LAST_BLOCKED_DOMAIN, null).orEmpty(),
            lastBlockedDnsAtMillis = prefs.getLong(KEY_VPN_LAST_BLOCKED_AT, 0L),
            dnsTransportMode = getDnsTransportMode(),
            vpnBypassPackages = getVpnBypassPackages(),
            lastDnsUpstreamUsed = prefs.getString(KEY_VPN_LAST_UPSTREAM_USED, null)
                ?: "DoH (cloudflare-dns.com / IPv6)"
        )
    }

    companion object {
        const val TWELVE_HOURS_MS: Long = 12L * 60L * 60L * 1000L
        private const val ONE_DAY_MS: Long = 24L * 60L * 60L * 1000L
        private const val TWELVE_HOUR_MAX_TOLERANCE_MS: Long = 14L * 60L * 60L * 1000L

        /**
         * Returns the most recent Monday at 9:00:00.000 PM (21:00) local time at or before [atMillis].
         */
        fun mostRecentMonday9PmMillis(atMillis: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = atMillis
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                set(Calendar.HOUR_OF_DAY, 21)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > atMillis) {
                cal.add(Calendar.DAY_OF_YEAR, -7)
            }
            return cal.timeInMillis
        }

        /**
         * Returns the next Monday at 9:00:00.000 PM (21:00) local time strictly after [atMillis].
         */
        fun nextMonday9PmMillis(atMillis: Long): Long {
            val anchor = mostRecentMonday9PmMillis(atMillis)
            return Calendar.getInstance().apply {
                timeInMillis = anchor
                add(Calendar.DAY_OF_YEAR, 7)
            }.timeInMillis
        }

        /**
         * Maps [atMillis] to its active 12-hourly lock window `(startMillis, endMillis)`
         * on the Monday 9:00 PM schedule (14 contiguous 12-hour slots per week).
         */
        fun twelveHourWindowFor(atMillis: Long): Pair<Long, Long> {
            val anchor = mostRecentMonday9PmMillis(atMillis)
            val nextAnchor = nextMonday9PmMillis(atMillis)
            val elapsed = (atMillis - anchor).coerceAtLeast(0L)
            val slotIndex = (elapsed / TWELVE_HOURS_MS).toInt().coerceIn(0, 13)
            val start = anchor + slotIndex * TWELVE_HOURS_MS
            val end = if (slotIndex == 13) {
                nextAnchor
            } else {
                minOf(anchor + (slotIndex + 1) * TWELVE_HOURS_MS, nextAnchor)
            }
            return start to end
        }

        private const val PREFS_NAME = "vaultlock_security_prefs"
        private const val KEY_PIN_HASH = "admin_pin_hash"
        private const val KEY_PIN_SALT = "admin_pin_salt"
        private const val KEY_APP_PIN_HASH = "separate_app_pin_hash"
        private const val KEY_APP_PIN_SALT = "separate_app_pin_salt"
        private const val KEY_PROTECTION_ACTIVE = "protection_active"
        private const val KEY_TAMPER_GUARD = "tamper_guard_enabled"
        private const val KEY_INSTALL_BLOCKER = "install_blocker_enabled"
        private const val KEY_AI_STUDIO_WEB_BLOCKER = "ai_studio_web_blocker_enabled"
        private const val KEY_ONLINE_BANKING_WEB_BLOCKER = "online_banking_web_blocker_enabled"
        private const val KEY_CALABLE_GOV_SAVINGS_BLOCKER = "calable_gov_savings_blocker_enabled"
        private const val KEY_AUTO_RELOCK_2Y = "auto_relock_every_2_years"
        private const val KEY_AUTO_RELOCK_CALABLE_6M = "auto_relock_calable_every_6_months"
        private const val KEY_LOCK_CYCLE_NUMBER = "lock_cycle_number"
        private const val KEY_LOCK_START = "lock_start_millis"
        private const val KEY_LOCK_END = "lock_end_millis"
        private const val KEY_CALABLE_LOCK_CYCLE_NUMBER = "calable_lock_cycle_number"
        private const val KEY_CALABLE_LOCK_START = "calable_lock_start_millis"
        private const val KEY_CALABLE_LOCK_END = "calable_lock_end_millis"
        private const val KEY_SAVINGS_GOAL_CENTS = "savings_goal_cents"
        private const val KEY_FAILED_ATTEMPTS = "failed_pin_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_millis"
        private const val KEY_APP_FAILED_ATTEMPTS = "separate_app_failed_pin_attempts"
        private const val KEY_APP_LOCKOUT_UNTIL = "separate_app_lockout_until_millis"
        private const val KEY_SETTINGS_GRACE_UNTIL = "settings_grace_until_millis"
        private const val KEY_SETTINGS_GRACE_TARGET = "settings_grace_target"
        private const val KEY_SOFTWARE_UPDATE_GRACE_UNTIL = "software_update_grace_until_millis"
        private const val KEY_BLUETOOTH_GRACE_UNTIL = "bluetooth_grace_until_millis"
        private const val KEY_OTHER_APP_UNINSTALL_GRACE_UNTIL = "other_app_uninstall_grace_until_millis"
        private const val KEY_TEMP_OVERRIDE_PKG = "temp_override_pkg"
        private const val KEY_TEMP_OVERRIDE_UNTIL = "temp_override_until"
        private const val KEY_ONE_TIME_PIN_USED_AT = "one_time_pin_used_at_millis"
        private const val KEY_CUSTOM_BLOCKED_URLS = "custom_blocked_urls"
        private const val KEY_LEARNED_BANK_PORTALS = "learned_bank_portals"
        private const val KEY_LEARNED_HABIT_TERMS = "learned_habit_terms"
        private const val KEY_LEARNED_HABIT_COUNTS = "learned_habit_counts"
        private const val KEY_PREFERRED_BROWSER_PACKAGE = "preferred_browser_package"
        private const val KEY_LAST_24_7_HEARTBEAT = "last_24_7_heartbeat_millis"
        private const val KEY_HOSTS_DOMAIN_COUNT = "hosts_domain_count"
        private const val KEY_HOSTS_ENTRY_COUNT = "hosts_entry_count"
        private const val KEY_HOSTS_LAST_SYNCED = "hosts_last_synced_millis"
        private const val KEY_VPN_DNS_BLOCKER_ENABLED = "vpn_dns_blocker_enabled"
        private const val KEY_VPN_DNS_HANDLED = "vpn_dns_handled"
        private const val KEY_VPN_DNS_BLOCKED = "vpn_dns_blocked"
        private const val KEY_VPN_LAST_BLOCKED_DOMAIN = "vpn_last_blocked_domain"
        private const val KEY_VPN_LAST_BLOCKED_AT = "vpn_last_blocked_at_millis"
        private const val KEY_DNS_TRANSPORT_MODE = "dns_transport_mode"
        private const val KEY_VPN_BYPASS_PACKAGES = "vpn_bypass_packages"
        private const val KEY_VPN_LAST_UPSTREAM_USED = "vpn_last_upstream_used"
        private const val MAX_ATTEMPTS_BEFORE_COOLDOWN = 5
    }
}
