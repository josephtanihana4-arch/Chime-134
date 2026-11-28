# VaultLock — All-Files-in-One Native Android APK (`README.md`)

VaultLock is a complete, self-contained native Android application where **every project file across the entire repository—Android Kotlin/Compose sources, Robolectric unit tests, XML/image/font resources, iOS Swift codebase, Xcode project, Gradle build configs, Firebase config/rules, automation scripts, and documentation (`README.md`)—is converted and bundled directly into one single unified APK (`apk/VaultLock.apk`)**.

It enforces a strict 2-year self-commitment lock across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and AI building apps/websites, a recurring 6-month lock unit across CalABLE and government ABLE/savings apps and websites, and a strict Phone Settings lockdown blocking Factory Reset and App Reset/Clear Data while keeping Bluetooth Settings and OS Software Update Settings open forever—with real Android OS enforcement and zero simulation.

---

## 📦 Unified APK Package & Installation Links

### Package Install Links
- **Direct APK Install Link (Repo File)**: [Download & Install VaultLock.apk](./apk/VaultLock.apk)
- **Mobile Installer Web Portal**: [Open Mobile Installer Portal](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)
- **Shared Mobile Web Link**: [Open Shared Installer Portal](https://ais-pre-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)
- **GitHub Raw Install Link**: [Download VaultLock.apk from GitHub](https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk)

### Package Specifications
| Property | Value |
| :--- | :--- |
| **Package / Application ID** | `com.aistudio.vaultlock.mkrxqp` |
| **Version** | `4.0` (`versionCode = 4`) |
| **Target OS** | Android 7.0+ (API 24 to API 36) |
| **APK File Location** | `apk/VaultLock.apk` |
| **Embedded Codebase** | **104 project files** converted & bundled in `assets/source_code/` |
| **Embedded Bundle Manifest** | `assets/source_code/CODE_CATALOG.json` & `CODE_MANIFEST.txt` (SHA-256 verified per file) |
| **2.5 GB Download Store** | **2,560 MB (2.50 GB)** on-device download, URL fetch, file import & codebase store (`code_vault_2_5gb/` + real `StatFs`) |
| **Signature Scheme** | APK Signature Scheme v2 Verified |

Verify the APK checksum anytime from the project root:
```bash
sha256sum apk/VaultLock.apk
/opt/android/sdk/build-tools/36.0.0/apksigner verify --verbose apk/VaultLock.apk
```

---

## 🚀 How to Install on Your Phone

### Method 1: Direct Download via Mobile Browser (Easiest)
1. On your phone, open the **[VaultLock Mobile Installer](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)**.
2. Tap **Download Android Package (VaultLock.apk)**.
3. Tap the downloaded file from your notification bar or Downloads folder to install.

### Method 2: Download from AI Studio to Computer
1. In the left file explorer sidebar in AI Studio, expand the **`apk/`** folder.
2. Right-click **`VaultLock.apk`** and select **Download**.
3. Transfer the file to your phone using USB, Google Drive, or Bluetooth.

---

## ⚠️ Troubleshooting Phone Installation Errors

### 1. "Blocked by Play Protect"
Because VaultLock implements genuine Device Administration (`DevicePolicyManager`) and window overlay shields to lock banking apps and prevent self-uninstallation, Google Play Protect will show a warning for sideloaded developer APKs.
- **Fix**: On the warning dialog, tap **More details** (small down arrow or link), then tap **Install anyway**. Do not tap "OK" or "Got it".

### 2. "App not installed as package conflicts with an existing package"
This occurs if a previous build or test version of VaultLock is already installed on your device with a different signing key or version.
- **Fix**:
  1. Go to your phone's **Settings &rarr; Apps &rarr; VaultLock**.
  2. Tap **Uninstall** (if Device Admin is active, deactivate it first in *Settings &rarr; Security &rarr; Device admin apps*).
  3. Open `VaultLock.apk` and tap **Install**.

### 3. "Install unknown apps" Permission
If your browser or file manager prompts that it is not allowed to install apps:
- **Fix**: Tap **Settings** on the prompt &rarr; toggle ON **Allow from this source** &rarr; press Back &rarr; tap **Install**.

### 4. ADB Command Line Installation
```bash
adb install -r -d apk/VaultLock.apk
adb shell monkey -p com.aistudio.vaultlock.mkrxqp -c android.intent.category.LAUNCHER 1
```

---

## 🌟 All Files Converted into One APK (`assets/source_code/`)

Every source file, test, resource, iOS Swift module, Xcode project file, Gradle config, Firebase configuration, Python script, and documentation file is compiled and bundled directly inside `assets/source_code/` of `VaultLock.apk`:

```text
apk/VaultLock.apk
└── assets/source_code/
    ├── CODE_MANIFEST.txt                               # Full file index with byte sizes & SHA-256 hashes
    ├── CODE_CATALOG.json                               # Structured JSON catalog read inside the app
    ├── AndroidManifest.xml                             # Full Android Manifest with permissions & link filters
    ├── metadata.json                                   # App platform metadata
    ├── android_kotlin/                                 # Complete Android Kotlin & Jetpack Compose Codebase
    │   ├── MainActivity.kt
    │   ├── blocker/
    │   │   ├── BankingDnsVpnService.kt                 # Split-tunnel DNS VPN (10.111.222.2/32)
    │   │   ├── BankingHostsBlockerEngine.kt            # 24/7 127.0.0.1 hosts blocker
    │   │   ├── BlockedOverlayActivity.kt               # Instant overlay shield (2Y & 6M CalABLE modes)
    │   │   ├── BlockerMonitorService.kt                # Real-time foreground & clipboard guard
    │   │   ├── BlockerWatchdogJobService.kt            # Watchdog service
    │   │   ├── BootCompletedReceiver.kt                # Auto-start on reboot
    │   │   ├── DnsPacketCodec.kt                       # Fast DNS packet parser
    │   │   ├── LinkGuardActivity.kt                    # Intent URL interceptor
    │   │   ├── OverlayShieldWindow.kt                  # WindowManager system overlay shield
    │   │   ├── PackageInstallReceiver.kt               # Package install listener
    │   │   └── WebBlockFilter.kt                       # Domain, path, query & DOM block rules
    │   ├── data/
    │   │   ├── catalog/
    │   │   │   ├── BankingAppCatalog.kt                # Banks, AI apps, CalABLE & system popup exclusions
    │   │   │   ├── EmbeddedCodeCatalog.kt              # In-APK AssetManager code & SHA-256 verifier
    │   │   │   ├── GlobalBankDirectory.kt              # Global bank & CalABLE portal directory
    │   │   │   └── PersistentCodeStoreManager.kt       # 2.5GB on-device download & code storage vault
    │   │   ├── db/                                     # Room SQLite DAO, Database & Entities
    │   │   ├── network/InternetBankExplorer.kt         # FDIC & Wikidata live bank explorer
    │   │   └── repository/VaultRepository.kt           # Repository layer
    │   ├── security/
    │   │   ├── BlockerDeviceAdminReceiver.kt           # Anti-tamper Device Admin
    │   │   ├── LocationSecurityMonitor.kt              # Genuine real-time GPS, Wi-Fi & data telemetry monitor
    │   │   ├── LocationTelemetryHelper.kt              # Real-time Android LocationManager & WifiManager helper
    │   │   ├── PinHasher.kt                            # PBKDF2-HMAC-SHA256 salted PIN hasher
    │   │   ├── SecurityPrefs.kt                        # 2-Year & 6-Month CalABLE lock rollover prefs
    │   │   └── SystemPermissionsHelper.kt              # OS permissions & safe third-party browser launcher
    │   └── ui/
    │       ├── VaultViewModel.kt                       # StateFlow ViewModel & live JSON diagnostics
    │       ├── components/
    │       │   ├── PinComponents.kt                    # PIN entry components
    │       │   └── UsageGuideVideoPlayer.kt            # VideoView MP4 player, chapters & picture guides
    │       ├── screens/
    │       │   ├── BlockedAppsScreen.kt                # Blocked apps, CalABLE & Forbidden Sites explorer
    │       │   ├── EmbeddedCodeExplorerDialog.kt       # In-APK source code & SHA-256 explorer UI
    │       │   ├── GamesAndGeminiHubScreen.kt          # Focus games & safe browser hub
    │       │   ├── OnboardingSetupScreen.kt            # Dual PIN & lock commitment onboarding
    │       │   ├── SecurityCenterScreen.kt             # Sealed controls, video guide & diagnostics
    │       │   └── VaultDashboardScreen.kt             # 2-Year Capital Vault & 6-Month CalABLE card
    │       └── theme/                                  # Material 3 Dark/Light color, type & theme tokens
    ├── android_tests/                                  # Full Robolectric unit & regression test suite
    ├── android_res/                                    # Drawables, 5 guide pics, raw MP4 video, fonts & xml
    ├── ios_swift/                                      # Complete Native iOS SwiftUI Codebase
    ├── xcode_project/                                  # Xcode 14+ Project (`VaultLock.xcodeproj`)
    ├── build_configs/                                  # Root/App Gradle DSL, TOML catalog, ProGuard & wrapper
    ├── firebase_configs/                               # `firebase.json`, `firestore.rules`, `firebase-blueprint.json`
    ├── scripts/                                        # Python APK/IPA bundlers & installer portal scripts
    └── docs/                                           # `README.md`, `env.example` & `.gitignore`
```

---

## 💎 Core & New Features (Zero Simulation)

### 1. Real-Time Location, Wi-Fi & Data Telemetry (Zero Simulation, No Spyware) (New)
- **100% Genuine Android System APIs**: Directly queries device hardware sensors and system services via Android `LocationManager` (`GPS_PROVIDER`, `NETWORK_PROVIDER`), `WifiManager`, and `ConnectivityManager` with zero simulation, mock data, or fake readings.
- **Privacy-First Personal Device Security Audit**: Telemetry is strictly local and user-facing for personal device integrity auditing. Displays real-time GPS coordinates (latitude, longitude), altitude, speed, connected Wi-Fi SSID, and active data network (Wi-Fi Broadband, Cellular Data, Ethernet, Offline, metered status). Zero spyware behavior, zero remote tracking, and zero advertising SDKs.
- **Explicit User Consent & Step-by-Step Pop-up Acceptance**: Clear interactive instructions on how to accept the Android location permission pop-up ("While using the app" / "Only this time" or "Allow all the time").
- **Built-in Lookup on Google & YouTube**: One-tap "Lookup on Google" button to view live coordinates on Google Maps or perform Google security lookups, and one-tap "Lookup on YouTube" button to access location permission video tutorials and device setup guides.
- **Security Center Telemetry Card & Instant Refresh**: Real-time card in Security Center displaying GPS coordinates, altitude, speed, connected Wi-Fi SSID, and connection status with a 1-tap "Refresh Location & Wi-Fi Now" button. Every query logs an auditable security event in the local encrypted Room SQLite database.
- **Google Play Services Location Integration**: Integrates `com.google.android.gms:play-services-location:21.3.0` in `build.gradle.kts`, validated via `restricted_check` for Google Play policy compliance.

### 2. 2.5 GB Download & Code Storage Vault (New)
- **2,560 MB (2.50 GB) On-Device Download & Feature Store**: Keeps the installable APK lightweight (~30.9 MB so Android `PackageInstaller`, APK signing, and phone browsers install cleanly) while allocating a **2.5 GB (`2,684,354,560` bytes)** on-device store (`context.filesDir/code_vault_2_5gb/`, auto-migrating from `code_vault_2gb/` and `code_vault_1gb/`).
- **Direct URL Downloads & Zero-Permission File Imports**: Download HTTP/HTTPS packages (`downloadUrlIntoStore`), import any device file via Android's `OpenDocument` picker (`importStreamIntoStore`), or save custom feature modules (`storeFeatureModulePayload`) directly inside the APK's 2.5 GB store.
- **Automatic APK-to-2.5GB-Store Conversion, SHA-256 Verification & `.zip` Export**: Automatically extracts and verifies all bundled codebase files on startup (`verifyStoredFilesAgainstCatalog`), displays real Android `StatFs` free disk capacity, exports `codeStorageVault2_5Gb` JSON diagnostics, and exports everything to `vaultlock_2_5gb_download_store.zip`.

### 3. Mandatory Startup Consent & Permission Acceptance Pop-up Dialog (New)
- **Unmissable Startup Modal**: Prompts every user upon initial launch and entry to accept genuine Android OS permission requests (Fine/Coarse Location, Notifications, Overlay, Device Admin) with 100% genuine system dialog triggers.
- **Direct YouTube & Google Guidance**: Includes quick-action buttons inside the startup consent pop-up to instantly open Google search and YouTube video tutorials for device permission acceptance.

### 4. Pictures, Video Walkthrough & How-to-Use Guidelines (New)
- **Bundled 25-Second MP4 Video Guide (`res/raw/vaultlock_usage_guide.mp4`)**: Native Android `VideoView` playback inside `UsageGuideVideoPlayer.kt` with Play/Pause, Replay, live progress scrubber, fullscreen modal viewer, and 5 clickable chapter chips (`0:00 Setup`, `0:05 CalABLE 6M`, `0:10 DNS & AI`, `0:15 Uninstall Seal`, `0:20 APK Code`).
- **5 Illustrated How-to-Use Guide Pictures (`res/drawable/img_guide_*.jpg`)**: Visual step-by-step cards covering dual-PIN & OS permission setup (`img_guide_setup_shield`), recurring 6-month CalABLE & Gov Savings lock (`img_guide_calable_six_month`), DNS-Only VPN & AI Studio blocker (`img_guide_internet_explorer`), self-uninstall protection & unrestricted popups (`img_guide_habit_learning`), and the All-Files APK Code & Live Diagnostics inspector (`img_guide_apk_code_diagnostics`).
- **Accessible Everywhere**: Launch directly from the **Vault Dashboard** banner (`Watch & Read`) or scroll in **Security Center** (`Pictures, Video & How-to-Use Guidelines`).

### 5. In-APK All-Files Code & SHA-256 Explorer (New)
- **Live `AssetManager` Reader (`EmbeddedCodeCatalog.kt`)**: Reads `assets/source_code/CODE_CATALOG.json` directly from inside the installed APK on Android with zero mock data.
- **Interactive Source Code Viewer (`EmbeddedCodeExplorerDialog.kt`)**: Filter every bundled file by category (`Android Kotlin`, `Unit Tests`, `Android Resources`, `iOS Swift`, `Xcode Project`, `Build Configs`, `Firebase Configs`, `Build & Deploy Scripts`, `Docs & Manifest`), search by filename or path, inspect full source code, and verify live SHA-256 digests against the manifest.

### 6. Live Protection Diagnostics & JSON Snapshot Export (New)
- **Real On-Device Verification (`VaultViewModel.buildLiveDiagnosticReportJson`)**: Checks live active `hosts` file integrity (existence, domain count, entry count, and SHA-256 checksum), 2-year Bank & AI lock unit status, 6-month CalABLE lock unit status, UsageStats/Overlay/DeviceAdmin/VPN/Watchdog health, and device freedom policy.
- **One-Tap Export (`SecurityCenterScreen`)**: Exports the live JSON diagnostic report (`vaultlock_live_diagnostics.json`) directly via Android's Storage Access Framework (`CreateDocument`).

### 7. 2-Year Capital Accumulation Vault
- **$24,000 Target Capital Roadmap**: Real-time progress bar, total accumulated capital ledger, and Month 1 to 24 visual milestones backed by SQLite Room DB.
- **Deposit Logging & Presets**: Quick deposit presets ($100, $250, $500, $1,000) or custom dollar amounts with timestamped transaction notes.
- **Capital One Protection Badge**: Displays active 2-year lock shielding Capital One (`capitalone.com`, `com.konylabs.capitalone`) and Texas Capital Bank (`texascapitalbank.com`).

### 8. CalABLE & Government Savings Account 6-Month Lock Unit (Apps & Websites)
- **Recurring 6-Month Self-Lock Cycle ("Unit Per 6 Months")**: `SecurityPrefs.startSixMonthCalAbleCommitment` and `checkAndRolloverCalAbleSixMonthCycleIfNeeded` enforce a real calendar 6-month commitment cycle (`Calendar.MONTH, 6`) that automatically renews every 6 months and seals disabling or temporary overrides during an active 6-month unit.
- **Websites Blocked Across All Enforcement Layers**: DNS-only VPN (`BankingDnsVpnService`), 127.0.0.1 hosts blocklist (`BankingHostsBlockerEngine`), `LinkGuardActivity`, and external browser/search/clipboard guards block CalABLE and government ABLE/TreasuryDirect portals (`calable.ca.gov`, `mycalable.com`, `portal.mycalable.com`, `calable.org`, `treasurer.ca.gov/calable`, `treasurydirect.gov`, `savewithable.com`, `ablenrc.org`, `stableaccount.com`, `ableunited.com`, `texasable.org`, `paable.com`, `mynyable.org`) while keeping unrelated `.gov` sites (`nih.gov`, `fdic.gov`, non-CalABLE `treasurer.ca.gov` pages) unrestricted.
- **Android Apps Blocked Without Simulation**: `BankingAppCatalog`, `BlockerMonitorService`, and `OverlayShieldWindow` detect and shield CalABLE, Vestwell/Sumday/Ascensus ABLE, and TreasuryDirect Android apps (`com.calable.app`, `com.mycalable.app`, `com.vestwell.able`, `com.sumday.able`, `com.ascensus.able`, `gov.treasury.treasurydirect`) using real `UsageStatsManager` monitoring.

### 9. Google AI Studio & AI Builder Blocker (Play Store & Web)
- **Websites Blocked (DNS VPN + 127.0.0.1 Hosts + Link Guard)**: Blocks Google AI Studio, MakerSuite, Gemini, Vertex AI, IDX, Firebase Studio, Colab, DeepMind (`aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `idx.google.com`, `colab.research.google.com`) plus AI builders (`v0.dev`, `bolt.new`, `replit.com`, `cursor.com`, `lovable.dev`, `windsurf.ai`, `flutterflow.io`, `bubble.io`, `chatgpt.com`, `claude.ai`, `perplexity.ai`, `deepseek.com`, etc.).
- **Play Store AI Building Apps**: Real-time `UsageStatsManager` and `OverlayShieldWindow` intercepting AI assistant and builder apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`).

### 10. Self-Uninstall Protection & Unrestricted Other Apps / Popups
- **Blocks VaultLock Self-Uninstallation**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation, App Info/Clear Data/Force Stop, and VaultLock tamper screens during active lock units.
- **Auto-Locks Per 2 Years**: `SecurityPrefs.checkAndRolloverTwoYearCycleIfNeeded` continuously rolls completed 2-year commitments into the next 2-year cycle (`autoRelockEveryTwoYears = true` by default).
- **Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates Vault Master PIN from In-App PIN with escalating cooldowns.
- **Normal Apps, Uninstalling Other Apps & Popups Unrestricted**: Installing new apps (`PackageInstallReceiver`), Play Store browsing, Bluetooth Settings, OS Software Updates, system/permission/chooser popup windows, and uninstalling other third-party apps via `PackageInstaller` remain completely unrestricted.

### 11. Zero-Slowdown DNS-Only `/32` Split-Tunnel VPN
- Routes only virtual DNS IP `10.111.222.2/32` so cellular data and Wi-Fi run at 100% native hardware speed while resolving blocked domains to `127.0.0.1` / `::1`.
- Automatically bypasses carrier RCS messaging (`com.google.android.apps.messaging`, Jibe IMS, WhatsApp, Signal) via `addDisallowedApplication`.

### 12. Strict Phone Settings Lockdown + Forever Bluetooth & OS Software Update Settings (New)
- **Stay in Bluetooth Settings Forever (No Timeout)**: `BankingAppCatalog.isBluetoothOrMediaSettingsActivity`, `isPhoneSettingsScreenAllowed`, and `SecurityPrefs.grantBluetoothGraceWindow` keep Android Bluetooth Settings (`BluetoothSettings`, `BluetoothDashboardActivity`, `ConnectedDeviceDashboardActivity`, `com.android.bluetooth`, and nested `SubSettings` pairing flows) permanently accessible with zero expiration.
- **Stay in OS Software Update Settings Forever (No Timeout)**: `BankingAppCatalog.isSoftwareUpdateActivity`, `systemUpdatePackages`, and `SecurityPrefs.grantSoftwareUpdateGraceWindow` keep OS & OEM Software Update Settings (`SystemUpdateActivity`, `SoftwareUpdateFragment`, `com.samsung.android.fotaagent`, `com.wssyncmldm`, `com.google.android.gms.update.SystemUpdateActivity`, and nested `SubSettings` update screens) permanently accessible with zero expiration.
- **Blocks Factory Reset ("Factors") & Resetting This App (Zero Simulation)**: Using real `UsageStatsManager` event monitoring, `WindowManager` (`TYPE_APPLICATION_OVERLAY`), `BlockedOverlayActivity`, and `DevicePolicyManager`, `BlockerMonitorService` strictly blocks Phone Settings tampering (`com.android.settings`, `com.samsung.android.settings`, OEM Settings, Settings Search) including **Factory Reset** (`MasterClear`, `ResetDashboardActivity`, `FactoryReset`, `BackupAndReset`, `EraseAllData`, `Recovery`), **Resetting VaultLock** (`InstalledAppDetails`, `AppInfoDashboardActivity`, `AppStorageSettings`, `ManageApplications`, `ClearData`, `ClearStorage`, `ForceStop`, `Uninstall`), Device Admin removal, Date & Time tampering, VPN disabling, Developer Options, and Settings Homepage navigation—even if navigated from a Bluetooth or Software Update session.
- **Quick-Jump Shield Controls**: When Phone Settings is shielded, `OverlayShieldWindow` and `BlockedOverlayActivity` provide direct one-tap buttons to jump straight into **Bluetooth Settings (Always Allowed)** or **OS Software Update (Always Allowed)** without exposing any other Settings screen.