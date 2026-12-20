#!/bin/bash
# Prueba en el emulador: permisos, pelotita, toques sobre otra app y gestos.
set -x
PK=com.javperez.controlmanos; S=$PK/$PK.ControlService; O=resultados; mkdir -p $O
p(){ adb shell am broadcast -n $PK/.PruebaReceiver --include-stopped-packages "$@" >/dev/null; sleep 3; }
foto(){ adb exec-out screencap -p > $O/$1.png; }
foco(){ echo "== $1: $(adb shell dumpsys window | grep -m1 mCurrentFocus)" | tee -a $O/pasos.txt; }
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell getprop ro.product.cpu.abilist >> $O/pasos.txt; adb logcat -c
adb shell am start -W -n $PK/.MainActivity; sleep 4; foto 1-permisos
adb shell pm grant $PK android.permission.CAMERA; adb shell pm grant $PK android.permission.POST_NOTIFICATIONS
adb shell settings put secure enabled_accessibility_services $S; adb shell settings put secure accessibility_enabled 1
sleep 3; adb shell am start -W -n $PK/.MainActivity; sleep 4; foto 2-listo
adb shell uiautomator dump /sdcard/u.xml >/dev/null; sleep 4
XY=$(adb shell cat /sdcard/u.xml | grep -o 'text="Prender la pelotita"[^>]*' | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr '][,' '   ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
echo "boton: $XY" >> $O/pasos.txt; adb shell input tap $XY; sleep 25; foto 3-prendido
adb shell am start -W -a android.settings.SETTINGS; sleep 5; foco "ajustes del sistema"
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=$((${W%x*}/2)); H=${W#*x}
for v in 0 1; do
p --es que arrastre --ei v $v --ef x $X.0 --ef y $((H*7/10)).0 --ef y2 $((H*3/10)).0; foto a$v
p --es que toque --ei v $v --ef x $X.0 --ef y $((H/2)).0; foto t$v; foco "toque variante $v"
adb shell am start -W -a android.settings.SETTINGS -f 0x10008000; sleep 4
done
adb logcat -d | grep -iE "MotionEventInjector|GestureDesc|TouchExplor" | head -60 > $O/sistema.txt
adb logcat -d -s ControlManos:* AndroidRuntime:E > $O/log.txt
adb shell dumpsys activity services $PK | grep -E "ServiceRecord|isForeground|foregroundServiceType" >> $O/pasos.txt
exit 0
