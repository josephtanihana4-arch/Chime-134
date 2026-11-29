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
    private let kAutoRelock3M = "vl_auto_relock_3m"
    private let kAutoRelock2YLegacy = "vl_auto_relock_2y"
    private let kTermMigrated3M = "vl_term_migrated_3m"
    private let kCalAbleLockStart = "vl_calable_lock_start"
    private let kCalAbleLockEnd = "vl_calable_lock_end"
    private let kCalAbleCycleNumber = "vl_calable_cycle_number"
    private let kCalAbleAutoRelock3M = "vl_calable_auto_relock_3m"
    private let kFailedAttempts = "vl_failed_attempts"
    private let kLockoutUntil = "vl_lockout_until"

    @Published public var lockStartMillis: Int64 = 0
    @Published public var lockEndMillis: Int64 = 0
    @Published public var lockCycleNumber: Int = 1
    @Published public var isProtectionActive: BooleanLiteralType = true
    @Published public var isTamperGuardEnabled: Bool = true
    @Published public var isAiStudioWebBlockerEnabled: Bool = true
    @Published public var isOnlineBankingWebBlockerEnabled: Bool = true
    @Published public var autoRelockEveryThreeMonths: Bool = true
    @Published public var calAbleLockStartMillis: Int64 = 0
    @Published public var calAbleLockEndMillis: Int64 = 0
    @Published public var calAbleLockCycleNumber: Int = 1
    @Published public var autoRelockCalAbleEveryThreeMonths: Bool = true
    @Published public var isConfigured: Bool = false

    private init() {
        loadState()
        checkAndRolloverThreeMonthCycleIfNeeded()
        checkAndRolloverCalAbleThreeMonthCycleIfNeeded()
    }

    private func addThreeMonths(to millis: Int64) -> Int64 {
        let baseDate = Date(timeIntervalSince1970: Double(millis) / 1000.0)
        guard let targetDate = Calendar.current.date(byAdding: .month, value: 3, to: baseDate) else {
            return millis
        }
        return Int64(targetDate.timeIntervalSince1970 * 1000.0)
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

    public func loadState() {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        lockStartMillis = defaults.object(forKey: kLockStart) as? Int64 ?? now
        let threeMonthCapEnd = addThreeMonths(to: lockStartMillis)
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
        let calAbleThreeMonthCapEnd = addThreeMonths(to: calAbleLockStartMillis)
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
        autoRelockEveryThreeMonths = defaults.object(forKey: kAutoRelock3M) as? Bool
            ?? defaults.object(forKey: kAutoRelock2YLegacy) as? Bool
            ?? true
        autoRelockCalAbleEveryThreeMonths = defaults.object(forKey: kCalAbleAutoRelock3M) as? Bool ?? true
        isConfigured = defaults.string(forKey: kMasterPinHash) != nil
    }

    public func startThreeMonthCommitment(masterPin: String, separateAppPin: String) -> Bool {
        guard masterPin != separateAppPin, masterPin.count == 6, separateAppPin.count == 6 else {
            return false
        }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let threeMonthsEnd = addThreeMonths(to: now)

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
        defaults.set(true, forKey: kAutoRelock3M)
        defaults.set(true, forKey: kCalAbleAutoRelock3M)
        defaults.set(true, forKey: kTermMigrated3M)

        loadState()
        return true
    }

    public func checkAndRolloverThreeMonthCycleIfNeeded() {
        guard autoRelockEveryThreeMonths, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard lockEndMillis > 0, now >= lockEndMillis else { return }

        var cycleStart = lockEndMillis
        var cycleEnd = addThreeMonths(to: cycleStart)
        var cycleNum = lockCycleNumber + 1

        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = addThreeMonths(to: cycleStart)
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

    public func checkAndRolloverCalAbleThreeMonthCycleIfNeeded() {
        guard autoRelockCalAbleEveryThreeMonths, isConfigured else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        guard calAbleLockEndMillis > 0, now >= calAbleLockEndMillis else { return }

        var cycleStart = calAbleLockEndMillis
        var cycleEnd = addThreeMonths(to: cycleStart)
        var cycleNum = calAbleLockCycleNumber + 1

        while cycleEnd <= now {
            cycleStart = cycleEnd
            cycleEnd = addThreeMonths(to: cycleStart)
            cycleNum += 1
        }

        defaults.set(cycleStart, forKey: kCalAbleLockStart)
        defaults.set(cycleEnd, forKey: kCalAbleLockEnd)
        defaults.set(cycleNum, forKey: kCalAbleCycleNumber)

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
