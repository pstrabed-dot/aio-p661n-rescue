#!/usr/bin/env python3
"""List filenames inside a (possibly solid) 7z stored on MEGA, by range-reading
and decrypting only the signature header + next header (stdlib lzma for the
encoded header stream). Usage: mega_7z_list.py <file_id> <key_b64url>
"""
import lzma
import struct
import sys

from mega_zip import MegaFile


class Reader:
    def __init__(self, buf):
        self.b = buf
        self.p = 0

    def byte(self):
        v = self.b[self.p]
        self.p += 1
        return v

    def bytes(self, n):
        v = self.b[self.p:self.p + n]
        self.p += n
        return v

    def u64(self):
        # 7z variable-length number
        first = self.byte()
        mask = 0x80
        val = 0
        for i in range(8):
            if first & mask == 0:
                val |= (first & (mask - 1)) << (8 * i)
                return val
            val |= self.byte() << (8 * i)
            mask >>= 1
        return val


def _skip_crc_block(r, count):
    # AllDefined=1: a digest for EVERY item follows inline.
    # AllDefined=0: a bool vector (ceil(count/8) bytes) selects which items
    # have digests; only the set bits' digests follow.
    alldef = r.byte()
    if alldef:
        r.bytes(4 * count)
    else:
        nbytes = (count + 7) // 8
        vec = r.bytes(nbytes)
        nset = sum(bin(b).count("1") for b in vec)
        r.bytes(4 * nset)


def parse_streams_info(r, mf=None, base_off=0):
    """Parse StreamsInfo; return (pack_pos, folders) where each folder has
    coders [(id, props)], unpack size and pack size."""
    pack_pos = 0
    num_folders = 0
    pack_sizes = []
    folders = []
    while True:
        if r.p >= len(r.b):
            break
        t = r.byte()
        if t == 0x00:  # kEnd of StreamsInfo
            break
        if t == 0x06:  # kPackInfo
            pack_pos = r.u64()
            num_folders = r.u64()
            ext = r.byte()
            if ext not in (0, 1):
                # some writers place kSize where External=0 would be read;
                # treat the byte as the first property tag instead
                props = [ext]
            else:
                if ext:
                    raise RuntimeError("external folders unsupported")
                props = []
            while True:
                pt = props.pop(0) if props else r.byte()
                if pt == 0x00:
                    break
                if pt == 0x09:  # kSize
                    pack_sizes = [r.u64() for _ in range(num_folders)]
                elif pt == 0x0A:  # kCRC
                    _skip_crc_block(r, num_folders)
                else:
                    raise RuntimeError(f"pack info prop {pt:#x}")
        elif t == 0x07:  # kUnpackInfo
            if r.byte() != 0x0B:  # kFolder
                raise RuntimeError("expected kFolder")
            nfolders = r.u64()
            ext = r.byte()
            if ext:
                raise RuntimeError("external folders unsupported")
            folders = []
            for _ in range(nfolders):
                num_coders = r.u64()
                coders = []
                total_out = 0
                for _ in range(num_coders):
                    flag = r.byte()
                    cid = r.bytes(flag & 0x0F)
                    nin, nout = 1, 1
                    if flag & 0x10:
                        nin = r.u64()
                        nout = r.u64()
                    props = r.bytes(r.u64()) if flag & 0x20 else b""
                    coders.append((cid, props))
                    total_out += nout
                for _ in range(max(0, total_out - 1)):
                    r.u64()  # bind pairs
                folders.append({"coders": coders, "unpack": 0, "pack": 0,
                                  "out_streams": total_out})
            if r.byte() != 0x0C:  # kCodersUnpackSize
                raise RuntimeError("expected kCodersUnpackSize")
            for f in folders:
                for _ in range(f["out_streams"]):
                    f["unpack"] = r.u64()
            nt = r.byte()
            if nt == 0x0A:  # kCRC
                _skip_crc_block(r, nfolders)
                nt = r.byte()
                if nt != 0x00:
                    r.bytes(4)  # stray folder CRC seen in the wild
                    nt = r.byte()
            if nt != 0x00:
                raise RuntimeError("expected kEnd after UnpackInfo")
            for i, f in enumerate(folders):
                if i < len(pack_sizes):
                    f["pack"] = pack_sizes[i]
        elif t == 0x08:  # kSubStreamsInfo
            while True:
                st = r.byte()
                if st == 0x00:
                    break
                if st == 0x0A:  # kCRC
                    n = sum(f.get("substreams", 1) for f in folders)
                    _skip_crc_block(r, n)
                elif st == 0x0D:  # kNumUnpackStream
                    for f in folders:
                        f["substreams"] = r.u64()
                elif st == 0x09:  # kSize
                    for f in folders:
                        for _ in range(f.get("substreams", 1) - 1):
                            r.u64()
                else:
                    raise RuntimeError(f"substream prop {st:#x}")
        else:
            raise RuntimeError(f"streams info prop {t:#x}")
    return pack_pos, folders


def decode_header_stream(mf, sig_next_off):
    """The next header may be encoded; if so decode and return the real header."""
    # next header starts at 32 + sig_next_off (relative to after signature header)
    first = mf.read_range(32 + sig_next_off, 32 + sig_next_off)
    if first == b"\x01":  # kHeader, unencoded — caller handles by re-reading raw
        return None
    # encoded header: 0x17 then StreamsInfo describing the header stream,
    # whose packed data sits right after the signature header (offset 32).
    # We need its total size: parse incrementally with a generous window.
    window = mf.read_range(32 + sig_next_off, 32 + sig_next_off + 4095)
    r = Reader(window)
    if r.byte() != 0x17:
        raise RuntimeError("next header is neither plain nor encoded")
    pack_pos, folders = parse_streams_info(r)
    hdr_len = r.p  # bytes consumed by encoded-header description
    if len(folders) != 1:
        raise RuntimeError(f"encoded header folders={len(folders)}")
    f = folders[0]
    packed = mf.read_range(32 + pack_pos, 32 + pack_pos + f["pack"] - 1)
    cid, props = f["coders"][0]
    if cid == b"\x03\x01\x01":  # LZMA1 (no EOS marker in 7z; size is known)
        lc = props[0] % 9
        lp = (props[0] // 9) % 5
        pb = (props[0] // 45)
        ds = struct.unpack("<I", props[1:5])[0]
        filt = [{"id": lzma.FILTER_LZMA1, "dict_size": ds, "lc": lc, "lp": lp, "pb": pb}]
        d = lzma.LZMADecompressor(format=lzma.FORMAT_RAW, filters=filt)
        dec = d.decompress(packed, f["unpack"])
    elif cid == b"\x21":  # LZMA2
        filt = [{"id": lzma.FILTER_LZMA2, "dict_size": 1 << ((props[0] >> 1) + 12) if props[0] != 40 else 0xFFFFFFFF}]
        d = lzma.LZMADecompressor(format=lzma.FORMAT_RAW, filters=filt)
        dec = d.decompress(packed, f["unpack"])
    elif cid == b"\x00":  # Copy
        dec = packed
    else:
        raise RuntimeError(f"header coder {cid.hex()} unsupported")
    return dec


def list_names(header):
    r = Reader(header)
    names = []
    if r.byte() != 0x01:
        raise RuntimeError("decoded header doesn't start with kHeader")
    while True:
        t = r.byte()
        if t == 0x00:
            break
        if t == 0x04:  # kMainStreamsInfo
            parse_streams_info(r)
        elif t == 0x05:  # kFilesInfo
            num_files = r.u64()
            while True:
                pt = r.byte()
                if pt == 0x00:
                    break
                size = r.u64()
                if pt == 0x11:  # kName
                    ext = r.byte()
                    if ext:
                        raise RuntimeError("external names unsupported")
                    raw = r.bytes(size - 1)
                    parts = raw.decode("utf-16-le").split("\x00")
                    names = [p for p in parts if p]
                else:
                    r.bytes(size)
        else:
            raise RuntimeError(f"header prop {t:#x}")
    return names


def main():
    mf = MegaFile(sys.argv[1], sys.argv[2])
    print(f"file: {mf.name} size={mf.size}")
    sig = mf.read_range(0, 31)
    if sig[:6] != b"7z\xbc\xaf\x27\x1c":
        raise RuntimeError("not a 7z")
    next_off, next_size = struct.unpack_from("<QQ", sig, 12)
    print(f"next header: off={next_off} size={next_size}")
    dec = decode_header_stream(mf, next_off)
    if dec is None:
        raw = mf.read_range(32 + next_off, 32 + next_off + next_size - 1)
        names = list_names(raw)
    else:
        names = list_names(dec)
    print(f"{len(names)} files")
    for n in names:
        print("  ", n)


if __name__ == "__main__":
    main()
