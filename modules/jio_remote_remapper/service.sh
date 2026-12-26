#!/system/bin/sh
MODDIR=${0%/*}
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 1
done

# 1. Start dynamic remote hotkeys kernel listener with persistent watchdog
(
    while true; do
        if ! pgrep -f "hotkeys_daemon.sh" >/dev/null; then
            nohup "$MODDIR/hotkeys_daemon.sh" >/dev/null 2>&1 &
        fi
        if ! pgrep -f "httpd -p 8080" >/dev/null; then
            if [ -f /data/adb/magisk/busybox ]; then
                nohup /data/adb/magisk/busybox httpd -p 8080 -h "$MODDIR/www" -c "$MODDIR/www/httpd.conf" >/dev/null 2>&1 &
            fi
        fi
        sleep 5
    done
) &
