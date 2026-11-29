#!/usr/bin/env python3
"""Minimal MEGA file-link downloader: API via curl, AES via openssl CLI.
Usage: mega_dl.py <file_id> <key_b64url> <out_path>
"""
import base64
import json
import struct
import subprocess
import sys


def b64url_decode(s):
    s = s.replace("-", "+").replace("_", "/")
    s += "=" * (-len(s) % 4)
    return base64.b64decode(s)


def curl(args, inp=None):
    return subprocess.run(["curl", "-s"] + args, input=inp,
                          capture_output=True, check=True).stdout


def main():
    fid, key_b64, out_path = sys.argv[1], sys.argv[2], sys.argv[3]
    body = json.dumps([{"a": "g", "g": 1, "p": fid}]).encode()
    resp = json.loads(curl(["-X", "POST", "--data-binary", "@-",
                            "https://g.api.mega.co.nz/cs?id=0"], inp=body))
    info = resp[0]
    if isinstance(info, int):
        raise RuntimeError(f"mega api error {info}")
    url, size = info["g"], info["s"]
    print(f"size={size} at={info.get('at', '')[:40]}...")
    key = b64url_decode(key_b64)
    k = struct.unpack(">8I", key[:32])
    fkey = struct.pack(">4I", k[0] ^ k[4], k[1] ^ k[5], k[2] ^ k[6], k[3] ^ k[7])
    nonce = struct.pack(">2I", k[4], k[5])
    # attributes (filename) — AES-128-CBC, iv=0
    try:
        at_enc = b64url_decode(info["at"])
        open("/tmp/mega_at.bin", "wb").write(at_enc)
        dec = subprocess.run(["openssl", "enc", "-d", "-aes-128-cbc",
                              "-K", fkey.hex(), "-iv", "00" * 16, "-nopad",
                              "-in", "/tmp/mega_at.bin"],
                             capture_output=True, check=True).stdout
        print("attrs:", dec[:120])
    except Exception as e:
        print("attr decrypt failed:", e)
    enc_path = out_path + ".enc"
    with open(enc_path, "wb") as f:
        f.write(curl(["-L", url]))
    iv = (nonce + b"\x00" * 8).hex()
    subprocess.run(["openssl", "enc", "-d", "-aes-128-ctr",
                    "-K", fkey.hex(), "-iv", iv,
                    "-in", enc_path, "-out", out_path], check=True)
    print(f"wrote {out_path}")


if __name__ == "__main__":
    main()
