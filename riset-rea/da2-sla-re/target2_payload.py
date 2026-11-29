#!/usr/bin/env python3
"""
TARGET 2 — kamakiri2 stage1 payload (mt6833_payload.bin, 612 B) emulation in a
modeled BROM context. Verifies from EXECUTION (memory-write hook log), not from
source reading:
  (a) fusebuffer[SEC_OFFSET/4] = 0x700 written into the payload's own buffer
  (b) *SEC_REG2 (cell 0x1027bc) and *SEC_REG (cell 0x102b0c) := &fusebuffer,
      plus the companion write *(SEC_REG+2) (cell 0x102b14) = 0xB
  (c) *bladdr (0x102844) and *bladdr2 (0x106b54) zeroed
  (d) the security-bit evaluation (source-comment formulas) on the substituted
      word 0x700 vs the stock word 0x05

Modeled BROM environment (stated, minimal):
  - usbdl_ptr table at 0xdfe0 populated with stub function pointers; the stubs
    (send_usb_response @0x48f2, get/put/flush) are intercepted by code hooks.
  - get_data stub feeds the host handshake bytes A0 0A 50 05 one at a time —
    this is the documented minimal stub for the host that does not exist here.
  - UART status register 0x11002014 reads as 0x20 (TX ready, no RX pending);
    UART data writes to 0x11002000 are captured as the payload's print output.
  - SEC_REG/SEC_REG2 cells pre-pointed at a fake efuse-derived struct whose
    word at SEC_OFFSET (0x28) holds the stock config word 0x05; bladdr cells
    pre-filled with 0xDEADBEEF so the zeroing writes are observable.
  - cmd_handler @0xedad is intercepted: reaching it = payload success endpoint.
"""
import struct, json
from unicorn import *
from unicorn.arm_const import *

PAYLOAD_ADDR = 0x100A00
SEC_REG   = 0x102B0C
SEC_REG2  = 0x1027BC
SEC_REG_P2= 0x102B14          # (SEC_REG as uint32_t**) + 2  -> +8 bytes
BLADDR    = 0x102844
BLADDR2   = 0x106B54
USBDL     = 0xDFE0
UART_SR   = 0x11002014
UART_DR   = 0x11002000
FAKE_EFUSE = 0x10300000       # fake efuse-derived security struct
SEND_STRUCT = 0xE000          # fake usbdl_ptr[0] target
GET_STUB, PUT_STUB, FLUSH_STUB = 0x5000, 0x5100, 0x5200
SEND_USB_RESP = 0x48F2
CMD_HANDLER = 0xEDAC

payload = open('/home/hatch/workspace/rea-cases/mtkclient/mtkclient/payloads/mt6833_payload.bin', 'rb').read()
assert len(payload) == 612

uc = Uc(UC_ARCH_ARM, UC_MODE_ARM)   # payload entry stub is ARM; bx switches to Thumb
uc.mem_map(0x00000000, 0x200000)
uc.mem_map(0x10000000, 0x02000000)
uc.mem_write(PAYLOAD_ADDR, payload)

# ---- modeled BROM state (before) ----
uc.mem_write(SEC_REG,  struct.pack('<I', FAKE_EFUSE))
uc.mem_write(SEC_REG2, struct.pack('<I', FAKE_EFUSE))
uc.mem_write(FAKE_EFUSE + 0x28, struct.pack('<I', 0x05))     # stock word at SEC_OFFSET
uc.mem_write(BLADDR,  struct.pack('<I', 0xDEADBEEF))
uc.mem_write(BLADDR2, struct.pack('<I', 0xDEADBEEF))
uc.mem_write(SEND_STRUCT + 8, struct.pack('<I', 0xDEADBEEF)) # ptr_send cell the payload repairs
uc.mem_write(USBDL + 0, struct.pack('<I', SEND_STRUCT))
uc.mem_write(USBDL + 4, struct.pack('<I', GET_STUB | 1))
uc.mem_write(USBDL + 8, struct.pack('<I', PUT_STUB | 1))
uc.mem_write(USBDL + 12, struct.pack('<I', FLUSH_STUB | 1))
uc.reg_write(UC_ARM_REG_SP, 0x102A00)   # same SP as mtkclient's own harness

writes = []        # (pc, addr, size, value)
uart = bytearray()
events = []
hs_feed = [0xA0, 0x0A, 0x50, 0x05]
hs_idx = [0]

def ret(uc):
    uc.reg_write(UC_ARM_REG_PC, uc.reg_read(UC_ARM_REG_LR))

def h_write(uc, access, address, size, value, ud):
    pc = uc.reg_read(UC_ARM_REG_PC)
    writes.append((pc, address, size, value))
    if address == UART_DR:
        uart.append(value & 0xFF)
uc.hook_add(UC_HOOK_MEM_WRITE, h_write)

def h_read(uc, access, address, size, value, ud):
    if address == UART_SR:
        uc.mem_write(UART_SR, struct.pack('<I', 0x20))
uc.hook_add(UC_HOOK_MEM_READ, h_read)

def h_send_resp(uc, a, s, ud):
    events.append(('SEND_USB_RESPONSE', uc.reg_read(UC_ARM_REG_R0),
                   uc.reg_read(UC_ARM_REG_R1), uc.reg_read(UC_ARM_REG_R2)))
    uc.reg_write(UC_ARM_REG_R0, 0); ret(uc)
uc.hook_add(UC_HOOK_CODE, h_send_resp, begin=SEND_USB_RESP, end=SEND_USB_RESP)

def h_put(uc, a, s, ud):
    data = bytes(uc.mem_read(uc.reg_read(UC_ARM_REG_R0), uc.reg_read(UC_ARM_REG_R1)))
    events.append(('USBDL_PUT_DATA', data.hex()))
    uc.reg_write(UC_ARM_REG_R0, 0); ret(uc)
uc.hook_add(UC_HOOK_CODE, h_put, begin=PUT_STUB, end=PUT_STUB)

def h_flush(uc, a, s, ud):
    events.append(('USBDL_FLUSH',))
    uc.reg_write(UC_ARM_REG_R0, 0); ret(uc)
uc.hook_add(UC_HOOK_CODE, h_flush, begin=FLUSH_STUB, end=FLUSH_STUB)

def h_get(uc, a, s, ud):
    b = hs_feed[hs_idx[0] % len(hs_feed)]; hs_idx[0] += 1
    uc.mem_write(uc.reg_read(UC_ARM_REG_R0), bytes([b]))
    events.append(('USBDL_GET_DATA_FED', hex(b)))
    uc.reg_write(UC_ARM_REG_R0, 0); ret(uc)
uc.hook_add(UC_HOOK_CODE, h_get, begin=GET_STUB, end=GET_STUB)

def h_cmd(uc, a, s, ud):
    events.append(('CMD_HANDLER_REACHED',))
    uc.emu_stop()
uc.hook_add(UC_HOOK_CODE, h_cmd, begin=CMD_HANDLER, end=CMD_HANDLER)

mmio = []
def h_invalid(uc, access, address, size, value, ud):
    mmio.append((access, address, uc.reg_read(UC_ARM_REG_PC)))
    if len(mmio) > 500: return False
    try: uc.mem_map(address & ~0xFFF, 0x1000)
    except UcError: pass
    return True
uc.hook_add(UC_HOOK_MEM_INVALID, h_invalid)

err = None
try:
    uc.emu_start(PAYLOAD_ADDR, CMD_HANDLER, timeout=60 * 1000000, count=50_000_000)
except UcError as e:
    err = f"{e} at PC={uc.reg_read(UC_ARM_REG_PC):#x}"

def rd(a): return struct.unpack('<I', uc.mem_read(a, 4))[0]
print("emulation error:", err)
print("events:", events)
print("UART print output:", uart.decode('ascii', 'replace'))
print("mmio/invalid:", [(hex(a), hex(p)) for _, a, p in mmio])
print()
key_addrs = {SEC_REG: 'SEC_REG cell', SEC_REG2: 'SEC_REG2 cell', SEC_REG_P2: 'SEC_REG+2 cell',
             BLADDR: 'bladdr', BLADDR2: 'bladdr2', SEND_STRUCT + 8: 'ptr_send cell'}
for pc, addr, size, value in writes:
    tag = key_addrs.get(addr)
    in_fuse = PAYLOAD_ADDR <= addr < PAYLOAD_ADDR + 0x400 and addr >= PAYLOAD_ADDR + len(payload)
    if tag or (size == 4 and value == 0x700):
        print(f"WRITE pc={pc:#x} addr={addr:#x} size={size} value={value:#x}  {tag or ''}")
print()
sec_reg_after, sec_reg2_after = rd(SEC_REG), rd(SEC_REG2)
print(f"*SEC_REG  (0x102b0c) after: {sec_reg_after:#x}")
print(f"*SEC_REG2 (0x1027bc) after: {sec_reg2_after:#x}")
print(f"*(SEC_REG+2) (0x102b14) after: {rd(SEC_REG_P2):#x}")
print(f"*bladdr  (0x102844) after: {rd(BLADDR):#x}")
print(f"*bladdr2 (0x106b54) after: {rd(BLADDR2):#x}")
print(f"ptr_send cell (0xe008) after: {rd(SEND_STRUCT + 8):#x}  (usbdl_ptr[2] = {PUT_STUB | 1:#x})")
fuse = sec_reg_after
if fuse:
    print(f"fusebuffer @ {fuse:#x}: word[SEC_OFFSET/4=0xA] = {rd(fuse + 0x28):#x}")
    print(f"fake efuse struct word @+0x28 still: {rd(FAKE_EFUSE + 0x28):#x} (no longer consulted)")

def s32(x): return x - 0x100000000 if x & 0x80000000 else x
print()
print("security-bit evaluation (source-comment formulas, 32-bit wraparound):")
for name, w in (('substituted word 0x700', 0x700), ('stock word 0x05', 0x05)):
    sbc = s32((w << 0x1C) & 0xFFFFFFFF) < 0
    daa = s32((w << 0x1E) & 0xFFFFFFFF) < 0
    sla = ((w << 0x1F) & 0xFFFFFFFF) != 0
    print(f"  {name}: SBC-enforced={sbc}  DAA-enforced={daa}  SLA-enforced={sla}")

with open('/home/hatch/workspace/rea-cases/da2-sla-re/work/unicorn/target2_result.json', 'w') as f:
    json.dump(dict(err=err, events=events, uart=uart.decode('ascii', 'replace'),
                   writes=[(hex(p), hex(a), s, hex(v)) for p, a, s, v in writes],
                   sec_reg=hex(sec_reg_after), sec_reg2=hex(sec_reg2_after),
                   sec_reg_p2=hex(rd(SEC_REG_P2)), bladdr=hex(rd(BLADDR)),
                   bladdr2=hex(rd(BLADDR2))), f, indent=1)
