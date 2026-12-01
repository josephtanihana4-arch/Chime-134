import Foundation

public enum BlockMatchReason: String {
    case aiStudioAndBuilders = "AI Studio & AI Builders"
    case calAbleGovSavings = "CalABLE & Gov Savings"
    case capitalAndBanking = "Capital, Banking & Mail"
    case customOrLearned = "Custom & Learned Rules"
}

public struct WebBlockFilter {

    public static let aiStudioDomains: Set<String> = [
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
        "generativeai.google",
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
        "character.ai",
        "suno.com",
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
    ]

    public static let aiBuilderPaths: [String] = [
        "cloud.google.com/vertex-ai",
        "console.cloud.google.com/vertex-ai",
        "console.cloud.google.com/ai",
        "cloud.google.com/ai-platform",
        "console.cloud.google.com/ai-platform",
        "cloud.google.com/generative-ai-studio",
        "firebase.google.com/products/studio",
        "google.com/research",
        "google.com/labs"
    ]

    public static let calAbleAndGovSavingsDomains: Set<String> = [
        "calable.ca.gov",
        "mycalable.com",
        "www.mycalable.com",
        "calable.com",
        "calablesavings.com",
        "treasurydirect.gov",
        "www.treasurydirect.gov",
        "savewithable.com",
        "ablenrc.org",
        "ableforalla.com",
        "stableaccount.com",
        "ableunited.com",
        "texasable.org",
        "paable.com",
        "mynyable.org",
        "ableforillinois.com",
        "able.virginia.gov",
        "oregonablesavings.com",
        "marylandable.org",
        "miable.org",
        "coloradoable.org",
        "fl-able.com"
    ]

    public static let calAblePaths: [String] = [
        "treasurer.ca.gov/calable"
    ]

    public static let bankingAndCapitalDomains: Set<String> = [
        "capitalone.com",
        "verified.capitalone.com",
        "capitalone360.com",
        "texascapitalbank.com",
        "onlinebanking.texascapitalbank.com",
        "chime.com",
        "app.chime.com",
        "member.chime.com",
        "login.chime.com",
        "auth.chime.com",
        "chimebank.com",
        "stridebank.com",
        "thebancorp.com",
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
        "chase.com",
        "secure.chase.com",
        "bankofamerica.com",
        "wellsfargo.com",
        "citibank.com",
        "citi.com",
        "usbank.com",
        "pnc.com",
        "tdbank.com",
        "truist.com",
        "regions.com",
        "navyfederal.org",
        "usaa.com",
        "sofi.com",
        "ally.com",
        "discover.com",
        "americanexpress.com",
        "varomoney.com",
        "varo.com",
        "moneylion.com",
        "dave.com",
        "brigit.com",
        "current.com",
        "albert.com",
        "cash.app",
        "venmo.com",
        "paypal.com",
        "wise.com",
        "revolut.com",
        "robinhood.com",
        "coinbase.com",
        "fidelity.com",
        "schwab.com",
        "vanguard.com",
        "mail.yahoo.com",
        "login.yahoo.com",
        "overview.mail.yahoo.com"
    ]

    public static let safeDomains: Set<String> = [
        "apple.com",
        "google.com",
        "www.google.com",
        "youtube.com",
        "youtu.be",
        "wikipedia.org",
        "wikimedia.org",
        "stackoverflow.com",
        "reddit.com",
        "arxiv.org",
        "bing.com",
        "duckduckgo.com",
        "nih.gov",
        "federalreserve.gov",
        "fdic.gov"
    ]

    public static func extractHost(from rawInput: String) -> String {
        let trimmed = rawInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }
        if !trimmed.contains("://"), !trimmed.contains("/"), !trimmed.contains("?"), !trimmed.contains("#"), !trimmed.contains(" ") {
            return trimmed.trimmingCharacters(in: CharacterSet(charactersIn: ".")).lowercased()
        }
        let withScheme = trimmed.contains("://") ? trimmed : "https://\(trimmed)"
        if let url = URL(string: withScheme), let host = url.host?.lowercased(), !host.isEmpty {
            return host.trimmingCharacters(in: CharacterSet(charactersIn: "."))
        }
        let stripped = withScheme.components(separatedBy: "://").last ?? trimmed
        let hostOnly = stripped.components(separatedBy: "/").first?
            .components(separatedBy: "?").first?
            .components(separatedBy: ":").first ?? stripped
        return hostOnly.trimmingCharacters(in: CharacterSet(charactersIn: ".")).lowercased()
    }

    public static func matchesDomainInSet(_ cleanHost: String, in domainSet: Set<String>) -> Bool {
        if cleanHost.isEmpty || domainSet.isEmpty { return false }
        if domainSet.contains(cleanHost) { return true }
        let stripped = cleanHost.hasPrefix("www.") ? String(cleanHost.dropFirst(4)) : cleanHost
        if stripped != cleanHost && domainSet.contains(stripped) { return true }
        if domainSet.contains("www.\(stripped)") { return true }

        var searchStart = cleanHost.startIndex
        while let dotIndex = cleanHost[searchStart...].firstIndex(of: ".") {
            let nextIndex = cleanHost.index(after: dotIndex)
            if nextIndex >= cleanHost.endIndex { break }
            let parent = String(cleanHost[nextIndex...])
            if domainSet.contains(parent) || domainSet.contains("www.\(parent)") {
                return true
            }
            searchStart = nextIndex
        }
        return false
    }

    public static func isAllowlistedAiResumeHost(_ host: String) -> Bool {
        let clean = extractHost(from: host)
        guard !clean.isEmpty else { return false }
        if matchesDomainInSet(clean, in: calAbleAndGovSavingsDomains) { return false }
        if DomainListRegistry.shared.isBlockedBank20kHost(clean) { return false }
        return DomainListRegistry.shared.isAllowlistedAiResumeHost(clean)
    }

    public static func isSafeCommonHost(_ host: String) -> Bool {
        let clean = extractHost(from: host)
        guard !clean.isEmpty else { return false }
        if DomainListRegistry.shared.isBlockedBank20kHost(clean) { return false }
        if isAllowlistedAiResumeHost(clean) { return true }
        return matchesDomainInSet(clean, in: safeDomains)
    }

    public static func isBlockedUrl(
        _ urlString: String,
        blockAi: Bool = true,
        blockBanking: Bool = true,
        blockCalAble: Bool = true,
        customRules: Set<String> = []
    ) -> Bool {
        return matchBlockReason(
            urlString,
            blockAi: blockAi,
            blockBanking: blockBanking,
            blockCalAble: blockCalAble,
            customRules: customRules
        ) != nil
    }

    public static func matchBlockReason(
        _ urlString: String,
        blockAi: Bool = true,
        blockBanking: Bool = true,
        blockCalAble: Bool = true,
        customRules: Set<String> = []
    ) -> BlockMatchReason? {
        let host = extractHost(from: urlString)
        guard !host.isEmpty else { return nil }
        let normalizedFull = urlString.lowercased()
            .replacingOccurrences(of: "https://", with: "")
            .replacingOccurrences(of: "http://", with: "")
            .trimmingCharacters(in: CharacterSet(charactersIn: "/"))

        if blockCalAble {
            if matchesDomainInSet(host, in: calAbleAndGovSavingsDomains) ||
                calAblePaths.contains(where: { normalizedFull.contains($0) }) {
                return .calAbleGovSavings
            }
        }

        if blockBanking && DomainListRegistry.shared.isBlockedBank20kHost(host) {
            return .capitalAndBanking
        }

        if isAllowlistedAiResumeHost(host) {
            return nil
        }

        if blockAi {
            if matchesDomainInSet(host, in: aiStudioDomains) ||
                aiBuilderPaths.contains(where: { normalizedFull.contains($0) }) ||
                host.contains("aistudio") ||
                host.contains("aibuilder") {
                return .aiStudioAndBuilders
            }
        }

        if isSafeCommonHost(host) {
            return nil
        }

        if blockBanking {
            if matchesDomainInSet(host, in: bankingAndCapitalDomains) ||
                host.hasSuffix(".bank") ||
                host.hasSuffix(".creditunion") {
                return .capitalAndBanking
            }
        }

        if !customRules.isEmpty {
            if matchesDomainInSet(host, in: customRules) ||
                customRules.contains(where: { rule in
                    let cleanRule = rule.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                    return !cleanRule.isEmpty && (normalizedFull == cleanRule || normalizedFull.hasPrefix(cleanRule + "/"))
                }) {
                return .customOrLearned
            }
        }

        return nil
    }
}
