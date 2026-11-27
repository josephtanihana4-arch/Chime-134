package com.example.data.network

import com.example.blocker.WebBlockFilter
import com.example.data.catalog.GlobalBankDirectory
import com.example.data.db.ForbiddenSiteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class InternetExplorationResult(
    val discoveredSites: List<ForbiddenSiteEntity>,
    val fdicTotalAvailable: Int = 0,
    val fdicFetchedCount: Int = 0,
    val wikidataFetchedCount: Int = 0,
    val liveProbedCount: Int = 0,
    val errorMessage: String? = null
)

/**
 * Live Internet Bank & Login Portal Explorer using real HTTPS queries against public
 * financial registries (FDIC BankFind API, Wikidata Global Financial SPARQL, Wikipedia
 * OpenSearch) and direct HTML/DOM header inspection via Android HttpURLConnection.
 *
 * Uses zero VPN, zero DNS interception, zero VPS, and zero simulation.
 */
object InternetBankExplorer {

    private const val USER_AGENT = "VaultLock-Android-BankExplorer/4.0 (Android; SecurityGuard)"
    private const val REGISTRY_TIMEOUT_MS = 8_000
    private const val PROBE_TIMEOUT_MS = 1_600
    private const val MAX_PROBE_BYTES = 24_576

    private val excludedNonBankDomains: Set<String> = setOf(
        "google.com", "youtube.com", "youtu.be", "wikipedia.org", "wikimedia.org",
        "wikidata.org", "github.com", "stackoverflow.com", "reddit.com", "facebook.com",
        "instagram.com", "twitter.com", "x.com", "linkedin.com", "tiktok.com",
        "apple.com", "play.google.com", "microsoft.com", "amazon.com", "fdic.gov",
        "ncua.gov", "sec.gov", "federalreserve.gov", "consumerfinance.gov"
    )

    suspend fun exploreFdicBanks(
        offset: Int = 0,
        limit: Int = 500,
        query: String? = null
    ): Pair<List<ForbiddenSiteEntity>, Int> = withContext(Dispatchers.IO) {
        val cleanQuery = query?.trim().orEmpty()
        val encodedSearch = if (cleanQuery.isNotBlank()) {
            "&search=${URLEncoder.encode(cleanQuery, "UTF-8")}"
        } else {
            ""
        }
        val endpoint =
            "https://banks.data.fdic.gov/api/institutions?filters=ACTIVE%3A1" +
                "&fields=NAME,CERT,WEBADDR,CITY,STALP,BKCLASS" +
                "&sort_by=ASSET&sort_order=DESC&limit=$limit&offset=$offset$encodedSearch"

        val body = httpGetString(endpoint, REGISTRY_TIMEOUT_MS) ?: return@withContext (emptyList<ForbiddenSiteEntity>() to 0)
        val json = JSONObject(body)
        val totalAvailable = json.optJSONObject("meta")?.optInt("total", 0) ?: 0
        val dataArray = json.optJSONArray("data") ?: return@withContext (emptyList<ForbiddenSiteEntity>() to totalAvailable)

        val now = System.currentTimeMillis()
        val results = LinkedHashMap<String, ForbiddenSiteEntity>()

        for (i in 0 until dataArray.length()) {
            val row = dataArray.optJSONObject(i)?.optJSONObject("data") ?: continue
            val rawWeb = row.optString("WEBADDR", "").trim()
            val name = row.optString("NAME", "").trim()
            val state = row.optString("STALP", "").trim().ifBlank { "US" }
            if (rawWeb.isBlank() || name.isBlank()) continue

            val host = normalizeDiscoveredHost(rawWeb) ?: continue
            if (!results.containsKey(host)) {
                results[host] = ForbiddenSiteEntity(
                    rule = host,
                    institutionName = name,
                    category = GlobalBankDirectory.CAT_US_BANK,
                    source = GlobalBankDirectory.SRC_FDIC_API,
                    region = "US-$state",
                    discoveredAt = now
                )
            }
        }
        results.values.toList() to totalAvailable
    }

    suspend fun exploreWikidataGlobalBanks(
        limit: Int = 250,
        offset: Int = 0,
        query: String? = null
    ): List<ForbiddenSiteEntity> = withContext(Dispatchers.IO) {
        val cleanQuery = query?.trim()?.replace("\"", "")?.replace("\\", "").orEmpty()
        val filterClause = if (cleanQuery.isNotBlank()) {
            "FILTER(CONTAINS(LCASE(?bankLabel), \"${cleanQuery.lowercase()}\"))"
        } else {
            ""
        }
        val sparql = """
            SELECT DISTINCT ?bankLabel ?website ?countryLabel WHERE {
              VALUES ?type { wd:Q22687 wd:Q161726 wd:Q7406919 wd:Q2904365 }
              ?bank wdt:P31 ?type .
              ?bank wdt:P856 ?website .
              OPTIONAL { ?bank wdt:P17 ?country . }
              SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
              $filterClause
            }
            LIMIT $limit
            OFFSET $offset
        """.trimIndent()

        val encodedSparql = URLEncoder.encode(sparql, "UTF-8")
        val endpoint = "https://query.wikidata.org/sparql?format=json&query=$encodedSparql"
        val body = httpGetString(
            endpoint,
            REGISTRY_TIMEOUT_MS,
            extraHeaders = mapOf("Accept" to "application/sparql-results+json")
        ) ?: return@withContext emptyList()

        val json = JSONObject(body)
        val bindings = json.optJSONObject("results")?.optJSONArray("bindings") ?: return@withContext emptyList()
        val now = System.currentTimeMillis()
        val results = LinkedHashMap<String, ForbiddenSiteEntity>()

        for (i in 0 until bindings.length()) {
            val row = bindings.optJSONObject(i) ?: continue
            val name = row.optJSONObject("bankLabel")?.optString("value", "")?.trim().orEmpty()
            val website = row.optJSONObject("website")?.optString("value", "")?.trim().orEmpty()
            val country = row.optJSONObject("countryLabel")?.optString("value", "")?.trim().orEmpty()
                .ifBlank { "GLOBAL" }

            if (name.isBlank() || website.isBlank()) continue
            val host = normalizeDiscoveredHost(website) ?: continue

            val category = when {
                name.contains("credit union", ignoreCase = true) -> GlobalBankDirectory.CAT_CREDIT_UNION
                name.contains("chime", ignoreCase = true) -> GlobalBankDirectory.CAT_PREPAID_LOGIN
                else -> GlobalBankDirectory.CAT_GLOBAL_BANK
            }
            if (!results.containsKey(host)) {
                results[host] = ForbiddenSiteEntity(
                    rule = host,
                    institutionName = name,
                    category = category,
                    source = GlobalBankDirectory.SRC_WIKIDATA_GLOBAL,
                    region = country.take(24),
                    discoveredAt = now
                )
            }
        }
        results.values.toList()
    }

    suspend fun exploreGitHubBankingRegistries(query: String? = null): List<ForbiddenSiteEntity> = withContext(Dispatchers.IO) {
        val cleanQuery = query?.trim()?.lowercase().orEmpty()
        val results = LinkedHashMap<String, ForbiddenSiteEntity>()
        val now = System.currentTimeMillis()

        val githubRegistryEndpoints = listOf(
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/fakenews-gambling-porn/hosts",
            "https://raw.githubusercontent.com/mitchellkrogza/Phishing.Database/master/phishing-domains-ACTIVE.txt"
        )

        for (endpoint in githubRegistryEndpoints) {
            try {
                val rawText = httpGetString(endpoint, 5_000) ?: continue
                val lines = rawText.lineSequence()
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isBlank() || trimmed.startsWith("#")) continue
                    val parts = trimmed.split(Regex("\\s+"))
                    val domainCandidate = parts.lastOrNull()?.trim()?.lowercase() ?: continue
                    val normalized = normalizeDiscoveredHost(domainCandidate) ?: continue

                    val isBankDomain = normalized.contains("bank") ||
                        normalized.contains("chase") ||
                        normalized.contains("citi") ||
                        normalized.contains("wells") ||
                        normalized.contains("chime") ||
                        normalized.contains("creditunion") ||
                        normalized.contains("paypal") ||
                        normalized.contains("venmo") ||
                        WebBlockFilter.isOnlineBankingOrPrepaidHost(normalized)

                    if (isBankDomain || (cleanQuery.isNotBlank() && normalized.contains(cleanQuery))) {
                        if (!results.containsKey(normalized)) {
                            results[normalized] = ForbiddenSiteEntity(
                                rule = normalized,
                                institutionName = "GitHub Open Security Registry ($normalized)",
                                category = GlobalBankDirectory.CAT_US_BANK,
                                source = GlobalBankDirectory.SRC_GITHUB_REGISTRY,
                                region = "GITHUB-GLOBAL",
                                discoveredAt = now
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        results.values.toList()
    }

    /**
     * Explores live banks and login portals on the internet for a specific query
     * (e.g. "chime", "credit union", "chase", or a broad sync when query is blank).
     */
    suspend fun exploreInternetForBanks(
        query: String,
        fdicOffset: Int = 0,
        wikidataOffset: Int = 0
    ): InternetExplorationResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        val collected = LinkedHashMap<String, ForbiddenSiteEntity>()
        var fdicTotal = 0
        var fdicCount = 0
        var wikidataCount = 0
        var liveProbed = 0
        var lastError: String? = null

        try {
            val (fdicList, total) = exploreFdicBanks(
                offset = fdicOffset,
                limit = if (cleanQuery.isBlank()) 500 else 250,
                query = cleanQuery.ifBlank { null }
            )
            fdicTotal = total
            fdicCount = fdicList.size
            fdicList.forEach { collected.putIfAbsent(it.rule, it) }
        } catch (e: Exception) {
            lastError = e.message
        }

        try {
            val wikiList = exploreWikidataGlobalBanks(
                limit = if (cleanQuery.isBlank()) 250 else 100,
                offset = wikidataOffset,
                query = cleanQuery.ifBlank { null }
            )
            wikidataCount = wikiList.size
            wikiList.forEach { collected.putIfAbsent(it.rule, it) }
        } catch (e: Exception) {
            if (lastError == null) lastError = e.message
        }

        try {
            val githubList = exploreGitHubBankingRegistries(cleanQuery)
            githubList.forEach { collected.putIfAbsent(it.rule, it) }
        } catch (_: Exception) {
        }

        // If exploring Chime or any specific bank query, also run live internet portal probing
        // on candidate portals & Wikipedia/DuckDuckGo references (zero DNS/VPS/simulation).
        if (cleanQuery.isNotBlank()) {
            val candidateUrls = buildCandidatePortalUrlsForQuery(cleanQuery)
            for (candidateUrl in candidateUrls) {
                val probed = probeUnknownUrlIfBankingPortal(
                    rawUrl = candidateUrl,
                    sourceOverride = GlobalBankDirectory.SRC_INTERNET_EXPLORER,
                    forceAllowKnownBank = true
                )
                if (probed != null) {
                    collected.putIfAbsent(probed.rule, probed)
                    liveProbed++
                }
            }

            // If user specifically explored Chime on the internet, also fetch Chime's real
            // FDIC partner banks (Stride Bank & The Bancorp Bank) directly from FDIC API
            if (cleanQuery.contains("chime", ignoreCase = true)) {
                try {
                    val (strideList, _) = exploreFdicBanks(offset = 0, limit = 10, query = "Stride Bank")
                    val (bancorpList, _) = exploreFdicBanks(offset = 0, limit = 10, query = "The Bancorp Bank")
                    (strideList + bancorpList).forEach { partner ->
                        collected.putIfAbsent(partner.rule, partner)
                        fdicCount++
                    }
                } catch (_: Exception) {
                }
            }

            // Query DuckDuckGo Instant Answer API for official website links of the searched bank
            try {
                val ddgSites = queryDuckDuckGoOfficialSites(cleanQuery)
                ddgSites.forEach { site ->
                    collected.putIfAbsent(site.rule, site)
                    liveProbed++
                }
            } catch (_: Exception) {
            }
        }

        InternetExplorationResult(
            discoveredSites = collected.values.toList(),
            fdicTotalAvailable = fdicTotal,
            fdicFetchedCount = fdicCount,
            wikidataFetchedCount = wikidataCount,
            liveProbedCount = liveProbed,
            errorMessage = if (collected.isEmpty()) lastError else null
        )
    }

    /**
     * Performs a fast real HTTPS fetch of an unfamiliar URL's head/HTML on the internet
     * (no WebView, no VPN, no DNS) and checks page title + DOM login/banking signals.
     */
    suspend fun probeUnknownUrlIfBankingPortal(
        rawUrl: String,
        sourceOverride: String = GlobalBankDirectory.SRC_INTERNET_EXPLORER,
        forceAllowKnownBank: Boolean = false
    ): ForbiddenSiteEntity? = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim().let { if (it.contains("://")) it else "https://$it" }
        val host = WebBlockFilter.extractHostFromUrl(cleanUrl)
        if (host.isBlank() || (!forceAllowKnownBank && excludedNonBankDomains.any { host == it || host.endsWith(".$it") })) {
            return@withContext null
        }

        val htmlSample = httpGetHtmlHead(cleanUrl, PROBE_TIMEOUT_MS) ?: return@withContext null
        val pageTitle = extractHtmlTitle(htmlSample)
        val metaDesc = extractMetaDescription(htmlSample)
        val hasPasswordField = htmlSample.contains("type=\"password\"", ignoreCase = true) ||
            htmlSample.contains("type='password'", ignoreCase = true)
        val bodySample = stripHtmlTags("${metaDesc.orEmpty()} $htmlSample").take(3500)

        val domSignal = WebBlockFilter.analyzeWebPageDomSignals(
            url = cleanUrl,
            title = pageTitle,
            bodyTextSample = bodySample,
            hasPasswordInput = hasPasswordField
        )
        val isKnownOrPortal = WebBlockFilter.isBankingLoginUrl(cleanUrl) ||
            WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
            domSignal != null

        if (!isKnownOrPortal) return@withContext null

        val canonicalRule = WebBlockFilter.extractCanonicalPortalRule(cleanUrl) ?: host
        val resolvedName = pageTitle?.takeIf { it.isNotBlank() }?.take(72) ?: host
        val category = when {
            canonicalRule.contains("chime") || resolvedName.contains("chime", ignoreCase = true) ->
                GlobalBankDirectory.CAT_PREPAID_LOGIN
            canonicalRule.contains("creditunion") || resolvedName.contains("credit union", ignoreCase = true) ->
                GlobalBankDirectory.CAT_CREDIT_UNION
            else -> GlobalBankDirectory.CAT_US_BANK
        }

        ForbiddenSiteEntity(
            rule = canonicalRule,
            institutionName = resolvedName,
            category = category,
            source = sourceOverride,
            region = "INTERNET",
            discoveredAt = System.currentTimeMillis()
        )
    }

    private fun buildCandidatePortalUrlsForQuery(query: String): List<String> {
        val lower = query.trim().lowercase()
        val candidates = LinkedHashSet<String>()
        if (lower.contains("chime")) {
            candidates.add("https://app.chime.com/login")
            candidates.add("https://www.chime.com/login/")
            candidates.add("https://member.chime.com")
            candidates.add("https://www.chime.com")
        }
        val slug = lower.replace(Regex("[^a-z0-9]"), "")
        if (slug.length in 3..28) {
            candidates.add("https://www.$slug.com")
            candidates.add("https://login.$slug.com")
            candidates.add("https://app.$slug.com/login")
            candidates.add("https://online.$slug.com")
            if (!slug.endsWith("bank")) {
                candidates.add("https://www.${slug}bank.com")
            }
        }
        if (lower.contains('.') && !lower.contains(' ')) {
            candidates.add(if (lower.contains("://")) lower else "https://$lower")
        }
        return candidates.take(6)
    }

    private fun queryDuckDuckGoOfficialSites(query: String): List<ForbiddenSiteEntity> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoint = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
        val body = httpGetString(endpoint, 3_500) ?: return emptyList()
        val json = JSONObject(body)
        val results = mutableListOf<ForbiddenSiteEntity>()
        val now = System.currentTimeMillis()
        val heading = json.optString("Heading", "").trim().ifBlank { query }
        val abstractUrl = json.optString("AbstractURL", "").trim()

        val candidates = mutableListOf<String>()
        if (abstractUrl.isNotBlank()) candidates.add(abstractUrl)
        val resultsArr = json.optJSONArray("Results")
        if (resultsArr != null) {
            for (i in 0 until resultsArr.length()) {
                val url = resultsArr.optJSONObject(i)?.optString("FirstURL", "").orEmpty()
                if (url.isNotBlank()) candidates.add(url)
            }
        }

        for (candidate in candidates) {
            val host = normalizeDiscoveredHost(candidate) ?: continue
            if (WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
                WebBlockFilter.isBankingLoginUrl(candidate) ||
                host.contains("chime") ||
                WebBlockFilter.isForbiddenBankQueryText("$heading $host")
            ) {
                results.add(
                    ForbiddenSiteEntity(
                        rule = host,
                        institutionName = heading.take(72),
                        category = if (host.contains("chime")) {
                            GlobalBankDirectory.CAT_PREPAID_LOGIN
                        } else {
                            GlobalBankDirectory.CAT_GLOBAL_BANK
                        },
                        source = GlobalBankDirectory.SRC_INTERNET_EXPLORER,
                        region = "INTERNET",
                        discoveredAt = now
                    )
                )
            }
        }
        return results
    }

    fun normalizeDiscoveredHost(rawWebsite: String?): String? {
        val host = WebBlockFilter.extractHostFromUrl(rawWebsite)
            .removePrefix("www.")
            .trim()
            .lowercase()
        if (host.isBlank() || !host.contains('.')) return null
        if (host.length < 4 || host.length > 120) return null
        if (excludedNonBankDomains.any { safe -> host == safe || host.endsWith(".$safe") }) return null
        if (host.endsWith(".gov") || host.endsWith(".edu")) return null
        return host
    }

    private fun httpGetString(
        urlString: String,
        timeoutMs: Int,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGetHtmlHead(urlString: String, timeoutMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            val code = conn.responseCode
            if (code !in 200..399) return null
            val stream = conn.inputStream ?: return null
            val buffer = ByteArray(MAX_PROBE_BYTES)
            var totalRead = 0
            stream.use { input ->
                while (totalRead < MAX_PROBE_BYTES) {
                    val read = input.read(buffer, totalRead, MAX_PROBE_BYTES - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
            }
            if (totalRead <= 0) null else String(buffer, 0, totalRead, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractHtmlTitle(html: String): String? {
        val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html) ?: return null
        return match.groupValues.getOrNull(1)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun extractMetaDescription(html: String): String? {
        val match = Regex(
            "<meta[^>]*name=[\"']description[\"'][^>]*content=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        ).find(html) ?: return null
        return match.groupValues.getOrNull(1)?.trim()
    }

    private fun stripHtmlTags(html: String): String {
        return html.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
