# JMSC200A Google TV OS (Franklin UI & Magisk Suite)

Complete end-to-end guide, upfront requirements, real-world troubleshooting fixes, systemless **Material 3 Expressive (`Franklin OS / Nuvio`-inspired)** firmware customization, 60 FPS boot animation, Google Cast / Miracast latency & discovery fixes, and Magisk modules for the **Jio Set-Top Box (`JMSC200A` / Amlogic `S905X2` `G12A` / Android 11, 32-bit userspace)**.

---

## Requirements & Prerequisites (Read Before Starting)

### Hardware Needed
- **Jio STB Model `JMSC200A`** (Amlogic S905X2 / G12A, 2 GB RAM, 32-bit userspace).
- **Windows 10/11 PC** with an **Ethernet (LAN) port** (or USB-to-Ethernet adapter) + **Ethernet cable** for initial MicroACS ADB unlock.
- **4-Pin USB-A-to-A Data Cable** for `fastboot` / `fastbootd` OS flashing (**must have all 4 data pins**; charge-only cables will fail).
  - **Alternative if you don't have a USB-A-to-A cable:** You can use a standard 4-pin USB Type-C data cable with a **Portronics Type-C to USB-A converter/OTG adapter** (readily available on **Blinkit** / local electronics stores), plugged into your PC/STB data path.
  - **Use the Blue USB Port:** On `JMSC200A`, the black USB port often fails to enumerate properly for PC flashing — always use the **blue USB port**.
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

1. **Fastboot Not Detecting STB on Windows (`fastboot devices` empty):**
   - Switch from the **black USB port to the blue USB port**, ensure a true **4-pin data cable**, and install/select the **Android Bootloader Interface / Google USB driver** in Windows Device Manager if the STB shows with a yellow warning icon.
   - If USB fastboot still refuses on Windows, unlock ADB via Ethernet MicroACS first, then reboot into userspace `fastbootd` (`adb reboot fastboot`).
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
   - With 2 GB RAM, heavy caching stutters the UI and kills background DNS/adblock tools. `jio_stb_optimize` tunes ZRAM/VM (`vm.swappiness=100`), limits `max_cached_processes=6`, sets `0.5` animation scales, uses opportunistic Private DNS (no hardcoded DoT host that can break DNS/sign-in), and supports Magisk **Systemless Hosts** (AdAway root mode) so RAM cleanup never breaks adblocking.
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
12. **Bluetooth Remote Won't Pair / Not Connecting:**
    - Jio's `com.jio.remote.btserver` (installed/updated via JioStore) intercepts `PAIRING_REQUEST` broadcasts and aborts pairing for non-Jio devices. `jio_stb_optimize/service.sh` re-applies `pm disable-user --user 0 com.jio.remote.btserver` on every boot (re-enable with `pm enable com.jio.remote.btserver`).
13. **Volume +/- Works but On-Screen Volume Bar Doesn't Appear:**
    - With HDMI CEC volume control enabled (default), AudioService strips `FLAG_SHOW_UI` for TV playback devices (`mHdmiPlaybackClient != null && mHdmiCecVolumeControlEnabled`), so SystemUI's `VolumeDialogControllerImpl.shouldShowUI()` returns false and no volume panel is shown. `jio_stb_optimize/service.sh` sets `settings put global hdmi_control_volume_control_enabled 0` to restore the volume bar.

---

## Complete Installation Flow (Bootloader Unlock -> Android TV OS -> Franklin Firmware & Magisk)

### Phase 1: Unlock Bootloader, SELinux Permissive & Root (`OpenJioSTB-Systemless`)
Full credit to **[themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless)** (built on **[Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)** and **[Magisk](https://github.com/topjohnwu/Magisk)**) for the JMSC200A bootloader unlock and systemless rooting toolkit:

1. **Ethernet ADB Unlock (MicroACS):** Connect STB to Windows PC via Ethernet, run `start_toolkit.bat` (`OpenJioSTB-Systemless` WebUI at `http://127.0.0.1:8766`), start MicroACS (`JMS` series), power-cycle STB, and connect ADB over Ethernet (`192.168.10.2:5555`).
2. **Stage 1 — Unlock Bootloader & Permissive:** Sets bootloader lock state (`lock=10100000`), `EnableSelinux=permissive`, and enables USB OTG via `CVE-2024-31317` + `bootenv.jar`.
3. **Stage 2 — Backup Stock Partitions:** Always back up stock `boot<slot>.img`, `bootup.bmp`, and `logo.img` before flashing anything.
4. **Stage 3 — Magisk Root & Clean Boot Logo:** Patches boot image with Magisk (`KEEPVERITY=true`) and flashes a clean watermark-free bootloader splash (`boot/clean_logo.img` included in this repo).
   - The `logo` partition alone is not enough: U-Boot also loads `/mnt/vendor/odm_ext/logo_files/bootup.bmp`. Replace both, or the watermark returns on boot:
     ```bash
     fastboot flash logo boot/clean_logo.img
     adb root
     adb push boot/clean_bootup.bmp /data/local/tmp/bootup.bmp
     adb shell 'mount -o rw,remount /mnt/vendor/odm_ext && cp /data/local/tmp/bootup.bmp /mnt/vendor/odm_ext/logo_files/bootup.bmp && chmod 644 /mnt/vendor/odm_ext/logo_files/bootup.bmp && sync && mount -o ro,remount /mnt/vendor/odm_ext'
     ```

---

### Phase 2: Base Android TV Firmware (`JMSC200A-lineage-os-tv` — LineageOS 18.1 ATV)
Full credit to **[usefulnpc / JMSC200A-lineage-os-tv](https://github.com/usefulnpc/JMSC200A-lineage-os-tv)** for porting **LineageOS 18.1 Android TV (Android 11)** to the Jio `JMSC200A`:

#### What the LineageOS 18.1 ATV Firmware Includes
- **Dynamic Logical Partitions (`partitions/los18_atv/`):** `system_b.img`, `product_b.img`, and `system_ext_b.img` (pure Android TV 11 AOSP/LineageOS without Jio stock bloatware).
- **Verified Boot & Kernel Images (`partitions/` & `data/`):** `vbmeta_b.img`, `vbmeta_system_b.img`, `vendor_boot_b.img`, `boot_stock.img`, and `boot_magisk_patched.img` (keep Magisk root across OS install).
- **Cross-Platform Fastbootd Flashers:** `install_lostv.bat` / `install_lostv.ps1` (Windows) and `install_lostv.sh` (Linux/macOS).
- **Google Apps & Jio BLE Remote Helpers:** `MindTheGapps-ATV-Magisk.zip` (Play Store & GMS), `apks/JioBleMic.apk` (voice/mic service), and `apks/JioKeyMapper.apk` (accessibility remote hotkey mapper).

#### How It Was Installed
1. Connect the **blue USB port** (4-pin data cable) and boot the unlocked `JMSC200A` into `fastboot` / `fastbootd` (with `adb` & `fastboot` Platform Tools installed).
2. Run **`install_lostv.bat`** (which calls `install_lostv.ps1`):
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
- **`clean_logo.img` / `clean_bootup.bmp`**: Clean bootloader splash, watermark removed. Flash `clean_logo.img` to the `logo` partition **and** copy `clean_bootup.bmp` to `/mnt/vendor/odm_ext/logo_files/bootup.bmp` (both are read during boot).
- **`build_60fps_bootanim.py`**: Frame-interpolation and fastoctree quantization generator script.

---

## HDR / Washed-Out Colors & Google Sign-In Fixes (JMSC200A)

### Washed-out colors / HDR stuck on (`hdr_policy=0`)

The stock uboot env passes `hdr_policy=0` (follow sink / always HDR) to the kernel. On an HDR-capable TV this makes HDMI TX send `HDR10-GAMMA_ST2084` even for the SDR home UI, so colors look pale/washed out. `hdr_policy=1` means **follow source / auto**: SDR UI stays SDR and HDR media switches to HDR10.

1. Back up and pull the `env` partition from a rooted STB (`su` may be `/system/bin/phh-su` on this LineageOS build):
   ```bash
   adb shell su -c 'dd if=/dev/block/by-name/env of=/sdcard/env_backup.img bs=64k'
   adb pull /sdcard/env_backup.img env_backup.img
   ```
2. Patch every valid 64 KiB uboot env copy (replaces `hdr_policy=0` with `hdr_policy=1`, recomputes CRC32):
   ```bash
   python3 scripts/patch_uboot_hdr.py env_backup.img env_hdr_auto.img
   ```
3. Push back, verify hash, and reboot:
   ```bash
   adb push env_hdr_auto.img /sdcard/env_hdr_auto.img
   adb shell su -c 'dd if=/sdcard/env_hdr_auto.img of=/dev/block/by-name/env bs=64k conv=fsync; sync'
   adb reboot
   ```
4. Verify after reboot:
   ```bash
   adb shell 'cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status'   # expect: SDR on home UI
   adb shell 'getprop persist.vendor.sys.hdr.state'                 # expect: 2 (MODE_AUTO)
   adb shell 'settings get global nrdp_platform_capabilities'       # expect: "hdrOutputType":"auto"
   ```
   To set the userspace HDR mode manually: `adb shell su -c 'setprop persist.vendor.sys.hdr.state 2'` and set `nrdp_platform_capabilities` JSON to `"hdrOutputType":"auto"` while preserving the other fields. If the TV still looks off, also check its HDMI black-level/range setting (Auto/Limited vs Full). For RGB output use `echo rgb,8bit > /sys/class/amhdmitx/amhdmitx0/attr` (`444,8bit` is YUV 4:4:4, not RGB).

### Washed-out HDR video on monitors that falsely advertise HDR10

Some budget monitors (e.g. Billion 27QHDMIBNN53P) advertise `SMPTE ST 2084: 1` in EDID (`cat /sys/class/amhdmitx/amhdmitx0/hdr_cap`) but cannot display PQ. With `hdr_policy` 0 or 1 the box passes HDR10 through to such a sink, so SDR looks fine but HDR video looks washed out. `jio_stb_optimize/service.sh` now forces HDR→SDR tone mapping on the box at boot (5.4 kernel paths under `/sys/module/aml_media/parameters`):

```bash
adb shell su -c 'cd /sys/module/aml_media/parameters; echo N > dolby_vision_enable; echo 1 > hdr_mode; echo 1 > force_output; echo 2 > hdr_policy'
adb shell 'cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status'   # expect: SDR, even during HDR playback
```

This disables Dolby Vision and HDR10 passthrough. On a real HDR TV, remove that block from `service.sh` (or `echo 1 > hdr_policy; echo 0 > force_output; echo 2 > hdr_mode`) to get HDR10 output again.

### Google sign-in fails ("There was a problem communicating with Google servers")

`jio_stb_optimize` previously forced Private DNS hostname mode to `dns.adguard-dns.com`. When that DoT host is unreachable (common on some ISPs/routers), **all** DNS breaks even though IP connectivity works (`ping 8.8.8.8` succeeds, `ping google.com` says unknown host), and Play Store/GMS sign-in fails.

The module now uses `private_dns_mode=opportunistic` and clears `private_dns_specifier`. To apply it immediately without reflashing:
```bash
adb shell 'settings put global private_dns_mode opportunistic; settings delete global private_dns_specifier'
adb shell 'ping -c2 google.com'   # must resolve now
```
Then reopen Play Store -> Sign in; the Google account email/password page should load. To keep AdGuard DNS, only set `private_dns_mode=hostname` + `private_dns_specifier=dns.adguard-dns.com` on networks where that hostname is reachable; otherwise use opportunistic DNS or Systemless Hosts (AdAway).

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
