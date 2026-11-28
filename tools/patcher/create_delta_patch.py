#!/usr/bin/env python3
"""
Swaara Delta Patch Generator (tools/patcher/create_delta_patch.py)
Author: VarshuDev (@varshudev)

Generates compact, zero-dependency SWAARADIFF1 binary delta patches between two APK versions.
Compatible with SwaaraDeltaPatcher.kt on Android.

Usage:
  python create_delta_patch.py --old A1_Swaara_v1.0.5.apk --new A1_Swaara_v1.0.6.apk --output patch_v6_to_v7.patch [--update-version-json version.json]
"""

import argparse
import gzip
import hashlib
import json
import os
import struct
import sys
import time

MAGIC = b"SWAARADIFF1\n"
OP_EOF = 0x00
OP_COPY = 0x01
OP_INSERT = 0x02
OP_DIFF = 0x03

BLOCK_SIZE = 16


def sha256_file(filepath: str) -> str:
    h = hashlib.sha256()
    with open(filepath, "rb") as f:
        while chunk := f.read(64 * 1024):
            h.update(chunk)
    return h.hexdigest()


def create_patch(old_path: str, new_path: str, patch_path: str) -> dict:
    start_time = time.time()
    print(f"[*] Reading old APK: {old_path}")
    with open(old_path, "rb") as f:
        old_data = f.read()

    print(f"[*] Reading new APK: {new_path}")
    with open(new_path, "rb") as f:
        new_data = f.read()

    old_len = len(old_data)
    new_len = len(new_data)
    new_sha256 = hashlib.sha256(new_data).hexdigest()

    print(f"[*] Old size: {old_len:,} bytes | New size: {new_len:,} bytes")
    print(f"[*] New SHA-256: {new_sha256}")

    # Build block index for old data
    print("[*] Building block index for old APK...")
    index = {}
    for i in range(0, old_len - BLOCK_SIZE + 1, BLOCK_SIZE):
        blk = old_data[i : i + BLOCK_SIZE]
        if blk not in index:
            index[blk] = []
        index[blk].append(i)

    print(f"[*] Indexed {len(index):,} unique blocks. Computing differential instructions...")

    instructions = bytearray()
    new_pos = 0
    pending_insert = bytearray()

    def flush_insert():
        nonlocal pending_insert
        if pending_insert:
            ins_len = len(pending_insert)
            instructions.append(OP_INSERT)
            instructions.extend(struct.pack(">i", ins_len))
            instructions.extend(pending_insert)
            pending_insert = bytearray()

    while new_pos < new_len:
        if new_pos + BLOCK_SIZE <= new_len:
            blk = bytes(new_data[new_pos : new_pos + BLOCK_SIZE])
            best_match_pos = -1
            best_match_len = 0

            if blk in index:
                # Find longest match among candidates
                for cand_pos in index[blk]:
                    # Match forward
                    cur_match = 0
                    while (
                        new_pos + cur_match < new_len
                        and cand_pos + cur_match < old_len
                        and new_data[new_pos + cur_match] == old_data[cand_pos + cur_match]
                    ):
                        cur_match += 1

                    if cur_match > best_match_len:
                        best_match_len = cur_match
                        best_match_pos = cand_pos

            if best_match_len >= 32:
                # Emit COPY instruction
                flush_insert()
                instructions.append(OP_COPY)
                instructions.extend(struct.pack(">qi", best_match_pos, best_match_len))
                new_pos += best_match_len
                continue

        # No sufficient match: accumulate literal byte
        pending_insert.append(new_data[new_pos])
        new_pos += 1

    flush_insert()
    instructions.append(OP_EOF)

    print(f"[*] Raw instructions size: {len(instructions):,} bytes. Compressing with GZIP level 9...")
    compressed_instructions = gzip.compress(bytes(instructions), compresslevel=9)

    # Write output patch file
    os.makedirs(os.path.dirname(os.path.abspath(patch_path)) or ".", exist_ok=True)
    with open(patch_path, "wb") as f:
        # 1. Magic
        f.write(MAGIC)
        # 2. Uncompressed Header: new_size (Long) + target_sha256 (DataOutputStream UTF format: 2-byte length + utf8 string)
        f.write(struct.pack(">q", new_len))
        sha_bytes = new_sha256.encode("utf-8")
        f.write(struct.pack(">H", len(sha_bytes)))
        f.write(sha_bytes)
        # 3. GZIP Compressed instruction stream
        f.write(compressed_instructions)

    patch_size = os.path.getsize(patch_path)
    patch_sha256 = sha256_file(patch_path)
    ratio = (patch_size / new_len) * 100
    duration = time.time() - start_time

    print(f"[+] Patch generated in {duration:.2f}s: {patch_path}")
    print(f"[+] Patch size: {patch_size:,} bytes ({patch_size / (1024*1024):.2f} MB, {ratio:.1f}% of full APK)")
    print(f"[+] Patch SHA-256: {patch_sha256}")

    return {
        "patch_size": patch_size,
        "patch_sha256": patch_sha256,
        "new_size": new_len,
        "new_sha256": new_sha256,
    }


def update_version_json(
    version_json_path: str,
    from_version_code: int,
    from_version: str,
    patch_url: str,
    patch_meta: dict,
):
    if not os.path.exists(version_json_path):
        print(f"[!] Warning: version.json not found at {version_json_path}")
        return

    with open(version_json_path, "r", encoding="utf-8-sig") as f:
        data = json.load(f)

    patches = data.get("patches", [])
    # Remove existing patch for same fromVersionCode
    patches = [p for p in patches if p.get("fromVersionCode") != from_version_code]

    size_mb = patch_meta["patch_size"] / (1024 * 1024)
    patches.append(
        {
            "fromVersionCode": from_version_code,
            "fromVersion": from_version,
            "patchUrl": patch_url,
            "patchSha256": patch_meta["patch_sha256"],
            "patchSizeBytes": patch_meta["patch_size"],
            "patchSizeLabel": f"{size_mb:.2f} MB",
        }
    )

    data["patches"] = patches
    with open(version_json_path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=4)
        f.write("\n")

    print(f"[+] Updated {version_json_path} with new delta patch entry.")


def main():
    parser = argparse.ArgumentParser(description="A1 Swaara Delta Patch Generator")
    parser.add_argument("--old", required=True, help="Path to baseline (older) APK")
    parser.add_argument("--new", required=True, help="Path to target (newer) APK")
    parser.add_argument("--output", required=True, help="Path for output .patch file")
    parser.add_argument("--update-version-json", help="Path to version.json to update")
    parser.add_argument("--from-code", type=int, default=6, help="fromVersionCode")
    parser.add_argument("--from-ver", default="1.0.5", help="fromVersion string")
    parser.add_argument("--patch-url", default="", help="Public URL for the patch")

    args = parser.parse_args()

    meta = create_patch(args.old, args.new, args.output)

    if args.update_version_json:
        patch_url = args.patch_url or f"https://github.com/VarshuDev/A1Swaara_apk/raw/main/{args.output}"
        update_version_json(
            args.update_version_json,
            args.from_code,
            args.from_ver,
            patch_url,
            meta,
        )


if __name__ == "__main__":
    main()
