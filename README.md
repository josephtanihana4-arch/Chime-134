# VaultLock (v4.0)

**[⬇️ Direct Download: VaultLock.apk (v4.0 — 27.2 MiB)](./apk/VaultLock.apk?raw=true)** · **[Browse Unified APK](./apk/VaultLock.apk)**

**VaultLock** is a standalone Android financial self-lock, banking portal shield, and personal habit-learning application written in **Kotlin** and **Jetpack Compose**. It integrates **Firebase Authentication (Google Sign-In via Credential Manager)** and **Cloud Firestore** to securely sync learned banking login portals and habits (such as Chime and banking portals) across devices. 

VaultLock includes **no built-in browser** and uses **no DNS interception or VPS/VPN**, accepting **any Play Store / third-party browser app** (`PackageManager.queryIntentActivities`) while exploring real banking institutions and login portals on the internet and running real-time OS-level protection and habit learning. All 29 Kotlin source files, Room entities, Firebase services, Link Guard interceptors, bundled visual guide artwork, and Material 3 resources are compiled and packaged into **one unified Android APK** (`apk/VaultLock.apk`).

---

## Single Unified APK Download

| Package | Version | Application ID | Size | Direct Download |
| :--- | :--- | :--- | :--- | :--- |
| **VaultLock.apk** | `4.0` (code `4`) | `com.aistudio.vaultlock.mkrxqp` | `28.8 MiB` (`28,847,542` bytes) | **[⬇️ Download VaultLock.apk](./apk/VaultLock.apk?raw=true)** |

- **Unified APK Path in Repository:** `apk/VaultLock.apk`
- **Direct Repo Raw Link:** [`./apk/VaultLock.apk?raw=true`](./apk/VaultLock.apk?raw=true)
- **SHA-256 Checksum:** `115debe895a7f4736339ea08448eddeaf5a763261a3a28ae160203e4b0300e3e`
- **GitHub Raw / Release URL Pattern (after pushing to GitHub):**
  - Raw File: `https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk`
  - Release Asset: `https://github.com/josephtanihana4-arch/Chime-134/releases/download/v4.0.0/VaultLock.apk`

---

## Visual Guide (Pictures Bundled Inside `VaultLock.apk`)

These illustrated guide graphics are compiled directly inside `VaultLock.apk` (`res/drawable/img_guide_*.jpg`) and viewable in-app under **Security → Visual App & README Guide**:

### Step 1: 4-Layer OS Shield & Dual-PIN 2-Year Lock Setup
![VaultLock 4-Step Setup & 2-Year Shield Guide](./app/src/main/res/drawable/img_guide_setup_shield.jpg)
1. **Dual 6-Digit PINs:** Set a **Vault Master PIN** and a different **Separate In-App PIN**. Unlocking locked banks or making the shield inactive is blocked for the full 2-year unit.
2. **Usage Access & Display Over Other Apps:** Enables `BlockerMonitorService` and `OverlayShieldWindow` to block restricted banking apps, tamper-sensitive Android Settings, and uninstaller dialogs while keeping Software Updates & Bluetooth open.
3. **Device Admin Shield:** Prevents casual uninstallation during the active 2-year commitment starting on your month-start savings date.

### Step 2: Live Internet Bank Explorer & Play Store Third-Party Browser Routing
![Live Internet Bank Explorer & Third-Party Browser Guide](./app/src/main/res/drawable/img_guide_internet_explorer.jpg)
- **Live Internet Discovery (Zero DNS / Zero VPS):** Queries **FDIC BankFind**, **Wikidata Global Financial SPARQL**, **DuckDuckGo**, and live HTTPS HTML login-form probing to explore global banks, credit unions, **Chime**, and Chime partner banks (**Stride Bank**, **The Bancorp Bank**).
- **Blocked in Listen & Safe Third-Party Browsers:** All discovered domains are stored in Room (`forbidden_sites`) and enforced across `LinkGuardActivity`, background clipboard listening, and any installed Play Store third-party browser APK (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, etc.).

### Step 3: Zero-Paste Clipboard Listener & 1-Time Banking Habit Learning
![Zero-Paste Clipboard Listener & 1-Time Habit Learning Guide](./app/src/main/res/drawable/img_guide_habit_learning.jpg)
- **Automatic Clipboard & Link Learning:** Copying or opening an unfamiliar bank login link once causes `BlockerMonitorService` / `LinkGuardActivity` to inspect it, add the portal and habit keyword permanently to Room + SecurityPrefs, and block every future repeat across browsers and newly installed portal APKs—with optional **Firebase Google Sign-In + Firestore** sync.

---

## Key Features Compiled Into `VaultLock.apk`

### 1. Live Internet Bank Explorer & Forbidden Bank Sites Listing (No DNS / No VPS)
- **Real Internet Bank Discovery (`InternetBankExplorer.kt`)**: Queries real public financial registries over HTTPS (`HttpURLConnection`)—including the **FDIC BankFind Suite API**, **Wikidata Global Financial Institutions SPARQL**, **DuckDuckGo Official Site API**, and live HTTPS HTML `<title>` / `<input type="password">` portal probing—to explore global banks, credit unions, **Chime**, and Chime partner banks (**Stride Bank**, **The Bancorp Bank**).
- **Persistent Room `forbidden_sites` Listing (`ForbiddenSiteEntity`)**: Combines the pre-indexed `GlobalBankDirectory`, paginated internet-discovered institutions, auto-learned portals, and universal `.bank` / `.creditunion` & login-portal pattern matching, and enforces every rule in real time across `LinkGuardActivity`, `BlockerMonitorService` (background clipboard listener + foreground app monitor), and Play Store third-party browser forwarding (`BLOCKED IN LISTEN`).

### 2. Phone App Uninstaller Manager (Real Android OS Uninstallation)
- **Clean Uninstallation of Any Phone App (`SystemPermissionsHelper.kt`)**: Provides a dedicated uninstall button on installed applications under the **Banks** tab, launching the native Android OS package uninstaller (`Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))`) to allow cleaning up any app on the phone (banking or non-banking) with 100% real Android OS integration and zero simulation.

### 3. Any Play Store Third-Party Browser APK Accepted (Zero Built-In Browser)
- **Universal Dynamic Browser Discovery:** `DeviceAppScanner.getInstalledThirdPartyBrowsers` uses Android `PackageManager.queryIntentActivities` (`ACTION_VIEW` for `http`/`https` with `CATEGORY_BROWSABLE`) to discover **any** installed Play Store or third-party browser APK on the device (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, Via, Tor, Cromite, etc.) with no hardcoded cap or locked browsers.
- **Link Guard (`ROLE_BROWSER` + `LinkGuardActivity`)**: Screens external HTTP/HTTPS links and Safe Launcher inputs against the Forbidden Sites listing and live HTTPS portal probe before forwarding safe traffic to the user's preferred Play Store browser or the Android browser chooser.

### 4. Automatic Zero-Manual-Pasting Clipboard & Portal Auto-Learning
- **Zero Manual Pasting Required:** `BlockerMonitorService` listens to system clipboard changes (`OnPrimaryClipChangedListener` + polling fallback) in the background. Whenever any banking login link, prepaid portal (such as **Chime**, **Netspend**, etc.), or bank reference is copied from any app (SMS, WhatsApp, email, or browser), VaultLock checks it against `forbidden_sites` and live internet signals, permanently learns it into Room & SecurityPrefs, and blocks it immediately without requiring manual pasting.
- **Cross-Channel Enforcement:** Every subsequent repeat of that learned banking habit is blocked automatically across external browser link interception (`LinkGuardActivity`), third-party browser URL checks, and foreground/newly installed portal APKs, with secure sync to Cloud Firestore when signed in via Google.

### 5. Administrative Settings, Popup Window & Uninstaller Shield
- **Overlay & Device Admin Protection:** `BlockerMonitorService`, `OverlayShieldWindow`, and `BlockerDeviceAdminReceiver` project a real `WindowManager` shield over tamper-sensitive Android Settings, Device Admin deactivation, App Info, Force Stop, and popup/uninstaller dialogs while preserving Android Software Updates and Bluetooth pairing settings.
- **Sealed 2-Year Self-Lock & Dual Separate PINs:** Enforces distinct PBKDF2-salted **Vault Master PIN** and **Separate In-App PIN**, blocking app unlocks, shield deactivation, and uninstallation for the full 24-month cycle (`autoRelockEveryTwoYears`).

### 6. Cool Games & Focus Hub
- Redirects intercepted attempts to an offline reflex focus trainer and memory grid (`GamesAndGeminiHubScreen.kt`) with a quick button to launch any Play Store browser.

---

## Unified Source & Resource Architecture (29 Kotlin Files + Guide Artwork -> 1 APK)

```text
app/src/main/
├── java/com/example/
│   ├── MainActivity.kt                      # Navigation & local ViewModel wiring
│   ├── blocker/
│   │   ├── BlockedOverlayActivity.kt        # Full-screen block shield & external browser redirect
│   │   ├── BlockerMonitorService.kt         # Foreground UsageStats monitor, clipboard listener & APK cross-matcher
│   │   ├── BootCompletedReceiver.kt         # Re-arms protection automatically on device reboot
│   │   ├── LinkGuardActivity.kt             # External HTTP/HTTPS link guard -> live probe -> Play Store browser forwarder
│   │   ├── OverlayShieldWindow.kt           # Real WindowManager tamper/popup shield overlay
│   │   ├── PackageInstallReceiver.kt        # Real-time ACTION_PACKAGE_ADDED bank/portal APK guard
│   │   └── WebBlockFilter.kt                # URL, search query, DOM signal & banking habit analyzer
│   ├── data/
│   │   ├── catalog/
│   │   │   ├── BankingAppCatalog.kt         # Bank/prepaid/portal APK & dynamic browser scanner
│   │   │   └── GlobalBankDirectory.kt       # Pre-indexed global banks, Chime & partner bank directory
│   │   ├── db/                              # Room database (v2 migration), DAO, BlockedApp & ForbiddenSite entities
│   │   ├── network/InternetBankExplorer.kt  # Live FDIC, Wikidata, DuckDuckGo & HTTPS HTML portal explorer
│   │   └── repository/VaultRepository.kt    # Unified Room, Forbidden Sites, SecurityPrefs & Firestore repository
│   ├── security/
│   │   ├── BlockerDeviceAdminReceiver.kt    # DevicePolicyManager uninstall guard
│   │   ├── PinHasher.kt                     # Salted PBKDF2WithHmacSHA256 PIN hashing
│   │   ├── SecurityPrefs.kt                 # Dual-PIN, 2-year seal, preferred browser & habit storage
│   │   └── SystemPermissionsHelper.kt       # Usage Access, Overlay, Device Admin & third-party browser launcher
│   └── ui/
│       ├── VaultViewModel.kt                # Lifecycle-aware state & external browser screening
│       ├── components/PinComponents.kt      # PIN pad & dual-PIN modal dialogs
│       ├── screens/                         # Dashboard, BlockedApps, Security (+ Visual Guide), Onboarding, Games
│       └── theme/                           # Material 3 Dark/Gold/Emerald palette & typography
└── res/drawable/
    ├── img_vault_banner.jpg                 # Vault dashboard hero artwork
    ├── img_guide_setup_shield.jpg           # Guide Pic 1: 4-step setup & 2-year shield (also in README)
    ├── img_guide_internet_explorer.jpg      # Guide Pic 2: Internet bank explorer & 3P browser flow (also in README)
    └── img_guide_habit_learning.jpg         # Guide Pic 3: Clipboard listener & 1-time habit lock (also in README)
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
