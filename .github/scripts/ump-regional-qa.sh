#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-ump
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.aistudio.qrcashgame.xkqzpm/com.example.MainActivity
sleep 75
adb shell uiautomator dump /sdcard/window.xml || true
adb pull /sdcard/window.xml qa-ump/window.xml || true
if grep -q "Pixel Launcher isn" qa-ump/window.xml; then
  adb shell input tap 160 330
  sleep 5
fi
adb shell screencap -p /sdcard/form.png
adb pull /sdcard/form.png qa-ump/form.png
adb shell uiautomator dump /sdcard/form.xml || true
adb pull /sdcard/form.xml qa-ump/form.xml || true
coords=$(python3 -c 'import re,xml.etree.ElementTree as E; t=E.parse("qa-ump/form.xml"); nodes=[n for n in t.iter() if "do not consent" in (n.get("text","")+" "+n.get("content-desc","")).lower()]; b=nodes[0].get("bounds","") if nodes else ""; x=list(map(int,re.findall(r"[0-9]+",b))); print(f"{(x[0]+x[2])//2} {(x[1]+x[3])//2}" if len(x)==4 else "")' || true)
if [ -n "$coords" ]; then
  adb shell input tap $coords
  echo "refusal_tapped=true" > qa-ump/actions.txt
  sleep 15
else
  echo "refusal_tapped=false" > qa-ump/actions.txt
fi
adb shell screencap -p /sdcard/after.png
adb pull /sdcard/after.png qa-ump/after.png
adb shell uiautomator dump /sdcard/after.xml || true
adb pull /sdcard/after.xml qa-ump/after.xml || true
adb logcat -d -s QrUmp:I UserMessagingPlatform:D > qa-ump/ump.log
