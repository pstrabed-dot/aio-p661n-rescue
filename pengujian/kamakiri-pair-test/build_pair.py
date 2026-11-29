import hashlib, sys

SRC = "/home/hatch/workspace/rea-cases/da-diablosat/MT6833_2.bin"
RE  = "/home/hatch/workspace/rea-cases/da2-sla-re/work"
OUT = "/tmp/kamakiri-pair"

DA1_OFF, DA1_LEN = 14812, 334360
DA2_OFF, DA2_LEN = 349172, 421980
SIG = 256
NOSIG = DA2_LEN - SIG          # 421724
SLOT = 243520                  # DA1-region offset of hash slot
PATCH_OFF = 0x10A4C
PATCH_BYTES = bytes([0x00, 0x20, 0x70, 0x47])
AR_CONST = bytes([0x53, 0x00, 0x02, 0xC0])   # LE 0xC0020053
AR_OFFS = [0x9394, 0x48EBC]

def sha(b): return hashlib.sha256(b).hexdigest()
def fail(msg):
    print("STOP:", msg); sys.exit(1)

container = open(SRC, "rb").read()
assert len(container) == 771152, len(container)
assert sha(container) == "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02"

da1 = container[DA1_OFF:DA1_OFF+DA1_LEN]
da2 = container[DA2_OFF:DA2_OFF+DA2_LEN]
da2_nosig = da2[:NOSIG]
print("DA1 region sha256 :", sha(da1), "(STATUS: df464021...)")
print("DA2 region sha256 :", sha(da2), "(STATUS: 484627c1...)")
print("DA2 nosig  sha256 :", sha(da2_nosig), "(STATUS: d9556aff...)")
assert sha(da1).startswith("df464021") and sha(da2).startswith("484627c1") and sha(da2_nosig).startswith("d9556aff")

# cross-check against RE work copies (independent extraction used by the RE)
re_da1 = open(f"{RE}/da1_region.bin","rb").read()
re_da2 = open(f"{RE}/da2_region.bin","rb").read()
re_nosig = open(f"{RE}/da2_nosig.bin","rb").read()
print("RE copies identical to container extraction:", re_da1 == da1, re_da2 == da2, re_nosig == da2_nosig)
assert re_da1 == da1 and re_da2 == da2 and re_nosig == da2_nosig

# ---- CONTROL: slot holds SHA256(stock DA2 nosig) ----
slot_stock = da1[SLOT:SLOT+32]
print("CONTROL slot == SHA256(stock DA2 nosig):", slot_stock == hashlib.sha256(da2_nosig).digest(), "| slot hex:", slot_stock.hex())
assert slot_stock == hashlib.sha256(da2_nosig).digest()
# slot tail / marker sanity (find_da_hash_v5 layout)
print("Marker 'MMU MAP: VA' at DA1 offset:", da1.find(b"MMU MAP: VA"), "(expect 243568 = slot+0x30)")
assert da1.find(b"MMU MAP: VA") == SLOT + 0x30

# ---- PRE-PATCH CHECKS ----
orig4 = da2_nosig[PATCH_OFF:PATCH_OFF+4]
print("Original 4 bytes @DA2 0x10A4C:", orig4.hex(" "), "(Ghidra listing: push {r4,r5,r6,r7,lr} + mov r6,r0)")
if orig4 != bytes([0xF0, 0xB5, 0x06, 0x46]):
    fail(f"prologue bytes {orig4.hex()} do not match RE-documented sla_verify entry (F0 B5 06 46 = push {r4,r5,r6,r7,lr} + mov r6,r0, Capstone-verified vs Ghidra listing)")
for off in AR_OFFS:
    got = da2_nosig[off:off+4]
    print(f"AR const @0x{off:X}:", got.hex(" "), "present:", got == AR_CONST)
    assert got == AR_CONST, f"AR const missing at 0x{off:X}"
# total AR occurrences in nosig (production patchAntiRollbackAll patches ALL)
occ = []
i = 0
while True:
    j = da2_nosig.find(AR_CONST, i)
    if j < 0: break
    occ.append(j); i = j + 1
print("Total 0xC0020053 occurrences in DA2 nosig:", [hex(o) for o in occ])
assert occ == AR_OFFS, "occurrence set differs from the two documented offsets"

# ---- CONSTRUCTION ----
da2p = bytearray(da2_nosig)
da2p[PATCH_OFF:PATCH_OFF+4] = PATCH_BYTES
for off in AR_OFFS:
    da2p[off:off+4] = b"\x00\x00\x00\x00"
da2p = bytes(da2p)
new_digest = hashlib.sha256(da2p).digest()
print("SHA256(patched DA2 nosig):", new_digest.hex())

da1p = bytearray(da1)
da1p[SLOT:SLOT+32] = new_digest
da1p = bytes(da1p)

newc = bytearray(container)
newc[DA1_OFF:DA1_OFF+DA1_LEN] = da1p
newc[DA2_OFF:DA2_OFF+NOSIG] = da2p
newc[DA2_OFF+NOSIG:DA2_OFF+DA2_LEN] = b"\x00" * SIG
newc = bytes(newc)
assert len(newc) == len(container)

# ---- PAIR CHECK (python replication of verifyBinding semantics) ----
slot_new = da1p[SLOT:SLOT+32]
print("PAIR slot' == SHA256(patched DA2 nosig):", slot_new == hashlib.sha256(da2p).digest())
assert slot_new == hashlib.sha256(da2p).digest()

# ---- DIFF AUDITS ----
def diff_ranges(a, b):
    idx = [i for i in range(len(a)) if a[i] != b[i]]
    return idx
d1 = diff_ranges(da1, da1p)
print(f"DA1' vs DA1: {len(d1)} differing bytes; all inside slot [{SLOT},{SLOT+32}):", all(SLOT <= i < SLOT+32 for i in d1), "; range:", (min(d1), max(d1)) if d1 else None)
assert len(d1) == 32 and all(SLOT <= i < SLOT+32 for i in d1)
d2 = diff_ranges(da2_nosig, da2p)
exp2 = set()
for o in [PATCH_OFF] + AR_OFFS: exp2.update(range(o, o+4))
# 12 patch POSITIONS written; bytes whose VALUE changes = positions where before != after.
# LE const 53 00 02 C0 -> 00 00 00 00 leaves byte+1 (already 0x00) unchanged at each AR site,
# so value-differing bytes = 4 (sla patch) + 3 + 3 (AR sites) = 10, all inside the 12 positions.
val_diff_expected = {i for i in exp2 if da2_nosig[i] != da2p[i]}
print(f"DA2' vs DA2 nosig: {len(d2)} value-differing bytes; all inside the 12 patch positions:", set(d2) <= exp2, "; differing set == positions where before!=after:", set(d2) == val_diff_expected)
assert set(d2) == val_diff_expected and len(d2) == 10
for o in [PATCH_OFF] + AR_OFFS:
    assert da2p[o:o+4] == (PATCH_BYTES if o == PATCH_OFF else b"\x00\x00\x00\x00")
for o in [PATCH_OFF] + AR_OFFS:
    print(f"  @0x{o:X}: before {da2_nosig[o:o+4].hex(' ')} -> after {da2p[o:o+4].hex(' ')}")
dc = diff_ranges(container, newc)
allowed = set(range(DA1_OFF+SLOT, DA1_OFF+SLOT+32)) | set(range(DA2_OFF, DA2_OFF+DA2_LEN))
print(f"Container vs original: {len(dc)} differing bytes; all confined to DA1 slot + DA2 region:", set(dc) <= allowed)
assert set(dc) <= allowed
tail_diff = sum(1 for i in range(DA2_OFF+NOSIG, DA2_OFF+DA2_LEN) if container[i] != newc[i])
print(f"  of which in zeroed DA2 sig tail: {tail_diff} bytes (rest: {len(dc)-tail_diff} = 32 slot + 10 value-changed patch bytes)")

open(f"{OUT}/MT6833_2-PAIR-KAMAKIRI.bin","wb").write(newc)
open(f"{OUT}/DA1-spliced.bin","wb").write(da1p)
open(f"{OUT}/DA2-patched-nosig.bin","wb").write(da2p)
print("NEW container sha256:", sha(newc), "size:", len(newc))
print("DA1-spliced  sha256:", sha(da1p), "size:", len(da1p))
print("DA2-patched  sha256:", sha(da2p), "size:", len(da2p))
print("ALL PYTHON CHECKS PASS")
