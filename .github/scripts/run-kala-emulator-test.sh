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

wait_for_android_services() {
  local label="$1"
  local ready=0
  echo "Waiting for a stable Android system ($label)"
  for attempt in $(seq 1 180); do
    if ! adb get-state >/dev/null 2>&1; then
      echo "ADB device unavailable ($attempt/180)"
      sleep 2
      continue
    fi
    local boot package_status activity_status
    boot="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    package_status="$(adb shell service check package 2>/dev/null || true)"
    activity_status="$(adb shell service check activity 2>/dev/null || true)"
    if [ "$boot" = "1" ] && [[ "$package_status" == *found* ]] && [[ "$activity_status" == *found* ]] && adb shell pm list packages >/dev/null 2>&1; then
      ready=$((ready + 1))
      echo "Android services healthy ($ready/6; attempt $attempt/180)"
      if [ "$ready" -ge 6 ]; then
        echo "Android package and activity services are stable."
        return 0
      fi
    else
      ready=0
      echo "Android services not stable ($attempt/180): boot=$boot package=$package_status activity=$activity_status"
    fi
    sleep 10
  done
  echo "Android package/activity services did not remain healthy for six checks."
  adb get-state || true
  adb logcat -d -t 800 || true
  return 1
}

wait_for_android_services "before installation"
echo "Installing $TEST_APK"
INSTALLED=false
for attempt in 1 2 3 4 5; do
  if timeout 180s adb install -r "$TEST_APK"; then
    INSTALLED=true
    break
  fi
  echo "APK installation failed (attempt $attempt/5); rechecking Android services."
  adb wait-for-device || true
  if ! wait_for_android_services "after install attempt $attempt"; then
    echo "Android services did not recover after installation failure."
    break
  fi
done
if [ "$INSTALLED" != true ]; then
  echo "APK installation failed after retries."
  adb logcat -d -t 800 || true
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

echo "Running Kala ONNX instrumentation with a 40-minute hard limit"
TEST_OUTPUT="$RUNNER_TEMP/kala-instrumentation-output.txt"
set +e
timeout 40m adb shell am instrument -w -r "$RUNNER_COMPONENT" 2>&1 | tee "$TEST_OUTPUT"
TEST_STATUS=${PIPESTATUS[0]}
set -e
if [ "$TEST_STATUS" -ne 0 ] || grep -q "FAILURES!!!" "$TEST_OUTPUT" || ! grep -Eq "OK \([0-9]+ tests?\)" "$TEST_OUTPUT"; then
  echo "Instrumentation failed, reported an assertion failure, or produced no success summary."
  echo "Collecting Kala stage logs."
  adb logcat -d -v time -s KalaOrtTest:I KalaOrtRunner:I AndroidRuntime:E System.err:W || true
  adb logcat -d -t 800 || true
  exit 1
fi

echo "Verified: Android instrumentation reported a passing test summary."

# Preserve ONNX session-construction and per-sentence latency measurements.
# These are needed to distinguish model-load delay from inference delay.
mkdir -p "$RUNNER_TEMP/kala"
adb logcat -d -v time -s KalaOrtTest:I KalaOrtRunner:I > "$RUNNER_TEMP/kala/android-inference-metrics.txt"
cat "$RUNNER_TEMP/kala/android-inference-metrics.txt"
