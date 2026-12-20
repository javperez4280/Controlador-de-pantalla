P=com.javperez.controlmanos
echo "ABIS $(adb shell getprop ro.product.cpu.abilist)" | tee r.txt
echo "INSTALA $(adb install --abi $1 u.apk 2>&1 | tr '\n' ' ')" | tee -a r.txt
adb shell pm grant $P android.permission.CAMERA; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell settings put secure enabled_accessibility_services $P/$P.ControlService; adb shell settings put secure accessibility_enabled 1
adb shell am start -W -n $P/.MainActivity; sleep 8
for n in 1 2 3 4 5 6; do adb shell uiautomator dump /sdcard/u.xml; sleep 5
XY=$(adb shell cat /sdcard/u.xml | grep -o 'text="Prender la pelotita"[^>]*' | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr '][,' '   ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
[ -n "$XY" ] && break; adb shell input keyevent HOME; sleep 2; adb shell am start -W -n $P/.MainActivity; sleep 6; done
echo "BOTON $XY" | tee -a r.txt; adb shell input tap $XY; sleep 35
adb logcat -d -s ControlManos:* AndroidRuntime:E | cut -c1-200 | head -30 | sed 's/^/LOG /' | tee -a r.txt
adb shell am start -a android.settings.SETTINGS; sleep 5; echo "CAPAS $(adb shell dumpsys window windows | grep -E "Window #" | grep -c controlmanos)" | tee -a r.txt
adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png s.png; python3 -m pip install -q pillow; python3 -c "from PIL import Image;Image.open('s.png').convert('RGB').resize((360,800)).save('s.jpg',quality=60)"; echo "IMG $(base64 -w0 s.jpg)"
echo "VENTANAS $(adb shell dumpsys window windows | grep -c "Window #.*controlmanos")" | tee -a r.txt
adb shell uiautomator dump /sdcard/v.xml; echo "TEXTO $(adb shell cat /sdcard/v.xml | grep -o "text=\"[^\"]*\"" | tr "\n" " " | cut -c1-600)" | tee -a r.txt
echo "MODO $(adb shell dumpsys package $P | grep primaryCpuAbi)" | tee -a r.txt
echo "VIVA $(adb shell pidof $P)" | tee -a r.txt
adb logcat -d | grep -E "controlmanos|ControlManos|FATAL|AndroidRuntime|DEBUG  |lowmemory|lmkd|am_kill|am_proc_died|has died" | grep -v "MediaPipeException\|	at " | cut -c1-230 | tail -70 | sed 's/^/FIN /'
adb logcat -d -b crash | cut -c1-230 | head -50 | sed 's/^/CRASH /'
adb exec-out screencap -p | head -c 10 >/dev/null
exit 0
