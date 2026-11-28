# VaultLock (v4.2)

**[⬇️ Direct Download: VaultLock.apk (v4.2 — 27.2 MiB)](./apk/VaultLock.apk?raw=true)** · **[Browse Unified APK](./apk/VaultLock.apk)**

**VaultLock** is a standalone Android financial self-lock, 24/7 all-banking website blocker, 2-year savings tracker, and personal habit-learning application written in **Kotlin** and **Jetpack Compose**. It integrates **Firebase Authentication (Google Sign-In via Credential Manager)** and **Cloud Firestore** to securely sync learned banking login portals and habits (such as Chime and banking portals) across devices. 

VaultLock includes **no built-in browser** and enforces banking website blocks in **third-party browsers (Google Chrome, Samsung Internet, Firefox, Edge, Opera, etc.)** with zero simulation using a **Zero-Slowdown DNS-Only Local VPN (`10.111.222.2/32`)** (so mobile data and Wi-Fi run natively at full speed while blocked banking domains resolve locally to `127.0.0.1`), an **RCS & Carrier Messaging Split-Tunnel Bypass (`VpnService.Builder.addDisallowedApplication`)** ensuring Google Messages, Samsung Messages, and RCS chat never get blocked or disconnected, native uninstallation and installation support across **Google Play Store (`com.android.vending`)** and **Samsung Galaxy Store (`com.sec.android.app.samsungapps`)** allowing you to install, update, and uninstall apps freely, **Android Browser Link Guard access (`ROLE_BROWSER`)**, a real **`127.0.0.1` 24/7 all-banking hosts blocklist** (`vaultlock_24_7_banking_hosts.txt`), and a persistent **`JobScheduler` 24/7 watchdog**. All 33 Kotlin source files, Room entities, Firebase services, DNS-only VPN tunnel, Link Guard interceptors, 24/7 hosts engine, bundled visual guide artwork, and Material 3 resources are compiled and packaged into **one unified Android APK** (`apk/VaultLock.apk`).

---

## Single Unified APK Download

| Package | Version | Application ID | Size | Direct Download |
| :--- | :--- | :--- | :--- | :--- |
| **VaultLock.apk** | `4.2` (code `6`) | `com.aistudio.vaultlock.mkrxqp` | `27.2 MiB` (`28,503,360` bytes) | **[⬇️ Download VaultLock.apk](./apk/VaultLock.apk?raw=true)** |

- **Unified APK Path in Repository:** `apk/VaultLock.apk`
- **Direct Repo Raw Link:** [`./apk/VaultLock.apk?raw=true`](./apk/VaultLock.apk?raw=true)
- **SHA-256 Checksum:** `de3dc911bd6e8af82d4def9074bf4a37d2a963c1fe81904c2cbd85edccc83622`
- **GitHub Raw / Release URL Pattern (after pushing to GitHub):**
  - Raw File: `https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk`
  - Release Asset: `https://github.com/josephtanihana4-arch/Chime-134/releases/download/v4.2.0/VaultLock.apk`

---

## Visual Guide (Pictures Bundled Inside `VaultLock.apk`)

These illustrated guide graphics are compiled directly inside `VaultLock.apk` (`res/drawable/img_guide_*.jpg`) and viewable in-app under **Security → Visual App & README Guide**:

### Step 1: 4-Layer OS Shield & Dual-PIN 2-Year Lock Setup
![VaultLock 4-Step Setup & 2-Year Shield Guide](./app/src/main/res/drawable/img_guide_setup_shield.jpg)
1. **Dual 6-Digit PINs:** Set a **Vault Master PIN** and a different **Separate In-App PIN**. Unlocking locked banks or making the shield inactive is blocked for the full 2-year unit.
2. **Usage Access, Display Over Other Apps & Browser Link Guard Access:** Enables `BlockerMonitorService`, `OverlayShieldWindow`, and `LinkGuardActivity` (`ROLE_BROWSER`) to block restricted banking apps, shared/clicked bank portals, tamper-sensitive Android Settings, and uninstaller dialogs while keeping Software Updates & Bluetooth open.
3. **Device Admin Shield:** Prevents casual uninstallation during the active 2-year commitment starting on your month-start saving date.

### Step 2: Live Internet Bank Explorer, DNS-Only VPN & Play Store Browser Routing
![Live Internet Bank Explorer & Third-Party Browser Guide](./app/src/main/res/drawable/img_guide_internet_explorer.jpg)
- **Live Internet Discovery (Zero Proxy / Zero VPS):** Queries **FDIC BankFind**, **Wikidata Global Financial SPARQL**, **DuckDuckGo**, and live HTTPS HTML login-form probing to explore global banks, credit unions, **Chime**, and Chime partner banks (**Stride Bank**, **The Bancorp Bank**).
- **Zero-Slowdown DNS-Only VPN & Third-Party Browsers:** All discovered domains are stored in Room (`forbidden_sites`) and enforced across `BankingDnsVpnService` (`/32` DNS-only tunnel keeping Wi-Fi & mobile data at full native speed), `LinkGuardActivity` (`ACTION_VIEW` & `ACTION_SEND`), background clipboard listening, and any installed Play Store third-party browser APK.

### Step 3: Zero-Paste Clipboard Listener & 1-Time Banking Habit Learning
![Zero-Paste Clipboard Listener & 1-Time Habit Learning Guide](./app/src/main/res/drawable/img_guide_habit_learning.jpg)
- **Automatic Clipboard & Link Learning:** Copying, sharing, or opening an unfamiliar bank login link once causes `BlockerMonitorService` / `LinkGuardActivity` to inspect it, add the portal and habit keyword permanently to Room + SecurityPrefs, and block every future repeat across browsers and newly installed portal APKs—with optional **Firebase Google Sign-In + Firestore** sync.

---

## Key Features Compiled Into `VaultLock.apk`

### 1. Live Internet Bank Explorer & Forbidden Bank Sites Listing (Zero VPS)
- **Real Internet Bank Discovery (`InternetBankExplorer.kt`)**: Queries real public financial registries over HTTPS (`HttpURLConnection`)—including the **FDIC BankFind Suite API**, **Wikidata Global Financial Institutions SPARQL**, **DuckDuckGo Official Site API**, and live HTTPS HTML `<title>` / `<input type="password">` portal probing—to explore global banks, credit unions, **Chime**, and Chime partner banks (**Stride Bank**, **The Bancorp Bank**).
- **Persistent Room `forbidden_sites` Listing (`ForbiddenSiteEntity`)**: Combines the pre-indexed `GlobalBankDirectory`, paginated internet-discovered institutions, auto-learned portals, and universal `.bank` / `.creditunion` & login-portal pattern matching, and enforces every rule in real time across `BankingDnsVpnService`, `LinkGuardActivity`, `BlockerMonitorService` (background clipboard listener + foreground app monitor), and Play Store third-party browser forwarding (`BLOCKED IN LISTEN`).

### 2. Browser Access & Any Play Store Third-Party Browser Guard (Zero Built-In Browser)
- **Dashboard & Banks Browser Link Guard Access (`ROLE_BROWSER`)**: Directly prompts the user via Android `RoleManager.ROLE_BROWSER` (`VaultDashboardScreen.kt` & `BlockedAppsScreen.kt`) to grant VaultLock Link Guard access for incoming HTTP/HTTPS links and browser `ACTION_SEND` shared URLs (`EXTRA_TEXT`), screening banking portals before forwarding safe traffic.
- **Universal Dynamic Browser Discovery (`DeviceAppScanner.getInstalledThirdPartyBrowsers`)**: Uses Android `PackageManager.queryIntentActivities` (`ACTION_VIEW` for `http`/`https` with `CATEGORY_BROWSABLE`) to discover and keep **any** installed Play Store or third-party browser APK open and accessible (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, Via, Tor, Cromite, etc.) with zero simulation.

### 3. 2-Year Month-Start Savings & Unlock Month Tracker
- **Month-Start Saving Date to Month 24 Unlock (`VaultDashboardScreen.kt` & `VaultRepository.kt`)**: Displays the exact saving start date (`lockStartMillis`), live current month (`M1/24` through `M24/24`), 8-quarter progress grid (`Y1 Q1`–`Y2 Q4`), and target **Unlock Month (Month 24)**.
- **Real Room Monthly Savings Ledger (`SavingsDepositEntity`)**: Allows logging and managing monthly USD savings deposits tagged by month (`1..24`) while banking apps and portals remain locked until the 2-year unlock month completes.

### 4. Real OS App Uninstaller, Play Store & Samsung Galaxy Store Support (Zero Simulation)
- **Uninstall, Install & Update in Google Play Store & Samsung Galaxy Store**: Google Play Store (`com.android.vending`) and Samsung Galaxy Store (`com.sec.android.app.samsungapps`) are fully enabled to install new apps, update existing apps, and uninstall apps directly from store pages with 100% native Android OS execution and zero simulation.
- **Universal Native Uninstaller (`SystemPermissionsHelper.createUninstallAppIntent`)**: The system uninstaller (`com.google.android.packageinstaller`, `com.android.packageinstaller`, `com.samsung.android.packageinstaller`) is completely unobstructed, allowing you to uninstall any app from your home screen, app drawer, app store, or VaultLock's built-in **Apps & Uninstall** phone-wide picker (`InstalledAppsPickerDialog`).

### 5. Automatic Zero-Manual-Pasting Clipboard & Portal Auto-Learning
- **Zero Manual Pasting Required:** `BlockerMonitorService` listens to system clipboard changes (`OnPrimaryClipChangedListener` + polling fallback) in the background. Whenever any banking login link, prepaid portal (such as **Chime**, **Netspend**, etc.), or bank reference is copied from any app (SMS, WhatsApp, email, or browser), VaultLock checks it against `forbidden_sites` and live internet signals, permanently learns it into Room & SecurityPrefs, and blocks it immediately without requiring manual pasting.
- **Cross-Channel Enforcement:** Every subsequent repeat of that learned banking habit is blocked automatically across external browser link interception (`LinkGuardActivity`), browser-shared `ACTION_SEND` links, third-party browser URL checks, and foreground/newly installed portal APKs, with secure sync to Cloud Firestore when signed in via Google.

### 6. Administrative Settings, Popup Window & Tamper Shield
- **Overlay & Device Admin Protection:** `BlockerMonitorService`, `OverlayShieldWindow`, and `BlockerDeviceAdminReceiver` project a real `WindowManager` shield over tamper-sensitive Android Settings (Device Admin deactivation, Force Stop, Clear Data, Time Manipulation, and Reset) while preserving Android Software Updates, Bluetooth pairing settings, and full app management in Google Play Store and Samsung Galaxy Store.
- **Sealed 2-Year Self-Lock & Dual Separate PINs:** Enforces distinct PBKDF2-salted **Vault Master PIN** and **Separate In-App PIN**, blocking app unlocks, shield deactivation, and uninstallation for the full 24-month cycle (`autoRelockEveryTwoYears`).

### 7. 24/7 All-Banking `127.0.0.1` Hosts Blocker & Persistent Watchdog Daemon
- **Modified 24/7 Hosts Blocklist (`BankingHostsBlockerEngine.kt`)**: Adapts the classic `127.0.0.1` domain + `www.` hosts-file blocker pattern for **all banking websites** (aggregating `WebBlockFilter`, `GlobalBankDirectory`, Room `forbidden_sites`, learned portals, and custom URLs) and modifies it to run **24/7 nonstop (`00:00–23:59`)** with **zero 9 AM–5 PM restriction and zero off-hours unblocking**.
- **Real Local Hosts File & SAF Export**: Automatically generates and synchronizes `vaultlock_24_7_banking_hosts.txt` in app storage on startup, service ticks, and rule updates, with in-app inspection (**View 127.0.0.1**), manual **Sync 24/7**, and zero-permission Storage Access Framework **Export `.hosts`** (`ActivityResultContracts.CreateDocument`).
- **24/7 Watchdog & Battery Doze Guard (`BlockerWatchdogJobService.kt` & `BootCompletedReceiver.kt`)**: Combines a persisted 15-minute `JobScheduler` watchdog, `AlarmManager.setAndAllowWhileIdle` task-removal restart recovery, `LOCKED_BOOT_COMPLETED` / `TIME_SET` / `TIMEZONE_CHANGED` receivers, real `last24x7HeartbeatMillis` tracking, and a direct **24/7 Unrestricted Battery (Doze Guard)** shortcut (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).

### 8. Zero-Slowdown DNS-Only Local VPN & RCS Carrier Split-Tunnel Bypass
- **Zero Data & Wi-Fi Speed Impact (`BankingDnsVpnService.kt`)**: Establishes an `android.net.VpnService` interface (`10.111.222.1/32`, DNS `10.111.222.2`) routing **only `10.111.222.2/32`** through TUN—with **no `0.0.0.0/0` catch-all route** and `setMetered(false)`—so 100% of cellular mobile data and Wi-Fi HTTP/HTTPS/QUIC/media traffic runs natively at full kernel speed.
- **RCS Chat & Messaging Split-Tunnel Bypass (`builder.addDisallowedApplication`)**: Excludes Google Messages (`com.google.android.apps.messaging`), Google Carrier Services / IMS (`com.google.android.ims`), Samsung Messages (`com.samsung.android.messaging`), default SMS handlers, and telephony providers completely from the VPN tunnel. Outgoing and incoming RCS messages, chat features, SIM authentication with Google Jibe and carrier IMS servers bypass the VPN directly over cellular data and Wi-Fi, completely preventing the "Connecting..." state or blocked message sending in Elk Grove, CA and worldwide.
- **RCS & Carrier Domain Whitelist**: Whitelists `rcs.telephony.goog`, `3gppnetwork.org`, `jibe.google.com`, `messages.google.com`, and carrier MMS/RCS endpoints in `DnsPacketCodec` and `WebBlockFilter`, guaranteeing messaging endpoints are never intercepted.
- **Real RFC 1035 DNS Blocker for Third-Party Browsers (`DnsPacketCodec.kt`)**: Parses incoming UDP/53 DNS queries on-device, resolves blocked banking domains in Chrome, Samsung Internet, Edge, etc. directly to **`127.0.0.1` (`A`)**, **`::1` (`AAAA`)**, and **`NODATA` (`HTTPS`/`SVCB`)** with valid IPv4 & UDP pseudo-header checksums in microseconds, and forwards safe general queries concurrently over `protect()`ed UDP sockets to live Wi-Fi/Cellular upstream DNS servers discovered via `ConnectivityManager`.
- **Auto-Recovery & Live Telemetry**: Tracks real `vpnDnsQueriesBlocked`, `vpnDnsQueriesHandled`, and `lastBlockedDnsDomain` in `SecurityPrefs` and automatically re-arms alongside `BlockerMonitorService`, `BlockerWatchdogJobService`, and `BootCompletedReceiver`.

### 9. Cool Games & Focus Hub
- Redirects intercepted attempts to an offline reflex focus trainer and memory grid (`GamesAndGeminiHubScreen.kt`) with a quick button to launch any Play Store browser.

---

## Unified Source & Resource Architecture (33 Kotlin Files + Guide Artwork -> 1 APK)

```text
app/src/main/
├── java/com/example/
│   ├── MainActivity.kt                      # Navigation, VPN consent & local ViewModel wiring
│   ├── blocker/
│   │   ├── BankingDnsVpnService.kt          # Zero-slowdown /32 DNS-only VpnService (full Wi-Fi/Data speed)
│   │   ├── BankingHostsBlockerEngine.kt     # 24/7 all-banking 127.0.0.1 hosts blocklist builder & matcher
│   │   ├── BlockedOverlayActivity.kt        # Full-screen block shield & external browser redirect
│   │   ├── BlockerMonitorService.kt         # Foreground UsageStats monitor, clipboard listener & 24/7 hosts heartbeat
│   │   ├── BlockerWatchdogJobService.kt     # Persisted 15-min JobScheduler watchdog & restart alarm scheduler
│   │   ├── BootCompletedReceiver.kt         # Re-arms protection & DNS VPN on boot, time change & alarm restart
│   │   ├── DnsPacketCodec.kt                # Real RFC 1035 DNS parser/responder & IPv4/UDP checksum codec
│   │   ├── LinkGuardActivity.kt             # External HTTP/HTTPS link guard -> 24/7 hosts check -> Play Store browser forwarder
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
