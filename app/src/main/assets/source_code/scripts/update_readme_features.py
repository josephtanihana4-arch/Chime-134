#!/usr/bin/env python3
import re

NEW_FEATURES_BLOCK = """## 💎 Core & New Features (Zero Simulation)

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
- **Bundled 25-Second MP4 Video Guide (`res/raw/vaultlock_usage_guide.mp4`)**: Native Android `VideoView` playback inside `UsageGuideVideoPlayer.kt` with Play/Pause, Replay, live progress scrubber, fullscreen modal viewer, and 5 clickable chapter chips (`0:00 Setup`, `0:05 CalABLE 3M`, `0:10 DNS & AI`, `0:15 Uninstall Seal`, `0:20 APK Code`).
- **5 Illustrated How-to-Use Guide Pictures (`res/drawable/img_guide_*.jpg`)**: Visual step-by-step cards covering dual-PIN & OS permission setup (`img_guide_setup_shield`), recurring 3-month CalABLE & Gov Savings lock (`img_guide_calable_six_month`), DNS-Only VPN & AI Studio blocker (`img_guide_internet_explorer`), self-uninstall protection & unrestricted popups (`img_guide_habit_learning`), and the All-Files APK Code & Live Diagnostics inspector (`img_guide_apk_code_diagnostics`).
- **Accessible Everywhere**: Launch directly from the **Vault Dashboard** banner (`Watch & Read`) or scroll in **Security Center** (`Pictures, Video & How-to-Use Guidelines`).

### 5. In-APK All-Files Code & SHA-256 Explorer (New)
- **Live `AssetManager` Reader (`EmbeddedCodeCatalog.kt`)**: Reads `assets/source_code/CODE_CATALOG.json` directly from inside the installed APK on Android with zero mock data.
- **Interactive Source Code Viewer (`EmbeddedCodeExplorerDialog.kt`)**: Filter every bundled file by category (`Android Kotlin`, `Unit Tests`, `Android Resources`, `iOS Swift`, `Xcode Project`, `Build Configs`, `Firebase Configs`, `Build & Deploy Scripts`, `Docs & Manifest`), search by filename or path, inspect full source code, and verify live SHA-256 digests against the manifest.

### 6. Live Protection Diagnostics & JSON Snapshot Export (New)
- **Real On-Device Verification (`VaultViewModel.buildLiveDiagnosticReportJson`)**: Checks live active `hosts` file integrity (existence, domain count, entry count, and SHA-256 checksum), 3-month Bank & AI lock unit status, 3-month CalABLE lock unit status, UsageStats/Overlay/DeviceAdmin/VPN/Watchdog health, and device freedom policy.
- **One-Tap Export (`SecurityCenterScreen`)**: Exports the live JSON diagnostic report (`vaultlock_live_diagnostics.json`) directly via Android's Storage Access Framework (`CreateDocument`).

### 7. 3-Month Capital Accumulation Vault
- **$3,000 Target Capital Roadmap**: Real-time progress bar, total accumulated capital ledger, and Month 1 to 3 visual milestones backed by SQLite Room DB.
- **Deposit Logging & Presets**: Quick deposit presets ($100, $250, $500, $1,000) or custom dollar amounts with timestamped transaction notes.
- **Capital One Protection Badge**: Displays active 3-month lock shielding Capital One (`capitalone.com`, `com.konylabs.capitalone`) and Texas Capital Bank (`texascapitalbank.com`).

### 8. CalABLE & Government Savings Account 3-Month Lock Unit (Apps & Websites)
- **Recurring 3-Month Self-Lock Cycle ("Unit Per 3 Months")**: `SecurityPrefs.startThreeMonthCalAbleCommitment` and `checkAndRolloverCalAbleThreeMonthCycleIfNeeded` enforce a real calendar 3-month commitment cycle (`Calendar.MONTH, 3`) that automatically renews every 3 months and seals disabling or temporary overrides during an active 3-month unit.
- **Websites Blocked Across All Enforcement Layers**: DNS-only VPN (`BankingDnsVpnService`), 127.0.0.1 hosts blocklist (`BankingHostsBlockerEngine`), `LinkGuardActivity`, and external browser/search/clipboard guards block CalABLE and government ABLE/TreasuryDirect portals (`calable.ca.gov`, `mycalable.com`, `portal.mycalable.com`, `calable.org`, `treasurer.ca.gov/calable`, `treasurydirect.gov`, `savewithable.com`, `ablenrc.org`, `stableaccount.com`, `ableunited.com`, `texasable.org`, `paable.com`, `mynyable.org`) while keeping unrelated `.gov` sites (`nih.gov`, `fdic.gov`, non-CalABLE `treasurer.ca.gov` pages) unrestricted.
- **Android Apps Blocked Without Simulation**: `BankingAppCatalog`, `BlockerMonitorService`, and `OverlayShieldWindow` detect and shield CalABLE, Vestwell/Sumday/Ascensus ABLE, and TreasuryDirect Android apps (`com.calable.app`, `com.mycalable.app`, `com.vestwell.able`, `com.sumday.able`, `com.ascensus.able`, `gov.treasury.treasurydirect`) using real `UsageStatsManager` monitoring.

### 9. Google AI Studio & AI Builder Blocker (Play Store & Web)
- **Websites Blocked (DNS VPN + 127.0.0.1 Hosts + Link Guard)**: Blocks Google AI Studio, MakerSuite, Gemini, Vertex AI, IDX, Firebase Studio, Colab, DeepMind (`aistudio.google.com`, `makersuite.google.com`, `ai.google.dev`, `gemini.google.com`, `idx.google.com`, `colab.research.google.com`) plus AI builders (`v0.dev`, `bolt.new`, `replit.com`, `cursor.com`, `lovable.dev`, `windsurf.ai`, `flutterflow.io`, `bubble.io`, `chatgpt.com`, `claude.ai`, `perplexity.ai`, `deepseek.com`, etc.).
- **Play Store AI Building Apps**: Real-time `UsageStatsManager` and `OverlayShieldWindow` intercepting AI assistant and builder apps (`com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, `ai.perplexity.app.android`, `com.replit.app`, `com.quora.poe`, `com.microsoft.copilot`, `com.deepseek.chat`).

### 10. Self-Uninstall Protection & Unrestricted Other Apps / Popups
- **Blocks VaultLock Self-Uninstallation**: `BlockerDeviceAdminReceiver` (`DevicePolicyManager`) and `BlockerMonitorService` shield Device Admin deactivation, App Info/Clear Data/Force Stop, and VaultLock tamper screens during active lock units.
- **Auto-Locks Per 3 Months**: `SecurityPrefs.checkAndRolloverThreeMonthCycleIfNeeded` continuously rolls completed 3-month commitments into the next 3-month cycle (`autoRelockEveryThreeMonths = true` by default).
- **Dual Separate PINs**: PBKDF2-HMAC-SHA256 salted verification separates Vault Master PIN from In-App PIN with escalating cooldowns.
- **Normal Apps, Uninstalling Other Apps & Popups Unrestricted**: Installing new apps (`PackageInstallReceiver`), Play Store browsing, Bluetooth Settings, OS Software Updates, system/permission/chooser popup windows, and uninstalling other third-party apps via `PackageInstaller` remain completely unrestricted.

### 11. Zero-Slowdown DNS-Only `/32` Split-Tunnel VPN
- Routes only virtual DNS IP `10.111.222.2/32` so cellular data and Wi-Fi run at 100% native hardware speed while resolving blocked domains to `127.0.0.1` / `::1`.
- Automatically bypasses carrier RCS messaging (`com.google.android.apps.messaging`, Jibe IMS, WhatsApp, Signal) via `addDisallowedApplication`.

### 12. Strict Phone Settings Lockdown + Forever Bluetooth & OS Software Update Settings (New)
- **Stay in Bluetooth Settings Forever (No Timeout)**: `BankingAppCatalog.isBluetoothOrMediaSettingsActivity`, `isPhoneSettingsScreenAllowed`, and `SecurityPrefs.grantBluetoothGraceWindow` keep Android Bluetooth Settings (`BluetoothSettings`, `BluetoothDashboardActivity`, `ConnectedDeviceDashboardActivity`, `com.android.bluetooth`, and nested `SubSettings` pairing flows) permanently accessible with zero expiration.
- **Stay in OS Software Update Settings Forever (No Timeout)**: `BankingAppCatalog.isSoftwareUpdateActivity`, `systemUpdatePackages`, and `SecurityPrefs.grantSoftwareUpdateGraceWindow` keep OS & OEM Software Update Settings (`SystemUpdateActivity`, `SoftwareUpdateFragment`, `com.samsung.android.fotaagent`, `com.wssyncmldm`, `com.google.android.gms.update.SystemUpdateActivity`, and nested `SubSettings` update screens) permanently accessible with zero expiration.
- **Blocks Factory Reset ("Factors") & Resetting This App (Zero Simulation)**: Using real `UsageStatsManager` event monitoring, `WindowManager` (`TYPE_APPLICATION_OVERLAY`), `BlockedOverlayActivity`, and `DevicePolicyManager`, `BlockerMonitorService` strictly blocks Phone Settings tampering (`com.android.settings`, `com.samsung.android.settings`, OEM Settings, Settings Search) including **Factory Reset** (`MasterClear`, `ResetDashboardActivity`, `FactoryReset`, `BackupAndReset`, `EraseAllData`, `Recovery`), **Resetting VaultLock** (`InstalledAppDetails`, `AppInfoDashboardActivity`, `AppStorageSettings`, `ManageApplications`, `ClearData`, `ClearStorage`, `ForceStop`, `Uninstall`), Device Admin removal, Date & Time tampering, VPN disabling, Developer Options, and Settings Homepage navigation—even if navigated from a Bluetooth or Software Update session.
- **Quick-Jump Shield Controls**: When Phone Settings is shielded, `OverlayShieldWindow` and `BlockedOverlayActivity` provide direct one-tap buttons to jump straight into **Bluetooth Settings (Always Allowed)** or **OS Software Update (Always Allowed)** without exposing any other Settings screen."""

def main():
    with open("README.md", "r", encoding="utf-8") as f:
        content = f.read()

    # Find start of features block
    idx = content.find("## 💎 Core & New Features")
    if idx != -1:
        content = content[:idx] + NEW_FEATURES_BLOCK
    
    with open("README.md", "w", encoding="utf-8") as f:
        f.write(content)
    print("✓ Updated README.md with comprehensive 12 features")

if __name__ == "__main__":
    main()
