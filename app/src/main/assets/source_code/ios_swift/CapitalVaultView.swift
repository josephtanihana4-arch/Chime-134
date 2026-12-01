import SwiftUI

struct CapitalVaultView: View {
    @EnvironmentObject var capitalManager: CapitalManager
    @EnvironmentObject var securityManager: SecurityManager
    @EnvironmentObject var networkMonitor: NetworkAndLocationMonitor

    @State private var showDepositSheet: Bool = false
    @State private var depositAmount: String = ""
    @State private var depositNote: String = ""
    @State private var selectedMonth: Int = 1

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let darkBg = Color(red: 10/255, green: 15/255, blue: 25/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    var currentMonthIndex: Int {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let elapsed = max(0, now - securityManager.lockStartMillis)
        let month = Int(elapsed / (1000 * 60 * 60 * 24 * 30)) + 1
        return max(1, min(3, month))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // Header Capital Accumulation Card
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Image(systemName: "banknote.fill")
                            .foregroundColor(gold)
                            .font(.title2)
                        Text("3-Month Capital Accumulation Vault")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text("Cycle #\(securityManager.lockCycleNumber)")
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(gold.opacity(0.15))
                            .foregroundColor(gold)
                            .cornerRadius(8)
                    }

                    Text("Accumulate capital in your locked vault across Month 1 to Month 3 while Capital One, Texas Capital, Chime, CalABLE, Yahoo Mail, and AI Studio stay sealed.")
                        .font(.subheadline)
                        .foregroundColor(.gray)

                    Divider().background(Color.gray.opacity(0.3))

                    HStack {
                        VStack(alignment: .leading) {
                            Text("Total Capital Saved")
                                .font(.caption)
                                .foregroundColor(.gray)
                            Text(capitalManager.formattedTotalCapital)
                                .font(.system(size: 32, weight: .bold))
                                .foregroundColor(gold)
                        }
                        Spacer()
                        VStack(alignment: .trailing) {
                            Text("Timeline")
                                .font(.caption)
                                .foregroundColor(.gray)
                            Text("Month \(currentMonthIndex) / 3")
                                .font(.headline)
                                .foregroundColor(emerald)
                        }
                    }

                    ProgressView(value: capitalManager.capitalProgress)
                        .accentColor(emerald)
                        .scaleEffect(x: 1, y: 2, anchor: .center)
                        .padding(.vertical, 4)

                    HStack {
                        Text("Capital Goal: $\(capitalManager.capitalGoalCents / 100)")
                            .font(.caption)
                            .foregroundColor(.gray)
                        Spacer()
                        Text("\(Int(capitalManager.capitalProgress * 100))% Achieved")
                            .font(.caption)
                            .foregroundColor(emerald)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)
                .overlay(RoundedRectangle(cornerRadius: 18).stroke(gold.opacity(0.3), lineWidth: 1))

                // Recurring 3-Month CalABLE & Government Savings Lock Unit Card
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Image(systemName: "building.columns.fill")
                            .foregroundColor(gold)
                        Text("CalABLE & Gov Savings 3-Month Unit")
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                        Spacer()
                        Text("Cycle #\(securityManager.calAbleLockCycleNumber)")
                            .font(.caption2.bold())
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(emerald.opacity(0.2))
                            .foregroundColor(emerald)
                            .cornerRadius(6)
                    }
                    Text("calable.ca.gov, mycalable.com, treasurydirect.gov, and state ABLE portals renew automatically every 3 months while keeping unrelated .gov sites open.")
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                .padding()
                .background(cardBg)
                .cornerRadius(16)
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(emerald.opacity(0.35), lineWidth: 1))

                // Zero-Slowdown 5G & Wi-Fi DNS Bypass Status Badge
                HStack(spacing: 10) {
                    Image(systemName: "speedometer")
                        .foregroundColor(emerald)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Full-Speed 5G & Wi-Fi (/32 DNS-Only Bypass Active)")
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                        Text("Transport: \(networkMonitor.networkSnapshot.transportType) • 0% data payload throttled")
                            .font(.caption)
                            .foregroundColor(.gray)
                    }
                    Spacer()
                }
                .padding(12)
                .background(emerald.opacity(0.1))
                .cornerRadius(12)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(emerald.opacity(0.3), lineWidth: 1))

                // Log Capital Deposit Button
                Button(action: {
                    selectedMonth = currentMonthIndex
                    showDepositSheet = true
                }) {
                    HStack {
                        Image(systemName: "plus.circle.fill")
                        Text("Log Month \(currentMonthIndex) Capital Deposit")
                            .fontWeight(.bold)
                    }
                    .frame(maxWidth: .infinity)
                    .padding()
                    .background(gold)
                    .foregroundColor(.black)
                    .cornerRadius(14)
                }

                // Recent Capital Deposits
                VStack(alignment: .leading, spacing: 10) {
                    Text("Capital Deposit History (\(capitalManager.deposits.count))")
                        .font(.headline)
                        .foregroundColor(.white)

                    if capitalManager.deposits.isEmpty {
                        Text("No capital deposits logged yet. Tap above to log your first Month \(currentMonthIndex) deposit.")
                            .font(.subheadline)
                            .foregroundColor(.gray)
                            .padding()
                            .frame(maxWidth: .infinity)
                            .background(cardBg)
                            .cornerRadius(14)
                    } else {
                        ForEach(capitalManager.deposits) { deposit in
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("Month \(deposit.monthNumber) • \(deposit.formattedAmount)")
                                        .font(.headline)
                                        .foregroundColor(emerald)
                                    Text(deposit.note)
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                }
                                Spacer()
                                Button(action: {
                                    capitalManager.deleteDeposit(id: deposit.id)
                                }) {
                                    Image(systemName: "trash")
                                        .foregroundColor(.red.opacity(0.7))
                                }
                            }
                            .padding(12)
                            .background(cardBg)
                            .cornerRadius(12)
                        }
                    }
                }
            }
            .padding()
        }
        .background(darkBg.edgesIgnoringSafeArea(.all))
        .sheet(isPresented: $showDepositSheet) {
            DepositSheetView(
                monthNumber: selectedMonth,
                amountText: $depositAmount,
                noteText: $depositNote,
                onSave: { amountCents, note in
                    capitalManager.addCapitalDeposit(
                        monthNumber: selectedMonth,
                        amountCents: amountCents,
                        note: note
                    )
                    depositAmount = ""
                    depositNote = ""
                    showDepositSheet = false
                },
                onCancel: {
                    showDepositSheet = false
                }
            )
        }
    }
}

struct DepositSheetView: View {
    var monthNumber: Int
    @Binding var amountText: String
    @Binding var noteText: String
    var onSave: (Int64, String) -> Void
    var onCancel: () -> Void

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)

    var body: some View {
        NavigationView {
            Form {
                Section(header: Text("Month \(monthNumber) Capital Deposit")) {
                    TextField("Amount in USD (e.g. 500)", text: $amountText)
                        .keyboardType(.decimalPad)
                    TextField("Note (optional)", text: $noteText)
                }

                Section(header: Text("Quick Presets")) {
                    HStack {
                        Button("$100") { amountText = "100" }.buttonStyle(.bordered)
                        Button("$250") { amountText = "250" }.buttonStyle(.bordered)
                        Button("$500") { amountText = "500" }.buttonStyle(.bordered)
                        Button("$1000") { amountText = "1000" }.buttonStyle(.bordered)
                    }
                }
            }
            .navigationTitle("Log Capital Deposit")
            .navigationBarItems(
                leading: Button("Cancel", action: onCancel),
                trailing: Button("Save") {
                    if let dollars = Double(amountText), dollars > 0 {
                        onSave(Int64(dollars * 100), noteText)
                    }
                }
                .foregroundColor(gold)
            )
        }
    }
}
