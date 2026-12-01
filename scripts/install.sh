#!/usr/bin/env bash
# Installs the app on the connected phone.
#
#   scripts/install.sh          install or update only; the phone is not locked down
#   scripts/install.sh --lock   also make the app the "device owner", which is what lets it
#                               block Home, Recents and the notification shade
#   scripts/install.sh [--lock] ~/Downloads/90sPhone-v0.1.1.apk
#                               install an APK downloaded from Releases instead of building
#
# --lock needs a phone with no accounts signed in (Settings > Accounts). The parent can
# sign in again afterwards. It can be undone at any time with scripts/unlock.sh.
source "$(dirname "$0")/_common.sh"
lock=0
for arg in "$@"; do
  case "$arg" in
    --lock) lock=1 ;;
    *.apk) [ -f "$arg" ] || { echo "No such file: $arg" >&2; exit 1; }; APK="$arg" ;;
    *) echo "Unknown option: $arg" >&2; exit 1 ;;
  esac
done
need_phone
[ -f "$APK" ] || "$ROOT/scripts/build.sh"

if ! out=$(adb install -r -t "$APK" 2>&1); then
  echo "$out" >&2
  if echo "$out" | grep -q "UPDATE_INCOMPATIBLE"; then
    echo "The 90sPhone on the phone was signed with a different key (an early v0.1.0 download)." >&2
    echo "Run scripts/unlock.sh --remove once, then this script again. The PIN, recordings and" >&2
    echo "settings on the phone start fresh; videos in Movies/90sPhone stay." >&2
  fi
  exit 1
fi
echo "$out" | tail -1
# Lets the app show its floating back button over the other apps the parent allows.
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow || true

if [ "$lock" = 1 ]; then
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
