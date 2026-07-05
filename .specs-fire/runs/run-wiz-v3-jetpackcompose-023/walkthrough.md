---
run: run-wiz-v3-jetpackcompose-023
work_item: create-fire-standards, purge-root-pollution, gate-debug-log-server
intent: workspace-hygiene, architecture-detox
generated: 2026-07-05T16:08:00Z
mode: batch (3× autopilot, full-auto policy)
---

# Implementation Walkthrough: Run 023 — Hygiene Foundation

## Summary

First run of the 2026-07-05 four-run program. Created the missing FIRE standards documents (now loaded by every future run), purged ~110 MB of workspace pollution from the working tree (including the 80.4 MB One UI PDF), relocated design references to `docs/design/`, and closed a real security hole: the unauthenticated HTTP log server on port 8080 no longer starts in release builds. Implementation delegated to Sonnet agents; review fixes applied by orchestrator.

## Structure Overview

Three independent items: docs authoring (.specs-fire/standards/), working-tree surgery (deletions/moves), and a focused Kotlin change (server gating + HTML dedup + log rotation).

## Files Changed

### Created

| File | Purpose |
|------|---------|
| `.specs-fire/standards/constitution.md` (+4 siblings) | Project standards: git workflow, tech stack, coding, testing, architecture — encode Koin/amber-design/single-repository decisions |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/util/LogPageHtml.kt` | Shared log-viewer HTML (was byte-identical duplicated ~200 lines in 2 platform files) with HTML-escaping of log content |
| `docs/design/` | Relocated: one_ui_design_spec.md, one-ui-design-kit-llm-reference-v8-5.md, "Wiz bulbs app redesign/" export |

### Modified

| File | Changes |
|------|---------|
| `BulbousApplication.kt` | HttpLogServer starts only when FLAG_DEBUGGABLE; release logs disabled-notice |
| `jvmMain/main.kt` | HttpLogServer starts only with `-DenableLogServer=true` |
| `HttpLogServer.android.kt` / `.jvm.kt` | HTML extracted; only socket plumbing remains (platform quirks preserved) |
| `AppLogger.jvm.kt` | 5 MB single-rollover log rotation; rename-failure handling; broadened sink catch |
| `.gitignore` | Removed 4 stale non-Kotlin entries; kept node_modules/ |
| `package.json` | "//" field documenting FIRE-tooling purpose (correction: NOT deleted — FIRE scripts require yaml) |

### Deleted

`plan/`, `implementation/`, `context-build/`, `scout_findings*.md`, `researcher_findings*.md`, `progress.md`, `WINDOWS_COMPILE_SUMMARY.md`, `docs/audit/` (8 files), `One UI Design Kit (Community)-1.pdf` (80.4 MB), `.vibe/`, `.opencode/`, `.gemini/`, `.agent/`, `new_icons/` (verified byte-identical to res tree before deletion).

## Key Implementation Details

### 1. package.json correction
Planned deletion reversed during execution: FIRE run scripts (`init-run.cjs` etc.) `require('yaml')` — package.json/package-lock/node_modules are FIRE tooling infrastructure. Work item amended before execution; `yaml` installed.

### 2. Log page XSS fix (review finding)
Reviewer found `$logs` interpolated raw into `<pre>` — log lines carry user-controlled text (bulb names). `escapeHtml()` now applied at render. Also fixed: silent `renameTo` failure on Windows-locked log files.

## Security Considerations

| Concern | Approach |
|---------|----------|
| Unauthenticated :8080 log server in release | Gated: Android FLAG_DEBUGGABLE, desktop opt-in system property |
| Log content injection into served HTML | HTML entity escaping in LogPageHtml |

## Decisions Made

| Decision | Choice | Rationale |
|----------|--------|-----------|
| package.json fate | Keep + document | FIRE scripts require yaml package |
| new_icons/ | Delete | All 24 android files byte-identical to res tree |
| println in AppLogger console sink | Keep | It IS the logger's terminal backend; recursion otherwise |

## Deviations from Plan

`Wiz bulbs app redesign/` moved with plain `mv` (was untracked — no history to preserve). Everything else per plan.

## Dependencies Added

| Package | Why Needed |
|---------|------------|
| `yaml` (npm, dev tooling only) | FIRE run scripts — not part of app build |

## How to Verify

1. **Builds**
   ```bash
   ./gradlew.bat :composeApp:compileDebugKotlin :composeApp:compileKotlinJvm
   ```
   Expected: BUILD SUCCESSFUL (verified twice, incl. post-review-fix)

2. **Release gating**
   ```bash
   ./gradlew.bat :composeApp:assembleRelease
   ```
   Expected: logcat shows "log server disabled (release build)"; nothing listens on :8080

3. **Desktop opt-in**
   ```bash
   ./gradlew.bat :composeApp:run -DenableLogServer=true
   ```
   Expected: log page at http://localhost:8080 with escaped content

## Test Coverage

- Tests added: 0 (test harness is next run's first item)
- Status: compile-verified both targets; no existing tests to break (none exist yet)

## Ready for Review

- [x] All acceptance criteria met
- [x] Tests passing (compile gates; no suite exists yet)
- [x] No critical issues
- [x] Documentation updated (standards created; TODO.md pending commit step)
- [x] Developer notes captured

## Developer Notes

Git history still contains the 80 MB PDF blob — `git filter-repo` purge is a deliberate future task, do it before any public clone matters. Working tree is uncommitted; commit recommended before Run 2 (architecture-detox) starts touching Kotlin broadly.

---
*Generated by specs.md - fabriqa.ai FIRE Flow Run run-wiz-v3-jetpackcompose-023*
