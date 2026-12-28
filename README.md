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
│   └── build_60fps_bootanim.py    # Generator for bootanimation_60fps.zip
├── modules/
│   ├── jio_stb_optimize/          # FranklinSystemExtras, RROs, 60fps bootanim, tuning, Cast/Miracast
│   ├── jio_google_cast_privapp/   # Pins official Android 11 MediaShell v1.68
│   ├── jio_assistant_mic/         # Google TV Assistant, GoogleTTS, remote mic keylayouts
│   ├── jio_remote_remapper/       # Button remapper + BusyBox WebUI (:8080)
│   └── jio_bt_hires_codecs/       # LDAC / aptX / aptX-HD / AAC over A2DP
├── scripts/
│   ├── build_all.ps1              # Builds FranklinSystemExtras + 4 RRO overlays, stages module files
│   └── patch_uboot_hdr.py         # Patches uboot env hdr_policy=0 -> hdr_policy=1 (CRC32)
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
- **Windows 10/11 PC** with an **Ethernet port** (or USB-to-Ethernet adapter) + Ethernet cable for the initial MicroACS ADB unlock.
- **4-pin USB-A-to-A data cable** for `fastboot`/`fastbootd` flashing (charge-only cables fail).
  - No USB-A-to-A cable? A 4-pin USB Type-C data cable + USB-A OTG adapter works.
  - **Use the blue USB port** — the black port often fails to enumerate for PC flashing.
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
2. Flash LineageOS 18.1 Android TV base with [Phase 2](#phase-2-base-android-tv-firmware-lineageos-181-atv).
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

1. **Ethernet ADB unlock (MicroACS):** Connect STB to PC via Ethernet, run `start_toolkit.bat` (WebUI `http://127.0.0.1:8766`), start MicroACS (`JMS` series), power-cycle the STB, and connect ADB at `192.168.10.2:5555`.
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
1. Connect the **blue USB port** with a 4-pin data cable and boot the unlocked STB into `fastboot`/`fastbootd`.
2. Run `install_lostv.bat` (or `install_lostv.sh`):
   - enters `fastbootd` and cancels pending Virtual A/B snapshots;
   - disables AVB/verity on `vbmeta_b` and `vbmeta_system_b`;
   - flashes `vendor_boot_b` and `boot_b` (or `boot_magisk_patched.img` to keep root);
   - resizes and flashes `system_b.img`, `product_b.img`, `system_ext_b.img`;
   - reboots to recovery for **Wipe data / Factory reset** on first boot from stock JioOS.
3. Post-boot remote/GApps setup:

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

1. **Fastboot doesn't see the STB on Windows** — use the blue USB port, a 4-pin data cable, and the Android Bootloader Interface/Google USB driver. Otherwise unlock via Ethernet MicroACS and use `adb reboot fastboot` (fastbootd).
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
