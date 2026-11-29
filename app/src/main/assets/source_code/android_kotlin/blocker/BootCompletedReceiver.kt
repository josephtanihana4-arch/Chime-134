package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.security.SecurityPrefs

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isRestartAction = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == WatchdogScheduler.ACTION_WATCHDOG_RESTART

        if (isRestartAction) {
            val prefs = SecurityPrefs(context)
            prefs.checkAndRolloverThreeMonthCycleIfNeeded()
            prefs.checkAndRolloverCalAbleThreeMonthCycleIfNeeded()
            val config = prefs.getConfig()
            val hasAnyActiveLock = config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
            if (hasAnyActiveLock && !config.isProtectionActive) {
                prefs.setProtectionActive(true)
            }
            if (config.isProtectionActive || hasAnyActiveLock) {
                BlockerMonitorService.start(context)
                if (config.isVpnDnsBlockerEnabled && BankingDnsVpnService.isPrepared(context)) {
                    BankingDnsVpnService.start(context)
                }
                WatchdogScheduler.ensure24x7WatchdogScheduled(context)
            }
        }
    }
}
