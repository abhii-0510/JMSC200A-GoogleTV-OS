#!/system/bin/sh
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 1
done

# Ensure SELinux allows wpa_supplicant to reply to magisk-context wpa_cli
magiskpolicy --live "allow hal_wifi_supplicant_default magisk unix_dgram_socket { sendto write }" >/dev/null 2>&1

# Start watchers immediately after boot_completed
if ! pgrep -f "miracast_wfd_helper.sh" >/dev/null 2>&1; then
    nohup /data/adb/modules/jio_stb_optimize/miracast_wfd_helper.sh </dev/null >/dev/null 2>&1 &
fi
if ! pgrep -f "ram_watch.sh" >/dev/null 2>&1; then
    nohup /data/adb/modules/jio_stb_optimize/ram_watch.sh </dev/null >/dev/null 2>&1 &
fi

# Apply persisted firmware resolution choice immediately
if [ -f /data/adb/modules/jio_stb_optimize/resolution.conf ]; then
    read -r _res_size _res_dpi < /data/adb/modules/jio_stb_optimize/resolution.conf
    [ -n "$_res_size" ] && wm size "$_res_size" >/dev/null 2>&1
    [ -n "$_res_dpi" ] && wm density "$_res_dpi" >/dev/null 2>&1
fi

# Disable Doze/App Standby & keep background downloads/Cast receivers active during Screensaver/Idle
dumpsys deviceidle disable >/dev/null 2>&1
settings put global cached_apps_freezer disabled
settings put global app_standby_enabled 0
settings put global wifi_sleep_policy 2
settings put global wifi_suspend_optimizations_enabled 0
device_config put activity_manager max_cached_processes 6
device_config put activity_manager max_empty_time_millis 3600000
device_config put activity_manager force_bg_check_on_restricted false
settings put global window_animation_scale 0.5
settings put global transition_animation_scale 0.5
settings put global animator_duration_scale 0.5
# Keep Private DNS opportunistic: hardcoding an unreachable DoT host (AdGuard) breaks all DNS and Google sign-in on some networks.
settings put global private_dns_mode opportunistic
settings delete global private_dns_specifier >/dev/null 2>&1
settings put global send_action_app_error 0
# HDMI CEC volume control makes AudioService strip FLAG_SHOW_UI on TV playback devices, hiding the on-screen volume bar
settings put global hdmi_control_volume_control_enabled 0
# Jio remote bridge aborts PAIRING_REQUEST broadcasts for non-Jio devices; keep it disabled so BT remotes can pair
pm disable-user --user 0 com.jio.remote.btserver >/dev/null 2>&1

# Register firmware screensaver (FranklinDreamService) and disable stay-awake
settings put secure screensaver_enabled 1
settings put secure screensaver_activate_on_sleep 1
settings put secure screensaver_activate_on_dock 1
settings put secure screensaver_components com.jio.franklin.extras/.FranklinDreamService
settings put secure screensaver_default_component com.jio.franklin.extras/.FranklinDreamService
settings put global stay_on_while_plugged_in 0

for _wl in com.google.android.apps.mediashell lt.tvcast.displayreceiver com.jio.franklin.extras com.android.providers.downloads com.android.vending; do
    dumpsys deviceidle whitelist +"$_wl" >/dev/null 2>&1
done
for _bgpkg in $(pm list packages -3 2>/dev/null | sed 's/^package://') com.android.vending com.android.providers.downloads; do
    [ -z "$_bgpkg" ] && continue
    cmd appops set "$_bgpkg" RUN_IN_BACKGROUND allow >/dev/null 2>&1
    cmd appops set "$_bgpkg" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
    dumpsys deviceidle whitelist +"$_bgpkg" >/dev/null 2>&1
done

# Ensure Google TV Assistant (katniss) & Jio BLE Mic role/permissions stay active
settings put secure assistant com.google.android.katniss/.search.serviceapi.KatnissVoiceInteractionService
settings put secure voice_interaction_service com.google.android.katniss/.search.serviceapi.KatnissVoiceInteractionService
settings put secure voice_recognition_service com.google.android.katniss/com.google.android.apps.tvsearch.voice.recognition.KatnissRecognitionService
settings put secure voice_enabled 1
settings put secure jio_key_block ""
cmd role add-role-holder --user 0 android.app.role.ASSISTANT com.google.android.katniss >/dev/null 2>&1
pm grant com.google.android.katniss android.permission.RECORD_AUDIO >/dev/null 2>&1
pm grant com.google.android.katniss android.permission.GET_ACCOUNTS >/dev/null 2>&1
pm grant com.helper.jioblemic android.permission.RECORD_AUDIO >/dev/null 2>&1
cmd appops set com.google.android.katniss SYSTEM_ALERT_WINDOW allow >/dev/null 2>&1
cmd appops set com.google.android.katniss GET_USAGE_STATS allow >/dev/null 2>&1
cmd appops set com.google.android.katniss RECORD_AUDIO allow >/dev/null 2>&1

# Force HDR->SDR tone mapping on the box. Many budget monitors advertise HDR10 (ST2084) in EDID but cannot
# display PQ, so HDR10 passthrough (hdr_policy 0 or 1) looks washed out. hdr_policy=2 + force_output=1 (BT709)
# makes the VPP convert HDR10/HLG to SDR; hdr_mode=1 forces HDR->SDR. Dolby Vision must be off or it overrides hdr_policy.
_amp=/sys/module/aml_media/parameters
echo N > $_amp/dolby_vision_enable 2>/dev/null
echo 1 > $_amp/hdr_mode 2>/dev/null
echo 1 > $_amp/force_output 2>/dev/null
echo 2 > $_amp/hdr_policy 2>/dev/null

# Low-latency Wi-Fi + UDP buffers + CPU/GPU min floors for buttery 60fps UI & Cast
iw dev wlan0 set power_save off >/dev/null 2>&1
echo 0 > /proc/net/rtl88x2es/wlan0/en_fwps 2>/dev/null
echo 0 > /sys/module/8822es/parameters/rtw_smart_ps 2>/dev/null
echo 1000000 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null
echo 2 > /sys/class/mpgpu/min_freq 2>/dev/null
sysctl -w net.core.rmem_max=4194304 >/dev/null 2>&1
sysctl -w net.core.rmem_default=1048576 >/dev/null 2>&1
sysctl -w net.core.wmem_max=2097152 >/dev/null 2>&1
sysctl -w net.core.netdev_max_backlog=2500 >/dev/null 2>&1

# Stop unused Jio DVB/DTVKit daemon in background last so nothing above is delayed
i=0
while [ $i -lt 5 ]; do
    stop lnt_dtvkit >/dev/null 2>&1
    sleep 2
    i=$((i + 1))
done

# Cast/Miracast low-latency Wi-Fi QoS & multicast tuning (keep tpt_mode=0 when idle so scan_deny stays disabled for P2P discovery)
echo 0 > /proc/net/rtl88x2es/wlan0/tpt_mode 2>/dev/null
echo 0 > /proc/net/rtl88x2es/wlan0/scan_deny 2>/dev/null
echo 1 > /sys/module/8822es/parameters/rtw_qos_opt_enable 2>/dev/null
sysctl -w net.ipv4.igmp_max_memberships=64 >/dev/null 2>&1
sysctl -w net.core.optmem_max=65536 >/dev/null 2>&1
