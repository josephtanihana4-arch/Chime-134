import SwiftUI
import AVKit

struct SecurityCenterView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @State private var showPinSheet: Bool = false
    @State private var masterPin: String = ""
    @State private var appPin: String = ""
    @State private var statusMessage: String?

    @State private var pinActionMode: String = "" // "extend12h" or "extend3m"
    @State private var verifyAppPinInput: String = ""
    @State private var showVerifyPinAlert: Bool = false
    @State private var actionFeedback: String?

    @State private var showCodeExplorer: Bool = false
    @State private var showDiagnosticsSheet: Bool = false
    @State private var diagnosticJson: String = "{}"
    @State private var player: AVPlayer? = nil
    @State private var activeChapter: Int = 0

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let chapters: [(label: String, title: String, desc: String, img: String, sec: Double)] = [
        ("0:00 Setup", "Step 1: Dual PIN & 12-Hourly Seal", "Configure separate Master and In-App PINs anchored every Monday at 9:00 PM.", "img_guide_setup_shield", 0),
        ("0:05 CalABLE 3M", "Step 2: CalABLE & Gov Savings 3-Month Unit", "Locks calable.ca.gov, mycalable.com, and treasurydirect.gov on a 3-month cycle.", "img_guide_calable_six_month", 5),
        ("0:10 DNS & AI", "Step 3: 5G DoH DNS & AI Studio Blocker", "Blocks Google AI Studio, v0.dev, Bolt, Replit, and banking domains without slowing traffic.", "img_guide_internet_explorer", 10),
        ("0:15 Self-Lock", "Step 4: Anti-Tamper & Habit Learning", "Learns newly visited bank logins in 1 try while keeping normal apps unrestricted.", "img_guide_habit_learning", 15),
        ("0:20 Code & IPA", "Step 5: APK & IPA Parity, Code Vault & iOS Install", "Inspect bundled SHA-256 digests, export live JSON diagnostics, or sideload VaultLock.ipa via AltStore, Sideloadly, TrollStore, or Xcode.", "img_guide_apk_code_diagnostics", 20)
    ]

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // 12-Hour & 3-Month Lock Status
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Image(systemName: "shield.checkered")
                            .foregroundColor(emerald)
                        Text("12-Hourly Guard (Mon 9:00 PM)")
                            .font(.headline)
                            .foregroundColor(.white)
                        Spacer()
                        Text(securityManager.isUnlockForbiddenInTwelveHourUnit ? "12H SEALED • #\(securityManager.lockCycleNumber)" : "Cycle #\(securityManager.lockCycleNumber)")
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(emerald.opacity(0.15))
                            .foregroundColor(emerald)
                            .cornerRadius(8)
                    }

                    Text("All banking, Capital One, Chime, CalABLE (3-month cycle #\(securityManager.calAbleLockCycleNumber)), and Google AI Studio protections stay sealed on 12-hourly terms starting 9:00 PM every Monday.")
                        .font(.subheadline)
                        .foregroundColor(.gray)

                    if let feedback = actionFeedback {
                        Text(feedback)
                            .font(.caption)
                            .foregroundColor(gold)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Sealed Security Controls
                VStack(alignment: .leading, spacing: 14) {
                    Text("Protection Toggles (Sealed in 12H & 3M Units)")
                        .font(.headline)
                        .foregroundColor(.white)

                    ToggleRow(
                        title: "Active Blocker Shield",
                        subtitle: "Foreground shield blocking banking, CalABLE & AI Studio portals.",
                        isOn: securityManager.isProtectionActive
                    )
                    ToggleRow(
                        title: "Anti-Tamper & Self-Removal Guard",
                        subtitle: "Blocks removing protection or bypassing PIN during active 12h slots.",
                        isOn: securityManager.isTamperGuardEnabled
                    )
                    ToggleRow(
                        title: "Zero-Slowdown 5G DoH DNS Blocker",
                        subtitle: securityManager.dnsTransportMode,
                        isOn: securityManager.isVpnDnsBlockerEnabled
                    )
                    ToggleRow(
                        title: "AI Studio & AI Builder Blocker",
                        subtitle: "Blocks aistudio.google.com, v0, Bolt, Replit, Lovable & AI apps.",
                        isOn: securityManager.isAiStudioWebBlockerEnabled
                    )
                    ToggleRow(
                        title: "Capital One & Banking Web Blocker",
                        subtitle: "Filters capitalone.com, chime.com, and online banking portals.",
                        isOn: securityManager.isOnlineBankingWebBlockerEnabled
                    )
                    ToggleRow(
                        title: "Auto-Lock Per 12 Hours (Mon 9 PM)",
                        subtitle: "Automatically renews into the next 12h slot starting Monday 9:00 PM.",
                        isOn: securityManager.autoRelockEveryTwelveHours
                    )
                    ToggleRow(
                        title: "CalABLE & Gov Savings Blocker (3-Month Unit)",
                        subtitle: "Blocks calable.ca.gov, mycalable.com, treasurydirect.gov & ABLE apps.",
                        isOn: securityManager.isCalAbleGovSavingsBlockerEnabled
                    )
                    ToggleRow(
                        title: "Auto-Lock CalABLE Per 3 Months",
                        subtitle: "Automatically renews into a fresh 3-month unit every 3 months.",
                        isOn: securityManager.autoRelockCalAbleEveryThreeMonths
                    )

                    HStack(spacing: 10) {
                        Button("Switch DNS Mode") {
                            securityManager.toggleDnsTransportMode()
                            actionFeedback = "DNS Mode: \(securityManager.dnsTransportMode)"
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(emerald.opacity(0.15))
                        .foregroundColor(emerald)
                        .cornerRadius(10)

                        Button("Setup Dual PINs") {
                            showPinSheet = true
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(gold.opacity(0.15))
                        .foregroundColor(gold)
                        .cornerRadius(10)
                    }

                    HStack(spacing: 10) {
                        Button("Extend +12 Hours") {
                            pinActionMode = "extend12h"
                            showVerifyPinAlert = true
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(Color.white.opacity(0.06))
                        .foregroundColor(.white)
                        .cornerRadius(10)

                        Button("Extend CalABLE +3M") {
                            pinActionMode = "extend3m"
                            showVerifyPinAlert = true
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(crimson.opacity(0.15))
                        .foregroundColor(crimson)
                        .cornerRadius(10)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Real-Time Network Telemetry & Encrypted DoH Probe (Zero Location)
                VStack(alignment: .leading, spacing: 10) {
                    Text("Real-Time Network & Wi-Fi Telemetry")
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("Location-Free NWPathMonitor & RFC 8484 Encrypted DoH probe (zero GPS).")
                        .font(.caption)
                        .foregroundColor(.gray)

                    TelemetryMetricRow(label: "Connection Type", value: securityManager.telemetry.networkType)
                    TelemetryMetricRow(label: "Wi-Fi Link", value: securityManager.telemetry.wifiState)
                    TelemetryMetricRow(label: "Internet Reachable", value: securityManager.telemetry.isConnected ? "Active" : "Offline")
                    TelemetryMetricRow(label: "Metered Network", value: securityManager.telemetry.isMetered ? "Yes (Cellular)" : "No (Unmetered)")
                    TelemetryMetricRow(label: "Personal Location", value: "Disabled & Removed")
                    TelemetryMetricRow(label: "Encrypted DoH RTT", value: securityManager.telemetry.dohLatencyMs.map { "\($0) ms" } ?? "Tap Probe")
                    TelemetryMetricRow(label: "Public Carrier IP", value: securityManager.telemetry.publicIp)

                    Button("Probe Live Network & DoH Speed") {
                        securityManager.probeLiveDohAndPublicIp()
                    }
                    .frame(maxWidth: .infinity)
                    .padding(10)
                    .background(gold)
                    .foregroundColor(.black)
                    .cornerRadius(10)
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // 1 GB Persistent Code Storage Vault & In-IPA Code Explorer
                VStack(alignment: .leading, spacing: 10) {
                    Text("1 GB Persistent Code Vault & IPA Explorer")
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("\(securityManager.bundledFiles.count) codebase, Swift, Kotlin, Test & media files bundled inside VaultLock.ipa.")
                        .font(.caption)
                        .foregroundColor(.gray)

                    TelemetryMetricRow(label: "Allocated Quota", value: "1,024 MB (1.00 GB)")
                    TelemetryMetricRow(label: "Stored Code Files", value: "\(securityManager.codeStoreStatus.fileCount) files (\(securityManager.codeStoreStatus.usedKb) KB)")
                    TelemetryMetricRow(label: "Remaining Free", value: "\(securityManager.codeStoreStatus.freeMb) MB free")

                    Button("Sync All Code to 1 GB Store") {
                        securityManager.syncAllCodeToPersistentVault()
                        actionFeedback = "Synced \(securityManager.codeStoreStatus.fileCount) files to 1 GB persistent store."
                    }
                    .frame(maxWidth: .infinity)
                    .padding(10)
                    .background(emerald)
                    .foregroundColor(.black)
                    .cornerRadius(10)

                    HStack(spacing: 10) {
                        Button("Inspect All \(securityManager.bundledFiles.count) Files") {
                            showCodeExplorer = true
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(emerald.opacity(0.15))
                        .foregroundColor(emerald)
                        .cornerRadius(10)

                        Button("Live Diagnostics JSON") {
                            diagnosticJson = securityManager.buildLiveDiagnosticReportJson()
                            showDiagnosticsSheet = true
                        }
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(gold.opacity(0.15))
                        .foregroundColor(gold)
                        .cornerRadius(10)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Pictures, Video & How-to-Use Guidelines
                VStack(alignment: .leading, spacing: 10) {
                    Text("Pictures, Video & How-to-Use Guidelines")
                        .font(.headline)
                        .foregroundColor(.white)

                    if let avPlayer = player {
                        VideoPlayer(player: avPlayer)
                            .frame(height: 190)
                            .cornerRadius(12)
                    } else {
                        Button("Play 25s Walkthrough Video") {
                            if let url = Bundle.main.url(forResource: "vaultlock_usage_guide", withExtension: "mp4", subdirectory: "Media") {
                                let newPlayer = AVPlayer(url: url)
                                player = newPlayer
                                newPlayer.play()
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding()
                        .background(Color.white.opacity(0.06))
                        .foregroundColor(gold)
                        .cornerRadius(12)
                    }

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(0..<chapters.count, id: \.self) { idx in
                                Button(chapters[idx].label) {
                                    activeChapter = idx
                                    player?.seek(to: CMTime(seconds: chapters[idx].sec, preferredTimescale: 600))
                                    player?.play()
                                }
                                .font(.caption)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(activeChapter == idx ? emerald : Color.white.opacity(0.08))
                                .foregroundColor(activeChapter == idx ? .black : .white)
                                .cornerRadius(8)
                            }
                        }
                    }

                    let current = chapters[activeChapter]
                    if let imgUrl = Bundle.main.url(forResource: current.img, withExtension: "jpg", subdirectory: "Media"),
                       let uiImg = UIImage(contentsOfFile: imgUrl.path) {
                        Image(uiImage: uiImg)
                            .resizable()
                            .scaledToFit()
                            .cornerRadius(10)
                    }
                    Text(current.title)
                        .font(.subheadline)
                        .fontWeight(.semibold)
                        .foregroundColor(gold)
                    Text(current.desc)
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Security Audit Log
                VStack(alignment: .leading, spacing: 8) {
                    Text("SECURITY & TAMPER AUDIT LOG (\(securityManager.auditEvents.count))")
                        .font(.caption)
                        .foregroundColor(.gray)

                    ForEach(securityManager.auditEvents.prefix(15)) { evt in
                        VStack(alignment: .leading, spacing: 3) {
                            Text(evt.title)
                                .font(.subheadline)
                                .fontWeight(.semibold)
                                .foregroundColor(evt.isWarning ? crimson : emerald)
                            Text(evt.detail)
                                .font(.caption)
                                .foregroundColor(.gray)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(cardBg)
                        .cornerRadius(10)
                    }
                }
            }
            .padding()
        }
        .alert("Enter Separate In-App PIN", isPresented: $showVerifyPinAlert) {
            SecureField("6-Digit In-App PIN", text: $verifyAppPinInput)
                .keyboardType(.numberPad)
            Button("Confirm") {
                if pinActionMode == "extend12h" {
                    actionFeedback = securityManager.extendLockByTwelveHours(withAppPin: verifyAppPinInput)
                } else {
                    actionFeedback = securityManager.extendCalAbleLockByThreeMonths(withAppPin: verifyAppPinInput)
                }
                verifyAppPinInput = ""
            }
            Button("Cancel", role: .cancel) { verifyAppPinInput = "" }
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
                        Section { Text(msg).foregroundColor(crimson) }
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
                            _ = securityManager.startTwelveHourCommitment(masterPin: masterPin, separateAppPin: appPin)
                            showPinSheet = false
                        }
                    }.foregroundColor(gold)
                )
            }
        }
        .sheet(isPresented: $showCodeExplorer) {
            BundledCodeExplorerSheet(securityManager: securityManager)
        }
        .sheet(isPresented: $showDiagnosticsSheet) {
            NavigationView {
                ScrollView {
                    Text(diagnosticJson)
                        .font(.system(.caption, design: .monospaced))
                        .padding()
                }
                .navigationTitle("Live Diagnostic JSON")
                .navigationBarItems(trailing: Button("Close") { showDiagnosticsSheet = false })
            }
        }
    }
}

struct BundledCodeExplorerSheet: View {
    @ObservedObject var securityManager: SecurityManager
    @Environment(\.presentationMode) var presentationMode
    @State private var search: String = ""
    @State private var selectedEntry: BundledCodeFileEntry? = nil

    var filtered: [BundledCodeFileEntry] {
        securityManager.bundledFiles.filter {
            search.isEmpty || $0.path.localizedCaseInsensitiveContains(search)
        }
    }

    var body: some View {
        NavigationView {
            VStack {
                if let entry = selectedEntry {
                    let result = securityManager.readBundledCodeFile(entry)
                    ScrollView {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("SHA-256: \(result.1)")
                                .font(.caption2)
                                .foregroundColor(.green)
                            Text(result.0)
                                .font(.system(.caption, design: .monospaced))
                        }
                        .padding()
                    }
                    .navigationTitle(entry.fileName)
                    .navigationBarItems(leading: Button("Back") { selectedEntry = nil })
                } else {
                    TextField("Search bundled files...", text: $search)
                        .textFieldStyle(.roundedBorder)
                        .padding(.horizontal)
                    List(filtered) { item in
                        Button(action: { selectedEntry = item }) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.fileName).font(.headline)
                                Text("\(item.category) • \(item.size) B • \(item.sha256.prefix(12))...")
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                        }
                    }
                    .navigationTitle("All Code in IPA (\(securityManager.bundledFiles.count))")
                    .navigationBarItems(trailing: Button("Done") { presentationMode.wrappedValue.dismiss() })
                }
            }
        }
    }
}

struct TelemetryMetricRow: View {
    var label: String
    var value: String

    var body: some View {
        HStack {
            Text(label).font(.caption).foregroundColor(.gray)
            Spacer()
            Text(value).font(.caption).fontWeight(.semibold).foregroundColor(.white)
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
