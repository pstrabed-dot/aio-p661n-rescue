"""TARGET 1b -- cmd_init_dram (0x00202744) end-to-end symbolic run.
Fabricated channel: read #1 delivers symbolic blen; the REAL allocator runs on
a prepared heap; memset + packet-read #2 are recorded (SimProcedures); the EMI
parser call is recorded and stubbed. Claim proven if a reachable state shows:
memset length == raw blen AND read capacity == raw blen AND the allocator's
chunk size field < blen (solver values printed).
NOTE: angr reports thumb PCs with the low bit set; address compares mask it.
Manual stepping with a hard cap (explore() + a self-branch hang state once
burned 900 s -- see STATUS section).
"""
import sys
sys.path.insert(0, "/home/hatch/workspace/rea-cases/da2-sla-re/work/angr")
from da1_common import *
import angr

proj = load_project()
base_hooks(proj, loglevel=0)
proj.hook(MEMSET, MemsetRec())
proj.hook(PARSER, ParserRec())
proj.hook(APPLY_T2, NoOp())

blen = angr.claripy.BVS("blen", 32)
ChanRead.fill_mode = "initdram"
ChanRead.sym_blen = blen
ChanRead.emi_count = 1
proj.hook(READ_STUB, ChanRead())
proj.hook(WRITE_STUB, ChanWrite())

state = proj.factory.call_state(INIT_DRAM | 1, CHAN)
state.memory.store(CHAN, READ_STUB | 1, size=4, endness="Iend_LE")
state.memory.store(CHAN + 4, WRITE_STUB | 1, size=4, endness="Iend_LE")
setup_heap(state)
# Phase 2 (the claim's range): constrain blen to the wrap window. The
# allocator's clamp is an IT-block conditional move (no control-flow fork),
# so unconstrained exploration's solver picks stay in the normal-fit region;
# the constrained run forces the wrap arm of the ITE.
state.solver.add(blen >= 0xFFFFFFF4)

simgr = proj.factory.simulation_manager(state)
found = []
steps = 0
MAX_STEPS = 3000
while steps < MAX_STEPS:
    # prune hang-loop states (alloc==NULL path) -- mask thumb bit
    simgr.move(from_stash="active", to_stash="avoid",
               filter_func=lambda s: (s.addr & ~1) == HANG_LOOP)
    for s in list(simgr.active):
        if "parser_call" in s.globals:
            found.append(s)
            simgr.move(from_stash="active", to_stash="found",
                       filter_func=lambda x, s=s: x is s)
    if len(found) >= 8 or not simgr.active:
        break
    simgr.step()
    steps += 1
print(f"steps={steps} stashes:",
      {k: len(v) for k, v in simgr.stashes.items() if v})

verdict = "NOT FOUND"
for s in found:
    memsets = s.globals.get("memsets", ())
    reads = s.globals.get("reads", ())
    if not memsets:
        continue
    buf_ast, memset_n = memsets[0]
    buf = s.solver.eval(buf_ast)
    size_ast = s.memory.load(buf - 4, 4, endness="Iend_LE")
    s2 = s.copy()
    s2.solver.add(memset_n == blen)
    s2.solver.add(size_ast < blen)
    if len(reads) >= 2:
        s2.solver.add(reads[1][1] == blen)
    if s2.satisfiable():
        print(f"path: buf={buf:#x} memset_len={s2.solver.eval(memset_n):#x} "
              f"read2_cap={s2.solver.eval(reads[1][1]):#x} "
              f"chunk_size={s2.solver.eval(size_ast):#x} blen={s2.solver.eval(blen):#x}")
        verdict = "CONFIRMED-SYMBOLIC"
    else:
        print(f"path (no undersize): buf={buf:#x} "
              f"memset_len={s.solver.eval(memset_n):#x} blen={s.solver.eval(blen):#x}")
print("VERDICT 1b:", verdict)
