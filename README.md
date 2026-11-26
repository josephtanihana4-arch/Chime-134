# VaultLock (v4.0)

**[⬇️ Direct Download: VaultLock.apk (v4.0 — 18.0 MiB)](./apk/VaultLock.apk?raw=true)** · **[Browse Unified APK](./apk/VaultLock.apk)**

**VaultLock** is a standalone Android financial self-lock, banking portal shield, and personal habit-learning application written in **Kotlin** and **Jetpack Compose**. It integrates **Firebase Authentication (Google Sign-In via Credential Manager)** and **Cloud Firestore** to securely sync learned banking login portals and habits (such as Chime and banking portals) across devices. 

VaultLock includes **no built-in browser**, accepting **any Play Store / third-party browser app** (`PackageManager.queryIntentActivities`) while running real-time OS-level protection and habit learning. All Kotlin source files, Room entities, Firebase services, Link Guard interceptors, and Material 3 resources are compiled and packaged into **one unified Android APK** (`apk/VaultLock.apk`).

---

## Single Unified APK Download

| Package | Version | Application ID | Size | Direct Download |
| :--- | :--- | :--- | :--- | :--- |
| **VaultLock.apk** | `4.0` (code `4`) | `com.aistudio.vaultlock.mkrxqp` | `18.0 MiB` (`18,852,611` bytes) | **[⬇️ Download VaultLock.apk](./apk/VaultLock.apk?raw=true)** |

- **Unified APK Path in Repository:** `apk/VaultLock.apk`
- **Direct Repo Raw Link:** [`./apk/VaultLock.apk?raw=true`](./apk/VaultLock.apk?raw=true)
- **SHA-256 Checksum:** `5666263f1f48754da298031cc211c5618ac116fdc637207fc1a4fa71008869cc`
- **GitHub Raw / Release URL Pattern (after pushing to GitHub):**
  - Raw File: `https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk`
  - Release Asset: `https://github.com/josephtanihana4-arch/Chime-134/releases/download/v4.0.0/VaultLock.apk`

---

## Key Features Compiled Into `VaultLock.apk`

### 1. Any Play Store Third-Party Browser APK Accepted (Zero Built-In Browser)
- **Universal Dynamic Browser Discovery:** `DeviceAppScanner.getInstalledThirdPartyBrowsers` uses Android `PackageManager.queryIntentActivities` (`ACTION_VIEW` for `http`/`https` with `CATEGORY_BROWSABLE`) to discover **any** installed Play Store or third-party browser APK on the device (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, Via, Tor, Cromite, etc.) with no hardcoded cap or locked browsers.
- **Link Guard (`ROLE_BROWSER` + `LinkGuardActivity`)**: Screens external HTTP/HTTPS links and Safe Launcher inputs locally before forwarding safe traffic to the user's preferred Play Store browser or the Android browser chooser.

### 2. One-Time Banking Habit Learning & Cross-Channel Blocking (Portals + Portal APKs)
- **Learns Once, Blocks Every Time (100% On-Device):** The very first time a person visits or enters a banking login portal, prepaid portal (such as **Chime**, **Netspend**, **Green Dot**, **GO2bank**, **Bluebird**), banking search query, or portal APK, VaultLock persists the canonical portal rule (e.g., `app.chime.com/login` or `portal.mybank.org/auth`) and personal habit keyword locally in `SecurityPrefs` and Room (`VaultRepository`).
- **Cross-Channel Enforcement:** Every subsequent repeat of that learned banking habit is blocked automatically across:
  - External browser links intercepted via **`LinkGuardActivity`**
  - Safe URL/query screening in **`BlockedAppsScreen`** before launching any Play Store browser
  - Foreground & newly installed **Portal APKs** (`BlockerMonitorService.kt`, `PackageInstallReceiver.kt`, `BankingAppCatalog.kt`)
- **Third-Party Browsers & Non-Bank Apps Stay Open:** All discovered Play Store third-party browsers, social media, games, Bluetooth tools, music players, Android OS updates, YouTube, Wikipedia, GitHub, and academic/`.edu`/`.gov` sites remain freely accessible.

### 3. Administrative Settings, Popup Window & Uninstaller Shield
- **Overlay & Device Admin Protection:** `BlockerMonitorService`, `OverlayShieldWindow`, and `BlockerDeviceAdminReceiver` project a real `WindowManager` shield over tamper-sensitive Android Settings, Device Admin deactivation, App Info, Force Stop, and popup/uninstaller dialogs while preserving Android Software Updates and Bluetooth pairing settings.
- **Sealed 2-Year Self-Lock & Dual Separate PINs:** Enforces distinct PBKDF2-salted **Vault Master PIN** and **Separate In-App PIN**, blocking app unlocks, shield deactivation, and uninstallation for the full 24-month cycle (`autoRelockEveryTwoYears`).

### 4. Cool Games & Focus Hub
- Redirects intercepted attempts to an offline reflex focus trainer and memory grid (`GamesAndGeminiHubScreen.kt`) with a quick button to launch any Play Store browser.

---

## Unified Source Architecture (27 Kotlin Files -> 1 APK)

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Navigation & local ViewModel wiring
├── blocker/
│   ├── BlockedOverlayActivity.kt        # Full-screen block shield & external browser redirect
│   ├── BlockerMonitorService.kt         # Foreground UsageStats monitor & APK habit cross-matcher
│   ├── BootCompletedReceiver.kt         # Re-arms protection automatically on device reboot
│   ├── LinkGuardActivity.kt             # External HTTP/HTTPS link guard -> Play Store browser forwarder
│   ├── OverlayShieldWindow.kt           # Real WindowManager tamper/popup shield overlay
│   ├── PackageInstallReceiver.kt        # Real-time ACTION_PACKAGE_ADDED bank/portal APK guard
│   └── WebBlockFilter.kt                # URL, search query & banking habit analyzer
├── data/
│   ├── catalog/BankingAppCatalog.kt     # Bank/prepaid/portal APK & dynamic browser scanner
│   ├── db/                              # Room database, DAO, and entities
│   └── repository/VaultRepository.kt    # Unified local Room & SecurityPrefs repository
├── security/
│   ├── BlockerDeviceAdminReceiver.kt    # DevicePolicyManager uninstall guard
│   ├── PinHasher.kt                     # Salted PBKDF2WithHmacSHA256 PIN hashing
│   ├── SecurityPrefs.kt                 # Dual-PIN, 2-year seal, preferred browser & habit storage
│   └── SystemPermissionsHelper.kt       # Usage Access, Overlay, Device Admin & third-party browser launcher
└── ui/
    ├── VaultViewModel.kt                # Lifecycle-aware state & external browser screening
    ├── components/PinComponents.kt      # PIN pad & dual-PIN modal dialogs
    ├── screens/                         # Dashboard, BlockedApps, Security, Onboarding, Games
    └── theme/                           # Material 3 Dark/Gold/Emerald palette & typography
```

---

## Installation on Android

1. Download **[`apk/VaultLock.apk`](./apk/VaultLock.apk?raw=true)** on your Android device.
2. Open the downloaded APK and allow **Install unknown apps** when prompted.
3. Set your **Vault Master PIN** and **Separate In-App PIN**, grant **Usage Access**, **Display Over Other Apps**, and **Device Administrator**, and optionally set VaultLock as **Link Guard** while browsing with any Play Store browser APK.

---

## Build & Verification Commands

```bash
# 1. Compile all Kotlin files and resources into one APK
gradle :app:assembleDebug
mkdir -p apk && cp app/build/outputs/apk/debug/app-debug.apk apk/VaultLock.apk

# 2. Run all Android JVM & Robolectric unit tests
gradle :app:testDebugUnitTest
```
