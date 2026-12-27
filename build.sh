#!/usr/bin/env bash
# Baut die APK ohne Gradle: aapt2 -> javac -> dx -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")"
ANDROID_JAR="${ANDROID_JAR:-/home/user/sdk/platforms/android-35/android.jar}"
RES_JAR="${RES_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}"
VERSION_CODE="${VERSION_CODE:-1}"
VERSION_NAME="${VERSION_NAME:-0.1.0}"
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT"/{res,gen,classes,dex}
RES=app/src/main/res
RENAME=()
# TEST_BUILD=1: eigene App-ID und eigener Name, damit die App neben der echten repz installiert werden kann
if [ "${TEST_BUILD:-0}" = 1 ]; then
  cp -r "$RES" "$OUT/res-test"; RES="$OUT/res-test"
  sed -i 's|<string name="app_name">repz</string>|<string name="app_name">repz Test</string>|' "$RES/values/strings.xml"
  grep -q 'repz Test' "$RES/values/strings.xml" || { echo "FEHLER: app_name nicht ersetzt"; exit 1; }
  RENAME=(--rename-manifest-package app.liegestuetze.test)
fi
# Jede Activity muss im Manifest stehen (sonst Absturz beim Öffnen)
for a in $(grep -rl "extends Activity" app/src/main/java | xargs -n1 basename | sed 's/.java$//'); do
  grep -q "$a\"" app/src/main/AndroidManifest.xml || { echo "FEHLER: $a fehlt im Manifest"; exit 1; }
done
aapt2 compile --dir "$RES" -o "$OUT/res/res.zip"
aapt2 link -o "$OUT/unsigned.apk" -I "$RES_JAR" \
  --manifest app/src/main/AndroidManifest.xml --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 34 "${RENAME[@]}" \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -A app/src/main/assets "$OUT/res/res.zip"
find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
if ! javac -source 8 -target 8 -nowarn -encoding UTF-8 -bootclasspath "$ANDROID_JAR" -cp "$ANDROID_JAR" -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1; then
  grep -v "^warning: \[options\]" "$OUT/javac.log"; echo "FEHLER: javac"; exit 1
fi
test -f "$OUT/classes/app/liegestuetze/MainActivity.class"
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/dex/classes.dex" "$OUT/classes"
cp "$OUT/unsigned.apk" "$OUT/app.apk"
(cd "$OUT/dex" && zip -q -u ../app.apk classes.dex)
zipalign -f -p 4 "$OUT/app.apk" "$OUT/aligned.apk"
KS="${KEYSTORE:-keystore/release.jks}"
apksigner sign --ks "$KS" --ks-pass "pass:${KS_PASS:?KS_PASS (Keystore-Passwort) setzen}" --out "$OUT/Liegestuetze.apk" "$OUT/aligned.apk"
apksigner verify --print-certs "$OUT/Liegestuetze.apk" | head -2
echo "OK: $OUT/Liegestuetze.apk"
