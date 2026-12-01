package com.example.data.catalog

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.Collections

data class DomainRegistryStats(
    val isLoaded: Boolean = false,
    val blockedBankCount: Int = 0,
    val allowlistedAiResumeCount: Int = 0,
    val blockedBanksSha256: String = "",
    val allowlistAiResumeSha256: String = ""
)

/**
 * High-speed O(1) in-memory registry for:
 * 1) 20,000 Blocked Bank & Credit Union domains (`assets/registries/blocked_banks_20000.txt`)
 * 2) 20,000 Allowlisted AI Resume & Cover Letter websites (`assets/registries/allowlist_ai_resume_20000.txt`,
 *    including chatgpt.com, openai.com, claude.ai, gemini.google.com, resume.io, zety.com, etc.)
 *
 * Designed for 0% Wi-Fi & 5G mobile data slowdown: loads once on background I/O into HashSets
 * and mirrors into the 2.5 GB Persistent Code Vault (`code_vault_2_5gb/registries/`).
 */
object DomainListRegistry {

    const val ASSET_BLOCKED_BANKS = "registries/blocked_banks_20000.txt"
    const val ASSET_ALLOWLIST_AI_RESUME = "registries/allowlist_ai_resume_20000.txt"

    val coreAllowlistedAiResumeDomains: Set<String> = setOf(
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
    )

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var blockedBankSet: Set<String> = emptySet()

    @Volatile
    private var blockedBankOrderedList: List<String> = emptyList()

    @Volatile
    private var allowlistedAiResumeSet: Set<String> = coreAllowlistedAiResumeDomains

    @Volatile
    private var allowlistedAiResumeOrderedList: List<String> = coreAllowlistedAiResumeDomains.sorted()

    @Volatile
    private var blockedBanksSha256: String = ""

    @Volatile
    private var allowlistAiResumeSha256: String = ""

    private val loadLock = Any()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(loadLock) {
            if (loaded) return
            val appCtx = context.applicationContext

            val (bankList, bankSha) = loadDomainList(
                context = appCtx,
                assetPath = ASSET_BLOCKED_BANKS,
                vaultRelPath = ASSET_BLOCKED_BANKS
            )
            val (aiList, aiSha) = loadDomainList(
                context = appCtx,
                assetPath = ASSET_ALLOWLIST_AI_RESUME,
                vaultRelPath = ASSET_ALLOWLIST_AI_RESUME
            )

            val bankHashSet = HashSet<String>((bankList.size * 4 / 3) + 16).apply {
                addAll(bankList)
            }
            val aiHashSet = HashSet<String>((aiList.size * 4 / 3) + 128).apply {
                addAll(coreAllowlistedAiResumeDomains)
                addAll(aiList)
            }

            blockedBankSet = Collections.unmodifiableSet(bankHashSet)
            blockedBankOrderedList = Collections.unmodifiableList(bankList)
            allowlistedAiResumeSet = Collections.unmodifiableSet(aiHashSet)
            allowlistedAiResumeOrderedList = Collections.unmodifiableList(
                if (aiList.isNotEmpty()) aiList else coreAllowlistedAiResumeDomains.sorted()
            )
            blockedBanksSha256 = bankSha
            allowlistAiResumeSha256 = aiSha
            loaded = true
        }
    }

    private fun loadDomainList(
        context: Context,
        assetPath: String,
        vaultRelPath: String
    ): Pair<List<String>, String> {
        val rawBytes: ByteArray? = try {
            context.assets.open(assetPath).use { it.readBytes() }
        } catch (_: Exception) {
            try {
                val vaultFile = File(PersistentCodeStoreManager.getStoreDirectory(context), vaultRelPath)
                if (vaultFile.exists() && vaultFile.isFile) vaultFile.readBytes() else null
            } catch (_: Exception) {
                null
            }
        }

        if (rawBytes == null || rawBytes.isEmpty()) {
            return emptyList<String>() to ""
        }

        val shaHex = MessageDigest.getInstance("SHA-256")
            .digest(rawBytes)
            .joinToString("") { "%02x".format(it) }

        val result = ArrayList<String>(20_050)
        rawBytes.inputStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                val clean = line.trim().trimEnd('.').lowercase()
                if (clean.isNotEmpty() && !clean.startsWith("#") && clean.contains('.')) {
                    result.add(clean)
                }
            }
        }
        return result to shaHex
    }

    fun getBlockedBankDomains(): List<String> = blockedBankOrderedList

    fun getBlockedBankDomainSet(): Set<String> = blockedBankSet

    fun getAllowlistedAiResumeDomains(): List<String> = allowlistedAiResumeOrderedList

    fun getAllowlistedAiResumeDomainSet(): Set<String> = allowlistedAiResumeSet

    fun isBlockedBank20kHost(cleanHost: String): Boolean {
        if (cleanHost.isEmpty() || blockedBankSet.isEmpty()) return false
        return matchesInSet(cleanHost, blockedBankSet)
    }

    fun isAllowlistedAiResumeHost(cleanHost: String): Boolean {
        if (cleanHost.isEmpty()) return false
        return matchesInSet(cleanHost, allowlistedAiResumeSet)
    }

    fun searchBlockedBanks20k(query: String, limit: Int = 80): List<String> {
        val clean = query.trim().lowercase()
        val source = blockedBankOrderedList
        if (source.isEmpty()) return emptyList()
        if (clean.isEmpty()) return source.take(limit)
        val out = ArrayList<String>(limit)
        for (domain in source) {
            if (domain.contains(clean)) {
                out.add(domain)
                if (out.size >= limit) break
            }
        }
        return out
    }

    fun searchAllowlistedAiResume20k(query: String, limit: Int = 80): List<String> {
        val clean = query.trim().lowercase()
        val source = allowlistedAiResumeOrderedList
        if (source.isEmpty()) return emptyList()
        if (clean.isEmpty()) return source.take(limit)
        val out = ArrayList<String>(limit)
        for (domain in source) {
            if (domain.contains(clean)) {
                out.add(domain)
                if (out.size >= limit) break
            }
        }
        return out
    }

    fun getRegistryStats(): DomainRegistryStats {
        return DomainRegistryStats(
            isLoaded = loaded,
            blockedBankCount = blockedBankOrderedList.size,
            allowlistedAiResumeCount = allowlistedAiResumeOrderedList.size,
            blockedBanksSha256 = blockedBanksSha256,
            allowlistAiResumeSha256 = allowlistAiResumeSha256
        )
    }

    private fun matchesInSet(cleanHost: String, set: Set<String>): Boolean {
        if (set.contains(cleanHost)) return true
        val stripped = if (cleanHost.startsWith("www.")) cleanHost.substring(4) else cleanHost
        if (stripped != cleanHost && set.contains(stripped)) return true
        var dotIdx = cleanHost.indexOf('.')
        while (dotIdx >= 0 && dotIdx + 1 < cleanHost.length) {
            val parent = cleanHost.substring(dotIdx + 1)
            if (set.contains(parent)) return true
            dotIdx = cleanHost.indexOf('.', dotIdx + 1)
        }
        return false
    }
}
