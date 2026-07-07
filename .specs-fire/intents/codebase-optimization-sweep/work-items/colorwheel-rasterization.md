---
id: colorwheel-rasterization
title: ColorWheel rasterization — stop re-rendering 40 gradient rings per drag frame
intent: codebase-optimization-sweep
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-028
completed_at: 2026-07-07T14:19:55.982Z
---

# Work Item: ColorWheel rasterization

## Description

Worst UI hotspot found. The HSV wheel Canvas redraws everything on every drag frame.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `ui/components/ColorWheel.kt:99-114` | HIGH | 40 concentric rings, each a `Brush.sweepGradient` from ~37 `hsvToColor` calls = ~1480 color computations + 40 brush allocations per draw; `selectorPosition` read in same DrawScope (line 125) → full wheel re-render every drag frame | Rasterize static wheel once into `ImageBitmap` (remember keyed by size); draw only selector overlay per frame — or split selector into separate Canvas layer |
| `ui/components/ColorWheel.kt:94-96` | MED | `(0..360 step 5).map { hsvToColor(...) }` — 73-element list built and discarded on every draw | Delete dead expression |

## Acceptance Criteria

- [ ] Static wheel rendered once per size (cache invalidates on size change), not per frame
- [ ] Drag frame draws only selector overlay (+ cached bitmap blit)
- [ ] Dead 73-element allocation removed
- [ ] Wheel looks pixel-identical (rings, gradient, selector); drag behavior unchanged
- [ ] Works on both Android and desktop render paths

## Technical Notes

`ImageBitmap` + `Canvas(bitmap)` raster once, or `drawWithCache`. Keep selector in the same Canvas but read `selectorPosition` only in the overlay pass after cached blit — simplest is `drawWithCache { onDrawBehind { drawImage(cached) ; drawSelector() } }` where cache rebuild keys on size. Verify no blurriness on HiDPI desktop (raster at px size, not dp).

## Dependencies

(none)
