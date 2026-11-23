# TODO.md - Bulbous

Active work only. Everything that already landed is in git, in
[docs/archive/todo-history-2026-11.md](./docs/archive/todo-history-2026-11.md) or on GitHub
Issues (`gh issue list`), which is the tracker of record. Conventions and commands:
[AGENTS.md](./AGENTS.md).

---

## Now

- [ ] **On-device pass for the reachability gate** (2026-11-14 code, still unverified - no
      device attached at the time). Leave the app backgrounded 10+ min on the home Wi-Fi and
      confirm no "Bulb not responding" notice appears; then cut one bulb's power and confirm
      exactly one notice after ~10 min. Close with frames from `docs/device-verify-checklist.md`.
- [x] **Compaction** (2026-11-23) - FIRE tooling removed (`.specs-fire/`, `.specsmd/`,
      `.claude/`, `.github/agents|prompts`, `package.json`, `node_modules/`), standards folded
      into AGENTS.md, docs consolidated into `docs/`, scratch worktrees and root junk deleted.
      Gate re-run after the sweep: BUILD SUCCESSFUL (36 tasks, compile + resources + jvmTest).

## Open, needs a decision first

- [ ] **Intent 6 leftovers** - [docs/stability-audit-2026-09-15.md](./docs/stability-audit-2026-09-15.md)
      findings against today's `main`: the persistence cluster (isHidden not persisted,
      non-atomic file writes, debounce flush on close, tray Exit skipping `repository.close()`)
      and the settings read-modify-write races. Tickets #4/#5 landed a data-safety pass; re-read
      the audit, keep only what still reproduces, file the rest as issues.
- [ ] **Schedule fire reporting** - exact alarms landed (#38, 23 ms late with the screen off).
      The missed-run report and #31's failed-fire notice are merged but unobserved on device;
      they need a real absence gap (phone off) to verify, which is why they sit here.

## Reference

- Build / gate / device commands: AGENTS.md section 11.
- Issues: `gh issue list --state open`; labels `needs-triage`, `needs-info`,
  `ready-for-agent`, `ready-for-human`, `wontfix`.

---

*Last updated: 2026-11-23 - repo compaction: FIRE workflow uninstalled, docs folded into
AGENTS.md + `docs/`, scratch worktrees and root junk removed, TODO history archived.*
