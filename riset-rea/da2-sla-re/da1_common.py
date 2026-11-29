"""Common harness for angr symbolic work on DA1 of MT6833_2.bin.
DA1 blob: da1_region.bin @ 0x00200000 (Thumb). angr 10.0.7 (claripy vendored in angr.claripy).
All hooks are plain-address hooks; function pointers stored with thumb bit (|1), as in the real DA tables.
"""
import angr

BASE = 0x200000
BLOB = "/home/hatch/workspace/rea-cases/da2-sla-re/work/da1_region.bin"

# --- function addresses (even) ---
ALLOC      = 0x002097B4   # FUN_002097b4 allocator (thunk -> body 0x0020967C)
LOCK       = 0x00201340   # FUN_00201340 critical-section enter (hooked no-op)
UNLOCK     = 0x002013D8   # FUN_002013d8 critical-section exit (hooked no-op)
MEMSET     = 0x00200550   # FUN_00200550 memset
LOGPRINT   = 0x00209594   # FUN_00209594 log printf
LOGLEVEL   = 0x00201D68   # FUN_00201d68 get log level
ERRPRINT   = 0x002095E4   # FUN_002095e4 error print before hang
INIT_DRAM  = 0x00202744   # cmd_init_dram handler
HANG_LOOP  = 0x00202792   # infinite loop after alloc==NULL in init_dram
PARSER     = 0x00233D68   # FUN_00233d68 EMI parser
PARSER_RD  = 0x00233DB0   # ldr r1,[r7,r4] -- the dump-loop word read
APPLY_T2   = 0x00233E64   # table[2] apply fn called on init_dram success path
APPLY_EMI  = 0x00230870   # FUN_00230870 EMI apply (parser tail)
SBC_GET    = 0x00238244   # func_0x00238244 sbc_enable getter (SRAM_WRITE_TEST gate)
FEAT_GET   = 0x00238D30   # func_0x00238d30 feature_enable getter

# --- allocator heap globals (from literal pool @0x00209734/38) ---
HEAP_CTRL  = 0x0027626C
HEAP_SENT  = 0x00276274
CHUNK      = 0x00278000
PREV       = 0x00278100
NODE       = 0x00278200
CHUNK_SZ   = 0x00100000

# --- fabricated channel ---
CHAN       = 0x0027C800
READ_STUB  = 0x0027D000
WRITE_STUB = 0x0027D100

# parser max-count global: slot 0x00233E1C -> 0x0023A178, value in image = 0x1E (30)
PARSER_MAX_ADDR = 0x0023A178


def load_project():
    return angr.Project(BLOB, main_opts={"backend": "blob", "arch": "armel",
                                         "base_addr": BASE},
                        auto_load_libs=False)


class NoOp(angr.SimProcedure):
    """Return a constant, do nothing."""
    const = 0
    def run(self):
        return self.const


class ReturnConst(angr.SimProcedure):
    def __init__(self, const=0, **kw):
        super().__init__(**kw)
        self._const = const
    def run(self):
        return self._const


class MemsetRec(angr.SimProcedure):
    """Record (dst, len) instead of performing the memset (len may be ~4G)."""
    def run(self, dst, val, n):
        rec = self.state.globals.get("memsets", ())
        self.state.globals["memsets"] = rec + ((dst, n),)
        return dst


class ChanRead(angr.SimProcedure):
    """Channel read(dst, len_ptr): *len_ptr = capacity. Records (dst, len_ast).
    Fill behaviour configured via class attrs set by the driver script:
      sym_blen   : claripy BVS to store when len==4 and fill_mode=='initdram'
      fill_mode  : 'initdram' | 'symbolic' | 'concrete'
      emi_count  : concrete emi_count for initdram header fill
    """
    fill_mode = "concrete"
    sym_blen = None
    emi_count = 1

    def run(self, dst, len_ptr):
        st = self.state
        n = st.memory.load(len_ptr, 4, endness="Iend_LE")
        rec = st.globals.get("reads", ())
        st.globals["reads"] = rec + ((dst, n),)
        dst_c = st.solver.eval(dst) if not dst.symbolic else None
        if self.fill_mode == "initdram":
            cnt = st.globals.get("read_count", 0)
            st.globals["read_count"] = cnt + 1
            if cnt == 0 and self.sym_blen is not None:
                st.memory.store(dst, self.sym_blen, endness="Iend_LE")
            else:
                # EMI image: zeros, "0" at +0x12 (atoi), emi_count at +0x6C
                st.memory.store(dst, b"\x00" * 0x70)
                st.memory.store(dst + 0x12, b"0")
                st.memory.store(dst + 0x6C, self.emi_count, size=4, endness="Iend_LE")
        elif self.fill_mode == "symbolic":
            # only for small concrete lengths (param blocks); skip huge/symbolic fills
            try:
                nv = st.solver.eval(n)
            except Exception:
                nv = None
            if nv is not None and 0 < nv <= 64 and dst_c is not None and dst_c != 0x40000000:
                st.memory.store(dst, st.solver.BVS("hostblk", nv * 8), endness="Iend_LE")
        else:  # concrete zeros
            try:
                nv = st.solver.eval(n)
            except Exception:
                nv = None
            if nv is not None and 0 < nv <= 0x400 and dst_c is not None and dst_c != 0x40000000:
                st.memory.store(dst, b"\x00" * nv)
        return 0


class ChanWrite(angr.SimProcedure):
    """Channel write(src, len): record and return 0."""
    def run(self, src, n):
        rec = self.state.globals.get("writes", ())
        self.state.globals["writes"] = rec + ((src, n),)
        return 0


class ParserRec(angr.SimProcedure):
    """Stand-in for the EMI parser in init_dram e2e: record args, return 0."""
    def run(self, r0, r1, r2, r3):
        self.state.globals["parser_call"] = (r0, r1, r2, r3)
        return 0


def setup_heap(state):
    """Prepare the allocator's free list: one 1 MiB free chunk."""
    def w32(addr, val):
        state.memory.store(addr, val, size=4, endness="Iend_LE")
    w32(HEAP_CTRL + 0xC, CHUNK)   # first free chunk pointer
    w32(HEAP_SENT + 0, NODE)      # sentinel word0 -> scratch node (split-insert reads it)
    w32(CHUNK + 0, PREV)          # chunk[0] prev
    w32(CHUNK + 4, HEAP_SENT)     # chunk[1] next = sentinel
    w32(CHUNK + 8, CHUNK_SZ)      # chunk[2] size


def base_hooks(proj, loglevel=0):
    proj.hook(LOCK, NoOp())
    proj.hook(UNLOCK, NoOp())
    proj.hook(LOGPRINT, NoOp())
    proj.hook(ERRPRINT, NoOp())
    proj.hook(LOGLEVEL, ReturnConst(loglevel))
