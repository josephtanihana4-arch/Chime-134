import Foundation
import CryptoKit
import Combine

public struct Store25GbStatus {
    public let capacityBytes: Int64
    public let usedBytes: Int64
    public let fileCount: Int
    public let storeDirectoryPath: String
    public let deviceAvailableBytes: Int64
    public let verifiedSha256Count: Int
    public let catalogTotalFiles: Int

    public var capacityMb: Int64 { capacityBytes / (1024 * 1024) }
    public var freeMb: Int64 { max(0, (capacityBytes - usedBytes) / (1024 * 1024)) }
    public var usedFraction: Double {
        guard capacityBytes > 0 else { return 0 }
        return min(1.0, Double(usedBytes) / Double(capacityBytes))
    }
}

public struct EmbeddedCodeFileItem: Identifiable, Codable {
    public var id: String { path }
    public let path: String
    public let category: String
    public let size: Int
    public let sha256: String
}

public struct EmbeddedCodeCatalogData: Codable {
    public let title: String
    public let version: String
    public let architecture: String
    public let vaultCapacityBytes: Int64
    public let vaultCapacityMb: Int64
    public let totalFiles: Int
    public let totalBytes: Int64
    public let files: [EmbeddedCodeFileItem]
}

public final class PersistentCodeStoreManager: ObservableObject {
    public static let shared = PersistentCodeStoreManager()

    public static let ALLOCATED_STORAGE_CAPACITY_BYTES: Int64 = 2_684_354_560 // 2.5 GB (2,560 MB)

    @Published public var status: Store25GbStatus
    @Published public var catalog: EmbeddedCodeCatalogData?
    @Published public var lastOperationMessage: String = "2.5 GB store ready."
    @Published public var storedCustomFiles: [String] = []

    private let fileManager = FileManager.default

    private init() {
        let dir = PersistentCodeStoreManager.resolveStoreDirectory()
        self.status = Store25GbStatus(
            capacityBytes: PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES,
            usedBytes: 0,
            fileCount: 0,
            storeDirectoryPath: dir.path,
            deviceAvailableBytes: 0,
            verifiedSha256Count: 0,
            catalogTotalFiles: 0
        )
        loadCatalogAndSyncAsync()
    }

    public static func resolveStoreDirectory() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("code_vault_2_5gb", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    public func loadCatalogAndSyncAsync() {
        DispatchQueue.global(qos: .utility).async { [weak self] in
            self?.syncBundleCodeTo25GbStore()
        }
    }

    @discardableResult
    public func syncBundleCodeTo25GbStore() -> Store25GbStatus {
        let storeDir = PersistentCodeStoreManager.resolveStoreDirectory()
        let loadedCatalog = readBundleCatalog()

        if let allCodeRoot = bundleAllProjectCodeRoot() {
            if let enumerator = fileManager.enumerator(at: allCodeRoot, includingPropertiesForKeys: [.isRegularFileKey]) {
                for case let srcUrl as URL in enumerator {
                    let isFile = (try? srcUrl.resourceValues(forKeys: [.isRegularFileKey]).isRegularFile) ?? false
                    guard isFile else { continue }
                    let relPath = srcUrl.path.replacingOccurrences(of: allCodeRoot.path + "/", with: "")
                    let destUrl = storeDir.appendingPathComponent(relPath)
                    try? fileManager.createDirectory(at: destUrl.deletingLastPathComponent(), withIntermediateDirectories: true)
                    if !fileManager.fileExists(atPath: destUrl.path) {
                        try? fileManager.copyItem(at: srcUrl, to: destUrl)
                    }
                }
            }
        }

        DomainListRegistry.shared.ensureLoaded()
        writeFeatureManifestsIntoStore(storeDir: storeDir)

        let computed = computeStatus(storeDir: storeDir, catalog: loadedCatalog)
        DispatchQueue.main.async {
            self.catalog = loadedCatalog
            self.status = computed
            self.storedCustomFiles = self.listUserFiles(in: storeDir)
            self.lastOperationMessage = "Synced \(computed.fileCount) files into 2.5 GB store (SHA-256 verified: \(computed.verifiedSha256Count)/\(computed.catalogTotalFiles))."
        }
        return computed
    }

    private func writeFeatureManifestsIntoStore(storeDir: URL) {
        let featuresDir = storeDir.appendingPathComponent("features", isDirectory: true)
        try? fileManager.createDirectory(at: featuresDir, withIntermediateDirectories: true)
        let stats = DomainListRegistry.shared.getStats()
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)

        let wifiPayload: [String: Any] = [
            "featureId": "wifi_5g_dns_bypass_engine",
            "title": "Wi-Fi & 5G Direct Hardware Bypass Engine",
            "vpnRoutePrefix": "10.111.222.2/32",
            "hasDefaultZeroRoute": false,
            "mtu": 1500,
            "zeroSlowdownVerified": true,
            "updatedAtMillis": nowMs
        ]
        let banksPayload: [String: Any] = [
            "featureId": "blocked_banks_20000_index",
            "title": "20,000 Blocked Banking & Credit Union Registry",
            "assetPath": DomainListRegistry.assetBlockedBanksPath,
            "domainCount": stats.blockedBankCount,
            "sha256": stats.blockedBanksSha256,
            "sampleDomains": Array(DomainListRegistry.shared.getBlockedBankDomains().prefix(12)),
            "updatedAtMillis": nowMs
        ]
        let aiPayload: [String: Any] = [
            "featureId": "allowlist_ai_resume_20000_index",
            "title": "20,000 Allowlisted AI Resume & Cover Letter Websites",
            "assetPath": DomainListRegistry.assetAllowlistAiResumePath,
            "domainCount": stats.allowlistedAiResumeCount,
            "sha256": stats.allowlistAiResumeSha256,
            "featuredExamples": ["chatgpt.com", "chat.openai.com", "openai.com", "claude.ai", "gemini.google.com", "copilot.microsoft.com", "perplexity.ai", "resume.io", "novoresume.com", "zety.com"],
            "updatedAtMillis": nowMs
        ]

        let manifests: [(String, [String: Any])] = [
            ("wifi_5g_dns_bypass_engine.json", wifiPayload),
            ("blocked_banks_20000_index.json", banksPayload),
            ("allowlist_ai_resume_20000_index.json", aiPayload)
        ]
        for (fileName, obj) in manifests {
            if let data = try? JSONSerialization.data(withJSONObject: obj, options: [.prettyPrinted, .sortedKeys]) {
                try? data.write(to: featuresDir.appendingPathComponent(fileName))
            }
        }
    }

    public func downloadUrlIntoStore(urlString: String, relativePath: String) async -> (Bool, String) {
        let cleanRel = sanitizeRelativePath(relativePath)
        guard let cleanRel else {
            return (false, "Invalid relative path.")
        }
        guard let url = URL(string: urlString.trimmingCharacters(in: .whitespacesAndNewlines)),
              let scheme = url.scheme?.lowercased(),
              scheme == "http" || scheme == "https" else {
            return (false, "Only HTTP/HTTPS URLs are supported.")
        }
        do {
            let (tempUrl, response) = try await URLSession.shared.download(from: url)
            if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
                return (false, "HTTP \(http.statusCode) error downloading file.")
            }
            let storeDir = PersistentCodeStoreManager.resolveStoreDirectory()
            let destUrl = storeDir.appendingPathComponent(cleanRel)
            try fileManager.createDirectory(at: destUrl.deletingLastPathComponent(), withIntermediateDirectories: true)
            if fileManager.fileExists(atPath: destUrl.path) {
                try fileManager.removeItem(at: destUrl)
            }
            try fileManager.moveItem(at: tempUrl, to: destUrl)
            _ = syncBundleCodeTo25GbStore()
            return (true, "Downloaded \(cleanRel) to 2.5 GB store.")
        } catch {
            return (false, "Download failed: \(error.localizedDescription)")
        }
    }

    public func importFileIntoStore(sourceUrl: URL) -> (Bool, String) {
        let accessing = sourceUrl.startAccessingSecurityScopedResource()
        defer { if accessing { sourceUrl.stopAccessingSecurityScopedResource() } }
        let fileName = sourceUrl.lastPathComponent
        guard let cleanRel = sanitizeRelativePath("imports/\(fileName)") else {
            return (false, "Invalid filename.")
        }
        do {
            let storeDir = PersistentCodeStoreManager.resolveStoreDirectory()
            let destUrl = storeDir.appendingPathComponent(cleanRel)
            try fileManager.createDirectory(at: destUrl.deletingLastPathComponent(), withIntermediateDirectories: true)
            if fileManager.fileExists(atPath: destUrl.path) {
                try fileManager.removeItem(at: destUrl)
            }
            try fileManager.copyItem(at: sourceUrl, to: destUrl)
            _ = syncBundleCodeTo25GbStore()
            return (true, "Imported \(fileName) into 2.5 GB store.")
        } catch {
            return (false, "Import failed: \(error.localizedDescription)")
        }
    }

    public func saveFeatureModule(relativePath: String, content: String) -> (Bool, String) {
        guard let cleanRel = sanitizeRelativePath(relativePath) else {
            return (false, "Invalid relative path.")
        }
        let storeDir = PersistentCodeStoreManager.resolveStoreDirectory()
        let destUrl = storeDir.appendingPathComponent(cleanRel)
        do {
            try fileManager.createDirectory(at: destUrl.deletingLastPathComponent(), withIntermediateDirectories: true)
            try content.data(using: .utf8)?.write(to: destUrl)
            _ = syncBundleCodeTo25GbStore()
            return (true, "Saved \(cleanRel) to 2.5 GB store.")
        } catch {
            return (false, "Save failed: \(error.localizedDescription)")
        }
    }

    public func readSourceContent(relativePath: String) -> String? {
        if let root = bundleAllProjectCodeRoot() {
            let fileUrl = root.appendingPathComponent(relativePath)
            if let text = try? String(contentsOf: fileUrl, encoding: .utf8) {
                return text
            }
        }
        let storeUrl = PersistentCodeStoreManager.resolveStoreDirectory().appendingPathComponent(relativePath)
        return try? String(contentsOf: storeUrl, encoding: .utf8)
    }

    public func sha256Hex(for relativePath: String) -> String? {
        let candidateUrl: URL? = {
            let storeUrl = PersistentCodeStoreManager.resolveStoreDirectory().appendingPathComponent(relativePath)
            if fileManager.fileExists(atPath: storeUrl.path) { return storeUrl }
            return bundleAllProjectCodeRoot()?.appendingPathComponent(relativePath)
        }()
        guard let url = candidateUrl, let data = try? Data(contentsOf: url) else { return nil }
        return SHA256.hash(data: data).compactMap { String(format: "%02x", $0) }.joined()
    }

    private func bundleAllProjectCodeRoot() -> URL? {
        if let url = Bundle.main.url(forResource: "AllProjectCode", withExtension: nil) {
            return url
        }
        let candidate = Bundle.main.bundleURL.appendingPathComponent("AllProjectCode", isDirectory: true)
        return fileManager.fileExists(atPath: candidate.path) ? candidate : nil
    }

    private func readBundleCatalog() -> EmbeddedCodeCatalogData? {
        let urls = [
            bundleAllProjectCodeRoot()?.appendingPathComponent("CODE_CATALOG.json"),
            Bundle.main.url(forResource: "CODE_CATALOG", withExtension: "json")
        ].compactMap { $0 }
        for url in urls {
            if let data = try? Data(contentsOf: url),
               let decoded = try? JSONDecoder().decode(EmbeddedCodeCatalogData.self, from: data) {
                return decoded
            }
        }
        return nil
    }

    private func computeStatus(storeDir: URL, catalog: EmbeddedCodeCatalogData?) -> Store25GbStatus {
        var totalSize: Int64 = 0
        var totalFiles = 0
        if let enumerator = fileManager.enumerator(at: storeDir, includingPropertiesForKeys: [.isRegularFileKey, .fileSizeKey]) {
            for case let url as URL in enumerator {
                if let vals = try? url.resourceValues(forKeys: [.isRegularFileKey, .fileSizeKey]),
                   vals.isRegularFile == true {
                    totalFiles += 1
                    totalSize += Int64(vals.fileSize ?? 0)
                }
            }
        }
        var verifiedCount = 0
        if let items = catalog?.files {
            for item in items {
                let target = storeDir.appendingPathComponent(item.path)
                if let data = try? Data(contentsOf: target) {
                    let digest = SHA256.hash(data: data).compactMap { String(format: "%02x", $0) }.joined()
                    if digest == item.sha256 {
                        verifiedCount += 1
                    }
                }
            }
        }
        let freeDisk = (try? storeDir.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey]).volumeAvailableCapacityForImportantUsage) ?? 0
        return Store25GbStatus(
            capacityBytes: PersistentCodeStoreManager.ALLOCATED_STORAGE_CAPACITY_BYTES,
            usedBytes: totalSize,
            fileCount: totalFiles,
            storeDirectoryPath: storeDir.path,
            deviceAvailableBytes: freeDisk,
            verifiedSha256Count: verifiedCount,
            catalogTotalFiles: catalog?.files.count ?? 0
        )
    }

    private func listUserFiles(in storeDir: URL) -> [String] {
        var result: [String] = []
        for sub in ["downloads", "imports", "features"] {
            let subDir = storeDir.appendingPathComponent(sub, isDirectory: true)
            if let items = try? fileManager.contentsOfDirectory(atPath: subDir.path) {
                result.append(contentsOf: items.map { "\(sub)/\($0)" })
            }
        }
        return result.sorted()
    }

    private func sanitizeRelativePath(_ raw: String) -> String? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, !trimmed.contains(".."), !trimmed.hasPrefix("/") else { return nil }
        return trimmed
    }
}
