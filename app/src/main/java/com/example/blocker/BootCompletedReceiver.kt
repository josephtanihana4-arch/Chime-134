package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.security.SecurityPrefs

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = SecurityPrefs(context)
            val config = prefs.getConfig()
            if (config.hasActiveTwoYearLock && !config.isProtectionActive) {
                prefs.setProtectionActive(true)
            }
            if (config.isProtectionActive || config.hasActiveTwoYearLock) {
                BlockerMonitorService.start(context)
            }
        }
    }
}
