# JMSC200A Franklin Firmware & Magisk Suite

Complete end-to-end guide, systemless **Material 3 Expressive (`Franklin OS / Nuvio`-inspired)** firmware customization, 60 FPS boot animation, Google Cast / Miracast latency & discovery fixes, and Magisk modules for the **Jio Set-Top Box (`JMSC200A` / Amlogic `G12A` / Android 11)**.

> **Companion Launcher:** Pairs with [CleanYourTV-Franklin](https://github.com/abhii-0510/CleanYourTV-Franklin), moving core system features (Quick Settings, Recents, Display Resolution switcher, Screensaver, and M3E theme tokens) out of the launcher and directly into the firmware layer.

---

## Complete Installation Flow (Bootloader Unlock -> Android TV OS -> Franklin Firmware & Magisk)

### Phase 1: Unlock Bootloader, SELinux Permissive & Root (`OpenJioSTB-Systemless`)
Full credit to **[themayankraut / OpenJioSTB-Systemless](https://github.com/themayankraut/OpenJioSTB-Systemless)** (built on **[Housekeeping-PoC](https://github.com/JFC-Group/Housekeeping-PoC)** and **[Magisk](https://github.com/topjohnwu/Magisk)**) for the JMSC200A bootloader unlock and systemless rooting toolkit:

1. **Ethernet ADB Unlock (MicroACS):** Connect STB to Windows PC via Ethernet, run `start_toolkit.bat` (`OpenJioSTB-Systemless` WebUI at `http://127.0.0.1:8766`), start MicroACS (`JMS` series), power-cycle STB, and connect ADB over Ethernet (`192.168.10.2:5555`).
2. **Stage 1 — Unlock Bootloader & Permissive:** Sets bootloader lock state (`lock=10100000`), `EnableSelinux=permissive`, and enables USB OTG via `CVE-2024-31317` + `bootenv.jar`.
3. **Stage 2 — Backup Stock Partitions:** Backs up stock `boot<slot>.img`, `bootup.bmp`, and `logo.img` before flashing anything.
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
1. Boot the unlocked `JMSC200A` into `fastboot` / `fastbootd` (with `adb` & `fastboot` Platform Tools installed).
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

All custom modules below are active on the STB. Flashable ZIPs for our custom/modified modules are hosted under **[GitHub Releases (v1.0)](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases)**:

| Module | ID | Author / Source | What It Does | Download / Install |
| :--- | :--- | :--- | :--- | :--- |
| **Jio STB Optimizer + Franklin Extras** | `jio_stb_optimize` | This Repo (`local`) | Systemless **FranklinSystemExtras** M3E app, 4 RRO overlays, **60 FPS Google TV boot animation**, live Display Resolution IPC (`ram_watch.sh`), ZRAM/VM tuning, Netflix JMSC200A props spoof (`post-fs-data.sh`), USB NTFS/exFAT SELinux rules, and **Google Cast / Miracast low-latency + instant discovery fix** (`miracast_wfd_helper.sh` + `sepolicy.rule`). | [Release v1.0](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases/tag/v1.0) |
| **Google Cast Priv-App (Official 1.68)** | `jio_google_cast_privapp` | This Repo (`local`) | Mounts Android 11 compatible official `MediaShell v1.68` (`410410110`) as `/product/priv-app/MediaShell` and keeps `CastReceiverService` running cleanly without force-stopping healthy sessions. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases/tag/v1.0) |
| **Google Assistant & Remote Mic** | `jio_assistant_mic` | `themayankraut` | Systemless Google TV Assistant (`Katniss`), `GoogleTTS`, headless `AtvRemoteService`, and 10 Jio STB remote mic `.kl` keylayout profiles. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases/tag/v1.0) |
| **Universal Remote Remapper** | `jio_remote_remapper` | `themayankraut` | Real-time remote button remapper (`hotkeys_daemon.sh`) with Triple-Tap-to-Map and BusyBox WebUI (`http://<STB_IP>:8080`). | [Release v1.0](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases/tag/v1.0) |
| **Hi-Res Bluetooth Audio Codecs** | `jio_bt_hires_codecs` | `themayankraut` | Disables hardware A2DP offload to unlock Sony LDAC (990/660/330 kbps), aptX, aptX-HD, and AAC over Bluetooth A2DP. | [Release v1.0](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases/tag/v1.0) |
| **MindTheGapps Android 11 ATV** | `mindthegapps-atv11` | `MindTheGapps` / `usefulnpc` / `themayankraut` | Systemless Android 11 TV Google Play Store (`Tubesky`), GMS Core, and GSF (`SetupWraith` stripped so boot is never hijacked). | `usefulnpc` / `OpenJioSTB` Releases |
| **Systemless Hosts** | `hosts` | `Magisk` (Built-in) | Magisk built-in systemless `/etc/hosts` support used for root-mode adblocking (AdAway). | Magisk App -> Settings -> Enable Systemless Hosts |

---

## Franklin OS Firmware Components in This Repo

### 1. Firmware System App (`src/franklin_extras` -> `FranklinSystemExtras.apk`)
Installed systemlessly as `/system_ext/priv-app/FranklinSystemExtras/FranklinSystemExtras.apk` (`com.jio.franklin.extras`):
- **`QuickSettingsActivity`**: Firmware-level Franklin M3E Quick Settings sheet (Display & Resolution, Wi-Fi, Bluetooth, Screensaver, Volume, Mic / Assistant, RAM Cleaner, Sleep, Reboot).
- **`DisplayResolutionActivity`**: Live `1080p` / `720p` / `540p` display resolution + DPI switcher wired via `SysExec` IPC to root daemon `ram_watch.sh` (`resolution.conf`) so resolution persists cleanly across reboots and resets.
- **`FranklinDreamService`**: Full-screen Ambient screensaver (`DreamService`) with edge-to-edge Doctor Doom artwork (`CENTER_CROP` + subtle Ken Burns pan/zoom), Material 3 Expressive **`ScallopedClockView`**, date pill, and quote bar.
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

## Cast & Miracast Discovery / Lag Fixes (`jio_stb_optimize`)

1. **SELinux `wpa_cli` Fix**: Allows `hal_wifi_supplicant_default` to reply to `magisk`-context `unix_dgram_socket` (`sendto`, `write`) via both `sepolicy.rule` and `magiskpolicy --live`, preventing 10s `wpa_cli` timeouts that starved `wpa_supplicant`.
2. **Realtek `rtl88x2es` Low-Latency Tuning**: Periodically enforces `wlan0 power_save off`, `en_fwps=0`, `rtw_qos_opt_enable=1`, `net.ipv4.igmp_max_memberships=64`, and disables `cached_apps_freezer` + whitelists Cast/Miracast from Doze for instant mDNS/P2P discovery.
3. **Active Miracast Cast Boost**: Detects `p2p-p2p0` group formation, enables `tpt_mode=1` (`scan_deny=1`) and `scaling_governor=performance` during active streaming (cleanly reverting to `tpt_mode=0`, `scan_deny=0`, and `schedutil` when idle or at daemon startup so Wi-Fi/P2P discovery scans never stay blocked).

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
