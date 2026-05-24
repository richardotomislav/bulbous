---
id: remove-github-ci
title: Remove GitHub CI Workflow
status: completed
created: 2026-05-24T13:35:00+02:00
completed_at: 2026-05-24T11:38:10.298Z
---

# Intent: Remove GitHub CI Workflow

## Goal

Delete the GitHub Actions CI workflow to prevent automatic build runs on push and pull requests.

## Users

Developers who push code changes to the repository.

## Problem

The CI workflow triggers on every push and always fails, which clutters GitHub commit histories and PRs with failing checks.

## Success Criteria

- The file .github/workflows/ci.yml is deleted.
- GitHub Actions CI is disabled and does not trigger on future pushes.
- Other .github configurations (such as agents and prompts) are left untouched.

## Constraints

- No emojis anywhere in the codebase or project files (Rule AGENTS.md).

## Notes

(none)
