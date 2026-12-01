package com.example.data.catalog

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest

data class EmbeddedCodeFileEntry(
    val path: String,
    val category: String,
    val sizeBytes: Long,
    val sha256: String
) {
    val fileName: String
        get() = path.substringAfterLast('/')

    val isTextReadable: Boolean
        get() {
            val lower = path.lowercase()
            return !lower.endsWith(".jpg") &&
                !lower.endsWith(".jpeg") &&
                !lower.endsWith(".png") &&
                !lower.endsWith(".webp") &&
                !lower.endsWith(".ttf") &&
                !lower.endsWith(".otf") &&
                !lower.endsWith(".jar") &&
                !lower.endsWith(".mp4") &&
                !lower.endsWith(".webm") &&
                !lower.endsWith(".mov") &&
                !lower.endsWith(".keystore")
        }
}

data class EmbeddedCodeInventory(
    val title: String = "VaultLock All-in-One Codebase",
    val version: String = "4.0",
    val architecture: String = "",
    val vaultCapacityBytes: Long = PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES,
    val vaultCapacityMb: Long = 2560L,
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
    val files: List<EmbeddedCodeFileEntry> = emptyList()
)

/**
 * Reads and verifies all repository source files, tests, iOS/Xcode sources, resources,
 * scripts, and documentation embedded inside APK assets (`assets/source_code/`).
 */
object EmbeddedCodeCatalog {

    private const val ASSET_ROOT = "source_code"
    private const val CATALOG_FILE = "$ASSET_ROOT/CODE_CATALOG.json"

    fun loadInventory(context: Context): EmbeddedCodeInventory {
        return try {
            val rawJson = context.assets.open(CATALOG_FILE).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            parseInventoryJson(rawJson)
        } catch (_: Exception) {
            EmbeddedCodeInventory()
        }
    }

    internal fun parseInventoryJson(rawJson: String): EmbeddedCodeInventory {
        val root = JSONObject(rawJson)
        val array = root.optJSONArray("files")
        val entries = mutableListOf<EmbeddedCodeFileEntry>()
        var totalBytes = 0L
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val path = item.optString("path").trim()
                if (path.isBlank()) continue
                val size = item.optLong("size", 0L).coerceAtLeast(0L)
                val sha256 = item.optString("sha256").trim()
                val category = item.optString("category").ifBlank { inferCategory(path) }
                totalBytes += size
                entries.add(
                    EmbeddedCodeFileEntry(
                        path = path,
                        category = category,
                        sizeBytes = size,
                        sha256 = sha256
                    )
                )
            }
        }
        val parsedCapBytes = root.optLong(
            "vaultCapacityBytes",
            PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES
        ).coerceAtLeast(PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES)
        val parsedCapMb = root.optLong("vaultCapacityMb", parsedCapBytes / (1024L * 1024L))
        return EmbeddedCodeInventory(
            title = root.optString("title", "VaultLock All-in-One Codebase"),
            version = root.optString("version", "4.0"),
            architecture = root.optString("architecture", ""),
            vaultCapacityBytes = parsedCapBytes,
            vaultCapacityMb = parsedCapMb,
            totalFiles = entries.size,
            totalBytes = totalBytes,
            files = entries.sortedBy { it.path }
        )
    }

    fun readSourceFile(
        context: Context,
        entry: EmbeddedCodeFileEntry,
        maxChars: Int = 120_000
    ): Pair<String, String> {
        val cleanPath = entry.path.trim().replace('\\', '/')
        if (cleanPath.isBlank() || cleanPath.contains("..") || cleanPath.startsWith("/")) {
            return "Invalid embedded asset path." to ""
        }
        return try {
            val bytes = context.assets.open("$ASSET_ROOT/$cleanPath").use { it.readBytes() }
            val actualSha = computeSha256Hex(bytes)
            val content = if (!entry.isTextReadable) {
                "[Binary Asset Bundled in APK]\n" +
                    "Path: $cleanPath\n" +
                    "Category: ${entry.category}\n" +
                    "Size: ${bytes.size} bytes\n" +
                    "SHA-256: $actualSha"
            } else {
                val text = bytes.toString(Charsets.UTF_8)
                if (text.length > maxChars) {
                    text.take(maxChars) + "\n\n... [Truncated at $maxChars characters; total ${text.length} chars]"
                } else {
                    text
                }
            }
            content to actualSha
        } catch (e: Exception) {
            "Unable to read asset ($cleanPath): ${e.localizedMessage}" to ""
        }
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
    }

    fun inferCategory(relativePath: String): String {
        val norm = relativePath.replace('\\', '/')
        return when {
            norm.startsWith("android_kotlin/") -> "Android Kotlin"
            norm.startsWith("android_tests/") -> "Unit Tests"
            norm.startsWith("android_res/") -> "Android Resources"
            norm.startsWith("ios_swift/") -> "iOS Swift"
            norm.startsWith("xcode_project/") -> "Xcode Project"
            norm.startsWith("build_configs/") -> "Build Configs"
            norm.startsWith("firebase_configs/") -> "Firebase Configs"
            norm.startsWith("scripts/") -> "Build & Deploy Scripts"
            norm.startsWith("registries/") -> "20K Domain Registries"
            norm.startsWith("docs/") || norm == "AndroidManifest.xml" || norm == "metadata.json" -> "Docs & Manifest"
            else -> "Project Files"
        }
    }
}
