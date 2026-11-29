#!/usr/bin/env python3
"""Range-read a ZIP stored on MEGA: decrypt only the needed byte ranges
(AES-128-CTR is seekable) to list entries and extract a single entry.
Usage: mega_zip.py <file_id> <key_b64url> [extract <substr> <dest>]
"""
import base64
import json
import struct
import subprocess
import sys
import zlib


def b64url_decode(s):
    s = s.replace("-", "+").replace("_", "/")
    s += "=" * (-len(s) % 4)
    return base64.b64decode(s)


def curl(args, inp=None):
    return subprocess.run(["curl", "-s"] + args, input=inp,
                          capture_output=True, check=True).stdout


class MegaFile:
    def __init__(self, fid, key_b64):
        body = json.dumps([{"a": "g", "g": 1, "p": fid}]).encode()
        resp = json.loads(curl(["-X", "POST", "--data-binary", "@-",
                                "https://g.api.mega.co.nz/cs?id=0"], inp=body))
        info = resp[0]
        if isinstance(info, int):
            raise RuntimeError(f"mega api error {info}")
        self.url = info["g"]
        self.size = info["s"]
        key = b64url_decode(key_b64)
        k = struct.unpack(">8I", key[:32])
        self.fkey = struct.pack(">4I", k[0] ^ k[4], k[1] ^ k[5], k[2] ^ k[6], k[3] ^ k[7])
        self.nonce = struct.pack(">2I", k[4], k[5])
        self.name = None
        try:
            at = b64url_decode(info["at"])
            open("/tmp/mega_at2.bin", "wb").write(at)
            dec = subprocess.run(["openssl", "enc", "-d", "-aes-128-cbc",
                                  "-K", self.fkey.hex(), "-iv", "00" * 16, "-nopad",
                                  "-in", "/tmp/mega_at2.bin"],
                                 capture_output=True, check=True).stdout
            js = dec[4:dec.index(b"\x00")] if b"\x00" in dec else dec[4:]
            self.name = json.loads(js).get("n")
        except Exception as e:
            print("attr parse failed:", e, file=sys.stderr)

    def read_range(self, start, end):
        """Inclusive decrypted range read."""
        astart = start - (start % 16)
        aend = end if end % 16 == 15 else end + (15 - end % 16)
        raw = curl(["-L", "-r", f"{astart}-{aend}", self.url])
        expected = min(aend, self.size - 1) - astart + 1
        if len(raw) != expected:
            raise RuntimeError(f"range {astart}-{aend}: got {len(raw)}, expected {expected}")
        open("/tmp/mega_rng.enc", "wb").write(raw)
        iv = (self.nonce + struct.pack(">Q", astart // 16)).hex()
        dec = subprocess.run(["openssl", "enc", "-d", "-aes-128-ctr",
                              "-K", self.fkey.hex(), "-iv", iv,
                              "-in", "/tmp/mega_rng.enc"],
                             capture_output=True, check=True).stdout
        off = start - astart
        return dec[off:off + (end - start + 1)]


def read_cd(mf):
    size = mf.size
    tail_len = min(size, 1 << 20)
    tail = mf.read_range(size - tail_len, size - 1)
    eocd_at = tail.rfind(b"PK\x05\x06")
    if eocd_at == -1:
        raise RuntimeError("EOCD not found (not a zip?)")
    _, _, _, _, n_entries, cd_size, cd_off, _ = struct.unpack_from("<IHHHHIIH", tail, eocd_at)
    if cd_off == 0xFFFFFFFF or cd_size == 0xFFFFFFFF:
        loc = tail[eocd_at - 20:eocd_at]
        _, _, off64, _ = struct.unpack("<IIQI", loc)
        rec = mf.read_range(off64, off64 + 55)
        (_, _s, _vm, _vn, _d, _cd, _nd, n_entries, cd_size, cd_off) = \
            struct.unpack_from("<IQHHIIQQQQ", rec, 0)
    cd = mf.read_range(cd_off, cd_off + cd_size - 1)
    entries = []
    p = 0
    for _ in range(n_entries):
        sig, = struct.unpack_from("<I", cd, p)
        if sig != 0x02014B50:
            raise RuntimeError(f"bad CD sig at {p}")
        (vmade, vneed, flags, method, mtime, mdate, crc, csize, usize,
         nlen, elen, clen, disk, iattr, xattr, lhoff) = struct.unpack_from("<6H3I5H2I", cd, p + 4)
        name = cd[p + 46:p + 46 + nlen].decode("utf-8", "replace")
        extra = cd[p + 46 + nlen:p + 46 + nlen + elen]
        q = 0
        while q + 4 <= len(extra):
            tag, tlen = struct.unpack_from("<HH", extra, q)
            if tag == 0x0001:
                vals = list(struct.unpack_from(f"<{tlen // 8}Q", extra, q + 4))
                if usize == 0xFFFFFFFF:
                    usize = vals.pop(0)
                if csize == 0xFFFFFFFF:
                    csize = vals.pop(0)
                if lhoff == 0xFFFFFFFF:
                    lhoff = vals.pop(0)
                break
            q += 4 + tlen
        entries.append({"name": name, "method": method, "csize": csize,
                        "usize": usize, "crc": crc, "lhoff": lhoff})
        p += 46 + nlen + elen + clen
    return entries


def extract(mf, entry, dest):
    lh = mf.read_range(entry["lhoff"], entry["lhoff"] + 29)
    if struct.unpack_from("<I", lh, 0)[0] != 0x04034B50:
        raise RuntimeError("bad local header")
    nlen, elen = struct.unpack_from("<2H", lh, 26)
    start = entry["lhoff"] + 30 + nlen + elen
    raw = mf.read_range(start, start + entry["csize"] - 1)
    if entry["method"] == 0:
        data = raw
    elif entry["method"] == 8:
        data = zlib.decompress(raw, -15)
    else:
        raise RuntimeError(f"method {entry['method']} unsupported")
    if len(data) != entry["usize"] or (zlib.crc32(data) & 0xFFFFFFFF) != entry["crc"]:
        raise RuntimeError("size/crc mismatch")
    open(dest, "wb").write(data)
    return len(data)


def main():
    mf = MegaFile(sys.argv[1], sys.argv[2])
    print(f"file: {mf.name} size={mf.size}")
    entries = read_cd(mf)
    print(f"{len(entries)} entries")
    for e in entries:
        print(f"  [{e['method']}] c={e['csize']:>12} u={e['usize']:>12} {e['name']}")
    if len(sys.argv) > 5 and sys.argv[3] == "extract":
        for e in entries:
            if sys.argv[4] in e["name"]:
                n = extract(mf, e, sys.argv[5])
                print(f"extracted {e['name']} -> {sys.argv[5]} ({n} bytes, CRC ok)")
                return
        print("no matching entry")
        sys.exit(1)


if __name__ == "__main__":
    main()
