P=com.javperez.controlmanos
echo "A $(adb install a.apk 2>&1 | tr '\n' ' ')" | tee r.txt
adb uninstall $P
echo "B $(adb install b.apk 2>&1 | tr '\n' ' ')" | tee -a r.txt
adb shell am start -W -n $P/.MainActivity; sleep 6
echo "ABRE $(adb shell pidof $P)" | tee -a r.txt
exit 0
