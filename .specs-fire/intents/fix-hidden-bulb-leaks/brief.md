---
id: fix-hidden-bulb-leaks
title: Filter Hidden Bulbs across Integrations
status: completed
created: 2026-05-24T01:51:00Z
completed_at: 2026-05-23T23:55:08.950Z
---

# Intent: Filter Hidden Bulbs across Integrations

## Goal

Ensure that bulbs marked as hidden (isHidden = true) do not show up in platform integration layers (Desktop Tray, Android Widgets, Device Controls, Quick Settings) and are not affected by home global actions.

## Users

Users who want to hide specific bulbs from their integrations or home control actions.

## Problem

Hidden bulbs are currently visible in the system tray, Glance widgets, Quick Settings, Device Controls, and are toggled by global actions.

## Success Criteria

- Hidden bulbs are not listed in the Desktop system tray.
- Hidden bulbs do not appear on the Android Glance widgets.
- Hidden bulbs do not appear on Android Device Controls (Power Menu).
- Hidden bulbs do not appear on the Android Quick Settings tile, nor do they count towards active/total counts.
- Hidden bulbs are unaffected by global home-wide actions (toggleAll, setGlobalBrightness, etc.).

## Constraints

- Must not break existing bulb listing or management in the main application settings.

## Notes

(none)
