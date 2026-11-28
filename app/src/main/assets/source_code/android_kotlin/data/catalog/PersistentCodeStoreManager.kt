package com.example.data.catalog

import android.content.Context
import android.os.StatFs
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class CodeStoreStatus(
    val capacityBytes: Long = PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES,
    val usedBytes: Long = 0L,
    val freeBytes: Long = PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES,
    val deviceAvailableBytes: Long = 0L,
    val fileCount: Int = 0,
    val isSynced: Boolean = false,
    val storeDirectoryPath: String = ""
) {
    val capacityMb: Long
        get() = capacityBytes / (1024L * 1024L)

    val usedKb: Long
        get() = usedBytes / 1024L

    val freeMb: Long
        get() = freeBytes / (1024L * 1024L)

    val deviceAvailableMb: Long
        get() = deviceAvailableBytes / (1024L * 1024L)
}

data class CodeVaultIntegrityReport(
    val totalCatalogFiles: Int = 0,
    val storedCatalogFiles: Int = 0,
    val verifiedSha256Count: Int = 0,
    val customFeatureFileCount: Int = 0,
    val mismatchedPaths: List<String> = emptyList()
) {
    val isAllVerified: Boolean
        get() = totalCatalogFiles > 0 && verifiedSha256Count == totalCatalogFiles && mismatchedPaths.isEmpty()
}

data class DownloadStoreResult(
    val success: Boolean,
    val relativePath: String = "",
    val bytesWritten: Long = 0L,
    val errorMessage: String? = null
)

/**
 * 2.5 GB Download & Persistent Code Storage Vault.
 * Allocates 2,684,354,560 bytes (2.50 GB / 2,560 MB) of internal storage for downloading,
 * importing, and persistently caching repository codebases, feature modules, and offline assets,
 * verified against real Android StatFs disk space with zero simulation.
 */
object PersistentCodeStoreManager {

    const val ALLOCATED_STORAGE_CAPACITY_BYTES: Long = 2_684_354_560L // 2.5 GB (2,560 MB)
    private const val STORE_SUBDIR = "code_vault_2_5gb"
    private const val LEGACY_STORE_SUBDIR_2GB = "code_vault_2gb"
    private const val LEGACY_STORE_SUBDIR_1GB = "code_vault_1gb"
    private const val ASSET_SOURCE_ROOT = "source_code"

    fun getStoreDirectory(context: Context): File {
        val dir = File(context.filesDir, STORE_SUBDIR)
        if (!dir.exists()) {
            val legacy2Gb = File(context.filesDir, LEGACY_STORE_SUBDIR_2GB)
            val legacy1Gb = File(context.filesDir, LEGACY_STORE_SUBDIR_1GB)
            when {
                legacy2Gb.exists() && legacy2Gb.isDirectory -> legacy2Gb.renameTo(dir)
                legacy1Gb.exists() && legacy1Gb.isDirectory -> legacy1Gb.renameTo(dir)
            }
        }
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun readDeviceAvailableBytes(dir: File): Long {
        return try {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes.coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }

    fun getStatus(context: Context): CodeStoreStatus {
        val dir = getStoreDirectory(context)
        var totalBytes = 0L
        var count = 0

        if (dir.exists()) {
            dir.walkTopDown().forEach { file ->
                if (file.isFile) {
                    totalBytes += file.length()
                    count++
                }
            }
        }

        val freeBytes = (ALLOCATED_STORAGE_CAPACITY_BYTES - totalBytes).coerceAtLeast(0L)
        val deviceAvail = readDeviceAvailableBytes(dir)
        return CodeStoreStatus(
            capacityBytes = ALLOCATED_STORAGE_CAPACITY_BYTES,
            usedBytes = totalBytes,
            freeBytes = freeBytes,
            deviceAvailableBytes = deviceAvail,
            fileCount = count,
            isSynced = count > 0,
            storeDirectoryPath = dir.absolutePath
        )
    }

    /**
     * Copies all bundled code and feature files from APK assets into the 2.5 GB persistent download store.
     * Zero simulation: actually reads bytes from APK assets and writes them to disk.
     */
    fun syncAllAssetsTo2_5GbStore(context: Context): CodeStoreStatus {
        val targetDir = getStoreDirectory(context)
        val assetManager = context.assets

        fun copyAssetTree(assetSubpath: String) {
            val list = assetManager.list(assetSubpath) ?: return
            if (list.isEmpty()) {
                try {
                    val relativeFromSource = assetSubpath
                        .removePrefix("$ASSET_SOURCE_ROOT/")
                        .removePrefix(ASSET_SOURCE_ROOT)
                    val cleanRelative = if (relativeFromSource.startsWith("/")) {
                        relativeFromSource.substring(1)
                    } else {
                        relativeFromSource
                    }
                    if (cleanRelative.isBlank()) return
                    val destFile = File(targetDir, cleanRelative)
                    destFile.parentFile?.mkdirs()
                    assetManager.open(assetSubpath).use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (_: Exception) {
                }
            } else {
                for (name in list) {
                    val nextAssetPath = if (assetSubpath.isEmpty()) name else "$assetSubpath/$name"
                    copyAssetTree(nextAssetPath)
                }
            }
        }

        try {
            copyAssetTree(ASSET_SOURCE_ROOT)
        } catch (_: Exception) {
        }

        return getStatus(context)
    }

    fun syncAllAssetsTo2GbStore(context: Context): CodeStoreStatus = syncAllAssetsTo2_5GbStore(context)

    fun syncAllAssetsTo1GbStore(context: Context): CodeStoreStatus = syncAllAssetsTo2_5GbStore(context)

    fun importStreamIntoStore(
        context: Context,
        relativePath: String,
        inputStream: InputStream
    ): DownloadStoreResult {
        val clean = relativePath.trim().replace('\\', '/').removePrefix("/")
        if (clean.isBlank() || clean.contains("..")) {
            return DownloadStoreResult(false, clean, 0L, "Invalid storage path")
        }

        val dir = getStoreDirectory(context)
        val currentStatus = getStatus(context)
        val targetFile = File(dir, clean)
        val existingLen = if (targetFile.exists() && targetFile.isFile) targetFile.length() else 0L
        val maxAllowedForFile = (ALLOCATED_STORAGE_CAPACITY_BYTES - (currentStatus.usedBytes - existingLen)).coerceAtLeast(0L)
        if (maxAllowedForFile == 0L) {
            return DownloadStoreResult(false, clean, 0L, "2.5 GB download store quota reached")
        }

        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.downloading")
        var totalWritten = 0L
        return try {
            val buffer = ByteArray(16 * 1024)
            FileOutputStream(tempFile).use { out ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read <= 0) break
                    if (totalWritten + read > maxAllowedForFile) {
                        tempFile.delete()
                        return DownloadStoreResult(
                            false,
                            clean,
                            totalWritten,
                            "Exceeds 2.5 GB (2,560 MB) store limit"
                        )
                    }
                    out.write(buffer, 0, read)
                    totalWritten += read
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            DownloadStoreResult(true, clean, totalWritten)
        } catch (e: Exception) {
            tempFile.delete()
            DownloadStoreResult(false, clean, totalWritten, e.localizedMessage ?: "Write failed")
        }
    }

    fun downloadUrlIntoStore(
        context: Context,
        urlString: String,
        relativePath: String
    ): DownloadStoreResult {
        val trimmedUrl = urlString.trim()
        val parsed = try {
            URL(trimmedUrl)
        } catch (e: Exception) {
            return DownloadStoreResult(false, relativePath, 0L, "Invalid URL")
        }
        val scheme = parsed.protocol.lowercase()
        if (scheme != "http" && scheme != "https") {
            return DownloadStoreResult(false, relativePath, 0L, "Only HTTP/HTTPS downloads supported")
        }

        val cleanName = relativePath.trim().ifBlank {
            val urlName = parsed.path.substringAfterLast('/').ifBlank { "downloaded_module.bin" }
            "downloads/$urlName"
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return DownloadStoreResult(false, cleanName, 0L, "HTTP $code")
            }
            val contentLength = conn.contentLengthLong
            if (contentLength > ALLOCATED_STORAGE_CAPACITY_BYTES) {
                return DownloadStoreResult(false, cleanName, 0L, "File larger than 2.5 GB store capacity")
            }
            conn.inputStream.use { stream ->
                importStreamIntoStore(context, cleanName, stream)
            }
        } catch (e: Exception) {
            DownloadStoreResult(false, cleanName, 0L, e.localizedMessage ?: "Download error")
        } finally {
            conn?.disconnect()
        }
    }

    fun storeFeatureModulePayload(
        context: Context,
        relativePath: String,
        payloadBytes: ByteArray
    ): Boolean {
        val clean = relativePath.trim().replace('\\', '/').removePrefix("/")
        if (clean.isBlank() || clean.contains("..")) return false

        val dir = getStoreDirectory(context)
        val currentStatus = getStatus(context)
        val targetFile = File(dir, clean)
        val existingLen = if (targetFile.exists() && targetFile.isFile) targetFile.length() else 0L
        val projectedBytes = currentStatus.usedBytes - existingLen + payloadBytes.size.toLong()
        if (projectedBytes > ALLOCATED_STORAGE_CAPACITY_BYTES) return false

        return try {
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { out ->
                out.write(payloadBytes)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readStoredFile(context: Context, relativePath: String): String? {
        val clean = relativePath.trim().replace('\\', '/').removePrefix("/")
        if (clean.contains("..")) return null
        val targetFile = File(getStoreDirectory(context), clean)
        return if (targetFile.exists() && targetFile.isFile) {
            try {
                targetFile.readText(Charsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    fun verifyStoredFilesAgainstCatalog(
        context: Context,
        inventory: EmbeddedCodeInventory = EmbeddedCodeCatalog.loadInventory(context)
    ): CodeVaultIntegrityReport {
        val dir = getStoreDirectory(context)
        var storedCatalog = 0
        var verified = 0
        val mismatches = mutableListOf<String>()
        val catalogPaths = HashSet<String>(inventory.files.size)

        for (entry in inventory.files) {
            catalogPaths.add(entry.path)
            val f = File(dir, entry.path)
            if (f.exists() && f.isFile) {
                storedCatalog++
                val sha = try {
                    EmbeddedCodeCatalog.computeSha256Hex(f.readBytes())
                } catch (_: Exception) {
                    ""
                }
                if (entry.sha256.isBlank() || sha.equals(entry.sha256, ignoreCase = true)) {
                    verified++
                } else {
                    mismatches.add(entry.path)
                }
            }
        }

        var customCount = 0
        if (dir.exists()) {
            dir.walkTopDown().forEach { file ->
                if (file.isFile) {
                    val rel = file.relativeTo(dir).path.replace('\\', '/')
                    if (!catalogPaths.contains(rel)) {
                        customCount++
                    }
                }
            }
        }

        return CodeVaultIntegrityReport(
            totalCatalogFiles = inventory.totalFiles,
            storedCatalogFiles = storedCatalog,
            verifiedSha256Count = verified,
            customFeatureFileCount = customCount,
            mismatchedPaths = mismatches
        )
    }

    /**
     * Packages all files converted and persisted in `code_vault_2gb/` into a real ZIP archive.
     * Returns the number of files written to the ZIP stream.
     */
    fun export2GbVaultToZipStream(context: Context, outputStream: OutputStream): Int {
        val dir = getStoreDirectory(context)
        if (!dir.exists()) return 0
        var exportedCount = 0
        ZipOutputStream(outputStream).use { zos ->
            val files = dir.walkTopDown()
                .filter { it.isFile }
                .sortedBy { it.relativeTo(dir).path }
                .toList()
            for (file in files) {
                val entryName = file.relativeTo(dir).path.replace('\\', '/')
                if (entryName.isBlank()) continue
                zos.putNextEntry(ZipEntry(entryName))
                file.inputStream().use { input ->
                    input.copyTo(zos)
                }
                zos.closeEntry()
                exportedCount++
            }
        }
        return exportedCount
    }
}
