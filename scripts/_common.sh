# Shared by the scripts in this folder. Not meant to be run on its own.
set -euo pipefail
PKG=com.ninetiesphone
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"

need() { command -v "$1" >/dev/null 2>&1 || { echo "Missing: $1. $2" >&2; exit 1; }; }

need_phone() {
  need adb "Install Android platform-tools."
  local n
  n=$(adb devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
  if [ "$n" != "1" ]; then
    echo "Expected exactly one phone connected with USB debugging allowed; found $n." >&2
    echo "Run 'adb devices' to see what is attached." >&2
    exit 1
  fi
  # Talk to that phone only, even if adb also lists offline or unauthorised devices.
  export ANDROID_SERIAL="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
}
