#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LLAMA_JNI_DIR="${ROOT_DIR}/native/llama_jni"
LLAMA_CPP_DIR="${LLAMA_CPP_DIR:-${ROOT_DIR}/.cache/llama.cpp}"
BUILD_DIR="${ROOT_DIR}/.cache/llama_build_arm64"
OUT_DIR="${ROOT_DIR}/app/src/main/jniLibs/arm64-v8a"
ANDROID_API="${ANDROID_API:-26}"

if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
    SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
    if [[ -d "${SDK_DIR}/ndk" ]]; then
        ANDROID_NDK_HOME="$(find "${SDK_DIR}/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
    fi
fi

if [[ -z "${ANDROID_NDK_HOME:-}" || ! -d "${ANDROID_NDK_HOME}" ]]; then
    echo "ERROR: Android NDK not found. Set ANDROID_NDK_HOME or install NDK under ANDROID_HOME/ndk." >&2
    exit 1
fi

if [[ ! -d "${LLAMA_CPP_DIR}" ]]; then
    echo "==> Cloning official llama.cpp..."
    mkdir -p "$(dirname "${LLAMA_CPP_DIR}")"
    git clone --depth 1 https://github.com/ggml-org/llama.cpp "${LLAMA_CPP_DIR}"
fi

HOST_TAG="linux-x86_64"
if [[ "$(uname -s)" == "Darwin" ]]; then
    HOST_TAG="darwin-x86_64"
fi
STRIP="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/${HOST_TAG}/bin/llvm-strip"

echo "==> Configuring llama.cpp + JNI for arm64-v8a (API ${ANDROID_API})..."
cmake -S "${LLAMA_JNI_DIR}" -B "${BUILD_DIR}" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${ANDROID_NDK_HOME}/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a \
    -DANDROID_PLATFORM="android-${ANDROID_API}" \
    -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release \
    -DLLAMA_CPP_DIR="${LLAMA_CPP_DIR}"

echo "==> Building libllama_jni.so..."
cmake --build "${BUILD_DIR}" --target llama_jni --parallel "$(nproc)"

mkdir -p "${OUT_DIR}"
cp "${BUILD_DIR}/libllama_jni.so" "${OUT_DIR}/libllama_jni.so"
"${STRIP}" --strip-unneeded "${OUT_DIR}/libllama_jni.so"

echo "==> Built native llama.cpp library:"
ls -lh "${OUT_DIR}/libllama_jni.so"
file "${OUT_DIR}/libllama_jni.so" || true
