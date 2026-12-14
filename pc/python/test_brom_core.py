"""Uji offline brom_core pakai perangkat BROM palsu.
Jalan: python test_brom_core.py
"""
import hashlib
import os
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from brom_core import BromClient, extract_da1, check_da_file, classify

BASE = os.path.dirname(os.path.abspath(__file__))
logs = []
log = logs.append


class FakeBrom:
    """Meniru jawaban perangkat untuk urutan yang dipakai aplikasi."""

    def __init__(self, stage="BROM"):
        self.stage = stage
        self.rx = bytearray()
        self.timeout = 2
        self.state = "handshake_pre" if stage == "PRELOADER" else "handshake"
        self.hs_idx = 0
        self.da_params = []
        self.da_left = 0
        self.written = bytearray()

    @property
    def in_waiting(self):
        return len(self.rx)

    def reset_input_buffer(self):
        self.rx.clear()

    def read(self, n):
        out = bytes(self.rx[:n])
        del self.rx[:n]
        return out

    def write(self, data):
        self.written += data
        if self.state == "handshake_pre":
            assert data == b"\xa0", data
            self.state = "handshake"
            return len(data)
        if self.state == "handshake":
            assert len(data) == 1
            self.rx.append((~data[0]) & 0xFF)
            self.hs_idx += 1
            if self.hs_idx == 4:
                self.state = "cmd"
            return 1
        if self.state == "cmd":
            cmd = data[0]
            self.rx.append(cmd)  # gema perintah identik
            if cmd == 0xFD:
                self.rx += struct.pack(">HH", 0x0989, 0)
            elif cmd == 0xD8:
                self.rx += struct.pack(">IH", 0x00000005, 0)
            elif cmd in (0xE7, 0xE1):
                payload = bytes(range(16))
                self.rx += struct.pack(">I", len(payload)) + payload
                self.rx += struct.pack("<H", 0)
            elif cmd == 0xD1:
                self.state = "read32_params"
                self.da_params = []
            elif cmd == 0xD7:
                self.state = "da_params"
                self.da_params = []
            elif cmd == 0xD5:
                self.state = "jump_addr"
            else:
                raise AssertionError("perintah tak dikenal 0x%02X" % cmd)
            return len(data)
        if self.state in ("read32_params", "da_params"):
            assert len(data) == 4
            self.rx += data  # gema parameter
            self.da_params.append(struct.unpack(">I", data)[0])
            need = 2 if self.state == "read32_params" else 3
            if len(self.da_params) == need:
                if self.state == "read32_params":
                    self.rx += struct.pack(">H", 0)
                    self.rx += struct.pack(">I", 0x22000064)
                    self.rx += struct.pack(">H", 0)
                    self.state = "cmd"
                else:
                    self.rx += struct.pack("<H", 0)  # status parameter LE
                    self.da_left = self.da_params[1]
                    self.state = "da_data"
            return len(data)
        if self.state == "da_data":
            self.da_left -= len(data)
            if self.da_left == 0:
                self.rx += struct.pack("<HH", 0x1234, 0)
                self.state = "cmd"
            elif self.da_left < 0:
                raise AssertionError("data DA kelebihan")
            return len(data)
        if self.state == "jump_addr":
            assert len(data) == 4
            self.rx += data                     # gema alamat BE
            self.rx += struct.pack(">H", 0)     # status ekor BE
            self.rx.append(0xC0)                # sinkron DA
            self.state = "cmd"
            return len(data)
        raise AssertionError("state tak dikenal " + self.state)


def main():
    passed = 0

    def check(name, cond):
        nonlocal passed
        assert cond, "GAGAL: " + name
        passed += 1
        print("PASS", name)

    check("classify BROM", classify(0x0E8D, 0x0003) == "BROM")
    check("classify preloader", classify(0x0E8D, 0x2000) == "PRELOADER")

    with open(os.path.join(BASE, "MT6833_2.bin"), "rb") as f:
        da = f.read()
    ok, sha = check_da_file(da)
    check("DA lolos pin hash", ok)
    ext = extract_da1(da)
    check("ekstrak DA1 ada", ext is not None)
    check("DA1 offset 14812", ext["offset"] == 14812)
    check("DA1 panjang 334360", ext["length"] == 334360)
    check("DA1 addr 0x200000", ext["addr"] == 0x200000)
    check("DA1 sig 256", ext["sig_len"] == 256)
    check("DA1 entri HW 0x6833", ext["entry_hw_code"] == 0x6833)
    check("DA1 sha oracle df464021",
          hashlib.sha256(ext["bytes"]).hexdigest().startswith("df464021"))

    for stage in ("BROM", "PRELOADER"):
        fake = FakeBrom(stage)
        c = BromClient(fake, log)
        check(stage + " handshake", c.handshake(stage))
        hw, cfg = c.run_read_only()
        check(stage + " hw MT6833", hw == (0x0989, 0))
        check(stage + " config SBC+DAA", cfg == (0x5, 0))
        check(stage + " send_da", c.send_da(da))
        check(stage + " send_da sekali saja", not c.send_da(da))
        check(stage + " jump PROVEN", c.jump_da() == "PROVEN")
        check(stage + " sinkron 0xC0", c.consume_da_sync(1.0) == 0xC0)

    # Gerbang: DA salah hash ditolak sebelum byte apa pun terkirim.
    fake = FakeBrom("BROM")
    c = BromClient(fake, log)
    c.hw_code = 0x0989
    before = len(fake.written)
    check("DA hash salah ditolak", not c.send_da(b"MTK_DOWNLOAD_AGENT" + b"\0" * 100))
    check("tidak ada byte terkirim saat ditolak", len(fake.written) == before)

    # Gerbang: HW belum terbukti -> ditolak.
    fake = FakeBrom("BROM")
    c = BromClient(fake, log)
    check("HW belum terbukti ditolak", not c.send_da(da))
    check("tidak ada byte terkirim (HW)", len(fake.written) == 0)

    print("\n%d PASS / 0 FAIL" % passed)


if __name__ == "__main__":
    main()
