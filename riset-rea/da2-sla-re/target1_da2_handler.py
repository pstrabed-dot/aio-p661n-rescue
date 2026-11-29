#!/usr/bin/env python3
"""
TARGET 1 — DA2 SET_REMOTE_SEC_POLICY handler emulation (stock vs kamakiri-patched DA2).

Emulates the REAL DA2 code path:
  phase 1: FUN_40011b68  (init base registration)
  phase 2: FUN_40006950  (devc_set_remote_sec_policy) fed with the same 256-byte
           all-zero dummy EMSG that the real device rejected in the v1.3.9 test.
Question: does execution reach the protected-set registration FUN_40011888,
and does the registry actually gain the protected entries?

Environment model (interceptions happen at function-entry addresses via code
hooks; NO byte of the DA2 image is modified):
  - core allocator FUN_40010f18  -> bump allocator over a scratch heap
  - core free      FUN_40010fdc  -> no-op
  - log print      FUN_40010e00  -> sink (discards output; control flow untouched)
  - fatal assert   FUN_40010e50  -> recorded, emulation stopped (means alloc failure)
  - XFlash channel read callback -> feeds the 256-byte dummy EMSG, sets length=256
  - unmapped MMIO accesses       -> zero page mapped on demand, every touch logged
Everything else — handler, predicate, sla_verify, RSA routine, SHA-256, memcpy/
memset, both insert functions, the registration routine — is the DA2's own code.
"""
import struct, sys, json
from unicorn import *
from unicorn.arm_const import *

BASE      = 0x40000000
IMG_SIZE  = 0x400000            # 4 MiB: image + BSS + stack
HEAP      = 0x41000000
HEAP_SIZE = 0x400000            # 4 MiB scratch heap (policy buffer needs 2 MiB)
ENV       = 0x42000000
CHAN      = ENV + 0x100         # fake channel struct
READCB    = ENV + 0x200         # fake channel read-callback address (host side)
STOP      = ENV + 0x300         # LR sentinel: reaching it ends a phase
SP_INIT   = 0x403FF000

HANDLER   = 0x40006950
BASE_INIT = 0x40011B68
SLA_VERIFY= 0x40010A4C
RSA       = 0x40048660
REGISTER  = 0x40011888
INS_MAJOR = 0x4000700C
INS_DEV   = 0x40007064
STATUS_RD = 0x400069C6          # mov r4,r0 right after sla_verify returns
FAIL_PATH = 0x400069D6          # branch target when status != 0
MAJOR_HEAD_GLOB = 0x400692E8
DEV_HEAD_GLOB   = 0x400692F4

class Run:
    def __init__(self, image: bytes, label: str):
        self.label = label
        self.uc = Uc(UC_ARCH_ARM, UC_MODE_THUMB)
        uc = self.uc
        # Model the real CPU state: DA2 runs on Cortex-A55 with VFP/NEON enabled
        # by boot code; its SHA-256 (FUN_40049814 family) uses NEON registers.
        # Without this, vmov.i32 raises UC_ERR_INSN_INVALID at 0x4004972a.
        uc.reg_write(UC_ARM_REG_FPEXC, 0x40000000)
        uc.mem_map(BASE, IMG_SIZE)
        uc.mem_write(BASE, image)
        uc.mem_map(HEAP, HEAP_SIZE)
        uc.mem_map(ENV, 0x10000)
        uc.mem_write(CHAN, struct.pack('<II', READCB | 1, READCB | 1))
        self.heap_ptr = HEAP
        self.events = []          # ordered checkpoint events
        self.inserts_phase2 = []  # (kind, id, handler) during handler phase
        self.phase = 0
        self.handler_blocks = []  # block trace inside the handler body only
        self.mmio = []            # unmodeled memory touches
        self.log_calls = 0
        self.allocs = []
        self.fatal = None
        self.sla_return = None
        self.handler_return = None
        self._install_hooks()

    # ---------- environment hooks ----------
    def _install_hooks(self):
        uc = self.uc
        def ret(uc):
            uc.reg_write(UC_ARM_REG_PC, uc.reg_read(UC_ARM_REG_LR))

        def h_alloc(uc, address, size, ud):
            n = uc.reg_read(UC_ARM_REG_R0)
            n = max(n, 16)
            ptr = (self.heap_ptr + 7) & ~7
            self.heap_ptr = ptr + n
            if self.heap_ptr > HEAP + HEAP_SIZE:
                raise RuntimeError("scratch heap exhausted")
            self.allocs.append((self.phase, n, ptr))
            uc.reg_write(UC_ARM_REG_R0, ptr)
            ret(uc)
        uc.hook_add(UC_HOOK_CODE, h_alloc, begin=0x40010F18, end=0x40010F18)

        def h_free(uc, address, size, ud):
            ret(uc)
        uc.hook_add(UC_HOOK_CODE, h_free, begin=0x40010FDC, end=0x40010FDC)

        def h_log(uc, address, size, ud):
            self.log_calls += 1
            ret(uc)
        uc.hook_add(UC_HOOK_CODE, h_log, begin=0x40010E00, end=0x40010E00)

        def h_fatal(uc, address, size, ud):
            self.fatal = uc.reg_read(UC_ARM_REG_PC)
            self.events.append(('FATAL_ASSERT', self.phase))
            uc.emu_stop()
        uc.hook_add(UC_HOOK_CODE, h_fatal, begin=0x40010E50, end=0x40010E50)

        def h_readcb(uc, address, size, ud):
            dst = uc.reg_read(UC_ARM_REG_R0)
            lenp = uc.reg_read(UC_ARM_REG_R1)
            uc.mem_write(dst, b'\x00' * 256)
            uc.mem_write(lenp, struct.pack('<I', 256))
            self.events.append(('HOST_FED_DUMMY_EMSG', self.phase, dst))
            uc.reg_write(UC_ARM_REG_R0, 0)
            ret(uc)
        uc.hook_add(UC_HOOK_CODE, h_readcb, begin=READCB, end=READCB)

        def h_stop(uc, address, size, ud):
            uc.emu_stop()
        uc.hook_add(UC_HOOK_CODE, h_stop, begin=STOP, end=STOP)

        # ---------- observation hooks ----------
        def h_sla(uc, address, size, ud):
            self.events.append(('SLA_VERIFY_ENTER', self.phase,
                                uc.reg_read(UC_ARM_REG_R0), uc.reg_read(UC_ARM_REG_R1)))
        uc.hook_add(UC_HOOK_CODE, h_sla, begin=SLA_VERIFY, end=SLA_VERIFY)

        def h_rsa(uc, address, size, ud):
            self.events.append(('RSA_ENTER', self.phase))
        uc.hook_add(UC_HOOK_CODE, h_rsa, begin=RSA, end=RSA)

        def h_status(uc, address, size, ud):
            self.sla_return = uc.reg_read(UC_ARM_REG_R0)
            self.events.append(('SLA_VERIFY_RETURNED', self.phase, self.sla_return))
        uc.hook_add(UC_HOOK_CODE, h_status, begin=STATUS_RD, end=STATUS_RD)

        def h_reg(uc, address, size, ud):
            self.events.append(('REGISTRATION_ENTER', self.phase))
        uc.hook_add(UC_HOOK_CODE, h_reg, begin=REGISTER, end=REGISTER)

        def h_fail(uc, address, size, ud):
            self.events.append(('FAILURE_PATH_TAKEN', self.phase))
        uc.hook_add(UC_HOOK_CODE, h_fail, begin=FAIL_PATH, end=FAIL_PATH)

        def mk_insert(kind):
            def h(uc, address, size, ud):
                rec = (kind, uc.reg_read(UC_ARM_REG_R0), uc.reg_read(UC_ARM_REG_R1))
                if self.phase == 2:
                    self.inserts_phase2.append(rec)
                self.events.append(('INSERT', self.phase) + rec)
            return h
        uc.hook_add(UC_HOOK_CODE, mk_insert('MAJOR'), begin=INS_MAJOR, end=INS_MAJOR)
        uc.hook_add(UC_HOOK_CODE, mk_insert('DEV'),   begin=INS_DEV,   end=INS_DEV)

        def h_block(uc, address, size, ud):
            self.handler_blocks.append(address)
        uc.hook_add(UC_HOOK_BLOCK, h_block, begin=HANDLER, end=HANDLER + 0xB8)

        def h_invalid(uc, access, address, size, value, ud):
            pc = uc.reg_read(UC_ARM_REG_PC)
            self.mmio.append((access, address, pc))
            if len(self.mmio) > 2000:
                return False
            try:
                uc.mem_map(address & ~0xFFF, 0x1000)
            except UcError:
                pass
            return True
        uc.hook_add(UC_HOOK_MEM_INVALID, h_invalid)

    # ---------- helpers ----------
    def walk(self, head_glob, node_size):
        uc = self.uc
        head = struct.unpack('<I', uc.mem_read(head_glob, 4))[0]
        out, node, seen = [], head, set()
        while node and node not in seen and len(out) < 300:
            seen.add(node)
            raw = uc.mem_read(node, node_size)
            nxt, cid = struct.unpack_from('<II', raw, 0)
            handler = struct.unpack_from('<I', raw, node_size - 4)[0]
            out.append((cid, handler))
            node = nxt
        return out

    def run_phase(self, entry, r0=0, r1=0, count=300_000_000):
        uc = self.uc
        self.phase += 1
        uc.reg_write(UC_ARM_REG_SP, SP_INIT)
        uc.reg_write(UC_ARM_REG_LR, STOP | 1)
        uc.reg_write(UC_ARM_REG_R0, r0)
        uc.reg_write(UC_ARM_REG_R1, r1)
        err = None
        try:
            uc.emu_start(entry | 1, STOP, timeout=180 * 1000000, count=count)
        except UcError as e:
            err = f"{e} at PC={uc.reg_read(UC_ARM_REG_PC):#x}"
        return err

def main():
    stock = open('/home/hatch/workspace/rea-cases/da2-sla-re/work/da2_region.bin', 'rb').read()
    patched = open('/home/hatch/workspace/goals/aio-p661n-brick-rescue-app/files/DA2-patched-nosig.bin', 'rb').read()
    results = {}
    for label, img in (('STOCK', stock), ('PATCHED', patched)):
        r = Run(img, label)
        err1 = r.run_phase(BASE_INIT)
        base_major = r.walk(MAJOR_HEAD_GLOB, 0x10)
        base_dev = r.walk(DEV_HEAD_GLOB, 0x0C)
        err2 = r.run_phase(HANDLER, r0=CHAN, r1=0)
        r.handler_return = r.uc.reg_read(UC_ARM_REG_R0)
        fin_major = r.walk(MAJOR_HEAD_GLOB, 0x10)
        fin_dev = r.walk(DEV_HEAD_GLOB, 0x0C)
        results[label] = dict(
            err1=err1, err2=err2, fatal=r.fatal,
            base_major=base_major, base_dev=base_dev,
            fin_major=fin_major, fin_dev=fin_dev,
            sla_return=r.sla_return, handler_return=r.handler_return,
            events=r.events, inserts2=r.inserts_phase2,
            handler_blocks=r.handler_blocks, mmio=r.mmio,
            log_calls=r.log_calls, allocs=r.allocs)
        print(f"===== {label} =====")
        print("phase1 err:", err1, "| phase2 err:", err2, "| fatal:", r.fatal)
        print(f"base registry: {len(base_major)} majors, {len(base_dev)} devctrl")
        print(f"final registry: {len(fin_major)} majors, {len(fin_dev)} devctrl")
        print(f"sla_verify returned: {None if r.sla_return is None else hex(r.sla_return)}")
        print(f"handler returned: {hex(r.handler_return)}")
        ev = [e for e in r.events if e[0] != 'INSERT']
        print("events:", ev)
        print(f"inserts in phase2: {len(r.inserts_phase2)}")
        print("handler block trace:", [hex(b) for b in r.handler_blocks])
        print(f"mmio touches: {len(r.mmio)}", [(hex(a), hex(p)) for _, a, p in r.mmio[:10]])
        print(f"log sink calls: {r.log_calls}; allocs: {len(r.allocs)}")
        print("final majors:", [(hex(i), hex(h)) for i, h in fin_major])
        print("final devctrl:", [(hex(i), hex(h)) for i, h in fin_dev])
        print()
    with open('/home/hatch/workspace/rea-cases/da2-sla-re/work/unicorn/target1_result.json', 'w') as f:
        json.dump(results, f, indent=1, default=str)

if __name__ == '__main__':
    main()
