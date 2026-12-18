#!/bin/sh
# Real-paper test (spec section 19, docs/REAL_PAPERS.md). Reads every PDF in real-docs/ on the phone with
# the app's own text reader and rules, one paper per fresh process, and copies the reports back to
# real-docs/phone/. real-docs/ is git-ignored: the PDFs are never committed.
# Needs: phone connected and unlocked, debug build (run-as), and both APKs built:
#   ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
set -e
export MSYS_NO_PATHCONV=1  # Git Bash: keep phone paths as they are
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"
APP=com.luffy.vaadacheck
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
"$ADB" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
"$ADB" shell run-as $APP mkdir -p files/real-docs
for f in real-docs/*.pdf; do
  n=$(basename "$f")
  "$ADB" push "$f" "/data/local/tmp/$n" >/dev/null
  "$ADB" shell run-as $APP cp "/data/local/tmp/$n" files/real-docs/
  "$ADB" shell rm "/data/local/tmp/$n"
done
"$ADB" shell svc power stayon usb   # the test keeps the app on screen; a locked phone would stop it
set +e
for f in real-docs/*.pdf; do
  n=$(basename "$f")
  "$ADB" shell am force-stop $APP
  out=$(timeout 150 "$ADB" shell am instrument -w -e pdf "$n" -e class $APP.scan.RealPaperTest $APP.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r')
  if echo "$out" | grep -q "^OK"; then echo "$n: right"; elif echo "$out" | grep -q FAILURES; then echo "$n: WRONG"; else echo "$n: no result in 150 s"; fi
done
"$ADB" shell svc power stayon false
mkdir -p real-docs/phone
for f in $("$ADB" shell run-as $APP ls files/real-docs | tr -d '\r' | grep '\.txt$'); do
  "$ADB" shell run-as $APP cat "files/real-docs/$f" > "real-docs/phone/$f"
done
echo "Reports: real-docs/phone/report-*.txt. Then: ./gradlew :app:testDebugUnitTest (RealPaperRulesTest uses them)."
