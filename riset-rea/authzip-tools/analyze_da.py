#!/usr/bin/env python3
"""Static AllInOne DA container parser + modulus search. Read-only analysis."""
import hashlib, struct, sys, os

def sha(b): return hashlib.sha256(b).hexdigest()

def parse_container(data):
    """Return list of DA entries per mtkclient daconfig format, or None."""
    if len(data) < 0x70: return None
    hdr = data[:0x68]
    count = struct.unpack('<I', data[0x68:0x6C])[0]
    if count == 0 or count > 512: return None
    # entry size detection
    old = data[0x6C+0xD8:0x6C+0xD8+2] == b'\xDA\xDA'
    esz = 0xD8 if old else 0xDC
    entries = []
    for i in range(count):
        off = 0x6C + i*esz
        e = data[off:off+esz]
        if len(e) < 0x14: break
        magic, hw, sub, hwv = struct.unpack('<HHHH', e[0:8])
        if old:
            swv = None; pagesize, = struct.unpack('<H', e[8:10])
            eri, erc = struct.unpack('<HH', e[12:16]); roff = 16
        else:
            swv, = struct.unpack('<H', e[8:10])
            pagesize, = struct.unpack('<H', e[12:14])
            eri, erc = struct.unpack('<HH', e[16:20]); roff = 20
        regions = []
        for r in range(erc):
            rb = e[roff+r*20: roff+r*20+20]
            if len(rb) < 20: break
            buf, ln, addr, soff, sig = struct.unpack('<IIIII', rb)
            regions.append(dict(buf=buf, len=ln, addr=addr, startoff=soff, sig=sig))
        entries.append(dict(idx=i, magic=magic, hw=hw, sub=sub, hwv=hwv, swv=swv,
                            pagesize=pagesize, eri=eri, regions=regions))
    return dict(count=count, v6=b'MTK_DA_v6' in hdr, old=old, entries=entries,
                hdr_ascii=hdr.decode('ascii', 'replace').strip('\x00 '))

def region_bytes(data, reg):
    return data[reg["buf"]:reg["buf"]+reg["len"]]

# ---- reference patterns ----
ref = open(os.path.expanduser('~/workspace/rea-cases/da-diablosat/MT6833_2.bin'),'rb').read()
print('REF MT6833_2.bin sha256', sha(ref), 'len', len(ref))
c = parse_container(ref)
print('REF container:', {k: c[k] for k in ('count','v6','old','hdr_ascii')})
for e in c['entries']:
    print('  entry hw=%04x sub=%04x hwv=%04x swv=%s regions=%s' % (e['hw'], e['sub'], e['hwv'], e['swv'],
          [(hex(r['addr']), r['len'], r['buf'], r['sig']) for r in e['regions']]))
da2 = region_bytes(ref, c['entries'][0]['regions'][2])
print('REF DA2 region sha256', sha(da2), 'len', len(da2))
sla_mod = da2[0x4FF38:0x4FF38+256]
tec_mod = da2[0x646C4:0x646C4+256]
print('SLA modulus sha256', sha(sla_mod), '(expect 4f1ef5b4d4009da1...)')
print('TEC modulus sha256', sha(tec_mod), '(expect 0d14f0d6...)')
auth = open(os.path.expanduser('~/workspace/rea-cases/da-diablosat/tecno.auth'),'rb').read()
print('tecno.auth sha256', sha(auth), 'len', len(auth),
      '| tec_mod found in tecno.auth at', auth.find(tec_mod),
      '| sla_mod found in tecno.auth at', auth.find(sla_mod))
pats = {'SLA_mod': sla_mod, 'SLA_mod_rev': sla_mod[::-1],
        'TEC_mod': tec_mod, 'TEC_mod_rev': tec_mod[::-1]}

def modsearch(blob, label):
    hits = []
    for name, p in pats.items():
        i = blob.find(p)
        if i != -1: hits.append(f'{name}@{i:#x}')
    print(f'  modulus search [{label}]:', hits if hits else 'NO HIT')
    return hits

# ---- target DA files ----
base = os.path.expanduser('~/workspace/rea-cases/authzip-tools/ext-spft/SP_Flash_Tool_Modified_Version_With_Auth_Bypass')
for fn in ['MTK_AllInOne_DA.bin','DA_PL.bin','DA_PL_CRYPTO20.bin','DA_SWSEC.bin','DA_SWSEC_CRYPTO20.bin']:
    data = open(os.path.join(base, fn),'rb').read()
    print(f'\n=== {fn} len={len(data)} sha256={sha(data)}')
    modsearch(data, fn+' whole file')
    c = parse_container(data)
    if c is None:
        print('  container parse: FAILED (not AllInOne v5 container?)')
        continue
    print('  container:', {k: c[k] for k in ('count','v6','old','hdr_ascii')})
    for e in c['entries']:
        regs = []
        for ri, r in enumerate(e['regions']):
            rb = region_bytes(data, r)
            regs.append(f'r{ri}@fileoff{r["buf"]:#x} len{r["len"]} addr{r["addr"]:#x} sig{r["sig"]} sha={sha(rb)[:16]}…')
        print(f'  entry[{e["idx"]}] hw={e["hw"]:#06x} sub={e["sub"]:#x} hwv={e["hwv"]:#x} swv={e["swv"]} ' + ' | '.join(regs))
        if e['hw'] == 0x0989:
            print('  *** MT6833 (0x989) ENTRY ***')
            for ri, r in enumerate(e['regions']):
                modsearch(region_bytes(data, r), f'{fn} hw989 region{ri}')
