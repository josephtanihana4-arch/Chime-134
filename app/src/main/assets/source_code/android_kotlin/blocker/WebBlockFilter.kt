package com.example.blocker

import com.example.data.catalog.DomainListRegistry
import com.example.data.catalog.GlobalBankDirectory
import java.net.URI

enum class HabitCategory {
    WEB_PORTAL_LOGIN,
    PREPAID_LOGIN,
    SEARCH_HABIT,
    APP_LAUNCH_HABIT,
    UNKNOWN
}

/**
 * Pure Kotlin HTTP/HTTPS URL, search query, and banking habit filter for VaultLock's
 * Link Guard and External Third-Party Browser Shield.
 *
 * Operates strictly at the real Android Intent & OS monitoring layer with NO VPN,
 * NO DNS interception, NO built-in WebView browser, and NO simulation.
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
        "aiplatform.google",
        "bard.google.com",
        "idx.google.com",
        "idx.dev",
        "firebase.studio",
        "studio.firebase.google.com",
        "stitch.withgoogle.com",
        "opal.google",
        "jules.google.com",
        "v0.dev",
        "v0.app",
        "bolt.new",
        "bolt.diy",
        "replit.com",
        "repl.it",
        "cursor.com",
        "cursor.sh",
        "lovable.dev",
        "lovable.ai",
        "gptengineer.app",
        "windsurf.ai",
        "codeium.com",
        "tabnine.com",
        "cody.dev",
        "sourcegraph.com",
        "devin.ai",
        "emergent.sh",
        "emergent.ai",
        "bubble.io",
        "flutterflow.io",
        "thunkable.com",
        "adalo.com",
        "glideapps.com",
        "softr.io",
        "base44.com",
        "create.xyz",
        "databutton.com",
        "tempo.new",
        "tempolabs.ai",
        "same.new",
        "same.dev",
        "trickle.so",
        "softgen.ai",
        "pythagora.ai",
        "marblism.com",
        "buildglare.com",
        "webflow.com",
        "framer.com",
        "wix.com",
        "durable.co",
        "10web.io",
        "civitai.com",
        "midjourney.com",
        "elevenlabs.io",
        "runwayml.com",
        "replicate.com",
        "openrouter.ai",
        "together.ai",
        "fireworks.ai",
        "fal.ai",
        "blackbox.ai",
        "krea.ai",
        "ideogram.ai",
        "leonardo.ai",
        "stability.ai",
        "dreamstudio.ai"
    )

    val allowlistedAiResumeDomains: Set<String>
        get() = DomainListRegistry.getAllowlistedAiResumeDomainSet()

    fun isAllowlistedAiResumeHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (isCalAbleOrGovSavingsHost(clean)) return false
        if (DomainListRegistry.isBlockedBank20kHost(clean)) return false
        return DomainListRegistry.isAllowlistedAiResumeHost(clean)
    }

    fun isAllowlistedAiResumeUrl(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return false
        val effective = unwrapIntentUrl(raw)
        val host = extractHostFromUrl(effective)
        if (host.isNotBlank() && isAllowlistedAiResumeHost(host)) {
            return true
        }
        val query = extractSearchQueryFromUrl(effective)?.lowercase()
        if (!query.isNullOrBlank()) {
            val isCareerQuery = query.contains("resume") ||
                query.contains("cover letter") ||
                query.contains("cv builder") ||
                query.contains("chatgpt")
            val hasBlockedBankOrCalAble = isForbiddenCalAbleQueryText(query) || isForbiddenBankQueryText(query)
            if (isCareerQuery && !hasBlockedBankOrCalAble) {
                return true
            }
        }
        return false
    }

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
        "aiplatform.google",
        "bard.google.com",
        "idx.google.com",
        "idx.dev",
        "firebase.studio",
        "studio.firebase.google.com",
        "stitch.withgoogle.com",
        "opal.google",
        "jules.google.com"
    )

    private val googleResearchAndEngineeringPaths: List<String> = listOf(
        "cloud.google.com/vertex-ai",
        "console.cloud.google.com/vertex-ai",
        "console.cloud.google.com/ai",
        "cloud.google.com/ai-platform",
        "console.cloud.google.com/ai-platform",
        "cloud.google.com/generative-ai-studio",
        "firebase.google.com/products/studio",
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

    val calAbleAndGovSavingsDomains: Set<String> = setOf(
        "calable.ca.gov",
        "mycalable.com",
        "portal.mycalable.com",
        "calable.org",
        "treasurydirect.gov",
        "savewithable.com",
        "ablenrc.org",
        "ableforalla.com",
        "stableaccount.com",
        "ableunited.com",
        "texasable.org",
        "paable.com",
        "mynyable.org"
    )

    val calAbleGovSavingsPathPrefixes: List<String> = listOf(
        "treasurer.ca.gov/calable",
        "www.treasurer.ca.gov/calable"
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
        "reuters.com",
        "apnews.com",
        "bbc.com",
        "npr.org",
        "search.yahoo.com",
        "www.yahoo.com",
        // RCS, Carrier IMS, SMS/MMS, and Messaging Infrastructure domains
        "telephony.goog",
        "rcs.telephony.goog",
        "rcs.google.com",
        "jibe.google.com",
        "jibecloud.com",
        "jibe.mobi",
        "messages.google.com",
        "3gppnetwork.org",
        "pub.3gppnetwork.org",
        "epc.3gppnetwork.org",
        "msg.t-mobile.com",
        "mms.t-mobile.com",
        "rcs.t-mobile.com",
        "rcs.vzw.com",
        "mms.vzw.com",
        "rcs.att.net",
        "mms.att.net",
        "whatsapp.com",
        "whatsapp.net",
        "signal.org",
        "telegram.org",
        "discord.com",
        "discordapp.com",
        "viber.com"
    )

    val onlineBankingAndPrepaidDomains: Set<String> =
        prepaidBankDomains + bankingInstitutionDomains + GlobalBankDirectory.allSeedDomainHosts

    fun matchesDomainInSet(cleanHost: String, domainSet: Set<String>): Boolean {
        if (cleanHost.isEmpty() || domainSet.isEmpty()) return false
        if (domainSet.contains(cleanHost)) return true
        var dotIdx = cleanHost.indexOf('.')
        while (dotIdx >= 0 && dotIdx + 1 < cleanHost.length) {
            val parent = cleanHost.substring(dotIdx + 1)
            if (domainSet.contains(parent)) return true
            dotIdx = cleanHost.indexOf('.', dotIdx + 1)
        }
        return false
    }

    fun isSafeCommonHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (isCalAbleOrGovSavingsHost(clean)) return false
        if (DomainListRegistry.isBlockedBank20kHost(clean)) return false
        if (isAllowlistedAiResumeHost(clean)) return true
        if (isAiStudioOrGoogleResearchHost(clean)) return false
        return matchesDomainInSet(clean, researchAndVideoSafeDomains) ||
            clean.endsWith(".edu") ||
            clean.endsWith(".gov") ||
            clean.endsWith(".ac.uk")
    }

    fun extractFirstUrlFromText(text: String?): String? {
        val raw = text?.trim().orEmpty()
        if (raw.isBlank()) return null
        val urlMatch = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(raw)
        if (urlMatch != null) return urlMatch.value
        val hostLikeMatch = Regex("""\b([a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s<>"']*)?""", RegexOption.IGNORE_CASE).find(raw)
        return hostLikeMatch?.value?.let { "https://$it" }
    }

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
        // Fast path for plain hostnames without scheme, path, query, fragment, or port
        if (!raw.contains("://") &&
            !raw.contains('/') &&
            !raw.contains('?') &&
            !raw.contains('#') &&
            !raw.contains(':') &&
            !raw.contains(' ')
        ) {
            return normalizeHost(raw)
        }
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

    private val aiBuilderHostKeywords: List<String> = listOf(
        "aistudio",
        "ai-studio",
        "aibuilder",
        "ai-builder",
        "appbuilder",
        "app-builder",
        "websitebuilder",
        "website-builder",
        "webbuilder",
        "web-builder",
        "vibecode",
        "vibe-code",
        "gptengineer",
        "makersuite",
        "nocode",
        "no-code",
        "agentbuilder",
        "ai-codegen",
        "aicodegen",
        "buildwithai",
        "aiwebsite"
    )

    private val aiPlayStorePackageIds: List<String> = listOf(
        "com.replit.app",
        "co.lovable.app",
        "com.cursor.ai",
        "com.stackblitz.bolt",
        "com.blackbox.ai"
    )

    private val strictForbiddenAiSearchTerms: List<String> = listOf(
        "google ai studio",
        "aistudio.google",
        "aistudio",
        "ai studio",
        "makersuite",
        "firebase studio",
        "project idx",
        "bolt.new",
        "v0.dev",
        "lovable.dev",
        "replit",
        "cursor ai",
        "windsurf ai",
        "flutterflow",
        "bubble.io",
        "thunkable",
        "ai app builder",
        "ai website builder",
        "ai web builder",
        "ai code generator",
        "ai coding app",
        "vibe coding"
    )

    fun isForbiddenAiBuilderQueryText(rawText: String?): Boolean {
        val decoded = rawText?.trim()?.lowercase()?.replace('+', ' ').orEmpty()
        if (decoded.isBlank()) return false
        if ((decoded.contains("resume") || decoded.contains("cover letter") || decoded.contains("chatgpt")) &&
            !decoded.contains("aistudio") && !decoded.contains("ai studio")
        ) {
            return false
        }
        return strictForbiddenAiSearchTerms.any { decoded.contains(it) }
    }

    fun isAiStudioHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (isAllowlistedAiResumeHost(clean)) return false
        if (matchesDomainInSet(clean, aiStudioDomains) ||
            matchesDomainInSet(clean, googleResearchEngineeringDomains)
        ) {
            return true
        }
        if (matchesDomainInSet(clean, researchAndVideoSafeDomains) ||
            clean.endsWith(".edu") || clean.endsWith(".gov") || clean.endsWith(".ac.uk")
        ) {
            return false
        }
        return aiBuilderHostKeywords.any { kw -> clean.contains(kw) }
    }

    fun isGoogleResearchEngineeringHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (isAllowlistedAiResumeHost(clean)) return false
        return matchesDomainInSet(clean, googleResearchEngineeringDomains)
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

    fun isAiStudioOrAiBuilderUrl(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return false
        val effective = unwrapIntentUrl(raw).lowercase()
        val host = extractHostFromUrl(effective)
        if (isAiStudioHost(host) || isGoogleResearchEngineeringUrl(effective)) return true
        if (host == "play.google.com") {
            if (aiPlayStorePackageIds.any { effective.contains(it) }) return true
            if (effective.contains("/store/search") && isForbiddenAiBuilderQueryText(effective)) return true
        }
        val query = extractSearchQueryFromUrl(effective)
        if (query != null && isForbiddenAiBuilderQueryText(query)) {
            return true
        }
        return false
    }

    fun isAiStudioOrGoogleResearchHost(host: String): Boolean {
        return isAiStudioHost(host) || isGoogleResearchEngineeringHost(host)
    }

    private val calAbleGovSavingsSearchTerms: List<String> = listOf(
        "calable",
        "mycalable",
        "cal able",
        "cal-able",
        "calable account",
        "calable portal",
        "calable login",
        "treasurer.ca.gov/calable",
        "treasurydirect",
        "treasury direct",
        "savewithable",
        "save with able",
        "able savings account",
        "able account login",
        "able account portal",
        "stableaccount",
        "ableunited",
        "texasable",
        "paable",
        "mynyable",
        "government savings account",
        "gov savings portal",
        "federal savings bond"
    )

    private val calAblePlayStorePackageIds: List<String> = listOf(
        "com.calable.app",
        "com.mycalable.app",
        "com.vestwell.able",
        "com.sumday.able",
        "com.ascensus.able",
        "gov.treasury.treasurydirect"
    )

    fun isForbiddenCalAbleQueryText(rawText: String?): Boolean {
        val decoded = rawText?.trim()?.lowercase()?.replace('+', ' ').orEmpty()
        if (decoded.isBlank()) return false
        return calAbleGovSavingsSearchTerms.any { decoded.contains(it) }
    }

    fun isCalAbleOrGovSavingsHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (matchesDomainInSet(clean, calAbleAndGovSavingsDomains)) {
            return true
        }
        return clean.contains("calable") ||
            clean.contains("mycalable") ||
            clean.contains("treasurydirect") ||
            clean.contains("savewithable") ||
            clean.contains("stableaccount")
    }

    fun isCalAbleOrGovSavingsUrl(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return false
        val effective = unwrapIntentUrl(raw).lowercase()
        val host = extractHostFromUrl(effective)
        if (isCalAbleOrGovSavingsHost(host)) return true
        val normalized = normalizeUrlRule(effective)
        if (calAbleGovSavingsPathPrefixes.any { prefix ->
                normalized == prefix || normalized.startsWith("$prefix/")
            }
        ) {
            return true
        }
        if (host == "play.google.com") {
            if (calAblePlayStorePackageIds.any { effective.contains(it) }) return true
            if (effective.contains("/store/search") && isForbiddenCalAbleQueryText(effective)) return true
        }
        val query = extractSearchQueryFromUrl(effective)
        if (query != null && isForbiddenCalAbleQueryText(query)) {
            return true
        }
        return false
    }

    fun isOnlineBankingOrPrepaidHost(host: String): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (isAllowlistedAiResumeHost(clean)) return false
        if (matchesDomainInSet(clean, researchAndVideoSafeDomains)) {
            return false
        }
        if (clean.endsWith(".bank") || clean.endsWith(".creditunion")) return true
        if (DomainListRegistry.isBlockedBank20kHost(clean)) {
            return true
        }
        if (matchesDomainInSet(clean, onlineBankingAndPrepaidDomains)) {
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
        "myaccount",
        "portal",
        "access",
        "onlinebanking",
        "online-banking",
        "mobile-banking",
        "ebanking",
        "olb",
        "sso",
        "memberlogin",
        "enroll",
        "verify"
    )

    private val financialDomainKeywords: List<String> = listOf(
        "bank",
        "chime",
        "chimebank",
        "pay",
        "credit",
        "creditunion",
        "card",
        "fin",
        "fintech",
        "fund",
        "wealth",
        "invest",
        "cash",
        "wallet",
        "loan",
        "trust",
        "secu",
        "fcu",
        "money",
        "capital",
        "checking",
        "savings",
        "prepaid",
        "debit"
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
        val canonicalPrefixes = explicitBlockedLoginPrefixes + calAbleGovSavingsPathPrefixes + listOf(
            "portal.mycalable.com",
            "calable.ca.gov",
            "mycalable.com",
            "treasurydirect.gov"
        )
        val matchedPrefix = canonicalPrefixes.firstOrNull { prefix ->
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
        if (targetHost.isNotEmpty() && matchesDomainInSet(targetHost, customBlockedUrls)) {
            return true
        }
        return customBlockedUrls.any { rule ->
            // Bare lowercase host rules without path/scheme/uppercase were already checked via O(labels) matchesDomainInSet above
            if (!rule.contains('/') && !rule.contains(':') && !rule.contains(' ') && rule == rule.lowercase()) {
                return@any false
            }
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

    private val strictForbiddenBankSearchTerms: List<String> = listOf(
        "chime bank",
        "chimebank",
        "chime login",
        "chime app",
        "chime card",
        "chime account",
        "netspend",
        "greendot",
        "green dot",
        "go2bank",
        "gobank",
        "bluebird prepaid",
        "bluebird card",
        "amex serve",
        "walmart moneycard",
        "brinks money",
        "brinksprepaid",
        "ace flare",
        "rushcard",
        "payfare",
        "spruce money",
        "varomoney",
        "varo bank",
        "moneylion",
        "brigit",
        "dave bank",
        "dave banking",
        "sofi bank",
        "sofi money",
        "ally bank",
        "revolut",
        "wellsfargo",
        "wells fargo",
        "bankofamerica",
        "bank of america",
        "bofa",
        "chase bank",
        "jpmorgan chase",
        "capitalone",
        "capital one",
        "citibank",
        "citi bank",
        "usbank",
        "us bank",
        "u.s. bank",
        "pnc bank",
        "tdbank",
        "td bank",
        "truist bank",
        "regions bank",
        "fifth third",
        "huntington bank",
        "keybank",
        "citizens bank",
        "bmo bank",
        "usaa bank",
        "navy federal",
        "navyfederal",
        "synchrony bank",
        "barclays bank",
        "discover bank",
        "charles schwab",
        "robinhood",
        "coinbase",
        "cash app",
        "cashapp",
        "venmo",
        "paypal",
        "zelle",
        "yahoo mail",
        "yahoomail",
        "online banking",
        "mobile banking",
        "netbanking",
        "ebanking",
        "credit union",
        "prepaid bank",
        "prepaid card",
        "bank login",
        "checking account",
        "savings account"
    )

    private val contextualBankSearchTerms: List<String> = listOf(
        "chime",
        "chase",
        "citi",
        "varo",
        "dave",
        "current",
        "sofi",
        "ally",
        "truist",
        "marcus",
        "bluebird",
        "fidelity",
        "prepaid",
        "bank"
    )

    private val bankSearchContextKeywords: List<String> = loginPathKeywords + listOf(
        "login",
        "sign",
        "access",
        "app",
        "bank",
        "banking",
        "card",
        "checking",
        "savings",
        "deposit",
        "transfer",
        "balance",
        "routing",
        "apk",
        "download",
        "website",
        "web"
    )

    private val researchOnlyQueryExclusions: List<String> = listOf(
        "review",
        "reviews",
        "stock price",
        "history of",
        "wikipedia",
        "meaning",
        "definition",
        "wind chime"
    )

    fun isForbiddenBankQueryText(rawText: String?): Boolean {
        val decoded = rawText?.trim()?.lowercase()?.replace('+', ' ').orEmpty()
        if (decoded.isBlank()) return false
        if (decoded.contains("wind chime")) return false
        if (strictForbiddenBankSearchTerms.any { decoded.contains(it) }) {
            return true
        }
        val hasContextualTerm = contextualBankSearchTerms.any { term ->
            Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(decoded)
        }
        if (!hasContextualTerm) return false
        val hasActionOrBankContext = bankSearchContextKeywords.any { ctx ->
            Regex("""\b${Regex.escape(ctx)}\b""").containsMatchIn(decoded) || decoded.contains(ctx)
        }
        val isReviewOnly = researchOnlyQueryExclusions.any { decoded.contains(it) } && !hasActionOrBankContext
        return hasActionOrBankContext && !isReviewOnly
    }

    fun extractSearchQueryFromUrl(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return null
        val host = extractHostFromUrl(raw)
        val isSearchEngine = searchEngineHosts.any { host == it || host.endsWith(".$it") }
        if (!isSearchEngine) return null

        val query = raw.substringAfter('?', "")
        if (query.isEmpty()) return null
        for (pair in query.split('&')) {
            val key = pair.substringBefore('=').lowercase()
            val value = pair.substringAfter('=', "")
            if (key in setOf("q", "query", "as_q", "text", "p") && value.isNotBlank()) {
                return decodeUrlComponent(value).replace('+', ' ').trim()
            }
        }
        return null
    }

    private val genericHabitStopWords: Set<String> = setOf(
        "www", "com", "org", "net", "edu", "gov", "io", "app", "co", "us",
        "http", "https", "login", "signin", "sign", "auth", "portal", "secure",
        "online", "mobile", "web", "member", "account", "myaccount", "access",
        "home", "index", "html", "php", "sso", "oauth", "verify", "enroll", "page",
        "google", "search", "yahoo", "bing", "duckduckgo"
    )

    private val domBankFormSignals: List<String> = listOf(
        "online banking",
        "mobile banking",
        "credit union",
        "checking account",
        "savings account",
        "routing number",
        "account number",
        "account summary",
        "debit card",
        "prepaid card",
        "prepaid portal",
        "bank portal",
        "banking portal",
        "member access",
        "cardholder",
        "direct deposit",
        "mobile deposit",
        "wire transfer",
        "ach transfer",
        "fdic",
        "ncua",
        "chime",
        "netspend",
        "green dot",
        "go2bank",
        "bluebird",
        "member login",
        "member number",
        "forgot user id",
        "enroll in online",
        "yahoo mail",
        "chase",
        "wells fargo",
        "bank of america",
        "capital one",
        "citibank",
        "cash app",
        "venmo",
        "paypal"
    )

    private val domLoginFormSignals: List<String> = listOf(
        "sign in",
        "log in",
        "login",
        "user id",
        "username",
        "password",
        "passcode",
        "pin",
        "two-factor",
        "remember user"
    )

    /**
     * Extracts a meaningful banking habit brand/keyword from a URL, portal rule, or search/title text
     * so VaultLock learns the person's banking login habits (like Chime or any regional bank).
     */
    fun extractHabitTerm(rawSource: String?, secondaryText: String? = null): String? {
        val combined = "${rawSource.orEmpty()} ${secondaryText.orEmpty()}".trim().lowercase()
        if (combined.isBlank()) return null

        val strictMatch = strictForbiddenBankSearchTerms.firstOrNull { term ->
            combined.contains(term)
        }
        if (strictMatch != null) return strictMatch

        val contextualMatch = contextualBankSearchTerms.firstOrNull { term ->
            Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(combined)
        }
        if (contextualMatch != null) return contextualMatch

        val host = extractHostFromUrl(rawSource)
        val hostLabels = host.split('.')
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 && it !in genericHabitStopWords }
        if (hostLabels.isNotEmpty()) {
            // Pick the primary domain label (e.g., "firsttechfed" from "portal.firsttechfed.com")
            return hostLabels.dropLast(1).lastOrNull() ?: hostLabels.last()
        }

        val tokens = combined.split(Regex("[^a-z0-9]+"))
            .map { it.trim() }
            .filter { it.length >= 4 && it !in genericHabitStopWords }
        return tokens.firstOrNull()
    }

    fun matchesLearnedHabitTerms(rawText: String?, learnedHabitTerms: Set<String>): Boolean {
        if (learnedHabitTerms.isEmpty()) return false
        val clean = rawText?.trim()?.lowercase()?.replace('+', ' ').orEmpty()
        if (clean.isBlank()) return false
        if (researchOnlyQueryExclusions.any { clean.contains(it) } &&
            bankSearchContextKeywords.none { clean.contains(it) }
        ) {
            return false
        }
        return learnedHabitTerms.any { term ->
            val cleanTerm = term.trim().lowercase()
            cleanTerm.length >= 3 && (
                clean.contains(cleanTerm) ||
                    Regex("""\b${Regex.escape(cleanTerm)}\b""").containsMatchIn(clean)
                )
        }
    }

    private val calAbleDomSignals: List<String> = listOf(
        "calable",
        "mycalable",
        "treasurydirect",
        "treasury direct",
        "savewithable",
        "able savings",
        "able account",
        "stable account",
        "government savings"
    )

    /**
     * Evaluates live DOM signals from WebView when a user opens a login form on any website.
     * Returns the matched habit signal description if the page is a banking/prepaid/CalABLE login portal
     * or matches any of the person's previously learned banking habit terms.
     */
    fun analyzeWebPageDomSignals(
        url: String?,
        title: String?,
        bodyTextSample: String?,
        hasPasswordInput: Boolean,
        learnedHabitTerms: Set<String> = emptySet(),
        blockCalAbleGovSavings: Boolean = true
    ): String? {
        val host = extractHostFromUrl(url)
        if (host.isBlank()) return null
        if (researchAndVideoSafeDomains.any { safe -> host == safe || host.endsWith(".$safe") }) {
            return null
        }
        val isCalAbleGovTarget = blockCalAbleGovSavings &&
            (isCalAbleOrGovSavingsHost(host) || isCalAbleOrGovSavingsUrl(url))
        if (!isCalAbleGovTarget &&
            (host.endsWith(".edu") || host.endsWith(".gov") || host.endsWith(".ac.uk"))
        ) {
            return null
        }

        if (isCalAbleGovTarget) {
            return "CalABLE & Gov Savings portal"
        }

        if (isSuspiciousBankPageTitle(title, url, blockCalAbleGovSavings)) {
            return "Bank portal page title"
        }

        val combined = "${title.orEmpty()} ${bodyTextSample.orEmpty()}".lowercase()
        if (combined.isBlank()) return null

        if (blockCalAbleGovSavings && calAbleDomSignals.any { combined.contains(it) } &&
            (hasPasswordInput || domLoginFormSignals.any { combined.contains(it) })
        ) {
            return "CalABLE & Gov Savings login form"
        }

        val matchedBankSignal = domBankFormSignals.firstOrNull { combined.contains(it) }
        val hasLoginContext = hasPasswordInput || domLoginFormSignals.any { combined.contains(it) }

        if (matchedBankSignal != null && hasLoginContext) {
            return matchedBankSignal
        }

        if (hasLoginContext && matchesLearnedHabitTerms(combined, learnedHabitTerms)) {
            return "Learned banking habit login form"
        }

        if (hasPasswordInput &&
            (financialDomainKeywords.any { host.contains(it) } ||
                combined.contains("routing") ||
                combined.contains("fdic") ||
                combined.contains("ncua") ||
                combined.contains("checking") ||
                combined.contains("credit union") ||
                combined.contains("prepaid"))
        ) {
            return "Password login form with banking indicators"
        }

        return null
    }

    fun isBlockedSearchQuery(
        url: String?,
        learnedHabitTerms: Set<String> = emptySet(),
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        val queryText = extractSearchQueryFromUrl(url) ?: return false
        if (blockCalAbleGovSavings && isForbiddenCalAbleQueryText(queryText)) return true
        return isForbiddenBankQueryText(queryText) || matchesLearnedHabitTerms(queryText, learnedHabitTerms)
    }

    fun isBlockedSearchInput(
        rawInput: String?,
        blockAiStudio: Boolean = false,
        blockOnlineAndPrepaidBanks: Boolean = true,
        customBlockedUrls: Set<String> = emptySet(),
        learnedHabitTerms: Set<String> = emptySet(),
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        if (blockCalAbleGovSavings && isForbiddenCalAbleQueryText(trimmed)) {
            return true
        }
        if (blockAiStudio && isForbiddenAiBuilderQueryText(trimmed)) {
            return true
        }
        if (blockOnlineAndPrepaidBanks && (isForbiddenBankQueryText(trimmed) || matchesLearnedHabitTerms(trimmed, learnedHabitTerms))) {
            return true
        }
        val looksLikeUrl = trimmed.contains("://") ||
            (!trimmed.contains(' ') && trimmed.contains('.'))
        if (looksLikeUrl) {
            return isBlockedUrl(
                url = trimmed,
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks,
                customBlockedUrls = customBlockedUrls,
                learnedHabitTerms = learnedHabitTerms,
                blockCalAbleGovSavings = blockCalAbleGovSavings
            )
        }
        val encoded = try {
            java.net.URLEncoder.encode(trimmed, "UTF-8")
        } catch (_: Exception) {
            trimmed.replace(' ', '+')
        }
        return isBlockedUrl(
            url = "https://www.google.com/search?q=$encoded",
            blockAiStudio = blockAiStudio,
            blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks,
            customBlockedUrls = customBlockedUrls,
            learnedHabitTerms = learnedHabitTerms,
            blockCalAbleGovSavings = blockCalAbleGovSavings
        )
    }

    fun isSuspiciousBankPageTitle(
        title: String?,
        url: String?,
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        val cleanTitle = title?.trim()?.lowercase().orEmpty()
        if (cleanTitle.isBlank()) return false
        val host = extractHostFromUrl(url)
        if (host.isBlank()) return false
        if (researchAndVideoSafeDomains.any { safe -> host == safe || host.endsWith(".$safe") }) {
            return false
        }
        val isCalAbleGovTarget = blockCalAbleGovSavings &&
            (isCalAbleOrGovSavingsHost(host) || isCalAbleOrGovSavingsUrl(url))
        if (!isCalAbleGovTarget &&
            (host.endsWith(".edu") || host.endsWith(".gov") || host.endsWith(".ac.uk"))
        ) {
            return false
        }
        if (blockCalAbleGovSavings && calAbleDomSignals.any { cleanTitle.contains(it) }) {
            return true
        }
        val hasLoginSignal = loginPathKeywords.any { cleanTitle.contains(it) } ||
            cleanTitle.contains("sign in") ||
            cleanTitle.contains("log in") ||
            cleanTitle.contains("member login")
        val hasBankSignal = strictForbiddenBankSearchTerms.any { cleanTitle.contains(it) } ||
            financialDomainKeywords.any { cleanTitle.contains(it) } ||
            cleanTitle.contains("yahoo mail")
        return hasLoginSignal && hasBankSignal
    }

    fun isBlockedHost(
        host: String,
        blockAiStudio: Boolean = false,
        blockOnlineAndPrepaidBanks: Boolean = true,
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        val clean = normalizeHost(host)
        if (clean.isEmpty()) return false
        if (blockCalAbleGovSavings && isCalAbleOrGovSavingsHost(clean)) return true
        if (blockOnlineAndPrepaidBanks && DomainListRegistry.isBlockedBank20kHost(clean)) return true
        if (isAllowlistedAiResumeHost(clean)) return false
        if (blockAiStudio && (isAiStudioHost(clean) || isGoogleResearchEngineeringHost(clean))) return true
        if (blockOnlineAndPrepaidBanks && isOnlineBankingOrPrepaidHost(clean)) return true
        return false
    }

    fun isBlockedUrl(
        url: String?,
        blockAiStudio: Boolean = false,
        blockOnlineAndPrepaidBanks: Boolean = true,
        customBlockedUrls: Set<String> = emptySet(),
        learnedHabitTerms: Set<String> = emptySet(),
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        if (url.isNullOrBlank()) return false
        val effective = unwrapIntentUrl(url)
        if (matchesCustomBlockedRule(effective, customBlockedUrls)) return true

        val host = extractHostFromUrl(effective)
        if (host.isEmpty()) return false
        if (blockCalAbleGovSavings && isCalAbleOrGovSavingsUrl(effective)) return true
        if (blockOnlineAndPrepaidBanks && DomainListRegistry.isBlockedBank20kHost(host)) return true
        if (isAllowlistedAiResumeHost(host) || isAllowlistedAiResumeUrl(effective)) return false
        if (blockOnlineAndPrepaidBanks && (isBankingLoginUrl(effective) || isBlockedSearchQuery(effective, learnedHabitTerms, blockCalAbleGovSavings))) {
            return true
        }
        if (blockAiStudio && isAiStudioOrAiBuilderUrl(effective)) return true
        if (isBlockedHost(
                host = host,
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks,
                blockCalAbleGovSavings = blockCalAbleGovSavings
            )
        ) {
            return true
        }
        if (blockOnlineAndPrepaidBanks &&
            !matchesDomainInSet(host, researchAndVideoSafeDomains) &&
            matchesLearnedHabitTerms(host, learnedHabitTerms)
        ) {
            return true
        }

        val embeddedRedirects = extractEmbeddedRedirectUrls(effective)
        return embeddedRedirects.any { nested ->
            isBlockedUrl(
                url = nested,
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = blockOnlineAndPrepaidBanks,
                customBlockedUrls = customBlockedUrls,
                learnedHabitTerms = learnedHabitTerms,
                blockCalAbleGovSavings = blockCalAbleGovSavings
            )
        }
    }
}
