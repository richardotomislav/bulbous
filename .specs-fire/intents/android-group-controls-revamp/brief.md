---
id: android-group-controls-revamp
title: Android Group Controls Revamp
status: completed
created: 2026-05-24T12:59:00Z
completed_at: 2026-05-24T11:12:28.658Z
---

# Intent: Android Group Controls Revamp

## Goal

Revamp the Android Home Screen Widget, Quick Settings TileService, and Device Controls (`ControlsProviderService`) to fully support and integrate the new bulb grouping feature alongside individual bulbs.

## Users

Android users of the WiZ Bulbous app relying on quick system controls.

## Problem

The inclusion of bulb groups made the widget, quick settings, and device control systems outdated. They do not handle grouped entities, which diminishes the user experience of controlling entire groups easily from Android system surfaces.

## Success Criteria

- Quick Access Device Controls and Widgets display both individual bulbs and groups.
- Groups and individual bulbs are visually distinguished as different entities.
- Users can toggle (on/off) and adjust brightness for groups through Device Controls.
- Quick Settings TileService is updated to support groups.
- Actions performed on a group via any of these surfaces apply to all underlying bulbs simultaneously.

## Constraints

- Must conform to Android 11+ Device Controls (`ControlsProviderService`) API.
- Must use Glance AppWidgets for the Home Screen widget.
- Must handle both `ToggleTemplate` and `RangeTemplate` for group controls.

## Notes

(none)
