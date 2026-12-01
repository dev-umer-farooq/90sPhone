# Shared by the scripts in this folder. Not meant to be run on its own.
set -euo pipefail
PKG=com.ninetiesphone
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"

# Find JDK 17 and the Android SDK in their usual places when they are not set, so a fresh
# machine works without editing shell profiles. (macOS ships a placeholder `java` that only
# prints "Unable to locate a Java Runtime", and Homebrew's JDK is not on the PATH.)
if [ -z "${JAVA_HOME:-}" ]; then
  for j in "$(/usr/libexec/java_home -v 17 2>/dev/null || true)" \
           /opt/homebrew/opt/openjdk@17 /usr/local/opt/openjdk@17 \
           /usr/lib/jvm/java-17-openjdk* /usr/lib/jvm/temurin-17*; do
    if [ -n "$j" ] && [ -x "$j/bin/java" ]; then export JAVA_HOME="$j"; break; fi
  done
fi
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi

if [ -z "${ANDROID_HOME:-}" ]; then
  for s in "${ANDROID_SDK_ROOT:-}" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" \
           /opt/homebrew/share/android-commandlinetools /usr/local/share/android-commandlinetools; do
    if [ -n "$s" ] && [ -d "$s/platforms" ]; then export ANDROID_HOME="$s"; break; fi
  done
fi
if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/platform-tools" ]; then
  export PATH="$PATH:$ANDROID_HOME/platform-tools"
fi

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
