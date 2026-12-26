#!/usr/bin/env python3
"""Patch a JMSC200A Android boot v3 image to run fastbootd over Ethernet.

Appends the recovery init block from boot/fastbootd_tcp.rc to
init.recovery.amlogic.rc inside the gzip-compressed ramdisk, then rebuilds the
boot image with the new ramdisk size. The kernel and all other ramdisk files
are left untouched.

Tested on the stock JMSC200A Android 11 boot_b image (header v3, gzip cpio).
"""

import argparse
import gzip
import ipaddress
import struct
import sys
from pathlib import Path

MAGIC = b"ANDROID!"
PAGE = 4096
HEADER_V3_MIN = 1580
RC_PATH = "init.recovery.amlogic.rc"
MARKER = b"# --- fastbootd over Ethernet (added for USB-less flashing) ---"


def read_cpio(buf: bytes):
    entries = []
    i = 0
    while True:
        if buf[i : i + 6] != b"070701":
            raise ValueError(f"not a newc cpio archive at offset {i}")
        vals = [int(buf[i + 6 + j * 8 : i + 6 + (j + 1) * 8], 16) for j in range(13)]
        namesize = vals[11]
        size = vals[6]
        name = buf[i + 110 : i + 110 + namesize - 1].decode("utf-8")
        i += 110 + namesize
        i = (i + 3) & ~3
        data = buf[i : i + size]
        i += size
        i = (i + 3) & ~3
        if name == "TRAILER!!!":
            break
        entries.append((vals, name, data))
    return entries


def build_cpio(entries) -> bytes:
    out = bytearray()
    for vals, name, data in entries:
        v = list(vals)
        v[6] = len(data)
        name_b = name.encode("utf-8")
        v[11] = len(name_b) + 1
        header = b"070701" + b"".join(f"{x:08X}".encode() for x in v) + name_b + b"\0"
        out += header
        out += b"\0" * (-len(out) % 4)
        out += data
        out += b"\0" * (-len(data) % 4)
    trailer_name = b"TRAILER!!!\0"
    trailer_vals = [0] * 13
    trailer_vals[11] = len(trailer_name)
    out += b"070701" + b"".join(f"{x:08X}".encode() for x in trailer_vals)
    out += trailer_name
    out += b"\0" * (-len(out) % 4)
    return bytes(out)


def pad(data: bytes, page: int = PAGE) -> bytes:
    return data + b"\0" * (-len(data) % page)


def patch_boot(data: bytes, rc_block: bytes) -> bytes:
    if data[:8] != MAGIC:
        raise ValueError("not an Android boot image (missing ANDROID! magic)")

    header_version = struct.unpack_from("<I", data, 40)[0]
    header_size = struct.unpack_from("<I", data, 20)[0]
    if header_version != 3 or header_size < HEADER_V3_MIN:
        raise ValueError(
            f"unsupported boot image header v{header_version} (expected v3)"
        )

    kernel_size, ramdisk_size = struct.unpack_from("<II", data, 8)
    kernel = data[PAGE : PAGE + kernel_size]
    ramdisk_offset = PAGE + (kernel_size + PAGE - 1) // PAGE * PAGE
    ramdisk = data[ramdisk_offset : ramdisk_offset + ramdisk_size]
    if ramdisk[:2] != b"\x1f\x8b":
        raise ValueError("ramdisk is not gzip-compressed; only gzip is supported")

    entries = read_cpio(gzip.decompress(ramdisk))
    for idx, (vals, name, content) in enumerate(entries):
        if name != RC_PATH:
            continue
        block = rc_block.replace(b"\r\n", b"\n").strip(b"\n")
        marker_at = content.find(MARKER)
        if marker_at != -1:
            existing = content[marker_at:].strip(b"\n")
            if existing == block:
                return data
            base = content[:marker_at].rstrip(b"\n")
            new_content = base + b"\n\n" + block + b"\n"
        else:
            new_content = content.rstrip(b"\n") + b"\n\n" + block + b"\n"
        entries[idx] = (vals, name, new_content)
        break
    else:
        raise ValueError(f"{RC_PATH} not found in ramdisk")

    new_ramdisk = gzip.compress(build_cpio(entries), compresslevel=9, mtime=0)
    header = bytearray(data[:PAGE])
    struct.pack_into("<I", header, 12, len(new_ramdisk))

    image = bytes(header) + pad(kernel) + pad(new_ramdisk)
    if len(image) < len(data):
        image += b"\0" * (len(data) - len(image))
    if len(image) > len(data):
        raise ValueError(
            f"patched image ({len(image)} bytes) exceeds original image size ({len(data)} bytes)"
        )
    return image


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input", type=Path, help="stock or Magisk-patched boot image")
    ap.add_argument("output", type=Path, help="patched boot image to write")
    ap.add_argument(
        "--ip",
        default="192.168.10.2",
        help="static IPv4 address for the STB in fastbootd (default: 192.168.10.2; "
        "use an unused address in your router LAN subnet for router-based flashing)",
    )
    ap.add_argument(
        "--netmask",
        default="255.255.255.0",
        help="IPv4 netmask for the STB in fastbootd (default: 255.255.255.0)",
    )
    ap.add_argument(
        "--rc",
        type=Path,
        default=repo_root / "boot" / "fastbootd_tcp.rc",
        help="recovery init template to append (default: boot/fastbootd_tcp.rc)",
    )
    args = ap.parse_args()

    ipaddress.IPv4Address(args.ip)
    ipaddress.IPv4Network(f"0.0.0.0/{args.netmask}", strict=False)

    data = args.input.read_bytes()
    template = args.rc.read_bytes()
    rc_block = (
        template.replace(b"{{IP}}", args.ip.encode())
        .replace(b"{{NETMASK}}", args.netmask.encode())
    )
    patched = patch_boot(data, rc_block)
    if patched == data:
        print(f"{args.input}: already contains Ethernet fastbootd hook; copying unchanged")
    else:
        print(
            f"{args.input}: ramdisk patched ({len(data)} -> {len(patched)} bytes, "
            f"size preserved)"
        )
    args.output.write_bytes(patched)
    print(f"Wrote {args.output}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
