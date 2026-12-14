#!/usr/bin/env python3
"""
baca-preloader.py — dump preloader P661N lewat READ32 (BACA-SAJA).

Apa yang dilakukan skrip ini:
  1. Buka port MediaTek, handshake mode preloader (PID 0x2000).
  2. READ32 beberapa alamat kandidat untuk mencari header preloader (magic 0x58881688).
  3. Baca isi preloader dari RAM, simpan ke file, cetak SHA-256.

Apa yang TIDAK dilakukan skrip ini:
  - Tidak mengirim DA (SEND_DA), tidak JUMP_DA.
  - Tidak menulis apa pun ke perangkat (tidak ada WRITE32/WRITE16).
  - Tidak crash, tidak reset, tidak erase, tidak sentuh partisi.

Butuh: Python 3 + mtkclient (pip install mtkclient / repo bkerler/mtkclient).
Jalankan dari PC, HP dalam mode preloader (colok tanpa tombol).

Contoh:
    python baca-preloader.py
    python baca-preloader.py --out preloader-p661n.bin --length 0x60000

Catatan jujur: skrip ini BELUM pernah dijalankan ke perangkat (tidak ada unit di
mesin penulis). Karena hanya membaca, kegagalan paling buruk = handshake gagal
atau timeout; tidak ada perubahan permanen.
"""

import argparse
import hashlib
import logging
import sys
import time

MAGIC = 0x58881688          # header preloader MTK
CANDIDATES = [0x200000, 0x400000, 0x40001000, 0x201000]


def to_bytes(vals):
    return b"".join(int(v).to_bytes(4, "little") for v in vals)


def read_range(mtk, addr, length, chunk=512):
    out = bytearray()
    pos = 0
    while pos < length:
        n = min(chunk // 4, (length - pos) // 4)
        if n <= 0:
            break
        vals = mtk.preloader.read32(addr + pos, n)
        if not vals:
            print(f"  [berhenti] tidak ada balasan di 0x{addr + pos:X}")
            break
        out += to_bytes(vals)
        pos += len(vals) * 4
        if pos % (64 * 1024) == 0 or pos >= length:
            print(f"  {pos:,} / {length:,} byte", flush=True)
    return bytes(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="preloader-p661n.bin")
    ap.add_argument("--addr", default=None, help="alamat awal (hex). Default: cari otomatis")
    ap.add_argument("--length", default=None, help="panjang (hex). Default: dari header, maks 2 MB")
    ap.add_argument("--probe-only", action="store_true", help="hanya cek header, tidak dump")
    args = ap.parse_args()

    from mtkclient.config.mtk_config import MtkConfig
    from mtkclient.Library.mtk_class import Mtk

    logging.basicConfig(level=logging.INFO, format="%(message)s")
    cfg = MtkConfig(loglevel=logging.INFO)
    print("== Menunggu preloader (PID 0x2000). Jangan tekan tombol apa pun. ==")
    mtk = Mtk(config=cfg, loglevel=logging.INFO)
    if not mtk.preloader.init():
        print("GAGAL: handshake preloader tidak berhasil.")
        return 2

    hw = None
    try:
        hw = mtk.config.hwcode
    except Exception:
        pass
    print(f"Handshake OK. HW code: {hex(hw) if isinstance(hw, int) else hw}")

    addr = int(args.addr, 16) if args.addr else None
    first = None

    if addr is None:
        print("== Mencari header preloader di alamat kandidat (baca 4 dword masing-masing) ==")
        for cand in CANDIDATES:
            vals = mtk.preloader.read32(cand, 4)
            if not vals:
                print(f"  0x{cand:08X}: tidak ada balasan")
                continue
            words = [hex(int(v)) for v in vals]
            print(f"  0x{cand:08X}: {words}")
            if int(vals[0]) == MAGIC:
                addr = cand
                first = vals
                print(f"  -> header preloader ditemukan di 0x{cand:08X}")
                break

    if addr is None:
        print("Header 0x58881688 tidak ditemukan di kandidat. Tidak ada yang ditulis.")
        return 3

    if first is None:
        first = mtk.preloader.read32(addr, 4)
        if not first or int(first[0]) != MAGIC:
            print(f"0x{addr:08X} bukan header preloader. Berhenti.")
            return 3

    size_hdr = int(first[1])
    print(f"Header: magic=0x{int(first[0]):08X} size_field=0x{size_hdr:X} ({size_hdr:,})")

    length = int(args.length, 16) if args.length else min(max(size_hdr, 0x10000), 0x200000)
    print(f"== Membaca 0x{addr:X} sepanjang 0x{length:X} ({length:,} byte) ==")
    data = read_range(mtk, addr, length)
    if not data:
        print("GAGAL: tidak ada data terbaca.")
        return 4

    if args.probe_only:
        print(f"Probe saja. {len(data):,} byte terbaca, tidak disimpan.")
        return 0

    with open(args.out, "wb") as f:
        f.write(data)
    sha = hashlib.sha256(data).hexdigest()
    print(f"Tersimpan: {args.out} ({len(data):,} byte)")
    print(f"SHA-256: {sha}")
    print("Kirim file ini + baris SHA-256 ke chat. Analisis dilakukan offline.")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except KeyboardInterrupt:
        print("Dibatalkan pengguna. Tidak ada yang ditulis ke perangkat.")
        sys.exit(130)
