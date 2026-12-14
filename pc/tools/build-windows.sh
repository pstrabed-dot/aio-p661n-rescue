#!/usr/bin/env bash
# Build AIO BROM PC (Windows x64) dari source C.
#
# Pakai:
#   ./pc/tools/build-windows.sh /folder/berisi/3-aset
#
# Folder aset wajib berisi:
#   MT6833_2.bin               771152 byte  SHA fd05df0a...
#   MT6833_2-PAIR-KAMAKIRI.bin 771152 byte  SHA ca053daf...
#   mt6833_payload.bin              612 byte  SHA 92159054...
#
# Hasil: pc/build/AIO-BROM-PC.exe
# Butuh: python3 + x86_64-w64-mingw32-gcc (gcc-mingw-w64-x86-64).

set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
ASSETS="${1:-}"
if [ -z "$ASSETS" ] || [ ! -d "$ASSETS" ]; then
    echo "pakai: $0 /folder/berisi/3-aset" >&2
    exit 2
fi

for f in MT6833_2.bin MT6833_2-PAIR-KAMAKIRI.bin mt6833_payload.bin; do
    if [ ! -f "$ASSETS/$f" ]; then
        echo "TIDAK ADA: $ASSETS/$f" >&2
        exit 3
    fi
done

OUT="$ROOT/pc/build"
mkdir -p "$OUT"
python3 "$HERE/gen_assets.py" --dir "$ASSETS" --out "$OUT/assets.c"

CC="${CC:-x86_64-w64-mingw32-gcc}"
"$CC" -O2 -mwindows -I "$ROOT/pc/src" \
    -o "$OUT/AIO-BROM-PC.exe" \
    "$ROOT/pc/src/main.c" \
    "$ROOT/pc/src/dapatch.c" \
    "$ROOT/pc/src/dasession.c" \
    "$ROOT/pc/src/offline.c" \
    "$OUT/assets.c" \
    -lcomdlg32 -lsetupapi -lwinusb -luser32 -lgdi32 -lkernel32

ls -l "$OUT/AIO-BROM-PC.exe"
sha256sum "$OUT/AIO-BROM-PC.exe"
echo "Selesai: $OUT/AIO-BROM-PC.exe"
