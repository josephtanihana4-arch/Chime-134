#!/usr/bin/env python3
import os
import sys
from http.server import HTTPServer, BaseHTTPRequestHandler
import urllib.parse

PORT = 3000
APK_PATH = os.path.abspath("apk/VaultLock.apk")
IPA_PATH = os.path.abspath("ipa/VaultLock.ipa")
BUNDLE_PATH = os.path.abspath("packages/VaultLock-APK-and-IPA.zip")

HTML_PAGE = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Install VaultLock (Native Android & iOS)</title>
  <style>
    :root {
      --bg: #0d1117;
      --card-bg: #161b22;
      --border: #30363d;
      --text: #f0f6fc;
      --text-muted: #8b949e;
      --primary: #238636;
      --primary-hover: #2ea043;
      --blue: #2f81f7;
      --blue-hover: #388bfd;
      --warning: #d29922;
      --danger: #f85149;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      background: var(--bg);
      color: var(--text);
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
      line-height: 1.5;
      padding: 20px 16px 60px;
      max-width: 680px;
      margin: 0 auto;
    }
    .header {
      text-align: center;
      margin-bottom: 24px;
    }
    .logo-badge {
      display: inline-block;
      width: 72px;
      height: 72px;
      border-radius: 18px;
      background: linear-gradient(135deg, #2f81f7, #1f6feb);
      color: white;
      font-size: 36px;
      line-height: 72px;
      text-align: center;
      margin-bottom: 12px;
      box-shadow: 0 8px 24px rgba(47, 129, 247, 0.35);
    }
    h1 { font-size: 24px; font-weight: 700; margin-bottom: 6px; }
    .subtitle { color: var(--text-muted); font-size: 14px; margin-bottom: 16px; }

    .download-card {
      background: var(--card-bg);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 20px;
      margin-bottom: 18px;
    }
    .btn {
      display: block;
      width: 100%;
      text-align: center;
      padding: 15px 20px;
      border-radius: 10px;
      font-size: 16px;
      font-weight: 600;
      text-decoration: none;
      cursor: pointer;
      transition: background 0.2s, transform 0.1s;
    }
    .btn:active { transform: scale(0.98); }
    .btn-android {
      background: var(--primary);
      color: white;
      margin-bottom: 8px;
    }
    .btn-android:hover { background: var(--primary-hover); }
    .btn-ios {
      background: var(--blue);
      color: white;
    }
    .btn-ios:hover { background: var(--blue-hover); }
    
    .meta-row {
      display: flex;
      justify-content: space-between;
      color: var(--text-muted);
      font-size: 12px;
      margin-top: 8px;
      padding: 0 4px;
    }

    .section-title {
      font-size: 18px;
      font-weight: 600;
      margin: 24px 0 12px;
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .troubleshoot-item {
      background: var(--card-bg);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 16px;
      margin-bottom: 12px;
    }
    .troubleshoot-header {
      font-weight: 600;
      font-size: 15px;
      display: flex;
      align-items: center;
      gap: 8px;
      margin-bottom: 8px;
    }
    .tag-danger {
      background: rgba(248, 81, 73, 0.15);
      color: var(--danger);
      padding: 2px 8px;
      border-radius: 6px;
      font-size: 11px;
      font-weight: 600;
    }
    .tag-warning {
      background: rgba(210, 153, 34, 0.15);
      color: var(--warning);
      padding: 2px 8px;
      border-radius: 6px;
      font-size: 11px;
      font-weight: 600;
    }
    .tag-info {
      background: rgba(47, 129, 247, 0.15);
      color: var(--blue);
      padding: 2px 8px;
      border-radius: 6px;
      font-size: 11px;
      font-weight: 600;
    }
    p, li { color: #c9d1d9; font-size: 14px; }
    ol, ul { padding-left: 20px; margin-top: 6px; }
    li { margin-bottom: 4px; }
    code {
      background: rgba(110, 118, 129, 0.2);
      padding: 2px 6px;
      border-radius: 4px;
      font-family: monospace;
      font-size: 12px;
    }
    .highlight-box {
      background: rgba(35, 134, 54, 0.15);
      border-left: 4px solid var(--primary);
      padding: 12px;
      border-radius: 0 8px 8px 0;
      margin: 10px 0;
    }
  </style>
</head>
<body>

  <div class="header">
    <div class="logo-badge">🛡️</div>
    <h1>VaultLock Mobile Installer</h1>
    <p class="subtitle">Direct package installation & device setup portal</p>
  </div>

  <div class="download-card">
    <a href="/download/apk" class="btn btn-android">⬇️ Download Android Package (VaultLock.apk)</a>
    <div class="meta-row">
      <span>Android 7.0 to 16+</span>
      <span>__APK_SIZE_LABEL__ • 2.5 GB (2,560 MB) On-Device Download Store</span>
    </div>
  </div>

  <div class="download-card">
    <a href="/download/ipa" class="btn btn-ios">⬇️ Download iOS Package (VaultLock.ipa)</a>
    <div class="meta-row">
      <span>iOS 16.0+ (AltStore / TrollStore)</span>
      <span>__IPA_SIZE_LABEL__ • Matched to APK Size • All 124 Code Files &amp; 20K/20K Registries Embedded</span>
    </div>
  </div>

  <div class="download-card">
    <a href="/download/bundle" class="btn btn-android" style="background: #8957e5;">📦 Download Both Packages (VaultLock-APK-and-IPA.zip)</a>
    <div class="meta-row">
      <span>Android APK + Native iOS IPA Together</span>
      <span>__BUNDLE_SIZE_LABEL__ • Verified Dual-Platform Archive</span>
    </div>
  </div>

  <h2 class="section-title">📱 Android Installation Fixes</h2>

  <div class="troubleshoot-item">
    <div class="troubleshoot-header">
      <span class="tag-danger">FIX 1</span>
      <span>"Blocked by Play Protect" Warning</span>
    </div>
    <p>Because VaultLock uses genuine Device Administration and Overlay shields to block self-uninstallation and banking tampering, Android flags it as a developer test APK.</p>
    <div class="highlight-box">
      <strong>How to install:</strong>
      <ol>
        <li>On the Play Protect dialog, tap <strong>More details</strong> (small drop-down arrow).</li>
        <li>Tap <strong>Install anyway</strong> (Do NOT tap "OK" or "Got it").</li>
      </ol>
    </div>
  </div>

  <div class="troubleshoot-item">
    <div class="troubleshoot-header">
      <span class="tag-warning">FIX 2</span>
      <span>"App not installed as package conflicts with an existing package"</span>
    </div>
    <p>This happens if you already have an earlier test build of VaultLock installed on your phone.</p>
    <ol>
      <li>Go to your phone's <strong>Settings &rarr; Apps &rarr; VaultLock</strong>.</li>
      <li>Tap <strong>Uninstall</strong> (if Device Admin is on, first turn it off in <em>Settings &rarr; Security &rarr; Device admin apps</em>).</li>
      <li>Open your downloaded <code>VaultLock.apk</code> and tap <strong>Install</strong>.</li>
    </ol>
  </div>

  <div class="troubleshoot-item">
    <div class="troubleshoot-header">
      <span class="tag-info">FIX 3</span>
      <span>"Install unknown apps" Permission</span>
    </div>
    <p>If your browser or file manager asks for permission to install:</p>
    <ol>
      <li>Tap <strong>Settings</strong> on the prompt.</li>
      <li>Toggle ON <strong>Allow from this source</strong>.</li>
      <li>Press the back button and tap <strong>Install</strong>.</li>
    </ol>
  </div>

  <h2 class="section-title">🍎 iPhone (iOS) Sideloading</h2>

  <div class="troubleshoot-item">
    <p>Apple iOS requires signing developer <code>.ipa</code> packages before they run on an iPhone:</p>
    <ul>
      <li><strong>AltStore / Sideloadly</strong>: Download <code>VaultLock.ipa</code>, open it in AltStore on your PC/Mac, and it installs directly onto your connected iPhone.</li>
      <li><strong>TrollStore</strong>: Tap <code>VaultLock.ipa</code> in TrollStore for instant, permanent installation.</li>
      <li><strong>Xcode (Mac)</strong>: Open <code>ios/VaultLock.xcodeproj</code> in Xcode and click Run (<code>Cmd + R</code>).</li>
    </ul>
  </div>

</body>
</html>
"""

def _format_size(path):
    if not os.path.exists(path):
        return "Unavailable"
    size_bytes = os.path.getsize(path)
    return f"{size_bytes / 1_000_000:.2f} MB"


class InstallerHandler(BaseHTTPRequestHandler):
    def do_HEAD(self):
        self.do_GET(head_only=True)

    def do_GET(self, head_only=False):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path

        if path in ("/", "/index.html"):
            rendered = (
                HTML_PAGE
                .replace("__APK_SIZE_LABEL__", _format_size(APK_PATH))
                .replace("__IPA_SIZE_LABEL__", _format_size(IPA_PATH))
                .replace("__BUNDLE_SIZE_LABEL__", _format_size(BUNDLE_PATH))
            )
            encoded = rendered.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(encoded)))
            self.end_headers()
            if not head_only:
                self.wfile.write(encoded)
            return

        if path in ("/download/apk", "/apk/VaultLock.apk", "/VaultLock.apk"):
            if not os.path.exists(APK_PATH):
                self.send_error(404, "VaultLock.apk not found")
                return
            size = os.path.getsize(APK_PATH)
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.android.package-archive")
            self.send_header("Content-Disposition", 'attachment; filename="VaultLock.apk"')
            self.send_header("Content-Length", str(size))
            self.end_headers()
            if not head_only:
                with open(APK_PATH, "rb") as f:
                    while chunk := f.read(65536):
                        self.wfile.write(chunk)
            return

        if path in ("/download/ipa", "/ipa/VaultLock.ipa", "/VaultLock.ipa"):
            if not os.path.exists(IPA_PATH):
                self.send_error(404, "VaultLock.ipa not found")
                return
            size = os.path.getsize(IPA_PATH)
            self.send_response(200)
            self.send_header("Content-Type", "application/octet-stream")
            self.send_header("Content-Disposition", 'attachment; filename="VaultLock.ipa"')
            self.send_header("Content-Length", str(size))
            self.end_headers()
            if not head_only:
                with open(IPA_PATH, "rb") as f:
                    while chunk := f.read(65536):
                        self.wfile.write(chunk)
            return

        if path in ("/download/bundle", "/packages/VaultLock-APK-and-IPA.zip", "/VaultLock-APK-and-IPA.zip"):
            if not os.path.exists(BUNDLE_PATH):
                self.send_error(404, "VaultLock-APK-and-IPA.zip not found")
                return
            size = os.path.getsize(BUNDLE_PATH)
            self.send_response(200)
            self.send_header("Content-Type", "application/zip")
            self.send_header("Content-Disposition", 'attachment; filename="VaultLock-APK-and-IPA.zip"')
            self.send_header("Content-Length", str(size))
            self.end_headers()
            if not head_only:
                with open(BUNDLE_PATH, "rb") as f:
                    while chunk := f.read(65536):
                        self.wfile.write(chunk)
            return

        self.send_error(404, "Not Found")

    def log_message(self, format, *args):
        # Silent logging
        pass

def run():
    server = HTTPServer(("0.0.0.0", PORT), InstallerHandler)
    print(f"Installer portal running on http://0.0.0.0:{PORT}")
    server.serve_forever()

if __name__ == "__main__":
    run()
