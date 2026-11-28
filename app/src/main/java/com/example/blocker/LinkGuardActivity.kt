package com.example.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.data.repository.VaultRepository
import com.example.security.SystemPermissionsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Intercepts external HTTP/HTTPS links routed to VaultLock without using any VPN, DNS,
 * VPS, or built-in browser.
 *
 * Checks against:
 * 1) All forbidden bank websites & login portals indexed in Room (Global directory + FDIC + Wikidata + learned portals)
 * 2) Chime, prepaid, credit union, and banking login URL heuristics
 * 3) Live internet portal probing for unfamiliar non-safe domains before opening any Play Store browser
 */
class LinkGuardActivity : ComponentActivity() {

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rawSharedText = intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val targetUrl = intent?.dataString?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: WebBlockFilter.extractFirstUrlFromText(rawSharedText).orEmpty()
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

        activityScope.launch {
            val forbiddenSiteRules = withContext(Dispatchers.IO) {
                repository.getAllForbiddenSiteRules()
            }
            val allBlockedRules = config.customBlockedUrls + config.learnedBankPortals + forbiddenSiteRules
            val learnedHabits = config.learnedHabitTerms
            val allBankingHosts = withContext(Dispatchers.Default) {
                BankingHostsBlockerEngine.buildAllBankingHostEntries(allBlockedRules).toSet()
            }

            var isBankingLogin = WebBlockFilter.isBankingLoginUrl(targetUrl) ||
                WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
                WebBlockFilter.matchesCustomBlockedRule(targetUrl, allBlockedRules) ||
                WebBlockFilter.matchesLearnedHabitTerms(host, learnedHabits) ||
                BankingHostsBlockerEngine.matchesHostsEntries(targetUrl, allBankingHosts)

            var isBlocked = isShieldArmed && BankingHostsBlockerEngine.is24x7BlockingActiveForHour() &&
                (isBankingLogin || WebBlockFilter.isBlockedUrl(
                    url = targetUrl,
                    blockAiStudio = config.isAiStudioWebBlockerEnabled,
                    blockOnlineAndPrepaidBanks = config.isOnlineBankingWebBlockerEnabled,
                    customBlockedUrls = allBlockedRules,
                    learnedHabitTerms = learnedHabits
                ))

            var probedName: String? = null

            // Real-time internet bank portal exploration for unfamiliar domains (zero VPN/DNS/VPS)
            if (!isBlocked && isShieldArmed && config.isOnlineBankingWebBlockerEnabled &&
                host.isNotBlank() && !WebBlockFilter.isSafeCommonHost(host)
            ) {
                val probedSite = withTimeoutOrNull(1_600L) {
                    repository.exploreAndBlockSingleUrlOnInternet(targetUrl)
                }
                if (probedSite != null) {
                    isBankingLogin = true
                    isBlocked = true
                    probedName = probedSite.institutionName
                }
            }

            if (isBlocked) {
                val isChimeLink = host.contains("chime") ||
                    targetUrl.contains("chime.com", ignoreCase = true)
                val isGoogleResearchLink = config.isAiStudioWebBlockerEnabled &&
                    (WebBlockFilter.isGoogleResearchEngineeringUrl(targetUrl) ||
                        WebBlockFilter.isGoogleResearchEngineeringHost(host))
                val isAiStudioLink = config.isAiStudioWebBlockerEnabled &&
                    (WebBlockFilter.isAiStudioHost(host) || isGoogleResearchLink)

                withContext(Dispatchers.IO) {
                    repository.incrementForbiddenSiteBlockedCount(targetUrl)
                    if (isBankingLogin && !isAiStudioLink) {
                        val learned = repository.learnAndBlockBankingPortal(
                            url = targetUrl,
                            habitTermHint = probedName,
                            habitCategory = if (isChimeLink) {
                                HabitCategory.PREPAID_LOGIN
                            } else {
                                HabitCategory.WEB_PORTAL_LOGIN
                            }
                        )
                        if (learned == null) {
                            repository.logSecurityEvent(
                                eventType = VaultRepository.EVENT_WEB_BLOCKED,
                                title = if (isChimeLink) "Blocked Chime Login Link" else "Blocked Banking Login Portal",
                                detail = "Link Guard blocked $host ($targetUrl) using live Forbidden Bank Sites listing.",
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
                                else -> "Blocked Forbidden Bank Web Link"
                            },
                            detail = "Link Guard blocked $host ($targetUrl) without VPN or DNS.",
                            packageName = host
                        )
                    }
                }

                val shieldIntent = Intent(this@LinkGuardActivity, BlockedOverlayActivity::class.java).apply {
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
                            probedName != null -> "Forbidden Bank Portal ($probedName)"
                            else -> "Forbidden Bank Portal (${host.ifBlank { "Web" }})"
                        }
                    )
                    putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
                }
                startActivity(shieldIntent)
            } else {
                SystemPermissionsHelper.launchThirdPartyBrowser(
                    context = this@LinkGuardActivity,
                    targetUrl = targetUrl,
                    preferredPackage = config.preferredBrowserPackage
                )
            }

            finish()
        }
    }
}
