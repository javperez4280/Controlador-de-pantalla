P=com.javperez.controlmanos
python3 -m pip install -q pillow
foto(){ adb exec-out screencap -p > s.png; python3 -c "from PIL import Image;i=Image.open('s.png').convert('RGB');k=760/max(i.size);i.resize((int(i.width*k),int(i.height*k))).save('s.jpg',quality=55)"; echo "IMG $1 $(base64 -w0 s.jpg)"; }
p(){ adb shell am broadcast -n $P/.PruebaReceiver "$@" >/dev/null; }
paso(){ adb logcat -d -s JuegoPrueba:I ControlManos:* AndroidRuntime:E | grep -vE "MediaPipeEx|	at |beginning of|Calculator" | sed 's/^.*\(JuegoPrueba\|ControlManos\|AndroidRuntime\): /J /' | tail -${2:-12}; adb logcat -c; echo "PASO $1"; }
echo "INSTALA $(adb install u.apk 2>&1 | tr '\n' ' ')"
adb shell pm grant $P android.permission.CAMERA; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell settings put secure immersive_mode_confirmations confirmed; adb shell settings put secure enabled_accessibility_services $P/$P.ControlService; adb shell settings put secure accessibility_enabled 1; sleep 4
for n in 1 2 3 4 5 6; do adb shell am start -W -n $P/.MainActivity; sleep 6; adb shell uiautomator dump /sdcard/u.xml; sleep 4
XY=$(adb shell cat /sdcard/u.xml | grep -o 'text="Prender la pelotita"[^>]*' | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr '][,' '   ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
[ -n "$XY" ] && break; adb shell input keyevent HOME; sleep 2; done
adb shell input tap $XY; sleep 20; paso prendida
adb shell am start -W -n $P/.JuegoPrueba; sleep 7; p --es que menu; sleep 2; foto 1menu; p --es que menu; sleep 1
p --es que analizar; sleep 8; foto 2editor; paso analizada
p --es que nombrar --ei n 0 --es nombre Tarea; sleep 1; p --es que controles; sleep 2; foto 3controles; p --es que jugar; sleep 2; foto 4centrar
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 2500; sleep 3; paso "centrado (nada apretado)"
p --es que manos --es i ab:0:-.16 --es d ab:0:0 --ei ms 1200; sleep 2; paso "camina adelante y suelta"
p --es que manos --es i ab:0:-.16 --es d ab:.14:0 --ei ms 1800; sleep 1; foto 5jugando; sleep 2; paso "camina y gira" 20
p --es que manos --es i ab:.12:0 --es d p1:0:0 --ei ms 1200; sleep 2; paso "camina a la derecha y dispara"
p --es que manos --es i ab:0:0 --es d p1:0:0 --ei ms 900; sleep 2; foto 6tarea; paso "sigue apretado en el puntero: no toca"
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 500; sleep 1; paso "suelta"
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 500; sleep 1; p --es que manos --es i puno:0:0 --es d puno:0:0 --ei ms 1300; sleep 2; paso "dos punos vuelve"
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 2500; sleep 3; p --es que manos --es i ab:0:-.16 --es d ab:0:0 --ei ms 900; sleep 2; paso "camina otra vez"
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 400; sleep 1; p --es que manos --es i puno:0:0 --es d puno:0:0 --ei ms 1300; sleep 2
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 2500; sleep 3; p --es que manos --es i ab:0:0 --es d p1:0:0 --ei ms 800; sleep 2; paso "volvio a jugar y dispara"
p --es que salir; sleep 1; p --es que juego; sleep 3; foto 7guardado; p --es que salir; sleep 2
adb shell input keyevent HOME; sleep 2; p --es que juego; sleep 2; foto 8sinjuego; paso "sin juego abierto"
p --es que fingir --es p com.innersloth.spacemafia; adb shell am start -W -n $P/.JuegoPrueba; sleep 6; p --es que analizar; sleep 9; foto 9amongus; paso "reconoce among us"
p --es que jugar; sleep 2; p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 2500; sleep 3; p --es que manos --es i ab:0:0 --es d p2:0:0 --ei ms 900; sleep 2; paso "among us: segundo gesto (reportar)"
p --es que manos --es i ab:0:0 --es d ab:0:0 --ei ms 500; sleep 1; p --es que manos --es i ab:0:0 --es d p1:0:0 --ei ms 900; sleep 2; foto 10tarea; paso "among us: tarea"
adb logcat -d -b crash | head -30 | sed 's/^/FATAL /'
echo "VIVA $(adb shell pidof $P)"
exit 0
