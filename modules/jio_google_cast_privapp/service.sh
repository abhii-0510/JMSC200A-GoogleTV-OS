#!/system/bin/sh
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 1
done
i=0
while [ $i -lt 25 ]; do
    if ip -4 addr show dev wlan0 2>/dev/null | grep -q "inet " || ip -4 addr show dev eth0 2>/dev/null | grep -q "inet "; then
        break
    fi
    sleep 1
    i=$((i + 1))
done
if pm path com.google.android.apps.mediashell 2>/dev/null | grep -q "/data/app/"; then
    pm uninstall com.google.android.apps.mediashell >/dev/null 2>&1
    am force-stop com.google.android.apps.mediashell >/dev/null 2>&1
fi
am startservice com.google.android.apps.mediashell/.CastReceiverService >/dev/null 2>&1
