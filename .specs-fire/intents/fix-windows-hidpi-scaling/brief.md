---
id: fix-windows-hidpi-scaling
title: Fix Windows HiDPI Scaling
status: completed
created: 2026-05-24T14:08:00Z
completed_at: 2026-05-24T12:10:18.899Z
---

# Intent: Fix Windows HiDPI Scaling

## Goal

Ensure the desktop JVM application scales correctly and sharply across multiple monitors with different DPI/scaling settings on Windows (specifically 1440p/2K at 125% and 1080p at 100%).

## Users

Windows desktop users with multi-monitor / mixed-DPI scaling configurations.

## Problem

The application appears blurry on a 2K monitor configured with 125% scale, and only becomes sharp when dragged to a secondary 1080p monitor configured at 100% scale. This indicates the application process is not declaring itself properly DPI-aware to Windows, prompting Windows to perform bitmap-scaling (stretching) on the higher-DPI screen. Additionally, the app currently sets `skiko.rendering.mode` which is a typo for `skiko.renderApi` and does not set `sun.java2d.dpiaware`.

## Success Criteria

- The application is crisp, clear, and properly proportioned on both the 1440p (125% scale) and 1080p (100% scale) displays.
- Dynamic resizing and scale adjustments happen correctly and sharply when the window is dragged between displays.

## Constraints

- Pure Kotlin/Compose Multiplatform configuration (avoid native code or external platform channels if possible).
- No emojis anywhere in the codebase.
- Maintain existing codebase structure and documentation standards.

## Notes

Based on research from `pano-scrobbler`, setting `sun.java2d.dpiaware = true` at startup ensures the AWT/JVM process is registered as DPI-aware on Windows, allowing it to scale natively instead of relying on Windows bitmap stretching.
