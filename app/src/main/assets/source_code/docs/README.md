# VaultLock — All-Files-in-One Native Android APK & iOS IPA (`README.md`)

VaultLock is a complete, self-contained native mobile security and capital protection suite where **all 110 project files across the entire repository—Android Kotlin/Compose sources, Robolectric unit tests, XML/image/font/video resources, iOS SwiftUI codebase, Xcode project, Gradle build configs, Firebase config/rules/tests, automation scripts, and documentation (`README.md`)—are converted and bundled into both a signed Android APK (`apk/VaultLock.apk`) and a byte-size-matched native iOS IPA (`ipa/VaultLock.ipa`)**.

VaultLock enforces a strict recurring 3-month self-commitment lock across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and AI building apps/websites; a recurring 3-month lock unit across CalABLE and government ABLE/TreasuryDirect savings accounts; and a strict Phone Settings lockdown blocking Factory Reset and App Reset/Clear Data while keeping Bluetooth Settings and OS Software Update Settings open forever—with real OS enforcement, Firebase Google Sign-In & Firestore cloud sync, and zero simulation.

---

## 📦 Download Packages (Android APK + iOS IPA)

| Package | Target Platform | Direct Repo Download | Web Installer Portal | GitHub Raw Download |
| :--- | :--- | :--- | :--- | :--- |
| **Combined Dual-OS Bundle (APK + IPA)** | Android + iOS (Both Packages Together) | [**Download VaultLock-APK-and-IPA.zip**](./packages/VaultLock-APK-and-IPA.zip) | [Download Both via Installer Portal](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/bundle) | [Download Bundle (GitHub Raw)](https://github.com/josephtanihana4-arch/Chime-134/raw/main/packages/VaultLock-APK-and-IPA.zip) |
| **Native Android Package (`VaultLock.apk`)** | Android 7.0+ (API 24–36) | [**Download VaultLock.apk**](./apk/VaultLock.apk) | [Download APK via Installer Portal](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/apk) | [Download APK (GitHub Raw)](https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk) |
| **Native iOS Package (`VaultLock.ipa`)** | iOS 16.0+ (64-bit ARM64 Mach-O) | [**Download VaultLock.ipa**](./ipa/VaultLock.ipa) | [Download IPA via Installer Portal](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/ipa) | [Download IPA (GitHub Raw)](https://github.com/josephtanihana4-arch/Chime-134/raw/main/ipa/VaultLock.ipa) |

### Live Mobile Installer Portals (Serving APK, IPA & Combined Bundle)
- **Development Mobile Installer Portal**: [Open Development Installer](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app)
- **Shared Mobile Installer Portal**: [Open Shared Installer](https://ais-pre-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app)
- **Shared Direct APK Link**: [Download VaultLock.apk (Shared)](https://ais-pre-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/apk)
- **Shared Direct IPA Link**: [Download VaultLock.ipa (Shared)](https://ais-pre-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/ipa)
- **Shared Combined APK + IPA Bundle**: [Download VaultLock-APK-and-IPA.zip (Shared)](https://ais-pre-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/bundle)

To serve the installer web portal locally on port `3000`:
```bash
python3 scripts/installer_server.py
```

---

## 📋 Package Specifications & Byte-Size Parity

| Property | Value |
| :--- | :--- |
| **Application ID (Android)** | `com.aistudio.vaultlock.mkrxqp` |
| **Version** | `4.0` (`versionCode = 4`) |
| **Android APK Output** | `apk/VaultLock.apk` (APK Signature Scheme v2 Verified) |
| **Native iOS IPA Output** | `ipa/VaultLock.ipa` (64-bit ARM64 Mach-O + SwiftUI + Xcode + `AndroidRuntime/` + `AllProjectCode/`) |
| **Combined Dual-Package Archive** | `packages/VaultLock-APK-and-IPA.zip` (Bundles `VaultLock.apk`, `VaultLock.ipa`, and `README.md`) |
| **APK & IPA Size Parity** | `ipa/VaultLock.ipa` matches `apk/VaultLock.apk` to the **exact byte** (`ipa_size == apk_size`) |
| **Embedded Codebase** | **110 project files** bundled inside `assets/source_code/` (APK) & `Payload/VaultLock.app/AllProjectCode/` (IPA) |
| **Embedded Bundle Manifest** | `CODE_CATALOG.json` & `CODE_MANIFEST.txt` (SHA-256 verified per file) |
| **2.5 GB Download Store** | **2.5 GB (2,560 MB)** on-device download, URL fetch, file import & codebase store (`code_vault_2_5gb/` + real `StatFs`) |
| **Cloud Backend & Auth** | Firebase Authentication (Google Sign-In via Credential Manager) + Cloud Firestore Sync (`gen-lang-client-0680326763`) |

Verify package integrity, signatures, and exact APK-to-IPA byte parity from the project root:
```bash
ls -la apk/VaultLock.apk ipa/VaultLock.ipa packages/VaultLock-APK-and-IPA.zip
sha256sum apk/VaultLock.apk ipa/VaultLock.ipa packages/VaultLock-APK-and-IPA.zip
unzip -tq ipa/VaultLock.ipa
unzip -tq packages/VaultLock-APK-and-IPA.zip
```

Rebuild and sync all packages from source at any time:
```bash
python3 scripts/embed_all_code_in_apk.py
gradle :app:compileDebugKotlin :app:testDebugUnitTest assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk apk/VaultLock.apk
python3 scripts/pack_all_code_into_ipa.py
```

---

## 🚀 How to Install on Android & iPhone

### Android (`VaultLock.apk`)
1. Download [**VaultLock.apk**](./apk/VaultLock.apk) directly from the repo, or open the **[Mobile Installer Portal](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app)** and tap **Download Android Package (VaultLock.apk)**.
2. Tap the downloaded `.apk` file in your notification shade or Downloads folder.
3. Alternatively, install via ADB:
   ```bash
   adb install -r -d apk/VaultLock.apk
   adb shell monkey -p com.aistudio.vaultlock.mkrxqp -c android.intent.category.LAUNCHER 1
   ```

### iPhone / iOS (`VaultLock.ipa`)
1. Download [**VaultLock.ipa**](./ipa/VaultLock.ipa) directly from the repo or the **[Mobile Installer Portal](https://ais-dev-bzs7ttrjy2ktmkurvureyq-318557110377.us-west1.run.app/download/ipa)**.
2. Install using your preferred iOS sideloading tool:
   - **AltStore / Sideloadly**: Open `VaultLock.ipa` in AltStore or Sideloadly on macOS/Windows and sign with your Apple ID to deploy onto your iPhone.
   - **TrollStore**: Open `VaultLock.ipa` directly in TrollStore on supported iOS devices.
   - **Xcode (macOS)**: Open `ios/VaultLock.xcodeproj` in Xcode and click Run (`Cmd + R`).

---

## ⚠️ Troubleshooting Android Installation

### 1. "Blocked by Play Protect"
Because VaultLock uses genuine Device Administration (`DevicePolicyManager`) and system window overlay shields to lock banking apps and prevent self-uninstallation, Google Play Protect flags sideloaded developer APKs.
- **Fix**: On the warning dialog, tap **More details** (down arrow/link), then tap **Install anyway**. Do not tap "OK" or "Got it".

### 2. "App not installed as package conflicts with an existing package"
Occurs when a previous build signed with a different key is already installed.
- **Fix**: Open **Settings &rarr; Apps &rarr; VaultLock** &rarr; **Uninstall** (deactivate Device Admin first under *Settings &rarr; Security &rarr; Device admin apps* if enabled), then install the new `VaultLock.apk`.

### 3. "Install unknown apps" Permission
- **Fix**: Tap **Settings** on the prompt &rarr; enable **Allow from this source** &rarr; go back and tap **Install**.

---

## 🌟 Complete Codebase Layout Inside Both APK & IPA

All **110 project files** are embedded inside `apk/VaultLock.apk` (`assets/source_code/`) and inside `ipa/VaultLock.ipa` (`Payload/VaultLock.app/AllProjectCode/`):

```text
apk/VaultLock.apk -> assets/source_code/
ipa/VaultLock.ipa -> Payload/VaultLock.app/AllProjectCode/
├── CODE_MANIFEST.txt                               # Full 110-file index with byte sizes & SHA-256 hashes
├── CODE_CATALOG.json                               # Structured JSON catalog read inside the app
├── AndroidManifest.xml                             # Full Android Manifest with permissions & link filters
├── metadata.json                                   # App platform metadata
├── android_kotlin/                                 # Complete Android Kotlin & Jetpack Compose Codebase
│   ├── MainActivity.kt
│   ├── blocker/
│   │   ├── BankingDnsVpnService.kt                 # Split-tunnel DNS VPN (10.111.222.2/32)
│   │   ├── BankingHostsBlockerEngine.kt            # 24/7 127.0.0.1 hosts blocker
│   │   ├── BlockedOverlayActivity.kt               # Instant overlay shield (3M Bank & 3M CalABLE modes)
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
│   │   │   └── PersistentCodeStoreManager.kt       # 2.5 GB on-device download & code storage vault
│   │   ├── db/                                     # Room SQLite DAO, Database & Entities
│   │   ├── network/InternetBankExplorer.kt         # FDIC & Wikidata live bank explorer
│   │   ├── remote/                                 # Firebase Firestore sync models, error handler & repository
│   │   └── repository/VaultRepository.kt           # Repository layer
│   ├── security/
│   │   ├── BlockerDeviceAdminReceiver.kt           # Anti-tamper Device Admin
│   │   ├── LocationSecurityMonitor.kt              # Genuine real-time GPS, Wi-Fi & data telemetry monitor
│   │   ├── LocationTelemetryHelper.kt              # Real-time Android LocationManager & WifiManager helper
│   │   ├── PinHasher.kt                            # PBKDF2-HMAC-SHA256 salted PIN hasher
│   │   ├── SecurityPrefs.kt                        # 3-Month Bank & 3-Month CalABLE lock rollover prefs
│   │   └── SystemPermissionsHelper.kt              # OS permissions & safe third-party browser launcher
│   └── ui/
│       ├── VaultViewModel.kt                       # StateFlow ViewModel, Firestore sync & live diagnostics
│       ├── auth/GoogleAuthScreen.kt                # Credential Manager Google Sign-In screen
│       ├── components/
│       │   ├── PinComponents.kt                    # PIN entry components
│       │   └── UsageGuideVideoPlayer.kt            # VideoView MP4 player, chapters & picture guides
│       ├── screens/
│       │   ├── BlockedAppsScreen.kt                # Blocked apps, CalABLE & Forbidden Sites explorer
│       │   ├── EmbeddedCodeExplorerDialog.kt       # In-APK source code & SHA-256 explorer UI
│       │   ├── GamesAndGeminiHubScreen.kt          # Focus games & safe browser hub
│       │   ├── OnboardingSetupScreen.kt            # Dual PIN & lock commitment onboarding
│       │   ├── SecurityCenterScreen.kt             # Sealed controls, video guide, cloud sync & diagnostics
│       │   └── VaultDashboardScreen.kt             # 3-Month Capital Vault & 3-Month CalABLE card
│       └── theme/                                  # Material 3 Dark/Light color, type & theme tokens
├── android_tests/                                  # Full Robolectric unit & regression test suite
├── android_res/                                    # Drawables, 5 guide pics, raw MP4 video, Firebase XML & fonts
├── ios_swift/                                      # Complete Native iOS SwiftUI Codebase (`SourceCode/` in IPA)
├── xcode_project/                                  # Xcode 14+ Project (`VaultLock.xcodeproj`)
├── build_configs/                                  # Root/App Gradle DSL, TOML catalog, ProGuard & wrapper
├── firebase_configs/                               # `firebase.json`, `firestore.rules`, `firestore.test.js`, `firebase-blueprint.json`, `google-services.json`
├── scripts/                                        # Python APK/IPA bundlers & installer portal scripts
└── docs/                                           # `README.md`, `env.example` & `.gitignore`
```

---

## 💎 Core & New Features (Zero Simulation)

### 1. Real-Time Location, Wi-Fi & Data Telemetry (Zero Simulation, No Spyware)
- **100% Genuine Android System APIs**: Directly queries device hardware sensors and system services via Android `LocationManager` (`GPS_PROVIDER`, `NETWORK_PROVIDER`), `WifiManager`, and `ConnectivityManager` with zero simulation, mock data, or fake readings.
- **Privacy-First Personal Device Security Audit**: Telemetry is strictly local and user-facing for personal device integrity auditing. Displays real-time GPS coordinates (latitude, longitude), altitude, speed, connected Wi-Fi SSID, and active data network status with zero spyware behavior, zero remote tracking, and zero advertising SDKs.
- **Built-in Lookup on Google & YouTube**: One-tap "Lookup on Google" button to view live coordinates and one-tap "Lookup on YouTube" button for location permission guides.
- **Google Play Services Location Integration**: Integrates `com.google.android.gms:play-services-location:21.3.0` in `build.gradle.kts`.

### 2. 2.5 GB Download & Code Storage Vault
- **2.5 GB (2,560 MB) On-Device Download & Feature Store**: Keeps the installable APK and IPA compact (~31 MB) while allocating a **2.5 GB (`2,684,354,560` bytes)** on-device store (`context.filesDir/code_vault_2_5gb/`, auto-migrating from `code_vault_2gb/` and `code_vault_1gb/`).
- **Direct URL Downloads & Zero-Permission File Imports**: Download HTTP/HTTPS packages (`downloadUrlIntoStore`), import any device file via Android's `OpenDocument` picker (`importStreamIntoStore`), or save custom feature modules (`storeFeatureModulePayload`) directly inside the 2.5 GB store.
- **Automatic Verification & `.zip` Export**: Automatically verifies all bundled codebase files on startup against `CODE_CATALOG.json` SHA-256 digests (`verifyStoredFilesAgainstCatalog`), displays real Android `StatFs` free disk capacity, and exports everything to `vaultlock_2_5gb_download_store.zip`.

### 3. Firebase Google Sign-In & Cloud Firestore Sync
- **Google Identity Services (`CredentialManager`)**: Real Google Sign-In using `GetSignInWithGoogleOption` and `GetGoogleIdOption` inside `GoogleAuthScreen.kt`.
- **Per-User Zero-Trust Firestore Sync**: Syncs capital goal deposits, security logs, and lock configuration via `VaultCloudRepository.kt` to Cloud Firestore (`ai-studio-android-chime134-548c7dda-1c91-402e-807c-65c0a213575a`), protected by strict `firestore.rules` verified with `firestore.test.js`.

### 4. Mandatory Startup Consent & Permission Acceptance Pop-up Dialog
- **Unmissable Startup Modal**: Guides users through accepting genuine Android OS permission requests (Fine/Coarse Location, Notifications, Overlay, Device Admin) with direct system dialog triggers and quick YouTube/Google setup help.

### 5. Pictures, Video Walkthrough & How-to-Use Guidelines
- **Bundled 25-Second MP4 Video Guide (`res/raw/vaultlock_usage_guide.mp4`)**: Native Android `VideoView` playback inside `UsageGuideVideoPlayer.kt` with Play/Pause, Replay, live progress scrubber, fullscreen modal viewer, and 5 clickable chapter chips (`0:00 Setup`, `0:05 CalABLE 3M`, `0:10 DNS & AI`, `0:15 Uninstall Seal`, `0:20 APK Code`).
- **5 Illustrated How-to-Use Guide Pictures (`res/drawable/img_guide_*.jpg`)**: Visual step-by-step cards covering dual-PIN & OS permission setup, recurring 3-month CalABLE & Gov Savings lock, DNS-Only VPN & AI Studio blocker, self-uninstall protection & unrestricted popups, and the All-Files APK Code & Live Diagnostics inspector.

### 6. In-APK All-Files Code & SHA-256 Explorer
- **Live `AssetManager` Reader (`EmbeddedCodeCatalog.kt`)**: Reads `assets/source_code/CODE_CATALOG.json` directly from inside the installed APK on Android with zero mock data.
- **Interactive Source Code Viewer (`EmbeddedCodeExplorerDialog.kt`)**: Filter every bundled file by category, search by filename or path, inspect full source code, and verify live SHA-256 digests against the manifest.

### 7. Live Protection Diagnostics & JSON Snapshot Export
- **Real On-Device Verification (`VaultViewModel.buildLiveDiagnosticReportJson`)**: Checks live active `hosts` file integrity, 3-month Bank & AI lock status, 3-month CalABLE lock status, UsageStats/Overlay/DeviceAdmin/VPN/Watchdog health, and exports `vaultlock_live_diagnostics.json` via Android Storage Access Framework.

### 8. 3-Month Capital Accumulation Vault
- **$3,000 Target Capital Roadmap**: Real-time progress bar, total accumulated capital ledger, and Month 1 to 3 visual milestones backed by SQLite Room DB and Firestore sync.
- **Deposit Logging & Presets**: Quick deposit presets ($100, $250, $500, $1,000) or custom dollar amounts with timestamped notes.

### 9. CalABLE & Government Savings Account 3-Month Lock Unit (Apps & Websites)
- **Recurring 3-Month Self-Lock Cycle ("Unit Per 3 Months")**: `SecurityPrefs.startThreeMonthCalAbleCommitment` and `checkAndRolloverCalAbleThreeMonthCycleIfNeeded` enforce a real calendar 3-month commitment cycle (`Calendar.MONTH, 3`) that automatically renews every 3 months.
- **Websites & Android Apps Blocked Without Simulation**: Blocks CalABLE and government ABLE/TreasuryDirect portals (`calable.ca.gov`, `mycalable.com`, `treasurydirect.gov`, etc.) and apps via DNS VPN, 127.0.0.1 hosts blocker, `LinkGuardActivity`, and `UsageStatsManager` overlay shielding while keeping unrelated `.gov` sites unrestricted.

### 10. Google AI Studio & AI Builder Blocker (Play Store & Web)
- **Websites & Apps Blocked**: Blocks Google AI Studio, MakerSuite, Gemini, Vertex AI, IDX, Firebase Studio, Colab (`aistudio.google.com`, `gemini.google.com`, `idx.google.com`, etc.) plus third-party AI builders and apps across DNS VPN, Hosts, Link Guard, and real-time foreground monitoring.

### 11. Self-Uninstall Protection & Unrestricted Other Apps / Popups
- **Blocks VaultLock Self-Uninstallation**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation, App Info/Clear Data/Force Stop, and VaultLock tamper screens during active lock units.
- **Auto-Locks Per 3 Months & Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates Vault Master PIN from In-App PIN, while installing new apps, uninstalling unrelated third-party apps, Bluetooth Settings, OS Software Updates, and system popups stay unrestricted.

### 12. Zero-Slowdown DNS-Only `/32` Split-Tunnel VPN
- Routes only virtual DNS IP `10.111.222.2/32` so cellular data and Wi-Fi run at full native hardware speed while resolving blocked domains to `127.0.0.1` / `::1` and bypassing carrier RCS messaging.

### 13. Strict Phone Settings Lockdown + Forever Bluetooth & OS Software Update Settings
- **Stay in Bluetooth & OS Software Update Settings Forever (No Timeout)**: Keeps Android Bluetooth Settings (`BluetoothSettings`, `BluetoothDashboardActivity`, `ConnectedDeviceDashboardActivity`, `com.android.bluetooth`) and OS/OEM Software Update screens (`SystemUpdateActivity`, `SoftwareUpdateFragment`, `com.samsung.android.fotaagent`, `com.wssyncmldm`) permanently accessible with zero expiration.
- **Blocks Factory Reset & Resetting VaultLock**: Strictly blocks Factory Reset (`MasterClear`, `ResetDashboardActivity`, `FactoryReset`, `BackupAndReset`), Resetting VaultLock (`InstalledAppDetails`, `AppInfoDashboardActivity`, `AppStorageSettings`, `ClearData`, `ForceStop`), Device Admin removal, Date & Time tampering, VPN disabling, Developer Options, and Settings Homepage navigation—with quick-jump buttons directly to Bluetooth or OS Software Update Settings.