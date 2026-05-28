---
id: fix-windows-hidpi-properties
title: Update Windows DPI properties in main entry point
intent: fix-windows-hidpi-scaling
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-24T14:08:00Z
run_id: run-wiz-v3-jetpackcompose-019
completed_at: 2026-05-24T12:10:18.882Z
---

# Work Item: Update Windows DPI properties in main entry point

## Description

Replace the incorrect skiko.rendering.mode property with sun.java2d.dpiaware=true to ensure Windows registers the app as DPI-aware and prevents blurry bitmap stretching.

## Acceptance Criteria

- [ ] The typo skiko.rendering.mode property is removed.
- [ ] System.setProperty("sun.java2d.dpiaware", "true") is called early in main().
- [ ] The application builds and runs successfully on Windows.

## Technical Notes

Configure the JVM system property `sun.java2d.dpiaware` to `"true"` on startup in `main.kt` before AWT/Compose initialization.

## Dependencies

(none)
