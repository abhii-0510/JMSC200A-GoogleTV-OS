#!/system/bin/sh
CONF="/data/adb/hotkeys.conf"
LOG="/data/local/tmp/hotkeys_daemon.log"
STATE="/data/local/tmp"
TAGGER_LOCK="$STATE/tagger.active"
TAGGER_SESSION="$STATE/tagger_session"
KEY0_HOLD="$STATE/hk_key0.hold"

mkdir -p "$STATE" 2>/dev/null
rm -rf "$STATE"/hk_* "$STATE"/tagger* 2>/dev/null

log() { echo "[$(date)] $*" >> "$LOG"; }
log "Starting systemless hotkeys_daemon (triple-tap + hold-0 ram cleaner)"

now_cs() {
    _up=$(cat /proc/uptime 2>/dev/null)
    _sec=${_up%%.*}
    _frac=${_up#*.}
    _frac=$(echo "$_frac" | cut -c1-2)
    [ -z "$_sec" ] && _sec=0
    [ -z "$_frac" ] && _frac=0
    echo $((_sec * 100 + _frac))
}

get_pkg() {
    _gp_key="$1"
    _gp_def="$2"
    if [ -f "$CONF" ]; then
        _gp_v=$(grep "^${_gp_key}=" "$CONF" 2>/dev/null | head -n1 | cut -d= -f2 | tr -d '\r\n')
        if [ -n "$_gp_v" ]; then
            echo "$_gp_v"
            return 0
        fi
    fi
    echo "$_gp_def"
}

cancel_tagger() {
    if [ -e "$TAGGER_LOCK" ] || [ -f "$TAGGER_SESSION" ]; then
        echo "cancelled" > "$TAGGER_SESSION"
        rm -rf "$TAGGER_LOCK" 2>/dev/null
    fi
}

focus_pkg() {
    _fp_line=$(dumpsys window 2>/dev/null | grep -m1 'mCurrentFocus')
    _fp_p=${_fp_line%/*}
    echo "${_fp_p##* }"
}

clear_bg_tasks() {
    log "KEY_0 long-press: clearing background tasks"
    if [ -x /data/adb/modules/jio_stb_optimize/clear_ram_now.sh ]; then
        /data/adb/modules/jio_stb_optimize/clear_ram_now.sh notify
    fi
}

launch_app() {
    target="$1"
    [ -z "$target" ] && return 1
    case "$target" in
        */*)
            am start -a android.intent.action.MAIN -n "$target" --user 0 >/dev/null 2>&1
            return $?
            ;;
    esac
    if [ "$target" = "com.google.android.youtube.tv" ] || [ "$target" = "com.jio.yt" ] || [ "$target" = "com.teamsmart.videomanager.tv" ]; then
        if pm list packages 2>/dev/null | grep -q "io.gh.reisxd.tizentube.cobalt"; then
            target="io.gh.reisxd.tizentube.cobalt"
        elif pm list packages 2>/dev/null | grep -q "com.google.android.youtube.tv"; then
            target="com.google.android.youtube.tv"
        elif pm list packages 2>/dev/null | grep -q "com.teamsmart.videomanager.tv"; then
            target="com.teamsmart.videomanager.tv"
        fi
    fi
    if monkey -p "$target" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; then
        return 0
    fi
    monkey -p "$target" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
}

handle_hotkey() {
    _hk_key="$1"
    _hk_def="$2"
    _hk_pkg=$(get_pkg "$_hk_key" "$_hk_def")
    launch_app "$_hk_pkg"
}

while true; do
    getevent -l 2>/dev/null | while read -r dev type code val; do
        [ "$type" = "EV_KEY" ] || continue

        if [ "$code" = "KEY_0" ] || [ "$code" = "KEY_NUMERIC_0" ]; then
            if [ "$val" = "DOWN" ]; then
                _k0_id="$$-$(now_cs)"
                echo "$_k0_id" > "$KEY0_HOLD"
                (
                    sleep 0.9
                    if [ -f "$KEY0_HOLD" ] && [ "$(cat "$KEY0_HOLD" 2>/dev/null)" = "$_k0_id" ]; then
                        rm -f "$KEY0_HOLD"
                        clear_bg_tasks
                    fi
                ) &
            elif [ "$val" = "UP" ]; then
                rm -f "$KEY0_HOLD"
            fi
            continue
        fi

        [ "$val" = "DOWN" ] || continue
        log "event: $dev $code $val"

        case "$code" in
            KEY_SEARCH|KEY_VOICECOMMAND)
                cancel_tagger
                am start -n com.google.android.katniss/com.google.android.apps.tvsearch.app.launch.trampoline.SearchActivityTrampoline -a android.intent.action.ASSIST >/dev/null 2>&1
                ;;
            KEY_HOMEPAGE|KEY_HOME)
                cancel_tagger
                am start -a android.intent.action.MAIN -c android.intent.category.HOME --user 0 >/dev/null 2>&1
                ;;
            KEY_F17)
                handle_hotkey "KEY_F17" "io.gh.reisxd.tizentube.cobalt"
                ;;
            KEY_F16|KEY_F18|KEY_F4)
                handle_hotkey "$code" "com.amazon.amazonvideo.livingroom"
                ;;
            KEY_F15|KEY_F7)
                handle_hotkey "$code" "com.netflix.ninja"
                ;;
            KEY_F14)
                handle_hotkey "KEY_F14" "in.startv.hotstar"
                ;;
            KEY_F5)
                handle_hotkey "KEY_F5" "com.android.vending"
                ;;
            KEY_EPG|KEY_F13|KEY_F6|KEY_TV)
                handle_hotkey "$code" "com.jio.media.jiotvplus"
                ;;
            KEY_MENU)
                cancel_tagger
                am start -a com.jio.franklin.action.OPEN_QUICK_SETTINGS --user 0 >/dev/null 2>&1
                ;;
            *)
                if [ -f "$CONF" ] && grep -q "^${code}=" "$CONF" 2>/dev/null; then
                    handle_hotkey "$code" ""
                fi
                ;;
        esac
    done
    log "getevent exited; restarting in 2s"
    sleep 2
done
