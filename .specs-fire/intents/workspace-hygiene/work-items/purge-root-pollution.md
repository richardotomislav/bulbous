---
id: purge-root-pollution
title: Purge root pollution and relocate design docs
intent: workspace-hygiene
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-023
completed_at: 2026-07-05T16:00:20.093Z
---

# Work Item: Purge root pollution and relocate design docs

## Description

Remove AI-session scratch artifacts, the 80 MB design PDF, unused Node files, and unused AI-tool config directories from the working tree. Move design references into `docs/design/`. Clean `.gitignore`. User approved full scope 2026-07-05.

## Acceptance Criteria

- [ ] Deleted: `plan/`, `implementation/`, `context-build/`, `scout_findings.md`, `scout_findings_windows.md`, `researcher_findings.md`, `researcher_findings_windows.md`, `progress.md`, `WINDOWS_COMPILE_SUMMARY.md`, `docs/audit/` (8 files).
- [ ] Deleted: `One UI Design Kit (Community)-1.pdf` (80.4 MB). Note in commit message that history purge is a separate future task.
- [ ] Deleted: `.vibe/`, `.opencode/`, `.gemini/`, `.agent/`. KEEP `.specsmd/`, `.specs-fire/`, `.claude/`, `.github/`.
- [ ] KEEP `package.json` + `package-lock.json` — CORRECTION 2026-07-05: FIRE run scripts (`.specsmd/fire/agents/builder/skills/run-execute/scripts/*.cjs`) `require('yaml')`; these files provide it. Add a `"//"` comment field in package.json documenting this purpose.
- [ ] `new_icons/` — first verify icons already exist in `composeApp/src/androidMain/res/mipmap-*` (compare file names/content); if merged, delete; if not, flag in run log and keep.
- [ ] Moved into `docs/design/`: `one_ui_design_spec.md`, `one-ui-design-kit-llm-reference-v8-5.md`, `Wiz bulbs app redesign/` (entire folder including the .dc.html export and screenshots).
- [ ] `.gitignore` cleaned of stale entries: `index.html`, `styles.css`, `script.js`, `*.skill`. KEEP `node_modules/` (FIRE tooling installs yaml there).
- [ ] `./gradlew.bat :composeApp:compileDebugKotlin` still succeeds after all removals (nothing referenced files that were deleted).
- [ ] `tools/mock-wiz/` KEPT (referenced by testing-standards; do not delete).

## Technical Notes

Grep before deleting: confirm no Kotlin/Gradle file references the deleted paths (audit already confirmed none do, but re-verify `docs/audit` and `new_icons` specifically). Work-item docs in later intents reference `docs/design/one_ui_design_spec.md` and `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html` — the move MUST land before design-system-foundation runs.

## Dependencies

(none)
