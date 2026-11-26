# VaultLock (v4.0)

**[⬇️ Direct Download: VaultLock.apk (v4.0 — 26.7 MiB)](./apk/VaultLock.apk?raw=true)** · **[Browse Unified APK](./apk/VaultLock.apk)**

**VaultLock** is a standalone Android financial self-lock, banking portal shield, and personal habit-learning application written in **Kotlin** and **Jetpack Compose**. Every Kotlin source file (all 32 files under `app/src/main/java/com/example/`), Room database entity, Firebase Cloud Firestore sync repository, Credential Manager Google Sign-In flow, background monitor service, WebView login-form detector, and Material 3 resource is compiled and packaged into **one unified Android APK** (`apk/VaultLock.apk`).

All device protection and web/APK habit learning runs through **100% real Android OS APIs and Firebase Cloud Firestore** (`UsageStatsManager`, `SYSTEM_ALERT_WINDOW` / `WindowManager`, `DevicePolicyManager`, `PackageManager`, `WebView` + `@JavascriptInterface` DOM inspection, HTTP/HTTPS `ACTION_VIEW` link interception, Credential Manager Google Sign-In, and Cloud Firestore)—with **zero VPN, zero DNS proxying, and zero simulation**.

---

## Single Unified APK Download

| Package | Version | Application ID | Size | Direct Download |
| :--- | :--- | :--- | :--- | :--- |
| **VaultLock.apk** | `4.0` (code `4`) | `com.aistudio.vaultlock.mkrxqp` | `26.7 MiB` (`27,975,121` bytes) | **[⬇️ Download VaultLock.apk](./apk/VaultLock.apk?raw=true)** |

- **Unified APK Path in Repository:** `apk/VaultLock.apk`
- **Direct Repo Raw Link:** [`./apk/VaultLock.apk?raw=true`](./apk/VaultLock.apk?raw=true)
- **SHA-256 Checksum:** `8d388bd32251757046ccdbb71317e1a03965dc1a1271ee3471b4494fba1e8250`
- **GitHub Raw / Release URL Pattern (after pushing to GitHub):**
  - Raw File: `https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk`
  - Release Asset: `https://github.com/josephtanihana4-arch/Chime-134/releases/download/v4.0.0/VaultLock.apk`

---

## Key Features Compiled Into `VaultLock.apk`

### 1. One-Time Banking Habit Learning & Cross-Channel Blocking (Portals + Portal APKs)
- **Learns Once, Blocks Every Time:** The very first time a person interacts with any banking login portal, prepaid portal (such as **Chime**, **Netspend**, **Green Dot**, **GO2bank**, **Bluebird**), banking search query, or portal APK, VaultLock extracts both the canonical portal rule (e.g., `app.chime.com/login` or `portal.mybank.org/auth`) and the personal habit keyword (e.g., `chime`, `mybank`).
- **Cross-Channel Enforcement:** Once a banking habit is learned, **every subsequent repeat** of that same habit is blocked automatically across:
  - In-app **Safe Google Search** queries and URL navigation (`SafeGoogleSearchScreen.kt` + `WebBlockFilter.kt`)
  - Live **Website Banking Login Forms** (`@JavascriptInterface` DOM detector + `MutationObserver` catching `<input type="password">`, `user id`, `pin`, and financial login pages, including SPAs)
  - External browser links via **`LinkGuardActivity`** (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo)
  - Foreground & newly installed **Portal APKs** (`BlockerMonitorService.kt`, `PackageInstallReceiver.kt`, `BankingAppCatalog.kt`)
- **Non-Bank Apps & Research Stay Open:** Social media, games, Bluetooth tools, music players, Android OS updates, YouTube, Wikipedia, GitHub, and academic/`.edu`/`.gov` sites remain freely accessible.

### 2. Firebase Cloud Firestore & Google Sign-In Sync
- **Google Sign-In Gate:** Authenticates users via Jetpack **Credential Manager** (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption` auto-sign-in) and Firebase Authentication (`GoogleAuthScreen.kt`).
- **Real-Time Firestore Sync:** Stores user-scoped (`/users/{uid}/...`) documents across `learnedPortals`, `habitEvents`, and `deposits` (`VaultCloudRepository.kt`, `VaultCloudModels.kt`), automatically merging cloud-learned portals, habit keywords, and learned portal APKs back into device enforcement.
- **Zero-Trust Security Rules:** Deployed in `firestore.rules` (validated by `firebase-blueprint.json` and `firestore.test.js`), enforcing strict ownership, server timestamps, and field validation.

### 3. Built-In Google Search Bank Detector & DOM Form Shield
- **Live Google Search Engine:** Intercepts forbidden banking/prepaid searches and direct URLs both in the top search bar and inside Google search pages (`SafeGoogleSearchScreen.kt`).
- **Live Login-Form Inspection:** Injects a read-only DOM detector (`VaultHabitBridge`) on page load, form focus, submit, and DOM mutations to block unrecognized bank/credit-union login portals immediately.

### 4. Administrative Settings, Popup Window & Uninstaller Shield
- **Overlay & Device Admin Protection:** `BlockerMonitorService`, `OverlayShieldWindow`, and `BlockerDeviceAdminReceiver` project a real `WindowManager` shield over tamper-sensitive Android Settings, Device Admin deactivation, App Info, Force Stop, and popup/uninstaller dialogs while preserving Android Software Updates and Bluetooth pairing settings.
- **Sealed 2-Year Self-Lock & Dual Separate PINs:** Enforces distinct PBKDF2-salted **Vault Master PIN** and **Separate In-App PIN**, blocking app unlocks, shield deactivation, and uninstallation for the full 24-month cycle (`autoRelockEveryTwoYears`).

### 5. Cool Games & Focus Hub
- Redirects intercepted attempts to an offline reflex focus trainer and savings goal hub (`GamesAndGeminiHubScreen.kt`).

---

## Unified Source Architecture (32 Kotlin Files -> 1 APK)

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Auth gate, Navigation & UID-scoped ViewModel wiring
├── blocker/
│   ├── BlockedOverlayActivity.kt        # Full-screen block shield & redirection actions
│   ├── BlockerMonitorService.kt         # Foreground UsageStats monitor & APK habit cross-matcher
│   ├── BootCompletedReceiver.kt         # Re-arms protection automatically on device reboot
│   ├── LinkGuardActivity.kt             # External HTTP/HTTPS link interceptor & portal learner
│   ├── OverlayShieldWindow.kt           # Real WindowManager tamper/popup shield overlay
│   ├── PackageInstallReceiver.kt        # Real-time ACTION_PACKAGE_ADDED bank/portal APK guard
│   └── WebBlockFilter.kt                # URL, search query, habit term & DOM form analyzer
├── cloud/
│   ├── FirestoreErrorHandler.kt         # Structured Firestore error logging
│   ├── GoogleAuthScreen.kt              # Credential Manager Google Sign-In & auth flow
│   ├── VaultCloudModels.kt              # Firestore models & CloudUiState sealed states
│   └── VaultCloudRepository.kt          # User-scoped Firestore listeners & atomic mutations
├── data/
│   ├── catalog/BankingAppCatalog.kt     # Bank/prepaid/portal APK & system screen classifier
│   ├── db/                              # Room database, DAO, and entities
│   └── repository/VaultRepository.kt    # Unified local Room + Prefs + Cloud Firestore repository
├── security/
│   ├── BlockerDeviceAdminReceiver.kt    # DevicePolicyManager uninstall guard
│   ├── PinHasher.kt                     # Salted PBKDF2WithHmacSHA256 PIN hashing
│   ├── SecurityPrefs.kt                 # Dual-PIN, 2-year seal & learned habit persistence
│   └── SystemPermissionsHelper.kt       # Usage Access, Overlay & Device Admin checks
└── ui/
    ├── VaultViewModel.kt                # Lifecycle-aware state & two-tier cloud flow handling
    ├── components/PinComponents.kt      # PIN pad & dual-PIN modal dialogs
    ├── screens/                         # Dashboard, BlockedApps, SafeGoogleSearch, Security, Onboarding, Games
    └── theme/                           # Material 3 Dark/Gold/Emerald palette & typography
```

---

## Installation on Android

1. Download **[`apk/VaultLock.apk`](./apk/VaultLock.apk?raw=true)** on your Android device.
2. Open the downloaded APK and allow **Install unknown apps** when prompted.
3. Sign in with your Google account to enable Firebase Cloud Sync, set your **Vault Master PIN** and **Separate In-App PIN**, and grant **Usage Access**, **Display Over Other Apps**, and **Device Administrator**.

---

## Pushing to GitHub & Publishing the Single APK

```bash
git add README.md apk/VaultLock.apk
git commit -m "Package unified VaultLock v4.0 APK and update README.md"
git push -u origin main
```

To attach the APK as a GitHub Release asset:
1. Open **Releases → Draft a new release** in your GitHub repository.
2. Create tag `v4.0.0`, upload `apk/VaultLock.apk`, and click **Publish release**.

---

## Build & Verification Commands

```bash
# 1. Compile all 32 Kotlin files, resources, and Firebase config into one APK
gradle :app:assembleDebug
mkdir -p apk && cp app/build/outputs/apk/debug/app-debug.apk apk/VaultLock.apk

# 2. Run all Android JVM & Robolectric unit tests
gradle :app:testDebugUnitTest

# 3. Verify Cloud Firestore security rules against the local emulator
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
