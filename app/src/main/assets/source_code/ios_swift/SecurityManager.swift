import Foundation
import Combine
import CryptoKit

public enum PinCheckResult: Equatable {
    case success
    case samePinRejected
    case invalid(remaining: Int)
    case lockedOut(seconds: Int)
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
    private let kAutoRelock2Y = "vl_auto_relock_2y"
    private let kFailedAttempts = "vl_failed_attempts"
    private let kLockoutUntil = "vl_lockout_until"

    @Published public var lockStartMillis: Int64 = 0
    @Published public var lockEndMillis: Int64 = 0
    @Published public var lockCycleNumber: Int = 1
    @Published public var isProtectionActive: BooleanLiteralType = true
    @Published public var isTamperGuardEnabled: Bool = true
    @Published public var isAiStudioWebBlockerEnabled: Bool = true
    @Published public var isOnlineBankingWebBlockerEnabled: Bool = true
    @Published public var autoRelockEveryTwoYears: Bool = true
    @Published public var isConfigured: Bool = false

    private init() {
        loadState()
        checkAndRolloverTwoYearCycleIfNeeded()
    }

    public var hasActiveTwoYearLock: Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return lockEndMillis > now
    }

    public var isUnlockForbiddenInTwoYearUnit: Bool {
        return hasActiveTwoYearLock
    }

    public func loadState() {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        lockStartMillis = defaults.object(forKey: kLockStart) as? Int64 ?? now
        let defaultEnd = lockStartMillis + (730 * 24 * 60 * 60 * 1000)
        lockEndMillis = defaults.object(forKey: kLockEnd) as? Int64 ?? defaultEnd
        lockCycleNumber = defaults.integer(forKey: kCycleNumber) == 0 ? 1 : defaults.integer(forKey: kCycleNumber)
        isProtectionActive = defaults.object(forKey: kProtectionActive) as? Bool ?? true
        isTamperGuardEnabled = defaults.object(forKey: kTamperGuard) as? Bool ?? true
        isAiStudioWebBlockerEnabled = defaults.object(forKey: kAiStudioBlocker) as? Bool ?? true
        isOnlineBankingWebBlockerEnabled = defaults.object(forKey: kOnlineBankingBlocker) as? Bool ?? true
        autoRelockEveryTwoYears = defaults.object(forKey: kAutoRelock2Y) as? Bool ?? true
        isConfigured = defaults.string(forKey: kMasterPinHash) != nil
    }

    public func startTwoYearCommitment(masterPin: String, separateAppPin: String) -> Bool {
        guard masterPin != separateAppPin, masterPin.count == 6, separateAppPin.count == 6 else {
            return false
        }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let twoYears = now + (730 * 24 * 60 * 60 * 1000)

        defaults.set(hashPin(masterPin), forKey: kMasterPinHash)
        defaults.set(hashPin(separateAppPin), forKey: kAppPinHash)
        defaults.set(now, forKey: kLockStart)
        defaults.set(twoYears, forKey: kLockEnd)
        defaults.set(1, forKey: kCycleNumber)
        defaults.set(true, forKey: kProtectionActive)
        defaults.set(true, forKey: kTamperGuard)
        defaults.set(true, forKey: kAiStudioBlocker)
        defaults.set(true, forKey: kOnlineBankingBlocker)
        defaults.set(true, forKey: kAutoRelock2Y)

        loadState()
        return true
    }

    public func checkAndRolloverTwoYearCycleIfNeeded() {
        guard autoRelockEveryTwoYears, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard lockEndMillis > 0, now >= lockEndMillis else { return }

        var cycleStart = lockEndMillis
        var cycleEnd = cycleStart + (730 * 24 * 60 * 60 * 1000)
        var cycleNum = lockCycleNumber + 1

        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = cycleStart + (730 * 24 * 60 * 60 * 1000)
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
    }

    public func verifySeparateAppPin(_ pin: String) -> PinCheckResult {
        let masterHash = defaults.string(forKey: kMasterPinHash)
        let appHash = defaults.string(forKey: kAppPinHash)
        let candidateHash = hashPin(pin)

        if candidateHash == masterHash {
            return .samePinRejected
        }
        if candidateHash == appHash {
            defaults.set(0, forKey: kFailedAttempts)
            return .success
        }
        let attempts = defaults.integer(forKey: kFailedAttempts) + 1
        defaults.set(attempts, forKey: kFailedAttempts)
        return .invalid(remaining: max(0, 5 - attempts))
    }

    private func hashPin(_ pin: String) -> String {
        let data = Data(pin.utf8)
        let digest = SHA256.hash(data: data)
        return digest.compactMap { String(format: "%02x", $0) }.joined()
    }
}
