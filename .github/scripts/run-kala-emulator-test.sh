#!/usr/bin/env bash
set -euo pipefail

gradle --no-daemon --stacktrace :kala-poc:assembleDebugAndroidTest
find kala-poc/build/outputs -type f -name "*.apk" -print

TEST_APK="$(find kala-poc/build/outputs -type f -name "*androidTest*.apk" -print -quit)"
if [ -z "$TEST_APK" ] || [ ! -s "$TEST_APK" ]; then
  echo "Android test APK was not found after assembleDebugAndroidTest."
  find kala-poc/build/outputs -type f -print
  exit 1
fi

echo "Waiting for Android package manager to become ready"
PACKAGE_READY=false
for attempt in $(seq 1 30); do
  if adb shell cmd package list packages >/dev/null 2>&1; then
    PACKAGE_READY=true
    break
  fi
  echo "Package manager not ready (attempt $attempt/30)"
  sleep 5
done
if [ "$PACKAGE_READY" != true ]; then
  echo "Android package manager did not become ready."
  adb logcat -d -t 300
  exit 1
fi

echo "Installing $TEST_APK"
INSTALLED=false
for attempt in 1 2 3; do
  if adb install -r "$TEST_APK"; then
    INSTALLED=true
    break
  fi
  echo "APK installation failed (attempt $attempt/3); waiting before retry"
  adb wait-for-device
  sleep 10
done
if [ "$INSTALLED" != true ]; then
  echo "APK installation failed after retries."
  adb logcat -d -t 500
  exit 1
fi

INSTRUMENTATION="$(adb shell pm list instrumentation | tr -d '\r' | grep "com.nepalitts.kalapoc" | head -n 1 || true)"
echo "$INSTRUMENTATION"
RUNNER_COMPONENT="$(printf "%s\n" "$INSTRUMENTATION" | cut -d " " -f1 | cut -d ":" -f2)"
if [ -z "$INSTRUMENTATION" ] || [ -z "$RUNNER_COMPONENT" ]; then
  echo "Android instrumentation runner was not registered after installing the test APK."
  adb shell pm list instrumentation
  exit 1
fi

adb shell am instrument -w -r "$RUNNER_COMPONENT"
