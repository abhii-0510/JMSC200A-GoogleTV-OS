# JMSC200A Google TV OS (Franklin UI & Magisk Suite)

End-to-end setup and customization guide for the **Jio Set-Top Box (`JMSC200A` / Amlogic `S905X2` `G12A` / Android 11, 32-bit userspace)** — LineageOS 18.1 Android TV base, systemless **Material 3 Expressive (Franklin OS)** firmware mods, clean boot branding (no watermark, Google TV animation), HDR/DNS fixes, Google Cast/Miracast fixes, and the Magisk module stack.

---

## Repository Layout

```text
.
├── boot/
│   ├── bootanimation_60fps.zip    # Clean Google TV boot animation (720x414 @ 60fps)
│   ├── clean_logo.img             # Clean `logo` partition (watermark removed)
│   ├── clean_bootup.bmp           # Clean U-Boot/odm_ext bootup splash (watermark removed)
│   ├── fastbootd_tcp.rc           # Recovery init hook for fastbootd over Ethernet
│   └── build_60fps_bootanim.py    # Generator for bootanimation_60fps.zip
├── modules/
│   ├── jio_stb_optimize/          # FranklinSystemExtras, RROs, 60fps bootanim, tuning, Cast/Miracast
│   ├── jio_google_cast_privapp/   # Pins official Android 11 MediaShell v1.68
│   ├── jio_assistant_mic/         # Google TV Assistant, GoogleTTS, remote mic keylayouts
│   ├── jio_remote_remapper/       # Button remapper + BusyBox WebUI (:8080)
│   └── jio_bt_hires_codecs/       # LDAC / aptX / aptX-HD / AAC over A2DP
├── scripts/
│   ├── build_all.ps1              # Builds FranklinSystemExtras + 4 RRO overlays, stages module files
│   ├── patch_uboot_hdr.py         # Patches uboot env hdr_policy=0 -> hdr_policy=1 (CRC32)
│   ├── patch_boot_tcp.py          # Patches boot image ramdisk for fastbootd over Ethernet
│   └── install_lostv_tcp.sh       # Flashes LineageOS over Ethernet (tcp:<stb-ip>)
├── src/
│   ├── franklin_extras/           # FranklinSystemExtras app source
│   └── overlays/                  # 4 static RRO overlays
└── README.md
```

Generated build output (`build/`, `out/`, `rro/`), APKs/SOs staged inside modules, and local backups are gitignored.

---

## Requirements & Prerequisites

### Hardware
- **Jio STB `JMSC200A`** (Amlogic S905X2 / G12A, 2 GB RAM, 32-bit userspace).
- **PC (Windows 10/11, macOS, or Linux)** with an **Ethernet port** (or USB-to-Ethernet adapter) + Ethernet cable for the initial MicroACS ADB unlock and, if needed, USB-less `fastbootd` flashing. `start_toolkit.bat` is Windows-only; on macOS/Linux run the Python toolkit directly with a manual `192.168.10.1/24` address on the Ethernet adapter.
- **USB data cable for `fastboot`/`fastbootd` (optional — Ethernet fallback included):** a **4-pin USB-A-to-A data cable** (charge-only cables fail) from the STB's **black USB port** to a USB-A port on the PC/hub, or a 4-pin USB Type-C data cable with a USB-A OTG adapter.
  - **Port orientation:** on `JMSC200A`, the **black USB port is the OTG/device port**; the **blue USB port is host-only** and will never enumerate the STB to a PC. Many USB-A→USB-C cables also present the wrong CC/VBUS orientation and never enumerate. If USB fastboot is unavailable, use **fastbootd over Ethernet** (router LAN or direct cable) — no USB data cable needed. See [USB-Less Flashing](#option-b-usb-less-fastbootd-over-ethernet-tested).
- **USB keyboard or mouse** (recommended for first boot until the BLE remote is paired).

### PC Software
- **Python 3.10+** (with *Add Python to PATH*) — required by `OpenJioSTB-Systemless`.
- **Android Platform Tools** (`adb`, `fastboot`) + **Google/Amlogic Fastboot USB Drivers** on Windows.
- **JDK 8+ and Android SDK** (`build-tools` + `platforms/android-30+`) — only needed to build APKs/overlays from source.

### Verified Hardware Status
- **Widevine L1** intact out of the box (`securityLevel=L1`, `systemId=26663`, Widevine CDM `16.0.1@005`, `maxHdcpLevel=HDCP-2.3`, `widevinekeybox` provisioned in `unifykeys`).

---

## Quick Install Checklist

1. Unlock bootloader / enable permissive SELinux / root via [OpenJioSTB-Systemless](#phase-1-bootloader-unlock-permissive-selinux--root).
2. Flash LineageOS 18.1 Android TV base over USB or [Ethernet fastbootd](#option-b-usb-less-fastbootd-over-ethernet-tested) with [Phase 2](#phase-2-base-android-tv-firmware-lineageos-181-atv).
3. Apply clean boot branding (see [Boot Branding](#boot-branding-clean-logo--google-tv-animation)).
4. Install Magisk modules from [Phase 3](#phase-3-magisk-modules) / GitHub Releases.
5. Build and push Franklin firmware files with `scripts/build_all.ps1` (see [Building From Source](#building-from-source)).
6. Apply HDR and Private DNS fixes if needed (see [HDR / DNS / Cast Fixes](#hdr--dns--cast-fixes)).

---

## Boot Branding: Clean Logo + Google TV Animation

The stock STB shows a `-themayankraut` watermark in **two** places during boot and a LineageOS Android TV boot animation. This repo replaces all of them.

### 1. Clean boot logo (both locations required)

U-Boot reads the `logo` partition **and** `/mnt/vendor/odm_ext/logo_files/bootup.bmp`. Replacing only one leaves the watermark visible on some boot stages.

Back up stock partitions first (from a rooted STB; `su` may be `/system/bin/phh-su` on some builds):

```bash
adb shell 'su -c "dd if=/dev/block/by-name/logo of=/sdcard/logo_backup.img bs=64k"'
adb pull /sdcard/logo_backup.img logo_backup.img
adb shell 'su -c "cp /mnt/vendor/odm_ext/logo_files/bootup.bmp /sdcard/bootup_backup.bmp"'
adb pull /sdcard/bootup_backup.bmp bootup_backup.bmp
```

Flash the clean logo partition:

```bash
fastboot flash logo boot/clean_logo.img
```

Replace the odm_ext splash (requires root ADB):

```bash
adb root
adb push boot/clean_bootup.bmp /data/local/tmp/bootup.bmp
adb shell 'mount -o rw,remount /mnt/vendor/odm_ext && \
  cp /data/local/tmp/bootup.bmp /mnt/vendor/odm_ext/logo_files/bootup.bmp && \
  chmod 644 /mnt/vendor/odm_ext/logo_files/bootup.bmp && \
  sync && mount -o ro,remount /mnt/vendor/odm_ext'
```

Verify after reboot:

```bash
adb shell 'md5sum /dev/block/by-name/logo /mnt/vendor/odm_ext/logo_files/bootup.bmp'
# logo:              c68e69bbdc8b89a788a594a1d90adbd2
# odm_ext bootup:    76050a042089b5b7c35b80e255d31c44
```

### 2. Clean Google TV boot animation

`boot/bootanimation_60fps.zip` is the clean **Google TV** animation (`720x414 @ 60fps`, 276 frames, no watermark). It is staged into the Magisk module at `modules/jio_stb_optimize/system/media/bootanimation.zip` by `scripts/build_all.ps1`, which overrides `/system/media/bootanimation.zip` systemlessly.

To install it manually on a rooted STB:

```bash
adb root
adb push boot/bootanimation_60fps.zip /data/local/tmp/bootanimation.zip
adb shell 'mkdir -p /data/adb/modules/jio_stb_optimize/system/media && \
  cp /data/local/tmp/bootanimation.zip /data/adb/modules/jio_stb_optimize/system/media/bootanimation.zip && \
  chmod 644 /data/adb/modules/jio_stb_optimize/system/media/bootanimation.zip && sync'
adb reboot
```

Verify the active file after reboot:

```bash
adb shell 'md5sum /system/media/bootanimation.zip'
# expected: 9c93c73df1722304f3a5fdd16b7b668f
```

> The old LineageOS animation with watermark is only an inactive backup at `/data/local/tmp/old_modules_backup/jio_stb_core/system/media/bootanimation.zip`. Delete that folder if you want no copy left on the device.

### Rebuilding the animation (optional)

```bash
python3 boot/build_60fps_bootanim.py [src_dir] [out_dir] [zip_path]
```

Defaults: `boot/lottie_bootanim_src` -> `boot/lottie_bootanim_60fps` -> `boot/bootanimation_60fps.zip`.

---

## Phase 1: Bootloader Unlock, Permissive SELinux & Root

Credit: **[themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless)** (built on **[Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)** and **[Magisk](https://github.com/topjohnwu/Magisk)**).

1. **Ethernet ADB unlock (MicroACS):** Connect STB to PC via Ethernet, run `start_toolkit.bat` (WebUI `http://127.0.0.1:8766`), start MicroACS (`JMS` series), power-cycle the STB, and connect ADB at `192.168.10.2:5555`. On macOS/Linux, start the Python toolkit manually with `192.168.10.1/24` assigned to the Ethernet adapter (`networksetup -setmanual "USB 10/100/1000 LAN" 192.168.10.1 255.255.255.0` or `ip addr add 192.168.10.1/24 dev eth0`). After a factory reset, accept the **Allow USB debugging?** prompt on the TV for your PC (check *Always allow*).
2. **Stage 1 — Unlock & permissive:** sets bootloader lock state (`lock=10100000`), `EnableSelinux=permissive`, enables USB OTG via `CVE-2024-31317` + `bootenv.jar`.
3. **Stage 2 — Backup stock partitions:** always back up `boot<slot>.img`, `bootup.bmp`, and `logo.img` before flashing.
4. **Stage 3 — Magisk root:** patch the boot image with Magisk (`KEEPVERITY=true`), flash it, and install the clean boot logo as described in [Boot Branding](#boot-branding-clean-logo--google-tv-animation).

---

## Phase 2: Base Android TV Firmware (LineageOS 18.1 ATV)

Credit: **[usefulnpc / JMSC200A-lineage-os-tv](https://github.com/usefulnpc/JMSC200A-lineage-os-tv)** (LineageOS 18.1 Android TV port).

### Included in the base firmware
- **Dynamic logical partitions (`partitions/los18_atv/`):** `system_b.img`, `product_b.img`, `system_ext_b.img`.
- **Verified boot & kernel images:** `vbmeta_b.img`, `vbmeta_system_b.img`, `vendor_boot_b.img`, `boot_stock.img`, `boot_magisk_patched.img`.
- **Cross-platform fastbootd flashers:** `install_lostv.bat` / `install_lostv.ps1` (Windows), `install_lostv.sh` (Linux/macOS).
- **GApps & Jio remote helpers:** `MindTheGapps-ATV-Magisk.zip`, `apks/JioBleMic.apk`, `apks/JioKeyMapper.apk`.

### Installation

There are two ways to reach `fastbootd`: USB (if your cable/port enumerates) or **Ethernet/LAN** (tested fallback that needs no USB data cable).

#### Option A — USB fastbootd

1. Connect the STB's **black USB port** (OTG/device) with a 4-pin USB-A-to-A data cable to a USB-A port on the PC/hub, and boot the unlocked STB into `fastboot`/`fastbootd`.
2. Run `install_lostv.bat` (Windows) or `install_lostv.sh` (Linux/macOS). It enters `fastbootd`, cancels pending Virtual A/B snapshots, disables AVB/verity on `vbmeta_b` and `vbmeta_system_b`, flashes `vendor_boot_b` and `boot_b` (or `boot_magisk_patched.img` to keep root), resizes/flashes `system_b.img`, `product_b.img`, `system_ext_b.img`, and reboots to recovery for **Wipe data / Factory reset** on first boot from stock JioOS.

#### Option B: USB-less fastbootd over Ethernet (tested)

If USB `fastboot` never enumerates (for example, no USB-A-to-A cable or an A-to-C cable with the wrong CC orientation), patch the boot image's recovery init to switch userspace `fastbootd` to TCP and bring up `eth0` with a static IPv4 address. Normal Android boot is unaffected; the hook only runs in recovery/fastbootd.

Two network layouts work:

- **Router LAN (recommended):** connect the STB LAN port to your router and keep the host on the same router (Wi-Fi or Ethernet). Pick an unused address in the router's LAN subnet — for example, on a `10.1.1.0/24` router where the host is `10.1.1.13`, use `10.1.1.200` for the STB. No host IP changes are needed. Choose an address outside the router's DHCP pool (or reserve it) and make sure AP/client isolation is off.
- **Direct cable:** connect the STB LAN port to the host's USB-Ethernet dongle and set the host to static `192.168.10.1/24`. The default STB address is `192.168.10.2` (no `--ip` needed). This is the layout used for the original end-to-end test.

1. **Connect Ethernet.** For a router, plug the STB LAN port into a router LAN port and confirm the host is on the same subnet (`ifconfig`/`ip addr`). For a direct cable, assign the host IP:
   ```bash
   # macOS direct cable only (use your adapter's network service name)
   networksetup -setmanual "USB 10/100/1000 LAN" 192.168.10.1 255.255.255.0
   # Linux direct cable only
   sudo ip addr add 192.168.10.1/24 dev eth0
   ```
   Android Settings may show Ethernet as "Not connected" while the link is up; fastbootd configures `eth0` itself.

2. **Patch the boot image with the STB's Ethernet IP** from this repo root. `LINEAGE` is your `JMSC200A-lineage-os-tv` checkout (contains `partitions/` and `data/` from its Releases):
   ```bash
   LINEAGE=~/jmstb-work/JMSC200A-lineage-os-tv

   # Router LAN example: 10.1.1.200 on a 10.1.1.0/24 router (change to your subnet!)
   python3 scripts/patch_boot_tcp.py "$LINEAGE/data/boot_stock.img" \
     "$LINEAGE/data/boot_stock_tcp.img" --ip 10.1.1.200 --netmask 255.255.255.0

   # Direct cable default (192.168.10.2/24) instead:
   # python3 scripts/patch_boot_tcp.py "$LINEAGE/data/boot_stock.img" "$LINEAGE/data/boot_stock_tcp.img"

   # To keep Magisk root, patch data/boot_magisk_patched.img instead and use that output below.
   ```
   The script fills `boot/fastbootd_tcp.rc` with `--ip`/`--netmask`, appends it to `init.recovery.amlogic.rc` inside the boot v3 gzip ramdisk, preserves the 64 MiB image size, and is idempotent. Re-running with a different IP replaces the existing hook. Back up the current `boot_b` first (your Stage 2 backup or `adb shell su -c 'dd if=/dev/block/by-name/boot_b of=/sdcard/boot_b_backup.img'`).

3. **Flash the patched boot to `boot_b` from rooted Android** (ADB over Wi-Fi/Ethernet):
   ```bash
   adb push "$LINEAGE/data/boot_stock_tcp.img" /data/local/tmp/boot_tcp.img
   adb shell su -c 'dd if=/data/local/tmp/boot_tcp.img of=/dev/block/by-name/boot_b bs=1M conv=fsync && sync'
   adb shell su -c 'md5sum /data/local/tmp/boot_tcp.img /dev/block/by-name/boot_b'  # hashes must match
   adb reboot fastboot
   ```
   Wait ~30–60 s, then verify from the host (use your chosen STB IP — router example `10.1.1.200`, direct default `192.168.10.2`):
   ```bash
   ping -c1 10.1.1.200
   fastboot -s tcp:10.1.1.200 getvar is-userspace   # expect: is-userspace: yes
   ```
   If it does not answer, confirm the STB IP is in the same subnet as the host and not already in use, then power-cycle the STB (it returns to normal Android because the hook only runs in recovery) and retry, or restore the `boot_b` backup.

4. **Run the Ethernet installer** from this repo root, passing the same serial:
   ```bash
   ./scripts/install_lostv_tcp.sh "$LINEAGE" "$LINEAGE/data/boot_stock_tcp.img" tcp:10.1.1.200
   ```
   This runs the same sequence as `install_lostv.sh` (cancel pending Virtual A/B snapshot, disable verity/verification on both vbmeta partitions, flash `vendor_boot_b`, patched `boot_b`, resize + flash `system_b`, `product_b`, `system_ext_b`, reboot). The third argument overrides the default serial `tcp:192.168.10.2`; omit it only for the direct-cable default. The "Invalid sparse file format at header magic" lines are normal for raw images and are not errors.

5. After first boot, turn on ADB again (Settings → Device Preferences → About → tap Build 7 times, then Developer options → Network/USB debugging). Magisk root is not present if you flashed the stock+TCP boot; patch `data/boot_magisk_patched.img` (or `boot_magisk_patched.img`) with the same script and flash it before installing the modules below.

#### Post-boot remote & GApps setup

```bash
adb install -r -g apks/JioKeyMapper.apk
adb install -r -g apks/JioBleMic.apk
adb shell pm grant com.helper.jiokeys android.permission.READ_LOGS
adb shell settings put secure enabled_accessibility_services com.helper.jiokeys/com.helper.jiokeys.KeyMapperService
adb shell settings put secure accessibility_enabled 1
adb shell settings put secure voice_recognition_service com.helper.jioblemic/.JioRecognitionService
```

---

## Phase 3: Magisk Modules

Ready-to-flash ZIPs for the custom/modified modules are under **[GitHub Releases (v1.0)](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0)**.

| Module | ID | Source | What it does |
| :--- | :--- | :--- | :--- |
| **Jio STB Optimizer + Franklin Extras** | `jio_stb_optimize` | This repo | Systemless **FranklinSystemExtras**, 4 RRO overlays, **60fps Google TV boot animation**, live resolution IPC (`ram_watch.sh`), ZRAM/VM tuning, Netflix props spoof, USB NTFS/exFAT SELinux rules, HDR→SDR tone-map fix, Cast/Miracast latency + discovery fix. |
| **Google Cast Priv-App** | `jio_google_cast_privapp` | This repo | Pins official Android 11 compatible **MediaShell v1.68** (`410410110`) at `/product/priv-app/MediaShell`; removes broken `/data/app` updates. |
| **Google Assistant & Remote Mic** | `jio_assistant_mic` | `themayankraut` | Systemless Google TV Assistant (`Katniss`), `GoogleTTS`, headless `AtvRemoteService`, 10 Jio remote mic `.kl` keylayouts. |
| **Universal Remote Remapper** | `jio_remote_remapper` | `themayankraut` | Real-time button remapper (`hotkeys_daemon.sh`) with Triple-Tap-to-Map and BusyBox WebUI at `http://<STB_IP>:8080`. |
| **Hi-Res Bluetooth Codecs** | `jio_bt_hires_codecs` | `themayankraut` | Disables hardware A2DP offload to unlock LDAC (990/660/330 kbps), aptX, aptX-HD, AAC over Bluetooth. |
| **MindTheGapps Android 11 ATV** | `mindthegapps-atv11` | `MindTheGapps` / `usefulnpc` / `themayankraut` | Systemless Play Store, GMS Core, GSF (`SetupWraith` stripped so boot isn't hijacked). |
| **Systemless Hosts** | `hosts` | Magisk built-in | Enables `/etc/hosts` adblocking (AdAway root mode). Enable in Magisk App → Settings → Systemless Hosts. |

---

## Franklin OS Firmware Components

### 1. Firmware system app (`src/franklin_extras` -> `FranklinSystemExtras.apk`)
Installed systemlessly as `/system_ext/priv-app/FranklinSystemExtras/FranklinSystemExtras.apk` (`com.jio.franklin.extras`):

- **`TvSettingsActivity`** — exposes TV Settings as a `LEANBACK_LAUNCHER` tile for third-party launchers.
- **`QuickSettingsActivity`** — Franklin M3E quick settings sheet (resolution, Wi-Fi, Bluetooth, accessibility, volume, launcher settings, TV Settings, RAM optimizer, sounds, screensaver, lullaby timer, sleep, restart).
- **`DisplayResolutionActivity`** — live `1080p` / `720p` / `540p` + DPI switcher via `SysExec` IPC to `ram_watch.sh` (`resolution.conf`), persistent across reboots.
- **`FranklinDreamService`** — full-screen ambient screensaver with Ken Burns pan/zoom, M3E `ScallopedClockView`, date pill, quote bar.
- **`RecentsActivity`** — hardware-friendly recent apps switcher with one-click app kill.

### 2. RRO overlays (`src/overlays`)
Four static RRO overlays installed under `/product/overlay/`:

- **`FrameworksResFranklinOverlay`** — M3E dark/light surface palette and readable light toast pill (`#F2F5F6FA`).
- **`SystemUIFranklinOverlay`** — rounded tooltips, volume panel, `#34D399` accent tint.
- **`TvSettingsResolutionOverlay`** — adds Display Resolution inside Settings → Display & Sound, removes white preference header, improves row contrast.
- **`SettingsProviderFranklinOverlay`** — firmware defaults for screensaver, animation scales, stay-awake.

---

## HDR / DNS / Cast Fixes

### Washed-out colors / HDR stuck on (`hdr_policy=0`)

Stock uboot env passes `hdr_policy=0` (follow sink / always HDR), making the SDR UI look washed out on HDR sinks. Patch it to `hdr_policy=1` (follow source / auto):

```bash
# Backup env
adb shell 'su -c "dd if=/dev/block/by-name/env of=/sdcard/env_backup.img bs=64k"'
adb pull /sdcard/env_backup.img env_backup.img

# Patch (replaces hdr_policy=0 -> 1, recomputes CRC32)
python3 scripts/patch_uboot_hdr.py env_backup.img env_hdr_auto.img

# Flash and reboot
adb push env_hdr_auto.img /sdcard/env_hdr_auto.img
adb shell 'su -c "dd if=/sdcard/env_hdr_auto.img of=/dev/block/by-name/env bs=64k conv=fsync; sync"'
adb reboot
```

Verify after reboot:

```bash
adb shell 'cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status'   # SDR on home UI
adb shell 'getprop persist.vendor.sys.hdr.state'                 # 2 (MODE_AUTO)
adb shell 'settings get global nrdp_platform_capabilities'       # "hdrOutputType":"auto"
```

Manual userspace HDR mode: `adb shell su -c 'setprop persist.vendor.sys.hdr.state 2'` and set `nrdp_platform_capabilities` JSON `"hdrOutputType":"auto"` while preserving other fields. For RGB output use `echo rgb,8bit > /sys/class/amhdmitx/amhdmitx0/attr` (`444,8bit` is YUV 4:4:4).

### Monitors that falsely advertise HDR10

Some budget monitors advertise `SMPTE ST 2084: 1` in EDID but cannot display PQ. `jio_stb_optimize/service.sh` forces HDR→SDR tone mapping at boot:

```bash
adb shell 'su -c "cd /sys/module/aml_media/parameters; echo N > dolby_vision_enable; echo 1 > hdr_mode; echo 1 > force_output; echo 2 > hdr_policy"'
adb shell 'cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status'   # SDR, even during HDR playback
```

This disables Dolby Vision and HDR10 passthrough. On a real HDR TV, remove that block from `service.sh` (or `echo 1 > hdr_policy; echo 0 > force_output; echo 2 > hdr_mode`).

### Google sign-in fails ("problem communicating with Google servers")

`jio_stb_optimize` previously forced Private DNS hostname mode to `dns.adguard-dns.com`. If that DoT host is unreachable, all DNS breaks even though IP connectivity works (`ping 8.8.8.8` works, `ping google.com` fails).

The module now uses `private_dns_mode=opportunistic` and clears `private_dns_specifier`. Apply immediately without reflashing:

```bash
adb shell 'settings put global private_dns_mode opportunistic; settings delete global private_dns_specifier'
adb shell 'ping -c2 google.com'
```

Keep AdGuard DNS only on networks where its hostname is reachable; otherwise use opportunistic DNS or Systemless Hosts (AdAway).

---

## Known Issues & Fixes

1. **Fastboot doesn't see the STB** — confirm the cable is in the **black USB port** (OTG/device); the **blue port is host-only** on this hardware and will never enumerate the STB to a PC. Use a true 4-pin USB-A-to-A data cable into a USB-A host port (or USB-C OTG adapter); USB-A→USB-C cables may fail due to CC/VBUS orientation. On Windows also install/select the Android Bootloader Interface/Google USB driver. If USB fastboot still refuses, use **fastbootd over Ethernet** (router LAN or direct cable, `tcp:<stb-ip>`) — see [USB-Less Flashing](#option-b-usb-less-fastbootd-over-ethernet-tested).
2. **Stuck on "Searching for accessories..." on first boot** — fresh LineageOS clears Bluetooth pairings. Pair the Jio BLE remote or use a USB mouse/keyboard to finish setup, then install `JioBleMic.apk` + `JioKeyMapper.apk`.
3. **Blurry display / `wm size` resets on reboot** — use Settings → Display & Sound → Display Resolution (`1080p`/`720p`/`540p`), persisted via `SysExec` + `ram_watch.sh` (`resolution.conf`).
4. **USB pen drive not detected (NTFS/exFAT)** — SELinux rules for `vold`, `sgdisk`, `fsck_untrusted`, `blkid_untrusted` are included in `jio_stb_optimize/sepolicy.rule`.
5. **Netflix error `-14` / "not optimised for Netflix"** — `jio_stb_optimize/post-fs-data.sh` resets props (`ro.nrdp.modelgroup=JMSC200A`, `ro.nrdp.validation=ninja_8`, stock fingerprint, `ro.boot.verifiedbootstate=green`, `ro.debuggable=0`).
6. **"su binary not from Magisk" / boot hang after reboots** — use only official `topjohnwu/Magisk`; avoid conflicting `/system/xbin/su` scripts. Keep `jio_bootloop_protector` installed when experimenting.
7. **High RAM usage / UI stutter / background adblocker killed** — `jio_stb_optimize` tunes ZRAM/VM (`vm.swappiness=100`), caps cached processes at 6, sets `0.5` animation scales, uses opportunistic Private DNS, and supports Systemless Hosts so RAM cleanup doesn't kill adblocking.
8. **Cast disappears / Play Store breaks cast (`castauth`) / Miracast lag** — `jio_google_cast_privapp` pins MediaShell v1.68; `sepolicy.rule` + `magiskpolicy --live` fix `wpa_cli` `unix_dgram_socket` sendto; `miracast_wfd_helper.sh` keeps `rtl88x2es` `tpt_mode=0` / `scan_deny=0` idle and switches to `tpt_mode=1` + performance governor only during active Miracast.
9. **No Settings tile in third-party launchers / white header / unreadable toast** — `FranklinSystemExtras.TvSettingsActivity` provides a `LEANBACK_LAUNCHER` Settings tile; RRO overlays fix header/toast contrast.
10. **Voice remote mic / Assistant not responding** — `jio_assistant_mic` + `jio_stb_optimize/service.sh` re-apply audio/usage/overlay permissions and Assistant role after boot.
11. **Downloads pause after screensaver** — `service.sh` disables Doze/App Standby, sets `force_bg_check_on_restricted=false`, locks `wifi_sleep_policy=2`, grants `RUN_ANY_IN_BACKGROUND allow` and Doze whitelists to browsers/downloaders.
12. **Bluetooth remote won't pair** — `com.jio.remote.btserver` intercepts `PAIRING_REQUEST`; `service.sh` disables it on every boot (`pm enable com.jio.remote.btserver` to re-enable).
13. **Volume +/- works but no on-screen volume bar** — `service.sh` sets `hdmi_control_volume_control_enabled 0` so AudioService keeps `FLAG_SHOW_UI`.
14. **STB unreachable after idle / Ethernet shows "Not connected" in Android** — the box sleeps aggressively. Wake it with the remote (or power-cycle), and keep Wi-Fi on if you rely on ADB over Wi-Fi (`adb connect <stb-ip>:5555`). Android may show `eth0` as disconnected while the Ethernet link is up; recovery/fastbootd configures `eth0` itself (`192.168.10.2/24`), so the Ethernet fastbootd path still works.

---

## Building From Source

Requirements: **JDK 8+**, **Android SDK** (`build-tools` + `platforms/android-30+`).

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build_all.ps1
```

What it does:
1. Builds `FranklinSystemExtras.apk` and the 4 RRO overlay APKs.
2. Copies the APKs into `modules/jio_stb_optimize/system/` (`system_ext/priv-app/FranklinSystemExtras/`, `product/overlay/`).
3. Copies `boot/bootanimation_60fps.zip` to `modules/jio_stb_optimize/system/media/bootanimation.zip`.

Optional release signing variables: `FRANKLIN_KEYSTORE`, `FRANKLIN_KEY_ALIAS`, `FRANKLIN_KEY_PASS`. If unset, the script creates a local gitignored debug keystore at `build/debug.keystore`.

---

## Credits & Upstream Projects

- **Bootloader unlock, MicroACS, root pipeline & base STB modules:** [themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless) (`jio_assistant_mic`, `jio_remote_remapper`, `jio_bt_hires_codecs`)
- **Initial Jio `JMS` TR-069 exploit & root tools:** [JFC-Group / Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)
- **Base LineageOS 18.1 Android TV firmware (`JMSC200A`):** [usefulnpc / JMSC200A-lineage-os-tv](https://github.com/usefulnpc/JMSC200A-lineage-os-tv)
- **Systemless root & hosts:** [topjohnwu / Magisk](https://github.com/topjohnwu/Magisk)
- **Google Apps (ATV 11):** [LineageOS / MindTheGapps](https://wiki.lineageos.org/gapps/)
- **Franklin OS (`nuvio`) UI inspiration:** [Massacre80 / franklin-os](https://github.com/Massacre80/franklin-os)
- **Base launcher:** [Gathin23 / cleanyourtv](https://github.com/Gathin23/cleanyourtv)
