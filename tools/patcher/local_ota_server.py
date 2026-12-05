#!/usr/bin/env python3
"""
A1 Swaara Local OTA & Delta Patch Server (tools/patcher/local_ota_server.py)

Generates compact SWAARADIFF1 binary delta patches from previous APKs in A1Swaara_apk
to your newest built APK, writes a fresh version.json pointing to this PC, and hosts
everything over HTTP for instant in-app auto-download testing over Wi-Fi LAN or USB adb.

Examples:
  # Serve over Wi-Fi LAN (auto-detects PC IP on port 8787):
  py tools/patcher/local_ota_server.py --version 1.0.10 --code 11

  # Serve over USB cable (runs `adb reverse tcp:8787 tcp:8787` for 127.0.0.1:8787):
  py tools/patcher/local_ota_server.py --version 1.0.10 --code 11 --usb
"""

import argparse
import functools
import http.server
import json
import os
import pathlib
import re
import shutil
import socket
import socketserver
import subprocess
import sys

SCRIPT_DIR = pathlib.Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent.parent
DEFAULT_APK_REPO = REPO_ROOT.parent / "A1Swaara_apk"
DEFAULT_RELEASE_APK = REPO_ROOT / "app" / "build" / "outputs" / "apk" / "release" / "app-release.apk"

sys.path.insert(0, str(SCRIPT_DIR))
import create_delta_patch  # noqa: E402


def detect_lan_ip() -> str:
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("8.8.8.8", 80))
            return s.getsockname()[0]
    except Exception:
        return "127.0.0.1"


def parse_apk_version(apk_name: str):
    m = re.search(r"v(\d+\.\d+\.\d+)", apk_name)
    return m.group(1) if m else None


def guess_version_code(apk_name: str) -> int:
    ver = parse_apk_version(apk_name)
    if not ver:
        return 0
    parts = [int(x) for x in ver.split(".")]
    # Convention in A1Swaara: v1.0.2 -> 3 ... v1.0.9 -> 10, v1.0.10 -> 11
    if len(parts) == 3 and parts[0] == 1 and parts[1] == 0:
        return parts[2] + 1
    return 0


class RangeRequestHandler(http.server.SimpleHTTPRequestHandler):
    def end_headers(self):
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate")
        self.send_header("Accept-Ranges", "bytes")
        super().end_headers()

    def send_head(self):
        path = self.translate_path(self.path)
        if os.path.isfile(path) and "Range" in self.headers:
            range_hdr = self.headers["Range"]
            m = re.match(r"bytes=(\d+)-(\d*)", range_hdr)
            if m:
                file_size = os.path.getsize(path)
                start = int(m.group(1))
                end = int(m.group(2)) if m.group(2) else file_size - 1
                if 0 <= start <= end < file_size:
                    length = end - start + 1
                    f = open(path, "rb")
                    f.seek(start)
                    self.send_response(206)
                    self.send_header("Content-Type", self.guess_type(path))
                    self.send_header("Content-Range", f"bytes {start}-{end}/{file_size}")
                    self.send_header("Content-Length", str(length))
                    self.end_headers()
                    return _BoundedFile(f, length)
        return super().send_head()


class _BoundedFile:
    def __init__(self, f, remaining: int):
        self._f = f
        self._remaining = remaining

    def read(self, size: int = -1) -> bytes:
        if self._remaining <= 0:
            return b""
        to_read = self._remaining if size < 0 or size > self._remaining else size
        data = self._f.read(to_read)
        self._remaining -= len(data)
        return data

    def close(self):
        self._f.close()


class ThreadedTCPServer(socketserver.ThreadingMixIn, socketserver.TCPServer):
    allow_reuse_address = True
    daemon_threads = True


def main():
    parser = argparse.ArgumentParser(description="A1 Swaara Local OTA & Delta Patch Server")
    parser.add_argument("--apk", default=str(DEFAULT_RELEASE_APK), help="Path to new APK to push")
    parser.add_argument("--apk-repo", default=str(DEFAULT_APK_REPO), help="Folder with baseline APKs (A1Swaara_apk)")
    parser.add_argument("--version", required=True, help="Target version string, e.g. 1.0.10")
    parser.add_argument("--code", required=True, type=int, help="Target versionCode, e.g. 11")
    parser.add_argument("--port", type=int, default=8787, help="HTTP port (default 8787)")
    parser.add_argument("--usb", action="store_true", help="Configure adb reverse for 127.0.0.1")
    parser.add_argument("--force", action="store_true", help="Mark forceUpdate=true in local manifest")
    parser.add_argument("--changelog", default="Local OTA test push from dev PC", help="Changelog text")
    parser.add_argument("--no-serve", action="store_true", help="Build patch + manifest only without starting server")
    args = parser.parse_args()

    new_apk = pathlib.Path(args.apk).resolve()
    if not new_apk.exists():
        print(f"[!] APK not found: {new_apk}")
        sys.exit(1)

    serve_dir = (REPO_ROOT / ".local_ota_stage").resolve()
    patches_dir = serve_dir / "patches"
    patches_dir.mkdir(parents=True, exist_ok=True)

    target_apk_name = f"A1_Swaara_v{args.version}.apk"
    staged_apk = serve_dir / target_apk_name
    shutil.copy2(new_apk, staged_apk)
    full_sha = create_delta_patch.sha256_file(str(staged_apk))
    full_size = staged_apk.stat().st_size

    host = "127.0.0.1" if args.usb else detect_lan_ip()
    base_url = f"http://{host}:{args.port}"

    if args.usb:
        res = subprocess.run(["adb", "reverse", f"tcp:{args.port}", f"tcp:{args.port}"], capture_output=True, text=True)
        if res.returncode == 0:
            print(f"[+] Configured adb reverse tcp:{args.port} -> tcp:{args.port}")
        else:
            print(f"[!] adb reverse failed ({res.stderr.strip()}); ensure USB debugging device is connected.")

    patches_manifest = []
    apk_repo = pathlib.Path(args.apk_repo)
    if apk_repo.exists():
        baseline_apks = sorted(apk_repo.glob("A1_Swaara_v*.apk"))[-2:]
        for old_apk in baseline_apks:
            from_ver = parse_apk_version(old_apk.name)
            from_code = guess_version_code(old_apk.name)
            if not from_ver or from_code <= 0 or from_code >= args.code:
                continue
            patch_rel = f"patches/patch_v{from_code}_to_v{args.code}.patch"
            patch_out = serve_dir / patch_rel
            meta = create_delta_patch.create_patch(str(old_apk), str(staged_apk), str(patch_out))
            patches_manifest.append({
                "fromVersionCode": from_code,
                "fromVersion": from_ver,
                "patchUrl": f"{base_url}/{patch_rel}",
                "patchSha256": meta["patch_sha256"],
                "patchSizeBytes": meta["patch_size"],
                "patchSizeLabel": f"{meta['patch_size'] / (1024 * 1024):.2f} MB",
            })

    manifest = {
        "version": args.version,
        "versionCode": args.code,
        "forceUpdate": args.force,
        "title": f"A1 Swaara v{args.version} (Local Push)",
        "sizeBytes": full_size,
        "sizeLabel": f"{full_size / (1024 * 1024):.2f} MB",
        "sha256": full_sha,
        "changelog": args.changelog,
        "downloadUrl": f"{base_url}/{target_apk_name}",
        "githubReleaseUrl": f"{base_url}/{target_apk_name}",
        "patches": patches_manifest,
    }

    (serve_dir / "version.json").write_text(json.dumps(manifest, indent=4) + "\n", encoding="utf-8")

    print("\n" + "=" * 64)
    print(f"[+] Local OTA Server Stage Ready: {serve_dir}")
    print(f"[+] Manifest URL: {base_url}/version.json")
    print(f"[+] App Setting -> About -> Local / LAN Patch Server -> {base_url}")
    print(f"[+] Delta patches built: {len(patches_manifest)}")
    print("=" * 64 + "\n")

    if args.no_serve:
        return

    handler = functools.partial(RangeRequestHandler, directory=str(serve_dir))
    with ThreadedTCPServer(("0.0.0.0", args.port), handler) as httpd:
        print(f"[*] Serving on 0.0.0.0:{args.port} (Ctrl+C to stop)...")
        try:
            httpd.serve_forever()
        except KeyboardInterrupt:
            print("\n[*] Server stopped.")


if __name__ == "__main__":
    main()
