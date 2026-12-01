#!/usr/bin/env bash
# The way out, from the computer, when the PIN is forgotten or the phone should be normal again.
#
#   scripts/unlock.sh             remove the strong lock; the app stays as an ordinary app
#   scripts/unlock.sh --remove    also uninstall the app (its settings and recordings go too)
source "$(dirname "$0")/_common.sh"
need_phone
if adb shell dpm list-owners | grep -q "$PKG"; then
  adb shell dpm remove-active-admin "$PKG/.AdminReceiver"
else
  echo "The strong lock was not on."
fi
# Android 10+ also keeps a "default Home app" choice: give it back to the phone's own launcher.
launcher=$(adb shell cmd package query-activities --brief -a android.intent.action.MAIN \
  -c android.intent.category.HOME 2>/dev/null | tr -d '\r' | grep / | cut -d/ -f1 \
  | grep -v -x -e "$PKG" -e com.android.settings | head -1)
if [ -n "$launcher" ]; then
  adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$launcher" >/dev/null 2>&1 || true
fi
if [ "${1:-}" = "--remove" ]; then
  adb uninstall "$PKG" || true
  echo "Lock removed and app uninstalled. Videos in Movies/90sPhone were left on the phone."
else
  echo "Lock removed. The phone's own Home button works again."
fi
