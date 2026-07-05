---
run: run-wiz-v3-jetpackcompose-023
work_item: create-fire-standards
intent: workspace-hygiene
mode: autopilot
checkpoint: none
approved_at: auto (full-auto policy, user-approved 2026-07-05)
---

# Implementation Plan: Run 023 (batch — 3 autopilot items)

## Work Item: create-fire-standards

### Approach
Generate the five missing `.specs-fire/standards/` documents from the project-init templates, filled with facts fixed during 2026-07-05 planning (Koin DI decision, amber Calm+Glow design system, KMP structure, testing via commonTest/jvmTest). Delegated to a Sonnet implementer agent with the work item as spec.

### Files to Create
| File | Purpose |
|------|---------|
| `.specs-fire/standards/constitution.md` | Git workflow, TODO.md convention, security basics |
| `.specs-fire/standards/tech-stack.md` | KMP + CMP stack, Koin, UDP protocol facts |
| `.specs-fire/standards/coding-standards.md` | Naming, tokens-only UI rule, Result errors, AppLogger |
| `.specs-fire/standards/testing-standards.md` | commonTest, jvmTest command, mock-wiz |
| `.specs-fire/standards/system-architecture.md` | Layer map + single-repository rule |

### Files to Modify
| File | Changes |
|------|---------|
| (none) | |

### Tests
Docs-only item — verification = files exist, content matches work-item acceptance criteria.

---

## Work Item: purge-root-pollution

### Approach
Delete AI-session scratch, 80 MB PDF, unused AI tool configs; move design references to `docs/design/`; clean `.gitignore`. CORRECTION applied: `package.json`/`package-lock.json`/`node_modules` KEPT (FIRE scripts require the `yaml` package). Verify `new_icons/` merged before deleting. Compile check after.

### Files to Create
| File | Purpose |
|------|---------|
| `docs/design/` (moves) | one_ui_design_spec.md, one-ui-design-kit-llm-reference-v8-5.md, `Wiz bulbs app redesign/` |

### Files to Modify
| File | Changes |
|------|---------|
| `.gitignore` | Remove stale entries (index.html, styles.css, script.js, *.skill); keep node_modules/ |
| `package.json` | Add "//" purpose comment (FIRE tooling deps) |

### Deletions
`plan/`, `implementation/`, `context-build/`, `scout_findings*.md`, `researcher_findings*.md`, `progress.md`, `WINDOWS_COMPILE_SUMMARY.md`, `docs/audit/`, `One UI Design Kit (Community)-1.pdf`, `.vibe/`, `.opencode/`, `.gemini/`, `.agent/`, `new_icons/` (only if verified merged).

### Tests
`./gradlew.bat :composeApp:compileDebugKotlin` must pass post-purge.

---

## Work Item: gate-debug-log-server

### Approach
Gate HttpLogServer startup behind debuggable-build check (Android) and system property (desktop); extract the duplicated ~200-line HTML log page into a commonMain `LogPageHtml.kt`; optional log rotation if trivial. Delegated to Sonnet implementer agent.

### Files to Create
| File | Purpose |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/util/LogPageHtml.kt` | Shared HTML template for log viewer |

### Files to Modify
| File | Changes |
|------|---------|
| `composeApp/src/androidMain/.../BulbousApplication.kt` | Start server only when FLAG_DEBUGGABLE |
| `composeApp/src/jvmMain/.../main.kt` | Start server only when -DenableLogServer=true |
| `composeApp/src/androidMain/.../util/HttpLogServer.android.kt` | Consume shared HTML; keep socket plumbing |
| `composeApp/src/jvmMain/.../util/HttpLogServer.jvm.kt` | Consume shared HTML; keep socket plumbing |

### Tests
Compile both targets; debug-mode manual check documented in test report.
