---
run: run-wiz-v3-jetpackcompose-019
work_item: fix-windows-hidpi-properties
intent: fix-windows-hidpi-scaling
mode: autopilot
checkpoint: none
approved_at: 2026-05-24T14:09:00Z
---

# Implementation Plan: Update Windows DPI properties in main entry point

## Approach

We will modify the main entry point for the desktop JVM application (`main.kt`) to ensure proper High-DPI (HiDPI) scaling on Windows. 

Specifically, we will:
1. Remove the invalid/unrecognized system property `skiko.rendering.mode`. Skiko uses `skiko.renderApi` for forcing specific backends, but the app was defaulting to Direct3D anyway because of this typo.
2. Remove `sun.java2d.uiScale.enabled=true`. In modern JDK versions (Java 9+), automatic scaling is enabled by default.
3. Configure `System.setProperty("sun.java2d.dpiaware", "true")` early in `main()` before AWT/Skiko initialization. This tells Windows that the Java process is DPI-aware, preventing the OS from applying blurry bitmap scaling (stretching) on monitors with scaling greater than 100% (such as a 1440p monitor at 125%). Compose Desktop/Skiko will instead perform the scaling natively and sharply.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` | Set `sun.java2d.dpiaware = "true"`, remove `skiko.rendering.mode` and `sun.java2d.uiScale.enabled`. |

## Technical Details

We will edit the top of `fun main()`:
```kotlin
fun main() {
    // Configure Java2D/AWT to be DPI-aware on Windows to prevent blurry OS-level bitmap stretching
    System.setProperty("sun.java2d.dpiaware", "true")
```

---
*Plan approved at checkpoint. Execution follows.*
