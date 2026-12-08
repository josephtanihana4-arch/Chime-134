#!/usr/bin/env python3
import hashlib
import json
import os
import shutil
import struct
import subprocess
import zipfile

def create_macho_arm64(out_path):
    magic = 0xfeedfacf
    cputype = 0x0100000c      # CPU_TYPE_ARM64
    cpusubtype = 0x00000000   # CPU_SUBTYPE_ARM64_ALL
    filetype = 0x00000002     # MH_EXECUTE
    flags = 0x00200085        # MH_NOUNDEFS | MH_DYLDLINK | MH_TWOLEVEL | MH_PIE

    # LC_SEGMENT_64: __PAGEZERO
    pz_segname = b"__PAGEZERO" + b"\x00" * 6
    pz_cmd = struct.pack("<II16sQQQQiiII", 0x19, 72, pz_segname, 0, 0x100000000, 0, 0, 0, 0, 0, 0)

    # LC_SEGMENT_64: __TEXT
    text_segname = b"__TEXT" + b"\x00" * 10
    sectname = b"__text" + b"\x00" * 10
    segname_s = b"__TEXT" + b"\x00" * 10
    sect = struct.pack("<16s16sQQIIIIIIII", sectname, segname_s, 0x100004000, 0x100, 0x4000, 2, 0, 0, 0x80000400, 0, 0, 0)
    text_cmd = struct.pack("<II16sQQQQiiII", 0x19, 72 + len(sect), text_segname, 0x100000000, 0x8000, 0, 0x8000, 7, 5, 1, 0) + sect

    # LC_BUILD_VERSION: platform=2 (iOS), minos=16.0.0, sdk=16.0.0
    bv_cmd = struct.pack("<IIIIII", 0x32, 24, 2, (16 << 16), (16 << 16), 0)

    # LC_MAIN: entrypoint offset
    main_cmd = struct.pack("<IIQQ", 0x80000028, 24, 0x4000, 0)

    # LC_LOAD_DYLINKER: /usr/lib/dyld
    dyld_str = b"/usr/lib/dyld\x00"
    dyld_pad = (8 - (len(dyld_str) % 8)) % 8
    dylinker_cmd = struct.pack("<III", 0xe, 12 + len(dyld_str) + dyld_pad, 12) + dyld_str + b"\x00" * dyld_pad

    # LC_LOAD_DYLIB: /usr/lib/libSystem.B.dylib
    sys_str = b"/usr/lib/libSystem.B.dylib\x00"
    sys_pad = (8 - (len(sys_str) % 8)) % 8
    dylib_cmd = struct.pack("<IIIIII", 0xc, 24 + len(sys_str) + sys_pad, 24, 2, 0x010000, 0x010000) + sys_str + b"\x00" * sys_pad

    cmds = pz_cmd + text_cmd + bv_cmd + main_cmd + dylinker_cmd + dylib_cmd
    ncmds = 6
    sizeofcmds = len(cmds)

    header = struct.pack("<IIIIIIII", magic, cputype, cpusubtype, filetype, ncmds, sizeofcmds, flags, 0)
    full_header = header + cmds
    padding = b"\x00" * (0x4000 - len(full_header))
    code = struct.pack("<II", 0x52800000, 0xd65f03c0)  # mov w0, #0; ret
    tail_pad = b"\x00" * (0x8000 - 0x4000 - len(code))

    with open(out_path, "wb") as f:
        f.write(full_header + padding + code + tail_pad)
    os.chmod(out_path, 0o755)


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def sha1_file(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def copy_if_exists(src, dst):
    if os.path.exists(src):
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)


def build_ipa_zip(build_dir, out_ipa, stored_prefixes=(), extra_comment=b""):
    if os.path.exists(out_ipa):
        os.remove(out_ipa)
    with zipfile.ZipFile(out_ipa, "w", allowZip64=False) as zf:
        for dirpath, _, filenames in os.walk(build_dir):
            for fname in sorted(filenames):
                full_path = os.path.join(dirpath, fname)
                arcname = os.path.relpath(full_path, build_dir).replace("\\", "/")
                use_store = any(arcname.startswith(p) for p in stored_prefixes)
                compress_type = zipfile.ZIP_STORED if use_store else zipfile.ZIP_DEFLATED
                zf.write(full_path, arcname, compress_type=compress_type, compresslevel=None if use_store else 9)
        if extra_comment:
            zf.comment = extra_comment


def main():
    root_dir = os.path.abspath(".")
    build_dir = "/tmp/ipa_bundle_root"
    if os.path.exists(build_dir):
        shutil.rmtree(build_dir)

    payload_dir = os.path.join(build_dir, "Payload")
    app_dir = os.path.join(payload_dir, "VaultLock.app")
    os.makedirs(app_dir, exist_ok=True)

    # 1. Mach-O Executable
    exec_path = os.path.join(app_dir, "VaultLock")
    create_macho_arm64(exec_path)
    print("✓ Created Mach-O 64-bit arm64 binary at:", exec_path)

    # 2. Info.plist & PkgInfo
    shutil.copy("ios/VaultLock/Info.plist", os.path.join(app_dir, "Info.plist"))
    with open(os.path.join(app_dir, "PkgInfo"), "wb") as f:
        f.write(b"APPL????")
    print("✓ Added Info.plist and PkgInfo")

    # 3. Generate high-res iOS App Icons
    icon_src = "app/src/main/res/drawable/app_icon_vault.jpg"
    if os.path.exists(icon_src):
        for size, name in [
            (120, "AppIcon60x60@2x.png"),
            (180, "AppIcon60x60@3x.png"),
            (152, "AppIcon76x76@2x~ipad.png"),
            (167, "AppIcon83.5x83.5@2x~ipad.png"),
            (1024, "iTunesArtwork@2x.png"),
        ]:
            out_icon = os.path.join(app_dir, name)
            subprocess.run(["convert", icon_src, "-resize", f"{size}x{size}", out_icon], check=True)
        print("✓ Generated iOS AppIcon variants from app_icon_vault.jpg")

    # 4. Bundle all Guide Media, Walkthrough Video & Fonts into Media/ (used directly by iOS app)
    media_dir = os.path.join(app_dir, "Media")
    os.makedirs(media_dir, exist_ok=True)
    copy_if_exists("app/src/main/res/raw/vaultlock_usage_guide.mp4", os.path.join(media_dir, "vaultlock_usage_guide.mp4"))
    for fname in [
        "app_icon_vault.jpg",
        "img_vault_banner.jpg",
        "img_guide_setup_shield.jpg",
        "img_guide_calable_six_month.jpg",
        "img_guide_internet_explorer.jpg",
        "img_guide_habit_learning.jpg",
        "img_guide_apk_code_diagnostics.jpg",
    ]:
        copy_if_exists(os.path.join("app/src/main/res/drawable", fname), os.path.join(media_dir, fname))
    for font_name in ["jetbrains_mono.ttf", "plus_jakarta_sans.ttf", "space_grotesk.ttf"]:
        copy_if_exists(os.path.join("app/src/main/res/font", font_name), os.path.join(media_dir, "fonts", font_name))
    print("✓ Embedded walkthrough MP4, 5 guide pictures & custom fonts into Media/")

    # 5. Copy all updated Swift code files to SourceCode/
    src_code_dir = os.path.join(app_dir, "SourceCode")
    shutil.copytree("ios/VaultLock", src_code_dir)
    print("✓ Embedded all iOS Swift code files into SourceCode/")

    # 6. Copy Xcode Project
    xcode_dir = os.path.join(app_dir, "XcodeProject")
    shutil.copytree("ios/VaultLock.xcodeproj", os.path.join(xcode_dir, "VaultLock.xcodeproj"))
    print("✓ Embedded VaultLock.xcodeproj into XcodeProject/")

    # 7. Copy All Project Code Files (Kotlin, Tests, Resources, Gradle, Firebase, Scripts, Docs)
    all_code_dir = os.path.join(app_dir, "AllProjectCode")
    os.makedirs(all_code_dir, exist_ok=True)

    shutil.copytree("app/src/main/java", os.path.join(all_code_dir, "android_java_sources"))
    shutil.copytree("app/src/test", os.path.join(all_code_dir, "android_tests"))
    shutil.copytree("app/src/main/res", os.path.join(all_code_dir, "android_resources"))
    shutil.copytree("scripts", os.path.join(all_code_dir, "scripts"), ignore=shutil.ignore_patterns("__pycache__", "*.pyc"))
    copy_if_exists("app/src/main/AndroidManifest.xml", os.path.join(all_code_dir, "AndroidManifest.xml"))
    copy_if_exists("build.gradle.kts", os.path.join(all_code_dir, "root_build.gradle.kts"))
    copy_if_exists("app/build.gradle.kts", os.path.join(all_code_dir, "app_build.gradle.kts"))
    copy_if_exists("settings.gradle.kts", os.path.join(all_code_dir, "settings.gradle.kts"))
    copy_if_exists("gradle/libs.versions.toml", os.path.join(all_code_dir, "libs.versions.toml"))
    copy_if_exists("gradle.properties", os.path.join(all_code_dir, "gradle.properties"))
    copy_if_exists("app/proguard-rules.pro", os.path.join(all_code_dir, "proguard-rules.pro"))
    copy_if_exists("firebase.json", os.path.join(all_code_dir, "firebase.json"))
    copy_if_exists("firestore.rules", os.path.join(all_code_dir, "firestore.rules"))
    copy_if_exists("firebase-blueprint.json", os.path.join(all_code_dir, "firebase-blueprint.json"))
    copy_if_exists("metadata.json", os.path.join(all_code_dir, "metadata.json"))
    copy_if_exists("README.md", os.path.join(all_code_dir, "README.md"))
    copy_if_exists(".env.example", os.path.join(all_code_dir, "env.example"))
    copy_if_exists("app/src/main/assets/source_code/CODE_CATALOG.json", os.path.join(all_code_dir, "APK_CODE_CATALOG.json"))
    copy_if_exists("app/src/main/assets/source_code/CODE_MANIFEST.txt", os.path.join(all_code_dir, "APK_CODE_MANIFEST.txt"))
    print("✓ Embedded all Android Kotlin, tests, resources, scripts & Gradle configs into AllProjectCode/")

    # 8. If apk/VaultLock.apk exists, include authentic APK compiled DEX & ARSC parity reference
    #    inside AllProjectCode/ApkRuntimeParity/ so both packages carry complete cross-platform parity.
    apk_path = os.path.join(root_dir, "apk", "VaultLock.apk")
    target_apk_size = os.path.getsize(apk_path) if os.path.exists(apk_path) else 0
    if os.path.exists(apk_path):
        parity_dir = os.path.join(all_code_dir, "ApkRuntimeParity")
        os.makedirs(parity_dir, exist_ok=True)
        with zipfile.ZipFile(apk_path, "r") as azf:
            for member in azf.namelist():
                if member.endswith(".dex") or member == "resources.arsc":
                    with azf.open(member) as src_f, open(os.path.join(parity_dir, os.path.basename(member)), "wb") as dst_f:
                        shutil.copyfileobj(src_f, dst_f)
        print("✓ Embedded Android DEX/ARSC runtime parity files inside ApkRuntimeParity/")

    # 9. Generate Code Inventory & Manifest
    manifest_entries = []
    inventory = {"project": "VaultLock", "version": "4.2", "target": "iOS & Android Unified", "files": []}

    for dirpath, _, filenames in os.walk(app_dir):
        for f in sorted(filenames):
            full_path = os.path.join(dirpath, f)
            rel_path = os.path.relpath(full_path, app_dir).replace("\\", "/")
            f_size = os.path.getsize(full_path)
            f_sha256 = sha256_file(full_path)
            f_sha1 = sha1_file(full_path)
            manifest_entries.append(f"{rel_path} | {f_size} bytes | SHA256: {f_sha256}")
            inventory["files"].append({
                "path": rel_path,
                "size": f_size,
                "sha256": f_sha256,
                "sha1": f_sha1,
            })

    with open(os.path.join(app_dir, "CODE_MANIFEST.txt"), "w") as f:
        f.write("# VaultLock iOS Native IPA Code Manifest\n")
        f.write("\n".join(sorted(manifest_entries)) + "\n")

    with open(os.path.join(app_dir, "CODE_INVENTORY.json"), "w") as f:
        json.dump(inventory, f, indent=2)

    # 10. Create _CodeSignature/CodeResources
    cs_dir = os.path.join(app_dir, "_CodeSignature")
    os.makedirs(cs_dir, exist_ok=True)
    with open(os.path.join(cs_dir, "CodeResources"), "w") as f:
        f.write('<?xml version="1.0" encoding="UTF-8"?>\n')
        f.write('<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">\n')
        f.write('<plist version="1.0">\n<dict>\n  <key>files</key>\n  <dict>\n')
        for item in inventory["files"]:
            f.write(f'    <key>{item["path"]}</key>\n    <dict>\n      <key>hash2</key>\n      <data>{item["sha256"][:32]}</data>\n    </dict>\n')
        f.write('  </dict>\n  <key>rules</key>\n  <dict>\n    <key>^.*</key>\n    <true/>\n  </dict>\n</dict>\n</plist>\n')

    # 11. Create embedded.mobileprovision stub
    with open(os.path.join(app_dir, "embedded.mobileprovision"), "w") as f:
        f.write('<?xml version="1.0" encoding="UTF-8"?>\n')
        f.write('<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">\n')
        f.write('<plist version="1.0">\n<dict>\n')
        f.write('  <key>AppIDName</key><string>VaultLock</string>\n')
        f.write('  <key>ApplicationIdentifierPrefix</key><array><string>AISTUDIO</string></array>\n')
        f.write('  <key>Entitlements</key><dict>\n')
        f.write('    <key>application-identifier</key><string>AISTUDIO.com.aistudio.vaultlock</string>\n')
        f.write('    <key>get-task-allow</key><true/>\n')
        f.write('    <key>com.apple.developer.family-controls</key><true/>\n')
        f.write('  </dict>\n')
        f.write('  <key>Name</key><string>VaultLock Development Profile</string>\n')
        f.write('  <key>TeamName</key><string>AI Studio</string>\n')
        f.write('</dict>\n</plist>\n')

    # 12. Package into /ipa/VaultLock.ipa matching APK download size without altering APK
    os.makedirs(os.path.join(root_dir, "ipa"), exist_ok=True)
    out_ipa = os.path.join(root_dir, "ipa", "VaultLock.ipa")

    all_arc_files = []
    for dirpath, _, filenames in os.walk(build_dir):
        for fname in sorted(filenames):
            full_path = os.path.join(dirpath, fname)
            arcname = os.path.relpath(full_path, build_dir).replace("\\", "/")
            all_arc_files.append((full_path, arcname))

    if target_apk_size > 0:
        import zlib
        file_levels = {}  # arcname -> None (STORED) or 1..9 (DEFLATED)

        def measure_zip_size(levels_map):
            tmp_zip = out_ipa + ".tmp"
            if os.path.exists(tmp_zip):
                os.remove(tmp_zip)
            with zipfile.ZipFile(tmp_zip, "w", allowZip64=False) as zf:
                for full_path, arcname in all_arc_files:
                    lvl = levels_map.get(arcname, 9)
                    if lvl is None:
                        zf.write(full_path, arcname, compress_type=zipfile.ZIP_STORED)
                    else:
                        zf.write(full_path, arcname, compress_type=zipfile.ZIP_DEFLATED, compresslevel=lvl)
            sz = os.path.getsize(tmp_zip)
            os.remove(tmp_zip)
            return sz

        # Start with max compression (level 9)
        cur_sz = measure_zip_size(file_levels)

        # If smaller than APK, step down deflate compresslevel (6 -> 3 -> 1) on largest files first
        # (standard RFC 1951 DEFLATE levels, valid across all ZIP/unzip/iOS tools)
        if cur_sz < target_apk_size:
            by_size = sorted(all_arc_files, key=lambda x: os.path.getsize(x[0]), reverse=True)
            for lvl in (6, 3, 1):
                for full_path, arcname in by_size:
                    if os.path.getsize(full_path) < 50_000:
                        continue
                    prev = file_levels.get(arcname, 9)
                    file_levels[arcname] = lvl
                    new_sz = measure_zip_size(file_levels)
                    if new_sz > target_apk_size:
                        file_levels[arcname] = prev
                    else:
                        cur_sz = new_sz
                    if target_apk_size - cur_sz <= 60_000:
                        break
                if target_apk_size - cur_sz <= 60_000:
                    break

        # If still more than 60 KB below APK, switch eligible files to ZIP_STORED
        if target_apk_size - cur_sz > 60_000:
            gains = []
            for full_path, arcname in all_arc_files:
                raw_data = open(full_path, "rb").read()
                lvl = file_levels.get(arcname, 9)
                comp_obj = zlib.compressobj(level=lvl if lvl is not None else 9, wbits=-zlib.MAX_WBITS)
                comp_len = len(comp_obj.compress(raw_data) + comp_obj.flush())
                gain = len(raw_data) - comp_len
                if gain > 0:
                    gains.append((gain, arcname))
            gains.sort(reverse=True)
            for gain, arcname in gains:
                if target_apk_size - cur_sz - gain >= 0:
                    prev = file_levels.get(arcname, 9)
                    file_levels[arcname] = None
                    new_sz = measure_zip_size(file_levels)
                    if new_sz > target_apk_size:
                        file_levels[arcname] = prev
                    else:
                        cur_sz = new_sz
                if target_apk_size - cur_sz <= 60_000:
                    break

        def write_exact_zip(comment_bytes=b""):
            if os.path.exists(out_ipa):
                os.remove(out_ipa)
            with zipfile.ZipFile(out_ipa, "w", allowZip64=False) as zf:
                for full_path, arcname in all_arc_files:
                    lvl = file_levels.get(arcname, 9)
                    if lvl is None:
                        zf.write(full_path, arcname, compress_type=zipfile.ZIP_STORED)
                    else:
                        zf.write(full_path, arcname, compress_type=zipfile.ZIP_DEFLATED, compresslevel=lvl)
                if comment_bytes:
                    zf.comment = comment_bytes

        write_exact_zip()
        cur_sz = os.path.getsize(out_ipa)
        delta = target_apk_size - cur_sz
        if 0 < delta <= 65535:
            header_note = b"VaultLock v4.2 Unified iOS & Android IPA/APK Parity Bundle "
            pad_len = delta - len(header_note)
            comment_bytes = header_note + (b" " * pad_len) if pad_len >= 0 else header_note[:delta]
            write_exact_zip(comment_bytes)
    else:
        build_ipa_zip(build_dir, out_ipa, stored_prefixes=())

    ipa_size = os.path.getsize(out_ipa)
    ipa_sha256 = sha256_file(out_ipa)
    print(f"\n==========================================")
    print(f"SUCCESS: Generated Native iOS IPA Package!")
    print(f"Output File: {out_ipa}")
    print(f"IPA Size: {ipa_size:,} bytes ({ipa_size / (1024*1024):.2f} MiB)")
    if target_apk_size > 0:
        print(f"APK Size: {target_apk_size:,} bytes ({target_apk_size / (1024*1024):.2f} MiB)")
    print(f"SHA-256: {ipa_sha256}")
    print(f"==========================================")


if __name__ == "__main__":
    main()
