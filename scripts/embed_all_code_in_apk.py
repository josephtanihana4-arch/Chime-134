#!/usr/bin/env python3
import os
import shutil
import hashlib
import json

def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()

def main():
    root_dir = os.path.abspath(".")
    assets_dir = os.path.join(root_dir, "app", "src", "main", "assets", "source_code")
    
    if os.path.exists(assets_dir):
        shutil.rmtree(assets_dir)
    os.makedirs(assets_dir, exist_ok=True)

    # 1. Android Kotlin Sources
    android_dest = os.path.join(assets_dir, "android_kotlin")
    shutil.copytree("app/src/main/java/com/example", android_dest)
    print("✓ Embedded Android Kotlin codebase")

    # 2. iOS Swift Sources
    ios_dest = os.path.join(assets_dir, "ios_swift")
    shutil.copytree("ios/VaultLock", ios_dest)
    print("✓ Embedded iOS Swift codebase")

    # 3. Xcode Project
    xcode_dest = os.path.join(assets_dir, "xcode_project")
    shutil.copytree("ios/VaultLock.xcodeproj", os.path.join(xcode_dest, "VaultLock.xcodeproj"))
    print("✓ Embedded Xcode project")

    # 4. Android XML Resources & Manifest
    res_dest = os.path.join(assets_dir, "android_res")
    shutil.copytree("app/src/main/res/values", os.path.join(res_dest, "values"))
    shutil.copytree("app/src/main/res/xml", os.path.join(res_dest, "xml"))
    shutil.copy("app/src/main/AndroidManifest.xml", os.path.join(assets_dir, "AndroidManifest.xml"))
    print("✓ Embedded Android XML resources & manifest")

    # 5. Build System & Dependency Catalogs
    build_dest = os.path.join(assets_dir, "build_configs")
    os.makedirs(build_dest, exist_ok=True)
    shutil.copy("build.gradle.kts", os.path.join(build_dest, "root_build.gradle.kts"))
    shutil.copy("app/build.gradle.kts", os.path.join(build_dest, "app_build.gradle.kts"))
    shutil.copy("settings.gradle.kts", os.path.join(build_dest, "settings.gradle.kts"))
    shutil.copy("gradle/libs.versions.toml", os.path.join(build_dest, "libs.versions.toml"))
    shutil.copy("metadata.json", os.path.join(assets_dir, "metadata.json"))
    print("✓ Embedded build configs & version catalogs")

    # 6. Generate Master Code Catalog & Manifest
    manifest_lines = []
    catalog = {
        "title": "VaultLock All-in-One Codebase",
        "version": "4.0",
        "architecture": "Dual Native Android (Kotlin + Room) & iOS (SwiftUI + Xcode)",
        "files": []
    }

    for dirpath, _, filenames in os.walk(assets_dir):
        for f in filenames:
            full_path = os.path.join(dirpath, f)
            rel_path = os.path.relpath(full_path, assets_dir)
            f_size = os.path.getsize(full_path)
            f_hash = sha256_file(full_path)
            manifest_lines.append(f"{rel_path} | {f_size} bytes | SHA256: {f_hash}")
            catalog["files"].append({
                "path": rel_path,
                "size": f_size,
                "sha256": f_hash
            })

    with open(os.path.join(assets_dir, "CODE_MANIFEST.txt"), "w") as f:
        f.write("# VaultLock All Code Files in APK Manifest\n")
        f.write(f"# Total Files: {len(manifest_lines)}\n\n")
        f.write("\n".join(sorted(manifest_lines)) + "\n")

    with open(os.path.join(assets_dir, "CODE_CATALOG.json"), "w") as f:
        json.dump(catalog, f, indent=2)

    print(f"✓ Created CODE_MANIFEST.txt and CODE_CATALOG.json ({len(manifest_lines)} files)")

if __name__ == "__main__":
    main()
