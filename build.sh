#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$SDK" ]] || { echo "Install Android SDK Platform 36 and Build Tools 36.0.0; set ANDROID_HOME."; exit 1; }
if [[ -x ./gradlew ]]; then GRADLE=./gradlew; else GRADLE=gradle; fi
"$GRADLE" --no-daemon :app:assembleRelease
BT="$SDK/build-tools/36.0.0"
VERSION="$(awk -F"'" '/^[[:space:]]*versionName / { print $2; exit }' app/build.gradle)"
[[ -n "$VERSION" ]] || { echo "Cannot determine app version."; exit 1; }
mkdir -p dist .signing
KEY="${GROCERYBRAIN_SIGNING_KEY:-.signing/debug.keystore}"
if [[ ! -f "$KEY" ]]; then keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias grocerybrain -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=GroceryBrain debug, O=Local Development, C=US' >/dev/null; fi
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias grocerybrain --ks-pass pass:android --key-pass pass:android --out "dist/GroceryBrain-v${VERSION}.apk" app/build/outputs/apk/release/app-release-unsigned.apk
"$BT/apksigner" verify --verbose --print-certs "dist/GroceryBrain-v${VERSION}.apk"
