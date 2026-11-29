#!/usr/bin/env python3
"""Remote ZIP reader over HTTP Range (via curl): list entries, extract one entry
without downloading the whole archive."""
import struct
import subprocess
import sys
import zlib


def fetch_range(url, start, end):
    """Inclusive range fetch; returns bytes."""
    out = subprocess.run(
        ["curl", "-s", "-L", "-r", f"{start}-{end}", url],
        capture_output=True, check=True).stdout
    if len(out) != end - start + 1:
        raise RuntimeError(f"range {start}-{end}: got {len(out)} bytes, expected {end - start + 1}")
    return out


def total_size(url):
    hdr = subprocess.run(
        ["curl", "-s", "-D", "-", "-o", "/dev/null", "-r", "0-0", url],
        capture_output=True, check=True).stdout.decode("latin1")
    for line in hdr.splitlines():
        if line.lower().startswith("content-range:"):
            return int(line.rsplit("/", 1)[1])
    raise RuntimeError("no Content-Range header")


def read_central_directory(url, size):
    tail_len = min(size, 1 << 20)
    tail = fetch_range(url, size - tail_len, size - 1)
    eocd_at = tail.rfind(b"PK\x05\x06")
    if eocd_at == -1:
        raise RuntimeError("EOCD not found in last 1MiB")
    eocd = tail[eocd_at:eocd_at + 22]
    _, _, _, _, n_entries, cd_size, cd_off, _ = struct.unpack("<IHHHHIIH", eocd)
    if cd_off == 0xFFFFFFFF or cd_size == 0xFFFFFFFF or n_entries == 0xFFFF:
        # ZIP64: locator is the 20 bytes immediately before the classic EOCD
        loc_at = eocd_at - 20
        if tail[loc_at:loc_at + 4] != b"PK\x06\x07":
            raise RuntimeError("ZIP64 locator missing")
        _, _, off64, _ = struct.unpack_from("<IIQI", tail, loc_at)
        rec = fetch_range(url, off64, off64 + 55)
        if rec[:4] != b"PK\x06\x06":
            raise RuntimeError("ZIP64 EOCD missing")
        (_, _sz, _vm, _vn, _d, _cd, n_disk, n_entries, cd_size, cd_off) = \
            struct.unpack_from("<IQHHIIQQQQ", rec, 0)
    if cd_off >= size - tail_len:
        cd = tail[cd_off - (size - tail_len):cd_off - (size - tail_len) + cd_size]
    else:
        cd = fetch_range(url, cd_off, cd_off + cd_size - 1)
    entries = []
    p = 0
    for _ in range(n_entries):
        sig, = struct.unpack_from("<I", cd, p)
        if sig != 0x02014B50:
            raise RuntimeError(f"bad CD sig at {p}: {sig:#x}")
        (vmade, vneed, flags, method, mtime, mdate, crc, csize, usize,
         nlen, elen, clen, disk, iattr, xattr, lhoff) = struct.unpack_from("<6H3I5H2I", cd, p + 4)
        name = cd[p + 46:p + 46 + nlen].decode("utf-8", "replace")
        # ZIP64 extra field (tag 0x0001): values for fields holding 0xFFFFFFFF,
        # in order usize, csize, lhoff, disk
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
                        "usize": usize, "crc": crc, "lhoff": lhoff, "flags": flags})
        p += 46 + nlen + elen + clen
    return entries


def extract_entry(url, entry, dest):
    lh = fetch_range(url, entry["lhoff"], entry["lhoff"] + 29)
    sig, = struct.unpack_from("<I", lh, 0)
    if sig != 0x04034B50:
        raise RuntimeError("bad local header sig")
    nlen, elen = struct.unpack_from("<2H", lh, 26)
    data_start = entry["lhoff"] + 30 + nlen + elen
    raw = fetch_range(url, data_start, data_start + entry["csize"] - 1)
    if entry["method"] == 0:
        data = raw
    elif entry["method"] == 8:
        data = zlib.decompress(raw, -15)
    else:
        raise RuntimeError(f"unsupported method {entry['method']}")
    if len(data) != entry["usize"]:
        raise RuntimeError(f"size mismatch: {len(data)} vs {entry['usize']}")
    if zlib.crc32(data) & 0xFFFFFFFF != entry["crc"]:
        raise RuntimeError("CRC mismatch")
    with open(dest, "wb") as f:
        f.write(data)
    return len(data)


def main():
    url = sys.argv[1]
    size = total_size(url)
    print(f"total size: {size}")
    entries = read_central_directory(url, size)
    print(f"{len(entries)} entries")
    for e in entries:
        print(f"  [{e['method']}] c={e['csize']:>12} u={e['usize']:>12} {e['name']}")
    if len(sys.argv) > 3 and sys.argv[2] == "extract":
        want = sys.argv[3]
        dest = sys.argv[4]
        for e in entries:
            if want in e["name"]:
                n = extract_entry(url, e, dest)
                print(f"extracted {e['name']} -> {dest} ({n} bytes, CRC ok)")
                return
        print(f"no entry matching {want!r}")
        sys.exit(1)


if __name__ == "__main__":
    main()
