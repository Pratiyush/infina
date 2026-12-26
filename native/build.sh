#!/bin/bash
# Build PRoot and its loader for Android arm64 from pinned source.
# Output goes to jniLibs because Android only lets an app execute files shipped in its APK.
set -euo pipefail
cd "$(dirname "$0")"
PROOT_REV=1a33994c295631264d272c705bc60e81a58f272e
TALLOC=talloc-2.6.0
TALLOC_SHA=26e4cfaaf37ef924b453079fcc08ef5deb612caf6579b11fe29ebedd6f60d93d
NDK="${ANDROID_NDK_HOME:-$HOME/Library/Android/sdk/ndk/28.2.13676358}"
BIN=$(echo "$NDK"/toolchains/llvm/prebuilt/*/bin)
OUT="$PWD/../app/src/main/jniLibs/arm64-v8a"
mkdir -p build/tools "$OUT"
[ -d build/proot ] || git clone -q https://github.com/termux/proot build/proot
git -C build/proot checkout -q "$PROOT_REV"
[ -f build/$TALLOC.tgz ] || curl -fsSL "https://www.samba.org/ftp/talloc/$TALLOC.tar.gz" -o build/$TALLOC.tgz
echo "$TALLOC_SHA  build/$TALLOC.tgz" | shasum -a 256 -c -
[ -d build/$TALLOC ] || tar xzf build/$TALLOC.tgz -C build
ln -sf "$BIN/llvm-readelf" build/tools/readelf
export PATH="$PWD/build/tools:$PATH"
CC="$BIN/aarch64-linux-android30-clang"
"$CC" -O2 -fPIC -Italloc-shim -Ibuild/$TALLOC -c build/$TALLOC/talloc.c -o build/talloc.o
"$BIN/llvm-ar" rcs build/libtalloc.a build/talloc.o
make -C build/proot/src distclean >/dev/null 2>&1 || true
make -C build/proot/src -j8 CC="$CC" STRIP="$BIN/llvm-strip" OBJCOPY="$BIN/llvm-objcopy" OBJDUMP="$BIN/llvm-objdump" \
  HAS_LOADER_32BIT= PROOT_UNBUNDLE_LOADER=/nonexistent \
  CPPFLAGS="-D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE -I. -I$PWD/build/proot/src/ -I$PWD/build/$TALLOC -DARG_MAX=131072" \
  LDFLAGS="-L$PWD/build -ltalloc -Wl,-z,noexecstack -Wl,-z,max-page-size=16384" proot
"$BIN/llvm-strip" -o "$OUT/libproot.so" build/proot/src/proot
"$BIN/llvm-strip" -o "$OUT/libproot-loader.so" build/proot/src/loader/loader
"$BIN/llvm-readelf" -lW "$OUT/libproot.so" "$OUT/libproot-loader.so" | grep -E 'File|LOAD|Entry'
ls -l "$OUT"
