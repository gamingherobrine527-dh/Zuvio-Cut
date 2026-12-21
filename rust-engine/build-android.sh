#!/usr/bin/env bash
set -euo pipefail

# Builds `libzuvio_rust_engine.so` for all Android ABIs and places the binaries
# into `app/src/main/jniLibs/` so AGP packages them automatically.
#
# Prerequisites:
#   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
#   cargo install cargo-ndk
#   export ANDROID_NDK_HOME=/path/to/android-ndk

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="${SCRIPT_DIR}/../app/src/main/jniLibs"
FEATURES="${1:-}"

cd "${SCRIPT_DIR}"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "Error: cargo-ndk is required. Install with: cargo install cargo-ndk" >&2
  exit 1
fi

mkdir -p "${OUT_DIR}"

if [[ -n "${FEATURES}" ]]; then
  echo "Building zuvio_rust_engine with features: ${FEATURES}"
  cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "${OUT_DIR}" build --release --features "${FEATURES}"
else
  echo "Building zuvio_rust_engine (default CPU + JNI backend)..."
  cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "${OUT_DIR}" build --release
fi

echo "Done. Native libraries placed under ${OUT_DIR}"
