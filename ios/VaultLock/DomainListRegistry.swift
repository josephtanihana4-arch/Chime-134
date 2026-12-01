import Foundation
import CryptoKit

public struct DomainRegistryStats {
    public let isLoaded: Bool
    public let blockedBankCount: Int
    public let allowlistedAiResumeCount: Int
    public let blockedBanksSha256: String
    public let allowlistAiResumeSha256: String
}

public final class DomainListRegistry {
    public static let shared = DomainListRegistry()

    public static let assetBlockedBanksPath = "registries/blocked_banks_20000.txt"
    public static let assetAllowlistAiResumePath = "registries/allowlist_ai_resume_20000.txt"

    public let coreAllowlistedAiResumeDomains: Set<String> = [
        "chatgpt.com",
        "chat.openai.com",
        "openai.com",
        "platform.openai.com",
        "auth.openai.com",
        "cdn.oaistatic.com",
        "claude.ai",
        "anthropic.com",
        "console.anthropic.com",
        "gemini.google.com",
        "copilot.microsoft.com",
        "perplexity.ai",
        "poe.com",
        "you.com",
        "phind.com",
        "deepseek.com",
        "chat.deepseek.com",
        "grok.com",
        "x.ai",
        "meta.ai",
        "mistral.ai",
        "chat.mistral.ai",
        "cohere.com",
        "huggingface.co",
        "hf.co",
        "pi.ai",
        "inflection.ai",
        "qwen.ai",
        "chat.qwen.ai",
        "resume.io",
        "novoresume.com",
        "zety.com",
        "kickresume.com",
        "rezi.ai",
        "tealhq.com",
        "enhancv.com",
        "canva.com",
        "grammarly.com",
        "app.grammarly.com",
        "quillbot.com",
        "wordtune.com",
        "prowritingaid.com",
        "hemingwayapp.com",
        "jasper.ai",
        "copy.ai",
        "writesonic.com",
        "rytr.me",
        "coverletter.ai",
        "coverdoc.ai",
        "coverlettergenerator.ai",
        "myperfectresume.com",
        "livecareer.com",
        "resumegenius.com",
        "resumebuilder.com",
        "resume.com",
        "visualcv.com",
        "rxresu.me",
        "standardresume.co",
        "flowcv.com",
        "cvmaker.com",
        "cvmaker.uk",
        "cvwizard.com",
        "resumake.io",
        "overleaf.com",
        "latextemplates.com",
        "resumeworded.com",
        "jobscan.co",
        "careerflow.ai",
        "huntr.co",
        "simplify.jobs",
        "loopcv.pro",
        "sonara.ai",
        "lazyapply.com",
        "finalroundai.com",
        "interviewing.io",
        "wonsulting.ai",
        "resumai.com",
        "beamjobs.com",
        "cake.me",
        "cakeresume.com",
        "credly.com",
        "linkedin.com",
        "indeed.com",
        "glassdoor.com",
        "ziprecruiter.com",
        "monster.com",
        "careerbuilder.com",
        "dice.com",
        "wellfound.com",
        "builtin.com",
        "flexjobs.com",
        "remotive.com",
        "weworkremotely.com",
        "docs.google.com",
        "drive.google.com",
        "notion.so",
        "notion.site",
        "coda.io",
        "slite.com",
        "word.cloud.microsoft"
    ]

    private let lock = NSLock()
    private var loaded: Bool = false
    private var blockedBankSet: Set<String> = []
    private var blockedBankOrdered: [String] = []
    private var allowlistedAiResumeSet: Set<String> = []
    private var allowlistedAiResumeOrdered: [String] = []
    private var blockedBanksSha256: String = ""
    private var allowlistAiResumeSha256: String = ""

    private init() {
        allowlistedAiResumeSet = coreAllowlistedAiResumeDomains
        allowlistedAiResumeOrdered = coreAllowlistedAiResumeDomains.sorted()
    }

    public func ensureLoaded() {
        lock.lock()
        let already = loaded
        lock.unlock()
        if already { return }

        let (banks, bankSha) = loadDomainList(
            fileName: "blocked_banks_20000",
            relPath: DomainListRegistry.assetBlockedBanksPath
        )
        let (aiSites, aiSha) = loadDomainList(
            fileName: "allowlist_ai_resume_20000",
            relPath: DomainListRegistry.assetAllowlistAiResumePath
        )

        var aiSet = coreAllowlistedAiResumeDomains
        aiSet.reserveCapacity(aiSites.count + coreAllowlistedAiResumeDomains.count)
        for item in aiSites {
            aiSet.insert(item)
        }

        lock.lock()
        if !loaded {
            blockedBankSet = Set(banks)
            blockedBankOrdered = banks
            allowlistedAiResumeSet = aiSet
            allowlistedAiResumeOrdered = aiSites.isEmpty ? coreAllowlistedAiResumeDomains.sorted() : aiSites
            blockedBanksSha256 = bankSha
            allowlistAiResumeSha256 = aiSha
            loaded = true
        }
        lock.unlock()
    }

    private func loadDomainList(fileName: String, relPath: String) -> ([String], String) {
        let storeUrl = PersistentCodeStoreManager.resolveStoreDirectory().appendingPathComponent(relPath)
        let candidateUrls: [URL?] = [
            Bundle.main.url(forResource: fileName, withExtension: "txt", subdirectory: "registries"),
            Bundle.main.url(forResource: fileName, withExtension: "txt", subdirectory: "AllProjectCode/registries"),
            Bundle.main.bundleURL.appendingPathComponent(relPath),
            Bundle.main.bundleURL.appendingPathComponent("AllProjectCode/\(relPath)"),
            storeUrl
        ]

        var rawData: Data?
        for url in candidateUrls.compactMap({ $0 }) {
            if let data = try? Data(contentsOf: url), !data.isEmpty {
                rawData = data
                break
            }
        }
        guard let data = rawData, let text = String(data: data, encoding: .utf8) else {
            return ([], "")
        }

        let sha = SHA256.hash(data: data).compactMap { String(format: "%02x", $0) }.joined()
        var list: [String] = []
        list.reserveCapacity(20_050)
        text.enumerateLines { line, _ in
            let clean = line.trimmingCharacters(in: .whitespacesAndNewlines)
                .trimmingCharacters(in: CharacterSet(charactersIn: "."))
                .lowercased()
            if !clean.isEmpty && !clean.hasPrefix("#") && clean.contains(".") {
                list.append(clean)
            }
        }
        return (list, sha)
    }

    public func isBlockedBank20kHost(_ cleanHost: String) -> Bool {
        ensureLoaded()
        lock.lock()
        let set = blockedBankSet
        lock.unlock()
        guard !cleanHost.isEmpty, !set.isEmpty else { return false }
        return matches(cleanHost, in: set)
    }

    public func isAllowlistedAiResumeHost(_ cleanHost: String) -> Bool {
        ensureLoaded()
        lock.lock()
        let set = allowlistedAiResumeSet
        lock.unlock()
        guard !cleanHost.isEmpty, !set.isEmpty else { return false }
        return matches(cleanHost, in: set)
    }

    public func getBlockedBankDomains() -> [String] {
        ensureLoaded()
        lock.lock()
        let list = blockedBankOrdered
        lock.unlock()
        return list
    }

    public func searchBlockedBanks20k(query: String, limit: Int = 12) -> [String] {
        ensureLoaded()
        lock.lock()
        let list = blockedBankOrdered
        lock.unlock()
        return filterDomains(list, query: query, limit: limit)
    }

    public func searchAllowlistedAiResume20k(query: String, limit: Int = 12) -> [String] {
        ensureLoaded()
        lock.lock()
        let list = allowlistedAiResumeOrdered
        lock.unlock()
        return filterDomains(list, query: query, limit: limit)
    }

    public func getStats() -> DomainRegistryStats {
        ensureLoaded()
        lock.lock()
        let stats = DomainRegistryStats(
            isLoaded: loaded,
            blockedBankCount: blockedBankOrdered.count,
            allowlistedAiResumeCount: allowlistedAiResumeOrdered.count,
            blockedBanksSha256: blockedBanksSha256,
            allowlistAiResumeSha256: allowlistAiResumeSha256
        )
        lock.unlock()
        return stats
    }

    private func filterDomains(_ source: [String], query: String, limit: Int) -> [String] {
        let clean = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if clean.isEmpty {
            return Array(source.prefix(limit))
        }
        var out: [String] = []
        out.reserveCapacity(limit)
        for domain in source {
            if domain.contains(clean) {
                out.append(domain)
                if out.count >= limit { break }
            }
        }
        return out
    }

    private func matches(_ cleanHost: String, in set: Set<String>) -> Bool {
        if set.contains(cleanHost) { return true }
        let stripped = cleanHost.hasPrefix("www.") ? String(cleanHost.dropFirst(4)) : cleanHost
        if stripped != cleanHost && set.contains(stripped) { return true }
        var idx = cleanHost.startIndex
        while let dot = cleanHost[idx...].firstIndex(of: ".") {
            let next = cleanHost.index(after: dot)
            if next >= cleanHost.endIndex { break }
            if set.contains(String(cleanHost[next...])) { return true }
            idx = next
        }
        return false
    }
}
