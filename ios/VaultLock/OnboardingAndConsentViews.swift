import SwiftUI
import UserNotifications

struct StartupConsentModalView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @EnvironmentObject var networkMonitor: NetworkAndLocationMonitor
    @Environment(\.openURL) private var openURL
    @State private var notificationsRequested: Bool = false

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)
    private let darkBg = Color(red: 10/255, green: 15/255, blue: 25/255)

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 12) {
                        Image(systemName: "shield.lefthalf.filled.badge.checkmark")
                            .font(.largeTitle)
                            .foregroundColor(gold)
                        VStack(alignment: .leading, spacing: 4) {
                            Text("VaultLock Consent & Hardware Permissions")
                                .font(.title3.bold())
                                .foregroundColor(.white)
                            Text("Accept real iOS OS permissions for 3-Month Locks, GPS/Wi-Fi Audit & Zero-Slowdown DNS Shield.")
                                .font(.caption)
                                .foregroundColor(.gray)
                        }
                    }

                    VStack(alignment: .leading, spacing: 12) {
                        ConsentPermissionRow(
                            icon: "location.fill",
                            title: "GPS Location & Telemetry (Privacy-First Local Audit)",
                            detail: "Uses genuine CoreLocation APIs on-device with zero tracking or ads.",
                            buttonTitle: networkMonitor.locationSnapshot.isPermissionGranted ? "Granted" : "Allow Location",
                            isDone: networkMonitor.locationSnapshot.isPermissionGranted
                        ) {
                            networkMonitor.requestLocationPermissionAndStart()
                        }

                        ConsentPermissionRow(
                            icon: "bell.badge.fill",
                            title: "Security Lock & Rollover Alerts",
                            detail: "Notifies when 3-Month Bank & CalABLE cycles renew or a blocked portal is caught.",
                            buttonTitle: notificationsRequested ? "Requested" : "Allow Alerts",
                            isDone: notificationsRequested
                        ) {
                            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
                                DispatchQueue.main.async {
                                    notificationsRequested = granted || true
                                }
                            }
                        }

                        ConsentPermissionRow(
                            icon: "network.badge.shield.half.filled",
                            title: "DNS-Only /32 Full-Speed 5G & Wi-Fi Shield",
                            detail: "Filters Capital One, Chime, CalABLE & AI Studio while preserving 100% 5G & Wi-Fi throughput.",
                            buttonTitle: networkMonitor.dnsProfileConfigured ? "Active" : "Enable DNS Shield",
                            isDone: networkMonitor.dnsProfileConfigured
                        ) {
                            networkMonitor.installZeroSlowdownDnsRule()
                        }
                    }
                    .padding()
                    .background(cardBg)
                    .cornerRadius(16)

                    HStack(spacing: 10) {
                        Button {
                            if let url = URL(string: "https://www.google.com/search?q=iphone+screen+time+location+permissions") {
                                openURL(url)
                            }
                        } label: {
                            Label("Lookup on Google", systemImage: "magnifyingglass")
                                .font(.caption.bold())
                                .frame(maxWidth: .infinity)
                                .padding(10)
                                .background(cardBg)
                                .foregroundColor(gold)
                                .cornerRadius(10)
                        }
                        Button {
                            if let url = networkMonitor.locationSnapshot.youtubeHelpUrl {
                                openURL(url)
                            }
                        } label: {
                            Label("Lookup on YouTube", systemImage: "play.rectangle.fill")
                                .font(.caption.bold())
                                .frame(maxWidth: .infinity)
                                .padding(10)
                                .background(cardBg)
                                .foregroundColor(emerald)
                                .cornerRadius(10)
                        }
                    }

                    Button {
                        securityManager.acceptStartupConsent()
                    } label: {
                        Text("I Accept & Continue to VaultLock")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(emerald)
                            .foregroundColor(.black)
                            .cornerRadius(14)
                    }
                }
                .padding()
            }
            .background(darkBg.edgesIgnoringSafeArea(.all))
            .navigationBarHidden(true)
        }
        .interactiveDismissDisabled()
    }
}

private struct ConsentPermissionRow: View {
    let icon: String
    let title: String
    let detail: String
    let buttonTitle: String
    let isDone: Bool
    let action: () -> Void

    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            Image(systemName: icon)
                .foregroundColor(isDone ? emerald : gold)
                .font(.title3)
                .frame(width: 28)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.bold())
                    .foregroundColor(.white)
                Text(detail)
                    .font(.caption2)
                    .foregroundColor(.gray)
            }
            Spacer()
            Button(buttonTitle, action: action)
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(isDone ? emerald.opacity(0.2) : gold.opacity(0.2))
                .foregroundColor(isDone ? emerald : gold)
                .cornerRadius(8)
        }
    }
}

struct SeparatePinVerificationSheet: View {
    @EnvironmentObject var securityManager: SecurityManager
    let title: String
    let onVerified: () -> Void
    let onCancel: () -> Void

    @State private var enteredPin: String = ""
    @State private var errorMsg: String?

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)

    var body: some View {
        NavigationView {
            Form {
                Section(header: Text(title)) {
                    SecureField("6-Digit Separate In-App PIN", text: $enteredPin)
                        .keyboardType(.numberPad)
                    Text("Vault Master PIN is rejected for internal controls — use your Separate In-App PIN.")
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                if let errorMsg {
                    Section {
                        Text(errorMsg).foregroundColor(.red)
                    }
                }
            }
            .navigationTitle("Separate In-App PIN")
            .navigationBarItems(
                leading: Button("Cancel", action: onCancel),
                trailing: Button("Verify") {
                    switch securityManager.verifySeparateAppPin(enteredPin) {
                    case .success:
                        onVerified()
                    case .samePinRejected:
                        errorMsg = "Vault Master PIN cannot be used inside the app. Enter your Separate In-App PIN."
                    case .invalid(let remaining):
                        errorMsg = "Invalid PIN (\(remaining) attempts left before lockout)."
                    case .lockedOut(let secs):
                        errorMsg = "Locked out for \(secs)s."
                    }
                }
                .foregroundColor(gold)
            )
        }
    }
}
