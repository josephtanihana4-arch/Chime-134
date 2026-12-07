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
        "arxiv.org"
    ]

    public static func isBlockedUrl(_ urlString: String, blockAi: Bool = true, blockBanking: Bool = true) -> Bool {
        guard let url = URL(string: urlString), let host = url.host?.lowercased() else {
            return false
        }
        let clean = host.replacingOccurrences(of: "www.", with: "")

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
        }

        return false
    }
}
