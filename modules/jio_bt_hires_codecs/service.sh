#!/system/bin/sh
# Wait for Android TV boot completion
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 1
done

# Lock software A2DP offload bypass live
setprop persist.bluetooth.a2dp_offload.disabled true
setprop persist.vendor.bt.a2dp.ldac true
setprop persist.vendor.bt.a2dp.aac true
setprop persist.vendor.bt.a2dp.aptx true
setprop persist.vendor.bt.a2dp.aptxhd true
setprop persist.bluetooth.ldac_abr true
