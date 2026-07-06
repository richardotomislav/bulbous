# Test Report: run-wiz-v3-jetpackcompose-026

Batch run — one section appended per work item. Full `:composeApp:jvmTest` suite runs once at run end (screens are UI-only; unit suite covers protocol/repository).

---

## Work Item: floating-pill-navigation

### Gate Results (2026-07-06)

- Compile gate: `:composeApp:compileKotlinJvm :composeApp:compileDebugKotlin` → **BUILD SUCCESSFUL** (both targets)
- Warnings only: pre-existing `mediumTopAppBarColors`/`largeTopAppBarColors` deprecations (addressed by screen redesign items B/D/E) and `Icons.Filled.Sort` deprecation (item D)

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| `ui/components/FloatingPillNav.kt` frosted pill, 3 items, accentWeak active pill, floats 16dp, hide-on-scroll | ✅ | Component created; NestedScrollConnection offset+alpha animation; translucent fallback while animating |
| App.kt restructured: Scaffold + tab state preserved; BulbControlScreen = detail push; onboarding pre-nav | ✅ | TabHost keeps all 3 tabs composed (hidden clipped to 0dp) — `rememberSaveable` unavailable in this KMP commonMain, worked around |
| Back handling: detail → list → default tab → exit; desktop unchanged | ✅ | Back priority chain in App.kt; AppBackHandler single source |
| Content bottom padding contract (96dp when pill visible) | ✅ | `bottomContentPadding: Dp` + `pillNavConnection` params on all 3 tab screens |
| Both platforms compile; no navigation dead ends | ✅ | Gate green; manual back-matrix traced in review |

### Notes

- Runtime visual verification (hide-on-scroll, tab switching screenshots) deferred — no device/emulator this pass; flagged as standing gap in walkthrough.
