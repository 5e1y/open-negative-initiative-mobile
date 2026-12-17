#!/usr/bin/env bash
# Builds oni-mobile-ffi, the engine for phones, into android/app/src/main/jniLibs beside the C++ runtime LibRaw
# needs, then regenerates the Kotlin bindings. Needs cargo-ndk and an NDK in ANDROID_NDK_HOME; ONI_RS names the
# Rust repository, else a sibling.
set -euo pipefail

here=$(cd "$(dirname "$0")/.." && pwd)
rs=${ONI_RS:-$here/../open-negative-initiative-rs}
abi=arm64-v8a
target=aarch64-linux-android
libs="$here/android/app/src/main/jniLibs/$abi"
host=$(ls "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt")
tools="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$host"

rustup target add "$target"
cd "$rs"
# The platform is the app's minSdk: the library may call nothing newer than the phones it installs on.
cargo ndk -t "$abi" --platform 30 -o "$here/android/app/src/main/jniLibs" build -p oni-mobile-ffi --release
# The release profile keeps debug info for the desktop's traces; a phone carries 40 MB, not 250.
"$tools/bin/llvm-strip" --strip-debug "$libs/liboni_mobile_ffi.so"
cp "$tools/sysroot/usr/lib/$target/libc++_shared.so" "$libs/"
(cd tools/uniffi-bindgen && cargo run --release -q -- \
    generate --library "$libs/liboni_mobile_ffi.so" --language kotlin --no-format \
    --out-dir "$here/android/app/src/main/java")
echo "Built $libs/liboni_mobile_ffi.so"
