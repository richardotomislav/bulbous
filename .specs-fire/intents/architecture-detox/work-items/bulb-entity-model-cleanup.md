---
id: bulb-entity-model-cleanup
title: Bulb entity model cleanup — isGroup + Wiz/Bulbous naming
intent: architecture-detox
complexity: medium
mode: confirm
status: completed
depends_on:
  - introduce-koin-single-repository
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T18:03:48.390Z
---

# Work Item: Bulb entity model cleanup — isGroup + Wiz/Bulbous naming

## Description

The "is this a group" concept is encoded as `mac.startsWith("group_")` string magic duplicated in 15+ places (BulbRepository ×10+, BulbViewModel, BulbousTileService.kt:64-65, BulbousControlsService.kt:59+84, widgets). Replace with a single source of truth on the model. Also finish the half-done Wiz→Bulbous rename where file names and class names disagree.

## Acceptance Criteria

- [ ] `WizBulb` gains `val isGroup: Boolean get() = mac.startsWith(GROUP_MAC_PREFIX)` and companion `const val GROUP_MAC_PREFIX = "group_"` (single definition; move to `BulbousConstants.kt` if a constant already lives there).
- [ ] Every `startsWith("group_")` / `!startsWith("group_")` call site replaced with `bulb.isGroup` / `!bulb.isGroup` (grep for `group_` must return only the constant definition + persistence code that builds group macs).
- [ ] Helper extensions where lists are filtered: `List<WizBulb>.physical()` and `List<WizBulb>.groups()` in the model file; used by TileService/ControlsService/ViewModel filter sites.
- [ ] File/class alignment (rename FILES to match classes — classes keep their names to avoid mass churn): `BulbousBulb.kt`→`WizBulb.kt` (contains `WizBulb`), `BulbousError.kt`→`WizError.kt` (`WizError`), `BulbousMessages.kt`→`WizMessages.kt` (`WizRequest`/`WizResponse`). Alternative acceptable if simpler after inspection: rename classes to Bulbous* instead — pick ONE convention, apply consistently, note choice in run log.
- [ ] `FileBulbStorage.kt` (jvmMain) renamed to carry no false expectation — it is JVM-only but has no `.jvm.kt` suffix; either rename to `FileBulbStorage.jvm.kt` convention or document why not (it is not an `actual`).
- [ ] Persisted data unaffected: storage keys and serialized field names unchanged (verify by loading pre-change persisted JSON/SharedPreferences in manual smoke test).
- [ ] Tests green; both platforms compile.

## Technical Notes

Do renames with git mv to preserve history. `isGroup` as computed property (not stored field) means zero serialization impact. Sealed-type refactor (`BulbEntity.Physical`/`BulbEntity.Group`) considered and REJECTED for now — too invasive for the payoff while the redesign intents are queued; revisit later.

## Dependencies

- introduce-koin-single-repository
