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

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let sampleItems: [BlockedItem] = [
        BlockedItem(id: "aistudio.google.com", name: "Google AI Studio", detail: "aistudio.google.com • Google Research", category: "AI Studio", isBlocked: true),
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

    var filteredItems: [BlockedItem] {
        sampleItems.filter { item in
            let matchesFilter = selectedFilter == "All" || item.category == selectedFilter
            let matchesSearch = searchText.isEmpty || item.name.localizedCaseInsensitiveContains(searchText) || item.detail.localizedCaseInsensitiveContains(searchText)
            return matchesFilter && matchesSearch
        }
    }

    var body: some View {
        VStack(spacing: 12) {
            // Search
            HStack {
                Image(systemName: "magnifyingglass").foregroundColor(.gray)
                TextField("Search AI Studio, Capital One, Chime, v0, Bolt...", text: $searchText)
            }
            .padding(10)
            .background(cardBg)
            .cornerRadius(12)
            .padding(.horizontal)

            // Filter Chips
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(["All", "AI Studio", "Capital & Banks", "Prepaid", "Mail"], id: \.self) { filter in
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
}
