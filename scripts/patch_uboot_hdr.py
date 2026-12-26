#!/usr/bin/env python3
"""Patch an Amlogic JMSC200A uboot env image to HDR auto (follow source).

The stock env passes ``hdr_policy=0`` (follow sink / always HDR) to the kernel,
which makes HDMI TX send HDR10-GAMMA_ST2084 even for the SDR home UI and causes
washed-out colors on SDR displays. This script changes every ``hdr_policy=0``
entry in the valid 64 KiB uboot env copies to ``hdr_policy=1`` (follow source /
auto) and recomputes each copy's little-endian CRC32.

Usage:
    python3 scripts/patch_uboot_hdr.py env_backup.img env_hdr_auto.img
"""

import argparse
import struct
import sys
import zlib
from pathlib import Path

ENV_COPY_SIZE = 0x10000
HDR_OLD = b"hdr_policy=0"
HDR_NEW = b"hdr_policy=1"


def patch_env(data: bytes):
    out = bytearray(data)
    valid = 0
    changed = 0
    for base in range(0, len(out) - ENV_COPY_SIZE + 1, ENV_COPY_SIZE):
        chunk = bytes(out[base : base + ENV_COPY_SIZE])
        stored_crc = struct.unpack_from("<I", chunk, 0)[0]
        if (zlib.crc32(chunk[4:]) & 0xFFFFFFFF) != stored_crc:
            continue
        valid += 1
        start = base
        while True:
            idx = out.find(HDR_OLD, start, base + ENV_COPY_SIZE)
            if idx < 0:
                break
            out[idx : idx + len(HDR_OLD)] = HDR_NEW
            start = idx + len(HDR_NEW)
            changed += 1
        if changed:
            crc = zlib.crc32(out[base + 4 : base + ENV_COPY_SIZE]) & 0xFFFFFFFF
            struct.pack_into("<I", out, base, crc)
    if valid == 0:
        raise ValueError(
            "no valid Amlogic uboot env copies found (64 KiB CRC32 check failed)"
        )
    return bytes(out), valid, changed


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input", type=Path, help="uboot env partition image backup")
    ap.add_argument("output", type=Path, help="patched env image to write")
    args = ap.parse_args()

    data = args.input.read_bytes()
    patched, valid, changed = patch_env(data)
    if changed == 0:
        print(
            f"{args.input}: {valid} valid env copies, no hdr_policy=0 entries "
            f"(already HDR auto?); writing unchanged"
        )
    else:
        print(
            f"{args.input}: {valid} valid env copies, replaced {changed} "
            f"hdr_policy=0 -> hdr_policy=1 entries"
        )
    args.output.write_bytes(patched)
    print(f"Wrote {args.output} ({len(patched)} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
