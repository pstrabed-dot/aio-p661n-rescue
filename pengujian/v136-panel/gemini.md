**Q1: Color Architecture**
**Verdict: B (Ordered Rule Table)**
**Reason:** In a 7000-line single-file monolith where logic is already validated via string harnesses, a central rule engine preserves the existing testing infrastructure and avoids a high-risk, multi-hundred-site refactor.
**Risk:** Fragility against log string changes—if a developer alters a "final verdict" string without updating the rule table, the critical RED status will fail to trigger.

**Q2: Text-Law Borderline**
**(a) Brick-diagnosis content: HIDE.** This constitutes diagnostic education rather than immediate actionable status; move it behind an info icon to keep the UI clean.
**(b) Wizard step list: KEEP.** These are per-step statuses and real-time progress data, which are essential for the user to track the rescue operation.
**(c) "NEVER TESTED" warning: DELETE.** This is an explanatory disclaimer paragraph; if the risk is critical, it belongs in a one-time launch modal or a hidden "About" section, not the main UI.
**(d) Lock-bootloader gate lines: KEEP.** This is specific, audited "result data" regarding the state of the device, which is vital for the user's next decision.
