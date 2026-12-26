# JMSC200A Google TV OS (Franklin UI & Magisk Suite)

Complete end-to-end guide, upfront requirements, real-world troubleshooting fixes, systemless **Material 3 Expressive (`Franklin OS / Nuvio`-inspired)** firmware customization, 60 FPS boot animation, Google Cast / Miracast latency & discovery fixes, and Magisk modules for the **Jio Set-Top Box (`JMSC200A` / Amlogic `S905X2` `G12A` / Android 11, 32-bit userspace)**.

---

## Requirements & Prerequisites (Read Before Starting)

### Hardware Needed
- **Jio STB Model `JMSC200A`** (Amlogic S905X2 / G12A, 2 GB RAM, 32-bit userspace).
- **PC (Windows 10/11, macOS, or Linux)** with an **Ethernet (LAN) port** (or USB-to-Ethernet adapter) + **Ethernet cable** for MicroACS ADB unlock and, if needed, USB-less `fastbootd` flashing. The bundled `start_toolkit.bat` is Windows-only; on macOS/Linux run the Python toolkit with a manually assigned `192.168.10.1/24` Ethernet address.
- **USB data cable for `fastboot` / `fastbootd` OS flashing (optional — Ethernet fallback included):** use a **4-pin USB-A-to-A data cable** (**must have all 4 data pins**; charge-only cables will fail) from the STB's **black USB port** to a USB-A port on the PC/hub, or a standard 4-pin USB Type-C data cable with a **Portronics Type-C to USB-A converter/OTG adapter**.
  - **Port orientation:** On `JMSC200A`, the **black USB port is the OTG/device port**; the **blue USB port is host-only** and will not enumerate the STB to a PC. Many USB-A→USB-C cables also present the wrong CC/VBUS orientation and never enumerate. If USB fastboot is unavailable, use **fastbootd over Ethernet** through your router LAN or a direct cable — tested and requires no USB data cable. See [USB-Less Flashing: fastbootd over Ethernet](#usb-less-flashing-fastbootd-over-ethernet-tested).
- **USB Keyboard or Mouse** (recommended temporarily during first boot if the BLE remote hasn't paired yet).

### PC Software Needed
- **Python 3.10+** (with *Add Python to PATH* checked) — required for `OpenJioSTB-Systemless`.
- **Android Platform Tools (`adb` & `fastboot`)** + **Google / Amlogic Fastboot USB Drivers** (for Windows Device Manager recognition in fastboot mode).
- *(Optional, for building APKs/overlays from source)*: JDK 8+ and Android SDK (`build-tools` + `platforms/android-30+`).

### Verified DRM / Hardware Support Status
- **Widevine L1:** Intact & active out-of-the-box (`securityLevel=L1`, `systemId=26663`, `Widevine CDM 16.0.1@005`, `maxHdcpLevel=HDCP-2.3`, `widevinekeybox` provisioned in `unifykeys`).

---

## Known Issues Faced & Already Fixed (Save Yourself Hours)

If you follow this setup on a `JMSC200A`, here are the exact issues encountered during testing and how to handle/avoid them:

1. **Fastboot Not Detecting STB (`fastboot devices` empty):**
   - Confirm the cable is in the **black USB port** (OTG/device). The **blue port is host-only** on this hardware and will never enumerate the STB to a PC.
   - Use a true **4-pin USB-A-to-A data cable** into a USB-A port on the PC/hub (or a USB-C OTG adapter). USB-A→USB-C cables may fail to enumerate because of USB-C CC/VBUS orientation. On Windows, also install/select the **Android Bootloader Interface / Google USB driver** if the STB shows with a yellow warning icon.
   - If USB fastboot still refuses (for example, no A-to-A cable), unlock ADB over Ethernet first, then flash over **fastbootd TCP/Ethernet** (router LAN or direct cable, e.g. `tcp:<stb-ip>`) — see [USB-Less Flashing: fastbootd over Ethernet](#usb-less-flashing-fastbootd-over-ethernet-tested).
2. **Stuck on *"Searching for accessories..."* on First Boot After Flashing LineageOS:**
   - Fresh LineageOS wipe clears Bluetooth pairings. Pair the Jio BLE remote (pairing button combo) OR plug a **USB mouse/keyboard** into the STB to skip/finish setup, then install `JioBleMic.apk` + `JioKeyMapper.apk`.
3. **Blurry Display / Wrong Resolution & `wm size` Resetting on Reboot:**
   - Stock resolution/DPI resets or renders blurry text. Fixed in this suite via **Settings -> Display & Sound -> Display Resolution** (`1080p` / `720p` / `540p`) backed by `SysExec` + `ram_watch.sh` (`resolution.conf`) so your choice persists across reboots.
4. **USB Pen Drive Not Detecting (NTFS / exFAT Drives):**
   - LineageOS SELinux denies `vold`, `sgdisk`, `fsck_untrusted`, and `blkid_untrusted` access on block devices/FUSE/exFAT. Fixed cleanly in `jio_stb_optimize/sepolicy.rule`.
5. **Netflix Error `-14` / *"This device is not optimised for Netflix"*:**
   - Custom ROM props break Netflix allowlisting. Fixed in `jio_stb_optimize/post-fs-data.sh` via `resetprop` (`ro.nrdp.modelgroup=JMSC200A`, `ro.nrdp.validation=ninja_8`, stock build fingerprint, `ro.boot.verifiedbootstate=green`, `ro.debuggable=0`).
6. **Magisk *"su binary not from Magisk"* Warning / Boot Hang After Multiple Reboots:**
   - Never mix third-party root binaries with Magisk; keep only official `topjohnwu/Magisk`. Avoid leaving conflicting scripts in `/system/xbin/su`. Keep `jio_bootloop_protector` installed if experimenting with extra modules.
7. **High RAM Usage, UI Stutter & Background AdBlocker Getting Killed:**
   - With 2 GB RAM, heavy caching stutters the UI and kills background DNS/adblock tools. `jio_stb_optimize` tunes ZRAM/VM (`vm.swappiness=100`), limits `max_cached_processes=6`, sets `0.5` animation scales, enables Private DNS (`dns.adguard-dns.com`), and supports Magisk **Systemless Hosts** (AdAway root mode) so RAM cleanup never breaks adblocking.
8. **Google Cast Disappearing / Play Store Breaking Cast (`castauth` error) / Late Discovery / Miracast Lag:**
   - **Play Store Auto-Update Bug:** Play Store updates `MediaShell` to `3.74`, which fails on Android 11 TV (`com.google.android.gms.castauth.service.START` / virtual device check). `jio_google_cast_privapp` pins official Android 11 compatible **`MediaShell v1.68`** and removes broken `/data/app` updates cleanly.
   - **SELinux `wpa_cli` Timeout:** `hal_wifi_supplicant_default` lacked `sendto` permission to `magisk` `unix_dgram_socket`, causing 10s `wpa_cli` timeouts that starved Wi-Fi/P2P discovery. Fixed in `sepolicy.rule` + `magiskpolicy --live`.
   - **Realtek `rtl88x2es` `tpt_mode` Scan Block:** Setting `tpt_mode=1` silently sets `scan_deny=1` in the `rtl88x2es` driver, blocking P2P/Wi-Fi scans when idle! `miracast_wfd_helper.sh` keeps `tpt_mode=0` / `scan_deny=0` + `power_save off` when idle for instant discovery, and enables `tpt_mode=1` + `performance` governor **only during active Miracast (`p2p-p2p0`)**.
9. **No "Settings" App Tile in Third-Party Launchers + White Header / Unreadable Toast Contrast:**
   - `com.android.tv.settings` (`TwoPanelSettingsOverlay`) has no `LEANBACK_LAUNCHER` category, so custom launchers don't show a Settings tile. `FranklinSystemExtras` exposes `.TvSettingsActivity` with `LEANBACK_LAUNCHER`, while `TvSettingsResolutionOverlay` + `FrameworksResFranklinOverlay` fix white preference header blocks (`#00000000`) and toast text contrast (`#F2F5F6FA`).
10. **Voice Remote Mic / Google Assistant Not Responding:**
    - Use **`jio_assistant_mic`** (Katniss + GoogleTTS + `.kl` keylayouts); `jio_stb_optimize/service.sh` automatically re-applies `RECORD_AUDIO`, `GET_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, and Assistant role permissions after boot.
11. **Downloads Pausing After Screensaver Activates:**
    - On LineageOS 18.1, `RUN_ANY_IN_BACKGROUND` defaults to `ignore` (`force_bg_check_on_restricted=true`) and Doze sees `mCharging=false`, causing `ActivityManager` to stop background `DownloadService` (e.g., in `TV Bro`) 60s after the screensaver opens. Fixed in `jio_stb_optimize/service.sh` by disabling Doze/App Standby (`dumpsys deviceidle disable`, `app_standby_enabled=0`), setting `force_bg_check_on_restricted=false`, locking `wifi_sleep_policy=2`, and granting `RUN_ANY_IN_BACKGROUND allow` + Doze whitelist to browsers/downloaders.
12. **STB Unreachable After Idle / Ethernet Shows "Not connected" in Android:**
    - The box sleeps aggressively. Wake it with the remote (or power-cycle), and keep Wi-Fi on if you rely on ADB over Wi-Fi (`adb connect <stb-ip>:5555`). Android may show `eth0` as disconnected while the Ethernet link is up; recovery/fastbootd configures `eth0` itself (`192.168.10.2/24`), so the Ethernet fastbootd path still works.

---

## Complete Installation Flow (Bootloader Unlock -> Android TV OS -> Franklin Firmware & Magisk)

### Phase 1: Unlock Bootloader, SELinux Permissive & Root (`OpenJioSTB-Systemless`)
Full credit to **[themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless)** (built on **[Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)** and **[Magisk](https://github.com/topjohnwu/Magisk)**) for the JMSC200A bootloader unlock and systemless rooting toolkit:

1. **Ethernet ADB Unlock (MicroACS):** Connect STB to the PC via Ethernet, run `start_toolkit.bat` (`OpenJioSTB-Systemless` WebUI at `http://127.0.0.1:8766`), start MicroACS (`JMS` series), power-cycle STB, and connect ADB over Ethernet (`192.168.10.2:5555`). On macOS/Linux, run the Python toolkit directly with `192.168.10.1/24` assigned to the Ethernet adapter (`start_toolkit.bat` is Windows-only).
2. **Stage 1 — Unlock Bootloader & Permissive:** Sets bootloader lock state (`lock=10100000`), `EnableSelinux=permissive`, and enables USB OTG via `CVE-2024-31317` + `bootenv.jar`.
3. **Stage 2 — Backup Stock Partitions:** Always back up stock `boot<slot>.img`, `bootup.bmp`, and `logo.img` before flashing anything.
4. **Stage 3 — Magisk Root & Clean Boot Logo:** Patches boot image with Magisk (`KEEPVERITY=true`) and flashes a clean watermark-free bootloader splash (`boot/clean_logo.img` included in this repo).

---

### Phase 2: Base Android TV Firmware (`JMSC200A-lineage-os-tv` — LineageOS 18.1 ATV)
Full credit to **[usefulnpc / JMSC200A-lineage-os-tv](https://github.com/usefulnpc/JMSC200A-lineage-os-tv)** for porting **LineageOS 18.1 Android TV (Android 11)** to the Jio `JMSC200A`:

#### What the LineageOS 18.1 ATV Firmware Includes
- **Dynamic Logical Partitions (`partitions/los18_atv/`):** `system_b.img`, `product_b.img`, and `system_ext_b.img` (pure Android TV 11 AOSP/LineageOS without Jio stock bloatware).
- **Verified Boot & Kernel Images (`partitions/` & `data/`):** `vbmeta_b.img`, `vbmeta_system_b.img`, `vendor_boot_b.img`, `boot_stock.img`, and `boot_magisk_patched.img` (keep Magisk root across OS install).
- **Cross-Platform Fastbootd Flashers:** `install_lostv.bat` / `install_lostv.ps1` (Windows) and `install_lostv.sh` (Linux/macOS).
- **Google Apps & Jio BLE Remote Helpers:** `MindTheGapps-ATV-Magisk.zip` (Play Store & GMS), `apks/JioBleMic.apk` (voice/mic service), and `apks/JioKeyMapper.apk` (accessibility remote hotkey mapper).

#### How It Was Installed
1. Connect the **black USB port** (OTG/device) with a 4-pin USB-A-to-A data cable to a USB-A host port, and boot the unlocked `JMSC200A` into `fastboot` / `fastbootd` (with `adb` & `fastboot` Platform Tools installed). On the test unit USB enumeration was unavailable, so the flash was completed over **Ethernet fastbootd** — see [USB-Less Flashing](#usb-less-flashing-fastbootd-over-ethernet-tested) below.
2. Run **`install_lostv.bat`** (which calls `install_lostv.ps1`), or the Ethernet installer below:
   - Enters `fastbootd` (`fastboot reboot fastboot`) and cancels pending Virtual A/B snapshots (`snapshot-update cancel`, `delete-logical-partition system_b-cow`).
   - Disables AVB/verity on `vbmeta_b` and `vbmeta_system_b` (`--disable-verity --disable-verification`).
   - Flashes stock `vendor_boot_b` and `boot_b` (or `boot_magisk_patched.img` to keep Magisk root).
   - Resizes and flashes logical partitions `system_b.img`, `product_b.img`, and `system_ext_b.img`.
   - Reboots into recovery to **Wipe data / Factory reset** on first boot from stock JioOS.
3. **Post-Boot Remote & GApps Setup:**
   ```bash
   adb install -r -g apks/JioKeyMapper.apk
   adb install -r -g apks/JioBleMic.apk
   adb shell pm grant com.helper.jiokeys android.permission.READ_LOGS
   adb shell settings put secure enabled_accessibility_services com.helper.jiokeys/com.helper.jiokeys.KeyMapperService
   adb shell settings put secure accessibility_enabled 1
   adb shell settings put secure voice_recognition_service com.helper.jioblemic/.JioRecognitionService
   ```

#### USB-Less Flashing: fastbootd over Ethernet (Tested)

If USB `fastboot` never enumerates (for example, no USB-A-to-A cable), the stock boot image's recovery init can be patched to switch userspace `fastbootd` to TCP and bring up `eth0` with a static IPv4 address. Normal Android boot is unaffected; the hook only runs in recovery/fastbootd.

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

5. After first boot, turn on ADB again (Settings -> Device Preferences -> About -> tap Build 7 times, then Developer options -> Network/USB debugging). Magisk root is not present if you flashed the stock+TCP boot; patch `data/boot_magisk_patched.img` with the same script and flash it (or re-patch with Magisk) before installing the modules below.

---

### Phase 3: Installed Magisk Modules (Full Stack)

All custom modules below are active on the STB. Ready-to-flash ZIPs for our custom/modified modules are hosted under **[GitHub Releases (v1.0)](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases)**:

| Module | ID | Author / Source | What It Does | Download / Install |
| :--- | :--- | :--- | :--- | :--- |
| **Jio STB Optimizer + Franklin Extras** | `jio_stb_optimize` | This Repo (`local`) | Systemless **FranklinSystemExtras** M3E app, 4 RRO overlays, **60 FPS Google TV boot animation**, live Display Resolution IPC (`ram_watch.sh`), ZRAM/VM tuning, Netflix JMSC200A props spoof (`post-fs-data.sh`), USB NTFS/exFAT SELinux rules, and **Google Cast / Miracast low-latency + instant discovery fix** (`miracast_wfd_helper.sh` + `sepolicy.rule`). | [Release v1.0](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0) |
| **Google Cast Priv-App (Official 1.68)** | `jio_google_cast_privapp` | This Repo (`local`) | Mounts Android 11 compatible official `MediaShell v1.68` (`410410110`) as `/product/priv-app/MediaShell` and keeps `CastReceiverService` running cleanly without force-stopping healthy sessions. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0) |
| **Google Assistant & Remote Mic** | `jio_assistant_mic` | `themayankraut` | Systemless Google TV Assistant (`Katniss`), `GoogleTTS`, headless `AtvRemoteService`, and 10 Jio STB remote mic `.kl` keylayout profiles. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0) |
| **Universal Remote Remapper** | `jio_remote_remapper` | `themayankraut` | Real-time remote button remapper (`hotkeys_daemon.sh`) with Triple-Tap-to-Map and BusyBox WebUI (`http://<STB_IP>:8080`). | [Release v1.0](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0) |
| **Hi-Res Bluetooth Audio Codecs** | `jio_bt_hires_codecs` | `themayankraut` | Disables hardware A2DP offload to unlock Sony LDAC (990/660/330 kbps), aptX, aptX-HD, and AAC over Bluetooth A2DP. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-GoogleTV-OS/releases/tag/v1.0) |
| **MindTheGapps Android 11 ATV** | `mindthegapps-atv11` | `MindTheGapps` / `usefulnpc` / `themayankraut` | Systemless Android 11 TV Google Play Store (`Tubesky`), GMS Core, and GSF (`SetupWraith` stripped so boot is never hijacked). | `usefulnpc` / `OpenJioSTB` Releases |
| **Systemless Hosts** | `hosts` | `Magisk` (Built-in) | Magisk built-in systemless `/etc/hosts` support used for root-mode adblocking (AdAway). | Magisk App -> Settings -> Enable Systemless Hosts |

---

## Franklin OS Firmware Components in This Repo

### 1. Firmware System App (`src/franklin_extras` -> `FranklinSystemExtras.apk`)
Installed systemlessly as `/system_ext/priv-app/FranklinSystemExtras/FranklinSystemExtras.apk` (`com.jio.franklin.extras`):
- **`TvSettingsActivity`**: Exposes **TV Settings** (`com.android.tv.settings.MainSettings`) as a `LEANBACK_LAUNCHER` app tile for third-party launchers.
- **`QuickSettingsActivity`**: Firmware-level Franklin M3E Quick Settings sheet (Display & Resolution, Wi-Fi, Bluetooth, Accessibility, Volume slider, Launcher settings, TV Settings, Optimize RAM, System sounds, Screensaver, Lullaby timer, Sleep, Restart).
- **`DisplayResolutionActivity`**: Live `1080p` / `720p` / `540p` display resolution + DPI switcher wired via `SysExec` IPC to root daemon `ram_watch.sh` (`resolution.conf`) so resolution persists cleanly across reboots and resets.
- **`FranklinDreamService`**: Full-screen Ambient screensaver (`DreamService`) with edge-to-edge artwork (`CENTER_CROP` + subtle Ken Burns pan/zoom), Material 3 Expressive **`ScallopedClockView`**, date pill, and quote bar.
- **`RecentsActivity`**: Hardware-friendly TV Recent Apps switcher with 1-click app kill.

### 2. Framework & SystemUI RRO Overlays (`src/overlays`)
Four static RRO overlays under `/product/overlay/`:
- **`FrameworksResFranklinOverlay`**: Dark/light M3E surface palette and crisp `#F2F5F6FA` light `toast_frame.xml` pill so dark framework toast text reads clearly.
- **`SystemUIFranklinOverlay`**: Rounded `#FFF5F6FA` tooltips, volume panel (`volume_tool_tip_rounded_bg.xml`), and accent tint selector (`#34D399`).
- **`TvSettingsResolutionOverlay`**: Integrates **Display Resolution (`com.jio.franklin.extras.DisplayResolutionActivity`)** directly inside Android TV Settings -> Display & Sound, removes the white preference header block (`tp_preference_brand_color` = `#00000000`), and applies crisp unfocused/focused row contrast (`preference_item_background.xml`).
- **`SettingsProviderFranklinOverlay`**: Firmware default overrides (`screensaver`, animation scales, stay-awake defaults).

### 3. Boot Experience (`boot/`)
- **`bootanimation_60fps.zip`**: `720x414 @ 60fps` interpolated Lottie-style Google TV boot animation (`part0`: 120 frames, `part1`: 129 frames, `part2`: 27 frames).
- **`clean_logo.img` / `clean_bootup.bmp`**: Clean bootloader splash (`logo` partition, watermark removed).
- **`build_60fps_bootanim.py`**: Frame-interpolation and fastoctree quantization generator script.

---

## Building From Source (Windows / PowerShell)

Requirements: JDK 8+, Android SDK (`build-tools` + `platforms/android-30+`).

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build_all.ps1
```

Optional release signing environment variables:
- `FRANKLIN_KEYSTORE`
- `FRANKLIN_KEY_ALIAS`
- `FRANKLIN_KEY_PASS`

If unset, `build_all.ps1` generates a local gitignored debug keystore in `build\debug.keystore`.

---

## Credits & Upstream Projects
- **Bootloader Unlock, MicroACS, Root Pipeline & Base STB Modules:** **[themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless)** (`jio_assistant_mic`, `jio_remote_remapper`, `jio_bt_hires_codecs`)
- **Initial Jio `JMS` TR-069 Exploit & Root Tools:** **[JFC-Group / Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)**
- **Base LineageOS 18.1 Android TV Firmware (`JMSC200A`):** **[usefulnpc / JMSC200A-lineage-os-tv](https://github.com/usefulnpc/JMSC200A-lineage-os-tv)**
- **Systemless Root & Hosts:** **[topjohnwu / Magisk](https://github.com/topjohnwu/Magisk)**
- **Google Apps (ATV 11):** **[LineageOS / MindTheGapps](https://wiki.lineageos.org/gapps/)**
- **Franklin OS (`nuvio`) UI Inspiration:** **[Massacre80 / franklin-os](https://github.com/Massacre80/franklin-os)**
- **Base Launcher:** **[Gathin23 / cleanyourtv](https://github.com/Gathin23/cleanyourtv)**
