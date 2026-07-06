# Review Report: run-wiz-v3-jetpackcompose-026

Batch run — one section appended per work item. Review policy (per revised plan): reviewer agent for high-structural-risk items (nav, list-calm, control+scenes, manage-split); compile+grep gate only for autopilot items.

---

## Work Item: floating-pill-navigation

Reviewed prior to final gate (cavecrew-reviewer pass, previous session). Findings applied before recompile:

- Always-composed TabHost chosen over `rememberSaveable` (unresolved reference in this KMP commonMain) — hidden tabs clipped to 0dp, not disposed; verified no `LaunchedEffect`/side-effects fire in hidden Manage/Settings tabs.
- Screen signature contract (`bottomContentPadding: Dp`, `pillNavConnection: NestedScrollConnection?`) wired into all 3 tab screens' scroll containers, not left as unused params.
- `glassFill` token dedup applied (ExtendedColors + OneUiDialog consume single token).
- Token compliance verified: no new raw `Color(0x…)` or shape `.dp` outside `ui/theme`.

Final verification gate: both compile targets green (see test-report.md).

---

## Work Item: redesign-bulb-list-calm

cavecrew-reviewer (Sonnet) pass on full group-B diff. One finding, fixed:

- 🟡 `CollapsingHeader.kt`: collapse fraction derived from `LazyListState` went stale when content switched to EmptyState/placeholder (detached list keeps reporting old layoutInfo) → pinned title faded out leaving orphan action icons — the exact regression the acceptance criteria forbid. **Fix applied:** `forceCollapsed: Boolean` param; BulbListScreen passes `isInitializing || bulbs.isEmpty()`. Re-gated green.

Verified clean: no new side-effects (always-composed safe), bottomContentPadding + pillNavConnection preserved, press-state semantics intact, token discipline (no raw colors/shapes), ES key addition valid.

---

## Work Items: scene-tile-grid + redesign-bulb-control-calm (group C, merged)

cavecrew-reviewer (Sonnet) pass on full group-C diff, including behavioral diff of BulbControlScreen.kt against 878-line HEAD version. One nit, fixed:

- 🟢 `ColorSection.kt:155`: magic luminance threshold `186` for check-glyph contrast. **Fix applied:** extracted `LightSwatchLuminance` const with doc comment. Re-gated green.

Verified clean: no dropped behavior (rename/forget/offline-warning/kebab/ColorWheel/min-brightness clamps preserved), no `rememberSaveable`, token discipline holds (SceneStyles table in WizMessages.kt is the sanctioned exemption), no Compose-dependency leak concerns flagged for model-file consumers, no hardcoded user-visible literals, EN/ES keys 1:1.

---

## Work Item: fix-manage-screen-overflow-split (group D)

cavecrew-reviewer pass on full split diff (1611-line HEAD version vs new scaffold + 4 section files + EntityCard + relocated OneUiSegmentedTabRow). One finding, rejected as false positive:

- 🔴→dismissed `ManageBulbsScreen.kt:123`: "`topAppBarColors()` used with `MediumTopAppBar`, should be `mediumTopAppBarColors()`". `mediumTopAppBarColors()` is the deprecated API this run eliminates elsewhere; `topAppBarColors()` with explicit `containerColor` + `scrolledContainerColor` is the intended replacement and overrides the defaults that differ between the two. Compile green, no visual delta. No change.

Verified clean per focus checks: behavior parity (group create/delete, home CRUD, hide/unhide, move-to-home, delete, reorder, add-bulbs tab all wired), duplicate-key crash fix preserved (physicalBulbs filter, ManageBulbsScreen.kt:75), overflow fix structure confirmed (EntityCard weighted two-line + kebab), HomeDialog 24-char limit, token discipline, no hidden-tab side effects.

---

## Work Items: redesign-settings-calm, redesign-onboarding-scanning-calm, complete-spanish-localization (groups E/F/G)

Per plan review policy: orchestrator compile + grep gates only (no reviewer agent). All grep sweeps clean (`rememberSaveable`, color/shape literals, `Monospace`, `SwitchDefaults`); scripted EN/ES key diff 0-missing/0-dupes; both compile targets + full `jvmTest` green at run end (see test-report.md).
