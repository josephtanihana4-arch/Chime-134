import SwiftUI

@main
struct VaultLockApp: App {
    @StateObject private var securityManager = SecurityManager.shared
    @StateObject private var capitalManager = CapitalManager.shared
    @StateObject private var networkMonitor = NetworkAndLocationMonitor.shared
    @StateObject private var codeStore = PersistentCodeStoreManager.shared
    @StateObject private var cloudSync = FirebaseCloudSyncManager.shared

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(securityManager)
                .environmentObject(capitalManager)
                .environmentObject(networkMonitor)
                .environmentObject(codeStore)
                .environmentObject(cloudSync)
                .preferredColorScheme(.dark)
        }
    }
}
