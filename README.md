# VaultLock (v4.0)

**[⬇️ Direct Download: VaultLock.apk (v4.0 — 18.8 MB)](./apk/VaultLock.apk?raw=true)** · **[Browse APK Folder](./apk/VaultLock.apk)**

**VaultLock** is a standalone Android commitment and self-lock application written in **Kotlin** and **Jetpack Compose**. Every Kotlin source file, Room database schema, background guard service, security receiver, and Material 3 UI resource is compiled and packaged into **one unified Android APK** (`apk/VaultLock.apk`).

All enforcement operates via **100% real Android OS APIs** (`UsageStatsManager`, `SYSTEM_ALERT_WINDOW`, `DevicePolicyManager`, `PackageManager`, and HTTP/HTTPS `ACTION_VIEW` intent filtering) with **zero VPN, zero DNS proxying, zero built-in browser, and zero simulation**.

---

## Direct APK Download Link

| Package | Version | Application ID | Size | Direct Download Link |
| :--- | :--- | :--- | :--- | :--- |
| **VaultLock.apk** | `4.0` (code `4`) | `com.aistudio.vaultlock.mkrxqp` | `18.8 MB` (`18,843,618` bytes) | **[⬇️ Download VaultLock.apk](./apk/VaultLock.apk?raw=true)** |

- **Direct Repo Raw Download Link:** [`apk/VaultLock.apk?raw=true`](./apk/VaultLock.apk?raw=true)
- **SHA-256 Checksum:** `dd52c489c8f51bcbc822ec7b7c8de967300578325f7c267d06d1b4cd982f530e`
- **Your Private GitHub Direct Download Links (after running `git push -u origin main --tags`):**
  - **Raw File Link:** `https://github.com/<YOUR_GITHUB_USERNAME>/<YOUR_REPOSITORY_NAME>/raw/main/apk/VaultLock.apk`
  - **Release Asset Link:** `https://github.com/<YOUR_GITHUB_USERNAME>/<YOUR_REPOSITORY_NAME>/releases/download/v4.0.0/VaultLock.apk`

---

## All New Features Included in This Unified APK

### 1. Google Search & Browser Query Forbidden Bank Detector
- **Real-Time Search Interception:** Automatically inspects search queries and URL parameters entered into Google Search (`google.com`), Bing, DuckDuckGo, and Yahoo Search.
- **Smart Query Analysis:** Detects when a user searches for forbidden banking login portals (e.g., "Chime login", "Netspend login", "Wells Fargo online banking signin").
- **Instant Shield Blocking:** Intercepts the search intent immediately, blocking the request and displaying the VaultLock shield with redirection to the Cool Games & Gemini Focus Hub.

### 2. Built-In Google Research Engineering & AI Feature Detector
- **Automatic Platform Detection:** Detects and blocks Google Research Engineering and experimental AI platforms across external browsers and installed packages:
  - `research.google`, `research.google.com`, `google.com/research`
  - `deepmind.google`, `deepmind.com`
  - `labs.google`, `labs.google.com`, `google.com/labs`, `experiments.withgoogle.com`
  - `colab.research.google.com`, `colab.google`, `colab.google.com`
  - `notebooklm.google`, `notebooklm.google.com`
  - `aistudio.google.com`, `makersuite.google.com`, `ai.studio`, `ai.google.dev`, `developers.generativeai.google`
  - `console.cloud.google.com/vertex-ai`, `cloud.google.com/vertex-ai`, `cloud.google.com/generative-ai-studio`

### 3. Auto-Learning Bank Login Portal Engine (Auto-Learn & Block)
- **Dynamic Login Detection & Canonicalization:** Automatically inspects bank login links (including full tracking URLs such as `https://app.chime.com/login?_gl=...`), strips transient session/tracking parameters (`_gl=`, `session=`, `redirect=`), and extracts the canonical portal rule (e.g., `app.chime.com/login`).
- **Permanent Auto-Learning:** Once any banking or prepaid login portal is detected, VaultLock persists it into the encrypted `learnedBankPortals` and `customBlockedUrls` rules and logs an `EVENT_PORTAL_LEARNED` audit event. Any future login attempt on any external browser is intercepted immediately.

### 4. External Browser Guard (Zero In-App Browser)
- **No Built-In WebView Browser:** VaultLock contains **zero** built-in browser screens inside the APK.
- **System Browser Protection:** `LinkGuardActivity` intercepts HTTP/HTTPS link navigation at priority `999` across external browsers (**Chrome**, **Samsung Internet**, **Firefox**, **Microsoft Edge**, **Brave**, **Opera**, **DuckDuckGo**), blocking banking, Chime, Yahoo Mail, and Google Research/AI portals while forwarding safe links straight to your installed external browser.

### 5. Sealed 2-Year Self-Lock Unit & Dual Separate PIN Architecture
- **Dual Distinct 6-Digit PINs:** Enforces a **Vault Master PIN** (seals the 2-year lock) and a **Separate In-App PIN** (must be strictly different from the Master PIN). Protected with salted `PBKDF2WithHmacSHA256` hashing and brute-force cooldown timers.
- **No Uninstalling or Inactivity Per 2-Year Unit:** Locks protection continuously for 24 months with automatic cycle rollover (`autoRelockEveryTwoYears`). `BlockerDeviceAdminReceiver` and `BlockerMonitorService` block uninstallation, App Info tampering, Force Stop, Usage Access revocation, and Factory Reset attempts.

### 6. Allowed Freely: Non-Bank App Uninstallation & Phone Settings
- **Free Non-Bank Management:** Users can freely install and uninstall non-bank apps, games, social apps, music/audio players, Bluetooth companion tools, or unwanted news popups/bloatware.
- **Phone Setup & OS Updates Preserved:** Android Software Updates (`fotaagent`, `wssyncmldm`, Play System updates) and Bluetooth pairing settings remain accessible.

### 7. Cool Games & Gemini Focus Hub
- **Built-In Redirection from Block Shield:** Blocked attempts offer instant redirection to the offline **Cool Games & Gemini Focus Hub** featuring an interactive reflex trainer game and on-device savings focus insights (zero chat box UI).

---

## Quick Device Installation Guide

1. Download **[`apk/VaultLock.apk`](./apk/VaultLock.apk)** onto your Android phone.
2. Tap `VaultLock.apk` in your Files app and allow **Install unknown apps** when prompted.
3. Open **VaultLock** and complete the 4-step setup:
   - Set your **Vault Master PIN**.
   - Set your **Separate In-App PIN** (must differ from Master PIN).
   - Enable **Usage Access**, **Display Over Other Apps**, and **Device Administrator** for real-time tamper-resistant enforcement.

---

## Private Separate Repository & Release Setup (No Public Store Publishing)

To host this project in its own **private** Git repository and generate an independent download link without releasing the package publicly:

1. Create a new **Private** repository on GitHub (e.g., `vaultlock-android-guard`). Do not initialize it with another README.
2. Push this repository (the single unified `apk/VaultLock.apk` is already committed on `main`):
   ```bash
   git remote add origin https://github.com/<YOUR_GITHUB_USERNAME>/<YOUR_REPOSITORY_NAME>.git
   git push -u origin main --tags
   ```
3. On GitHub, open **Releases -> Draft a new release**, create tag `v4.0.0`, attach **`apk/VaultLock.apk`**, and click **Publish release**.
4. Direct release download link:
   ```
   https://github.com/<YOUR_GITHUB_USERNAME>/<YOUR_REPOSITORY_NAME>/releases/download/v4.0.0/VaultLock.apk
   ```

---

## Single APK Source Conversion & Verification Commands

All 26 Kotlin source files under `app/src/main/java/com/example/` and all Android XML/font/drawable resources compile directly into one APK (`apk/VaultLock.apk`):

```bash
# Convert all code and resources into one unified APK
gradle :app:assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk apk/VaultLock.apk

# Run all local JVM & Robolectric verification tests (33 tasks)
gradle :app:testDebugUnitTest
```
