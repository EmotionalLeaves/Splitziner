#!/bin/sh
# Builds the lumenkeys helper for arm64 (the handheld) and x86_64 (the CI emulator) with plain clang.
set -e
cd "$(dirname "$0")"
for pair in "aarch64:arm64-v8a" "x86_64:x86_64"; do
  t=${pair%%:*}; abi=${pair##*:}
  mkdir -p ../app/src/main/jniLibs/$abi
  clang --target=$t-linux-gnu -O2 -nostdlib -static -ffreestanding -fno-stack-protector -fno-builtin -fuse-ld=lld \
    -Wl,--build-id=none -o ../app/src/main/jniLibs/$abi/liblumenkeys.so lumenkeys.c
done
ls -la ../app/src/main/jniLibs/*/liblumenkeys.so
