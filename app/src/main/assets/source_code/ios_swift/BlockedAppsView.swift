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
    @State private var newPortalInput: String = ""
    @State private var testUrlInput: String = ""
    @State private var testResultBanner: String?
    @State private var newBypassAppInput: String = ""

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let builtInItems: [BlockedItem] = [
        BlockedItem(id: "aistudio.google.com", name: "Google AI Studio", detail: "aistudio.google.com • Google Research", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "calable.ca.gov", name: "CalABLE Savings Portal", detail: "calable.ca.gov • 3-Month Lock Unit", category: "CalABLE 3M", isBlocked: true),
        BlockedItem(id: "mycalable.com", name: "MyCalABLE & ABLE App", detail: "com.calable.app • com.vestwell.able", category: "CalABLE 3M", isBlocked: true),
        BlockedItem(id: "treasurydirect.gov", name: "TreasuryDirect", detail: "treasurydirect.gov • gov.treasury.treasurydirect", category: "CalABLE 3M", isBlocked: true),
        BlockedItem(id: "savewithable.com", name: "SaveWithABLE / ABLE NRC", detail: "savewithable.com • ablenrc.org • stableaccount.com", category: "CalABLE 3M", isBlocked: true),
        BlockedItem(id: "com.konylabs.capitalone", name: "Capital One", detail: "capitalone.com • Bank & Capital App", category: "Capital & Banks", isBlocked: true),
        BlockedItem(id: "com.onedebit.chime", name: "Chime", detail: "app.chime.com • Prepaid & Checking", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "v0.dev", name: "v0.dev", detail: "Vercel AI UI & App Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "bolt.new", name: "Bolt.new", detail: "StackBlitz AI App Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "replit.com", name: "Replit", detail: "Replit AI Agent & Web Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "lovable.dev", name: "Lovable", detail: "Lovable AI Full-Stack Builder", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "cursor.com", name: "Cursor AI", detail: "Cursor Code & App Generator", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "chatgpt.com", name: "ChatGPT", detail: "OpenAI App & Coding Assistant", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "claude.ai", name: "Claude AI", detail: "Anthropic Claude Coding Agent", category: "AI Studio", isBlocked: true),
        BlockedItem(id: "com.netspend.android", name: "Netspend", detail: "netspend.com • Prepaid Card", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "com.greendot.go2bank", name: "GO2bank", detail: "go2bank.com • Green Dot Bank", category: "Prepaid", isBlocked: true),
        BlockedItem(id: "com.yahoo.mobile.client.android.mail", name: "Yahoo Mail", detail: "mail.yahoo.com • Portal Access", category: "Mail", isBlocked: true),
        BlockedItem(id: "chase.com", name: "Chase", detail: "secure.chase.com • Online Banking", category: "Capital & Banks", isBlocked: true)
    ]

    var allItems: [BlockedItem] {
        let custom = securityManager.customBlockedUrls.map {
            BlockedItem(id: "custom_\($0)", name: $0, detail: "Learned / Custom Blocked Rule", category: "Custom", isBlocked: true)
        }
        return custom + builtInItems
    }

    var filteredItems: [BlockedItem] {
        allItems.filter { item in
            let matchesFilter = selectedFilter == "All" || item.category == selectedFilter
            let matchesSearch = searchText.isEmpty ||
                item.name.localizedCaseInsensitiveContains(searchText) ||
                item.detail.localizedCaseInsensitiveContains(searchText)
            return matchesFilter && matchesSearch
        }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                // Live URL & Habit Blocker Card
                VStack(alignment: .leading, spacing: 10) {
                    Text("Forbidden Portals & 1-Try Habit Learner")
                        .font(.headline)
                        .foregroundColor(.white)

                    HStack(spacing: 8) {
                        TextField("Add bank/CalABLE link (e.g. app.chime.com/login)", text: $newPortalInput)
                            .textFieldStyle(.roundedBorder)
                            .autocapitalization(.none)
                        Button("Lock") {
                            if let learned = securityManager.learnAndBlockPortal(newPortalInput) {
                                testResultBanner = "Locked portal: \(learned)"
                                newPortalInput = ""
                            } else {
                                testResultBanner = "Enter a valid domain or URL."
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(emerald)
                        .foregroundColor(.black)
                        .cornerRadius(8)
                    }

                    HStack(spacing: 8) {
                        TextField("Test URL against live filter...", text: $testUrlInput)
                            .textFieldStyle(.roundedBorder)
                            .autocapitalization(.none)
                        Button("Test") {
                            let blocked = WebBlockFilter.isBlockedUrl(
                                testUrlInput,
                                blockAi: securityManager.isAiStudioWebBlockerEnabled,
                                blockBanking: securityManager.isOnlineBankingWebBlockerEnabled,
                                blockCalAble: securityManager.isCalAbleGovSavingsBlockerEnabled,
                                customRules: securityManager.customBlockedUrls,
                                learnedTerms: securityManager.learnedHabitTerms
                            )
                            testResultBanner = blocked
                                ? "BLOCKED: Redirected to 127.0.0.1"
                                : "ALLOWED: Safe non-banking destination"
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(gold)
                        .foregroundColor(.black)
                        .cornerRadius(8)
                    }

                    if let banner = testResultBanner {
                        Text(banner)
                            .font(.caption)
                            .foregroundColor(banner.contains("BLOCKED") || banner.contains("Locked") ? emerald : gold)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(14)

                // VPN Split-Tunnel Messaging & Bypass Apps
                VStack(alignment: .leading, spacing: 8) {
                    Text("VPN Split-Tunnel Bypass (RCS & Safe Apps)")
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("Google Messages / iMessage / Phone bypass DNS tunnel at native speed. Banking, CalABLE, and AI Studio apps are never allowed to bypass.")
                        .font(.caption)
                        .foregroundColor(.gray)

                    HStack(spacing: 8) {
                        TextField("Bundle ID (e.g. com.example.weather)", text: $newBypassAppInput)
                            .textFieldStyle(.roundedBorder)
                            .autocapitalization(.none)
                        Button("Allow") {
                            if securityManager.addVpnBypassApp(newBypassAppInput) {
                                testResultBanner = "Added bypass app: \(newBypassAppInput)"
                                newBypassAppInput = ""
                            } else {
                                testResultBanner = "Blocked: banking/CalABLE apps cannot bypass VPN."
                            }
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(cardBg)
                        .foregroundColor(emerald)
                        .cornerRadius(8)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(emerald.opacity(0.4), lineWidth: 1))
                    }

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(securityManager.vpnBypassApps, id: \.self) { appId in
                                Text(appId)
                                    .font(.caption2)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(emerald.opacity(0.15))
                                    .foregroundColor(emerald)
                                    .cornerRadius(6)
                            }
                        }
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(14)

                // Search
                HStack {
                    Image(systemName: "magnifyingglass").foregroundColor(.gray)
                    TextField("Search AI Studio, CalABLE, Capital One, Chime...", text: $searchText)
                }
                .padding(10)
                .background(cardBg)
                .cornerRadius(12)

                // Filter Chips
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(["All", "CalABLE 3M", "AI Studio", "Capital & Banks", "Prepaid", "Mail", "Custom"], id: \.self) { filter in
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
                }

                // Filtered Blocked List
                ForEach(filteredItems) { item in
                    HStack(spacing: 12) {
                        Image(systemName: item.isBlocked ? "lock.fill" : "lock.open.fill")
                            .foregroundColor(item.category == "CalABLE 3M" ? crimson : emerald)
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
                    .padding(12)
                    .background(cardBg)
                    .cornerRadius(12)
                }
            }
            .padding()
        }
    }
}
