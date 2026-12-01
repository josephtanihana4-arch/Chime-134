import Foundation

public struct InternetExplorationSummary {
    public let discoveredSites: [DiscoveredBankSite]
    public let fdicTotalAvailable: Int
    public let fdicFetchedCount: Int
    public let wikidataFetchedCount: Int
    public let liveProbedCount: Int
    public let errorMessage: String?
}

/// Live Internet Bank Explorer querying FDIC BankFind API, Wikidata Global Financial SPARQL,
/// and direct HTTPS page inspection via URLSession (zero simulation).
public final class InternetBankExplorer {
    public static let shared = InternetBankExplorer()

    private let session: URLSession = {
        let cfg = URLSessionConfiguration.ephemeral
        cfg.timeoutIntervalForRequest = 8.0
        cfg.timeoutIntervalForResource = 12.0
        return URLSession(configuration: cfg)
    }()

    private init() {}

    public func exploreInternetForBanks(query: String) async -> InternetExplorationSummary {
        let cleanQuery = query.trimmingCharacters(in: .whitespacesAndNewlines)
        var collected: [String: DiscoveredBankSite] = [:]
        var fdicTotal = 0
        var fdicCount = 0
        var wikiCount = 0
        var probedCount = 0
        var lastError: String?

        // 1. Live FDIC BankFind API
        do {
            let (fdicSites, total) = try await fetchFdicBanks(query: cleanQuery.isEmpty ? nil : cleanQuery, limit: cleanQuery.isEmpty ? 60 : 80)
            fdicTotal = total
            fdicCount = fdicSites.count
            for site in fdicSites where collected[site.rule] == nil {
                collected[site.rule] = site
            }
        } catch {
            lastError = error.localizedDescription
        }

        // 2. Live Wikidata Global Financial Institutions
        do {
            let wikiSites = try await fetchWikidataBanks(query: cleanQuery.isEmpty ? nil : cleanQuery, limit: cleanQuery.isEmpty ? 40 : 50)
            wikiCount = wikiSites.count
            for site in wikiSites where collected[site.rule] == nil {
                collected[site.rule] = site
            }
        } catch {
            if lastError == nil { lastError = error.localizedDescription }
        }

        // 3. Direct HTTPS portal probe when user enters a query/URL
        if !cleanQuery.isEmpty {
            let candidates = buildCandidateUrls(for: cleanQuery)
            for urlStr in candidates {
                if let probed = await probeUrlIfBankingPortal(urlStr) {
                    if collected[probed.rule] == nil {
                        collected[probed.rule] = probed
                        probedCount += 1
                    }
                }
            }
        }

        return InternetExplorationSummary(
            discoveredSites: Array(collected.values),
            fdicTotalAvailable: fdicTotal,
            fdicFetchedCount: fdicCount,
            wikidataFetchedCount: wikiCount,
            liveProbedCount: probedCount,
            errorMessage: collected.isEmpty ? lastError : nil
        )
    }

    private func fetchFdicBanks(query: String?, limit: Int) async throws -> ([DiscoveredBankSite], Int) {
        var endpoint = "https://banks.data.fdic.gov/api/institutions?filters=ACTIVE%3A1&fields=NAME,CERT,WEBADDR,CITY,STALP&sort_by=ASSET&sort_order=DESC&limit=\(limit)"
        if let q = query?.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed), !q.isEmpty {
            endpoint += "&search=\(q)"
        }
        guard let url = URL(string: endpoint) else { return ([], 0) }
        var req = URLRequest(url: url)
        req.setValue("VaultLock-iOS-BankExplorer/4.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            return ([], 0)
        }
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { return ([], 0) }
        let meta = root["meta"] as? [String: Any]
        let total = meta?["total"] as? Int ?? 0
        let rows = root["data"] as? [[String: Any]] ?? []

        var sites: [DiscoveredBankSite] = []
        for row in rows {
            guard let rowData = row["data"] as? [String: Any],
                  let name = rowData["NAME"] as? String,
                  let web = rowData["WEBADDR"] as? String else { continue }
            let state = (rowData["STALP"] as? String) ?? "US"
            let host = normalizeHost(web)
            guard let cleanHost = host else { continue }
            sites.append(
                DiscoveredBankSite(
                    rule: cleanHost,
                    institutionName: name,
                    category: "US Bank",
                    source: "FDIC_API",
                    region: "US-\(state)",
                    blockedCount: 0
                )
            )
        }
        return (sites, total)
    }

    private func fetchWikidataBanks(query: String?, limit: Int) async throws -> [DiscoveredBankSite] {
        let cleanQ = (query ?? "").replacingOccurrences(of: "\"", with: "").lowercased()
        let filter = cleanQ.isEmpty ? "" : "FILTER(CONTAINS(LCASE(?bankLabel), \"\(cleanQ)\"))"
        let sparql = """
        SELECT DISTINCT ?bankLabel ?website ?countryLabel WHERE {
          VALUES ?type { wd:Q22687 wd:Q161726 wd:Q7406919 wd:Q2904365 }
          ?bank wdt:P31 ?type .
          ?bank wdt:P856 ?website .
          OPTIONAL { ?bank wdt:P17 ?country . }
          SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
          \(filter)
        }
        LIMIT \(limit)
        """
        guard let encoded = sparql.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed),
              let url = URL(string: "https://query.wikidata.org/sparql?format=json&query=\(encoded)") else {
            return []
        }
        var req = URLRequest(url: url)
        req.setValue("application/sparql-results+json", forHTTPHeaderField: "Accept")
        req.setValue("VaultLock-iOS-BankExplorer/4.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let results = root["results"] as? [String: Any],
              let bindings = results["bindings"] as? [[String: Any]] else {
            return []
        }

        var sites: [DiscoveredBankSite] = []
        for item in bindings {
            let name = (item["bankLabel"] as? [String: Any])?["value"] as? String ?? ""
            let website = (item["website"] as? [String: Any])?["value"] as? String ?? ""
            let country = (item["countryLabel"] as? [String: Any])?["value"] as? String ?? "GLOBAL"
            guard !name.isEmpty, let host = normalizeHost(website) else { continue }
            sites.append(
                DiscoveredBankSite(
                    rule: host,
                    institutionName: name,
                    category: name.localizedCaseInsensitiveContains("credit union") ? "Credit Union" : "Global Bank",
                    source: "WIKIDATA_GLOBAL",
                    region: String(country.prefix(24)),
                    blockedCount: 0
                )
            )
        }
        return sites
    }

    private func probeUrlIfBankingPortal(_ rawUrl: String) async -> DiscoveredBankSite? {
        let withScheme = rawUrl.contains("://") ? rawUrl : "https://\(rawUrl)"
        guard let url = URL(string: withScheme), let host = normalizeHost(rawUrl) else { return nil }
        var req = URLRequest(url: url)
        req.timeoutInterval = 3.0
        req.setValue("VaultLock-iOS-BankExplorer/4.0", forHTTPHeaderField: "User-Agent")

        guard let (data, response) = try? await session.data(for: req),
              let http = response as? HTTPURLResponse,
              (200...399).contains(http.statusCode) else {
            return nil
        }
        let html = String(data: data.prefix(20_000), encoding: .utf8)?.lowercased() ?? ""
        let looksBanking = WebBlockFilter.isBlockedUrl(withScheme) ||
            (html.contains("type=\"password\"") && (html.contains("routing") || html.contains("checking") || html.contains("online banking") || html.contains("sign in")))
        guard looksBanking else { return nil }
        return DiscoveredBankSite(
            rule: host,
            institutionName: host,
            category: "US Bank",
            source: "INTERNET_EXPLORER",
            region: "INTERNET",
            blockedCount: 0
        )
    }

    private func buildCandidateUrls(for query: String) -> [String] {
        let lower = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        var urls: [String] = []
        if lower.contains("."), !lower.contains(" ") {
            urls.append("https://\(lower)")
        }
        let slug = lower.components(separatedBy: CharacterSet.alphanumerics.inverted).joined()
        if slug.count >= 3 && slug.count <= 24 {
            urls.append("https://www.\(slug).com")
            urls.append("https://app.\(slug).com/login")
            urls.append("https://login.\(slug).com")
        }
        return Array(urls.prefix(4))
    }

    private func normalizeHost(_ raw: String) -> String? {
        var host = WebBlockFilter.extractHost(from: raw)
        if host.hasPrefix("www.") {
            host = String(host.dropFirst(4))
        }
        guard host.count >= 4, host.contains("."), !WebBlockFilter.isSafeCommonHost(host) else { return nil }
        if host.hasSuffix(".gov") || host.hasSuffix(".edu") { return nil }
        return host
    }
}
