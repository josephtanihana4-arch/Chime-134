import SwiftUI

struct SecurityCenterView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @State private var showPinSheet: Bool = false
    @State private var masterPin: String = ""
    @State private var appPin: String = ""
    @State private var statusMessage: String?

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // 3-Month Lock Status
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Image(systemName: "shield.checkered")
                            .foregroundColor(emerald)
                        Text("3-Month Sealed Security Guard")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text("Cycle #\(securityManager.lockCycleNumber)")
                            .font(.caption)
                            .foregroundColor(gold)
                    }

                    Text("All banking, Capital One, Chime, CalABLE, and Google AI Studio protections are locked until cycle expiration. VaultLock automatically re-locks into the next 3-month cycle upon expiry.")
                        .font(.subheadline)
                        .foregroundColor(.gray)
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Controls
                VStack(alignment: .leading, spacing: 14) {
                    Text("Protection Toggles (Sealed in 3-Month Unit)")
                        .font(.headline)
                        .foregroundColor(.white)

                    ToggleRow(
                        title: "Active Blocker Shield",
                        subtitle: "Foreground & Screen Time shield blocking banking & AI apps.",
                        isOn: securityManager.isProtectionActive
                    )

                    ToggleRow(
                        title: "Anti-Tamper & Self-Removal Guard",
                        subtitle: "Prevents removing profile or disabling protection during 3-month lock.",
                        isOn: securityManager.isTamperGuardEnabled
                    )

                    ToggleRow(
                        title: "AI Studio & AI Builder Blocker",
                        subtitle: "Blocks aistudio.google.com, v0, Bolt, Replit, Lovable & AI apps.",
                        isOn: securityManager.isAiStudioWebBlockerEnabled
                    )

                    ToggleRow(
                        title: "Capital One & Banking Web Blocker",
                        subtitle: "Filters capitalone.com, chime.com, and online banking web portals.",
                        isOn: securityManager.isOnlineBankingWebBlockerEnabled
                    )

                    ToggleRow(
                        title: "Auto-Lock Per 3 Months (Bank & CalABLE)",
                        subtitle: "Automatically renews both bank/AI and CalABLE locks into the next 3-month cycle upon completion.",
                        isOn: securityManager.autoRelockEveryThreeMonths
                    )
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // PIN Setup / Change
                VStack(alignment: .leading, spacing: 10) {
                    Text("Dual Separate PIN Architecture")
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("VaultLock requires a separate In-App PIN distinct from your Vault Master PIN for all administrative settings.")
                        .font(.subheadline)
                        .foregroundColor(.gray)

                    Button(action: { showPinSheet = true }) {
                        HStack {
                            Image(systemName: "key.fill")
                            Text("Configure 3-Month Dual PINs")
                        }
                        .frame(maxWidth: .infinity)
                        .padding()
                        .background(cardBg)
                        .foregroundColor(gold)
                        .cornerRadius(12)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(gold.opacity(0.4), lineWidth: 1))
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)
            }
            .padding()
        }
        .sheet(isPresented: $showPinSheet) {
            NavigationView {
                Form {
                    Section(header: Text("Vault Master PIN (6 Digits)")) {
                        SecureField("Enter Master PIN", text: $masterPin)
                            .keyboardType(.numberPad)
                    }
                    Section(header: Text("Separate In-App PIN (Must Differ)")) {
                        SecureField("Enter Separate In-App PIN", text: $appPin)
                            .keyboardType(.numberPad)
                    }
                    if let msg = statusMessage {
                        Section {
                            Text(msg).foregroundColor(crimson)
                        }
                    }
                }
                .navigationTitle("Dual PIN Setup")
                .navigationBarItems(
                    leading: Button("Cancel") { showPinSheet = false },
                    trailing: Button("Arm Lock") {
                        if masterPin == appPin {
                            statusMessage = "PINs cannot be identical."
                        } else if masterPin.count != 6 || appPin.count != 6 {
                            statusMessage = "Both PINs must be 6 digits."
                        } else {
                            _ = securityManager.startThreeMonthCommitment(masterPin: masterPin, separateAppPin: appPin)
                            showPinSheet = false
                        }
                    }
                    .foregroundColor(gold)
                )
            }
        }
    }
}

struct ToggleRow: View {
    var title: String
    var subtitle: String
    var isOn: Bool

    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)

    var body: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundColor(.white)
                Text(subtitle)
                    .font(.caption)
                    .foregroundColor(.gray)
            }
            Spacer()
            Image(systemName: isOn ? "checkmark.circle.fill" : "circle")
                .foregroundColor(isOn ? emerald : .gray)
                .font(.title3)
        }
        .padding(.vertical, 4)
    }
}
