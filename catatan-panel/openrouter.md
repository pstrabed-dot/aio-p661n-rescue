**Q1: B** — It avoids a massive, harness-breaking refactor of hundreds of pinned emission sites; the pure rule table is unit-testable, respects the existing string-based offline harnesses, and enforces "RED = final failure only" via explicit audited ERROR patterns.  
**Biggest risk:** Misclassification from fragile string matching (false REDs or missed REDs) if audit coverage of emission patterns is incomplete.

**Q2**  
(a) **KEEP** — Actionable diagnosis output (cause + exit path + app capability) is core result/data for the user's current decision.  
(b) **KEEP** — Live per-step statuses are the definition of "one-line statuses" the TEXT LAW explicitly permits on working screens.  
(c) **HIDE** — A permanent explanatory warning paragraph violates both TEXT LAW (explanations behind info icons) and COLOR LAW (RED reserved for final action failure); move behind an info icon.  
(d) **KEEP** — A concise gate verdict with provenance is a one-line result/status, not an explanation.
