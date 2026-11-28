import SwiftUI

@main
struct VaultLockApp: App {
    @StateObject private var securityManager = SecurityManager.shared
    @StateObject private var capitalManager = CapitalManager.shared

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(securityManager)
                .environmentObject(capitalManager)
                .preferredColorScheme(.dark)
        }
    }
}
