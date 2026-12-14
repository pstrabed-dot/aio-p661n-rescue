#!/usr/bin/env python3
"""
baca-preloader.py — dump preloader P661N lewat READ32 (BACA-SAJA).

Apa yang dilakukan skrip ini:
  1. Buka port MediaTek, handshake mode preloader (PID 0x2000).
  2. Baca 64 KB di 0x00200000 (alamat preloader di SRAM pada MTK).
  3. Cari pola header 4D 4D 4D 01 38 00 00 00, ambil panjang di +0x20,
     lalu baca sisanya.
  4. Simpan ke file, cetak SHA-256.

Algoritma ini sama dengan mtkclient
(mtk_da_handler.dump_preloader_ram), bukan tebakan alamat.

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

BASE = 0x00200000
HEAD_SIZE = 0x10000
PATTERN = bytes.fromhex("4D4D4D0138000000")
MAX_LENGTH = 0x800000


def to_bytes(vals):
    return b"".join(int(v).to_bytes(4, "little") for v in vals)


def read_range(mtk, addr, length, chunk=512, label=""):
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
        if label and (pos % (64 * 1024) < max(len(vals) * 4, 1) or pos >= length):
            print(f"  {label}{pos:,} / {length:,} byte", flush=True)
    return bytes(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="preloader-p661n.bin")
    ap.add_argument("--length", default=None,
                    help="batas panjang (hex). Default: dari header")
    ap.add_argument("--probe-only", action="store_true",
                    help="hanya baca 64 KB pertama, tidak dump penuh")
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

    print(f"== Membaca 64 KB di 0x{BASE:08X} (baca-saja) ==")
    head = read_range(mtk, BASE, HEAD_SIZE, chunk=HEAD_SIZE)
    if len(head) != HEAD_SIZE:
        print(f"GAGAL: hanya {len(head):,} dari {HEAD_SIZE:,} byte terbaca.")
        return 3

    idx = -1
    start = 0
    while True:
        idx = head.find(PATTERN, start)
        if idx < 0:
            break
        if idx + 0x24 <= len(head):
            break
        start = idx + 1

    if idx < 0:
        print("Pola header preloader tidak ditemukan di 64 KB pertama.")
        print("Tidak ada yang ditulis ke perangkat. Kirim log ini; kandidat "
              "alamat akan disesuaikan dari data, bukan ditebak.")
        return 4

    length = int.from_bytes(head[idx + 0x20:idx + 0x24], "little")
    print(f"Header ditemukan di offset 0x{idx:X}; panjang 0x{length:X} ({length:,} byte).")
    if length < 0x1000 or length > MAX_LENGTH:
        print("Panjang tidak masuk akal. Berhenti; tidak ada yang ditulis.")
        return 5
    if args.length:
        cap = int(args.length, 16)
        length = min(length, cap)
        print(f"Batas dari --length: 0x{length:X}")

    # 64 KB pertama sudah memuat bagian dari idx sampai akhir head.
    data = bytearray(head[idx:])
    if len(data) > length:
        del data[length:]

    if args.probe_only:
        print(f"Probe saja. {len(data):,} byte terbaca, tidak disimpan.")
        return 0

    remaining = length - len(data)
    if remaining > 0:
        print(f"== Membaca sisa {remaining:,} byte dari 0x{BASE + idx + len(data):08X} ==")
        rest = read_range(mtk, BASE + idx + len(data), remaining,
                          chunk=512, label="")
        data += rest

    if not data:
        print("GAGAL: tidak ada data terbaca.")
        return 6

    with open(args.out, "wb") as f:
        f.write(data)
    sha = hashlib.sha256(data).hexdigest()
    print(f"Tersimpan: {args.out} ({len(data):,} byte)")
    print(f"SHA-256: {sha}")

    name_off = data.find(b"MTK_BLOADER_INFO")
    if name_off >= 0:
        raw = bytes(data[name_off + 0x1B:name_off + 0x1B + 0x30])
        name = raw.split(b"\x00", 1)[0].decode("ascii", "replace")
        if name:
            print(f"Nama di header preloader: {name}")

    if len(data) < length:
        print(f"PERINGATAN: parsial {len(data):,} dari {length:,} byte. "
              "Kirim file + log; sisanya dicari offline.")
    print("Kirim file ini + baris SHA-256 + seluruh log ke chat.")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except KeyboardInterrupt:
        print("Dibatalkan pengguna. Tidak ada yang ditulis ke perangkat.")
        sys.exit(130)
