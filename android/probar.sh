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
p --es que foto; foto 4-sobre-ajustes
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=$((${W%x*}/2)); H=${W#*x}
p --es que arrastre --ef x $X.0 --ef y $((H*7/10)).0 --ef y2 $((H*3/10)).0; foto 5-arrastre
p --es que toque --ef x $X.0 --ef y $((H/2)).0; foto 6-toque; foco "despues del toque"; p --es que arrastre --ef x $X.0 --ef y $((H/2)).0 --ef y2 $((H/2)).0
p --es que gesto --es g ATRAS; foco "despues de atras"
p --es que gesto --es g DESLIZAR; foto 7-deslizar
p --es que gesto --es g INICIO; foco "despues de inicio"; foto 8-inicio
p --es que gesto --es g RECIENTES; foco "despues de recientes"
p --es que gesto --es g NOTIFICACIONES; foco "despues de notificaciones"
p --es que gesto --es g INICIO
p --es que pausa; foto 9-pausa; adb shell dumpsys media.camera | grep -iE "Camera ID|Client Package|active" | head >> $O/pasos.txt
p --es que pausa; sleep 4
adb shell wm user-rotation lock 1 || adb shell cmd window user-rotation lock 1; adb shell cmd window set-ignore-orientation-request true
adb shell am start -W -a android.settings.SETTINGS -f 0x10008000; sleep 6; foto 10-horizontal
p --es que arrastre --ef x 900.0 --ef y 900.0 --ef y2 300.0; foto 11-horizontal-arrastre
p --es que foto; sleep 6; foto 12-horizontal-mano
adb logcat -d -s ControlManos:* AndroidRuntime:E > $O/log.txt
adb shell dumpsys activity services $PK | grep -E "ServiceRecord|isForeground|foregroundServiceType" >> $O/pasos.txt
exit 0
