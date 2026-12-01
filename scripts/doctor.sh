#!/usr/bin/env bash
# Checks the computer and the phone before anything is changed. Changes nothing.
source "$(dirname "$0")/_common.sh"
ok=1
say() { printf '%-28s %s\n' "$1" "$2"; }

# Run java rather than look for it: macOS has a placeholder `java` that is found but cannot run.
# Java and the SDK are only needed to build; a downloaded APK installs with adb alone.
build_ok=1
if java -version >/dev/null 2>&1; then say "Java" "$(java -version 2>&1 | head -1)"; else say "Java" "not found (JDK 17, only needed to build)"; build_ok=0; fi
if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME" ]; then say "Android SDK" "$ANDROID_HOME"; else say "Android SDK" "not found (only needed to build)"; build_ok=0; fi
if command -v adb >/dev/null 2>&1; then say "adb" "$(adb version | head -1)"; else say "adb" "MISSING (install Android platform-tools)"; ok=0; fi
if command -v ffmpeg >/dev/null 2>&1; then say "ffmpeg (optional)" "found"; else say "ffmpeg (optional)" "not found; only needed for videos.sh --shrink"; fi

n=$(adb devices 2>/dev/null | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
say "Phones connected" "$n"
if [ "$n" = "1" ]; then
  export ANDROID_SERIAL="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
  say "Phone" "$(adb shell getprop ro.product.manufacturer | tr -d '\r') $(adb shell getprop ro.product.model | tr -d '\r')"
  say "Android version" "$(adb shell getprop ro.build.version.release | tr -d '\r') (needs 8 or newer)"
  accounts=$(adb shell dumpsys account 2>/dev/null | grep -c 'Account {' || true)
  say "Accounts on the phone" "$accounts (must be 0 to switch on the strong lock)"
  owner=$(adb shell dpm list-owners 2>/dev/null | tr -d '\r' | grep -o 'admin=[^,]*' | sed 's/admin=//' | head -1 || true)
  say "Current device owner" "${owner:-none}"
  if adb shell pm list packages 2>/dev/null | grep -q "package:$PKG"; then say "90sPhone installed" "yes"; else say "90sPhone installed" "no"; fi
else
  ok=0
fi
if [ "$ok" != "1" ]; then echo "Not ready: fix the items above."; exit 1; fi
if [ "$build_ok" = "1" ]; then echo "Ready."
else echo "Ready to install a downloaded APK (scripts/install.sh --lock <file.apk>). To build it yourself, install the missing items."; fi
