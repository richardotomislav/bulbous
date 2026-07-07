---
id: codebase-optimization-sweep
title: Codebase Optimization Sweep
status: completed
created: 2026-07-07T00:00:00Z
completed_at: 2026-07-07T15:05:10.991Z
---

# Intent: Codebase Optimization Sweep

## Goal

Apply the verified findings of a full-codebase optimization audit (4 parallel explorer agents: Compose UI, network/repository, Android native/startup, build config) to reduce LAN traffic, recomposition cost, logging overhead, APK size, and startup latency — without behavior changes.

## Users

- End users: faster UI (color wheel drag, list scroll), less battery/network drain, smaller APK.
- Developer: leaner release pipeline, recomposition diagnostics, less log noise.

## Problem

Audit found 52 verified issues. Highest impact:

1. **Refresh economics** — periodic 30s refresh iterates the combined bulbs flow (virtual groups + hidden bulbs). Group refresh fans out to members, so a bulb in 2 groups gets 3 UDP refreshes per cycle; `refreshBulb` always issues a second `getSystemConfig` round-trip for static capability data. Steady-state LAN traffic is roughly 2–3x what it needs to be.
2. **Release build ships everything** — `isMinifyEnabled = false`, no shrinkResources, no proguard rules. Full `material-icons-extended`, debug-only `HttpLogServer`, all logging ship in release. No baseline profile.
3. **Logging overhead in release** — `MemoryLogStorage` enabled by default (coroutine + mutex + 1000-entry buffer per log call), ungated `Log.d/v` string interpolation on hot paths, file logger silently failing on external storage per call, widget updater logging every repository emission even with zero widgets.
4. **ColorWheel redraws ~40 sweep-gradient rings (~1480 HSV computations) every drag frame**, plus a discarded 73-element list allocation per draw.
5. Secondary: uncancelled responsive-poll coroutines stacking during slider drags, unbounded refresh fan-out, whole-list O(N²) churn + full virtual-group rebuild per single-bulb update, disk write every cycle even when nothing changed, non-keyed lazy list items, brushes rebuilt in animated scopes, JVM desktop blocking first frame on file reads.

## Success Criteria

- Steady-state UDP traffic per 30s cycle drops to one `getPilot` per visible physical bulb (no group fan-out duplication, no hidden-bulb refresh, no repeated `getSystemConfig`).
- Release APK built with R8 + resource shrinking, verified working on device (serialization, Koin, Glance, tile, controls intact).
- Release builds perform no memory-log buffering, no debug-level string interpolation, no failed file-log writes on hot paths.
- ColorWheel drag renders only the selector overlay per frame; static wheel rasterized once per size.
- Bulb list uses keyed `items()` so single-bulb updates recompose one card.
- No functional regressions: all existing tests pass; desktop + Android launch and control bulbs normally.

## Constraints

- No behavior changes — pure optimization; UI must look and act identical.
- Kotlin 2.3.21 / Compose Multiplatform 1.11.0; strong skipping already on.
- Keep debug-time observability: log viewer/export must still work when explicitly enabled.
- `run_scope_preference: single`; balanced autonomy.

## Notes

Findings sourced from 4 read-only explorer agent audits run 2026-07-07. Full finding tables embedded in the work items. Areas verified clean: facade/tile/controls snapshot architecture, blur scoping (hazeEffect disabled while animating), shared Json instance, socket pooling, debounced persistence, git hygiene of root node_modules (FIRE tooling, ignored).
