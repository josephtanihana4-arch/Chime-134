package com.example.blocker

import android.content.Context
import com.example.data.catalog.DomainListRegistry
import com.example.data.catalog.GlobalBankDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BankingHostsSyncStatus(
    val filePath: String,
    val uniqueDomainCount: Int,
    val hostEntryCount: Int,
    val lastSyncedMillis: Long,
    val scheduleMode: String = BankingHostsBlockerEngine.SCHEDULE_MODE_24_7
)

/**
 * 24/7 All-Banking Hosts Blocker Engine.
 *
 * Adapts the Python Website Blocker pattern (`127.0.0.1 <domain>` + `127.0.0.1 www.<domain>`
 * entries synchronized continuously by a background daemon) specifically for ALL banking websites
 * and modified to run 24/7 nonstop (hours 0..23, zero off-hours unblocking) across VaultLock's
 * Link Guard, Clipboard Listener, Foreground Monitor, and exportable local hosts rules file.
 *
 * Note: Non-rooted Android prevents modifying /system/etc/hosts directly, so this engine writes
 * a real local hosts blocklist file in app storage and enforces every host rule in real time
 * through Android Link Guard, UsageStats, Clipboard, and Watchdog services with zero simulation.
 */
object BankingHostsBlockerEngine {

    const val HOSTS_REDIRECT_IP = "127.0.0.1"
    const val HOSTS_FILENAME = "vaultlock_24_7_banking_hosts.txt"
    const val SCHEDULE_MODE_24_7 = "24/7 NONSTOP (00:00–23:59) • OFF-HOURS UNBLOCKING DISABLED"

    /**
     * Unlike a 9 AM–5 PM work-hours blocker that restores sites after hours,
     * VaultLock's all-banking blocker runs 24/7 for every hour of the day (0..23).
     */
    fun is24x7BlockingActiveForHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean {
        return hourOfDay in 0..23
    }

    /**
     * Collects all canonical banking and AI Studio/builder domains and generates both `<domain>`
     * and `www.<domain>` host entries (matching the hosts-file website blocker structure).
     */
    fun buildAllBankingHostEntries(
        extraRules: Collection<String> = emptyList(),
        includeAiDomains: Boolean = true,
        includeCalAbleGovSavings: Boolean = true
    ): List<String> {
        val rawRules = LinkedHashSet<String>(24_000)
        rawRules.addAll(WebBlockFilter.onlineBankingAndPrepaidDomains)
        rawRules.addAll(WebBlockFilter.explicitBlockedLoginPrefixes)
        rawRules.addAll(DomainListRegistry.getBlockedBankDomains())
        if (includeCalAbleGovSavings) {
            rawRules.addAll(WebBlockFilter.calAbleAndGovSavingsDomains)
        }
        if (includeAiDomains) {
            rawRules.addAll(WebBlockFilter.aiStudioDomains)
            rawRules.addAll(WebBlockFilter.googleResearchEngineeringDomains)
        }
        GlobalBankDirectory.seedSites.forEach { seed ->
            val aiAllowed = includeAiDomains || seed.category != GlobalBankDirectory.CAT_AI_BUILDER
            val calAbleAllowed = includeCalAbleGovSavings || seed.category != GlobalBankDirectory.CAT_GOV_SAVINGS
            // treasurer.ca.gov/calable is enforced at path level via LinkGuard/WebBlockFilter;
            // keep bare treasurer.ca.gov out of domain-wide hosts sinkhole.
            val isBareTreasurerRule = seed.rule.startsWith("treasurer.ca.gov", ignoreCase = true)
            if (aiAllowed && calAbleAllowed && !isBareTreasurerRule) {
                rawRules.add(seed.rule)
            }
        }
        rawRules.addAll(extraRules)

        val entries = LinkedHashSet<String>(42_000)
        for (rule in rawRules) {
            if (rule.startsWith("treasurer.ca.gov", ignoreCase = true) ||
                rule.startsWith("www.treasurer.ca.gov", ignoreCase = true)
            ) {
                continue
            }
            val host = WebBlockFilter.extractHostFromUrl(rule)
            if (host.isBlank() || !host.contains('.')) continue
            if (WebBlockFilter.isAllowlistedAiResumeHost(host)) continue
            val isAiDomain = includeAiDomains && WebBlockFilter.isAiStudioOrGoogleResearchHost(host)
            val isCalAbleGovDomain = includeCalAbleGovSavings && WebBlockFilter.isCalAbleOrGovSavingsHost(host)
            if (!isAiDomain && !isCalAbleGovDomain && WebBlockFilter.isSafeCommonHost(host)) continue
            if (!includeAiDomains && WebBlockFilter.isAiStudioOrGoogleResearchHost(host)) continue
            if (!includeCalAbleGovSavings && WebBlockFilter.isCalAbleOrGovSavingsHost(host)) continue
            if (host.endsWith(".edu") || (host.endsWith(".gov") && !isCalAbleGovDomain) || host.endsWith(".ac.uk")) continue

            entries.add(host)
            if (!host.startsWith("www.")) {
                val firstDot = host.indexOf('.')
                val secondDot = if (firstDot >= 0) host.indexOf('.', firstDot + 1) else -1
                if (firstDot > 0 && secondDot < 0) {
                    entries.add("www.$host")
                }
            }
        }
        return entries.sorted()
    }

    fun generateHostsFileContent(
        hostEntries: List<String>,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(updatedAtMillis))
        val uniqueApexCount = hostEntries.map { it.removePrefix("www.") }.toSet().size
        return buildString(capacity = hostEntries.size * 34 + 512) {
            appendLine("# =====================================================================")
            appendLine("# VaultLock 24/7 Banking, AI Studio & AI Builder Hosts Blocklist")
            appendLine("# Schedule: $SCHEDULE_MODE_24_7")
            appendLine("# Unique Blocked Domains: $uniqueApexCount")
            appendLine("# Active 127.0.0.1 Entries: ${hostEntries.size}")
            appendLine("# Synced At: $formattedTime")
            appendLine("# =====================================================================")
            for (host in hostEntries) {
                append(HOSTS_REDIRECT_IP)
                append(' ')
                appendLine(host)
            }
        }
    }

    suspend fun syncHostsBlocklistFile(
        context: Context,
        extraRules: Collection<String> = emptyList(),
        includeAiDomains: Boolean = true,
        includeCalAbleGovSavings: Boolean = true
    ): BankingHostsSyncStatus = withContext(Dispatchers.IO) {
        val entries = buildAllBankingHostEntries(
            extraRules = extraRules,
            includeAiDomains = includeAiDomains,
            includeCalAbleGovSavings = includeCalAbleGovSavings
        )
        val now = System.currentTimeMillis()
        val targetFile = File(context.filesDir, HOSTS_FILENAME)
        val uniqueApexCount = entries.mapTo(HashSet(entries.size)) { it.removePrefix("www.") }.size
        val content = generateHostsFileContent(entries, now)
        val tempFile = File(context.filesDir, "$HOSTS_FILENAME.tmp")
        tempFile.writeText(content, Charsets.UTF_8)
        if (!tempFile.renameTo(targetFile)) {
            targetFile.writeText(content, Charsets.UTF_8)
            tempFile.delete()
        }
        BankingHostsSyncStatus(
            filePath = targetFile.absolutePath,
            uniqueDomainCount = uniqueApexCount,
            hostEntryCount = entries.size,
            lastSyncedMillis = now
        )
    }

    fun getHostsFile(context: Context): File = File(context.filesDir, HOSTS_FILENAME)

    suspend fun readHostsPreview(context: Context, maxLines: Int = 90): String = withContext(Dispatchers.IO) {
        val file = getHostsFile(context)
        if (!file.exists()) return@withContext ""
        file.bufferedReader(Charsets.UTF_8).use { reader ->
            buildString {
                var count = 0
                while (count < maxLines) {
                    val line = reader.readLine() ?: break
                    appendLine(line)
                    count++
                }
            }
        }
    }

    suspend fun readFullHostsFile(context: Context): String = withContext(Dispatchers.IO) {
        val file = getHostsFile(context)
        if (!file.exists()) {
            val entries = buildAllBankingHostEntries()
            generateHostsFileContent(entries)
        } else {
            file.readText(Charsets.UTF_8)
        }
    }

    fun buildNormalizedApexSet(hostEntries: Set<String>): Set<String> {
        val apexes = HashSet<String>(hostEntries.size)
        for (entry in hostEntries) {
            val clean = entry.trim().lowercase().trimEnd('.').removePrefix("www.")
            if (clean.isNotEmpty()) {
                apexes.add(clean)
            }
        }
        return apexes
    }

    fun matchesHostsEntries(urlOrHost: String?, hostEntries: Set<String>): Boolean {
        if (hostEntries.isEmpty()) return false
        val host = WebBlockFilter.extractHostFromUrl(urlOrHost)
        if (host.isBlank()) return false
        if (hostEntries.contains(host) || hostEntries.contains("www.$host")) return true
        val stripped = host.removePrefix("www.")
        if (stripped != host && hostEntries.contains(stripped)) return true

        // Walk parent domain labels in O(labelCount) HashSet lookups instead of scanning all host entries.
        var dotIdx = host.indexOf('.')
        while (dotIdx >= 0 && dotIdx + 1 < host.length) {
            val parent = host.substring(dotIdx + 1)
            if (hostEntries.contains(parent) || hostEntries.contains("www.$parent")) {
                return true
            }
            dotIdx = host.indexOf('.', dotIdx + 1)
        }
        return false
    }
}
