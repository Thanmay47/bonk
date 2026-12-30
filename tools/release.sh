#!/bin/sh
# Builds the signed APK people install, in dist/.
#
# Gradle puts bonk's speed profile where the Play Store looks for it. Phones that install the APK directly look in
# assets/art-profile instead, and without a profile there they run bonk uncompiled until some night on the charger.
# So this adds a second copy, then aligns and signs the APK again.
set -eu
cd "$(dirname "$0")/.."
sdk=$(sed -n 's/^sdk.dir=//p' local.properties)
build_tools=$(ls -d "$sdk"/build-tools/* | sort -V | tail -1)
profgen=$(ls -d "$sdk"/cmdline-tools/*/bin/profgen | sort -V | tail -1)
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT

./gradlew -q :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk "$work/in.apk"
"$profgen" bin app/build/intermediates/combined_art_profile/release/compileReleaseArtProfile/baseline-prof.txt \
    --apk "$work/in.apk" --profile-format v0_1_5_s --output "$work/baseline.prof" --output-meta "$work/baseline.profm"
mkdir -p "$work/assets/art-profile"
mv "$work/baseline.prof" "$work/assets/art-profile/"
(cd "$work" && zip -q -0 -X in.apk assets/art-profile/baseline.prof)

version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
mkdir -p dist
"$build_tools/zipalign" -f -P 16 4 "$work/in.apk" "$work/out.apk"
key() { sed -n "s/^$1=//p" keystore/signing.properties; }
STORE_PASSWORD=$(key storePassword) "$build_tools/apksigner" sign --ks "$(key storeFile)" --ks-key-alias "$(key keyAlias)" \
    --ks-pass env:STORE_PASSWORD --v4-signing-enabled false --out "dist/bonk-$version.apk" "$work/out.apk"
"$build_tools/apksigner" verify "dist/bonk-$version.apk"
ls -l "dist/bonk-$version.apk"
