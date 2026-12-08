#!/usr/bin/env python3
"""
Generates app/src/main/res/raw/vaultlock_usage_guide.mp4 (1280x720, H.264 Baseline,
yuv420p, 24fps, 25s, AAC stereo audio) combining bundled VaultLock artwork with
high-contrast typography covering all new Android APK & iOS IPA features and
step-by-step iOS IPA installation instructions.
"""
import os
import shutil
import subprocess

ROOT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
OUT_MP4 = os.path.join(ROOT_DIR, "app", "src", "main", "res", "raw", "vaultlock_usage_guide.mp4")

FONT_DISPLAY = os.path.join(ROOT_DIR, "app", "src", "main", "res", "font", "space_grotesk.ttf")
FONT_BODY = os.path.join(ROOT_DIR, "app", "src", "main", "res", "font", "plus_jakarta_sans.ttf")
FONT_MONO = os.path.join(ROOT_DIR, "app", "src", "main", "res", "font", "jetbrains_mono.ttf")

SLIDES = [
    {
        "bg": os.path.join(ROOT_DIR, "app", "src", "main", "res", "drawable", "img_guide_setup_shield.jpg"),
        "badge": "CHAPTER 1 OF 5  •  0:00 - 0:05  •  ANDROID APK & iOS IPA v4.2",
        "accent": "#10B981",
        "title": "12-Hourly Lock (Mon 9:00 PM) & Dual PINs",
        "bullets": [
            "• Auto-renews every 12 hours anchored Monday at 9:00 PM",
            "• Separate 6-digit Vault Master PIN + Separate In-App PIN",
            "• Full OS parity across Android APK & Native SwiftUI iOS IPA",
        ],
        "footer": "CAPITAL ONE  •  TEXAS CAPITAL BANK  •  CHIME  •  YAHOO MAIL",
    },
    {
        "bg": os.path.join(ROOT_DIR, "app", "src", "main", "res", "drawable", "img_guide_calable_six_month.jpg"),
        "badge": "CHAPTER 2 OF 5  •  0:05 - 0:10  •  CALABLE 3-MONTH UNIT",
        "accent": "#D4AF37",
        "title": "CalABLE 3-Month Lock & $24,000 Vault",
        "bullets": [
            "• Recurring 3-month auto-renewing lock on CalABLE & ABLE portals",
            "• Blocks calable.ca.gov, mycalable.com & treasurydirect.gov",
            "• Per-24-hourly Period #1-#730 $24K ledger in APK & IPA",
        ],
        "footer": "UNRELATED .GOV SITES (NIH / FDIC) STAY UNRESTRICTED",
    },
    {
        "bg": os.path.join(ROOT_DIR, "app", "src", "main", "res", "drawable", "img_guide_internet_explorer.jpg"),
        "badge": "CHAPTER 3 OF 5  •  0:10 - 0:15  •  5G SPLIT-TUNNEL & AI",
        "accent": "#38BDF8",
        "title": "Zero-Slowdown 5G DoH DNS & AI Shield",
        "bullets": [
            "• Routes ONLY /128 IPv6 & /32 IPv4 DNS — 0% 5G/Wi-Fi slowdown",
            "• Blocks Google AI Studio, v0.dev, Bolt, Replit & AI mobile apps",
            "• Live RFC 8484 DoH RTT & location-free network telemetry",
        ],
        "footer": "REAL NWPathMonitor (iOS)  •  ConnectivityManager (ANDROID)",
    },
    {
        "bg": os.path.join(ROOT_DIR, "app", "src", "main", "res", "drawable", "img_guide_habit_learning.jpg"),
        "badge": "CHAPTER 4 OF 5  •  0:15 - 0:20  •  ANTI-TAMPER SEAL",
        "accent": "#F59E0B",
        "title": "Self-Uninstall Seal & Unrestricted Popups",
        "bullets": [
            "• Blocks VaultLock self-removal & Device Admin disable during locks",
            "• PBKDF2 / CryptoKit PIN cooldowns + persistent tamper audit logs",
            "• Normal apps, App/Play Store installs & system popups stay open",
        ],
        "footer": "DEVICE ADMIN + OVERLAY SHIELD (APK)  •  FAMILY CONTROLS (IPA)",
    },
    {
        "bg": os.path.join(ROOT_DIR, "app", "src", "main", "res", "drawable", "img_guide_apk_code_diagnostics.jpg"),
        "badge": "CHAPTER 5 OF 5  •  0:20 - 0:25  •  iOS IPA INSTALL & CODE VAULT",
        "accent": "#A78BFA",
        "title": "IPA iOS Install, 1 GB Vault & Diagnostics",
        "bullets": [
            "• IPA Match Size (30.75 MiB): Sideload via AltStore / Sideloadly /",
            "  TrollStore / Xcode -> Settings: Developer Mode ON & Trust Profile",
            "• Inspect all bundled Kotlin/Swift files & export live JSON",
        ],
        "footer": "DOWNLOAD BOTH APK & IPA AT PORT :3000 OR /apk & /ipa",
    },
]


def render_slide(idx, slide, out_png):
    cmd = [
        "convert",
        slide["bg"],
        "-resize", "1280x720^",
        "-gravity", "center",
        "-extent", "1280x720",
        # Darken backdrop for strong text legibility
        "-fill", "rgba(7,11,20,0.72)",
        "-draw", "rectangle 0,0 1280,720",
        # Main card panel
        "-fill", "rgba(15,23,42,0.90)",
        "-stroke", slide["accent"],
        "-strokewidth", "3",
        "-draw", "roundrectangle 64,68 1216,652 26,26",
        # Accent top bar inside card
        "-stroke", "none",
        "-fill", slide["accent"],
        "-draw", "roundrectangle 64,68 1216,80 6,6",
        # Badge pill
        "-fill", "rgba(255,255,255,0.08)",
        "-draw", "roundrectangle 104,112 1176,158 12,12",
        "-font", FONT_MONO,
        "-pointsize", "21",
        "-fill", slide["accent"],
        "-gravity", "NorthWest",
        "-annotate", "+124+123", slide["badge"],
        # Title
        "-font", FONT_DISPLAY,
        "-pointsize", "46",
        "-fill", "#F8FAFC",
        "-annotate", "+104+188", slide["title"],
        # Bullet 1, 2, 3
        "-font", FONT_BODY,
        "-pointsize", "28",
        "-fill", "#E2E8F0",
        "-annotate", "+110+275", slide["bullets"][0],
        "-annotate", "+110+340", slide["bullets"][1],
        "-annotate", "+110+405", slide["bullets"][2],
        # Footer strip
        "-fill", "rgba(255,255,255,0.07)",
        "-draw", "roundrectangle 104,500 1176,562 12,12",
        "-font", FONT_MONO,
        "-pointsize", "20",
        "-fill", slide["accent"],
        "-annotate", "+124+519", slide["footer"],
        # Bottom 5-step progress segments
    ]

    for seg in range(5):
        x1 = 104 + seg * 218
        x2 = x1 + 202
        col = slide["accent"] if seg <= idx else "rgba(148,163,184,0.28)"
        cmd.extend([
            "-fill", col,
            "-draw", f"roundrectangle {x1},596 {x2},612 6,6",
        ])

    cmd.append(out_png)
    subprocess.run(cmd, check=True)


def main():
    work_dir = "/tmp/vaultlock_video_build"
    if os.path.exists(work_dir):
        shutil.rmtree(work_dir)
    os.makedirs(work_dir, exist_ok=True)
    os.makedirs(os.path.dirname(OUT_MP4), exist_ok=True)

    slide_pngs = []
    for idx, slide in enumerate(SLIDES):
        out_png = os.path.join(work_dir, f"slide_{idx:02d}.png")
        render_slide(idx, slide, out_png)
        slide_pngs.append(out_png)
        print(f"✓ Rendered slide {idx + 1}/5: {out_png}")

    # Build 5-second clips with subtle smooth scale/zoompan feel using clean scale + xfade transitions
    # Total duration: 5 clips * 5.0s each with 0.4s xfade? Wait: 5 chapters seek at 0, 5, 10, 15, 20s!
    # Exact 5.0s per chapter keeps seeks at 0s, 5s, 10s, 15s, 20s 100% frame-accurate for 25.0s total.
    clip_paths = []
    for idx, png in enumerate(slide_pngs):
        clip_path = os.path.join(work_dir, f"clip_{idx:02d}.mp4")
        # Gentle fade-in on first 0.25s and subtle fade-out on last 0.2s for smooth transitions
        vf = (
            "scale=1280:720,"
            "fade=t=in:st=0:d=0.22,"
            "fade=t=out:st=4.80:d=0.20,"
            "format=yuv420p"
        )
        subprocess.run([
            "ffmpeg", "-y",
            "-loop", "1",
            "-t", "5.0",
            "-i", png,
            "-vf", vf,
            "-r", "24",
            "-c:v", "libx264",
            "-profile:v", "baseline",
            "-level", "3.1",
            "-pix_fmt", "yuv420p",
            "-b:v", "900k",
            clip_path,
        ], check=True)
        clip_paths.append(clip_path)

    concat_txt = os.path.join(work_dir, "concat.txt")
    with open(concat_txt, "w", encoding="utf-8") as f:
        for cp in clip_paths:
            f.write(f"file '{cp}'\n")

    # Concatenate video clips and add gentle, low-volume ambient chime stereo AAC track
    subprocess.run([
        "ffmpeg", "-y",
        "-f", "concat",
        "-safe", "0",
        "-i", concat_txt,
        "-f", "lavfi",
        "-i", "aevalsrc=exprs=0.04*sin(2*PI*220*t)*exp(-mod(t\\,5)*0.8)+0.025*sin(2*PI*330*t)*exp(-mod(t\\,5)*1.0):s=44100:c=stereo:d=25.0",
        "-c:v", "copy",
        "-c:a", "aac",
        "-b:a", "96k",
        "-ar", "44100",
        "-ac", "2",
        "-shortest",
        "-movflags", "+faststart",
        OUT_MP4,
    ], check=True)

    shutil.rmtree(work_dir, ignore_errors=True)
    size_bytes = os.path.getsize(OUT_MP4)
    print(f"✓ Generated walkthrough video: {OUT_MP4} ({size_bytes:,} bytes)")


if __name__ == "__main__":
    main()
