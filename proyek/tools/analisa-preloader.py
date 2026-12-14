#!/usr/bin/env python3
"""
analisa-preloader.py — cari alamat register BROM/usbdl di dump preloader (offline).

Dipakai setelah baca-preloader.py menghasilkan preloader-p661n.bin.
Tidak menyentuh perangkat sama sekali.

Yang dicari:
  - konstanta magic usbdl BROM: 0x444C0000 (little & big endian)
  - kandidat register BOOT_MISC: 0x10002030, 0x10002050, dan pola 0x10002xxx lain
  - string yang relevan: usbdl, boot_misc, meta, brom

Contoh:
    python analisa-preloader.py preloader-p661n.bin
"""

import struct
import sys

MAGIC = 0x444C0000
LE = struct.pack("<I", MAGIC)   # 00 00 4C 44
BE = struct.pack(">I", MAGIC)   # 44 4C 00 00


def find_all(data, needle):
    out = []
    start = 0
    while True:
        i = data.find(needle, start)
        if i < 0:
            return out
        out.append(i)
        start = i + 1


def hexdump(data, off, before=32, after=96):
    lo = max(0, off - before)
    hi = min(len(data), off + after)
    lines = []
    for row in range(lo - (lo % 16), hi, 16):
        chunk = data[row:row + 16]
        hexpart = " ".join(f"{b:02X}" for b in chunk)
        asciipart = "".join(chr(b) if 32 <= b < 127 else "." for b in chunk)
        mark = " <== " if row <= off < row + 16 else "     "
        lines.append(f"  {row:08X}  {hexpart:<47}  {asciipart}{mark}")
    return "\n".join(lines)


def main():
    if len(sys.argv) < 2:
        print("pakai: python analisa-preloader.py <dump.bin>")
        return 1
    path = sys.argv[1]
    with open(path, "rb") as f:
        data = f.read()
    print(f"File: {path} ({len(data):,} byte)")

    hits = []
    for label, needle in (("LE", LE), ("BE", BE)):
        for off in find_all(data, needle):
            hits.append((off, label))
    hits.sort()

    print(f"\n== magic 0x{MAGIC:08X} (usbdl BROM): {len(hits)} temuan ==")
    for off, label in hits[:20]:
        print(f"\n  offset 0x{off:X} ({label})")
        print(hexdump(data, off))

    print("\n== kandidat konstanta register 0x10002xxx (little-endian) ==")
    found = {}
    for off in range(0, len(data) - 4):
        v = int.from_bytes(data[off:off + 4], "little")
        if 0x10002000 <= v <= 0x10002FFF:
            found.setdefault(v, []).append(off)
    if not found:
        print("  tidak ada")
    for v in sorted(found):
        offs = ", ".join(f"0x{o:X}" for o in found[v][:8])
        print(f"  0x{v:08X}  di {offs}")

    print("\n== string relevan ==")
    for kw in (b"usbdl", b"boot_misc", b"BOOT_MISC", b"meta", b"brom", b"BROM"):
        offs = find_all(data, kw)
        if offs:
            shown = ", ".join(f"0x{o:X}" for o in offs[:10])
            print(f"  {kw.decode(errors='replace'):10s} {len(offs)}x  {shown}")

    print("\nSelesai. Tempelkan keluaran ini ke chat; vonis dibuat dari sini, bukan tebakan.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
