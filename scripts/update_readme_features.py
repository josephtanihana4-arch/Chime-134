#!/usr/bin/env python3
import re

DATA_CATALOG_TREE_OLD = """    │   │   ├── catalog/
    │   │   │   ├── BankingAppCatalog.kt                # Banks, AI apps, CalABLE & system popup exclusions
    │   │   │   ├── EmbeddedCodeCatalog.kt              # In-APK AssetManager code & SHA-256 verifier
    │   │   │   └── GlobalBankDirectory.kt              # Global bank & CalABLE portal directory"""

DATA_CATALOG_TREE_NEW = """    │   │   ├── catalog/
    │   │   │   ├── BankingAppCatalog.kt                # Banks, AI apps, CalABLE & system popup exclusions
    │   │   │   ├── EmbeddedCodeCatalog.kt              # In-APK AssetManager code & SHA-256 verifier
    │   │   │   ├── GlobalBankDirectory.kt              # Global bank & CalABLE portal directory
    │   │   │   └── PersistentCodeStoreManager.kt       # 1GB persistent internal code storage vault"""

LOCATION_FEATURE_SECTION_OLD = """### 1. Real-Time Location, Wi-Fi & Data Telemetry (Zero Simulation, No Spyware) (New)
- **100% Genuine Android System APIs**: Directly queries device hardware sensors and system services via Android `LocationManager` (`GPS_PROVIDER`, `NETWORK_PROVIDER`), `WifiManager`, and `ConnectivityManager` with zero simulation, mock data, or fake readings.
- **Privacy-First Personal Device Security Audit**: Telemetry is strictly local and user-facing for personal device integrity auditing. Displays real-time GPS coordinates (latitude, longitude), altitude, speed, connected Wi-Fi SSID, and active data network (Wi-Fi Broadband, Cellular Data, Ethernet, Offline, metered status). Zero spyware behavior, zero remote tracking, and zero advertising SDKs.
- **Explicit User Consent & System Permission Popups**: Interactive runtime permission workflows for `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and `ACCESS_BACKGROUND_LOCATION` using Android Jetpack Compose ActivityResultContracts and official Android system permission prompt popups.
- **Security Center Telemetry Card & Instant Refresh**: Real-time card in Security Center displaying GPS coordinates, altitude, speed, connected Wi-Fi SSID, and connection status with a 1-tap "Refresh Location & Wi-Fi Now" button. Every query logs an auditable security event in the local encrypted Room SQLite database.
- **Google Play Services Location Integration**: Integrates `com.google.android.gms:play-services-location:21.3.0` in `build.gradle.kts`, validated via `restricted_check` for Google Play policy compliance."""

LOCATION_FEATURE_SECTION_NEW = """### 1. Real-Time Location, Wi-Fi & Data Telemetry (Zero Simulation, No Spyware) (New)
- **100% Genuine Android System APIs**: Directly queries device hardware sensors and system services via Android `LocationManager` (`GPS_PROVIDER`, `NETWORK_PROVIDER`), `WifiManager`, and `ConnectivityManager` with zero simulation, mock data, or fake readings.
- **Privacy-First Personal Device Security Audit**: Telemetry is strictly local and user-facing for personal device integrity auditing. Displays real-time GPS coordinates (latitude, longitude), altitude, speed, connected Wi-Fi SSID, and active data network (Wi-Fi Broadband, Cellular Data, Ethernet, Offline, metered status). Zero spyware behavior, zero remote tracking, and zero advertising SDKs.
- **Explicit User Consent & Step-by-Step Pop-up Acceptance**: Clear interactive instructions on how to accept the Android location permission pop-up ("While using the app" / "Only this time" or "Allow all the time").
- **Built-in Lookup on Google & YouTube**: One-tap "Lookup on Google" button to view live coordinates on Google Maps or perform Google security lookups, and one-tap "Lookup on YouTube" button to access location permission video tutorials and device setup guides.
- **Security Center Telemetry Card & Instant Refresh**: Real-time card in Security Center displaying GPS coordinates, altitude, speed, connected Wi-Fi SSID, and connection status with a 1-tap "Refresh Location & Wi-Fi Now" button. Every query logs an auditable security event in the local encrypted Room SQLite database.
- **Google Play Services Location Integration**: Integrates `com.google.android.gms:play-services-location:21.3.0` in `build.gradle.kts`, validated via `restricted_check` for Google Play policy compliance.

### 2. 1 GB Persistent Code Storage Vault (New)
- **1,024 MB (1.00 GB) High-Capacity Internal Storage Vault**: Allocates 1 GB storage quota managed via `PersistentCodeStoreManager` in app-private persistent internal storage (`context.filesDir/code_vault_1gb/`).
- **Complete Offline Codebase Persistence**: One-tap sync copies all 104 codebase files, test suites, resources, iOS Swift modules, and configs directly from APK assets to persistent on-device storage.
- **Real-Time Storage Diagnostics & Audit Logs**: Interactive card displays allocated capacity (1,024 MB), stored code bytes/files, and remaining free capacity, logging each sync operation to the encrypted Room database (`EVENT_DEVICE_AUDIT`)."""

def update_file(path):
    with open(path, "r", encoding="utf-8") as f:
        content = f.read()

    # 1. Update project file count
    content = re.sub(r"\*\*\d+ project files\*\*", "**104 project files**", content)
    content = re.sub(r"\d+ project files across", "104 project files across", content)

    # 2. Update catalog tree
    if DATA_CATALOG_TREE_OLD in content:
        content = content.replace(DATA_CATALOG_TREE_OLD, DATA_CATALOG_TREE_NEW)

    # 3. Update location and 1GB storage features
    if LOCATION_FEATURE_SECTION_OLD in content:
        content = content.replace(LOCATION_FEATURE_SECTION_OLD, LOCATION_FEATURE_SECTION_NEW)

    with open(path, "w", encoding="utf-8") as f:
        f.write(content)
    print(f"✓ Updated {path}")

if __name__ == "__main__":
    update_file("README.md")
