#!/usr/bin/env bash
set -euo pipefail

echo "Building Kala Android instrumentation APK"
timeout 8m gradle --no-daemon --stacktrace :kala-poc:assembleDebugAndroidTest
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
  if ! adb get-state >/dev/null 2>&1; then
    echo "ADB device is temporarily unavailable (attempt $attempt/150)"
    sleep 2
    continue
  fi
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

echo "Waiting for PackageManager queries to remain healthy"
SUCCESSFUL_QUERIES=0
for attempt in $(seq 1 60); do
  if adb shell pm list packages >/dev/null 2>&1; then
    SUCCESSFUL_QUERIES=$((SUCCESSFUL_QUERIES + 1))
    echo "PackageManager query succeeded ($SUCCESSFUL_QUERIES/3; attempt $attempt/60)"
    if [ "$SUCCESSFUL_QUERIES" -ge 3 ]; then break; fi
  else
    SUCCESSFUL_QUERIES=0
    echo "PackageManager is still initializing (attempt $attempt/60)"
  fi
  sleep 5
done
if [ "$SUCCESSFUL_QUERIES" -lt 3 ]; then
  echo "PackageManager did not remain responsive for three consecutive checks."
  adb shell service check package || true
  adb logcat -d -t 800 || true
  exit 1
fi

echo "Installing $TEST_APK"
INSTALLED=false
for attempt in 1 2 3; do
  if timeout 90s adb install -r "$TEST_APK"; then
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

echo "Running Kala ONNX instrumentation with a 15-minute hard limit"
set +e
timeout 15m adb shell am instrument -w -r "$RUNNER_COMPONENT"
TEST_STATUS=$?
set -e
if [ "$TEST_STATUS" -ne 0 ]; then
  echo "Instrumentation failed or timed out (exit=$TEST_STATUS); collecting Kala stage logs."
  adb logcat -d -v time -s KalaOrtTest:I KalaOrtRunner:I AndroidRuntime:E System.err:W || true
  adb logcat -d -t 500 || true
  exit "$TEST_STATUS"
fi
