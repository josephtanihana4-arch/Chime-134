import Foundation

public struct WebBlockFilter {
    public static let aiStudioDomains: Set<String> = [
        "aistudio.google.com",
        "makersuite.google.com",
        "ai.google.dev",
        "gemini.google.com",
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
        "devin.ai",
        "emergent.sh",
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
        "same.new",
        "webflow.com",
        "framer.com",
        "wix.com",
        "durable.co",
        "10web.io",
        "huggingface.co",
        "hf.co",
        "chatgpt.com",
        "openai.com",
        "claude.ai",
        "anthropic.com",
        "perplexity.ai",
        "poe.com",
        "deepseek.com",
        "groq.com",
        "openrouter.ai",
        "mistral.ai",
        "cohere.com",
        "civitai.com",
        "midjourney.com",
        "elevenlabs.io",
        "grok.com",
        "x.ai",
        "copilot.microsoft.com",
        "meta.ai",
        "character.ai",
        "suno.com",
        "runwayml.com",
        "replicate.com",
        "blackbox.ai"
    ]

    public static let calAbleAndGovSavingsDomains: Set<String> = [
        "calable.ca.gov",
        "mycalable.com",
        "portal.mycalable.com",
        "calable.org",
        "treasurydirect.gov",
        "savewithable.com",
        "ablenrc.org",
        "stableaccount.com",
        "ableunited.com",
        "texasable.org",
        "paable.com",
        "mynyable.org"
    ]

    public static let bankingAndCapitalDomains: Set<String> = [
        "capitalone.com",
        "chime.com",
        "app.chime.com",
        "netspend.com",
        "greendot.com",
        "go2bank.com",
        "bluebird.com",
        "serve.com",
        "chase.com",
        "bankofamerica.com",
        "wellsfargo.com",
        "citi.com",
        "usbank.com",
        "pnc.com",
        "truist.com",
        "regions.com",
        "navyfederal.org",
        "sofi.com",
        "ally.com",
        "discover.com",
        "cash.app",
        "venmo.com",
        "paypal.com",
        "mail.yahoo.com",
        "login.yahoo.com",
        "texascapitalbank.com"
    ]

    public static let safeDomains: Set<String> = [
        "apple.com",
        "google.com",
        "youtube.com",
        "wikipedia.org",
        "github.com",
        "stackoverflow.com",
        "arxiv.org",
        "nih.gov",
        "fdic.gov"
    ]

    public static func isCalAbleOrGovSavingsUrl(_ urlString: String) -> Bool {
        let lower = urlString.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if lower.contains("treasurer.ca.gov/calable") || lower.contains("calable") {
            return true
        }
        guard let url = URL(string: lower.contains("://") ? lower : "https://\(lower)"),
              let host = url.host?.lowercased() else {
            return false
        }
        let clean = host.replacingOccurrences(of: "www.", with: "")
        return calAbleAndGovSavingsDomains.contains(clean) || calAbleAndGovSavingsDomains.contains(host)
    }

    public static func isBlockedUrl(
        _ urlString: String,
        blockAi: Bool = true,
        blockBanking: Bool = true,
        blockCalAble: Bool = true,
        customRules: [String] = [],
        learnedTerms: [String] = []
    ) -> Bool {
        let normalized = urlString.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let fullUrl = normalized.contains("://") ? normalized : "https://\(normalized)"
        guard let url = URL(string: fullUrl), let host = url.host?.lowercased() else {
            return false
        }
        let clean = host.replacingOccurrences(of: "www.", with: "")

        if safeDomains.contains(clean) || safeDomains.contains(host) {
            return false
        }

        if blockCalAble && isCalAbleOrGovSavingsUrl(fullUrl) {
            return true
        }

        if blockAi {
            if aiStudioDomains.contains(clean) || aiStudioDomains.contains(host) {
                return true
            }
            if clean.contains("aistudio") || clean.contains("aibuilder") || clean.contains("v0.dev") || clean.contains("bolt.new") {
                return true
            }
        }

        if blockBanking {
            if bankingAndCapitalDomains.contains(clean) || bankingAndCapitalDomains.contains(host) {
                return true
            }
            if clean.hasSuffix(".bank") || clean.hasSuffix(".creditunion") {
                return true
            }
            if clean.contains("chime") || clean.contains("capitalone") || clean.contains("netspend") || clean.contains("greendot") {
                return true
            }
            for rule in customRules where normalized.contains(rule.lowercased()) {
                return true
            }
            for term in learnedTerms where !term.isEmpty && clean.contains(term.lowercased()) {
                return true
            }
        }

        return false
    }
}
