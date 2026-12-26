#!/usr/bin/env bash
set -eo pipefail
cd "$(dirname "$0")/.."
source env.sh
umask 077
dir="${TAIKO_SIGNING_DIR:-$TAIKO_TOOLS/signing}"
signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
if [[ "${1:-}" == --init ]]; then
    if [[ -e "$dir/pass" || -e "$dir/release.p12" ]]; then
        echo "已有签名材料，停止初始化" >&2
        exit 1
    fi
    mkdir -p "$dir"
    openssl rand -hex 32 > "$dir/pass"
    keytool -genkeypair -storetype PKCS12 -keystore "$dir/release.p12" -alias taiko \
        -keyalg RSA -keysize 3072 -validity 15000 -storepass:file "$dir/pass" -dname "CN=Taiko Android"
fi
[[ -s "$dir/release.p12" && -s "$dir/pass" ]] || { echo "请恢复原签名材料。仅全新项目使用 --init" >&2; exit 1; }
./gradlew --offline :app:assembleDevice :app:assembleRelease
out=app/build/outputs/taiko
mkdir -p "$out"
"$signer" sign --ks "$dir/release.p12" --ks-key-alias taiko --ks-pass "file:$dir/pass" --out "$out/Taiko.apk" app/build/outputs/apk/release/app-release-unsigned.apk
cp app/build/outputs/apk/device/app-device.apk "$out/Taiko-device.apk"
for apk in "$out"/*.apk; do
    "$signer" verify --verbose "$apk"
done
(cd "$out" && sha256sum *.apk > SHA256SUMS)
