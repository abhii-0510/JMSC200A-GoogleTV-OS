#!/system/bin/sh
# Spoof official Jio JMSC200A release props for Netflix & app compatibility
resetprop ro.nrdp.modelgroup JMSC200A
resetprop ro.nrdp.validation ninja_8
resetprop ro.product.model JMSC200A
resetprop ro.product.manufacturer SDMC
resetprop ro.product.brand Jio
resetprop ro.product.device JioSTB
resetprop ro.product.name SDMC
resetprop ro.product.system.model JMSC200A
resetprop ro.product.system.manufacturer SDMC
resetprop ro.product.system.brand Jio
resetprop ro.product.system.device JioSTB
resetprop ro.product.system.name SDMC
resetprop ro.product.product.model JMSC200A
resetprop ro.product.product.manufacturer SDMC
resetprop ro.product.product.brand Jio
resetprop ro.product.product.device JioSTB
resetprop ro.product.product.name SDMC
resetprop ro.product.system_ext.model JMSC200A
resetprop ro.product.system_ext.manufacturer SDMC
resetprop ro.product.system_ext.brand Jio
resetprop ro.product.system_ext.device JioSTB
resetprop ro.product.system_ext.name SDMC
resetprop ro.build.type user
resetprop ro.build.tags release-keys
resetprop ro.build.flavor ohm-user
resetprop ro.build.display.id "JMSC200A-user 11 25.1.9 8 release-keys"
resetprop ro.system.build.type user
resetprop ro.system.build.tags release-keys
resetprop ro.product.build.type user
resetprop ro.product.build.tags release-keys
resetprop ro.system_ext.build.type user
resetprop ro.system_ext.build.tags release-keys
resetprop ro.build.fingerprint "Droidlogic/ohm/ohm:11/25.1.9/8:user/release-keys"
resetprop ro.product.build.fingerprint "Droidlogic/ohm/ohm:11/25.1.9/8:user/release-keys"
resetprop ro.system.build.fingerprint "Droidlogic/ohm/ohm:11/25.1.9/8:user/release-keys"
resetprop ro.system_ext.build.fingerprint "Droidlogic/ohm/ohm:11/25.1.9/8:user/release-keys"
resetprop ro.boot.verifiedbootstate green
resetprop ro.debuggable 0

# Tune VM/ZRAM memory behavior for 2GB STB
sysctl -w vm.swappiness=100 >/dev/null 2>&1
sysctl -w vm.vfs_cache_pressure=200 >/dev/null 2>&1
sysctl -w vm.page-cluster=0 >/dev/null 2>&1
sysctl -w vm.dirty_background_ratio=5 >/dev/null 2>&1
sysctl -w vm.dirty_ratio=10 >/dev/null 2>&1
