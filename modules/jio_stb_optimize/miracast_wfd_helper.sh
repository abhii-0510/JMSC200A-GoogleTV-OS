#!/system/bin/sh
SOCK_DIR="/data/vendor/wifi/wpa/sockets"
P2P_SOCK="$SOCK_DIR/p2p0"
WCLI="/vendor/bin/wpa_cli"
BOOST_ACTIVE=0
TICK=0

# Ensure clean non-boost defaults at daemon start (note: tpt_mode=1 enables scan_deny in rtl88x2es, so keep tpt_mode=0 when idle)
echo 0 > /proc/net/rtl88x2es/wlan0/tpt_mode 2>/dev/null
echo 0 > /proc/net/rtl88x2es/wlan0/scan_deny 2>/dev/null
echo 0 > /proc/net/rtl88x2es/wlan0/en_fwps 2>/dev/null
echo schedutil > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null

while true; do
    # Periodically re-enforce wlan0 zero power_save so mDNS/Cast discovery stays instant without blocking P2P scans
    TICK=$((TICK + 1))
    if [ $((TICK % 5)) -eq 1 ]; then
        iw dev wlan0 set power_save off >/dev/null 2>&1
        echo 0 > /proc/net/rtl88x2es/wlan0/en_fwps 2>/dev/null
    fi

    # Active Miracast session: enable Cast Boost (tpt_mode + scan_deny + performance governor) and do NOT touch wpa_cli
    if ip link show 2>/dev/null | grep -q 'p2p-p2p0'; then
        if [ "$BOOST_ACTIVE" -eq 0 ]; then
            BOOST_ACTIVE=1
            echo 1 > /proc/net/rtl88x2es/wlan0/tpt_mode 2>/dev/null
            echo 1 > /proc/net/rtl88x2es/wlan0/scan_deny 2>/dev/null
            echo performance > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
            iw dev wlan0 set power_save off >/dev/null 2>&1
        fi
        sleep 2
        continue
    elif [ "$BOOST_ACTIVE" -eq 1 ]; then
        BOOST_ACTIVE=0
        echo 0 > /proc/net/rtl88x2es/wlan0/tpt_mode 2>/dev/null
        echo 0 > /proc/net/rtl88x2es/wlan0/scan_deny 2>/dev/null
        echo schedutil > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
    fi

    if [ ! -S "$P2P_SOCK" ]; then
        sleep 1.5
        continue
    fi

    cur_wfd=$("$WCLI" -p "$SOCK_DIR" -i p2p0 wfd_subelem_get 0 2>/dev/null | tr -d '\r\n ')
    if [ "$cur_wfd" != "000600111c440032" ]; then
        "$WCLI" -p "$SOCK_DIR" -i p2p0 set device_name AndroidTV_Miracast >/dev/null 2>&1
        "$WCLI" -p "$SOCK_DIR" -i p2p0 set device_type 7-0050F204-1 >/dev/null 2>&1
        "$WCLI" -p "$SOCK_DIR" -i p2p0 set wifi_display 1 >/dev/null 2>&1
        "$WCLI" -p "$SOCK_DIR" -i p2p0 wfd_subelem_set 0 000600111c440032 >/dev/null 2>&1
        "$WCLI" -p "$SOCK_DIR" -i p2p0 p2p_set ps 0 >/dev/null 2>&1
        "$WCLI" -p "$SOCK_DIR" -i p2p0 p2p_ext_listen 500 500 >/dev/null 2>&1
        iw dev p2p0 set power_save off >/dev/null 2>&1
        iw dev wlan0 set power_save off >/dev/null 2>&1
    fi

    # Auto-accept Android P2P invitation dialog when WirelessDisplayReceiver is in front
    win=$(dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp')
    case "$win" in
        *lt.tvcast.displayreceiver*)
            cur_focus=$(printf '%s\n' "$win" | grep 'mCurrentFocus')
            case "$cur_focus" in
                *lt.tvcast.displayreceiver*) ;;
                *)
                    uiautomator dump /data/local/tmp/p2p_ui.xml >/dev/null 2>&1
                    if [ -f /data/local/tmp/p2p_ui.xml ]; then
                        coords=$(grep -o '<node [^>]*text="Accept"[^>]*>' /data/local/tmp/p2p_ui.xml | head -n1 | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
                        rm -f /data/local/tmp/p2p_ui.xml
                        if [ -n "$coords" ]; then
                            set -- $coords
                            cx=$(( ($1 + $3) / 2 ))
                            cy=$(( ($2 + $4) / 2 ))
                            input tap "$cx" "$cy" >/dev/null 2>&1
                        fi
                    fi
                    ;;
            esac
            ;;
    esac

    sleep 2
done
