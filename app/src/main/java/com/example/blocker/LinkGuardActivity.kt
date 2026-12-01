package com.example.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.data.catalog.DomainListRegistry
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
        val calAbleEnabled = config.isCalAbleGovSavingsBlockerEnabled || config.hasActiveCalAbleThreeMonthLock
        val isShieldArmed = config.isProtectionActive ||
            config.hasActiveThreeMonthLock ||
            config.isUnlockForbiddenInThreeMonthUnit ||
            config.hasActiveCalAbleThreeMonthLock ||
            config.isCalAbleUnlockForbiddenInThreeMonthUnit

        activityScope.launch {
            val forbiddenSiteRules = withContext(Dispatchers.IO) {
                DomainListRegistry.ensureLoaded(this@LinkGuardActivity)
                repository.getAllForbiddenSiteRules()
            }
            val allBlockedRules = config.customBlockedUrls + config.learnedBankPortals + forbiddenSiteRules
            val effectiveRules = allBlockedRules.filterNot { rule ->
                val rHost = WebBlockFilter.extractHostFromUrl(rule)
                val skipAi = !config.isAiStudioWebBlockerEnabled &&
                    rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
                val skipCalAble = !calAbleEnabled &&
                    (WebBlockFilter.isCalAbleOrGovSavingsHost(rHost) || WebBlockFilter.isCalAbleOrGovSavingsUrl(rule))
                skipAi || skipCalAble
            }.toSet()
            val learnedHabits = config.learnedHabitTerms
            val allBankingHosts = withContext(Dispatchers.Default) {
                BankingHostsBlockerEngine.buildAllBankingHostEntries(
                    extraRules = effectiveRules,
                    includeAiDomains = config.isAiStudioWebBlockerEnabled,
                    includeCalAbleGovSavings = calAbleEnabled
                ).toSet()
            }

            val isCalAbleGovLink = calAbleEnabled && (
                WebBlockFilter.isCalAbleOrGovSavingsUrl(targetUrl) ||
                    WebBlockFilter.isCalAbleOrGovSavingsHost(host)
                )

            val isAiStudioOrBuilderLink = config.isAiStudioWebBlockerEnabled && (
                WebBlockFilter.isAiStudioOrAiBuilderUrl(targetUrl) ||
                    WebBlockFilter.isAiStudioOrGoogleResearchHost(host)
                )

            var isBankingLogin = config.isOnlineBankingWebBlockerEnabled &&
                !isAiStudioOrBuilderLink && !isCalAbleGovLink && (
                    WebBlockFilter.isBankingLoginUrl(targetUrl) ||
                        WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
                        WebBlockFilter.matchesCustomBlockedRule(targetUrl, effectiveRules) ||
                        WebBlockFilter.matchesLearnedHabitTerms(host, learnedHabits) ||
                        BankingHostsBlockerEngine.matchesHostsEntries(targetUrl, allBankingHosts)
                    )

            var isBlocked = isShieldArmed && BankingHostsBlockerEngine.is24x7BlockingActiveForHour() &&
                (isCalAbleGovLink || isAiStudioOrBuilderLink || isBankingLogin || WebBlockFilter.isBlockedUrl(
                    url = targetUrl,
                    blockAiStudio = config.isAiStudioWebBlockerEnabled,
                    blockOnlineAndPrepaidBanks = config.isOnlineBankingWebBlockerEnabled,
                    customBlockedUrls = effectiveRules,
                    learnedHabitTerms = learnedHabits,
                    blockCalAbleGovSavings = calAbleEnabled
                ))

            var probedName: String? = null

            // Real-time internet bank portal exploration for unfamiliar domains
            val isExplicitAllowlistedAiResume = WebBlockFilter.isAllowlistedAiResumeHost(host) ||
                WebBlockFilter.isAllowlistedAiResumeUrl(targetUrl)
            if (!isBlocked && !isExplicitAllowlistedAiResume && isShieldArmed && config.isOnlineBankingWebBlockerEnabled &&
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
                    (isAiStudioOrBuilderLink || WebBlockFilter.isAiStudioHost(host) || isGoogleResearchLink)

                withContext(Dispatchers.IO) {
                    repository.incrementForbiddenSiteBlockedCount(targetUrl)
                    if (isCalAbleGovLink) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_WEB_BLOCKED,
                            title = "Blocked CalABLE / Gov Savings Portal (3-Month Lock)",
                            detail = "Link Guard blocked $host ($targetUrl) under the recurring 3-month CalABLE & Government Savings lock cycle #${config.calAbleLockCycleNumber}.",
                            packageName = host
                        )
                    } else if (isBankingLogin && !isAiStudioLink) {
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
                                detail = "Link Guard blocked $host ($targetUrl) using live Forbidden Sites listing.",
                                packageName = host
                            )
                        }
                    } else {
                        repository.logSecurityEvent(
                            eventType = if (isAiStudioLink) {
                                VaultRepository.EVENT_GOOGLE_RESEARCH_BLOCKED
                            } else {
                                VaultRepository.EVENT_WEB_BLOCKED
                            },
                            title = when {
                                isGoogleResearchLink -> "Blocked Google AI Studio / Research Link"
                                isAiStudioLink -> "Blocked AI Builder Website / Play Store Link"
                                isChimeLink -> "Blocked Chime Login Link"
                                else -> "Blocked Forbidden Bank Web Link"
                            },
                            detail = "Link Guard blocked $host ($targetUrl) across DNS VPN & Play Store browsers.",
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
                            isCalAbleGovLink -> "CalABLE & Gov Savings (${host.ifBlank { "calable.ca.gov" }})"
                            isGoogleResearchLink -> "Google AI Studio (${host.ifBlank { "aistudio.google.com" }})"
                            isAiStudioLink -> "AI Builder Blocked (${host.ifBlank { "Web / Play Store" }})"
                            isChimeLink -> "Chime Web Login (${host.ifBlank { "app.chime.com/login" }})"
                            probedName != null -> "Forbidden Bank Portal ($probedName)"
                            else -> "Forbidden Bank Portal (${host.ifBlank { "Web" }})"
                        }
                    )
                    putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
                    putExtra(BlockedOverlayActivity.EXTRA_IS_CALABLE_SHIELD, isCalAbleGovLink)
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
