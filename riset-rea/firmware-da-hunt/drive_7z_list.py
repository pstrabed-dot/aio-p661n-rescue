#!/usr/bin/env python3
"""List filenames inside a 7z hosted over plain HTTP (Range-capable),
reusing the 7z header parser from mega_7z_list with an unencrypted reader.
Usage: drive_7z_list.py <url>
"""
import struct
import subprocess
import sys

import mega_7z_list as m7


class HttpFile:
    def __init__(self, url):
        self.url = url
        out = subprocess.run(["curl", "-sL", "-r", "0-0", "-o", "/dev/null",
                              "-w", "%{http_code} %{size_download}", url],
                             capture_output=True, check=True).stdout.decode()
        # total size via a ranged HEAD-like probe: request byte 0 and read
        # Content-Range from a header dump instead
        hdr = subprocess.run(["curl", "-sIL", url], capture_output=True,
                             check=True).stdout.decode(errors="replace")
        self.size = None
        for line in hdr.splitlines():
            if line.lower().startswith("content-length:"):
                self.size = int(line.split(":", 1)[1].strip())
        if self.size is None:
            raise RuntimeError("no content-length")
        self.name = url

    def read_range(self, start, end):
        raw = subprocess.run(["curl", "-sL", "-r", f"{start}-{end}", self.url],
                             capture_output=True, check=True).stdout
        return raw


def main():
    hf = HttpFile(sys.argv[1])
    print(f"size={hf.size}")
    sig = hf.read_range(0, 31)
    if sig[:6] != b"7z\xbc\xaf\x27\x1c":
        raise RuntimeError("not a 7z")
    next_off, next_size = struct.unpack_from("<QQ", sig, 12)
    print(f"next header: off={next_off} size={next_size} end={32 + next_off + next_size}")
    dec = m7.decode_header_stream(hf, next_off)
    if dec is None:
        raw = hf.read_range(32 + next_off, 32 + next_off + next_size - 1)
        names = m7.list_names(raw)
    else:
        names = m7.list_names(dec)
    print(f"{len(names)} files")
    for n in names:
        print("  ", n)


if __name__ == "__main__":
    main()
