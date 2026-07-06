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

---

## Work Item: redesign-bulb-list-calm

### Gate Results (2026-07-06)

- Compile gate: `:composeApp:compileKotlinJvm :composeApp:compileDebugKotlin` → **BUILD SUCCESSFUL** ×2 (post-impl, post-review-fix)
- `mediumTopAppBarColors` deprecation warning in BulbListScreen.kt eliminated

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| CollapsingHeader replaces MediumTopAppBar; never orphan icons | ✅ | New shared `CollapsingHeader.kt`; `forceCollapsed` guard added after review for empty/placeholder states |
| 3 card states distinct (default / ON accentWeak+glow / pressed surfaceContainerHigh) | ✅ | BulbCard.kt rewrite; pale-lavender tint removed; glow behind SquircleIconBox only |
| OFF (ink3 + "Off") vs OFFLINE (statusOffline dot + "Offline") vs loading (progress ring) | ✅ | BulbCard + GroupCardCompact; `bulb_offline` ES key added |
| BulbousSlider/BulbousSwitch in GlobalControlsCard; trackInactive visible in light | ✅ | Containers moved to `surface`; switch track override removed |
| Pill extended-FAB, primary, flat, above nav | ✅ | ExtendedFloatingActionButton, zero elevation, offset via bottomContentPadding |
| Row rhythm preserved | ✅ | Grouped-card pattern untouched |
| Both platforms compile | ✅ | Gate green; screenshots deferred (standing gap) |

---

## Work Item: scene-tile-grid

### Gate Results (2026-07-06)

- Compile gate: `:composeApp:compileKotlinJvm :composeApp:compileDebugKotlin` → **BUILD SUCCESSFUL** ×2 (post-impl, post-review-nit-fix)
- `ContextualFlowRow` deprecation warnings (old chip layout) eliminated

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| 36 FilterChips → gradient tile grid, 3 columns | ✅ | New `ui/components/SceneTileGrid.kt` (non-lazy chunked Rows — safe inside parent LazyColumn) |
| Category grouping: Whites / Moods / Colors & Party / Seasonal / Functional | ✅ | `SceneCategory` enum + headers; 36/36 scene ids styled (grid shows 35 — Night Light lives in Modes section, matching old chips) |
| `SceneStyle` data table beside scene defs | ✅ | Appended to `model/WizMessages.kt` next to `WizScene` (sanctioned Color-literal exemption) |
| Selection state + tap-to-apply preserved | ✅ | Primary selection ring; `setScene` callback verbatim; haptic feedback |
| Scene names localized EN+ES | ✅ | 34 `scene_*` + 5 `scene_category_*` keys added to both locales |

---

## Work Item: redesign-bulb-control-calm

### Gate Results (2026-07-06)

- Compile gate: **BUILD SUCCESSFUL** both targets (shared gate with scene-tile-grid — same-file merge per plan)
- `largeTopAppBarColors` deprecation in BulbControlScreen.kt eliminated

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| Screen decomposed: scaffold <400 lines + section files | ✅ | BulbControlScreen.kt 878→357; new `ui/screens/control/{PowerSection,BrightnessSection,ColorSection,ModesSection}.kt` |
| Power button: primary fill ON + glow token, surfaceContainerHigh OFF | ✅ | PowerSection.kt — `glow` radial behind ON state, `ink2` glyph OFF |
| Temperature slider uses `TemperatureGradientStops` | ✅ | ColorSection.kt TemperatureSection; K value in primary, Warm/Cool labels ink3 |
| 6 preset swatches + conic "more colors" → ColorWheel in glass dialog | ✅ | ColorSection.kt; sweepGradient swatch opens OneUiDialog with ColorWheel |
| CollapsingHeader with back arrow | ✅ | Consumed from shared component; back arrow row above pinned bar (component has no leading slot); power + kebab pinned actions |
| Section rhythm (ControlSectionCard) | ✅ | Shared card in BrightnessSection.kt: ink2 header, card radius, Spacing rhythm |
| No dropped behavior vs old screen | ✅ | Reviewer diffed vs HEAD: rename, forget, offline warning, kebab, min-brightness clamps all preserved |

---

## Work Item: fix-manage-screen-overflow-split

### Gate Results (2026-07-06, this session)

- Compile gate: `:composeApp:compileKotlinJvm :composeApp:compileDebugKotlin` → **BUILD SUCCESSFUL** (both targets)

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| Bulb row: two-line weighted text + status + single kebab menu | ✅ | `EntityCard.kt` — title/subtitle Column `weight(1f)`, maxLines=1, Ellipsis; kebab `DropdownMenu` in BulbsSection.kt:229 |
| HomeDialog name maxLength 24 | ✅ | `HOME_NAME_MAX_LENGTH` guard in ManageDialogs.kt:324 |
| File split: scaffold <300 lines + 4 section files | ✅ | ManageBulbsScreen.kt 1611→257; manage/{HomesSection,GroupsSection,BulbsSection,ManageDialogs}.kt |
| Generic EntityCard unifies Home/Group/ManagedBulb cards | ✅ | `ui/components/EntityCard.kt` consumed by all three sections |
| OneUiSegmentedTabRow moved to ui/components/ | ✅ | File relocated |
| Duplicate-key crash fix survives | ✅ | physicalBulbs filter preserved (ManageBulbsScreen.kt:75, commented) |
| Both platforms compile | ✅ | Gate green; screenshots deferred (standing gap) |

Post-hoc cavecrew-reviewer pass: see review-report.md.

---

## Work Item: redesign-settings-calm

### Gate Results (2026-07-06, this session)

- Compile gate: **BUILD SUCCESSFUL** (both targets)
- Constraint grep clean: no `rememberSaveable`, no `Color(0x…)`/`RoundedCornerShape(Ndp)` literals

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| LargeTopAppBar → shared CollapsingHeader | ✅ | LazyColumn + CollapsingHeaderTitle first item, BulbListScreen pattern |
| Rows grouped into Calm cards (Appearance / About), ink2 labels, 56/72dp anatomy preserved | ✅ | Existing SettingsItem composables reused inside `BulbousShapes.card` groups |
| All switches BulbousSwitch, zero SwitchDefaults | ✅ | Grep clean |
| Glassmorphism relabeled to actual behavior, EN+ES | ✅ | "Frosted dialogs" / "Diálogos esmerilados" (same keys) |
| Theme control | ✅ | Existing dark/system toggle rows kept (2 toggles, not 3 discrete options — spec's fallback) |
| Bottom padding for pill nav; both compile | ✅ | bottomContentPadding in LazyColumn contentPadding; screenshots deferred |

---

## Work Item: redesign-onboarding-scanning-calm

### Gate Results (2026-07-06, this session)

- Compile gate: **BUILD SUCCESSFUL** (both targets)
- Constraint grep clean: no `rememberSaveable`, no color/shape literals, no `Monospace` remaining

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| Onboarding: SquircleIconBox 52dp + glow radial, title/subtitle scale, pill CTA | ✅ | Radial brush from `glow` token → transparent; `BulbousShapes.pill` CTA |
| Scanning: fixed header (IP + primary progress) + scrolling discovered-bulb card list, no layout jump | ✅ | Fixed header → scroll region → fixed footer; AnimatedVisibility slide+fade per row |
| Monospace log removed from primary UI, behind details toggle | ✅ | `show_debug_details` toggle, collapsed default, plain `remember` |
| Theme tokens exclusively | ✅ | Grep clean |
| Flow transitions / first-boot unchanged | ✅ | Public signatures + callbacks preserved verbatim; App.kt untouched |
| Both compile; screenshots | ✅ / deferred | Gate green; screenshots standing gap |

---

## Work Item: complete-spanish-localization

### Gate Results (2026-07-06, this session)

- Compile gate: **BUILD SUCCESSFUL** (both targets)
- Scripted key diff: EN 230 keys, ES 232 (230 + 2 legacy extras) — **0 missing, 0 duplicates**
- androidMain res values-es: already 1:1 mirrored (0 missing)

### Acceptance Criteria Validation

| Criterion | Status | Evidence |
|-----------|--------|----------|
| Every EN key has ES counterpart | ✅ | comm-diff = 0 missing; placeholders (%1$s etc.) preserved |
| Hardcoded literal sweep of ui/ | ✅ | Only FloatingPillNav default labels ("Lights"/"Manage"/"Settings") — converted to required params (App.kt already passes stringResource); units/version/animation labels excluded |
| Android-native strings mirrored | ✅ | Pre-existing parity confirmed by diff |
| No key deletions/renames | ✅ | Additive only |
| ES-locale runtime screenshot proof | ⚠️ deferred | Standing no-device gap (same as all run-026 items) |

---

## Run-End Full Suite (2026-07-06)

- `:composeApp:compileKotlinJvm :composeApp:compileDebugKotlin :composeApp:jvmTest` → **BUILD SUCCESSFUL** (jvmTest suite green, no failures)
