# Intent Brief: Audit, Polish and Cleanup

## Goal
Perform a comprehensive audit of the WiZ Bulb Controller application to identify and fix "hidden" bugs, optimize platform-specific behaviors, improve repository robustness, and clean up the workspace from redundant audit/log files.

## Context
The app has reached a state where most features are implemented, but there are minor UI inconsistencies, inefficient platform-specific implementations, and a cluttered project root. The user wants to ensure no "hidden bugs" pollute the app.

## Success Criteria
- [ ] UI string mismatches in `BulbControlScreen` are corrected.
- [ ] JVM `WifiManager` is optimized to reduce `netsh` process spawning frequency.
- [ ] `BulbRepository` global operations handle partial failures and report errors correctly.
- [ ] Project root is free of auxiliary audit (`audit_*.md`) and temporary log files.
- [ ] App compiles and runs without regression.

## Constraints
- Maintain existing architecture (StateFlow, Repository, Protocol).
- Do not introduce breaking changes to the WiZ UDP protocol implementation.
- Preserve the "One UI" design principles.
