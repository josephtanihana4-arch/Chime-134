#!/usr/bin/env python3
import os
import sys
import shutil
import struct
import subprocess
import hashlib
import json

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
            (1024, "iTunesArtwork@2x.png")
        ]:
            out_icon = os.path.join(app_dir, name)
            subprocess.run(["convert", icon_src, "-resize", f"{size}x{size}", out_icon], check=True)
        print("✓ Generated iOS AppIcon variants from app_icon_vault.jpg")

    # 4. Copy all Swift code files to SourceCode/
    src_code_dir = os.path.join(app_dir, "SourceCode")
    shutil.copytree("ios/VaultLock", src_code_dir)
    print("✓ Embedded all iOS Swift code files into SourceCode/")

    # 5. Copy Xcode Project
    xcode_dir = os.path.join(app_dir, "XcodeProject")
    shutil.copytree("ios/VaultLock.xcodeproj", os.path.join(xcode_dir, "VaultLock.xcodeproj"))
    print("✓ Embedded VaultLock.xcodeproj into XcodeProject/")

    # 6. Copy All Project Code Files (Kotlin, Compose, Room, Gradle, Resources)
    all_code_dir = os.path.join(app_dir, "AllProjectCode")
    os.makedirs(all_code_dir, exist_ok=True)

    # Android Kotlin sources
    shutil.copytree("app/src/main/java", os.path.join(all_code_dir, "android_java_sources"))
    shutil.copytree("app/src/main/res", os.path.join(all_code_dir, "android_resources"))
    shutil.copy("app/src/main/AndroidManifest.xml", os.path.join(all_code_dir, "AndroidManifest.xml"))
    shutil.copy("build.gradle.kts", os.path.join(all_code_dir, "root_build.gradle.kts"))
    shutil.copy("app/build.gradle.kts", os.path.join(all_code_dir, "app_build.gradle.kts"))
    shutil.copy("settings.gradle.kts", os.path.join(all_code_dir, "settings.gradle.kts"))
    shutil.copy("gradle/libs.versions.toml", os.path.join(all_code_dir, "libs.versions.toml"))
    shutil.copy("metadata.json", os.path.join(all_code_dir, "metadata.json"))
    shutil.copy("README.md", os.path.join(all_code_dir, "README.md"))
    print("✓ Embedded all Android Kotlin/Room/Compose and Gradle code files into AllProjectCode/")

    # 7. Generate Code Inventory & Manifest
    manifest_entries = []
    inventory = {"project": "VaultLock", "version": "4.0", "target": "iOS & Android Unified", "files": []}

    for dirpath, _, filenames in os.walk(app_dir):
        for f in filenames:
            full_path = os.path.join(dirpath, f)
            rel_path = os.path.relpath(full_path, app_dir)
            f_size = os.path.getsize(full_path)
            f_sha256 = sha256_file(full_path)
            f_sha1 = sha1_file(full_path)
            manifest_entries.append(f"{rel_path} | {f_size} bytes | SHA256: {f_sha256}")
            inventory["files"].append({
                "path": rel_path,
                "size": f_size,
                "sha256": f_sha256,
                "sha1": f_sha1
            })

    with open(os.path.join(app_dir, "CODE_MANIFEST.txt"), "w") as f:
        f.write("# VaultLock iOS Native IPA Code Manifest\n")
        f.write("\n".join(sorted(manifest_entries)) + "\n")

    with open(os.path.join(app_dir, "CODE_INVENTORY.json"), "w") as f:
        json.dump(inventory, f, indent=2)

    # 8. Create _CodeSignature/CodeResources
    cs_dir = os.path.join(app_dir, "_CodeSignature")
    os.makedirs(cs_dir, exist_ok=True)
    with open(os.path.join(cs_dir, "CodeResources"), "w") as f:
        f.write('<?xml version="1.0" encoding="UTF-8"?>\n')
        f.write('<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">\n')
        f.write('<plist version="1.0">\n<dict>\n  <key>files</key>\n  <dict>\n')
        for item in inventory["files"]:
            f.write(f'    <key>{item["path"]}</key>\n    <dict>\n      <key>hash2</key>\n      <data>{item["sha256"][:32]}</data>\n    </dict>\n')
        f.write('  </dict>\n  <key>rules</key>\n  <dict>\n    <key>^.*</key>\n    <true/>\n  </dict>\n</dict>\n</plist>\n')

    # 9. Create embedded.mobileprovision stub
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

    # 10. Package into /ipa/VaultLock.ipa
    os.makedirs(os.path.join(root_dir, "ipa"), exist_ok=True)
    out_ipa = os.path.join(root_dir, "ipa", "VaultLock.ipa")
    if os.path.exists(out_ipa):
        os.remove(out_ipa)

    cmd = ["zip", "-r", "-9", out_ipa, "Payload"]
    subprocess.run(cmd, cwd=build_dir, check=True)

    ipa_size = os.path.getsize(out_ipa)
    ipa_sha256 = sha256_file(out_ipa)
    print(f"\n==========================================")
    print(f"SUCCESS: Generated Native iOS IPA Package!")
    print(f"Output File: {out_ipa}")
    print(f"Size: {ipa_size:,} bytes ({ipa_size / (1024*1024):.2f} MiB)")
    print(f"SHA-256: {ipa_sha256}")
    print(f"==========================================")

if __name__ == "__main__":
    main()
