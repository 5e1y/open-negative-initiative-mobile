#!/usr/bin/env bash
# Builds oni-mobile-ffi, the engine for phones, into android/app/src/main/jniLibs, the C++ runtime LibRaw needs linked
# in, then regenerates the Kotlin bindings. `--ship` optimises it whole, minutes slower: for the APK that is published.
# Needs cargo-ndk; ONI_RS names the Rust repository, else a sibling.
set -euo pipefail

here=$(cd "$(dirname "$0")/.." && pwd)
. "$here/scripts/android-env.sh"
rs=${ONI_RS:-$here/../open-negative-initiative-rs}
profile=app
[ "${1:-}" = --ship ] && profile=phone
abi=arm64-v8a
target=aarch64-linux-android
libs="$here/android/app/src/main/jniLibs/$abi"
host=$(ls "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt")
tools="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$host"

# The output goes to a log, its end printed on a failure: a build says 400 lines and one matters.
log=$here/android/build/native.log
mkdir -p "$(dirname "$log")"
exec 3>&1 >"$log" 2>&1
trap 'code=$?; if [ $code -ne 0 ]; then { grep -E "^error" -A12 "$log" || tail -30 "$log"; } | head -80 >&3; echo "FAILED, $log" >&3; fi' EXIT

rustup target add "$target"
cd "$rs"
# A cloud container's first build, laid ahead by `scripts/cloud-setup`.
[ -e target ] || [ -n "${CARGO_TARGET_DIR:-}" ] || [ ! -d /opt/oni/target ] || ln -s /opt/oni/target target
# The platform is the app's minSdk: the library may call nothing newer than the phones it installs on.
cargo ndk -t "$abi" --platform 30 -o "$here/android/app/src/main/jniLibs" build -p oni-mobile-ffi --profile "$profile"
# Unoptimised, the generator is built in half the time and answers at once.
(cd tools/uniffi-bindgen && cargo run -q -- \
    generate --library "$libs/liboni_mobile_ffi.so" --language kotlin --no-format \
    --out-dir "$here/android/app/src/main/java")
# A phone carries the code alone: the bindings above read the names, and a crash's addresses are read against the whole.
mkdir -p "$here/android/build/symbols"
cp "$libs/liboni_mobile_ffi.so" "$here/android/build/symbols/"
"$tools/bin/llvm-strip" --strip-unneeded "$libs/liboni_mobile_ffi.so"
rm -f "$libs/libc++_shared.so"
# An engine whose LibRaw still calls the shared C++ runtime opens on no phone without it beside.
if "$tools/bin/llvm-readelf" -d "$libs/liboni_mobile_ffi.so" | grep -q 'libc++_shared'; then
    cp "$tools/sysroot/usr/lib/$target/libc++_shared.so" "$libs/"
fi
echo "Built $libs/liboni_mobile_ffi.so, $(($(wc -c <"$libs/liboni_mobile_ffi.so") / 1000000)) MB, $log" >&3
