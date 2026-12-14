#!/usr/bin/env python3
"""gen_assets.py — hasilkan assets.c (data tertanam) untuk AIO BROM PC.

Memakai tiga biner asli:
  MT6833_2.bin                 DA klasik AllInOne (SHA fd05df0a...)
  MT6833_2-PAIR-KAMAKIRI.bin   kontainer pasangan Kamakiri2 (SHA ca053daf...)
  mt6833_payload.bin           payload Kamakiri2 612 byte (SHA 92159054...)

Pakai:
  python pc/build/gen_assets.py --dir <folder berisi 3 file> --out pc/build/assets.c
"""

import argparse
import hashlib
import os
import sys

ASSETS = [
    ("asset_da_classic", "MT6833_2.bin", 771152,
     "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02"),
    ("asset_da_pair", "MT6833_2-PAIR-KAMAKIRI.bin", 771152,
     "ca053daf6c8bf899c2cc25d6b2c83b936d04605fd60381e12faae30048c2b208"),
    ("asset_payload", "mt6833_payload.bin", 612,
     "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03"),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=".")
    ap.add_argument("--out", default="pc/build/assets.c")
    a = ap.parse_args()

    lines = ['/* Dibuat otomatis oleh pc/build/gen_assets.py - jangan diedit tangan. */',
             '#include "aio.h"', ""]
    for name, fname, want_len, want_sha in ASSETS:
        path = os.path.join(a.dir, fname)
        if not os.path.exists(path):
            print(f"TIDAK ADA: {path}", file=sys.stderr)
            return 2
        data = open(path, "rb").read()
        sha = hashlib.sha256(data).hexdigest()
        if len(data) != want_len or sha != want_sha:
            print(f"PIN TIDAK COCOK: {fname}\n  dapat {len(data)} byte SHA {sha}\n"
                  f"  harus {want_len} byte SHA {want_sha}", file=sys.stderr)
            return 3
        print(f"{fname}: {len(data)} byte OK")
        lines.append(f"const unsigned char {name}[] = {{")
        row = []
        for i, b in enumerate(data):
            row.append(f"0x{b:02X}")
            if len(row) == 20:
                lines.append(",".join(row) + ",")
                row = []
        if row:
            lines.append(",".join(row) + ",")
        lines.append("};")
        lines.append(f"const unsigned int {name}_len = {len(data)}u;")
        lines.append("")
    os.makedirs(os.path.dirname(a.out) or ".", exist_ok=True)
    with open(a.out, "w") as f:
        f.write("\n".join(lines) + "\n")
    print(f"Ditulis: {a.out} ({os.path.getsize(a.out):,} byte)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
