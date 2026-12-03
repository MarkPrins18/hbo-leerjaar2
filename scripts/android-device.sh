#!/usr/bin/env sh
# Forwards port 8080 on the Android device(s) to this machine, so the app reaches http://localhost:8080.
# Usage: scripts/android-device.sh [serial]   (run again after every reconnect)

ADB=$(command -v adb)
for sdk in "$ANDROID_HOME" "$ANDROID_SDK_ROOT" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
    [ -z "$ADB" ] && [ -n "$sdk" ] && [ -x "$sdk/platform-tools/adb" ] && ADB="$sdk/platform-tools/adb"
done
[ -z "$ADB" ] && { echo "adb niet gevonden. Installeer de Android SDK platform-tools of zet ANDROID_HOME."; exit 1; }

"$ADB" devices -l

count=0
for line in $("$ADB" devices | tail -n +2 | awk 'NF==2 {print $1 ":" $2}'); do
    serial=${line%:*}
    state=${line##*:}
    case $state in
        unauthorized) echo "$serial: geen toestemming. Zet USB-foutopsporing aan en bevestig de melding op het toestel." ;;
        offline) echo "$serial: offline. Koppel het toestel los en weer aan." ;;
        device)
            if [ -z "$1" ] || [ "$1" = "$serial" ]; then
                "$ADB" -s "$serial" reverse tcp:8080 tcp:8080 >/dev/null \
                    && echo "$serial: localhost:8080 wijst nu naar deze machine." && count=$((count + 1))
            fi ;;
    esac
done

if [ "$count" -eq 0 ]; then
    if [ -z "$1" ]; then echo "Geen bruikbaar toestel gevonden. Sluit de tablet aan via USB of start een emulator."
    else echo "Toestel $1 niet gevonden of niet bruikbaar."; fi
    exit 1
fi
