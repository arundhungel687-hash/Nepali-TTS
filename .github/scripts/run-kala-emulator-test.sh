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

echo "Waiting for Android package and activity services to become ready"
SERVICES_READY=false
for attempt in $(seq 1 150); do
  PACKAGE_STATUS="$(adb shell service check package 2>/dev/null || true)"
  ACTIVITY_STATUS="$(adb shell service check activity 2>/dev/null || true)"
  if [[ "$PACKAGE_STATUS" == *found* && "$ACTIVITY_STATUS" == *found* ]]; then
    SERVICES_READY=true
    break
  fi
  echo "Android services not ready (attempt $attempt/150): package=$PACKAGE_STATUS activity=$ACTIVITY_STATUS"
  sleep 2
done
if [ "$SERVICES_READY" != true ]; then
  echo "Android package/activity services did not become ready within 5 minutes."
  adb get-state || true
  adb logcat -d -t 500 || true
  exit 1
fi
# Binder registration can appear before PackageManager has finished scanning
# system APKs. Require repeated successful package-manager queries, not just
# service-manager visibility, before attempting installation.
echo "Waiting for PackageManager queries to remain healthy"
PACKAGE_MANAGER_READY=false
for attempt in $(seq 1 60); do
  if adb shell pm list packages >/dev/null 2>&1; then
    PACKAGE_MANAGER_READY=true
    echo "PackageManager query succeeded (attempt $attempt/60)"
    break
  fi
  echo "PackageManager is still initializing (attempt $attempt/60)"
  sleep 5
done
if [ "$PACKAGE_MANAGER_READY" != true ]; then
  echo "PackageManager did not become responsive within 5 minutes."
  adb shell service check package || true
  adb logcat -d -t 800 || true
  exit 1
fi

# Confirm the package command itself works immediately before install.
adb shell cmd package list packages >/dev/null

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
