"""TARGET 2a -- EMI parser FUN_00233D68 OOB-read symbolic proof.
Caller setup mirrors audit Experiment A: the EMI region holds exactly ONE
record (region length r3 = 0x54; the parser never uses r3 as a bound -- that
is the claim). emi_count (r1) is symbolic in [2, 30] (global max *0x0023A178
= 0x1E in the image, so the count check passes). Log level hooked to 0 so the
dump-loop word read at 0x00233DB0 executes. A mem_read breakpoint inside the
dump loop flags any read at offset >= 0x54 from the region base (= beyond the
single uploaded record). Solver must produce the concrete emi_count.
"""
import sys
sys.path.insert(0, "/home/hatch/workspace/rea-cases/da2-sla-re/work/angr")
from da1_common import *
import angr
from angr import BP_BEFORE

BUF = 0x0027C000
REGION = 0x54  # one EMI record

proj = load_project()
base_hooks(proj, loglevel=0)          # loglevel 0 -> dump reads execute
proj.hook(APPLY_EMI, NoOp())          # bound the tail apply path

emi = angr.claripy.BVS("emi_count", 32)
state = proj.factory.call_state(PARSER | 1, BUF, emi, 0x34, REGION)
state.solver.add(emi >= 2, emi <= 30)
# region content: unconstrained (reads of symbolic words are fine)
state.memory.store(BUF, b"\x00" * REGION)


def watch(st):
    if 0x00233D94 <= st.addr <= 0x00233DC0:  # inside dump loop
        addr = st.inspect.mem_read_address
        try:
            a = st.solver.eval(addr)
        except Exception:
            return
        if BUF <= a and a - BUF >= REGION:
            st.globals["oob_hit"] = a - BUF


state.inspect.b("mem_read", when=BP_BEFORE, action=watch)

simgr = proj.factory.simulation_manager(state)
simgr.use_technique(angr.exploration_techniques.DFS())
simgr.explore(find=lambda s: "oob_hit" in s.globals, n=6000)
print("stashes:", {k: len(v) for k, v in simgr.stashes.items() if v})
if simgr.found:
    s = simgr.found[0]
    print(f"OOB read at region offset {s.globals['oob_hit']:#x} "
          f"(region size {REGION:#x}); solver emi_count = {s.solver.eval(emi)}")
    print("VERDICT 2a: CONFIRMED-SYMBOLIC -- parser dump loop reads beyond "
          "buf+blen; emi_count checked only against the global max (30), "
          "never against the caller's length.")
else:
    print("VERDICT 2a: NOT FOUND within step bound -- see stash census above")
