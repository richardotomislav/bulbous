---
id: complete-spanish-localization
title: Complete Spanish localization and kill hardcoded strings
intent: screen-redesign-calm-glow
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T22:40:54.658Z
---

# Work Item: Complete Spanish localization and kill hardcoded strings

## Description

`values/strings.xml` has ~219 entries; `values-es/strings.xml` only ~120 — roughly half the UI silently falls back to English, producing the mixed-language screens in the 2026-06-29 screenshots ("Groups" beside "Mis bombillas", "Minimal energy mode" under "Luz Nocturna"). Complete the ES set and sweep remaining hardcoded strings.

## Acceptance Criteria

- [ ] Every key in `composeApp/src/commonMain/composeResources/values/strings.xml` has a counterpart in `values-es/strings.xml` (diff scripted in run log; translations natural Spanish, consistent tone — bombilla(s), not mixed bombilla/foco; placeholders %1$s etc. preserved exactly).
- [ ] grep sweep of ui/screens + ui/components for quoted user-visible literals (excluding content descriptions already resourced, units like "K"/"%", and log strings) — any found migrated to resources with both locales.
- [ ] Android-native strings.xml (androidMain res — tile/controls/widget strings, including any added by android-integration-facade) also fully mirrored in values-es.
- [ ] App runs in es locale showing no English in: bulb list, control, manage, settings, onboarding, scanning, dialogs, tile dialog. Screenshot proof in run log.
- [ ] No key deletions/renames (avoid breaking references); both platforms compile.

## Technical Notes

Pure mechanical + translation — ideal haiku item. Watch pluralization: if quantity strings exist ("N bulbs active" / "N/M bombillas activas"), keep the existing format-string approach; do not introduce plurals API unless already used. Runs any time; scheduling it LAST in the intent catches strings added by the other redesign items — recommended final item.

## Dependencies

(none — schedule last in run to catch new strings)
