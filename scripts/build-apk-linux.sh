#!/usr/bin/env bash
# Build the unsigned APK with official Android SDK binaries and ECJ on Linux.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK_TOOLS="${SDK_TOOLS:?SDK_TOOLS must point to Android build-tools 35.0.0}"
SDK_PLATFORM="${SDK_PLATFORM:?SDK_PLATFORM must point to API 35 android.jar}"
ECJ="${ECJ:?ECJ must point to Eclipse ecj.jar 3.40.0}"
B="$PWD/build/portable"
mkdir -p "$B"/{gen,classes,dex,route-test}
version="$(sed -n "s/^[[:space:]]*versionName '\([0-9.]*\)'.*/\1/p" app/build.gradle)"
code="$(sed -n 's/^[[:space:]]*versionCode \([0-9]*\).*/\1/p' app/build.gradle)"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$code" =~ ^[1-9][0-9]*$ ]]
"$SDK_TOOLS/aapt2" compile --dir app/src/main/res -o "$B/resources.zip"
sed 's/<manifest xmlns:android=/<manifest package="com.n1t0s.ntshub" xmlns:android=/' app/src/main/AndroidManifest.xml > "$B/AndroidManifest.xml"
"$SDK_TOOLS/aapt2" link -I "$SDK_PLATFORM" --manifest "$B/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 --version-code "$code" --version-name "$version" --java "$B/gen" -A app/src/main/assets -o "$B/resources.apk" "$B/resources.zip"
mapfile -t sources < <(find app/src/main/java "$B/gen" -name '*.java' -print | sort)
java -jar "$ECJ" -1.8 -nowarn -proc:none -cp "$SDK_PLATFORM" -d "$B/classes" "${sources[@]}"
mapfile -t classes < <(find "$B/classes" -name '*.class' -print | sort)
"$SDK_TOOLS/d8" --min-api 26 --lib "$SDK_PLATFORM" --output "$B/dex" "${classes[@]}"
cp "$B/resources.apk" "$B/unaligned.apk"
(cd "$B/dex" && zip -q "$B/unaligned.apk" classes.dex)
"$SDK_TOOLS/zipalign" -f -P 16 4 "$B/unaligned.apk" "$B/app-release-unsigned.apk"
java -jar "$ECJ" -17 -nowarn -proc:none -d "$B/route-test" app/src/main/java/com/n1t0s/ntshub/Routes.java tests/RoutesTest.java
java -cp "$B/route-test" com.n1t0s.ntshub.RoutesTest
echo "$B/app-release-unsigned.apk"
