---
id: workspace-hygiene
title: Workspace Hygiene & FIRE Standards
status: completed
created: 2026-07-05T12:00:00Z
completed_at: 2026-07-05T16:07:32.878Z
---

# Intent: Workspace Hygiene & FIRE Standards

## Goal

Clean the repository working tree of accumulated AI-session artifacts and oversized binaries, relocate design references to a canonical `docs/design/` location, and create the missing `.specs-fire/standards/` documents that all subsequent FIRE builder runs depend on.

## Users

Developers and AI implementer agents working in this repo. Every later run reads standards; every clone pays for root pollution.

## Problem

- `.specs-fire/standards/` does not exist. FIRE builder skills (run-plan, run-execute, code-review) expect constitution/tech-stack/coding-standards/testing-standards to exist; without them every run improvises.
- Repo root contains ~10 AI-session scratch dirs/files, an 80.4 MB PDF, unused Node artifacts (`package.json`), and 4 unused AI-tool config dirs (`.vibe/`, `.opencode/`, `.gemini/`, `.agent/`).
- Design references (`one_ui_design_spec.md`, `one-ui-design-kit-llm-reference-v8-5.md`, `Wiz bulbs app redesign/`) are scattered at root but still needed as implementation reference for the redesign intent.

## Success Criteria

- `.specs-fire/standards/` contains constitution.md, tech-stack.md, coding-standards.md, testing-standards.md, system-architecture.md reflecting decisions in this planning cycle (Koin DI, amber Calm+Glow design system, KMP structure).
- Repo root contains only: build files, composeApp/, gradle/, docs/, tools/ (if kept), README.md, AGENTS.md, TODO.md, and active AI config dirs (.specsmd/, .specs-fire/, .claude/, .github/, .opencode kept only if user uses it — per decision: delete).
- Design references live under `docs/design/` and are referenced by path from work items.
- `.gitignore` contains no stale non-Kotlin entries.

## Constraints

- Do NOT delete `tools/mock-wiz/` yet — verify unused first; it may serve the test-harness work item in architecture-detox.
- Git history rewrite (purging the 80 MB PDF from history) is explicitly OUT of scope — working-tree removal only.
- `AGENTS.md`, `TODO.md`, `README.md` stay (repo convention).

## Notes

Execution order: this intent runs FIRST. `create-fire-standards` before everything, since all later builder runs load standards.
User approved full cleanup scope on 2026-07-05: AI scratch + PDF + design-docs move + unused AI tool configs.
