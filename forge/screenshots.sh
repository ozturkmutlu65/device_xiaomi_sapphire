#!/bin/bash
#
# SPDX-FileCopyrightText: 2026 Mutlu
# SPDX-License-Identifier: Apache-2.0
#
# Walks through the app on an emulator (.github/workflows/forge.yml) and prints small pictures of
# the screens into the log. The chip there is made up, see Demo.kt.
#

APP=com.android.forge
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd locale set-app-locales $APP --locales tr-TR
adb shell cmd uimode night yes
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure show_ime_with_hard_keyboard 0
# As in the ROM, where the platform key allows them
adb shell settings put global hidden_api_policy 1
adb logcat -c
sleep 20

tap() {
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null; adb exec-out cat /sdcard/ui.xml > /tmp/ui.xml
    local at
    at=$(python3 - "$1" <<'P'
import re, sys
at = ''
for node in re.findall(r'<node[^>]*>', open('/tmp/ui.xml', errors='replace').read()):
    if f'text="{sys.argv[1]}"' in node or f'content-desc="{sys.argv[1]}"' in node:
        x0, y0, x1, y1 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
        at = f'{(x0 + x1) // 2} {(y0 + y1) // 2}'
print(at)
P
)
    # The emulator is slow at first, and its launcher gives up
    if [ -z "$at" ] && [ "$1" != "Wait" ] && grep -q "isn't responding" /tmp/ui.xml; then
        tap "Wait"
        tap "$1"
        return
    fi
    if [ -z "$at" ]; then echo "NOT FOUND: $1"; return; fi
    adb shell input tap $at
    sleep 2
}

shot() {
    sleep 1
    adb exec-out screencap -p > /tmp/shot.png
    convert /tmp/shot.png -resize 480x -quality 72 /tmp/shot.jpg
    echo "SHOT $1 $(base64 -w0 /tmp/shot.jpg)"
}

swipe() { adb shell input swipe 500 1500 500 500 600; sleep 1; }

adb shell am start -W -n $APP/.ui.MainActivity
sleep 15
shot home
tap "Performans"
sleep 1
swipe
shot home2
tap "Performans çekirdekleri"
shot big
swipe
shot big2
tap "powersave"
tap "Geri"
tap "Uygulamaya özel ayarlar"
sleep 3
tap "Chrome"
tap "Pil"
shot rule
tap "Tamam"
shot apps
tap "Geri"
tap "Oyun dokunuşu"
shot touch
tap "Geri"
tap "Hoparlör temizleme"
tap "Başlat"
shot cleaner
tap "Geri"
swipe; adb shell input swipe 500 500 500 1700 200
sleep 1
tap "Ayarlar"
shot settings

# The settings are applied three minutes after the boot at the latest
sleep 60
adb shell run-as $APP cat files/demo/sys/devices/system/cpu/cpufreq/policy4/scaling_governor

adb logcat -d -s AndroidRuntime:E Forge:W | grep -vE '	at ' | tail -60
