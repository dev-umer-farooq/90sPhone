#!/usr/bin/env bash
# Builds the app. Needs JDK 17 and the Android SDK (ANDROID_HOME).
source "$(dirname "$0")/_common.sh"
cd "$ROOT"
./gradlew assembleDebug -q
echo "Built: $APK"
