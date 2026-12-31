#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TINYASR_DIR="$ROOT_DIR/third_party/tinyasr"
OUT_DIR="$ROOT_DIR/app/src/main/cpp/tinyasr"
NDK_DIR="${ANDROID_NDK_HOME:-/opt/android-sdk/ndk/27.3.13750724}"
NDK_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"

export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android26-clang"
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$NDK_BIN/x86_64-linux-android26-clang"

cd "$TINYASR_DIR"
cargo build --release --features c-api --target aarch64-linux-android
cargo build --release --features c-api --target x86_64-linux-android

mkdir -p "$OUT_DIR/include" "$OUT_DIR/libs/arm64-v8a" "$OUT_DIR/libs/x86_64"
cp "$TINYASR_DIR/include/tinyasr.h" "$OUT_DIR/include/"
cp "$TINYASR_DIR/include/tinylid.h" "$OUT_DIR/include/"
cp "$TINYASR_DIR/target/aarch64-linux-android/release/libtinyasr.a" "$OUT_DIR/libs/arm64-v8a/"
cp "$TINYASR_DIR/target/x86_64-linux-android/release/libtinyasr.a" "$OUT_DIR/libs/x86_64/"

echo "Done! Libraries copied to $OUT_DIR"
