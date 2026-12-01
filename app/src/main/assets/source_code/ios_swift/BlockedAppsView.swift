import SwiftUI

struct BlockedItem: Identifiable {
    var id: String
    var name: String
    var detail: String
    var category: String
    var isBlocked: Bool
}

struct BlockedAppsView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @State private var selectedFilter: String = "All"
    @State private var searchText: String = ""
    @State private var customRuleInput: String = ""
    @State private var explorerQuery: String = ""
    @State private var isExploring: Bool = false
    @State private var explorerStatus: String = "Tap Sync Internet Banks to fetch live FDIC & Wikidata banks."

    @State private var registryMode: Int = 0 // 0 = 20k Blocked Banks, 1 = 20k AI Resume Allowlist

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let builtInItems: [BlockedItem] = [
        BlockedItem(id: "aistudio.google.com", name: "Google AI Studio", detail: "aistudio.google.com • makersuite.google.com", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "idx.google.com", name: "Project IDX / Firebase Studio", detail: "idx.google.com • firebase.studio", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "calable.ca.gov", name: "CalABLE Savings Account", detail: "calable.ca.gov • mycalable.com • 3-Month Unit", category: "CalABLE & Gov", isBlocked: true),
        BlockedItem(id: "treasurydirect.gov", name: "TreasuryDirect & ABLE", detail: "treasurydirect.gov • savewithable.com • stableaccount.com", category: "CalABLE & Gov", isBlocked: true),
        BlockedItem(id: "com.konylabs.capitalone", name: "Capital One", detail: "capitalone.com • Bank & Capital App", category: "Capital & Banks", isBlocked: true),
        BlockedItem(id: "texascapitalbank.com", name: "Texas Capital Bank", detail: "texascapitalbank.com • Online Banking", category: "Capital & Banks", isBlocked: true),
        BlockedItem(id: "com.onedebit.chime", name: "Chime", detail: "app.chime.com • Prepaid & Checking", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "v0.dev", name: "v0.dev", detail: "Vercel AI UI & App Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "bolt.new", name: "Bolt.new", detail: "StackBlitz AI App Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "replit.com", name: "Replit", detail: "Replit AI Agent & Web Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "lovable.dev", name: "Lovable", detail: "Lovable AI Full-Stack Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "cursor.com", name: "Cursor AI", detail: "Cursor Code & App Generator", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "com.netspend.android", name: "Netspend", detail: "netspend.com • Prepaid Card", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "com.greendot.go2bank", name: "GO2bank", detail: "go2bank.com • Green Dot Bank", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "com.yahoo.mobile.client.android.mail", name: "Yahoo Mail", detail: "mail.yahoo.com • login.yahoo.com", category: "Mail", isBlocked: true),
        BlockedItem(id: "chase.com", name: "Chase", detail: "secure.chase.com • Online Banking", category: "Capital & Banks", isBlocked: true)
    ]

    var combinedItems: [BlockedItem] {
        let customItems = securityManager.customBlockedUrls.map { rule in
            BlockedItem(id: "custom_\(rule)", name: rule, detail: "Custom Forbidden Rule", category: "Custom", isBlocked: true)
        }
        let discoveredItems = securityManager.discoveredBankSites.map { site in
            BlockedItem(
                id: "bank_\(site.rule)",
                name: site.institutionName,
                detail: "\(site.rule) • \(site.source) (\(site.region))",
                category: "Discovered",
                isBlocked: true
            )
        }
        return customItems + builtInItems + discoveredItems
    }

    var filteredItems: [BlockedItem] {
        combinedItems.filter { item in
            let matchesFilter = selectedFilter == "All" || item.category == selectedFilter
            let matchesSearch = searchText.isEmpty ||
                item.name.localizedCaseInsensitiveContains(searchText) ||
                item.detail.localizedCaseInsensitiveContains(searchText)
            return matchesFilter && matchesSearch
        }
    }

    var body: some View {
        VStack(spacing: 10) {
            // Search
            HStack {
                Image(systemName: "magnifyingglass").foregroundColor(.gray)
                TextField("Search AI Studio, CalABLE, Capital One, Chime...", text: $searchText)
            }
            .padding(10)
            .background(cardBg)
            .cornerRadius(12)
            .padding(.horizontal)

            // Live Internet Bank Explorer + Custom Rule Box
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    TextField("Explore internet bank (e.g. Chime, Navy Federal)", text: $explorerQuery)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .padding(8)
                        .background(Color.black.opacity(0.25))
                        .cornerRadius(8)
                        .font(.caption)
                    Button(isExploring ? "Syncing..." : "Explore") {
                        runInternetExploration()
                    }
                    .disabled(isExploring)
                    .font(.caption.bold())
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(emerald)
                    .foregroundColor(.black)
                    .cornerRadius(8)
                }

                HStack(spacing: 8) {
                    TextField("Add custom domain rule (e.g. bank.example.com)", text: $customRuleInput)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .padding(8)
                        .background(Color.black.opacity(0.25))
                        .cornerRadius(8)
                        .font(.caption)
                    Button("Block URL") {
                        if let added = securityManager.addCustomBlockedRule(customRuleInput) {
                            explorerStatus = "Blocked custom rule: \(added)"
                            customRuleInput = ""
                        }
                    }
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(gold)
                    .foregroundColor(.black)
                    .cornerRadius(8)
                }

                Text(explorerStatus)
                    .font(.caption2)
                    .foregroundColor(.gray)

                // 20,000 Blocked Banks + 20,000 AI Resume Allowlist Inspector
                let regStats = DomainListRegistry.shared.getStats()
                let previewDomains = registryMode == 0
                    ? DomainListRegistry.shared.searchBlockedBanks20k(query: searchText, limit: 4)
                    : DomainListRegistry.shared.searchAllowlistedAiResume20k(query: searchText, limit: 4)
                VStack(alignment: .leading, spacing: 6) {
                    Text("20K Blocked Banks (\(regStats.blockedBankCount)) + 20K AI Resume Allowlist (\(regStats.allowlistedAiResumeCount))")
                        .font(.caption.bold())
                        .foregroundColor(.white)
                    HStack(spacing: 8) {
                        Button("20K Blocked Banks") { registryMode = 0 }
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(registryMode == 0 ? Color.red.opacity(0.28) : Color.white.opacity(0.08))
                            .foregroundColor(registryMode == 0 ? .red : .white)
                            .cornerRadius(8)
                        Button("20K AI Resume (ChatGPT)") { registryMode = 1 }
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(registryMode == 1 ? emerald.opacity(0.28) : Color.white.opacity(0.08))
                            .foregroundColor(registryMode == 1 ? emerald : .white)
                            .cornerRadius(8)
                    }
                    ForEach(previewDomains, id: \.self) { domain in
                        Text(registryMode == 0 ? "• BLOCKED: \(domain)" : "• ALLOWED: \(domain)")
                            .font(.caption2.monospaced())
                            .foregroundColor(registryMode == 0 ? .red : emerald)
                    }
                }
                .padding(.top, 4)
            }
            .padding(10)
            .background(cardBg)
            .cornerRadius(12)
            .padding(.horizontal)

            // Filter Chips
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(["All", "CalABLE & Gov", "AI Studio", "Capital & Banks", "Prepaid", "Mail", "Discovered", "Custom"], id: \.self) { filter in
                        Button(action: { selectedFilter = filter }) {
                            Text(filter)
                                .font(.caption)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(selectedFilter == filter ? emerald : cardBg)
                                .foregroundColor(selectedFilter == filter ? .black : .white)
                                .cornerRadius(20)
                        }
                    }
                }
                .padding(.horizontal)
            }

            // List
            List(filteredItems) { item in
                HStack(spacing: 12) {
                    Image(systemName: item.isBlocked ? "lock.fill" : "lock.open.fill")
                        .foregroundColor(item.isBlocked ? emerald : .gray)
                        .font(.title3)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.name)
                            .font(.headline)
                            .foregroundColor(.white)
                        Text(item.detail)
                            .font(.caption)
                            .foregroundColor(.gray)
                    }

                    Spacer()

                    Text(item.category)
                        .font(.caption2)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(gold.opacity(0.15))
                        .foregroundColor(gold)
                        .cornerRadius(6)
                }
                .padding(.vertical, 4)
                .listRowBackground(cardBg)
            }
            .listStyle(.plain)
        }
    }

    private func runInternetExploration() {
        isExploring = true
        let q = explorerQuery
        Task {
            let summary = await InternetBankExplorer.shared.exploreInternetForBanks(query: q)
            let added = await MainActor.run {
                securityManager.recordDiscoveredBanks(summary.discoveredSites)
            }
            await MainActor.run {
                isExploring = false
                if let err = summary.errorMessage {
                    explorerStatus = "Explorer error: \(err)"
                } else {
                    explorerStatus = "Found \(summary.discoveredSites.count) verified banks (FDIC: \(summary.fdicFetchedCount), Wikidata: \(summary.wikidataFetchedCount), Added: \(added))."
                }
            }
        }
    }
}
