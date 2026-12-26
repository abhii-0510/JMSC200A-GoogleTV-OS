#!/system/bin/sh
MODDIR=${0%/*}

echo "=============================================="
echo "  Jio STB Universal Remote Hotkeys WebUI      "
echo "=============================================="
echo ""

# Ensure httpd web server is active on port 8080
if ! pgrep -f "busybox httpd" >/dev/null; then
    echo "[+] Starting Web Server on Port 8080..."
    /data/adb/magisk/busybox httpd -p 8080 -h "$MODDIR/www" -c "$MODDIR/www/httpd.conf" &
    sleep 1
else
    echo "[✓] Web Server is actively running on Port 8080."
fi

# Dismiss screensaver & wake screen
input keyevent KEYCODE_WAKEUP 2>/dev/null
input keyevent KEYCODE_BACK 2>/dev/null

echo "[+] Opening WebUI Dashboard on your TV screen..."
if pm list packages | grep -q "com.jio.web"; then
    am start -p com.jio.web -a android.intent.action.VIEW -d "http://localhost:8080" >/dev/null 2>&1
else
    am start -a android.intent.action.VIEW -d "http://localhost:8080" >/dev/null 2>&1
fi

echo ""
echo "[✓] WebUI is now open on your TV!"
echo "[i] Local URL: http://localhost:8080"
IP=$(ip -4 addr show wlan0 2>/dev/null | grep -o 'inet [0-9.]*' | cut -d' ' -f2)
if [ -z "$IP" ]; then
    IP=$(ip -4 addr show eth0 2>/dev/null | grep -o 'inet [0-9.]*' | cut -d' ' -f2)
fi
if [ -n "$IP" ]; then
    echo "[i] Phone/PC LAN URL: http://$IP:8080"
fi
echo "=============================================="
