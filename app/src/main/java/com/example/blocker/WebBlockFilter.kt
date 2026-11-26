package com.example.blocker

import java.net.URI

/**
 * Pure Kotlin HTTP/HTTPS URL and hostname filter for VaultLock's Link Guard
 * and in-app Safe Research Browser.
 *
 * Operates strictly at the URL/WebView navigation layer with NO VPN and NO DNS interception.
 */
object WebBlockFilter {

    val aiStudioDomains: Set<String> = setOf(
        "aistudio.google.com",
        "makersuite.google.com",
        "alkalimakersuite-pa.clients6.google.com",
        "aistudio.sandbox.google.com",
        "ai.studio",
        "aistudio.google",
        "ai.google.dev",
        "developers.generativeai.google",
        "aistudio.dev",
        "aiplatform.google"
    )

    val googleResearchEngineeringDomains: Set<String> = setOf(
        "research.google",
        "research.google.com",
        "deepmind.google",
        "deepmind.com",
        "labs.google",
        "labs.google.com",
        "experiments.withgoogle.com",
        "colab.research.google.com",
        "colab.google",
        "colab.google.com",
        "notebooklm.google",
        "notebooklm.google.com",
        "ai.google",
        "ai.google.dev",
        "developers.generativeai.google",
        "generativeai.google",
        "aistudio.google.com",
        "makersuite.google.com",
        "alkalimakersuite-pa.clients6.google.com",
        "aistudio.sandbox.google.com",
        "ai.studio",
        "aistudio.google",
        "aistudio.dev",
        "aiplatform.google"
    )

    private val googleResearchAndEngineeringPaths: List<String> = listOf(
        "cloud.google.com/vertex-ai",
        "console.cloud.google.com/vertex-ai",
        "console.cloud.google.com/ai",
        "cloud.google.com/ai-platform",
        "console.cloud.google.com/ai-platform",
        "cloud.google.com/generative-ai-studio",
        "google.com/research",
        "google.com/labs"
    )

    val prepaidBankDomains: Set<String> = setOf(
        "chime.com",
        "app.chime.com",
        "member.chime.com",
        "login.chime.com",
        "auth.chime.com",
        "www.chime.com",
        "chimebank.com",
        "netspend.com",
        "mynetspend.com",
        "greendot.com",
        "go2bank.com",
        "gobank.com",
        "bluebird.com",
        "serve.com",
        "walmartmoneycard.com",
        "brinksprepaid.com",
        "brinksmoney.com",
        "aceflareaccount.com",
        "rushcard.com",
        "payfare.com",
        "sprucemoney.com",
        "accountnow.com",
        "kaiku.com",
        "payactiv.com",
        "dailypay.com",
        "payoneer.com",
        "skrill.com",
        "neteller.com",
        "step.com",
        "one.app",
        "onepay.com",
        "current.com",
        "varomoney.com",
        "varo.com",
        "dave.com",
        "moneylion.com",
        "hellobrigit.com",
        "cash.app",
        "venmo.com",
        "paypal.com",
        "zellepay.com"
    )

    val bankingInstitutionDomains: Set<String> = setOf(
        "chase.com",
        "bankofamerica.com",
        "bofa.com",
        "wellsfargo.com",
        "capitalone.com",
        "citi.com",
        "citibank.com",
        "citicards.com",
        "usbank.com",
        "pnc.com",
        "td.com",
        "tdbank.com",
        "truist.com",
        "regions.com",
        "53.com",
        "huntington.com",
        "citizensbank.com",
        "key.com",
        "mtb.com",
        "bmo.com",
        "bmo.us",
        "usaa.com",
        "navyfederal.org",
        "penfed.org",
        "becu.org",
        "alliantcreditunion.org",
        "sofi.com",
        "ally.com",
        "discover.com",
        "discoverbank.com",
        "marcus.com",
        "synchrony.com",
        "mysynchrony.com",
        "barclaysus.com",
        "americanexpress.com",
        "hsbc.com",
        "santanderbank.com",
        "revolut.com",
        "wise.com",
        "n26.com",
        "monzo.com",
        "schwab.com",
        "fidelity.com",
        "vanguard.com",
        "etrade.com",
        "robinhood.com",
        "coinbase.com",
        "mail.yahoo.com",
        "login.yahoo.com"
    )

    val explicitBlockedLoginPrefixes: List<String> = listOf(
        "app.chime.com/login",
        "app.chime.com/signin",
        "app.chime.com/auth",
        "chime.com/login",
        "www.chime.com/login",
        "member.chime.com",
        "login.chime.com",
        "auth.chime.com"
    )

    private val bankingHostKeywords: List<String> = listOf(
        "onlinebanking",
        "netbanking",
        "ebanking",
        "mobilebanking",
        "internetbanking",
        "webbanking",
        "prepaid",
        "netspend",
        "greendot",
        "go2bank",
        "gobank",
        "moneycard",
        "creditunion",
        "banklogin",
        "banking",
        "bankof",
        "chimebank",
        "wellsfargo",
        "bankofamerica",
        "capitalone",
        "citibank",
        "navyfederal",
        "varomoney",
        "moneylion"
    )

    private val researchAndVideoSafeDomains: Set<String> = setOf(
        "google.com",
        "youtube.com",
        "youtu.be",
        "ytimg.com",
        "youtube-nocookie.com",
        "googlevideo.com",
        "wikipedia.org",
        "wikimedia.org",
        "github.com",
        "stackoverflow.com",
        "reddit.com",
        "vimeo.com",
        "dailymotion.com",
        "twitch.tv",
        "khanacademy.org",
        "coursera.org",
        "arxiv.org",
        "bing.com",
        "duckduckgo.com",
        "nih.gov",
        "britannica.com",
        "archive.org",
        "mozilla.org",
        "android.com",
        "microsoft.com",
        "apple.com",
        "medium.com",
        "substack.com",
        "quora.com",
        "w3schools.com",
        "openai.com",
        "chatgpt.com",
        "claude.ai",
        "anthropic.com",
        "perplexity.ai",
        "reuters.com",
        "apnews.com",
        "bbc.com",
        "npr.org",
        "search.yahoo.com",
        "www.yahoo.com"
    )

    val onlineBankingAndPrepaidDomains: Set<String> = prepaidBankDomains + bankingInstitutionDomains

    fun normalizeHost(hostOrDomain: String): String {
        return hostOrDomain.trim().trimEnd('.').lowercase()
    }

    fun normalizeUrlRule(rawUrlOrHost: String): String {
        val raw = rawUrlOrHost.trim().lowercase()
        if (raw.isEmpty()) return ""
        val withoutScheme = raw.substringAfter("://")
        return withoutScheme.substringBefore('?').substringBefore('#').trimEnd('/')
    }

    fun extractHostFromUrl(url: String?): String {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val effective = unwrapIntentUrl(raw)
        val withScheme = if (effective.contains("://")) effective else "https://$effective"
        return try {
            val parsedHost = URI(withScheme).host.orEmpty()
            if (parsedHost.isNotBlank()) {
                normalizeHost(parsedHost)
            } else {
                fallbackHost(effective)
            }
        } catch (_: Exception) {
            fallbackHost(effective)
        }
    }

    private fun fallbackHost(rawUrl: String): String {
        val noScheme = rawUrl.substringAfter("://")
        val hostPort = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return normalizeHost(hostPort.substringBefore(':'))
    }

    private fun unwrapIntentUrl(rawUrl: String): String {
        if (!rawUrl.startsWith("intent://", ignoreCase = true)) return rawUrl
        val fallbackPrefix = "S.browser_fallback_url="
        val idx = rawUrl.indexOf(fallbackPrefix, ignoreCase = true)
        if (idx >= 0) {
            val encoded = rawUrl.substring(idx + fallbackPrefix.length).substringBefore(';')
            return decodeUrlComponent(encoded)
        }
        return "https://" + rawUrl.removePrefix("intent://").substringBefore("#Intent")
    }

    private fun decodeUrlComponent(value: String): String {
        return try {
            java.net.URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    private fun extractEmbeddedRedirectUrls(url: String?): List<String> {
        val raw = url?.trim().orEmpty()
        val query = raw.substringAfter('?', "")
        if (query.isEmpty()) return emptyList()
        val redirectParamKeys = setOf("url", "u", "q", "continue", "redirect", "redirect_uri", "next", "target", "dest", "return_url")
        val results = mutableListOf<String>()
        for (pair in query.split('&')) {
            val key = pair.substringBefore('=').lowercase()
            val value = pair.substringAfter('=', "")
            if (key in redirectParamKeys && value.isNotBlank()) {
                val decoded = decodeUrlComponent(value)
                if (decoded.contains('.') || decoded.contains("://")) {
                    results.add(decoded)
                }
            }
        }
        return results
    }

    fun isAiStudioHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        return (aiStudioDomains + googleResearchEngineeringDomains).any { target ->
            clean == target || clean.endsWith(".$target")
        }
    }

    fun isGoogleResearchEngineeringHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        return googleResearchEngineeringDomains.any { target ->
            clean == target || clean.endsWith(".$target")
        }
    }

    fun isGoogleResearchEngineeringUrl(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return false
        val effective = unwrapIntentUrl(raw).lowercase()
        val host = extractHostFromUrl(effective)
        if (isGoogleResearchEngineeringHost(host)) return true
        val normalized = normalizeUrlRule(effective)
        return googleResearchAndEngineeringPaths.any { path ->
            normalized == path || normalized.startsWith("$path/") || normalized.contains(path)
        }
    }

    fun isAiStudioOrGoogleResearchHost(host: String): Boolean {
        return isAiStudioHost(host) || isGoogleResearchEngineeringHost(host)
    }

    fun isOnlineBankingOrPrepaidHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (researchAndVideoSafeDomains.any { safe -> clean == safe || clean.endsWith(".$safe") }) {
            return false
        }
        if (clean.endsWith(".bank") || clean.endsWith(".creditunion")) return true
        if (onlineBankingAndPrepaidDomains.any { target ->
                clean == target || clean.endsWith(".$target")
            }
        ) {
            return true
        }
        if (clean.endsWith(".edu") || clean.endsWith(".gov") || clean.endsWith(".ac.uk")) {
            return false
        }
        return bankingHostKeywords.any { keyword -> clean.contains(keyword) }
    }

    private val loginPathKeywords: List<String> = listOf(
        "login",
        "signin",
        "sign-in",
        "auth",
        "logon",
        "signon",
        "secure",
        "account",
        "portal",
        "access",
        "onlinebanking"
    )

    private val financialDomainKeywords: List<String> = listOf(
        "bank",
        "chime",
        "chimebank",
        "pay",
        "credit",
        "card",
        "fin",
        "fund",
        "wealth",
        "invest",
        "cash",
        "wallet",
        "loan",
        "trust",
        "secu",
        "money",
        "capital"
    )

    fun isBankingLoginUrl(url: String?): Boolean {
        val raw = url?.trim()?.lowercase().orEmpty()
        if (raw.isEmpty()) return false
        val normalized = normalizeUrlRule(raw)
        if (explicitBlockedLoginPrefixes.any { prefix ->
                normalized == prefix || normalized.startsWith("$prefix/")
            }
        ) {
            return true
        }
        val host = extractHostFromUrl(raw)
        if (researchAndVideoSafeDomains.any { safe -> host == safe || host.endsWith(".$safe") }) {
            return false
        }
        val hasLoginPath = loginPathKeywords.any { raw.contains(it) }
        val hasFinancialHost = financialDomainKeywords.any { host.contains(it) }
        return hasLoginPath && hasFinancialHost
    }

    /**
     * Extracts a clean canonical portal identifier (host or host/path) to remember and
     * auto-learn, so next time the person tries to log in, it is immediately blocked.
     */
    fun extractCanonicalPortalRule(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return null
        val effective = unwrapIntentUrl(raw).lowercase()
        val host = extractHostFromUrl(effective)
        if (host.isBlank() || researchAndVideoSafeDomains.any { safe -> host == safe || host.endsWith(".$safe") }) {
            return null
        }
        val normalized = normalizeUrlRule(effective)
        val matchedPrefix = explicitBlockedLoginPrefixes.firstOrNull { prefix ->
            normalized == prefix || normalized.startsWith("$prefix/")
        }
        if (matchedPrefix != null) {
            return matchedPrefix
        }
        val noScheme = effective.substringAfter("://")
        val path = noScheme.substringAfter('/', "").substringBefore('?').substringBefore('#').trimEnd('/')
        if (path.isNotEmpty()) {
            val segments = path.split('/')
            val loginSegment = segments.firstOrNull { seg ->
                loginPathKeywords.any { kw -> seg.contains(kw) }
            }
            if (loginSegment != null) {
                val idx = path.indexOf(loginSegment)
                val relevantPath = path.substring(0, (idx + loginSegment.length).coerceAtMost(path.length))
                return "$host/$relevantPath"
            }
        }
        return host
    }

    fun matchesCustomBlockedRule(url: String?, customBlockedUrls: Set<String>): Boolean {
        if (customBlockedUrls.isEmpty()) return false
        val normalizedTarget = normalizeUrlRule(url.orEmpty())
        val targetHost = extractHostFromUrl(url)
        if (normalizedTarget.isEmpty() && targetHost.isEmpty()) return false
        return customBlockedUrls.any { rule ->
            val cleanRule = normalizeUrlRule(rule)
            if (cleanRule.isEmpty()) return@any false
            val ruleHost = extractHostFromUrl(rule)
            normalizedTarget == cleanRule ||
                normalizedTarget.startsWith("$cleanRule/") ||
                (cleanRule.contains('/') && normalizedTarget.startsWith(cleanRule)) ||
                (!cleanRule.contains('/') && ruleHost.isNotEmpty() &&
                    (targetHost == ruleHost || targetHost.endsWith(".$ruleHost")))
        }
    }

    private val searchEngineHosts: Set<String> = setOf(
        "google.com",
        "www.google.com",
        "bing.com",
        "www.bing.com",
        "duckduckgo.com",
        "search.yahoo.com",
        "www.yahoo.com",
        "ecosia.org"
    )

    private val searchForbiddenKeywords: List<String> = listOf(
        "chime",
        "netspend",
        "greendot",
        "green dot",
        "go2bank",
        "gobank",
        "bluebird",
        "varo",
        "moneylion",
        "brigit",
        "wellsfargo",
        "wells fargo",
        "bankofamerica",
        "bank of america",
        "capitalone",
        "capital one",
        "citibank",
        "chase",
        "bofa",
        "prepaid",
        "online banking",
        "credit union"
    )

    fun isBlockedSearchQuery(url: String?): Boolean {
        val raw = url?.trim()?.lowercase().orEmpty()
        if (raw.isBlank()) return false
        val host = extractHostFromUrl(raw)
        val isSearchEngine = searchEngineHosts.any { host == it || host.endsWith(".$it") }
        if (!isSearchEngine) return false

        val query = raw.substringAfter('?', "")
        if (query.isEmpty()) return false
        for (pair in query.split('&')) {
            val key = pair.substringBefore('=').lowercase()
            val value = pair.substringAfter('=', "")
            if (key in setOf("q", "query", "as_q", "text", "p") && value.isNotBlank()) {
                val decoded = decodeUrlComponent(value).lowercase().replace('+', ' ')
                val hasBankKeyword = searchForbiddenKeywords.any { decoded.contains(it) }
                val hasActionKeyword = loginPathKeywords.any { decoded.contains(it) } ||
                    decoded.contains("login") || decoded.contains("sign") || decoded.contains("access")
                if (hasBankKeyword && hasActionKeyword) {
                    return true
                }
            }
        }
        return false
    }

    fun isBlockedHost(
        host: String,
        blockAiStudio: Boolean = false,
        blockOnlineAndPrepaidBanks: Boolean = true
    ): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (blockAiStudio && (isAiStudioHost(clean) || isGoogleResearchEngineeringHost(clean))) return true
        if (blockOnlineAndPrepaidBanks && isOnlineBankingOrPrepaidHost(clean)) return true
        return false
    }

    fun isBlockedUrl(
        url: String?,
        blockAiStudio: Boolean = false,
        blockOnlineAndPrepaidBanks: Boolean = true,
        customBlockedUrls: Set<String> = emptySet()
    ): Boolean {
        if (url.isNullOrBlank()) return false
        val effective = unwrapIntentUrl(url)
        if (matchesCustomBlockedRule(effective, customBlockedUrls)) return true

        val host = extractHostFromUrl(effective)
        if (host.isEmpty()) return false
        if (blockOnlineAndPrepaidBanks && (isBankingLoginUrl(effective) || isBlockedSearchQuery(effective))) return true
        if (blockAiStudio && isGoogleResearchEngineeringUrl(effective)) return true
        if (isBlockedHost(
                host = host,
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks
            )
        ) {
            return true
        }

        val embeddedRedirects = extractEmbeddedRedirectUrls(effective)
        return embeddedRedirects.any { nested ->
            isBlockedUrl(
                url = nested,
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks,
                customBlockedUrls = customBlockedUrls
            )
        }
    }
}
