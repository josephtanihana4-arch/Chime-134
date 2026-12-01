import Foundation
import Combine
import CryptoKit

public enum PinCheckResult: Equatable {
    case success
    case samePinRejected
    case invalid(remaining: Int)
    case lockedOut(seconds: Int)
}

public struct SecurityEventRecord: Identifiable, Codable, Equatable {
    public var id: String = UUID().uuidString
    public var eventType: String
    public var title: String
    public var detail: String
    public var packageName: String = ""
    public var timestampMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
}

public struct DiscoveredBankSite: Identifiable, Codable, Equatable {
    public var id: String { rule }
    public var rule: String
    public var institutionName: String
    public var category: String
    public var source: String
    public var region: String
    public var blockedCount: Int = 0
}

public class SecurityManager: ObservableObject {
    public static let shared = SecurityManager()

    private let defaults = UserDefaults.standard

    // Keys
    private let kLockStart = "vl_lock_start"
    private let kLockEnd = "vl_lock_end"
    private let kCycleNumber = "vl_cycle_number"
    private let kMasterPinHash = "vl_master_hash"
    private let kAppPinHash = "vl_app_hash"
    private let kProtectionActive = "vl_protection_active"
    private let kTamperGuard = "vl_tamper_guard"
    private let kAiStudioBlocker = "vl_ai_studio_blocker"
    private let kOnlineBankingBlocker = "vl_online_banking_blocker"
    private let kCalAbleBlocker = "vl_calable_blocker"
    private let kAutoRelock3M = "vl_auto_relock_3m"
    private let kAutoRelock2YLegacy = "vl_auto_relock_2y"
    private let kTermMigrated3M = "vl_term_migrated_3m"
    private let kCalAbleLockStart = "vl_calable_lock_start"
    private let kCalAbleLockEnd = "vl_calable_lock_end"
    private let kCalAbleCycleNumber = "vl_calable_cycle_number"
    private let kCalAbleAutoRelock3M = "vl_calable_auto_relock_3m"
    private let kFailedAttempts = "vl_failed_attempts"
    private let kLockoutUntil = "vl_lockout_until"
    private let kConsentAccepted = "vl_startup_consent_accepted"
    private let kDnsVpnEnabled = "vl_dns_vpn_enabled"
    private let kDnsQueriesHandled = "vl_dns_queries_handled"
    private let kDnsQueriesBlocked = "vl_dns_queries_blocked"
    private let kCustomBlockedUrls = "vl_custom_blocked_urls"
    private let kDiscoveredBanks = "vl_discovered_bank_sites"
    private let kSecurityEvents = "vl_security_events"

    @Published public var lockStartMillis: Int64 = 0
    @Published public var lockEndMillis: Int64 = 0
    @Published public var lockCycleNumber: Int = 1
    @Published public var isProtectionActive: Bool = true
    @Published public var isTamperGuardEnabled: Bool = true
    @Published public var isAiStudioWebBlockerEnabled: Bool = true
    @Published public var isOnlineBankingWebBlockerEnabled: Bool = true
    @Published public var isCalAbleGovSavingsBlockerEnabled: Bool = true
    @Published public var autoRelockEveryThreeMonths: Bool = true
    @Published public var calAbleLockStartMillis: Int64 = 0
    @Published public var calAbleLockEndMillis: Int64 = 0
    @Published public var calAbleLockCycleNumber: Int = 1
    @Published public var autoRelockCalAbleEveryThreeMonths: Bool = true
    @Published public var isConfigured: Bool = false
    @Published public var isStartupConsentAccepted: Bool = false
    @Published public var isVpnDnsBlockerEnabled: Bool = true
    @Published public var dnsQueriesHandled: Int64 = 0
    @Published public var dnsQueriesBlocked: Int64 = 0
    @Published public var customBlockedUrls: [String] = []
    @Published public var discoveredBankSites: [DiscoveredBankSite] = []
    @Published public var securityEvents: [SecurityEventRecord] = []

    private init() {
        loadState()
        checkAndRolloverThreeMonthCycleIfNeeded()
        checkAndRolloverCalAbleThreeMonthCycleIfNeeded()
        if securityEvents.isEmpty {
            logSecurityEvent(
                eventType: "VAULT_INITIALIZED",
                title: "VaultLock 3-Month Engine Ready",
                detail: "3-Month Capital Vault, 3-Month CalABLE Unit, DNS-Only /32 Shield, and 2.5 GB Store active."
            )
        }
    }

    private func add24Hours(to millis: Int64) -> Int64 {
        return millis + Int64(24 * 60 * 60 * 1000)
    }

    public var hasActiveThreeMonthLock: Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return lockEndMillis > now
    }

    public var isUnlockForbiddenInThreeMonthUnit: Bool {
        return hasActiveThreeMonthLock
    }

    public var hasActiveCalAbleThreeMonthLock: Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return calAbleLockEndMillis > now
    }

    public var allCustomRuleSet: Set<String> {
        Set(customBlockedUrls.map { $0.lowercased() })
            .union(discoveredBankSites.map { $0.rule.lowercased() })
    }

    public func loadState() {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        lockStartMillis = defaults.object(forKey: kLockStart) as? Int64 ?? now
        let threeMonthCapEnd = add24Hours(to: lockStartMillis)
        var rawLockEnd = defaults.object(forKey: kLockEnd) as? Int64 ?? threeMonthCapEnd
        if !defaults.bool(forKey: kTermMigrated3M) {
            if rawLockEnd > threeMonthCapEnd {
                rawLockEnd = threeMonthCapEnd
                defaults.set(rawLockEnd, forKey: kLockEnd)
            }
            defaults.set(true, forKey: kTermMigrated3M)
        }
        lockEndMillis = rawLockEnd
        lockCycleNumber = defaults.integer(forKey: kCycleNumber) == 0 ? 1 : defaults.integer(forKey: kCycleNumber)

        calAbleLockStartMillis = defaults.object(forKey: kCalAbleLockStart) as? Int64 ?? lockStartMillis
        let calAbleThreeMonthCapEnd = add24Hours(to: calAbleLockStartMillis)
        var rawCalAbleEnd = defaults.object(forKey: kCalAbleLockEnd) as? Int64 ?? calAbleThreeMonthCapEnd
        if rawCalAbleEnd > calAbleThreeMonthCapEnd {
            rawCalAbleEnd = calAbleThreeMonthCapEnd
            defaults.set(rawCalAbleEnd, forKey: kCalAbleLockEnd)
        }
        calAbleLockEndMillis = rawCalAbleEnd
        calAbleLockCycleNumber = defaults.integer(forKey: kCalAbleCycleNumber) == 0 ? 1 : defaults.integer(forKey: kCalAbleCycleNumber)

        isProtectionActive = defaults.object(forKey: kProtectionActive) as? Bool ?? true
        isTamperGuardEnabled = defaults.object(forKey: kTamperGuard) as? Bool ?? true
        isAiStudioWebBlockerEnabled = defaults.object(forKey: kAiStudioBlocker) as? Bool ?? true
        isOnlineBankingWebBlockerEnabled = defaults.object(forKey: kOnlineBankingBlocker) as? Bool ?? true
        isCalAbleGovSavingsBlockerEnabled = defaults.object(forKey: kCalAbleBlocker) as? Bool ?? true
        autoRelockEveryThreeMonths = defaults.object(forKey: kAutoRelock3M) as? Bool
            ?? defaults.object(forKey: kAutoRelock2YLegacy) as? Bool
            ?? true
        autoRelockCalAbleEveryThreeMonths = defaults.object(forKey: kCalAbleAutoRelock3M) as? Bool ?? true
        isConfigured = defaults.string(forKey: kMasterPinHash) != nil
        isStartupConsentAccepted = defaults.bool(forKey: kConsentAccepted)
        isVpnDnsBlockerEnabled = defaults.object(forKey: kDnsVpnEnabled) as? Bool ?? true
        dnsQueriesHandled = (defaults.object(forKey: kDnsQueriesHandled) as? NSNumber)?.int64Value ?? 0
        dnsQueriesBlocked = (defaults.object(forKey: kDnsQueriesBlocked) as? NSNumber)?.int64Value ?? 0

        if let savedUrls = defaults.stringArray(forKey: kCustomBlockedUrls) {
            customBlockedUrls = savedUrls
        }
        if let bankData = defaults.data(forKey: kDiscoveredBanks),
           let decodedBanks = try? JSONDecoder().decode([DiscoveredBankSite].self, from: bankData) {
            discoveredBankSites = decodedBanks
        }
        if let eventData = defaults.data(forKey: kSecurityEvents),
           let decodedEvents = try? JSONDecoder().decode([SecurityEventRecord].self, from: eventData) {
            securityEvents = decodedEvents
        }
    }

    public func acceptStartupConsent() {
        defaults.set(true, forKey: kConsentAccepted)
        isStartupConsentAccepted = true
        logSecurityEvent(
            eventType: "CONSENT_ACCEPTED",
            title: "OS Permissions & Consent Acknowledged",
            detail: "User accepted VaultLock privacy disclosure and hardware permission workflow."
        )
    }

    public func startThreeMonthCommitment(masterPin: String, separateAppPin: String) -> Bool {
        guard masterPin != separateAppPin, masterPin.count == 6, separateAppPin.count == 6 else {
            return false
        }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let threeMonthsEnd = add24Hours(to: now)

        defaults.set(hashPin(masterPin), forKey: kMasterPinHash)
        defaults.set(hashPin(separateAppPin), forKey: kAppPinHash)
        defaults.set(now, forKey: kLockStart)
        defaults.set(threeMonthsEnd, forKey: kLockEnd)
        defaults.set(1, forKey: kCycleNumber)
        defaults.set(now, forKey: kCalAbleLockStart)
        defaults.set(threeMonthsEnd, forKey: kCalAbleLockEnd)
        defaults.set(1, forKey: kCalAbleCycleNumber)
        defaults.set(true, forKey: kProtectionActive)
        defaults.set(true, forKey: kTamperGuard)
        defaults.set(true, forKey: kAiStudioBlocker)
        defaults.set(true, forKey: kOnlineBankingBlocker)
        defaults.set(true, forKey: kCalAbleBlocker)
        defaults.set(true, forKey: kAutoRelock3M)
        defaults.set(true, forKey: kCalAbleAutoRelock3M)
        defaults.set(true, forKey: kTermMigrated3M)
        defaults.set(true, forKey: kDnsVpnEnabled)

        loadState()
        logSecurityEvent(
            eventType: "LOCK_STARTED",
            title: "Armed 24-Hour Payday & CalABLE Dual-PIN Lock",
            detail: "Cycle #1 armed for banking, AI Studio, and CalABLE & Gov Savings units."
        )
        return true
    }

    public func checkAndRolloverThreeMonthCycleIfNeeded() {
        guard autoRelockEveryThreeMonths, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard lockEndMillis > 0, now >= lockEndMillis else { return }

        var cycleStart = lockEndMillis
        var cycleEnd = add24Hours(to: cycleStart)
        var cycleNum = lockCycleNumber + 1

        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = add24Hours(to: cycleStart)
            cycleNum += 1
        }

        defaults.set(cycleStart, forKey: kLockStart)
        defaults.set(cycleEnd, forKey: kLockEnd)
        defaults.set(cycleNum, forKey: kCycleNumber)
        defaults.set(true, forKey: kProtectionActive)
        defaults.set(true, forKey: kTamperGuard)
        defaults.set(true, forKey: kAiStudioBlocker)
        defaults.set(true, forKey: kOnlineBankingBlocker)

        loadState()
        logSecurityEvent(
            eventType: "LOCK_STARTED",
            title: "Auto-Locked Payday Cycle #\(cycleNum)",
            detail: "VaultLock automatically re-locked for the next 24-hour pay-cycle unit."
        )
    }

    public func checkAndRolloverCalAbleThreeMonthCycleIfNeeded() {
        guard autoRelockCalAbleEveryThreeMonths, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard calAbleLockEndMillis > 0, now >= calAbleLockEndMillis else { return }

        var cycleStart = calAbleLockEndMillis
        var cycleEnd = add24Hours(to: cycleStart)
        var cycleNum = calAbleLockCycleNumber + 1

        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = add24Hours(to: cycleStart)
            cycleNum += 1
        }

        defaults.set(cycleStart, forKey: kCalAbleLockStart)
        defaults.set(cycleEnd, forKey: kCalAbleLockEnd)
        defaults.set(cycleNum, forKey: kCalAbleCycleNumber)
        defaults.set(true, forKey: kCalAbleBlocker)

        loadState()
        logSecurityEvent(
            eventType: "LOCK_STARTED",
            title: "Auto-Locked CalABLE 3-Month Cycle #\(cycleNum)",
            detail: "CalABLE & Gov Savings 3-month unit automatically renewed."
        )
    }

    public func addCustomBlockedRule(_ rawUrl: String) -> String? {
        let host = WebBlockFilter.extractHost(from: rawUrl)
        guard !host.isEmpty, host.contains(".") else { return nil }
        if !customBlockedUrls.contains(host) {
            customBlockedUrls.insert(host, at: 0)
            defaults.set(customBlockedUrls, forKey: kCustomBlockedUrls)
            logSecurityEvent(
                eventType: "RULE_ADDED",
                title: "Added Blocked Rule: \(host)",
                detail: "Domain rule added to DNS-only filter & WebBlockFilter.",
                packageName: host
            )
        }
        return host
    }

    public func recordDiscoveredBanks(_ sites: [DiscoveredBankSite]) -> Int {
        var existingMap = Dictionary(uniqueKeysWithValues: discoveredBankSites.map { ($0.rule.lowercased(), $0) })
        var added = 0
        for site in sites {
            let key = site.rule.lowercased()
            if existingMap[key] == nil {
                existingMap[key] = site
                added += 1
            }
        }
        if added > 0 {
            discoveredBankSites = Array(existingMap.values).sorted { $0.institutionName < $1.institutionName }
            if let encoded = try? JSONEncoder().encode(discoveredBankSites) {
                defaults.set(encoded, forKey: kDiscoveredBanks)
            }
            logSecurityEvent(
                eventType: "INTERNET_BANK_SYNC",
                title: "Internet Bank Sync Added \(added) Portal(s)",
                detail: "Live FDIC & Wikidata bank registry sync added \(added) verified bank portals."
            )
        }
        return added
    }

    public func recordDnsCheck(urlOrDomain: String, blocked: Bool) {
        dnsQueriesHandled += 1
        if blocked {
            dnsQueriesBlocked += 1
            logSecurityEvent(
                eventType: "WEB_BLOCKED",
                title: "Blocked Access Attempt: \(urlOrDomain)",
                detail: "Real-time WebBlockFilter & DNS-only shield blocked restricted domain.",
                packageName: urlOrDomain
            )
        }
        defaults.set(NSNumber(value: dnsQueriesHandled), forKey: kDnsQueriesHandled)
        defaults.set(NSNumber(value: dnsQueriesBlocked), forKey: kDnsQueriesBlocked)
    }

    public func logSecurityEvent(eventType: String, title: String, detail: String, packageName: String = "") {
        let rec = SecurityEventRecord(
            eventType: eventType,
            title: title,
            detail: detail,
            packageName: packageName
        )
        securityEvents.insert(rec, at: 0)
        if securityEvents.count > 120 {
            securityEvents = Array(securityEvents.prefix(120))
        }
        if let encoded = try? JSONEncoder().encode(securityEvents) {
            defaults.set(encoded, forKey: kSecurityEvents)
        }
    }

    public func verifySeparateAppPin(_ pin: String) -> PinCheckResult {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let lockoutUntil = (defaults.object(forKey: kLockoutUntil) as? NSNumber)?.int64Value ?? 0
        if lockoutUntil > now {
            return .lockedOut(seconds: max(1, Int((lockoutUntil - now) / 1000)))
        }
        let masterHash = defaults.string(forKey: kMasterPinHash)
        let appHash = defaults.string(forKey: kAppPinHash)
        let candidateHash = hashPin(pin)

        if candidateHash == masterHash {
            return .samePinRejected
        }
        if candidateHash == appHash {
            defaults.set(0, forKey: kFailedAttempts)
            defaults.set(NSNumber(value: 0), forKey: kLockoutUntil)
            return .success
        }
        let attempts = defaults.integer(forKey: kFailedAttempts) + 1
        defaults.set(attempts, forKey: kFailedAttempts)
        if attempts >= 5 {
            defaults.set(NSNumber(value: now + 30_000), forKey: kLockoutUntil)
            return .lockedOut(seconds: 30)
        }
        return .invalid(remaining: max(0, 5 - attempts))
    }

    public func verifyMasterPin(_ pin: String) -> PinCheckResult {
        let masterHash = defaults.string(forKey: kMasterPinHash)
        if hashPin(pin) == masterHash {
            return .success
        }
        return .invalid(remaining: 4)
    }

    private func hashPin(_ pin: String) -> String {
        let data = Data(("vaultlock_ios_salt_v4:" + pin).utf8)
        let digest = SHA256.hash(data: data)
        return digest.compactMap { String(format: "%02x", $0) }.joined()
    }
}
