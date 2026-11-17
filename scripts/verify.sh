#!/usr/bin/env bash
# Full build verification. Requires: JDK 17+, Android SDK (ANDROID_HOME) with platform 35 + build-tools 35,
# internet access to Gradle/Google Maven/Maven Central, and (for steps 5/7) a running emulator or USB device.
# Writes every command's output to verification-output/ and a PASS/FAIL/SKIPPED summary to summary.txt.
set -u
cd "$(dirname "$0")/.."
OUT=verification-output; mkdir -p "$OUT"; : > "$OUT/summary.txt"
PKG=dev.patronhubdevs.weather

step() { # step <id> <name> <command...>
  local id=$1 name=$2; shift 2
  echo ">>> [$id] $name"
  if "$@" >"$OUT/$id.log" 2>&1; then echo "PASS     $id $name" | tee -a "$OUT/summary.txt"
  else echo "FAIL     $id $name  (see $OUT/$id.log)" | tee -a "$OUT/summary.txt"; return 1; fi
}
skip() { echo "SKIPPED  $1 $2  ($3)" | tee -a "$OUT/summary.txt"; }

step 01-wrapper-version   "Gradle wrapper runs"             ./gradlew --version
step 02-dependencies      "Dependency resolution"           ./gradlew :app:dependencies --configuration debugRuntimeClasspath
step 03-clean-build       "Clean debug build"               ./gradlew clean :app:assembleDebug --stacktrace
step 04-unit-tests        "JVM unit tests (real deps)"      ./gradlew :app:testDebugUnitTest --stacktrace
step 05-lint              "Android lint"                    ./gradlew :app:lintDebug
step 06-release           "Release APK + AAB"               ./gradlew :app:assembleRelease :app:bundleRelease --stacktrace

mkdir -p "$OUT/artifacts" "$OUT/reports"
cp app/build/outputs/apk/debug/*.apk        "$OUT/artifacts/" 2>/dev/null
cp app/build/outputs/apk/release/*.apk      "$OUT/artifacts/" 2>/dev/null
cp app/build/outputs/bundle/release/*.aab   "$OUT/artifacts/" 2>/dev/null
cp -r app/build/reports/tests               "$OUT/reports/" 2>/dev/null
cp -r app/build/test-results                "$OUT/reports/" 2>/dev/null
cp -r app/build/reports/lint-results-debug.html "$OUT/reports/" 2>/dev/null

if command -v adb >/dev/null && [ "$(adb devices | awk 'NR>1 && $2=="device"' | wc -l)" -ge 1 ]; then
  step 07-instrumented  "Instrumented tests (device/emulator)" ./gradlew :app:connectedDebugAndroidTest --stacktrace
  cp -r app/build/reports/androidTests "$OUT/reports/" 2>/dev/null
  APK=$(ls app/build/outputs/apk/debug/*.apk | head -1)
  step 08-install       "Install debug APK"               adb install -r -g "$APK"
  adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
  adb logcat -c
  step 09-launch        "Launch app"                      adb shell am start -W -n $PKG/.MainActivity
  sleep 12
  adb exec-out screencap -p > "$OUT/launch.png"
  adb logcat -d > "$OUT/logcat.txt"
  if adb shell pidof $PKG >/dev/null && ! grep -E "FATAL EXCEPTION|AndroidRuntime.*$PKG" "$OUT/logcat.txt" >/dev/null; then
    echo "PASS     10-no-crash after launch" | tee -a "$OUT/summary.txt"
  else echo "FAIL     10-no-crash (see $OUT/logcat.txt)" | tee -a "$OUT/summary.txt"; fi
  echo "NOTE: widgets, offline, background refresh, radar and tap navigation are interactive: follow docs/VERIFICATION.md section 'Manual checklist'." | tee -a "$OUT/summary.txt"
else
  skip 07-instrumented "Instrumented tests" "no device/emulator attached"
  skip 08-install      "Install + runtime checks" "no device/emulator attached"
fi
echo; cat "$OUT/summary.txt"
