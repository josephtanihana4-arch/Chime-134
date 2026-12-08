#!/usr/bin/env python3

NEW_FEATURES_BLOCK = """## 💎 Core & New Features (APK & IPA — Zero Simulation)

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
   - Open **Security Center** to set your **Dual Separate 6-digit PINs** (Master PIN + Separate In-App PIN), arm your **12-Hourly Monday 9:00 PM lock** and **3-Month CalABLE lock**, tap **Sync All Code to 1 GB Store**, or tap **Play 25s Walkthrough Video** to review the interactive guide inside the app."""


def main():
    with open("README.md", "r", encoding="utf-8") as f:
        content = f.read()

    idx = content.find("## 💎 Core & New Features")
    if idx != -1:
        content = content[:idx] + NEW_FEATURES_BLOCK + "\n"

    with open("README.md", "w", encoding="utf-8") as f:
        f.write(content)
    print("✓ Updated README.md with all APK & IPA features + iOS IPA install guide")


if __name__ == "__main__":
    main()
