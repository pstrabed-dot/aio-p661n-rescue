#!/usr/bin/env python3
"""Static PyInstaller CArchive lister/extractor. Does NOT execute anything."""
import struct, sys, os, zlib, hashlib

path = sys.argv[1]; outdir = sys.argv[2]
data = open(path, 'rb').read()
MAGIC = b'MEI\x0c\x0b\x0a\x0b\x0e'
pos = data.rfind(MAGIC)
assert pos != -1, 'no PyInstaller cookie'
# cookie: magic 8, pkglen 4, tocpos 4, toclen 4, pyver 4, pylib 64 (all BE)
pkglen, tocpos, toclen, pyver = struct.unpack('>IIII', data[pos+8:pos+24])
pylib = data[pos+24:pos+24+64].split(b'\x00')[0].decode('ascii', 'replace')
pkgstart = pos + 88 - pkglen  # cookie is 88 bytes, at end of package
print(f'cookie@{pos:#x} pkglen={pkglen} pkgstart={pkgstart:#x} tocpos={tocpos} toclen={toclen} pyver={pyver} pylib={pylib}')
toc = data[pkgstart+tocpos: pkgstart+tocpos+toclen]
entries = []
p = 0
while p < len(toc):
    esz, = struct.unpack('>I', toc[p:p+4])
    eoff, clen, ulen = struct.unpack('>III', toc[p+4:p+16])
    cflag = toc[p+16]; typ = chr(toc[p+17])
    name = toc[p+18:p+esz].split(b'\x00')[0].decode('utf-8', 'replace')
    entries.append((name, eoff, clen, ulen, cflag, typ))
    p += esz
print(f'{len(entries)} TOC entries')
os.makedirs(outdir, exist_ok=True)
for name, eoff, clen, ulen, cflag, typ in entries:
    raw = data[pkgstart+eoff: pkgstart+eoff+clen]
    if cflag:
        try: raw = zlib.decompress(raw)
        except Exception as ex: print('DECOMPRESS FAIL', name, ex); continue
    dest = os.path.join(outdir, name.replace('\\', '/'))
    os.makedirs(os.path.dirname(dest), exist_ok=True) if os.path.dirname(dest) else None
    with open(dest, 'wb') as f: f.write(raw)
    print(f'{typ} {ulen:>10} sha256={hashlib.sha256(raw).hexdigest()[:16]}… {name}')
