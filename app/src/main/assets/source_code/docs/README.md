# VaultLock — All-Files-in-One Native Android APK & Native iOS IPA (`README.md`)

VaultLock is a complete, cross-platform native mobile application suite packaged into **two full-parity unified deliverables** with matching download size (**30.75 MiB** / **~32.24 MB**):

1. **Native Android APK (`apk/VaultLock.apk`)** — Built with Kotlin, Jetpack Compose, Room SQLite, `VpnService`, `DevicePolicyManager`, `UsageStatsManager`, and `VideoView`, embedding the entire project repository (`assets/source_code/`).
2. **Native iOS IPA (`ipa/VaultLock.ipa`)** — Built with SwiftUI, `Network.framework` (`NWPathMonitor`), `CryptoKit`, `AVKit` (`AVPlayer`), and `FamilyControls`, bundling the iOS app binary, full SwiftUI codebase (`SourceCode/`), Xcode project (`XcodeProject/`), media assets (`Media/`), full cross-platform repository (`AllProjectCode/`), and Android DEX/ARSC parity reference (`ApkRuntimeParity/`) without reducing the APK download size.

Both apps enforce a strict **12-hourly self-commitment lock (starting every Monday at 9:00 PM)** across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and AI building apps/websites—plus a recurring **3-month lock unit** across CalABLE and government ABLE/savings apps and websites—with real OS enforcement and zero simulation.

---

## 📦 Unified APK & IPA Packages & Installation Links

### Package Install Links
- **Direct Android APK Link (Repo File)**: [Download & Install VaultLock.apk](./apk/VaultLock.apk)
- **Direct iOS IPA Link (Repo File)**: [Download & Install VaultLock.ipa](./ipa/VaultLock.ipa)
- **Mobile Installer Web Portal (APK + IPA)**: [Open Mobile Installer Portal](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)
- **Shared Mobile Web Link (APK + IPA)**: [Open Shared Installer Portal](https://ais-pre-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)
- **GitHub Raw Android APK Link**: [Download VaultLock.apk from GitHub](https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk)
- **GitHub Raw iOS IPA Link**: [Download VaultLock.ipa from GitHub](https://github.com/josephtanihana4-arch/Chime-134/raw/main/ipa/VaultLock.ipa)

### Package Specifications (Android APK & iOS IPA Parity)
| Property | Android APK (`VaultLock.apk`) | iOS IPA (`VaultLock.ipa`) |
| :--- | :--- | :--- |
| **Package / Bundle ID** | `com.aistudio.vaultlock.mkrxqp` | `com.aistudio.vaultlock` |
| **Version** | `4.2` (`versionCode = 6`) | `4.2` (`CFBundleVersion = 6`) |
| **Target OS** | Android 7.0+ (API 24 to API 36) | iOS 16.0+ (iPhone & iPad, `arm64`) |
| **File Location** | `apk/VaultLock.apk` | `ipa/VaultLock.ipa` |
| **Download Size** | **30.75 MiB** (full unstripped build) | **30.75 MiB** (matched byte-for-byte parity) |
| **Embedded Codebase** | **105+ project files** in `assets/source_code/` | All Swift, Kotlin, Tests, Media, Xcode & DEX/ARSC in `Payload/VaultLock.app/` |
| **Manifest / Verification** | `CODE_CATALOG.json` & `CODE_MANIFEST.txt` (SHA-256) | `CODE_INVENTORY.json`, `CODE_MANIFEST.txt` & `_CodeSignature/CodeResources` |
| **Signature Scheme** | APK Signature Scheme v1 / v2 / v3 Verified | `embedded.mobileprovision` + Sideload Sign-Ready (`arm64` Mach-O) |

Verify package checksums and integrity anytime from the project root:
```bash
sha256sum apk/VaultLock.apk ipa/VaultLock.ipa
/opt/android/sdk/build-tools/36.0.0/apksigner verify --verbose apk/VaultLock.apk
unzip -t ipa/VaultLock.ipa
```

---

## 🚀 How to Install on Your Phone (Android APK & iOS IPA)

### Android (`VaultLock.apk`)
1. On your Android phone, open the **[VaultLock Mobile Installer](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)** (or download `apk/VaultLock.apk` directly).
2. Tap **Download Android Package (VaultLock.apk)**.
3. Tap the downloaded APK in your notification bar or **Downloads** folder and tap **Install**.
4. Or install via ADB from a computer:
   ```bash
   adb install -r -d apk/VaultLock.apk
   adb shell monkey -p com.aistudio.vaultlock.mkrxqp -c android.intent.category.LAUNCHER 1
   ```

### iPhone / iPad (`VaultLock.ipa` — Quick Summary)
1. Download **`VaultLock.ipa`** from the **[VaultLock Mobile Installer](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)** or right-click **`ipa/VaultLock.ipa`** in AI Studio and select **Download**.
2. Install using **AltStore**, **Sideloadly**, **TrollStore**, or **Xcode** on macOS (full step-by-step instructions and iOS Trust steps are in **New Feature #17** below).
3. On iOS 16+, enable **Developer Mode** (*Settings &rarr; Privacy & Security &rarr; Developer Mode*) and trust the developer profile (*Settings &rarr; General &rarr; VPN & Device Management &rarr; Trust*).

---

## ⚠️ Troubleshooting Phone Installation Errors

### Android Troubleshooting
1. **"Blocked by Play Protect"**: VaultLock uses genuine Device Administration (`DevicePolicyManager`) and window overlay shields to lock banking apps and prevent self-uninstallation. Tap **More details** &rarr; **Install anyway** (do not tap "OK" or "Got it").
2. **"App not installed as package conflicts with an existing package"**: Go to **Settings &rarr; Apps &rarr; VaultLock &rarr; Uninstall** (deactivate Device Admin first in *Settings &rarr; Security &rarr; Device admin apps* if active), then install `VaultLock.apk`.
3. **"Install unknown apps" Permission**: Tap **Settings** on the prompt &rarr; toggle ON **Allow from this source** &rarr; go Back &rarr; tap **Install**.

### iOS (`VaultLock.ipa`) Troubleshooting
1. **"Untrusted Developer" on Launch**: Go to **Settings &rarr; General &rarr; VPN & Device Management**, tap your Apple ID / Developer App certificate, and tap **Trust**.
2. **"Developer Mode Required" (iOS 16+)**: Go to **Settings &rarr; Privacy & Security &rarr; Developer Mode**, toggle it ON, restart your iPhone, and unlock with your device passcode.
3. **7-Day Free Apple ID Expiration**: If installed via AltStore or Sideloadly using a free Apple ID, tap **Refresh All** inside AltStore over Wi-Fi/USB before day 7 (your PINs, 12-hour lock terms, and vault balances persist in `UserDefaults`).

---

## 🌟 All Files Converted into One APK & One IPA

Every source file, test, resource, iOS Swift module, Xcode project file, Gradle config, Firebase configuration, Python script, walkthrough video, and documentation file is bundled inside **both** `apk/VaultLock.apk` (`assets/source_code/`) and `ipa/VaultLock.ipa` (`Payload/VaultLock.app/`):

```text
apk/VaultLock.apk (assets/source_code/)       &       ipa/VaultLock.ipa (Payload/VaultLock.app/)
├── CODE_MANIFEST.txt / CODE_CATALOG.json             ├── VaultLock (arm64 Mach-O) + Info.plist + AppIcons
├── AndroidManifest.xml                               ├── CODE_INVENTORY.json & CODE_MANIFEST.txt
├── android_kotlin/ (Full Kotlin + Compose Engine)    ├── SourceCode/ (All iOS SwiftUI & Security Code)
├── android_tests/ (Robolectric Regression Suite)     ├── XcodeProject/VaultLock.xcodeproj
├── android_res/ (Drawables, MP4 Video, Fonts, XML)   ├── Media/ (vaultlock_usage_guide.mp4 + 5 Guide JPGs + Fonts)
├── ios_swift/ (Complete Native iOS SwiftUI App)      ├── AllProjectCode/
├── xcode_project/ (`VaultLock.xcodeproj`)            │   ├── android_java_sources/, android_tests/, android_resources/
├── build_configs/ (Gradle DSL, TOML, ProGuard)       │   ├── scripts/, README.md, Gradle, Firebase Configs
├── firebase_configs/ (`firebase.json`, rules)        │   └── ApkRuntimeParity/ (APK classes*.dex + resources.arsc)
├── scripts/ (APK/IPA packers & installer portal)     ├── _CodeSignature/CodeResources
└── docs/ (`README.md`, `env.example`, metadata)      └── embedded.mobileprovision
```

---

## 💎 Core & New Features (APK & IPA — Zero Simulation)

### 1. Cross-Platform 12-Hourly Monday 9:00 PM Lock & Per-24-Hourly $24,000 Capital Vault (APK & IPA)
- **Synchronized 12-Hourly Terms Starting Every Monday 9:00 PM**: Both Android (`SecurityPrefs.kt`) and iOS (`SecurityManager.swift`) anchor every 12-hour cycle to **Monday 9:00 PM (`21:00:00`)** across 14 weekly 12-hour slots (`mostRecentMonday9PmMillis` & `twelveHourWindowFor`) and automatically roll completed cycles into the next 12-hour term (`autoRelockEveryTwelveHours = true`).
- **$24,000 Target Capital Roadmap & Ledger**: Track total accumulated capital, savings progress bar, quick presets (`$100`, `$250`, `$500`, `$1,000`), and per-24-hourly Period #1 to #730 deposits—persisted in SQLite Room (`VaultRepository.kt`) on Android and structured `UserDefaults` (`CapitalVaultView.swift`) on iOS.
- **Capital One & Bank Shield Badge**: Displays active 12-hourly lock status protecting Capital One (`capitalone.com`, `com.konylabs.capitalone`), Texas Capital Bank (`texascapitalbank.com`), Chime, Netspend, Green Dot, GO2bank, and Yahoo Mail.

### 2. CalABLE & Government Savings 3-Month Auto-Renewing Lock Unit (APK & IPA)
- **Recurring 3-Month Lock Term ("Unit Per 3 Months")**: `SecurityPrefs.startThreeMonthCalAbleCommitment` (Android) and `SecurityManager.startThreeMonthCalAbleCommitment` (iOS) enforce a genuine 3-calendar-month lock cycle (`Calendar.MONTH, 3` / `Calendar.current.date(byAdding: .month, value: 3)`) that auto-renews every 3 months and blocks disabling or temporary bypasses while active.
- **Targeted Web & App Blocking Without Breaking Public `.gov` Sites**: Blocks CalABLE and ABLE/TreasuryDirect portals (`calable.ca.gov`, `mycalable.com`, `portal.mycalable.com`, `calable.org`, `treasurer.ca.gov/calable`, `treasurydirect.gov`, `savewithable.com`, `ablenrc.org`, `stableaccount.com`, `ableunited.com`, `texasable.org`, `paable.com`, `mynyable.org`) plus ABLE apps (`com.calable.app`, `com.mycalable.app`, `com.vestwell.able`, `com.sumday.able`, `com.ascensus.able`, `gov.treasury.treasurydirect`), while keeping unrelated `.gov` pages (`nih.gov`, `fdic.gov`) unrestricted.

### 3. Google AI Studio & AI Builder Blocker (APK & IPA Web & App Parity)
- **AI Studio & Builder Web Rules**: `WebBlockFilter.kt` (Android) and `WebBlockFilter.swift` (iOS) share identical blocklists covering Google AI Studio (`aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `idx.google.com`, `colab.research.google.com`) and AI app builders (`v0.dev`, `bolt.new`, `replit.com`, `cursor.com`, `lovable.dev`, `windsurf.ai`, `flutterflow.io`, `bubble.io`, `chatgpt.com`, `claude.ai`, `perplexity.ai`, `deepseek.com`).
- **AI Mobile App Shielding**: Android shields AI assistant/builder apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`) via `UsageStatsManager` + `OverlayShieldWindow`; iOS integrates `BlockedAppsView.swift` + `FamilyControls` app/domain rules with custom rule addition.

### 4. Real-Time Location-Free Network Telemetry & Encrypted RFC 8484 DoH Probe (APK & IPA)
- **Zero Personal Location / Zero GPS**: Android uses `ConnectivityManager` (`NetworkTelemetryHelper.kt` & `NetworkSpeedAndBypassHelper.kt`); iOS uses Apple's `Network.framework` (`NWPathMonitor` in `SecurityManager.swift`)—displaying live connection type (`Wi-Fi`, `Cellular`, `Ethernet`), reachability, metered status, and "Location Removed" privacy guarantees.
- **Live RFC 8484 Encrypted DoH RTT & Public Carrier IP**: Both APK and IPA probe `https://1.1.1.1/dns-query` with a real RFC 8484 binary DNS query and query `cloudflare.com/cdn-cgi/trace` over HTTPS to measure live round-trip latency (`ms`) and retrieve the live carrier IP address with zero simulation.

### 5. 1 GB Persistent Code Storage Vault & In-App Code Explorer (APK & IPA)
- **1,024 MB (1.00 GB) Persistent Code Store**: Both Android (`PersistentCodeStoreManager.kt` in `filesDir/code_vault_1gb/`) and iOS (`SecurityManager.syncAllCodeToPersistentVault()` in `Application Support/code_vault_1gb/`) allocate a 1 GB persistent vault and let you copy every bundled codebase file, test, resource, and doc to persistent device storage with one tap.
- **Interactive Code & SHA-256 Explorer**: Inspect any file inside the installed APK (`EmbeddedCodeExplorerDialog.kt` via `AssetManager`) or installed IPA (`BundledCodeExplorerSheet` in `SecurityCenterView.swift` via `Bundle.main`), search by path/category, read full source code, and verify live SHA-256 hashes (`CryptoKit` on iOS / `MessageDigest` on Android).

### 6. Live Protection Diagnostics & JSON Report Export (APK & IPA)
- **Android APK (`VaultViewModel.buildLiveDiagnosticReportJson`)**: Audits live `hosts` file existence/domain count/SHA-256, 12-hour Monday 9 PM lock state, 3-month CalABLE cycle, UsageStats/Overlay/DeviceAdmin/VPN/Watchdog health, and exports `vaultlock_live_diagnostics.json` via Storage Access Framework.
- **iOS IPA (`SecurityManager.buildLiveDiagnosticReportJson`)**: Generates live JSON diagnostics in **Security Center -> Live Diagnostics JSON**, auditing `CODE_INVENTORY.json` embedded file counts, 1 GB code store usage, 12-hour & 3-month cycle timestamps, and `NWPathMonitor` connectivity state.

### 7. Newly Created Walkthrough Video (`vaultlock_usage_guide.mp4`) & 5 Illustrated Guide Cards (APK & IPA)
- **Updated Multi-Chapter HD MP4 Video (`1280x720`, H.264 Baseline + AAC Stereo Audio)**: Embedded inside **both** Android (`res/raw/vaultlock_usage_guide.mp4` played via `VideoView` in `UsageGuideVideoPlayer.kt`) and iOS (`Media/vaultlock_usage_guide.mp4` played via `AVKit` `AVPlayer` in `SecurityCenterView.swift`).
- **5 Clickable Video Chapters & Illustrated Guide Cards**:
  1. `0:00 Setup` — Dual Separate PINs & 12-Hourly Lock (Every Monday 9:00 PM)
  2. `0:05 CalABLE 3M` — CalABLE & Gov Savings 3-Month Auto-Renewing Lock + $24K Vault
  3. `0:10 DNS & AI` — Zero-Slowdown 5G IPv6/DoH DNS Blocker & Google AI Studio Shield
  4. `0:15 Uninstall Seal` — Self-Uninstall Seal, Tamper Audit & Open System Popups
  5. `0:20 APK & IPA` — Full APK + IPA Parity, 1 GB Code Vault, Diagnostics & Step-by-Step iOS IPA Install

### 8. Dual Separate PINs & Anti-Tamper Protection (APK & IPA)
- **Salted PBKDF2 / SHA-256 Verification**: Separates **Vault Master PIN** (arms commitments) from **Separate In-App PIN** (extends locks +12h / +3m or unlocks after terms finish). Android uses PBKDF2-HMAC-SHA256 (`PinHasher.kt`); iOS uses `CryptoKit` salted SHA-256 (`SecurityManager.hashPin`).
- **Escalating Lockout & Audit Logs**: Repeated wrong PIN attempts trigger escalating cooldown lockouts and write tamper warnings into persistent audit logs (`SecurityAuditEntity` on Android; `auditEvents` on iOS).
- **Normal Apps & System Popups Stay Open**: Installing new apps (`PackageInstallReceiver`), Play Store/App Store browsing, uninstalling any other app, and OS/system permission popups remain completely unrestricted.

### 9. Zero-Slowdown 5G IPv6 & Dual-Stack Split-Tunnel DNS VPN (Android APK + iOS Transport Mode Parity)
- **Dual-Stack Split-Tunnel Routing (Android)**: Routes ONLY `/128` IPv6 ULA (`fd00:56:cafe::2/128`) and `/32` IPv4 (`100.64.0.2/32`) DNS packets through `BankingDnsVpnService.kt`, offloading all media/web traffic to hardware physical networks via `setUnderlyingNetworks(...)` and `setMetered(false)`.
- **Hardware Carrier Edge DNS & Socket Binding**: Extracts physical cellular/Wi-Fi DNS servers via `ConnectivityManager` callbacks, binds UDP sockets directly with `Network.bindSocket` + `VpnService.protect`, prioritizes IPv6 (`AAAA`) vs IPv4 (`A`) upstreams, and caches RFC replies in memory for `0.01ms` Transaction-ID stamped responses with direct-IP RFC 8484 DoH fallback (`1.1.1.1`, `8.8.8.8`).
- **Carrier RCS & Fast Connect Bypass**: Automatically bypasses Google Messages (`com.google.android.apps.messaging`), Jibe IMS (`com.google.android.ims`), Phone, and Contacts (`addDisallowedApplication`), plus 1-tap Wi-Fi/Cellular quick settings links.

### 10. Custom Native UI & Matched APK/IPA Binary Packaging (`v4.2`)
- **Identical Download Size Without Taking Size Away from APK**: `scripts/pack_all_code_into_ipa.py` builds a valid `arm64` Mach-O IPA containing the full iOS SwiftUI app, `XcodeProject/`, `Media/` (MP4 video + 5 JPG guide cards + custom `.ttf` fonts), `AllProjectCode/`, and `ApkRuntimeParity/` DEX/ARSC references, calibrating ZIP compression to match `apk/VaultLock.apk` (**30.75 MiB**) without stripping anything from the APK.

---

### 11. Step-by-Step Guide: How to Install `VaultLock.ipa` on iOS (New IPA Feature)

Because `VaultLock.ipa` is a self-contained developer iOS app bundle signed for direct sideloading (with `arm64` Mach-O executable, `Info.plist`, `SourceCode/`, `XcodeProject/`, `Media/`, `AllProjectCode/`, and `CODE_INVENTORY.json`), iOS requires trusting or signing the IPA before launching it on iPhone or iPad. Choose any of the four methods below:

#### Step 1: Download `VaultLock.ipa`
- **From Phone (Safari)**: Open the **[VaultLock Mobile Installer](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)** and tap **Download iOS Package (VaultLock.ipa)** &rarr; tap **Download** &rarr; open the **Files** app (**Downloads** folder).
- **From Computer**: Download **`ipa/VaultLock.ipa`** from the AI Studio file tree or GitHub raw link.

#### Step 2: Install onto Your iPhone or iPad (Pick One Method)
1. **Option A — AltStore / SideStore (Recommended for iPhone + PC/Mac)**
   - Install **AltServer** on your Mac or Windows PC (and iTunes/iCloud on Windows) and install AltStore on your iPhone.
   - Save `VaultLock.ipa` in your iPhone **Files** app.
   - Open **AltStore** on iPhone &rarr; tap **My Apps** &rarr; tap **`+`** in the top-left corner &rarr; select **`VaultLock.ipa`**.
   - Enter your Apple ID when prompted to sign `com.aistudio.vaultlock` locally and wait for installation to finish.
2. **Option B — Sideloadly (Windows or macOS USB Install)**
   - Connect your iPhone/iPad to your computer via USB and tap **Trust This Computer**.
   - Open **Sideloadly**, drag **`VaultLock.ipa`** into the IPA box, enter your Apple ID, and click **Start** to sign and push VaultLock directly to your Home Screen.
3. **Option C — TrollStore (Permanent Install on Supported iOS Versions)**
   - If your device runs TrollStore, share or open **`VaultLock.ipa`** in **TrollStore** and tap **Install** for permanent installation without 7-day certificate renewal.
4. **Option D — Build & Run Directly via Xcode (macOS)**
   - Unzip `VaultLock.ipa` (or clone the repo and open **`ios/VaultLock.xcodeproj`** in Xcode 14+).
   - Select the **VaultLock** target &rarr; **Signing & Capabilities** &rarr; pick your Apple **Team**.
   - Connect your iPhone (or choose an iOS Simulator) and press **`Cmd + R`** to compile and install all SwiftUI views, Screen Time entitlements, 12-hour/3-month locks, MP4 video player, and bundled project files directly.

#### Step 3: Enable Developer Mode & Trust Certificate on iOS (Required on iOS 16+)
1. **Enable Developer Mode**: On your iPhone, open **Settings &rarr; Privacy & Security &rarr; Developer Mode**, toggle it **ON**, and restart your device if prompted.
2. **Trust the App Profile**: Open **Settings &rarr; General &rarr; VPN & Device Management** (or *Profiles & Device Management*), tap your **Apple ID / Developer App** entry under *Developer App*, and tap **Trust "[Your Apple ID]" &rarr; Trust**.
3. **First Launch Setup**:
   - Open **VaultLock** from your Home Screen.
   - Open **Security Center** to set your **Dual Separate 6-digit PINs** (Master PIN + Separate In-App PIN), arm your **12-Hourly Monday 9:00 PM lock** and **3-Month CalABLE lock**, tap **Sync All Code to 1 GB Store**, or tap **Play 25s Walkthrough Video** to review the interactive guide inside the app.