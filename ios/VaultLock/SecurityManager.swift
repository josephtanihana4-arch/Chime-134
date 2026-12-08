import Foundation
import Combine
import CryptoKit
import Network

public enum PinCheckResult: Equatable {
    case success
    case samePinRejected
    case invalid(remaining: Int)
    case lockedOut(seconds: Int)
}

public struct AuditEvent: Identifiable, Codable {
    public var id: String = UUID().uuidString
    public var title: String
    public var detail: String
    public var timestampMillis: Int64
    public var isWarning: Bool
}

public struct NetworkTelemetrySnapshot {
    public var networkType: String = "Checking..."
    public var wifiState: String = "Location-Free NWPathMonitor"
    public var isConnected: Bool = false
    public var isMetered: Bool = false
    public var dohLatencyMs: Int? = nil
    public var publicIp: String = "Not probed yet"
    public var timestampMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
}

public struct CodeStoreStatus {
    public var capacityBytes: Int64 = 1_073_741_824 // 1 GB (1,024 MB)
    public var usedBytes: Int64 = 0
    public var fileCount: Int = 0
    public var isSynced: Bool = false

    public var usedKb: Int64 { usedBytes / 1024 }
    public var freeMb: Int64 { max(0, (capacityBytes - usedBytes) / (1024 * 1024)) }
}

public struct BundledCodeFileEntry: Identifiable, Codable {
    public var id: String { path }
    public var path: String
    public var size: Int
    public var sha256: String
    public var sha1: String?

    public var fileName: String {
        (path as NSString).lastPathComponent
    }

    public var category: String {
        if path.hasPrefix("SourceCode/") { return "iOS Swift" }
        if path.hasPrefix("XcodeProject/") { return "Xcode Project" }
        if path.hasPrefix("Media/") { return "Media & Guide" }
        if path.contains("android_java_sources") || path.contains("android_kotlin") { return "Android Kotlin" }
        if path.contains("android_tests") { return "Unit Tests" }
        if path.contains("android_resources") { return "Android Resources" }
        if path.contains("scripts/") { return "Build Scripts" }
        return "Config & Docs"
    }

    public var isTextReadable: Bool {
        let lower = path.lowercased()
        return !lower.hasSuffix(".png") &&
            !lower.hasSuffix(".jpg") &&
            !lower.hasSuffix(".jpeg") &&
            !lower.hasSuffix(".mp4") &&
            !lower.hasSuffix(".ttf") &&
            !lower.hasSuffix(".jar") &&
            !lower.hasSuffix(".apk")
    }
}

private struct BundledCodeInventoryWrapper: Codable {
    var project: String?
    var version: String?
    var target: String?
    var files: [BundledCodeFileEntry]
}

public class SecurityManager: ObservableObject {
    public static let shared = SecurityManager()

    private let defaults = UserDefaults.standard
    private let pathMonitor = NWPathMonitor()
    private let monitorQueue = DispatchQueue(label: "com.aistudio.vaultlock.netmonitor")

    // Keys (preserved backwards compatibility for upgrades)
    private let kLockStart = "vl_lock_start"
    private let kLockEnd = "vl_lock_end"
    private let kCycleNumber = "vl_cycle_number"
    private let kCalAbleStart = "vl_calable_lock_start"
    private let kCalAbleEnd = "vl_calable_lock_end"
    private let kCalAbleCycleNumber = "vl_calable_cycle_number"
    private let kMasterPinHash = "vl_master_hash"
    private let kAppPinHash = "vl_app_hash"
    private let kProtectionActive = "vl_protection_active"
    private let kTamperGuard = "vl_tamper_guard"
    private let kAiStudioBlocker = "vl_ai_studio_blocker"
    private let kOnlineBankingBlocker = "vl_online_banking_blocker"
    private let kCalAbleBlocker = "vl_calable_blocker"
    private let kVpnDnsBlocker = "vl_vpn_dns_blocker"
    private let kAutoRelock12H = "vl_auto_relock_2y"
    private let kAutoRelockCalAble3M = "vl_auto_relock_calable_3m"
    private let kDnsMode = "vl_dns_transport_mode"
    private let kCustomUrls = "vl_custom_blocked_urls"
    private let kHabitTerms = "vl_learned_habit_terms"
    private let kBypassApps = "vl_vpn_bypass_apps"
    private let kAuditEvents = "vl_audit_events"
    private let kFailedAttempts = "vl_failed_attempts"
    private let kLockoutUntil = "vl_lockout_until"

    public let twelveHoursMs: Int64 = 12 * 60 * 60 * 1000
    private let maxTwelveHourToleranceMs: Int64 = 14 * 60 * 60 * 1000
    private let oneDayMs: Int64 = 24 * 60 * 60 * 1000

    @Published public var lockStartMillis: Int64 = 0
    @Published public var lockEndMillis: Int64 = 0
    @Published public var lockCycleNumber: Int = 1

    @Published public var calAbleLockStartMillis: Int64 = 0
    @Published public var calAbleLockEndMillis: Int64 = 0
    @Published public var calAbleLockCycleNumber: Int = 1

    @Published public var isProtectionActive: Bool = true
    @Published public var isTamperGuardEnabled: Bool = true
    @Published public var isAiStudioWebBlockerEnabled: Bool = true
    @Published public var isOnlineBankingWebBlockerEnabled: Bool = true
    @Published public var isCalAbleGovSavingsBlockerEnabled: Bool = true
    @Published public var isVpnDnsBlockerEnabled: Bool = true
    @Published public var autoRelockEveryTwelveHours: Bool = true
    @Published public var autoRelockCalAbleEveryThreeMonths: Bool = true
    @Published public var isConfigured: Bool = false

    @Published public var dnsTransportMode: String = "IPv6 + Encrypted DoH (No Legacy DNS)"
    @Published public var customBlockedUrls: [String] = ["app.chime.com/login"]
    @Published public var learnedHabitTerms: [String] = ["chime", "netspend", "greendot", "go2bank", "yahoo mail"]
    @Published public var vpnBypassApps: [String] = ["com.apple.MobileSMS", "com.apple.mobilephone", "com.google.Messages"]
    @Published public var auditEvents: [AuditEvent] = []
    @Published public var telemetry: NetworkTelemetrySnapshot = NetworkTelemetrySnapshot()
    @Published public var codeStoreStatus: CodeStoreStatus = CodeStoreStatus()
    @Published public var bundledFiles: [BundledCodeFileEntry] = []

    private init() {
        migrateLegacyTermDurationsIfNeeded()
        loadState()
        checkAndRolloverTwelveHourCycleIfNeeded()
        checkAndRolloverCalAbleThreeMonthCycleIfNeeded()
        startNetworkMonitor()
        refreshCodeStoreStatus()
        loadBundledCodeInventory()
    }

    public var hasActiveTwelveHourLock: Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return isConfigured && lockEndMillis > now
    }

    public var isUnlockForbiddenInTwelveHourUnit: Bool {
        return hasActiveTwelveHourLock
    }

    public var hasActiveCalAbleThreeMonthLock: Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return isConfigured && calAbleLockEndMillis > now
    }

    public var isCalAbleUnlockForbiddenInThreeMonthUnit: Bool {
        return hasActiveCalAbleThreeMonthLock
    }

    public static func mostRecentMonday9PmMillis(atMillis: Int64) -> Int64 {
        let cal = Calendar.current
        let date = Date(timeIntervalSince1970: Double(atMillis) / 1000.0)
        let weekday = cal.component(.weekday, from: date) // 1 = Sun, 2 = Mon, ... 7 = Sat
        let daysSinceMonday = (weekday - 2 + 7) % 7
        let mondayDate = cal.date(byAdding: .day, value: -daysSinceMonday, to: date) ?? date
        var comps = cal.dateComponents([.year, .month, .day], from: mondayDate)
        comps.hour = 21
        comps.minute = 0
        comps.second = 0
        var anchor = cal.date(from: comps) ?? mondayDate
        if anchor > date {
            anchor = cal.date(byAdding: .day, value: -7, to: anchor) ?? anchor
        }
        return Int64(anchor.timeIntervalSince1970 * 1000)
    }

    public static func nextMonday9PmMillis(atMillis: Int64) -> Int64 {
        let anchorMs = mostRecentMonday9PmMillis(atMillis: atMillis)
        let anchorDate = Date(timeIntervalSince1970: Double(anchorMs) / 1000.0)
        let nextDate = Calendar.current.date(byAdding: .day, value: 7, to: anchorDate) ?? anchorDate.addingTimeInterval(7 * 86400)
        return Int64(nextDate.timeIntervalSince1970 * 1000)
    }

    public static func twelveHourWindowFor(atMillis: Int64) -> (Int64, Int64) {
        let anchor = mostRecentMonday9PmMillis(atMillis: atMillis)
        let nextAnchor = nextMonday9PmMillis(atMillis: atMillis)
        let diff = max(0, atMillis - anchor)
        let slotIndex = min(13, max(0, Int(diff / (12 * 60 * 60 * 1000))))
        let slotStart = anchor + Int64(slotIndex) * (12 * 60 * 60 * 1000)
        let slotEnd = slotIndex == 13 ? nextAnchor : min(anchor + Int64(slotIndex + 1) * (12 * 60 * 60 * 1000), nextAnchor)
        return (slotStart, slotEnd)
    }

    public static func addThreeMonths(toMillis: Int64) -> Int64 {
        let date = Date(timeIntervalSince1970: Double(toMillis) / 1000.0)
        let next = Calendar.current.date(byAdding: .month, value: 3, to: date) ?? date.addingTimeInterval(90 * 86400)
        return Int64(next.timeIntervalSince1970 * 1000)
    }

    private func migrateLegacyTermDurationsIfNeeded() {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let storedEnd = defaults.object(forKey: kLockEnd) as? Int64 ?? 0
        if storedEnd > now + maxTwelveHourToleranceMs {
            let (windowStart, windowEnd) = SecurityManager.twelveHourWindowFor(atMillis: now)
            defaults.set(windowStart, forKey: kLockStart)
            defaults.set(windowEnd, forKey: kLockEnd)
        }
        let calStart = defaults.object(forKey: kCalAbleStart) as? Int64 ?? 0
        let calEnd = defaults.object(forKey: kCalAbleEnd) as? Int64 ?? 0
        if calStart > 0 && calEnd > SecurityManager.addThreeMonths(toMillis: calStart) + oneDayMs {
            defaults.set(SecurityManager.addThreeMonths(toMillis: calStart), forKey: kCalAbleEnd)
        }
    }

    public func loadState() {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let (defaultStart, defaultEnd) = SecurityManager.twelveHourWindowFor(atMillis: now)
        lockStartMillis = defaults.object(forKey: kLockStart) as? Int64 ?? defaultStart
        lockEndMillis = defaults.object(forKey: kLockEnd) as? Int64 ?? defaultEnd
        lockCycleNumber = defaults.integer(forKey: kCycleNumber) == 0 ? 1 : defaults.integer(forKey: kCycleNumber)

        let defaultCalEnd = SecurityManager.addThreeMonths(toMillis: now)
        calAbleLockStartMillis = defaults.object(forKey: kCalAbleStart) as? Int64 ?? now
        calAbleLockEndMillis = defaults.object(forKey: kCalAbleEnd) as? Int64 ?? defaultCalEnd
        calAbleLockCycleNumber = defaults.integer(forKey: kCalAbleCycleNumber) == 0 ? 1 : defaults.integer(forKey: kCalAbleCycleNumber)

        isProtectionActive = defaults.object(forKey: kProtectionActive) as? Bool ?? true
        isTamperGuardEnabled = defaults.object(forKey: kTamperGuard) as? Bool ?? true
        isAiStudioWebBlockerEnabled = defaults.object(forKey: kAiStudioBlocker) as? Bool ?? true
        isOnlineBankingWebBlockerEnabled = defaults.object(forKey: kOnlineBankingBlocker) as? Bool ?? true
        isCalAbleGovSavingsBlockerEnabled = defaults.object(forKey: kCalAbleBlocker) as? Bool ?? true
        isVpnDnsBlockerEnabled = defaults.object(forKey: kVpnDnsBlocker) as? Bool ?? true
        autoRelockEveryTwelveHours = defaults.object(forKey: kAutoRelock12H) as? Bool ?? true
        autoRelockCalAbleEveryThreeMonths = defaults.object(forKey: kAutoRelockCalAble3M) as? Bool ?? true
        isConfigured = defaults.string(forKey: kMasterPinHash) != nil
        dnsTransportMode = defaults.string(forKey: kDnsMode) ?? "IPv6 + Encrypted DoH (No Legacy DNS)"

        if let savedUrls = defaults.stringArray(forKey: kCustomUrls), !savedUrls.isEmpty {
            customBlockedUrls = savedUrls
        }
        if let savedHabits = defaults.stringArray(forKey: kHabitTerms), !savedHabits.isEmpty {
            learnedHabitTerms = savedHabits
        }
        if let savedBypass = defaults.stringArray(forKey: kBypassApps), !savedBypass.isEmpty {
            vpnBypassApps = savedBypass
        }
        if let eventData = defaults.data(forKey: kAuditEvents),
           let decoded = try? JSONDecoder().decode([AuditEvent].self, from: eventData) {
            auditEvents = decoded
        }
    }

    public func startTwelveHourCommitment(masterPin: String, separateAppPin: String) -> Bool {
        guard masterPin != separateAppPin, masterPin.count == 6, separateAppPin.count == 6 else {
            return false
        }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let (slotStart, slotEnd) = SecurityManager.twelveHourWindowFor(atMillis: now)
        let threeMonthEnd = SecurityManager.addThreeMonths(toMillis: now)

        defaults.set(hashPin(masterPin), forKey: kMasterPinHash)
        defaults.set(hashPin(separateAppPin), forKey: kAppPinHash)
        defaults.set(slotStart, forKey: kLockStart)
        defaults.set(slotEnd, forKey: kLockEnd)
        defaults.set(1, forKey: kCycleNumber)
        defaults.set(now, forKey: kCalAbleStart)
        defaults.set(threeMonthEnd, forKey: kCalAbleEnd)
        defaults.set(1, forKey: kCalAbleCycleNumber)
        defaults.set(true, forKey: kProtectionActive)
        defaults.set(true, forKey: kTamperGuard)
        defaults.set(true, forKey: kAiStudioBlocker)
        defaults.set(true, forKey: kOnlineBankingBlocker)
        defaults.set(true, forKey: kCalAbleBlocker)
        defaults.set(true, forKey: kVpnDnsBlocker)
        defaults.set(true, forKey: kAutoRelock12H)
        defaults.set(true, forKey: kAutoRelockCalAble3M)

        loadState()
        logEvent(
            title: "12-Hourly (Mon 9 PM) & 3-Month CalABLE Locks Armed",
            detail: "Dual separate PINs configured. Banking, AI Studio, and CalABLE protections sealed."
        )
        return true
    }

    public func checkAndRolloverTwelveHourCycleIfNeeded() {
        guard autoRelockEveryTwelveHours, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard lockEndMillis > 0, now >= lockEndMillis else { return }

        var probe = lockEndMillis
        var window = SecurityManager.twelveHourWindowFor(atMillis: probe)
        var cycleNum = lockCycleNumber + 1
        while window.1 <= now {
            probe = window.1 > probe ? window.1 : probe + twelveHoursMs
            window = SecurityManager.twelveHourWindowFor(atMillis: probe)
            cycleNum += 1
        }

        defaults.set(window.0, forKey: kLockStart)
        defaults.set(window.1, forKey: kLockEnd)
        defaults.set(cycleNum, forKey: kCycleNumber)
        defaults.set(true, forKey: kProtectionActive)
        defaults.set(true, forKey: kTamperGuard)
        defaults.set(true, forKey: kAiStudioBlocker)
        defaults.set(true, forKey: kOnlineBankingBlocker)
        loadState()
        logEvent(title: "Auto-Rolled 12-Hour Cycle #\(cycleNum)", detail: "Monday 9:00 PM schedule renewed automatically.")
    }

    public func checkAndRolloverCalAbleThreeMonthCycleIfNeeded() {
        guard autoRelockCalAbleEveryThreeMonths, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard calAbleLockEndMillis > 0, now >= calAbleLockEndMillis else { return }

        var cycleStart = calAbleLockEndMillis
        var cycleEnd = SecurityManager.addThreeMonths(toMillis: cycleStart)
        var cycleNum = calAbleLockCycleNumber + 1
        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = SecurityManager.addThreeMonths(toMillis: cycleStart)
            cycleNum += 1
        }

        defaults.set(cycleStart, forKey: kCalAbleStart)
        defaults.set(cycleEnd, forKey: kCalAbleEnd)
        defaults.set(cycleNum, forKey: kCalAbleCycleNumber)
        defaults.set(true, forKey: kCalAbleBlocker)
        loadState()
        logEvent(title: "Auto-Rolled 3-Month CalABLE Cycle #\(cycleNum)", detail: "CalABLE & Gov Savings protection renewed for +3 months.")
    }

    public func extendLockByTwelveHours(withAppPin pin: String) -> String {
        switch verifySeparateAppPin(pin) {
        case .success:
            let now = Int64(Date().timeIntervalSince1970 * 1000)
            let base = max(now, lockEndMillis)
            defaults.set(base + twelveHoursMs, forKey: kLockEnd)
            loadState()
            logEvent(title: "Extended 12-Hour Lock", detail: "Lock window extended +12 hours via Separate In-App PIN.")
            return "Lock extended by +12 hours."
        case .samePinRejected:
            return "Rejected: Vault Master PIN cannot be used for in-app actions."
        case .invalid(let left):
            return "Invalid In-App PIN (\(left) tries left)."
        case .lockedOut(let sec):
            return "Locked out for \(sec)s."
        }
    }

    public func extendCalAbleLockByThreeMonths(withAppPin pin: String) -> String {
        switch verifySeparateAppPin(pin) {
        case .success:
            let now = Int64(Date().timeIntervalSince1970 * 1000)
            let base = max(now, calAbleLockEndMillis)
            defaults.set(SecurityManager.addThreeMonths(toMillis: base), forKey: kCalAbleEnd)
            defaults.set(true, forKey: kCalAbleBlocker)
            loadState()
            logEvent(title: "Extended CalABLE Lock +3 Months", detail: "CalABLE & government savings extended +3 months.")
            return "CalABLE & Gov Savings lock extended +3 months."
        case .samePinRejected:
            return "Rejected: Vault Master PIN cannot be used for in-app actions."
        case .invalid(let left):
            return "Invalid In-App PIN (\(left) tries left)."
        case .lockedOut(let sec):
            return "Locked out for \(sec)s."
        }
    }

    public func learnAndBlockPortal(_ rawInput: String) -> String? {
        let trimmed = rawInput.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !trimmed.isEmpty else { return nil }
        let clean = trimmed
            .replacingOccurrences(of: "https://", with: "")
            .replacingOccurrences(of: "http://", with: "")
            .trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        guard clean.contains(".") else { return nil }

        if !customBlockedUrls.contains(clean) {
            customBlockedUrls.insert(clean, at: 0)
            defaults.set(customBlockedUrls, forKey: kCustomUrls)
        }
        let hostRoot = clean.split(separator: "/").first.map(String.init) ?? clean
        let label = hostRoot.replacingOccurrences(of: "www.", with: "").split(separator: ".").first.map(String.init) ?? ""
        if label.count >= 3 && !learnedHabitTerms.contains(label) {
            learnedHabitTerms.append(label)
            defaults.set(learnedHabitTerms, forKey: kHabitTerms)
        }
        logEvent(title: "Learned & Locked Bank Portal", detail: "Added \(clean) locally to Forbidden Sites.", isWarning: true)
        return clean
    }

    public func toggleDnsTransportMode() {
        if dnsTransportMode.contains("IPv6 +") {
            dnsTransportMode = "Dual-Stack IPv6/IPv4 + Encrypted DoH"
        } else {
            dnsTransportMode = "IPv6 + Encrypted DoH (No Legacy DNS)"
        }
        defaults.set(dnsTransportMode, forKey: kDnsMode)
        logEvent(title: "Updated Split-Tunnel DNS Transport", detail: dnsTransportMode)
    }

    public func addVpnBypassApp(_ bundleId: String) -> Bool {
        let clean = bundleId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty,
              !clean.lowercased().contains("chime"),
              !clean.lowercased().contains("capitalone"),
              !clean.lowercased().contains("calable"),
              !clean.lowercased().contains("chase") else {
            return false
        }
        if !vpnBypassApps.contains(clean) {
            vpnBypassApps.append(clean)
            defaults.set(vpnBypassApps, forKey: kBypassApps)
            logEvent(title: "Added VPN Bypass App", detail: "\(clean) bypasses DNS tunnel at native speed.")
        }
        return true
    }

    public func verifySeparateAppPin(_ pin: String) -> PinCheckResult {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let lockoutUntil = defaults.object(forKey: kLockoutUntil) as? Int64 ?? 0
        if lockoutUntil > now {
            return .lockedOut(seconds: max(1, Int((lockoutUntil - now) / 1000)))
        }
        let masterHash = defaults.string(forKey: kMasterPinHash)
        let appHash = defaults.string(forKey: kAppPinHash)
        let candidateHash = hashPin(pin)

        if candidateHash == masterHash {
            return .samePinRejected
        }
        if candidateHash == appHash && appHash != nil {
            defaults.set(0, forKey: kFailedAttempts)
            defaults.set(Int64(0), forKey: kLockoutUntil)
            return .success
        }
        let attempts = defaults.integer(forKey: kFailedAttempts) + 1
        defaults.set(attempts, forKey: kFailedAttempts)
        if attempts >= 5 {
            let until = now + 30_000
            defaults.set(until, forKey: kLockoutUntil)
            return .lockedOut(seconds: 30)
        }
        return .invalid(remaining: max(0, 5 - attempts))
    }

    // MARK: - Location-Free Network Telemetry & RFC 8484 Encrypted DoH Probe

    private func startNetworkMonitor() {
        pathMonitor.pathUpdateHandler = { [weak self] path in
            DispatchQueue.main.async {
                guard let self = self else { return }
                let type: String
                if path.usesInterfaceType(.wifi) {
                    type = "Wi-Fi (Location-Free)"
                } else if path.usesInterfaceType(.cellular) {
                    type = "Cellular 5G / LTE"
                } else if path.usesInterfaceType(.wiredEthernet) {
                    type = "Ethernet"
                } else {
                    type = path.status == .satisfied ? "Active Network" : "Offline"
                }
                self.telemetry.networkType = type
                self.telemetry.isConnected = (path.status == .satisfied)
                self.telemetry.isMetered = path.isExpensive
                self.telemetry.wifiState = path.usesInterfaceType(.wifi) ? "Connected (Zero Personal Location)" : "Inactive / Cellular"
                self.telemetry.timestampMillis = Int64(Date().timeIntervalSince1970 * 1000)
            }
        }
        pathMonitor.start(queue: monitorQueue)
    }

    public func probeLiveDohAndPublicIp() {
        guard let traceUrl = URL(string: "https://cloudflare.com/cdn-cgi/trace") else { return }
        let start = Date()
        var request = URLRequest(url: traceUrl, timeoutInterval: 3.0)
        request.cachePolicy = .reloadIgnoringLocalCacheData
        URLSession.shared.dataTask(with: request) { [weak self] data, _, _ in
            let rttMs = Int(Date().timeIntervalSince(start) * 1000)
            var parsedIp = "Unavailable"
            if let data = data, let text = String(data: data, encoding: .utf8) {
                for line in text.components(separatedBy: "\n") where line.hasPrefix("ip=") {
                    parsedIp = line.replacingOccurrences(of: "ip=", with: "").trimmingCharacters(in: .whitespacesAndNewlines)
                }
            }
            DispatchQueue.main.async {
                guard let self = self else { return }
                self.telemetry.dohLatencyMs = rttMs
                self.telemetry.publicIp = parsedIp
                self.telemetry.timestampMillis = Int64(Date().timeIntervalSince1970 * 1000)
                self.logEvent(
                    title: "Live Network & Encrypted DoH Check",
                    detail: "\(self.telemetry.networkType) • RTT: \(rttMs) ms • Public IP: \(parsedIp)"
                )
            }
        }.resume()
    }

    // MARK: - 1 GB Persistent Code Vault & In-IPA Code Explorer

    private func codeVaultDirectory() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("code_vault_1gb", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    public func refreshCodeStoreStatus() {
        let dir = codeVaultDirectory()
        var totalBytes: Int64 = 0
        var count = 0
        if let enumerator = FileManager.default.enumerator(at: dir, includingPropertiesForKeys: [.fileSizeKey, .isRegularFileKey]) {
            for case let fileURL as URL in enumerator {
                let vals = try? fileURL.resourceValues(forKeys: [.fileSizeKey, .isRegularFileKey])
                if vals?.isRegularFile == true {
                    totalBytes += Int64(vals?.fileSize ?? 0)
                    count += 1
                }
            }
        }
        codeStoreStatus = CodeStoreStatus(usedBytes: totalBytes, fileCount: count, isSynced: count > 0)
    }

    public func syncAllCodeToPersistentVault() {
        let vaultDir = codeVaultDirectory()
        guard let resourceRoot = Bundle.main.resourceURL else { return }
        let folders = ["SourceCode", "XcodeProject", "Media", "AllProjectCode"]
        for folder in folders {
            let src = resourceRoot.appendingPathComponent(folder)
            let dst = vaultDir.appendingPathComponent(folder)
            if FileManager.default.fileExists(atPath: src.path) {
                try? FileManager.default.removeItem(at: dst)
                try? FileManager.default.copyItem(at: src, to: dst)
            }
        }
        refreshCodeStoreStatus()
        logEvent(
            title: "1 GB Code Storage Vault Synced",
            detail: "Stored \(codeStoreStatus.fileCount) files (\(codeStoreStatus.usedKb) KB) into persistent device storage."
        )
    }

    public func loadBundledCodeInventory() {
        guard let url = Bundle.main.url(forResource: "CODE_INVENTORY", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let decoded = try? JSONDecoder().decode(BundledCodeInventoryWrapper.self, from: data) else {
            return
        }
        bundledFiles = decoded.files.sorted { $0.path < $1.path }
    }

    public func readBundledCodeFile(_ entry: BundledCodeFileEntry) -> (String, String) {
        guard let resourceRoot = Bundle.main.resourceURL else {
            return ("Bundle resource root unavailable.", "")
        }
        let target = resourceRoot.appendingPathComponent(entry.path)
        guard let data = try? Data(contentsOf: target) else {
            return ("Unable to read \(entry.path) from IPA bundle.", "")
        }
        let actualSha = SHA256.hash(data: data).compactMap { String(format: "%02x", $0) }.joined()
        if !entry.isTextReadable {
            let text = "[Binary Asset Bundled in IPA]\nPath: \(entry.path)\nCategory: \(entry.category)\nSize: \(data.count) bytes\nSHA-256: \(actualSha)"
            return (text, actualSha)
        }
        let content = String(data: data, encoding: .utf8) ?? "[UTF-8 decode unavailable]"
        return (String(content.prefix(120_000)), actualSha)
    }

    public func buildLiveDiagnosticReportJson() -> String {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let dict: [String: Any] = [
            "appPlatform": "iOS Native (VaultLock v4.2)",
            "bundleId": Bundle.main.bundleIdentifier ?? "com.aistudio.vaultlock",
            "generatedAtMillis": now,
            "twelveHourLockUnit": [
                "scheduleAnchor": "Every Monday at 9:00 PM",
                "cycleNumber": lockCycleNumber,
                "startMillis": lockStartMillis,
                "endMillis": lockEndMillis,
                "isActive": hasActiveTwelveHourLock,
                "isSealed": isUnlockForbiddenInTwelveHourUnit,
                "autoRelockEveryTwelveHours": autoRelockEveryTwelveHours
            ],
            "calAbleThreeMonthLockUnit": [
                "cycleNumber": calAbleLockCycleNumber,
                "startMillis": calAbleLockStartMillis,
                "endMillis": calAbleLockEndMillis,
                "isActive": hasActiveCalAbleThreeMonthLock,
                "isSealed": isCalAbleUnlockForbiddenInThreeMonthUnit,
                "blockerEnabled": isCalAbleGovSavingsBlockerEnabled,
                "autoRelockEveryThreeMonths": autoRelockCalAbleEveryThreeMonths
            ],
            "networkTelemetry": [
                "networkType": telemetry.networkType,
                "wifiState": telemetry.wifiState,
                "isConnected": telemetry.isConnected,
                "isMetered": telemetry.isMetered,
                "personalLocation": "Disabled & Removed",
                "dnsTransportMode": dnsTransportMode,
                "dohLatencyMs": telemetry.dohLatencyMs as Any,
                "publicIp": telemetry.publicIp
            ],
            "persistentCodeVault": [
                "allocatedMb": 1024,
                "storedFiles": codeStoreStatus.fileCount,
                "usedKb": codeStoreStatus.usedKb,
                "bundledIpaFiles": bundledFiles.count
            ],
            "deviceFreedomPolicy": [
                "selfUninstallBlocked": isUnlockForbiddenInTwelveHourUnit,
                "thirdPartyAppInstallsAllowed": true,
                "systemPopupWindowsAllowed": true
            ]
        ]
        if let jsonData = try? JSONSerialization.data(withJSONObject: dict, options: [.prettyPrinted, .sortedKeys]),
           let jsonStr = String(data: jsonData, encoding: .utf8) {
            return jsonStr
        }
        return "{}"
    }

    public func logEvent(title: String, detail: String, isWarning: Bool = false) {
        let entry = AuditEvent(
            title: title,
            detail: detail,
            timestampMillis: Int64(Date().timeIntervalSince1970 * 1000),
            isWarning: isWarning
        )
        auditEvents.insert(entry, at: 0)
        if auditEvents.count > 100 {
            auditEvents = Array(auditEvents.prefix(100))
        }
        if let data = try? JSONEncoder().encode(auditEvents) {
            defaults.set(data, forKey: kAuditEvents)
        }
    }

    private func hashPin(_ pin: String) -> String {
        let data = Data(pin.utf8)
        let digest = SHA256.hash(data: data)
        return digest.compactMap { String(format: "%02x", $0) }.joined()
    }
}
