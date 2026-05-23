---
id: android-native-stack-audit
title: Android Native Stack Audit & Polish
status: completed
created: 2026-05-15T18:47:18Z
completed_at: 2026-05-15T18:51:50.060Z
---

# Intent: Android Native Stack Audit & Polish

## Goal

Analyze and polish the Android native stack (Quick Tiles, Device Controls, and Glance Widget) to ensure 100% reliability, responsiveness, and visual consistency with the app's theme.

## Users

Android users who rely on system-level integrations for quick access to their WiZ bulbs.

## Problem

Native components like TileServices and ControlsProviderServices often run in restricted contexts where state desynchronization or "NetworkOnMainThread" exceptions can occur if not handled with extreme care. Additionally, the widget needs to strictly follow the app's design language.

## Success Criteria

- Quick Tiles correctly reflect aggregated bulb states and handle rapid toggles without blocking.
- Device Controls (Power Menu) are reactive, resource-efficient, and handle discovery events gracefully.
- The Glance widget uses `GlanceTheme`, responds to system theme changes, and updates reliably via the `WidgetUpdater`.
- Zero stability issues or ANRs in native service components.

## Constraints

- Must target Android API 24+ for Tiles, API 30+ for Controls, and Glance for the Widget.
- ALL network I/O must remain on `Dispatchers.IO`.
- Must use the centralized `BulbRepository` for state and operations.

## Notes

(none)
