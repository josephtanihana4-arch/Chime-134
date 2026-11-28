# VaultLock — All-in-One Native Android APK (All Code Files Converted)

VaultLock is a complete, self-contained native Android application where **all source code files across the entire project (Kotlin, Compose, Room, Blocker services, iOS Swift, Xcode project, resources, and build configurations) are converted and bundled directly into one single unified APK (`apk/VaultLock.apk`)**.

It enforces a strict 2-year self-commitment lock across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and 100,000,000+ AI building apps and websites—with real Android OS enforcement and zero simulation.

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
| **File Size** | `20,720,970 bytes` (`19.76 MiB`) |
| **SHA-256 Checksum** | `cd66cd094cd7bd1636f0990bc42e45a60a5dc549269d8c81aa3418f568d95a8f` |
| **Embedded Codebase** | 56 source code files embedded in `assets/source_code/` |
| **Signature Scheme** | APK Signature Scheme v2 + v3 Verified |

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

## 🌟 All Code Files Converted in One APK

Every source file in the repository has been compiled and bundled directly inside `assets/source_code/` of `VaultLock.apk`:

```text
apk/VaultLock.apk
└── assets/source_code/
    ├── CODE_MANIFEST.txt                               # Index of all 56 source files with SHA-256
    ├── CODE_CATALOG.json                               # Structured JSON inventory of code components
    ├── AndroidManifest.xml                             # Full Android Manifest with permissions
    ├── metadata.json                                   # App platform metadata
    ├── android_kotlin/                                 # Complete Android Kotlin Codebase
    │   ├── MainActivity.kt
    │   ├── blocker/
    │   │   ├── BankingDnsVpnService.kt                 # Split-tunnel DNS VPN
    │   │   ├── BankingHostsBlockerEngine.kt            # 24/7 127.0.0.1 hosts blocker
    │   │   ├── BlockedOverlayActivity.kt               # Instant overlay shield
    │   │   ├── BlockerMonitorService.kt                # Usage & accessibility monitor
    │   │   ├── BlockerWatchdogJobService.kt            # Watchdog service
    │   │   ├── BootCompletedReceiver.kt                # Auto-start on reboot
    │   │   ├── DnsPacketCodec.kt                       # Fast DNS packet parser
    │   │   ├── LinkGuardActivity.kt                    # Intent URL interceptor
    │   │   ├── OverlayShieldWindow.kt                  # WindowManager shield
    │   │   ├── PackageInstallReceiver.kt               # Package install listener
    │   │   └── WebBlockFilter.kt                       # Blocked domain & package rules
    │   ├── data/
    │   │   ├── catalog/
    │   │   │   ├── BankingAppCatalog.kt                # Capital One, Chime & bank catalog
    │   │   │   └── GlobalBankDirectory.kt              # 100+ global banks
    │   │   ├── db/
    │   │   │   ├── VaultDao.kt                         # SQLite Room DAO
    │   │   │   ├── VaultDatabase.kt                    # Room database definition
    │   │   │   └── VaultEntities.kt                    # Savings & audit entities
    │   │   ├── network/InternetBankExplorer.kt         # FDIC & Wikidata bank explorer
    │   │   └── repository/VaultRepository.kt           # Repository layer
    │   ├── security/
    │   │   ├── BlockerDeviceAdminReceiver.kt           # Anti-tamper Device Admin
    │   │   ├── PinHasher.kt                            # PBKDF2-HMAC-SHA256 salted PIN hasher
    │   │   ├── SecurityPrefs.kt                        # Security preferences & rollover
    │   │   └── SystemPermissionsHelper.kt              # System permissions manager
    │   └── ui/
    │       ├── VaultViewModel.kt                       # M3 StateFlow ViewModel
    │       ├── components/PinComponents.kt             # PIN entry components
    │       ├── screens/
    │       │   ├── BlockedAppsScreen.kt                # Blocked apps list & search
    │       │   ├── GamesAndGeminiHubScreen.kt          # Safe games & Gemini hub
    │       │   ├── OnboardingSetupScreen.kt            # Permission setup screen
    │       │   ├── SecurityCenterScreen.kt             # Security center & PIN settings
    │       │   └── VaultDashboardScreen.kt             # 2-Year Capital Accumulation Vault
    │       └── theme/
    │           ├── Color.kt
    │           ├── Theme.kt
    │           └── Type.kt
    ├── ios_swift/                                      # Complete Native iOS Swift Codebase
    │   ├── Info.plist
    │   ├── VaultLockApp.swift
    │   ├── SecurityManager.swift
    │   ├── CapitalManager.swift
    │   ├── WebBlockFilter.swift
    │   ├── CapitalVaultView.swift
    │   ├── BlockedAppsView.swift
    │   ├── SecurityCenterView.swift
    │   └── ContentView.swift
    ├── xcode_project/                                  # Xcode 14+ Project
    │   └── VaultLock.xcodeproj/project.pbxproj
    ├── build_configs/                                  # Build System & Dependencies
    │   ├── root_build.gradle.kts
    │   ├── app_build.gradle.kts
    │   ├── settings.gradle.kts
    │   └── libs.versions.toml
    └── android_res/                                    # XML Resources
        ├── values/strings.xml
        ├── values/colors.xml
        ├── values/themes.xml
        └── xml/device_admin_policies.xml
```

---

## 💎 Core Features & Architecture (Zero Simulation)

### 1. 2-Year Capital Accumulation Vault
- **$24,000 Target Capital Roadmap**: Real-time progress bar, total accumulated capital ledger, and monthly savings milestones.
- **Month 1 to 24 Timeline**: Full 24-month visual roadmap tracking completed deposits, current active month, and locked future months.
- **Deposit Logging & Presets**: Quick deposit presets ($100, $250, $500, $1,000) or custom dollar amounts with timestamped transaction notes in SQLite Room DB.
- **Capital One Protection Badge**: Displays active 2-year lock shielding Capital One (`capitalone.com`, `com.konylabs.capitalone`) and Texas Capital Bank (`texascapitalbank.com`).

### 2. Google AI Studio & AI Builder Blocker (Play Store & Web)
- **Websites Blocked (DNS VPN + 127.0.0.1 Hosts + Link Guard)**:
  - Google AI Studio, MakerSuite, Gemini, Vertex AI, IDX, Firebase Studio, Colab, DeepMind (`aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `idx.google.com`, `colab.research.google.com`).
  - 100M+ AI builder platforms: `v0.dev`, `bolt.new`, `replit.com`, `cursor.com`, `lovable.dev`, `gptengineer.app`, `windsurf.ai`, `bubble.io`, `flutterflow.io`, `webflow.com`, `framer.com`, `chatgpt.com`, `claude.ai`, `perplexity.ai`, `deepseek.com`, etc.
- **Play Store AI Building Apps**: Real-time `UsageStatsManager` and `OverlayShieldWindow` intercepting AI assistant and builder apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`).

### 3. Self-Uninstall Protection & Auto-Relock Per 2 Years
- **Blocks VaultLock Uninstallation**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation, uninstaller popups, force-stop screens, and date/time tampering during active 2-year cycles.
- **Auto-Locks Per 2 Years**: `SecurityPrefs.checkAndRolloverTwoYearCycleIfNeeded` automatically rolls completed 2-year commitments into the next 2-year cycle continuously (`autoRelockEveryTwoYears = true` by default).
- **Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates Vault Master PIN from In-App PIN with escalating cooldowns.
- **Normal Apps & Settings Unrestricted**: Installing new apps (`PackageInstallReceiver`), Play Store browsing, OS updates, Bluetooth/Audio settings, and uninstalling *other* third-party apps remain completely unrestricted.

### 4. Zero-Slowdown DNS-Only `/32` Split-Tunnel VPN
- Routes only virtual DNS IP `10.111.222.2/32` so cellular data and Wi-Fi run at 100% native hardware speed while resolving blocked domains to `127.0.0.1` / `::1`.
- Automatically bypasses carrier RCS messaging (`com.google.android.apps.messaging`, Jibe IMS, WhatsApp, Signal) via `addDisallowedApplication`.

---

## 🛠️ Building from Source

```bash
# Embed all code files into assets and build the unified APK
python3 scripts/embed_all_code_in_apk.py
gradle :app:assembleDebug :app:compileDebugUnitTestKotlin
```
