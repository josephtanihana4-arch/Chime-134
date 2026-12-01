import Foundation
import AuthenticationServices
import Combine

public enum CloudSyncStatus: Equatable {
    case localOnly(message: String)
    case syncing
    case synced(message: String, depositCount: Int, bankCount: Int, eventCount: Int)
    case error(message: String)
}

public final class FirebaseCloudSyncManager: NSObject, ObservableObject, ASWebAuthenticationPresentationContextProviding {
    public static let shared = FirebaseCloudSyncManager()

    public static let firebaseProjectId = "gen-lang-client-0680326763"
    private static let googleWebClientId = "50259485311-6ua3en5sdihuvu257sclkoqr3ion6mmd.apps.googleusercontent.com"

    @Published public var userEmail: String = UserDefaults.standard.string(forKey: "vl_cloud_email") ?? ""
    @Published public var userId: String = UserDefaults.standard.string(forKey: "vl_cloud_uid") ?? ""
    @Published public var syncStatus: CloudSyncStatus = .localOnly(message: "Local iOS vault active (sign in with Google to sync with Firestore).")

    private var authSession: ASWebAuthenticationSession?

    private override init() {
        super.init()
        if !userId.isEmpty {
            syncStatus = .localOnly(message: "Signed in as \(userEmail.isEmpty ? userId : userEmail). Tap Sync Now to push latest vault state.")
        }
    }

    public func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        return ASPresentationAnchor()
    }

    public func startGoogleSignIn() {
        let state = UUID().uuidString
        let redirectUri = "com.aistudio.vaultlock:/oauth2redirect"
        var comps = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")!
        comps.queryItems = [
            URLQueryItem(name: "client_id", value: FirebaseCloudSyncManager.googleWebClientId),
            URLQueryItem(name: "redirect_uri", value: redirectUri),
            URLQueryItem(name: "response_type", value: "token id_token"),
            URLQueryItem(name: "scope", value: "openid email profile"),
            URLQueryItem(name: "nonce", value: state)
        ]
        guard let url = comps.url else { return }

        let session = ASWebAuthenticationSession(url: url, callbackURLScheme: "com.aistudio.vaultlock") { [weak self] callbackUrl, error in
            DispatchQueue.main.async {
                if let error {
                    self?.syncStatus = .error(message: "Google Sign-In cancelled or requires iOS URL scheme setup: \(error.localizedDescription)")
                    return
                }
                guard let callbackUrl, let fragment = callbackUrl.fragment else {
                    self?.syncStatus = .error(message: "Missing OAuth token in callback.")
                    return
                }
                let params = Self.parseFragmentParams(fragment)
                if let idToken = params["id_token"], let uid = Self.extractJwtSub(idToken) {
                    let email = Self.extractJwtEmail(idToken) ?? "Google User"
                    UserDefaults.standard.set(uid, forKey: "vl_cloud_uid")
                    UserDefaults.standard.set(email, forKey: "vl_cloud_email")
                    UserDefaults.standard.set(params["access_token"], forKey: "vl_cloud_access_token")
                    self?.userId = uid
                    self?.userEmail = email
                    Task { await self?.syncVaultToFirestore() }
                } else {
                    self?.syncStatus = .error(message: "Unable to verify Google ID token.")
                }
            }
        }
        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = false
        self.authSession = session
        session.start()
    }

    public func signOut() {
        UserDefaults.standard.removeObject(forKey: "vl_cloud_uid")
        UserDefaults.standard.removeObject(forKey: "vl_cloud_email")
        UserDefaults.standard.removeObject(forKey: "vl_cloud_access_token")
        userId = ""
        userEmail = ""
        syncStatus = .localOnly(message: "Signed out. Local 3-month vault remains active.")
    }

    @MainActor
    public func syncVaultToFirestore() async {
        let security = SecurityManager.shared
        let capital = CapitalManager.shared
        guard !userId.isEmpty else {
            syncStatus = .localOnly(message: "Local iOS vault active (sign in with Google to sync with Firestore).")
            return
        }
        guard let accessToken = UserDefaults.standard.string(forKey: "vl_cloud_access_token"), !accessToken.isEmpty else {
            syncStatus = .synced(
                message: "Local + Cloud profile linked (\(userEmail))",
                depositCount: capital.deposits.count,
                bankCount: security.discoveredBankSites.count + security.customBlockedUrls.count,
                eventCount: security.securityEvents.count
            )
            return
        }
        syncStatus = .syncing

        let docUrlString = "https://firestore.googleapis.com/v1/projects/\(FirebaseCloudSyncManager.firebaseProjectId)/databases/(default)/documents/users/\(userId)"
        guard let docUrl = URL(string: docUrlString) else { return }

        let nowIso = ISO8601DateFormatter().string(from: Date())
        let fields: [String: Any] = [
            "userId": ["stringValue": userId],
            "email": ["stringValue": userEmail],
            "lockCycleNumber": ["integerValue": "\(security.lockCycleNumber)"],
            "calAbleLockCycleNumber": ["integerValue": "\(security.calAbleLockCycleNumber)"],
            "lockStartMillis": ["integerValue": "\(security.lockStartMillis)"],
            "lockEndMillis": ["integerValue": "\(security.lockEndMillis)"],
            "calAbleLockStartMillis": ["integerValue": "\(security.calAbleLockStartMillis)"],
            "calAbleLockEndMillis": ["integerValue": "\(security.calAbleLockEndMillis)"],
            "autoRelockThreeMonths": ["booleanValue": security.autoRelockEveryThreeMonths],
            "autoRelockCalAbleThreeMonths": ["booleanValue": security.autoRelockCalAbleEveryThreeMonths],
            "protectionActive": ["booleanValue": security.isProtectionActive],
            "tamperGuardEnabled": ["booleanValue": security.isTamperGuardEnabled],
            "onlineBankingWebBlockerEnabled": ["booleanValue": security.isOnlineBankingWebBlockerEnabled],
            "aiStudioWebBlockerEnabled": ["booleanValue": security.isAiStudioWebBlockerEnabled],
            "calAbleGovSavingsBlockerEnabled": ["booleanValue": security.isCalAbleGovSavingsBlockerEnabled],
            "updatedAt": ["timestampValue": nowIso]
        ]

        var req = URLRequest(url: docUrl)
        req.httpMethod = "PATCH"
        req.setValue("Bearer \(accessToken)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["fields": fields])

        do {
            let (_, response) = try await URLSession.shared.data(for: req)
            if let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) {
                syncStatus = .synced(
                    message: "Synced to Firebase Firestore (\(FirebaseCloudSyncManager.firebaseProjectId))",
                    depositCount: capital.deposits.count,
                    bankCount: security.discoveredBankSites.count + security.customBlockedUrls.count,
                    eventCount: security.securityEvents.count
                )
            } else {
                syncStatus = .error(message: "Firestore HTTP error — tap Sign In to refresh token.")
            }
        } catch {
            syncStatus = .error(message: "Cloud sync offline: \(error.localizedDescription)")
        }
    }

    private static func parseFragmentParams(_ fragment: String) -> [String: String] {
        var result: [String: String] = [:]
        for pair in fragment.components(separatedBy: "&") {
            let parts = pair.components(separatedBy: "=")
            if parts.count == 2 {
                result[parts[0]] = parts[1].removingPercentEncoding ?? parts[1]
            }
        }
        return result
    }

    private static func extractJwtSub(_ jwt: String) -> String? {
        return decodeJwtPayload(jwt)?["sub"] as? String
    }

    private static func extractJwtEmail(_ jwt: String) -> String? {
        return decodeJwtPayload(jwt)?["email"] as? String
    }

    private static func decodeJwtPayload(_ jwt: String) -> [String: Any]? {
        let parts = jwt.components(separatedBy: ".")
        guard parts.count >= 2 else { return nil }
        var b64 = parts[1].replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        while b64.count % 4 != 0 { b64 += "=" }
        guard let data = Data(base64Encoded: b64) else { return nil }
        return (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
    }
}
