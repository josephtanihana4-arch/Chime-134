package com.example.blocker

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.example.data.repository.VaultRepository
import com.example.security.SecurityPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Persistent Android JobScheduler 24/7 watchdog that ensures VaultLock's foreground
 * banking & hosts blocker service keeps running across Doze, OEM kills, and reboots.
 */
class BlockerWatchdogJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val appContext = applicationContext
        jobScope.launch {
            try {
                val repo = VaultRepository.getInstance(appContext)
                repo.ensureSeeded()
                val config = repo.securityPrefs.getConfig()
                val hasAnyActiveLock = config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
                if (hasAnyActiveLock && !config.isProtectionActive) {
                    repo.securityPrefs.setProtectionActive(true)
                }
                val updated = repo.securityPrefs.getConfig()
                if (updated.isProtectionActive || updated.hasActiveThreeMonthLock || updated.hasActiveCalAbleThreeMonthLock) {
                    if (!BankingHostsBlockerEngine.getHostsFile(appContext).exists()) {
                        val rules = repo.getAllForbiddenSiteRules() +
                            updated.customBlockedUrls +
                            updated.learnedBankPortals
                        val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(appContext, rules)
                        repo.securityPrefs.recordHostsSyncStats(
                            domainCount = syncStatus.uniqueDomainCount,
                            entryCount = syncStatus.hostEntryCount,
                            syncedAtMillis = syncStatus.lastSyncedMillis
                        )
                    }
                    repo.securityPrefs.record24x7Heartbeat()
                    if (!BlockerMonitorService.isRunning) {
                        BlockerMonitorService.start(appContext)
                    }
                    if (updated.isVpnDnsBlockerEnabled &&
                        BankingDnsVpnService.isPrepared(appContext) &&
                        !BankingDnsVpnService.isRunning
                    ) {
                        BankingDnsVpnService.start(appContext)
                    }
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        return true
    }
}

object WatchdogScheduler {

    const val WATCHDOG_JOB_ID = 4109
    private const val WATCHDOG_INTERVAL_MS = 15L * 60L * 1000L
    private const val RESTART_REQUEST_CODE = 4110
    const val ACTION_WATCHDOG_RESTART = "com.example.blocker.ACTION_WATCHDOG_RESTART"

    fun ensure24x7WatchdogScheduled(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        val existing = scheduler.getPendingJob(WATCHDOG_JOB_ID)
        if (existing != null) return true

        val component = ComponentName(context, BlockerWatchdogJobService::class.java)
        val jobInfo = JobInfo.Builder(WATCHDOG_JOB_ID, component)
            .setPeriodic(WATCHDOG_INTERVAL_MS)
            .setPersisted(true)
            .build()
        return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
    }

    fun is24x7WatchdogScheduled(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        return scheduler.getPendingJob(WATCHDOG_JOB_ID) != null
    }

    fun cancelWatchdog(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return
        scheduler.cancel(WATCHDOG_JOB_ID)
    }

    fun scheduleImmediateRestartAlarm(context: Context, delayMs: Long = 1_500L) {
        val prefs = SecurityPrefs(context)
        val config = prefs.getConfig()
        if (!config.isProtectionActive && !config.hasActiveThreeMonthLock && !config.hasActiveCalAbleThreeMonthLock) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val restartIntent = Intent(context, BootCompletedReceiver::class.java).apply {
            action = ACTION_WATCHDOG_RESTART
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            RESTART_REQUEST_CODE,
            restartIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + delayMs,
            pendingIntent
        )
    }
}
