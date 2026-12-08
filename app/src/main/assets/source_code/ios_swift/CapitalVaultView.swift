import SwiftUI

struct CapitalVaultView: View {
    @EnvironmentObject var capitalManager: CapitalManager
    @EnvironmentObject var securityManager: SecurityManager
    @State private var showDepositSheet: Bool = false
    @State private var depositAmount: String = ""
    @State private var depositNote: String = ""
    @State private var selectedPeriod: Int = 1

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let darkBg = Color(red: 10/255, green: 15/255, blue: 25/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let slotLabels = [
        "Mon 9P", "Tue 9A", "Tue 9P", "Wed 9A", "Wed 9P", "Thu 9A", "Thu 9P",
        "Fri 9A", "Fri 9P", "Sat 9A", "Sat 9P", "Sun 9A", "Sun 9P", "Mon 9A"
    ]

    var currentPeriod24hIndex: Int {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let anchor = SecurityManager.mostRecentMonday9PmMillis(atMillis: now)
        let elapsed = max(0, now - anchor)
        return max(1, min(7, Int(elapsed / 86_400_000) + 1))
    }

    var currentSlotInWeek: Int {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let anchor = SecurityManager.mostRecentMonday9PmMillis(atMillis: now)
        let elapsed = max(0, now - anchor)
        return max(1, min(14, Int(elapsed / securityManager.twelveHoursMs) + 1))
    }

    private func formatMillis(_ millis: Int64) -> String {
        let date = Date(timeIntervalSince1970: Double(millis) / 1000.0)
        let f = DateFormatter()
        f.dateFormat = "EEE MMM dd • h:mm a"
        return f.string(from: date)
    }

    private func formatRemaining(_ targetMillis: Int64) -> String {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let remMs = max(0, targetMillis - now)
        let totalMinutes = remMs / 60_000
        let hours = totalMinutes / 60
        let minutes = totalMinutes % 60
        return "\(hours)h \(minutes)m left"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // Hero 12-Hourly Monday 9:00 PM Lock Card
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Image(systemName: "clock.badge.checkmark.fill")
                            .foregroundColor(emerald)
                            .font(.title2)
                        Text("12-Hourly Lock (Every Mon 9:00 PM)")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text("Cycle #\(securityManager.lockCycleNumber)")
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(emerald.opacity(0.15))
                            .foregroundColor(emerald)
                            .cornerRadius(8)
                    }

                    Text("Slot \(currentSlotInWeek) / 14 • Ends \(formatMillis(securityManager.lockEndMillis))")
                        .font(.subheadline)
                        .foregroundColor(gold)

                    Text("Remaining in current 12h slot: \(formatRemaining(securityManager.lockEndMillis))")
                        .font(.caption)
                        .foregroundColor(.gray)

                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 7), spacing: 6) {
                        ForEach(0..<slotLabels.count, id: \.self) { index in
                            let isActive = (index + 1) == currentSlotInWeek
                            Text(slotLabels[index])
                                .font(.system(size: 10, weight: isActive ? .bold : .regular))
                                .padding(.vertical, 5)
                                .frame(maxWidth: .infinity)
                                .background(isActive ? emerald.opacity(0.25) : Color.white.opacity(0.05))
                                .foregroundColor(isActive ? emerald : .gray)
                                .cornerRadius(6)
                        }
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)
                .overlay(RoundedRectangle(cornerRadius: 18).stroke(emerald.opacity(0.35), lineWidth: 1))

                // CalABLE & Gov Savings 3-Month Lock Unit Card
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Image(systemName: "building.columns.fill")
                            .foregroundColor(crimson)
                        Text("CalABLE & Gov Savings 3-Month Lock")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text("3M Unit #\(securityManager.calAbleLockCycleNumber)")
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(crimson.opacity(0.16))
                            .foregroundColor(crimson)
                            .cornerRadius(8)
                    }
                    Text("Unlocks: \(formatMillis(securityManager.calAbleLockEndMillis))")
                        .font(.subheadline)
                        .foregroundColor(gold)
                    Text("Blocks calable.ca.gov, mycalable.com, treasurer.ca.gov/calable, treasurydirect.gov, and ABLE savings apps on a 3-month auto-renewing cycle.")
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)
                .overlay(RoundedRectangle(cornerRadius: 18).stroke(crimson.opacity(0.35), lineWidth: 1))

                // Per-24-Hourly Capital Accumulation Vault Card
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Image(systemName: "banknote.fill")
                            .foregroundColor(gold)
                            .font(.title2)
                        Text("Per-24-Hourly Capital Vault")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text("Day \(currentPeriod24hIndex) / 7")
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(gold.opacity(0.15))
                            .foregroundColor(gold)
                            .cornerRadius(8)
                    }

                    Text("Accumulate capital in your locked vault across per-24-hourly Period #1 to #730 while Capital One, Chime, CalABLE, and banking portals are sealed.")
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
                            Text("Next Anchor")
                                .font(.caption)
                                .foregroundColor(.gray)
                            Text("Mon 9:00 PM")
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

                // Log Capital Deposit Button
                Button(action: {
                    selectedPeriod = currentPeriod24hIndex
                    showDepositSheet = true
                }) {
                    HStack {
                        Image(systemName: "plus.circle.fill")
                        Text("Log 24h Period #\(currentPeriod24hIndex) Deposit")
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
                        Text("No capital deposits logged yet. Tap above to log your first Per-24h Period #\(currentPeriod24hIndex) deposit.")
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
                                    Text("Per 24h #\(deposit.periodNumber) • \(deposit.formattedAmount)")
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
                periodNumber: selectedPeriod,
                amountText: $depositAmount,
                noteText: $depositNote,
                onSave: { amountCents, note in
                    capitalManager.addCapitalDeposit(
                        periodNumber: selectedPeriod,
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
    var periodNumber: Int
    @Binding var amountText: String
    @Binding var noteText: String
    var onSave: (Int64, String) -> Void
    var onCancel: () -> Void

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)

    var body: some View {
        NavigationView {
            Form {
                Section(header: Text("Per 24h Period #\(periodNumber) Capital Deposit")) {
                    TextField("Amount in USD (e.g. 500)", text: $amountText)
                        .keyboardType(.decimalPad)
                    TextField("Note (optional)", text: $noteText)
                }

                Section(header: Text("Quick Presets")) {
                    HStack {
                        Button("$100") { amountText = "100" }
                            .buttonStyle(.bordered)
                        Button("$250") { amountText = "250" }
                            .buttonStyle(.bordered)
                        Button("$500") { amountText = "500" }
                            .buttonStyle(.bordered)
                        Button("$1000") { amountText = "1000" }
                            .buttonStyle(.bordered)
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
