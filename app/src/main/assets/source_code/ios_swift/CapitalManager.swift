import Foundation
import Combine

public struct CapitalDeposit: Identifiable, Codable {
    public var id: String = UUID().uuidString
    public var periodNumber: Int
    public var amountCents: Int64
    public var note: String
    public var timestamp: Int64

    public var formattedAmount: String {
        let dollars = Double(amountCents) / 100.0
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencySymbol = "$"
        return formatter.string(from: NSNumber(value: dollars)) ?? "$\(dollars)"
    }
}

public class CapitalManager: ObservableObject {
    public static let shared = CapitalManager()

    private let defaults = UserDefaults.standard
    private let kDeposits = "vl_capital_deposits"
    private let kCapitalGoal = "vl_capital_goal_cents"

    @Published public var deposits: [CapitalDeposit] = []
    @Published public var capitalGoalCents: Int64 = 2400000 // $24,000 default 2-year goal (~$33 per 24h)

    private init() {
        loadDeposits()
    }

    public var totalCapitalCents: Int64 {
        deposits.reduce(0) { $0 + $1.amountCents }
    }

    public var formattedTotalCapital: String {
        let dollars = Double(totalCapitalCents) / 100.0
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencySymbol = "$"
        return formatter.string(from: NSNumber(value: dollars)) ?? "$\(dollars)"
    }

    public var capitalProgress: Double {
        guard capitalGoalCents > 0 else { return 0 }
        return min(1.0, Double(totalCapitalCents) / Double(capitalGoalCents))
    }

    public func addCapitalDeposit(periodNumber: Int, amountCents: Int64, note: String) {
        guard amountCents > 0 else { return }
        let safePeriod = max(1, min(730, periodNumber))
        let newDeposit = CapitalDeposit(
            periodNumber: safePeriod,
            amountCents: amountCents,
            note: note.isEmpty ? "Per 24h Period #\(safePeriod) Capital Deposit" : note,
            timestamp: Int64(Date().timeIntervalSince1970 * 1000)
        )
        deposits.insert(newDeposit, at: 0)
        saveDeposits()
    }

    public func deleteDeposit(id: String) {
        deposits.removeAll { $0.id == id }
        saveDeposits()
    }

    private func saveDeposits() {
        if let data = try? JSONEncoder().encode(deposits) {
            defaults.set(data, forKey: kDeposits)
        }
    }

    private func loadDeposits() {
        if let data = defaults.data(forKey: kDeposits),
           let saved = try? JSONDecoder().decode([CapitalDeposit].self, from: data) {
            deposits = saved
        }
    }
}
