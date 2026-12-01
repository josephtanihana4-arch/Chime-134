#!/usr/bin/env python3
import hashlib
import json
import os
import shutil

CATEGORY_LABELS = {
    "android_kotlin": "Android Kotlin",
    "android_tests": "Unit Tests",
    "android_res": "Android Resources",
    "ios_swift": "iOS Swift",
    "xcode_project": "Xcode Project",
    "build_configs": "Build Configs",
    "firebase_configs": "Firebase Configs",
    "scripts": "Build & Deploy Scripts",
    "registries": "20K Domain Registries",
    "docs": "Docs & Manifest",
}


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def copy_if_exists(src, dst):
    if os.path.exists(src):
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)


def copytree_clean(src, dst):
    if not os.path.exists(src):
        return
    shutil.copytree(
        src,
        dst,
        ignore=shutil.ignore_patterns(
            "__pycache__",
            "*.pyc",
            ".DS_Store",
            "*.apk",
            "*.ipa",
            "*.keystore",
            "*.jks",
        ),
    )


def infer_category(rel_path):
    norm = rel_path.replace("\\", "/")
    top = norm.split("/")[0]
    if top in CATEGORY_LABELS:
        return CATEGORY_LABELS[top]
    return "Docs & Manifest"


def main():
    root_dir = os.path.abspath(".")
    assets_dir = os.path.join(root_dir, "app", "src", "main", "assets", "source_code")

    if os.path.exists(assets_dir):
        shutil.rmtree(assets_dir)
    os.makedirs(assets_dir, exist_ok=True)

    # 1. Android Kotlin Sources
    copytree_clean("app/src/main/java/com/example", os.path.join(assets_dir, "android_kotlin"))
    print("✓ Embedded Android Kotlin codebase")

    # 2. Android Unit, Robolectric & Instrumented Tests
    copytree_clean("app/src/test", os.path.join(assets_dir, "android_tests"))
    copytree_clean("app/src/androidTest", os.path.join(assets_dir, "android_tests", "androidTest"))
    print("✓ Embedded Android unit, Robolectric & instrumented tests")

    # 3. All Android Resources & Manifest
    copytree_clean("app/src/main/res", os.path.join(assets_dir, "android_res"))
    copy_if_exists("app/src/main/AndroidManifest.xml", os.path.join(assets_dir, "AndroidManifest.xml"))
    print("✓ Embedded all Android resources (drawables, fonts, mipmaps, values, xml) & manifest")

    # 4. iOS Swift Sources & Xcode Project
    copytree_clean("ios/VaultLock", os.path.join(assets_dir, "ios_swift"))
    copytree_clean("ios/VaultLock.xcodeproj", os.path.join(assets_dir, "xcode_project", "VaultLock.xcodeproj"))
    print("✓ Embedded iOS Swift codebase & Xcode project")

    # 5. Build System, ProGuard & Gradle Wrapper
    build_dest = os.path.join(assets_dir, "build_configs")
    os.makedirs(build_dest, exist_ok=True)
    copy_if_exists("build.gradle.kts", os.path.join(build_dest, "root_build.gradle.kts"))
    copy_if_exists("app/build.gradle.kts", os.path.join(build_dest, "app_build.gradle.kts"))
    copy_if_exists("settings.gradle.kts", os.path.join(build_dest, "settings.gradle.kts"))
    copy_if_exists("gradle/libs.versions.toml", os.path.join(build_dest, "libs.versions.toml"))
    copy_if_exists("gradle.properties", os.path.join(build_dest, "gradle.properties"))
    copy_if_exists("app/proguard-rules.pro", os.path.join(build_dest, "proguard-rules.pro"))
    copytree_clean("gradle/wrapper", os.path.join(build_dest, "gradle_wrapper"))
    print("✓ Embedded Gradle build configs, version catalogs & wrapper")

    # 6. Firebase Configuration, Security Rules & Rules Tests
    firebase_dest = os.path.join(assets_dir, "firebase_configs")
    os.makedirs(firebase_dest, exist_ok=True)
    copy_if_exists("firebase.json", os.path.join(firebase_dest, "firebase.json"))
    copy_if_exists("firestore.rules", os.path.join(firebase_dest, "firestore.rules"))
    copy_if_exists("firestore.test.js", os.path.join(firebase_dest, "firestore.test.js"))
    copy_if_exists("firebase-blueprint.json", os.path.join(firebase_dest, "firebase-blueprint.json"))
    copy_if_exists("app/google-services.json", os.path.join(firebase_dest, "google-services.json"))
    print("✓ Embedded Firebase config, rules, tests & google-services.json")

    # 7. Automation & Packaging Scripts
    copytree_clean("scripts", os.path.join(assets_dir, "scripts"))
    print("✓ Embedded Python automation scripts")

    # 8. Documentation & Project Metadata
    docs_dest = os.path.join(assets_dir, "docs")
    os.makedirs(docs_dest, exist_ok=True)
    copy_if_exists("README.md", os.path.join(docs_dest, "README.md"))
    copy_if_exists(".env.example", os.path.join(docs_dest, "env.example"))
    copy_if_exists(".gitignore", os.path.join(docs_dest, "root.gitignore"))
    copy_if_exists("app/.gitignore", os.path.join(docs_dest, "app.gitignore"))
    copy_if_exists("metadata.json", os.path.join(assets_dir, "metadata.json"))
    print("✓ Embedded documentation & project metadata")

    # 8b. 20,000 Blocked Banks & 20,000 Allowlisted AI Resume Domain Registries
    copytree_clean("app/src/main/assets/registries", os.path.join(assets_dir, "registries"))
    print("✓ Embedded 20,000 blocked bank domains & 20,000 AI resume allowlist registries")

    # 9. Generate Master Code Catalog & Manifest
    manifest_lines = []
    files_list = []

    for dirpath, _, filenames in os.walk(assets_dir):
        for f in filenames:
            full_path = os.path.join(dirpath, f)
            rel_path = os.path.relpath(full_path, assets_dir).replace("\\", "/")
            f_size = os.path.getsize(full_path)
            f_hash = sha256_file(full_path)
            category = infer_category(rel_path)
            manifest_lines.append(f"[{category}] {rel_path} | {f_size} bytes | SHA256: {f_hash}")
            files_list.append({
                "path": rel_path,
                "category": category,
                "size": f_size,
                "sha256": f_hash,
            })

    files_list.sort(key=lambda item: item["path"])
    total_bytes = sum(item["size"] for item in files_list)
    vault_capacity_bytes = 2_684_354_560
    vault_capacity_mb = 2560
    catalog = {
        "title": "VaultLock All-Files-in-One APK Bundle (2.5 GB Download Store)",
        "version": "4.0",
        "architecture": "All Android Kotlin, Tests, Resources, iOS Swift, Xcode, Firebase, Scripts & Docs in One APK + 2.5 GB Persistent Download Store",
        "vaultCapacityBytes": vault_capacity_bytes,
        "vaultCapacityMb": vault_capacity_mb,
        "vaultSubdir": "code_vault_2_5gb",
        "totalFiles": len(files_list),
        "totalBytes": total_bytes,
        "files": files_list,
    }

    with open(os.path.join(assets_dir, "CODE_MANIFEST.txt"), "w") as f:
        f.write("# VaultLock All Project Files in APK Manifest (2.5 GB Download & Code Store)\n")
        f.write(f"# Total Files: {len(manifest_lines)} | Total Bundle Bytes: {total_bytes}\n")
        f.write(f"# Allocated On-Device Download & Code Store: {vault_capacity_mb} MB ({vault_capacity_bytes} bytes)\n\n")
        f.write("\n".join(sorted(manifest_lines)) + "\n")

    with open(os.path.join(assets_dir, "CODE_CATALOG.json"), "w") as f:
        json.dump(catalog, f, indent=2)

    print(f"✓ Created CODE_MANIFEST.txt and CODE_CATALOG.json ({len(manifest_lines)} files)")


if __name__ == "__main__":
    main()
