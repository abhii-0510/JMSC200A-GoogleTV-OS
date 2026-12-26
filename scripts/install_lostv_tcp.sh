#!/usr/bin/env bash
# Flash LineageOS 18.1 ATV to JMSC200A fastbootd over Ethernet (tcp:192.168.10.2).
# Usage: ./install_lostv_tcp.sh <JMSC200A-lineage-os-tv-dir> <patched-boot.img> [serial]
set -euo pipefail

if [ "$#" -lt 2 ]; then
    echo "Usage: $0 <JMSC200A-lineage-os-tv-dir> <patched-boot.img> [fastboot-serial]" >&2
    echo "Example: $0 ~/jmstb-work/JMSC200A-lineage-os-tv ~/jmstb-work/JMSC200A-lineage-os-tv/data/boot_stock_tcp.img" >&2
    exit 1
fi

ROOT="$1"
BOOT_IMG="$2"
SERIAL="${3:-tcp:192.168.10.2}"
PART_DIR="$ROOT/partitions"
LOS_DIR="$PART_DIR/los18_atv"

SYS_IMG="$LOS_DIR/system_b.img"
PROD_IMG="$LOS_DIR/product_b.img"
SYSEXT_IMG="$LOS_DIR/system_ext_b.img"

for f in "$SYS_IMG" "$PROD_IMG" "$SYSEXT_IMG" "$BOOT_IMG" \
         "$PART_DIR/vbmeta_b.img" "$PART_DIR/vbmeta_system_b.img" "$PART_DIR/vendor_boot_b.img"; do
    [ -f "$f" ] || { echo "Missing $f" >&2; exit 1; }
done

SYS_SIZE=$(stat -c%s "$SYS_IMG" 2>/dev/null || stat -f%z "$SYS_IMG")
PROD_SIZE=$(stat -c%s "$PROD_IMG" 2>/dev/null || stat -f%z "$PROD_IMG")
SYSEXT_SIZE=$(stat -c%s "$SYSEXT_IMG" 2>/dev/null || stat -f%z "$SYSEXT_IMG")

echo "Using fastboot device: $SERIAL"

if ! fastboot -s "$SERIAL" getvar is-userspace 2>&1 | grep -q "is-userspace: yes"; then
    echo "Rebooting into fastbootd..."
    fastboot -s "$SERIAL" reboot fastboot
    for _ in $(seq 1 20); do
        fastboot -s "$SERIAL" getvar is-userspace 2>&1 | grep -q "is-userspace: yes" && break
        sleep 3
    done
    if ! fastboot -s "$SERIAL" getvar is-userspace 2>&1 | grep -q "is-userspace: yes"; then
        echo "Device is not in fastbootd at $SERIAL. Boot it into fastbootd and retry." >&2
        exit 1
    fi
fi

fastboot -s "$SERIAL" snapshot-update cancel >/dev/null 2>&1 || true
fastboot -s "$SERIAL" delete-logical-partition system_b-cow >/dev/null 2>&1 || true

fastboot -s "$SERIAL" --disable-verity --disable-verification flash vbmeta_b "$PART_DIR/vbmeta_b.img"
fastboot -s "$SERIAL" --disable-verity --disable-verification flash vbmeta_system_b "$PART_DIR/vbmeta_system_b.img"
fastboot -s "$SERIAL" flash vendor_boot_b "$PART_DIR/vendor_boot_b.img"
fastboot -s "$SERIAL" flash boot_b "$BOOT_IMG"

fastboot -s "$SERIAL" resize-logical-partition system_b "$SYS_SIZE"
fastboot -s "$SERIAL" flash system_b "$SYS_IMG"

fastboot -s "$SERIAL" resize-logical-partition product_b "$PROD_SIZE"
fastboot -s "$SERIAL" flash product_b "$PROD_IMG"

fastboot -s "$SERIAL" resize-logical-partition system_ext_b "$SYSEXT_SIZE"
fastboot -s "$SERIAL" flash system_ext_b "$SYSEXT_IMG"

echo "LineageOS 18.1 Android TV installed! Rebooting..."
fastboot -s "$SERIAL" reboot
