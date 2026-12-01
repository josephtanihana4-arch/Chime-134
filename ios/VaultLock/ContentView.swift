import SwiftUI

struct ContentView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @EnvironmentObject var capitalManager: CapitalManager
    @EnvironmentObject var networkMonitor: NetworkAndLocationMonitor
    @EnvironmentObject var codeStore: PersistentCodeStoreManager
    @EnvironmentObject var cloudSync: FirebaseCloudSyncManager

    @State private var selectedTab: Int = 0

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let darkBg = Color(red: 10/255, green: 15/255, blue: 25/255)

    var body: some View {
        TabView(selection: $selectedTab) {
            CapitalVaultView()
                .tabItem {
                    Label("Capital Vault", systemImage: "banknote.fill")
                }
                .tag(0)

            BlockedAppsView()
                .tabItem {
                    Label("Blocklist", systemImage: "lock.shield.fill")
                }
                .tag(1)

            SecurityCenterView()
                .tabItem {
                    Label("Security", systemImage: "shield.checkered")
                }
                .tag(2)

            GamesAndSafeHubView()
                .tabItem {
                    Label("Games & Hub", systemImage: "gamecontroller.fill")
                }
                .tag(3)
        }
        .accentColor(gold)
        .background(darkBg.edgesIgnoringSafeArea(.all))
        .sheet(isPresented: Binding(
            get: { !securityManager.isStartupConsentAccepted },
            set: { _ in }
        )) {
            StartupConsentModalView()
                .environmentObject(securityManager)
                .environmentObject(networkMonitor)
        }
    }
}
