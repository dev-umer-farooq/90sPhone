#!/usr/bin/env bash
# Installs the app on the connected phone.
#
#   scripts/install.sh          install or update only; the phone is not locked down
#   scripts/install.sh --lock   also make the app the "device owner", which is what lets it
#                               block Home, Recents and the notification shade
#
# --lock needs a phone with no accounts signed in (Settings > Accounts). The parent can
# sign in again afterwards. It can be undone at any time with scripts/unlock.sh.
source "$(dirname "$0")/_common.sh"
need_phone
[ -f "$APK" ] || "$ROOT/scripts/build.sh"

adb install -r -t "$APK"
# Lets the app show its floating back button over the other apps the parent allows.
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow || true

if [ "${1:-}" = "--lock" ]; then
  if adb shell dpm list-owners | grep -q "$PKG"; then
    echo "The strong lock is already on."
  else
    adb shell dpm set-device-owner "$PKG/.AdminReceiver"
  fi
  # Three-button navigation: some phones keep gesture navigation alive inside a locked app.
  adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton >/dev/null 2>&1 || true
fi

adb shell am start -n "$PKG/.EntryActivity" >/dev/null
echo "Installed. On the phone, choose a parent PIN when asked."
