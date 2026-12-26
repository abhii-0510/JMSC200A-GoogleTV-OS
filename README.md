# JMSC200A Franklin Firmware & Magisk Suite

Systemless firmware customization, Material 3 Expressive (**Franklin OS / Nuvio**-inspired) UI integration, 60 FPS boot animation, Google Cast / Miracast latency & discovery fixes, and Magisk modules for the **Jio Set-Top Box (`JMSC200A` / Amlogic `G12A` / Android 11)**.

> **Companion Launcher:** Designed to pair with [CleanYourTV-Franklin](https://github.com/abhii-0510/CleanYourTV-Franklin), while moving core system features (Quick Settings, Recents, Display Resolution selector, Screensaver, and M3E theme tokens) out of the launcher and into the firmware layer.

---

## What's Inside

### 1. Firmware System App (`src/franklin_extras` -> `FranklinSystemExtras.apk`)
Installed systemlessly as `/system_ext/priv-app/FranklinSystemExtras/FranklinSystemExtras.apk` (`com.jio.franklin.extras`):
- **`QuickSettingsActivity`**: Firmware-level Franklin M3E Quick Settings sheet (Display & Resolution, Wi-Fi, Bluetooth, Screensaver, Volume, Mic / Assistant, RAM Cleaner, Sleep, Reboot).
- **`DisplayResolutionActivity`**: Live `1080p` / `720p` / `540p` display resolution + DPI switcher wired via `SysExec` IPC to root daemon `ram_watch.sh` (`resolution.conf`) so resolution persists cleanly across reboots and resets.
- **`FranklinDreamService`**: Full-screen Ambient screensaver (`DreamService`) with edge-to-edge Doctor Doom artwork (`CENTER_CROP` + subtle Ken Burns pan/zoom), Material 3 Expressive **`ScallopedClockView`**, date pill, and quote bar.
- **`RecentsActivity`**: Hardware-friendly TV Recent Apps switcher with 1-click app kill.

### 2. Framework & SystemUI RRO Overlays (`src/overlays`)
Four static RRO overlays under `/product/overlay/`:
- **`FrameworksResFranklinOverlay`**: Dark/light M3E surface palette, crisp `#F2F5F6FA` light `toast_frame.xml` pill so dark framework toast text always reads clearly.
- **`SystemUIFranklinOverlay`**: Rounded `#FFF5F6FA` tooltips, volume panel (`volume_tool_tip_rounded_bg.xml`), and accent tint selector (`#34D399`).
- **`TvSettingsResolutionOverlay`**: Integrates **Display Resolution (`com.jio.franklin.extras.DisplayResolutionActivity`)** natively inside Android TV Settings -> Display & Sound, fixes the white preference header block (`tp_preference_brand_color` = `#00000000`), and applies crisp unfocused/focused row contrast (`preference_item_background.xml`).
- **`SettingsProviderFranklinOverlay`**: Firmware default overrides (`screensaver`, animation scales, stay-awake defaults).

### 3. Boot Experience (`boot/`)
- **`bootanimation_60fps.zip`**: `720x414 @ 60fps` interpolated Lottie-style Google TV boot animation (`part0`: 120 frames, `part1`: 129 frames, `part2`: 27 frames).
- **`clean_logo.img` / `clean_bootup.bmp`**: Clean bootloader splash (`logo` partition, watermark removed).
- **`build_60fps_bootanim.py`**: Frame-interpolation and fastoctree quantization generator script.

### 4. Magisk Modules (`modules/` & Release Assets)
Ready-to-flash ZIPs for every module are attached under **[GitHub Releases](https://github.com/abhii-0510/JMSC200A-Franklin-Firmware/releases)**:

| Module | ID | Purpose |
| :--- | :--- | :--- |
| **Jio STB Optimizer + Franklin Extras** | `jio_stb_optimize` | Systemless Franklin extras/overlays/60fps bootanim, ZRAM/VM tuning, Netflix JMSC200A props spoof (`post-fs-data.sh`), root resolution/RAM IPC daemon (`ram_watch.sh`), USB NTFS/exFAT SELinux rules, and **Google Cast / Miracast low-latency & instant discovery fix** (`miracast_wfd_helper.sh` + `sepolicy.rule`). |
| **Google Cast Priv-App (Official 1.68)** | `jio_google_cast_privapp` | Mounts Android 11 compatible official `MediaShell` `v1.68` (`410410110`) as `/product/priv-app/MediaShell` and keeps `CastReceiverService` alive without force-stopping healthy sessions. |
| **Google Assistant & Remote Mic** | `jio_assistant_mic` | Systemless Google TV Assistant (`Katniss`), `GoogleTTS`, `AtvRemoteService`, and Jio STB BLE remote `.kl` keylayouts. |
| **Universal Remote Remapper** | `jio_remote_remapper` | Real-time remote button remapping & WebUI (`localhost:8080`). |
| **Hi-Res Bluetooth Audio Codecs** | `jio_bt_hires_codecs` | Unlocks LDAC (990/660/330 kbps), aptX, aptX-HD, and AAC on A2DP. |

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
- **Franklin OS (`nuvio`)** design inspiration: [Massacre80/franklin-os](https://github.com/Massacre80/franklin-os)
- **CleanYourTV** base launcher: [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv)
- **`jio_remote_remapper` & `jio_bt_hires_codecs`** base modules: `themayankraut` (OpenJioSTB)
