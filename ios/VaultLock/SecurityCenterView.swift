import SwiftUI
import UIKit
import UniformTypeIdentifiers

struct SecurityCenterView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @EnvironmentObject var networkMonitor: NetworkAndLocationMonitor
    @EnvironmentObject var codeStore: PersistentCodeStoreManager
    @EnvironmentObject var cloudSync: FirebaseCloudSyncManager
    @Environment(\.openURL) private var openURL

    @State private var showPinSheet: Bool = false
    @State private var showCodeExplorer: Bool = false
    @State private var showDiagnosticsSheet: Bool = false
    @State private var showFileImporter: Bool = false
    @State private var showDownloadDialog: Bool = false
    @State private var showModuleDialog: Bool = false

    @State private var masterPin: String = ""
    @State private var appPin: String = ""
    @State private var statusMessage: String?
    @State private var downloadUrlInput: String = "https://"
    @State private var downloadPathInput: String = "downloads/module.bin"
    @State private var modulePathInput: String = "features/custom_module.swift"
    @State private var moduleCodeInput: String = "// Stored inside VaultLock 2.5 GB Store\nlet vaultCapacity = \"2.5GB\"\n"

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // 1. Firebase Cloud Sync & Google Sign-In
                cloudSyncCard

                // 2. Full-Speed 5G & Wi-Fi DNS-Only /32 Speed Monitor
                networkSpeedCard

                // 3. Real-Time GPS Location Telemetry + Lookup on Google & YouTube
                locationTelemetryCard

                // 4. 2.5 GB Download & Code Storage Vault + In-IPA Code Explorer + Diagnostics
                codeStoreAndDiagnosticsCard

                // 5. Bundled Pictures & 25-Second MP4 Walkthrough Guide
                UsageGuideMediaSection()

                // 6. Strict Settings Lockdown + Forever Bluetooth & OS Software Update
                settingsLockdownCard

                // 7. 3-Month Sealed Protection Toggles & Dual PIN Setup
                protectionTogglesCard
                dualPinSetupCard

                // 8. Real-Time Security Event Audit Log
                securityEventsCard
            }
            .padding()
        }
        .sheet(isPresented: $showPinSheet) { dualPinSetupSheet }
        .sheet(isPresented: $showCodeExplorer) {
            EmbeddedCodeExplorerSheet().environmentObject(codeStore)
        }
        .sheet(isPresented: $showDiagnosticsSheet) {
            LiveDiagnosticsSheet()
                .environmentObject(securityManager)
                .environmentObject(networkMonitor)
                .environmentObject(codeStore)
        }
        .sheet(isPresented: $showDownloadDialog) { downloadUrlSheet }
        .sheet(isPresented: $showModuleDialog) { customModuleSheet }
        .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.item]) { result in
            if case .success(let url) = result {
                _ = codeStore.importFileIntoStore(sourceUrl: url)
            }
        }
    }

    private var cloudSyncCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "icloud.and.arrow.up.fill").foregroundColor(emerald)
                Text("Firebase Cloud Sync (\(FirebaseCloudSyncManager.firebaseProjectId))")
                    .font(.headline)
                    .foregroundColor(.white)
            }
            Text(cloudSyncStatusDescription)
                .font(.caption)
                .foregroundColor(.gray)

            HStack(spacing: 10) {
                if cloudSync.userId.isEmpty {
                    Button("Sign in with Google") {
                        cloudSync.startGoogleSignIn()
                    }
                    .font(.caption.bold())
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(gold)
                    .foregroundColor(.black)
                    .cornerRadius(8)
                } else {
                    Button("Sync Cloud Now") {
                        Task { await cloudSync.syncVaultToFirestore() }
                    }
                    .font(.caption.bold())
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(emerald)
                    .foregroundColor(.black)
                    .cornerRadius(8)

                    Button("Sign Out") {
                        cloudSync.signOut()
                    }
                    .font(.caption.bold())
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(crimson.opacity(0.25))
                    .foregroundColor(crimson)
                    .cornerRadius(8)
                }
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var cloudSyncStatusDescription: String {
        switch cloudSync.syncStatus {
        case .localOnly(let msg): return msg
        case .syncing: return "Syncing vault state to Cloud Firestore..."
        case .synced(let msg, let dep, let bank, let evt):
            return "\(msg) • \(dep) deposits, \(bank) bank rules, \(evt) events"
        case .error(let msg): return msg
        }
    }

    private var networkSpeedCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "speedometer").foregroundColor(emerald)
                Text("Full-Speed 5G & Wi-Fi DNS-Only (/32)")
                    .font(.headline)
                    .foregroundColor(.white)
                Spacer()
                Text("0% Slowdown")
                    .font(.caption2.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(emerald.opacity(0.2))
                    .foregroundColor(emerald)
                    .cornerRadius(6)
            }
            Text("Path: \(networkMonitor.networkSnapshot.transportType) • DNS Route: \(networkMonitor.networkSnapshot.dnsServerEndpoint)")
                .font(.caption)
                .foregroundColor(.gray)
            Text(networkMonitor.dnsProfileStatusMessage)
                .font(.caption2)
                .foregroundColor(gold)

            if let mbps = networkMonitor.networkSnapshot.lastMeasuredMbps,
               let dnsMs = networkMonitor.networkSnapshot.lastDnsLookupMs {
                Text(String(format: "Live Hardware Probe: %.2f Mbps • DNS Lookup: %.1f ms", mbps, dnsMs))
                    .font(.caption.bold())
                    .foregroundColor(emerald)
            } else if let err = networkMonitor.networkSnapshot.probeError {
                Text("Probe note: \(err)").font(.caption2).foregroundColor(.orange)
            }

            HStack(spacing: 10) {
                Button(networkMonitor.isProbingSpeed ? "Probing..." : "Run Live Speed Probe") {
                    networkMonitor.runLiveSpeedAndDnsProbe()
                }
                .disabled(networkMonitor.isProbingSpeed)
                .font(.caption.bold())
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(emerald)
                .foregroundColor(.black)
                .cornerRadius(8)

                Button("Enable iOS Split-DNS") {
                    networkMonitor.installZeroSlowdownDnsRule()
                }
                .font(.caption.bold())
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(gold.opacity(0.2))
                .foregroundColor(gold)
                .cornerRadius(8)
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var locationTelemetryCard: some View {
        let loc = networkMonitor.locationSnapshot
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "location.fill").foregroundColor(gold)
                Text("Real-Time GPS & Device Location Audit")
                    .font(.headline)
                    .foregroundColor(.white)
            }
            Text("Status: \(loc.authorizationStatusLabel)")
                .font(.caption)
                .foregroundColor(.gray)
            if let lat = loc.latitude, let lon = loc.longitude {
                Text(String(format: "GPS: %.5f, %.5f • Alt: %.1fm • Speed: %.1f m/s", lat, lon, loc.altitudeMeters ?? 0, loc.speedMps ?? 0))
                    .font(.caption.monospaced())
                    .foregroundColor(emerald)
            }
            HStack(spacing: 8) {
                Button("Allow / Refresh GPS") {
                    networkMonitor.requestLocationPermissionAndStart()
                }
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(gold)
                .foregroundColor(.black)
                .cornerRadius(8)

                Button("Lookup on Google") {
                    if let url = loc.googleLookupUrl { openURL(url) }
                }
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(emerald.opacity(0.2))
                .foregroundColor(emerald)
                .cornerRadius(8)

                Button("YouTube") {
                    if let url = loc.youtubeHelpUrl { openURL(url) }
                }
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(cardBg)
                .foregroundColor(.white)
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.gray.opacity(0.4), lineWidth: 1))
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var codeStoreAndDiagnosticsCard: some View {
        let st = codeStore.status
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "externaldrive.fill.badge.checkmark").foregroundColor(gold)
                Text("2.5 GB Download Store & All-Files Vault")
                    .font(.headline)
                    .foregroundColor(.white)
            }
            let regStats = DomainListRegistry.shared.getStats()
            Text("Allocated Quota: 2.5 GB (\(st.capacityMb) MB) • Stored Files: \(st.fileCount) • SHA-256 Verified: \(st.verifiedSha256Count)/\(st.catalogTotalFiles)")
                .font(.caption)
                .foregroundColor(.gray)
            Text("Registries: \(regStats.blockedBankCount) blocked banks • \(regStats.allowlistedAiResumeCount) AI resume sites (ChatGPT, etc.)")
                .font(.caption2)
                .foregroundColor(gold)
            Text(codeStore.lastOperationMessage)
                .font(.caption2)
                .foregroundColor(emerald)

            ProgressView(value: max(0.01, st.usedFraction))
                .accentColor(gold)

            HStack(spacing: 8) {
                Button("Open Code Explorer") { showCodeExplorer = true }
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(gold)
                    .foregroundColor(.black)
                    .cornerRadius(8)

                Button("Live Diagnostics JSON") { showDiagnosticsSheet = true }
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(emerald)
                    .foregroundColor(.black)
                    .cornerRadius(8)
            }

            HStack(spacing: 8) {
                Button("Download URL") { showDownloadDialog = true }
                    .font(.caption2.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 6)
                    .background(Color.white.opacity(0.1))
                    .foregroundColor(.white)
                    .cornerRadius(8)

                Button("Import File") { showFileImporter = true }
                    .font(.caption2.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 6)
                    .background(Color.white.opacity(0.1))
                    .foregroundColor(.white)
                    .cornerRadius(8)

                Button("Save Feature Code") { showModuleDialog = true }
                    .font(.caption2.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 6)
                    .background(Color.white.opacity(0.1))
                    .foregroundColor(.white)
                    .cornerRadius(8)

                Button("Sync Store") { _ = codeStore.syncBundleCodeTo25GbStore() }
                    .font(.caption2.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 6)
                    .background(Color.white.opacity(0.1))
                    .foregroundColor(gold)
                    .cornerRadius(8)
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var settingsLockdownCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "gearshape.2.fill").foregroundColor(emerald)
                Text("Settings Lockdown • Forever Bluetooth & OS Updates")
                    .font(.headline)
                    .foregroundColor(.white)
            }
            Text("Bluetooth and iOS Software Update remain open forever with zero timeout while Erase All Content, Profile Removal, and Date/Time tamper stay guarded.")
                .font(.caption)
                .foregroundColor(.gray)

            HStack(spacing: 10) {
                Button {
                    if let url = URL(string: "App-Prefs:Bluetooth") ?? URL(string: UIApplication.openSettingsURLString) {
                        openURL(url)
                    }
                } label: {
                    Label("Bluetooth Forever", systemImage: "wave.3.right")
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(emerald.opacity(0.2))
                        .foregroundColor(emerald)
                        .cornerRadius(10)
                }

                Button {
                    if let url = URL(string: "App-Prefs:General&path=SOFTWARE_UPDATE_LINK") ?? URL(string: UIApplication.openSettingsURLString) {
                        openURL(url)
                    }
                } label: {
                    Label("OS Update Forever", systemImage: "arrow.down.circle.fill")
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity)
                        .padding(10)
                        .background(gold.opacity(0.2))
                        .foregroundColor(gold)
                        .cornerRadius(10)
                }
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var protectionTogglesCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("3-Month Sealed Protection Controls")
                .font(.headline)
                .foregroundColor(.white)

            ToggleRow(
                title: "Active Blocker Shield",
                subtitle: "Screen Time & content shield blocking banking & AI apps.",
                isOn: securityManager.isProtectionActive
            )
            ToggleRow(
                title: "Anti-Tamper & Self-Removal Guard",
                subtitle: "Prevents removing profile or disabling protection during 3-month lock.",
                isOn: securityManager.isTamperGuardEnabled
            )
            ToggleRow(
                title: "AI Studio & AI Builder Blocker",
                subtitle: "Blocks aistudio.google.com, v0, Bolt, Replit, Cursor & Lovable while keeping ChatGPT & 20k AI resume sites open.",
                isOn: securityManager.isAiStudioWebBlockerEnabled
            )
            ToggleRow(
                title: "Capital One, Chime & Banking Blocker",
                subtitle: "Filters capitalone.com, texascapitalbank.com, chime.com & Yahoo Mail.",
                isOn: securityManager.isOnlineBankingWebBlockerEnabled
            )
            ToggleRow(
                title: "CalABLE & Gov Savings 3-Month Unit",
                subtitle: "Blocks calable.ca.gov, mycalable.com & treasurydirect.gov per 3 months.",
                isOn: securityManager.isCalAbleGovSavingsBlockerEnabled
            )
            ToggleRow(
                title: "Auto-Lock Per 3 Months (Bank & CalABLE)",
                subtitle: "Automatically renews both locks into the next 3-month cycle upon completion.",
                isOn: securityManager.autoRelockEveryThreeMonths
            )
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var dualPinSetupCard: some View {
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

    private var securityEventsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Security Event Audit Log (\(securityManager.securityEvents.count))")
                .font(.headline)
                .foregroundColor(.white)
            ForEach(securityManager.securityEvents.prefix(8)) { event in
                VStack(alignment: .leading, spacing: 2) {
                    Text(event.title)
                        .font(.caption.bold())
                        .foregroundColor(gold)
                    Text(event.detail)
                        .font(.caption2)
                        .foregroundColor(.gray)
                }
                .padding(.vertical, 3)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }

    private var dualPinSetupSheet: some View {
        NavigationView {
            Form {
                Section(header: Text("Vault Master PIN (6 Digits)")) {
                    SecureField("Enter Master PIN", text: $masterPin).keyboardType(.numberPad)
                }
                Section(header: Text("Separate In-App PIN (Must Differ)")) {
                    SecureField("Enter Separate In-App PIN", text: $appPin).keyboardType(.numberPad)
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
                        _ = securityManager.startThreeMonthCommitment(masterPin: masterPin, separateAppPin: appPin)
                        showPinSheet = false
                    }
                }
                .foregroundColor(gold)
            )
        }
    }

    private var downloadUrlSheet: some View {
        NavigationView {
            Form {
                Section(header: Text("Download HTTPS Package to 2.5 GB Store")) {
                    TextField("https://...", text: $downloadUrlInput)
                        .textInputAutocapitalization(.never)
                    TextField("Relative path (e.g. downloads/file.bin)", text: $downloadPathInput)
                        .textInputAutocapitalization(.never)
                }
            }
            .navigationTitle("Download to 2.5 GB Store")
            .navigationBarItems(
                leading: Button("Cancel") { showDownloadDialog = false },
                trailing: Button("Download") {
                    let urlStr = downloadUrlInput
                    let rel = downloadPathInput
                    showDownloadDialog = false
                    Task { _ = await codeStore.downloadUrlIntoStore(urlString: urlStr, relativePath: rel) }
                }
            )
        }
    }

    private var customModuleSheet: some View {
        NavigationView {
            Form {
                Section(header: Text("Save Feature Code into 2.5 GB Store")) {
                    TextField("features/custom_module.swift", text: $modulePathInput)
                        .textInputAutocapitalization(.never)
                    TextEditor(text: $moduleCodeInput)
                        .frame(minHeight: 160)
                }
            }
            .navigationTitle("Save Feature Module")
            .navigationBarItems(
                leading: Button("Cancel") { showModuleDialog = false },
                trailing: Button("Save") {
                    _ = codeStore.saveFeatureModule(relativePath: modulePathInput, content: moduleCodeInput)
                    showModuleDialog = false
                }
            )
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
                    .font(.subheadline.bold())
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
