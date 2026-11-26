package com.example.blocker

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Intercepts external HTTP/HTTPS links routed to VaultLock without using any VPN or DNS.
 * Chime login links (e.g., https://app.chime.com/login?...), banking institutions,
 * online banking, prepaid banks, Yahoo Mail, and blocked custom URLs are intercepted
 * immediately with BlockedOverlayActivity; safe research and video links are forwarded
 * cleanly to an external browser.
 */
class LinkGuardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetUrl = intent?.dataString?.trim().orEmpty()
        if (targetUrl.isBlank()) {
            finish()
            return
        }

        val repository = VaultRepository.getInstance(this)
        val config = repository.securityPrefs.getConfig()
        val host = WebBlockFilter.extractHostFromUrl(targetUrl)
        val isShieldArmed = config.isProtectionActive ||
            config.hasActiveTwoYearLock ||
            config.isUnlockForbiddenInTwoYearUnit

        val allBlockedRules = config.customBlockedUrls + config.learnedBankPortals
        val learnedHabits = config.learnedHabitTerms
        val isBankingLogin = WebBlockFilter.isBankingLoginUrl(targetUrl) ||
            WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
            WebBlockFilter.matchesCustomBlockedRule(targetUrl, allBlockedRules) ||
            WebBlockFilter.matchesLearnedHabitTerms(host, learnedHabits)

        val isBlocked = isShieldArmed && (isBankingLogin || WebBlockFilter.isBlockedUrl(
            url = targetUrl,
            blockAiStudio = config.isAiStudioWebBlockerEnabled,
            blockOnlineAndPrepaidBanks = config.isOnlineBankingWebBlockerEnabled,
            customBlockedUrls = allBlockedRules,
            learnedHabitTerms = learnedHabits
        ))

        if (isBlocked) {
            val isChimeLink = host.contains("chime") ||
                targetUrl.contains("chime.com", ignoreCase = true)
            val isGoogleResearchLink = config.isAiStudioWebBlockerEnabled &&
                (WebBlockFilter.isGoogleResearchEngineeringUrl(targetUrl) ||
                    WebBlockFilter.isGoogleResearchEngineeringHost(host))
            val isAiStudioLink = config.isAiStudioWebBlockerEnabled &&
                (WebBlockFilter.isAiStudioHost(host) || isGoogleResearchLink)

            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                if (isBankingLogin && !isAiStudioLink) {
                    val learned = repository.learnAndBlockBankingPortal(
                        url = targetUrl,
                        habitCategory = if (isChimeLink) {
                            com.example.cloud.HabitCategory.PREPAID_LOGIN
                        } else {
                            com.example.cloud.HabitCategory.WEB_PORTAL_LOGIN
                        }
                    )
                    if (learned == null) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_WEB_BLOCKED,
                            title = if (isChimeLink) "Blocked Chime Login Link" else "Blocked Banking Login Portal",
                            detail = "Link Guard blocked $host ($targetUrl) without VPN or DNS.",
                            packageName = host
                        )
                    }
                } else {
                    repository.logSecurityEvent(
                        eventType = if (isGoogleResearchLink) {
                            VaultRepository.EVENT_GOOGLE_RESEARCH_BLOCKED
                        } else {
                            VaultRepository.EVENT_WEB_BLOCKED
                        },
                        title = when {
                            isGoogleResearchLink -> "Blocked Google Research Engineering Link"
                            isChimeLink -> "Blocked Chime Login Link"
                            isAiStudioLink -> "Blocked AI Studio Web Link"
                            else -> "Blocked Banking / Prepaid Web Link"
                        },
                        detail = "Link Guard blocked $host ($targetUrl) without VPN or DNS.",
                        packageName = host
                    )
                }
            }
            val shieldIntent = Intent(this, BlockedOverlayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, host.ifBlank { targetUrl })
                putExtra(
                    BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME,
                    when {
                        isGoogleResearchLink -> "Google Research Engineering (${host.ifBlank { "research.google" }})"
                        isChimeLink -> "Chime Web Login (${host.ifBlank { "app.chime.com/login" }})"
                        isAiStudioLink -> "AI Studio (${host.ifBlank { "Web" }})"
                        else -> "Learned Bank Login Portal (${host.ifBlank { "Web" }})"
                    }
                )
                putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
            }
            startActivity(shieldIntent)
        } else {
            forwardToExternalBrowser(targetUrl)
        }

        finish()
    }

    private fun forwardToExternalBrowser(targetUrl: String) {
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                viewIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(viewIntent, PackageManager.MATCH_ALL)
        }
        val externalBrowserPkg = candidates
            .firstOrNull { it.activityInfo.packageName != packageName }
            ?.activityInfo
            ?.packageName
        if (!externalBrowserPkg.isNullOrBlank()) {
            val externalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(externalBrowserPkg)
            }
            try {
                startActivity(externalIntent)
            } catch (_: Exception) {
            }
        }
    }
}
