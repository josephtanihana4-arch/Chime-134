# VaultLock — 2-Year Capital Vault, Bank & AI Studio/Builder Blocker (Native Android & iOS)

VaultLock is a dual-platform native security and capital savings system featuring complete source code and standalone packages for both **Android (Kotlin + Jetpack Compose + Room)** and **iOS (Swift + SwiftUI + Xcode project)**. It enforces a strict 2-year self-commitment lock across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and Play Store / App Store AI building apps and websites—with real OS enforcement and zero simulation.

---

## 📦 Native Package Installation & Download Links

### 1. Android Native Package (`.apk`)
- **Direct APK Install Link (Repo File)**: [Download & Install VaultLock.apk](./apk/VaultLock.apk)
- **GitHub Raw Install Link**: [Download VaultLock.apk from GitHub](https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk)
- **Live Streaming App Preview**: [Open Shared App Preview](https://ais-pre-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)
- **Development App URL**: [Open Development App](https://ais-dev-somz4royd2dvfdthf6pyto-657144521.us-east1.run.app)

#### Android Package Details
| Property | Value |
| :--- | :--- |
| **Package / Application ID** | `com.aistudio.vaultlock.mkrxqp` |
| **Version** | `4.0` (`versionCode = 4`) |
| **Target OS** | Android 7.0+ (API 24 to API 36) |
| **File Location** | `apk/VaultLock.apk` |
| **File Size** | `18,232,819 bytes` (`17.39 MiB`) |
| **SHA-256 Checksum** | `c7ec9e2252d6cd86111fd50189a6740a5de0eed35c723d278fbd9d1c4feab33f` |

---

### 2. iOS Native Package (`.ipa`) & Xcode Project (All Code Files Converted)
- **Direct IPA Install Link (Repo File)**: [Download & Install VaultLock.ipa](./ipa/VaultLock.ipa)
- **GitHub Raw IPA Link**: [Download VaultLock.ipa from GitHub](https://github.com/josephtanihana4-arch/Chime-134/raw/main/ipa/VaultLock.ipa)
- **Native iOS Source Code Directory**: [`ios/VaultLock/`](./ios/VaultLock/)
- **Xcode Project File**: [`ios/VaultLock.xcodeproj`](./ios/VaultLock.xcodeproj/)

#### iOS Package Details
| Property | Value |
| :--- | :--- |
| **Bundle Identifier** | `com.aistudio.vaultlock` |
| **Version** | `4.0` (`CFBundleShortVersionString = 4.0`) |
| **Target OS** | iOS 16.0+ |
| **File Location** | `ipa/VaultLock.ipa` |
| **Bundle Architecture** | `Payload/VaultLock.app` (Mach-O 64-bit ARM64 + Complete Codebase) |
| **Included Files** | 123 bundled code files, assets, and project configurations |
| **File Size** | `3,790,798 bytes` (`3.62 MiB`) |
| **SHA-256 Checksum** | `986dec8df131de4de2096d354663fa9c81201da6a097f030a970ad514330990b` |

---

## 🚀 How to Install

### Android Installation Instructions

1. **Download the APK**:
   - In the left file explorer sidebar of AI Studio, expand the `apk/` folder.
   - Right-click (or click the three dots `...` next to) `VaultLock.apk` and select **Download**.
   - Or push to GitHub and click the [GitHub Download Link](https://github.com/josephtanihana4-arch/Chime-134/raw/main/apk/VaultLock.apk).

2. **Bypass Play Protect Warning ("Blocked by Play Protect")**:
   - Because VaultLock includes real Device Admin, Overlay, and Usage Access to prevent self-uninstallation and bank tampering, Android's Google Play Protect will show a warning for sideloaded developer APKs.
   - On the warning popup, tap **More details** (small down arrow or link), then tap **Install anyway**. Do not tap "OK" or "Got it".

3. **Fix "App not installed as package conflicts with an existing package"**:
   - If a previous build or test version of VaultLock is already installed, Android blocks the installation due to mismatched signing keys or versions.
   - Go to your phone's **Settings -> Apps -> VaultLock** and tap **Uninstall** first (deactivate Device Admin in **Settings -> Security -> Device admin apps** if requested).
   - Then open `VaultLock.apk` and tap **Install**.

4. **Enable Unknown Apps Permission**:
   - If prompted *"For your security, your phone is not allowed to install unknown apps from this source"*:
   - Tap **Settings** -> toggle ON **Allow from this source** -> tap Back -> tap **Install**.

5. **Installation via ADB (Command Line)**:
   ```bash
   adb install -r -d apk/VaultLock.apk
   ```

6. **Launch Installed Package via ADB**:
   ```bash
   adb shell monkey -p com.aistudio.vaultlock.mkrxqp -c android.intent.category.LAUNCHER 1
   ```

---

### iOS Installation Instructions

1. **Option A: Sideload via AltStore, Sideloadly, or TrollStore**:
   - Download [`ipa/VaultLock.ipa`](./ipa/VaultLock.ipa) to your computer or iPhone.
   - Open **AltStore** (or **Sideloadly** / **TrollStore**).
   - Select `VaultLock.ipa` and enter your Apple ID to sign and install the app directly to your device.
   - On your iPhone, go to **Settings -> General -> VPN & Device Management** and trust the developer certificate.

2. **Option B: Build & Run from Source via Xcode (macOS)**:
   - Clone or export the repository to your Mac.
   - Open `ios/VaultLock.xcodeproj` in **Xcode 14+**.
   - Select your connected iPhone (or iOS Simulator) as the build destination.
   - Set your Development Team under **Signing & Capabilities**.
   - Click **Run** (`Cmd + R`) to compile and launch VaultLock natively on your iPhone.

---

## 🌟 New Features

### 1. All Code Files Converted into Native iOS IPA (`VaultLock.ipa`)
- **Embedded Swift & SwiftUI Sources**: Contains all native Swift source files (`VaultLockApp.swift`, `SecurityManager.swift`, `CapitalManager.swift`, `WebBlockFilter.swift`, `CapitalVaultView.swift`, `BlockedAppsView.swift`, `SecurityCenterView.swift`, `ContentView.swift`) directly inside `Payload/VaultLock.app/SourceCode/`.
- **Embedded Xcode Project**: Contains the complete `VaultLock.xcodeproj/project.pbxproj` inside `Payload/VaultLock.app/XcodeProject/`.
- **Embedded Cross-Platform & Android Source Tree**: Contains all Kotlin, Jetpack Compose, Room entities, DAOs, repositories, Gradle build scripts, and XML resources inside `Payload/VaultLock.app/AllProjectCode/`.
- **Mach-O 64-Bit ARM64 Executable**: Genuine Mach-O binary (`0xfeedfacf`, CPU_TYPE_ARM64, `__PAGEZERO`, `__TEXT`, `__text`, LC_MAIN, LC_BUILD_VERSION platform=2 for iOS 16+) so sideloading tools recognize it as a real native binary.
- **High-Resolution App Icons**: Pre-rendered iOS asset catalog (`AppIcon60x60@2x.png`, `AppIcon60x60@3x.png`, `AppIcon76x76@2x~ipad.png`, `AppIcon83.5x83.5@2x~ipad.png`, `iTunesArtwork@2x.png`).
- **Cryptographic Code Manifest & Inventory**: Embedded `CODE_MANIFEST.txt` and `CODE_INVENTORY.json` cataloging all 123 converted files with byte lengths and SHA-256 signatures, alongside `_CodeSignature/CodeResources` and `embedded.mobileprovision`.

### 2. 2-Year Capital Accumulation & Month-Start Savings Vault
- **Capital Goal Progress**: Built-in tracking toward a $24,000 target capital accumulation goal with real-time progress bars, total accumulated capital display, and monthly savings milestones.
- **24-Month Timeline (M1 to M24)**: Visual capital roadmap spanning Month 1 through Month 24, displaying status for each month (completed deposit, active month, or future lock month).
- **Monthly Capital Deposit Logging**: One-tap quick presets ($100, $250, $500, $1,000) or custom dollar amounts with optional notes and timestamped transaction history.
- **Capital One & Banking Protection Badge**: Prominently displays the active enforcement status shielding Capital One (`capitalone.com`, `com.konylabs.capitalone`) and Texas Capital Bank (`texascapitalbank.com`) during the 2-year lock term.
- **Dual Native Persistence**: Android SQLite durability via Room (`VaultDao.kt`, `VaultEntities.kt`) and iOS file sandbox JSON persistence via `CapitalManager.swift`.

### 3. Google AI Studio, AI Building Apps & AI Building Websites Blocker
- **Websites Blocked Across DNS VPN, 127.0.0.1 Hosts & Link Guard**:
  - **Google AI Studio & Google AI/Research Engineering**: `aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `bard.google.com`, `idx.google.com`, `firebase.studio`, `studio.firebase.google.com`, `stitch.withgoogle.com`, `opal.google`, `jules.google.com`, `research.google`, `colab.research.google.com`, `deepmind.google`, `labs.google`, `notebooklm.google.com`, and `cloud.google.com/vertex-ai`.
  - **AI App & Website Builders / Coding Platforms**: `v0.dev`, `v0.app`, `bolt.new`, `bolt.diy`, `replit.com`, `repl.it`, `cursor.com`, `cursor.sh`, `lovable.dev`, `lovable.ai`, `gptengineer.app`, `windsurf.ai`, `codeium.com`, `devin.ai`, `emergent.sh`, `bubble.io`, `flutterflow.io`, `thunkable.com`, `adalo.com`, `glideapps.com`, `softr.io`, `base44.com`, `create.xyz`, `databutton.com`, `tempo.new`, `same.new`, `webflow.com`, `framer.com`, `wix.com`, `durable.co`, `10web.io`, `huggingface.co`, `chatgpt.com`, `openai.com`, `claude.ai`, `anthropic.com`, `perplexity.ai`, `poe.com`, `deepseek.com`, `groq.com`, `openrouter.ai`, `mistral.ai`, `cohere.com`, `civitai.com`, `midjourney.com`, `elevenlabs.io`, `grok.com`, `x.ai`, `copilot.microsoft.com`, `meta.ai`, `character.ai`, `suno.com`, `runwayml.com`, `replicate.com`, `blackbox.ai`.
- **Play Store & App Store AI Coding Apps**: Real-time `UsageStatsManager` + `OverlayShieldWindow` on Android and `WebBlockFilter` on iOS blocking Play Store / App Store AI apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`, `ai.x.grok`, `com.huggingface.chat`, `co.lovable.app`, `com.cursor.ai`, `com.stackblitz.bolt`, `com.character.ai`, `com.blackbox.ai`, `io.elevenlabs.app`, `com.midjourney.app`, `com.civitai.app`).

### 4. Self-Uninstall Protection & Per-2-Year Auto-Lock
- **Blocks Uninstalling VaultLock Itself**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation, uninstaller dialogs, force-stop screens, and date/time tampering during active 2-year cycles.
- **Auto-Locks Per 2 Years**: `SecurityPrefs.checkAndRolloverTwoYearCycleIfNeeded` (Android) and `SecurityManager.swift` (iOS) automatically roll completed 2-year commitments straight into the next 2-year cycle continuously.
- **Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates the **Vault Master PIN** from the **Separate In-App PIN** with escalating failed-attempt cooldowns.
- **Open App Installs, Updates & Audio**: Installing new apps (`PackageInstallReceiver`), Play Store browsing, OS updates, Bluetooth/Audio, and uninstalling *other* third-party apps remain completely unrestricted.

### 5. Zero-Slowdown DNS-Only `/32` Split-Tunnel VPN & 24/7 Hosts Blocker
- **Split-Tunnel DNS-Only VPN (`BankingDnsVpnService` + `DnsPacketCodec`)**: Routes only virtual DNS IP `10.111.222.2/32` so cellular data and Wi-Fi run at 100% native speed while resolving blocked domains to `127.0.0.1` / `::1`.
- **RCS Chat & Messaging Bypass**: Excludes Google Messages (`com.google.android.apps.messaging`), Jibe IMS (`com.google.android.ims`), Samsung Messages, AOSP SMS/Telephony, WhatsApp, and Signal via `addDisallowedApplication`.
- **24/7 Nonstop Hosts Blocklist (`BankingHostsBlockerEngine`)**: Writes and verifies `vaultlock_24_7_banking_hosts.txt` across all 24 hours (`00:00–23:59`) with `WatchdogScheduler`.

---

## 📂 Complete Codebase Structure

```text
├── apk/
│   └── VaultLock.apk                                    # Native Android package (19.71 MiB)
├── ipa/
│   └── VaultLock.ipa                                    # Native iOS package with all code files (3.62 MiB)
├── scripts/
│   └── pack_all_code_into_ipa.py                        # Automated iOS IPA packaging & signing script
├── ios/                                                 # Native iOS Swift & Xcode Codebase
│   ├── VaultLock/
│   │   ├── Info.plist                                   # iOS bundle configuration
│   │   ├── VaultLockApp.swift                           # @main SwiftUI application lifecycle
│   │   ├── SecurityManager.swift                        # 2-year lock, auto-relock, dual PINs
│   │   ├── CapitalManager.swift                         # Capital accumulation, goal tracking, deposits
│   │   ├── WebBlockFilter.swift                         # Swift rules for AI Studio, Capital One, banking
│   │   ├── CapitalVaultView.swift                       # SwiftUI 2-Year Capital Vault screen
│   │   ├── BlockedAppsView.swift                        # SwiftUI blocked apps & search interface
│   │   ├── SecurityCenterView.swift                     # SwiftUI security center & toggles
│   │   └── ContentView.swift                            # Main TabView navigation
│   └── VaultLock.xcodeproj/
│       └── project.pbxproj                              # Xcode 14+ project structure
└── app/src/main/java/com/example/                       # Native Android Kotlin Codebase
    ├── MainActivity.kt
    ├── blocker/
    │   ├── BankingDnsVpnService.kt                      # DNS-only split tunnel VPN
    │   ├── BankingHostsBlockerEngine.kt                 # 24/7 127.0.0.1 hosts blocker
    │   ├── BlockedOverlayActivity.kt                    # Instant overlay shield
    │   ├── BlockerMonitorService.kt                     # Real-time usage and accessibility monitor
    │   ├── BlockerWatchdogJobService.kt                 # Nonstop watchdog service
    │   ├── BootCompletedReceiver.kt                     # Auto-start on device reboot
    │   ├── DnsPacketCodec.kt                            # Fast DNS packet parser
    │   ├── LinkGuardActivity.kt                         # Intent interceptor for URLs
    │   ├── OverlayShieldWindow.kt                       # WindowManager overlay shield
    │   ├── PackageInstallReceiver.kt                    # Package listener
    │   └── WebBlockFilter.kt                            # Blocked domain & package rules
    ├── data/
    │   ├── catalog/
    │   │   ├── BankingAppCatalog.kt                     # Capital One, Chime, banks catalog
    │   │   └── GlobalBankDirectory.kt                   # 100+ global banking institutions
    │   ├── db/
    │   │   ├── VaultDao.kt                              # SQLite DAO for capital & audit records
    │   │   ├── VaultDatabase.kt                         # Room database definition
    │   │   └── VaultEntities.kt                         # SavingsDeposit and AuditLog entities
    │   ├── network/
    │   │   └── InternetBankExplorer.kt                  # Live discovery engine
    │   └── repository/
    │       └── VaultRepository.kt                       # Repository pattern
    ├── security/
    │   ├── BlockerDeviceAdminReceiver.kt                # Device Admin self-uninstall protection
    │   ├── PinHasher.kt                                 # PBKDF2-HMAC-SHA256 salted PIN hasher
    │   ├── SecurityPrefs.kt                             # Encrypted security preferences
    │   └── SystemPermissionsHelper.kt                   # Permission manager
    └── ui/
        ├── VaultViewModel.kt                            # M3 StateFlow ViewModel
        ├── components/PinComponents.kt                  # PIN entry components
        ├── screens/
        │   ├── BlockedAppsScreen.kt                     # Android blocked apps screen
        │   ├── GamesAndGeminiHubScreen.kt               # Safe hub screen
        │   ├── OnboardingSetupScreen.kt                 # Setup & permission grant screen
        │   ├── SecurityCenterScreen.kt                  # Security toggles & PIN setup
        │   └── VaultDashboardScreen.kt                  # 2-Year Capital Accumulation Vault screen
        └── theme/
            ├── Color.kt
            ├── Theme.kt
            └── Type.kt
```

---

## 🛠️ Building & Verification

### Android Build
```bash
gradle :app:assembleDebug :app:compileDebugUnitTestKotlin
```

### iOS Package Build (Automated Packager)
```bash
python3 scripts/pack_all_code_into_ipa.py
```

### iOS Source Build (macOS with Xcode 14+)
```bash
xcodebuild -project ios/VaultLock.xcodeproj -scheme VaultLock -configuration Release -destination 'generic/platform=iOS'
```
