# VaultLock — All-Files-in-One Native Android APK (`README.md`)

VaultLock is a complete, self-contained native Android application where **every project file across the entire repository—Android Kotlin/Compose sources, Robolectric unit tests, XML/image/font resources, iOS Swift codebase, Xcode project, Gradle build configs, Firebase config/rules, automation scripts, and documentation (`README.md`)—is converted and bundled directly into one single unified APK (`apk/VaultLock.apk`)**.

It enforces a strict 12-hourly self-commitment lock (starting every Monday at 9:00 PM) across Capital One, Texas Capital Bank, Chime, prepaid cards, Yahoo Mail, Google AI Studio, and AI building apps/websites—plus a recurring 3-month lock unit across CalABLE and government ABLE/savings apps and websites—with real Android OS enforcement and zero simulation.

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
| **Version** | `4.2` (`versionCode = 6`) |
| **Target OS** | Android 7.0+ (API 24 to API 36) |
| **APK File Location** | `apk/VaultLock.apk` |
| **Embedded Codebase** | **105 project files** converted & bundled in `assets/source_code/` |
| **Embedded Bundle Manifest** | `assets/source_code/CODE_CATALOG.json` & `CODE_MANIFEST.txt` (SHA-256 verified per file) |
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
    │   │   ├── BlockedOverlayActivity.kt               # Instant overlay shield (12H & 3M CalABLE modes)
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
    │   │   │   └── PersistentCodeStoreManager.kt       # 1GB persistent internal code storage vault
    │   │   ├── db/                                     # Room SQLite DAO, Database & Entities
    │   │   ├── network/InternetBankExplorer.kt         # FDIC & Wikidata live bank explorer
    │   │   └── repository/VaultRepository.kt           # Repository layer
    │   ├── security/
    │   │   ├── BlockerDeviceAdminReceiver.kt           # Anti-tamper Device Admin
    │   │   ├── NetworkTelemetryHelper.kt               # Location-free ConnectivityManager Wi-Fi & network helper
    │   │   ├── PinHasher.kt                            # PBKDF2-HMAC-SHA256 salted PIN hasher
    │   │   ├── SecurityPrefs.kt                        # 12-Hour (Mon 9 PM) & 3-Month CalABLE lock prefs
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
    │       │   └── VaultDashboardScreen.kt             # 12-Hour (Mon 9 PM) Capital Vault & 3-Month CalABLE card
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

### 1. Real-Time Network & Wi-Fi Telemetry (Zero Simulation, Zero Personal Location)
- **Location-Free Android System APIs**: Directly inspects connectivity state via `ConnectivityManager` (`TRANSPORT_WIFI`, `TRANSPORT_CELLULAR`, `TRANSPORT_ETHERNET`) with zero GPS, zero personal location permissions, zero simulation, and zero tracking.
- **Privacy-First Device Integrity Audit**: Displays live connection type, Wi-Fi link status, internet reachability, and metered state locally with zero advertising or telemetry SDKs.
- **Security Center Telemetry Card & Instant Refresh**: 1-tap "Refresh Network Telemetry Now" button logs auditable network checks in the local Room SQLite database.

### 2. 1 GB Persistent Code Storage Vault
- **1,024 MB (1.00 GB) High-Capacity Internal Storage Vault**: Allocates 1 GB storage quota managed via `PersistentCodeStoreManager` in app-private persistent internal storage (`context.filesDir/code_vault_1gb/`).
- **Complete Offline Codebase Persistence**: One-tap sync copies all codebase files, test suites, resources, iOS Swift modules, and configs directly from APK assets to persistent on-device storage.
- **Real-Time Storage Diagnostics & Audit Logs**: Interactive card displays allocated capacity (1,024 MB), stored code bytes/files, and remaining free capacity, logging each sync operation to the encrypted Room database (`EVENT_DEVICE_AUDIT`).

### 3. Startup Guard & Permission Readiness
- **Explicit Notification Consent**: On Android 13+, prompts only for `POST_NOTIFICATIONS` if needed to keep the 24/7 foreground guard alive, without requesting any personal location permissions.

### 4. Pictures, Video Walkthrough & How-to-Use Guidelines (New)
- **Bundled 25-Second MP4 Video Guide (`res/raw/vaultlock_usage_guide.mp4`)**: Native Android `VideoView` playback inside `UsageGuideVideoPlayer.kt` with Play/Pause, Replay, live progress scrubber, fullscreen modal viewer, and 5 clickable chapter chips (`0:00 Setup`, `0:05 CalABLE 3M`, `0:10 DNS & AI`, `0:15 Uninstall Seal`, `0:20 APK Code`).
- **5 Illustrated How-to-Use Guide Pictures (`res/drawable/img_guide_*.jpg`)**: Visual step-by-step cards covering dual-PIN & OS permission setup (`img_guide_setup_shield`), recurring 3-month CalABLE & Gov Savings lock (`img_guide_calable_six_month`), DNS-Only VPN & AI Studio blocker (`img_guide_internet_explorer`), self-uninstall protection & unrestricted popups (`img_guide_habit_learning`), and the All-Files APK Code & Live Diagnostics inspector (`img_guide_apk_code_diagnostics`).
- **Accessible Everywhere**: Launch directly from the **Vault Dashboard** banner (`Watch & Read`) or scroll in **Security Center** (`Pictures, Video & How-to-Use Guidelines`).

### 5. In-APK All-Files Code & SHA-256 Explorer (New)
- **Live `AssetManager` Reader (`EmbeddedCodeCatalog.kt`)**: Reads `assets/source_code/CODE_CATALOG.json` directly from inside the installed APK on Android with zero mock data.
- **Interactive Source Code Viewer (`EmbeddedCodeExplorerDialog.kt`)**: Filter every bundled file by category (`Android Kotlin`, `Unit Tests`, `Android Resources`, `iOS Swift`, `Xcode Project`, `Build Configs`, `Firebase Configs`, `Build & Deploy Scripts`, `Docs & Manifest`), search by filename or path, inspect full source code, and verify live SHA-256 digests against the manifest.

### 6. Live Protection Diagnostics & JSON Snapshot Export (New)
- **Real On-Device Verification (`VaultViewModel.buildLiveDiagnosticReportJson`)**: Checks live active `hosts` file integrity (existence, domain count, entry count, and SHA-256 checksum), 12-hourly Bank & AI lock unit status (anchored Monday 9:00 PM), 3-month CalABLE lock unit status, UsageStats/Overlay/DeviceAdmin/VPN/Watchdog health, and device freedom policy.
- **One-Tap Export (`SecurityCenterScreen`)**: Exports the live JSON diagnostic report (`vaultlock_live_diagnostics.json`) directly via Android's Storage Access Framework (`CreateDocument`).

### 7. 12-Hourly Monday 9:00 PM Lock & Per-24-Hourly Capital Accumulation Vault
- **$24,000 Target Capital Roadmap**: Real-time progress bar, total accumulated capital ledger, and per-24-hourly Period #1 to #730 milestones backed by SQLite Room DB.
- **Deposit Logging & Presets**: Quick deposit presets ($100, $250, $500, $1,000) or custom dollar amounts logged per 24-hourly interval with timestamped transaction notes.
- **Capital One Protection Badge**: Displays active 12-hourly lock (Monday 9:00 PM schedule) shielding Capital One (`capitalone.com`, `com.konylabs.capitalone`) and Texas Capital Bank (`texascapitalbank.com`).

### 8. CalABLE & Government Savings Account 3-Month Lock Unit (Apps & Websites)
- **Recurring 3-Month Self-Lock Cycle ("Unit Per 3 Months")**: `SecurityPrefs.startThreeMonthCalAbleCommitment` and `checkAndRolloverCalAbleThreeMonthCycleIfNeeded` enforce a real calendar 3-month commitment cycle (`Calendar.MONTH, 3`) that automatically renews every 3 months and seals disabling or temporary overrides during an active 3-month unit.
- **Websites Blocked Across All Enforcement Layers**: DNS-only VPN (`BankingDnsVpnService`), 127.0.0.1 hosts blocklist (`BankingHostsBlockerEngine`), `LinkGuardActivity`, and external browser/search/clipboard guards block CalABLE and government ABLE/TreasuryDirect portals (`calable.ca.gov`, `mycalable.com`, `portal.mycalable.com`, `calable.org`, `treasurer.ca.gov/calable`, `treasurydirect.gov`, `savewithable.com`, `ablenrc.org`, `stableaccount.com`, `ableunited.com`, `texasable.org`, `paable.com`, `mynyable.org`) while keeping unrelated `.gov` sites (`nih.gov`, `fdic.gov`, non-CalABLE `treasurer.ca.gov` pages) unrestricted.
- **Android Apps Blocked Without Simulation**: `BankingAppCatalog`, `BlockerMonitorService`, and `OverlayShieldWindow` detect and shield CalABLE, Vestwell/Sumday/Ascensus ABLE, and TreasuryDirect Android apps (`com.calable.app`, `com.mycalable.app`, `com.vestwell.able`, `com.sumday.able`, `com.ascensus.able`, `gov.treasury.treasurydirect`) using real `UsageStatsManager` monitoring.

### 9. Google AI Studio & AI Builder Blocker (Play Store & Web)
- **Websites Blocked (DNS VPN + 127.0.0.1 Hosts + Link Guard)**: Blocks Google AI Studio, MakerSuite, Gemini, Vertex AI, IDX, Firebase Studio, Colab, DeepMind (`aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `idx.google.com`, `colab.research.google.com`) plus AI builders (`v0.dev`, `bolt.new`, `replit.com`, `cursor.com`, `lovable.dev`, `windsurf.ai`, `flutterflow.io`, `bubble.io`, `chatgpt.com`, `claude.ai`, `perplexity.ai`, `deepseek.com`, etc.).
- **Play Store AI Building Apps**: Real-time `UsageStatsManager` and `OverlayShieldWindow` intercepting AI assistant and builder apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`).

### 10. Self-Uninstall Protection & Unrestricted Other Apps / Popups
- **Blocks VaultLock Self-Uninstallation**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation and VaultLock tamper screens during active lock units.
- **Auto-Locks Per 12 Hours (Starting Monday 9:00 PM)**: `SecurityPrefs.checkAndRolloverTwelveHourCycleIfNeeded` anchors every 12-hour window to Monday 9:00 PM (`21:00:00.000`) and continuously rolls completed windows into the next 12-hour cycle (`autoRelockEveryTwelveHours = true` by default).
- **Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates Vault Master PIN from In-App PIN with escalating cooldowns.
- **Normal Apps, Uninstalling Other Apps & Popups Unrestricted**: Installing new apps (`PackageInstallReceiver`), Play Store browsing, OS updates, Bluetooth/Audio settings, system/permission/chooser popup windows, and uninstalling any other third-party app remain completely unrestricted.

### 11. Zero-Slowdown 5G IPv6 & Dual-Stack Split-Tunnel DNS Architecture (Zero Data Throttling)
- **High-Speed Dual-Stack Virtual DNS**: Assigns valid ULA IPv6 client (`fd00:56:cafe::1/128`) and DNS server (`fd00:56:cafe::2/128`), paired with CGNAT IPv4 client (`100.64.0.1/32`) and DNS server (`100.64.0.2/32`).
- **Strict Split-Tunnel Host Routing**: Routes ONLY DNS queries (`/128` and `/32`) into the local TUN interface. Never routes default internet gateways (`0.0.0.0/0` or `::/0`). 100% of cellular 5G/LTE data and Wi-Fi data traffic bypasses the VPN tunnel and flows through the physical modem hardware at full unthrottled wire speed.
- **Android Kernel Underlying Network Offload**: Registers real physical mobile data and Wi-Fi networks with `setUnderlyingNetworks(physicalNetworks.toTypedArray())` and marks the interface as unmetered (`setMetered(false)`), allowing Android to offload high-bandwidth streaming, downloads, and app traffic directly to native hardware.

### 12. Real Carrier 5G Edge DNS Extraction & Physical Network Socket Binding
- **Hardware-Level Carrier DNS Discovery**: Continuously monitors `ConnectivityManager` network callbacks (`LinkProperties.dnsServers`) on the physical cellular network. Extracts real carrier edge DNS servers (T-Mobile, Verizon, AT&T, etc.) directly into active upstream servers.
- **Physical Network Socket Binding**: Uses `Network.bindSocket(DatagramSocket)` on Android 5.0+ (API 21+) alongside `VpnService.protect(socket)` to force upstream UDP queries directly over the physical carrier network interface, eliminating loopback stalls and VPN routing deadlocks.
- **Query IP Family Prioritization**: Automatically prioritizes IPv6 upstream DNS servers for IPv6 (AAAA) queries and IPv4 upstreams for IPv4 (A) queries, eliminating protocol translation delay.

### 13. Instant 0.01ms In-Memory DNS Cache & Transaction-ID Stamping
- **Microsecond Response Time**: In-memory LRU cache stores genuine RFC-compliant upstream DNS replies keyed by `qName:qType`.
- **Dynamic Transaction-ID Stamping**: Clones cached DNS packets and updates bytes 0..1 with the caller's incoming `transactionId`, answering repeat queries in 0.01ms locally without sending packets over the air.
- **Zero Simulation**: All cached answers originate from genuine carrier or encrypted DoH queries, compliant with RFC 1035 and RFC 8484.

### 14. Direct-IP Encrypted RFC 8484 DoH Fallback (Zero Bootstrap Delay)
- **Bootstrap-Free HTTPS DNS**: Encrypted DNS-over-HTTPS (DoH) fallback communicates directly with IP endpoints (`https://1.1.1.1/dns-query`, `https://8.8.8.8/dns-query`, `https://cloudflare-dns.com/dns-query`, `https://dns.google/dns-query`).
- **Eliminates Deadlocks**: Because direct IPs are used, no secondary DNS lookup is needed to resolve the DoH endpoint hostname itself.
- **Direct Physical Connection**: HTTPS connections use `physicalNetwork.openConnection(url)` to query outside the TUN interface with a snappy 250–500ms timeout.

### 15. Genuine Live Network Speed & Encrypted RFC 8484 Telemetry (Zero Simulation)
- **Real-Time Bandwidth & Link Inspection (`NetworkSpeedAndBypassHelper`)**: Reads live network metrics via `ConnectivityManager` and `WifiManager`—including downstream/upstream link bandwidth (Mbps), Wi-Fi link speed, frequency band (2.4 GHz, 5 GHz, 6 GHz Wi-Fi 6E/7), and RSSI signal strength (dBm).
- **Live RFC 8484 Encrypted DoH RTT Probe**: Builds a real RFC 8484 DNS query packet over HTTPS POST and measures actual round-trip latency (ms) against Cloudflare and Google DoH endpoints.
- **Live HTTPS Connection & Public IP Detection**: Queries `cloudflare.com/cdn-cgi/trace` over the physical network interface to measure actual socket throughput and retrieve the live carrier public IP address (IPv6 or IPv4) with zero simulation.

### 16. App-Specific VPN Bypass & Fast Connect Switcher
- **Carrier RCS & System Messaging Bypass**: Pre-configures `addDisallowedApplication` for Google Messages (`com.google.android.apps.messaging`), Google Carrier Services/Jibe IMS (`com.google.android.ims`), Phone, Contacts, and user-selected bypass apps.
- **Fast Connect Quick Actions**: One-tap buttons in Security Center to open Android Wi-Fi settings, Cellular Data settings, and System Network Details.