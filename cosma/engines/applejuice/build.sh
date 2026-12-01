#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../../.." && pwd)"
: "${ANDROID_NDK_HOME:?Use NDK r25c}"
: "${BOOST_ROOT:?Extract Boost 1.81}"
export ANDROID_NDK_ROOT="$ANDROID_NDK_HOME"
export ANDROID_NDK="$ANDROID_NDK_HOME"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-1}"
export CARGO_PROFILE_RELEASE_LTO="${CARGO_PROFILE_RELEASE_LTO:-false}"
export CARGO_PROFILE_RELEASE_CODEGEN_UNITS="${CARGO_PROFILE_RELEASE_CODEGEN_UNITS:-16}"
work="$(mktemp -d)"
git clone --branch applejuicehle "$root/cosma/engines/applejuice/source.bundle" "$work/core"
cd "$work/core"
git submodule update --init --recursive
ln -s "$BOOST_ROOT" vendor/boost
cargo ndk -t arm64-v8a --platform 23 build --locked --release --lib --no-default-features --features touchHLE_openal_soft_wrapper/static,touchHLE_libxml2_wrapper/static,sdl2/bundled
app="$root/android/app"
install -m 644 target/aarch64-linux-android/release/libtouchHLE.so "$app/jniLibs/arm64-v8a/libtouchHLE_applejuice.so"
mkdir -p "$app/src/main/assets/cosma/engines/applejuice"
cp -R LICENSE touchHLE_fonts touchHLE_dylibs touchHLE_default_options.txt touchHLE_wallpaper.png "$app/src/main/assets/cosma/engines/applejuice/"
python3 "$root/cosma/engines/applejuice/register.py" "$app"
