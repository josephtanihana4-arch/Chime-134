import SwiftUI
import UIKit
import CryptoKit

struct EmbeddedCodeExplorerSheet: View {
    @EnvironmentObject var codeStore: PersistentCodeStoreManager
    @Environment(\.dismiss) private var dismiss

    @State private var selectedCategory: String = "All"
    @State private var searchQuery: String = ""
    @State private var selectedFile: EmbeddedCodeFileItem?

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private var categories: [String] {
        let base = codeStore.catalog?.files.map { $0.category } ?? []
        return ["All"] + Array(Set(base)).sorted()
    }

    private var filteredFiles: [EmbeddedCodeFileItem] {
        let all = codeStore.catalog?.files ?? []
        return all.filter { item in
            let catOk = selectedCategory == "All" || item.category == selectedCategory
            let qOk = searchQuery.isEmpty || item.path.localizedCaseInsensitiveContains(searchQuery)
            return catOk && qOk
        }
    }

    var body: some View {
        NavigationView {
            VStack(spacing: 10) {
                HStack {
                    Image(systemName: "magnifyingglass").foregroundColor(.gray)
                    TextField("Search Kotlin, Swift, Firebase, Tests...", text: $searchQuery)
                }
                .padding(10)
                .background(cardBg)
                .cornerRadius(10)
                .padding(.horizontal)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(categories, id: \.self) { cat in
                            Button(cat) {
                                selectedCategory = cat
                            }
                            .font(.caption.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(selectedCategory == cat ? emerald : cardBg)
                            .foregroundColor(selectedCategory == cat ? .black : .white)
                            .cornerRadius(16)
                        }
                    }
                    .padding(.horizontal)
                }

                List(filteredFiles) { file in
                    Button {
                        selectedFile = file
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(file.path)
                                    .font(.caption.bold())
                                    .foregroundColor(.white)
                                Text("\(file.category) • \(file.size) bytes • SHA256: \(String(file.sha256.prefix(12)))…")
                                    .font(.caption2)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.caption)
                                .foregroundColor(gold)
                        }
                    }
                    .listRowBackground(cardBg)
                }
                .listStyle(.plain)
            }
            .navigationTitle("All-Files Code & SHA-256 (\(filteredFiles.count))")
            .navigationBarItems(trailing: Button("Close") { dismiss() })
            .sheet(item: $selectedFile) { file in
                SourceFileDetailView(file: file)
                    .environmentObject(codeStore)
            }
        }
    }
}

private struct SourceFileDetailView: View {
    @EnvironmentObject var codeStore: PersistentCodeStoreManager
    @Environment(\.dismiss) private var dismiss
    let file: EmbeddedCodeFileItem

    var body: some View {
        let content = codeStore.readSourceContent(relativePath: file.path) ?? "Binary or non-UTF8 asset (\(file.size) bytes)."
        let liveSha = codeStore.sha256Hex(for: file.path) ?? "Unavailable"
        let shaMatches = liveSha == file.sha256

        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Manifest SHA-256: \(file.sha256)")
                        .font(.caption2.monospaced())
                        .foregroundColor(.secondary)
                    Text("Live SHA-256: \(liveSha) (\(shaMatches ? "VERIFIED MATCH" : "CHECKING"))")
                        .font(.caption2.monospaced())
                        .foregroundColor(shaMatches ? .green : .orange)
                    Divider()
                    Text(content)
                        .font(.system(.caption2, design: .monospaced))
                        .textSelection(.enabled)
                }
                .padding()
            }
            .navigationTitle((file.path as NSString).lastPathComponent)
            .navigationBarItems(trailing: Button("Done") { dismiss() })
        }
    }
}

struct LiveDiagnosticsSheet: View {
    @EnvironmentObject var securityManager: SecurityManager
    @EnvironmentObject var capitalManager: CapitalManager
    @EnvironmentObject var networkMonitor: NetworkAndLocationMonitor
    @EnvironmentObject var codeStore: PersistentCodeStoreManager
    @Environment(\.dismiss) private var dismiss
    @State private var copiedFeedback: String?

    private var diagnosticJson: String {
        let payload: [String: Any] = [
            "platform": "iOS",
            "appVersion": "4.0",
            "threeMonthBankCycle": [
                "cycleNumber": securityManager.lockCycleNumber,
                "active": securityManager.hasActiveThreeMonthLock,
                "startMillis": securityManager.lockStartMillis,
                "endMillis": securityManager.lockEndMillis
            ],
            "threeMonthCalAbleUnit": [
                "cycleNumber": securityManager.calAbleLockCycleNumber,
                "active": securityManager.hasActiveCalAbleThreeMonthLock,
                "enabled": securityManager.isCalAbleGovSavingsBlockerEnabled
            ],
            "networkSpeedAndDnsBypass": [
                "transport": networkMonitor.networkSnapshot.transportType,
                "dnsServerEndpoint": networkMonitor.networkSnapshot.dnsServerEndpoint,
                "hasDefaultZeroRoute": networkMonitor.networkSnapshot.hasDefaultZeroRoute,
                "isFullSpeedBypassVerified": networkMonitor.networkSnapshot.isFullSpeedBypassVerified,
                "lastMeasuredMbps": networkMonitor.networkSnapshot.lastMeasuredMbps ?? 0,
                "lastDnsLookupMs": networkMonitor.networkSnapshot.lastDnsLookupMs ?? 0,
                "dnsQueriesHandled": securityManager.dnsQueriesHandled,
                "dnsQueriesBlocked": securityManager.dnsQueriesBlocked
            ],
            "locationTelemetry": [
                "permission": networkMonitor.locationSnapshot.authorizationStatusLabel,
                "latitude": networkMonitor.locationSnapshot.latitude ?? 0,
                "longitude": networkMonitor.locationSnapshot.longitude ?? 0
            ],
            "store25Gb": [
                "capacityBytes": codeStore.status.capacityBytes,
                "usedBytes": codeStore.status.usedBytes,
                "fileCount": codeStore.status.fileCount,
                "verifiedSha256Count": codeStore.status.verifiedSha256Count
            ],
            "domainRegistries20k": [
                "blockedBanks20kCount": DomainListRegistry.shared.getStats().blockedBankCount,
                "blockedBanksSha256": DomainListRegistry.shared.getStats().blockedBanksSha256,
                "allowlistedAiResume20kCount": DomainListRegistry.shared.getStats().allowlistedAiResumeCount,
                "allowlistAiResumeSha256": DomainListRegistry.shared.getStats().allowlistAiResumeSha256,
                "featuredAllowlistExample": "chatgpt.com"
            ],
            "capitalTotalCents": capitalManager.totalCapitalCents
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: payload, options: [.prettyPrinted, .sortedKeys]),
              let str = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return str
    }

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Button("Copy JSON Snapshot") {
                            UIPasteboard.general.string = diagnosticJson
                            copiedFeedback = "Copied live diagnostics JSON to clipboard."
                        }
                        .buttonStyle(.borderedProminent)
                        if let copiedFeedback {
                            Text(copiedFeedback).font(.caption).foregroundColor(.green)
                        }
                    }
                    Text(diagnosticJson)
                        .font(.system(.caption2, design: .monospaced))
                        .textSelection(.enabled)
                        .padding()
                        .background(Color.black.opacity(0.3))
                        .cornerRadius(12)
                }
                .padding()
            }
            .navigationTitle("Live Diagnostics JSON")
            .navigationBarItems(trailing: Button("Done") { dismiss() })
        }
    }
}
