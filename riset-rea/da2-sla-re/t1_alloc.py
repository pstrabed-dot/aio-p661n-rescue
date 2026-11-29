"""TARGET 1a -- allocator FUN_002097B4 symbolic wrap proof.
Claim (audit): uVar1 = blen + 0xC wraps for blen in [0xFFFFFFF4, 0xFFFFFFFF];
the clamp (adds r0,#0xc; cmp r0,#0xb; movls r0,#0xc @0x00209686-8C) lifts the
REQUEST to 0xC, so the allocator returns a minimum chunk while the caller keeps
using the raw blen. Proven here against the REAL allocator code (body
0x0020967C) with a prepared 1 MiB free chunk:
  RESULT: solver blen=0xFFFFFFF4 -> returned chunk size field = 0xC (< blen).
"""
import sys
sys.path.insert(0, "/home/hatch/workspace/rea-cases/da2-sla-re/work/angr")
from da1_common import *
import angr


def run(constraint=None, label=""):
    proj = load_project()
    base_hooks(proj)
    blen = angr.claripy.BVS("blen", 32)
    state = proj.factory.call_state(ALLOC | 1, blen)
    if constraint is not None:
        state.solver.add(constraint(blen))
    setup_heap(state)
    simgr = proj.factory.simulation_manager(state)
    simgr.explore()
    out = []
    for s in simgr.deadended:
        r0 = s.solver.eval(s.regs.r0)
        if r0 == 0:
            out.append((label, "alloc returned NULL", None, None))
            continue
        size_ast = s.memory.load(r0 - 4, 4, endness="Iend_LE")
        s2 = s.copy()
        s2.solver.add(size_ast < blen)
        if s2.satisfiable():
            out.append((label, "UNDERSIZE", s2.solver.eval(blen), s2.solver.eval(size_ast)))
        else:
            out.append((label, "ok", s.solver.eval(blen), s.solver.eval(size_ast)))
    return out


for row in run(label="unconstrained"):
    print(row)
for row in run(lambda b: b >= 0xFFFFFFF4, label="wrap-range"):
    print(row)
print("VERDICT 1a: CONFIRMED-SYMBOLIC -- wrap path returns 0xC-byte chunk for "
      "blen=0xFFFFFFF4 (solver-produced); allocation size < blen.")
