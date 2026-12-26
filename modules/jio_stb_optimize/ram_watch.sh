#!/system/bin/sh
export PATH=/system/bin:/system/xbin:/product/bin:/apex/com.android.runtime/bin
REQ="/data/user/0/com.gathin.tvhome/cache/clear_ram.req"
EXTRAREQ="/data/user/0/com.jio.franklin.extras/cache/cmd.req"
CLEANER="/data/adb/modules/jio_stb_optimize/clear_ram_now.sh"
RES_CONF="/data/adb/modules/jio_stb_optimize/resolution.conf"

while true; do
    if [ -f "$REQ" ]; then
        rm -f "$REQ"
        [ -x "$CLEANER" ] && "$CLEANER" quiet
    fi

    if [ -f "$EXTRAREQ" ]; then
        line=$(head -n1 "$EXTRAREQ" 2>/dev/null | tr -d '\r')
        rm -f "$EXTRAREQ"
        IFS='|' read -r _cmd _sz _dp <<CMD_EOF
$line
CMD_EOF
        case "$_cmd" in
            res)
                if [ "$_sz" = "reset" ]; then
                    rm -f "$RES_CONF"
                    /system/bin/wm size reset >/dev/null 2>&1
                    /system/bin/wm density reset >/dev/null 2>&1
                else
                    [ -n "$_sz" ] && [ -n "$_dp" ] && echo "$_sz $_dp" > "$RES_CONF"
                    [ -n "$_sz" ] && /system/bin/wm size "$_sz" >/dev/null 2>&1
                    [ -n "$_dp" ] && /system/bin/wm density "$_dp" >/dev/null 2>&1
                fi
                ;;
            ram_clear)
                [ -x "$CLEANER" ] && "$CLEANER" quiet
                ;;
            dream)
                /system/bin/am start -a android.intent.action.MAIN -n com.android.systemui/.Somnambulator >/dev/null 2>&1
                ;;
            sleep)
                /system/bin/input keyevent 223 >/dev/null 2>&1
                ;;
            reboot)
                /system/bin/svc power reboot >/dev/null 2>&1
                ;;
        esac
    fi

    sleep 0.15
done
