---
id: android-crash-startup-fix
title: Fix Android Crash on Startup
status: completed
created: 2026-05-15T19:21:00Z
completed_at: 2026-05-15T19:24:49.920Z
---

# Intent: Fix Android Crash on Startup

## Goal

Resolve the immediate crash occurring when the application is launched on Android devices, ensuring a stable startup experience.

## Users

Android users of the WiZ Bulbous application.

## Problem

The application crashes instantly upon launch with a `java.lang.IllegalArgumentException: Invalid color value currentColor`. This is caused by the use of `currentColor` in several vector drawable resources (`ic_bulb_standard.xml`, `ic_bulb_ceiling.xml`, etc.), which is not supported by the Compose Multiplatform resource parser on Android.

## Success Criteria

- [ ] All vector drawables containing `currentColor` are fixed to use standard hex values.
- [ ] The application launches successfully on a physical Android device or emulator without crashing.
- [ ] Bulb icons are correctly rendered and tinted in the UI.

## Constraints

- Fix must be applied to `commonMain` resources to ensure consistency across platforms.
- Must maintain the ability to tint the icons dynamically in the UI.

## Notes

The following files were identified as containing the invalid `currentColor` value:
- `ic_bulb_standard.xml`
- `ic_bulb_ceiling.xml`
- `ic_bulb_floor.xml`
- `ic_bulb_desk.xml`
- `ic_bulb_wall.xml`
- `ic_bulb_strip.xml`
