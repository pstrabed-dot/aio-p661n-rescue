#!/usr/bin/env python3
"""Modulus-membership test for MTK DA files — replicates the v1310 inverse-hunt method.

- Keyring: 46 moduli from mtkclient sla_keys.py + 1 from Penumbra keys.rs = 47.
- Patterns per modulus: BE / LE / word-swap byte encodings of the full modulus.
- Also tests for OUR DA2's embedded modulus (tecno.auth modulus, MT6833_2.bin @0xB9AB8)
  in all 3 encodings (same-key-reuse test).
- Parses AllInOne DA containers (mtkclient daconfig format) to map regions and
  report which region a hit lives in.
Usage: test_da.py <file> [more files...]
"""
import hashlib
import re
import struct
import sys

MTKCLIENT_KEYS = "/home/hatch/workspace/rea-cases/mtkclient/mtkclient/Library/Auth/sla_keys.py"
PENUMBRA_KEYS = "/home/hatch/workspace/rea-cases/penumbra/src/core/src/auth/keys.rs"
OUR_DA = "/home/hatch/workspace/rea-cases/da-diablosat/MT6833_2.bin"
OUR_MOD_FILE_OFF = 0xB9AB8  # DA2-relative 0x646C4


def load_keyring():
    keys = []  # (label, n_int)
    src = open(MTKCLIENT_KEYS).read()
    # strip comment lines so commented hex strings don't confuse the parser
    lines = [ln for ln in src.splitlines() if not ln.lstrip().startswith("#")]
    body = "\n".join(lines)
    blocks = body.split("SlaKey(")[1:]
    for blk in blocks:
        mv = re.search(r'vendor\s*=\s*"([^"]*)"', blk)
        mn = re.search(r'name\s*=\s*"([^"]*)"', blk)
        m = re.search(r'\bn\s*=\s*(0x[0-9a-fA-F]+|\d{50,}|"[0-9a-fA-F]{100,}")', blk)
        if not m:
            print(f"WARN: no n parsed in block vendor={mv.group(1) if mv else '?'}", file=sys.stderr)
            continue
        raw = m.group(1)
        if raw.startswith('"'):
            n = int(raw.strip('"'), 16)
        elif raw.startswith("0x"):
            n = int(raw, 16)
        else:
            n = int(raw)
        label = f"{mv.group(1) if mv else '?'}:{mn.group(1) if mn else ''}"
        keys.append((label, n))
    psrc = open(PENUMBRA_KEYS).read()
    pm = re.search(r'n:\s*"([0-9a-f]{100,})"', psrc)
    if pm:
        keys.append(("Penumbra:Motorola ODMs", int(pm.group(1), 16)))
    return keys


def patterns(n):
    L = (n.bit_length() + 7) // 8
    be = n.to_bytes(L, "big")
    le = be[::-1]
    ws = b"".join(be[i:i + 4][::-1] for i in range(0, L, 4))
    return {"BE": be, "LE": le, "WS": ws}


def parse_container(data):
    """Return list of entries: dicts with hw_code and regions, or None."""
    if len(data) < 0x70:
        return None
    count = struct.unpack_from("<I", data, 0x68)[0]
    if count < 1 or count > 64:
        return None
    # old vs new entry stride
    stride = 0xDC
    if len(data) >= 0x6C + 0xD8 + 2 and data[0x6C + 0xD8:0x6C + 0xD8 + 2] == b"\xDA\xDA":
        stride = 0xD8
    entries = []
    for i in range(count):
        base = 0x6C + i * stride
        if base + 0x18 > len(data):
            return None
        magic, hw, sub, hwver, swver = struct.unpack_from("<5H", data, base)
        idx, rcnt = struct.unpack_from("<2H", data, base + 0x10)
        regions = []
        ok = True
        for r in range(rcnt):
            roff = base + 0x14 + r * 20
            if roff + 20 > len(data):
                ok = False
                break
            buf, ln, addr, off, sig = struct.unpack_from("<5I", data, roff)
            # m_buf is the region's file offset (mtkclient xflash_lib.py:963-973);
            # the 4th field (m_start_offset) is not used for slicing.
            regions.append({"buf": buf, "len": ln, "addr": addr, "off": buf, "sig": sig})
        if not ok or rcnt == 0 or rcnt > 16:
            return None
        entries.append({"hw": hw, "sub": sub, "hwver": hwver, "swver": swver,
                        "region_index": idx, "regions": regions})
    return entries


def identity_strings(data):
    out = []
    for m in re.finditer(rb"20\d\d[-/.]\d\d[-/.]\d\d", data):
        s = data[max(0, m.start() - 30):m.end() + 30]
        out.append((m.start(), s))
        if len(out) >= 4:
            break
    return out


def analyze(path, keyring_pats, our_pats):
    data = open(path, "rb").read()
    print(f"=== {path}")
    print(f"    size={len(data)} sha256={hashlib.sha256(data).hexdigest()}")
    entries = parse_container(data)
    region_map = []  # (start, end, label)
    if entries:
        print(f"    container: {len(entries)} DA entries")
        for ei, e in enumerate(entries):
            print(f"    entry[{ei}] hw=0x{e['hw']:04x} sub=0x{e['sub']:04x} hwver=0x{e['hwver']:04x} swver=0x{e['swver']:04x} regions={len(e['regions'])}")
            for ri, r in enumerate(e["regions"]):
                lbl = f"e{ei}r{ri}(addr=0x{r['addr']:08x},len={r['len']},sig={r['sig']})"
                region_map.append((r["off"], r["off"] + r["len"], lbl))
                print(f"      region[{ri}] off={r['off']} len={r['len']} addr=0x{r['addr']:08x} sig={r['sig']}")
    else:
        print("    not an AllInOne container (standalone file) — whole file searched")
    for off, s in identity_strings(data):
        print(f"    date-ish @{off}: {s!r}")
    hits = 0
    for label, pats in keyring_pats:
        for enc, pat in pats.items():
            start = 0
            while True:
                i = data.find(pat, start)
                if i == -1:
                    break
                reg = next((lbl for a, b, lbl in region_map if a <= i < b), "outside-regions")
                print(f"    KEYRING HIT: {label} enc={enc} fileoff=0x{i:x} region={reg}")
                hits += 1
                start = i + 1
    if hits == 0:
        print("    keyring: NO MATCH")
    ohits = 0
    for enc, pat in our_pats.items():
        start = 0
        while True:
            i = data.find(pat, start)
            if i == -1:
                break
            reg = next((lbl for a, b, lbl in region_map if a <= i < b), "outside-regions")
            print(f"    OUR-MODULUS HIT: enc={enc} fileoff=0x{i:x} region={reg}")
            ohits += 1
            start = i + 1
    if ohits == 0:
        print("    our-modulus: absent")
    print()


def main():
    keys = load_keyring()
    print(f"keyring loaded: {len(keys)} moduli", file=sys.stderr)
    assert len(keys) == 47, f"expected 47 moduli, got {len(keys)}"
    keyring_pats = [(label, patterns(n)) for label, n in keys]
    our_data = open(OUR_DA, "rb").read()
    our_mod = our_data[OUR_MOD_FILE_OFF:OUR_MOD_FILE_OFF + 256]
    our_n = int.from_bytes(our_mod, "big")
    our_pats = patterns(our_n)
    for p in sys.argv[1:]:
        analyze(p, keyring_pats, our_pats)


if __name__ == "__main__":
    main()
