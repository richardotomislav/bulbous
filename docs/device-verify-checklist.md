# Device-verify checklist — platform surfaces

Date: 2026-10-15. Ticket: #18 "Platform surfaces pass". Spec stories: 39-42 (quick settings tile,
device controls, home-screen widget, desktop tray), plus 15/21 (haptics) and 46 (accessibility).

Why this list exists: the tile, the device-controls panel, the Glance widget and the desktop tray
are system integrations that no `jvmTest` can exercise — they follow the spec's Testing Decisions
(UI and motion are verified by running the app; on-device smoke for haptics and Android surfaces).
This is the list of things a human must check on real hardware before the surfaces pass is closed.

## How to set up

- Android: install the debug build on a real device. Device Controls needs Android 11 (API 30)+;
  the Quick Settings tile Android 7 (API 24)+. The simulator is not enough for the tile/widget
  refresh behavior or the haptics.
- Desktop: run the app from the repo (`gradlew.bat :composeApp:run`) and use the real tray icon.
- Data the checks need: two bulbs in one Home, one Room with two members, one bulb marked hidden
  (Ajustes -> Hidden bulbs), and one bulb made unreachable (unplugged or its IP firewalled).
- Automated gate that must be green alongside this: `:composeApp:compileDebugKotlin :composeApp:jvmTest`.

## 1. Quick Settings tile (Android)

- [ ] The tile can be added from the Quick Settings editor and survives a device reboot.
- [ ] Exactly one visible entity: tapping toggles it directly (no dialog) and the tile updates.
- [ ] Several entities: tapping opens the picker — "all bulbs" first, then each Room, then each
      bulb — and each entry toggles exactly what it names; Cancel closes without side effects.
- [ ] No visible entity: tapping triggers a discovery scan instead of doing nothing dead.
- [ ] Tile state and status line match the visible, active-home set: all-on => active + "Todas
      encendidas" (EN "All on"), mixed => active + "on/total", all-off => inactive + "Todas
      apagadas" (EN "All off"), none => inactive + "Sin bombillas" (EN "No bulbs") — and the
      status line is never cut off mid-word at a real tile width.
- [ ] The tile icon follows the state: filled bulb while any visible bulb is on, outline while
      all are off (no black blob, no launcher icon).
- [ ] The picker (several entities) uses the app's light dialog, not the grey platform default,
      and its first entry reads "all bulbs (on)" only when every visible bulb is on.
- [ ] Hidden bulb: not counted in that status line and not listed in the picker.
- [ ] Pick the picker entry of a bulb, then hide it (or switch Home) before the tap lands: the
      tap fails visibly instead of commanding a bulb no surface shows.
- [ ] Room entry toggles the whole Room and the tile status follows.
- [ ] On the lock screen (`isLocked`): tapping still toggles (all-visible fallback) without
      showing the dialog, and nothing crashes.
- [ ] TalkBack reads the same status the shade shows (API 30+ state description; API 24-29 the
      content description fallback).
- [ ] With the target bulb unreachable, the tile shows the failure message rather than a silent
      no-op.
- [ ] After the OS kills the app process, the tile recovers: no crash, "loading" then a real
      status once the repository initializes.

## 2. Device Controls (Android 11+, power menu / home panel)

- [ ] Entries appear in the power-menu panel and can be pinned to the quick panel; Rooms appear as
      their own controls.
- [ ] Toggle off/on works and the panel state follows a change made in the app within ~1 s.
- [ ] The brightness slider drags smoothly, the bulb follows, and releasing mid-drag settles on the
      last value (no snap back to a stale reading).
- [ ] Hidden bulb: no entry at all.
- [ ] Subtitles: bulb on (dimming %) / off, Room on / off — correct in both EN and ES, and no LAN
      IP anywhere on the card (it is visible on the lock screen).
- [ ] TalkBack: the control button announces its action ("Turn on" / "Turn off") rather than a raw
      boolean.
- [ ] Unreachable bulb: the card is disabled (not a live-looking STATUS_OK control) and tapping it
      reports the failure, with no crash and no spinner stuck on.

## 3. Glance widget (Android)

- [ ] The widget can be added from the picker and a fresh instance renders the active home's
      visible entities (a cold start shows "Loading", never "No bulbs found" over a home with
      bulbs).
- [ ] Every rendered row/tile is complete at every size the launcher offers (S25/One UI: 94dp per
      column, 99.2dp per row — 376x198.4dp at 4x2). No half-visible bottom row and no text
      running past the widget's edge; a widget too short for the header drops the header instead.
- [ ] Adaptive layouts: single-column rows when a tile row does not fit, 2-3 columns of tiles when
      it does; the 48dp header and the row/tile touch targets are met throughout.
- [ ] Order matches the Luces screen (the active home's custom order, reachable entities first),
      not a rooms-first sort.
- [ ] An unreachable bulb shows its dimmed name plus "Offline" and is not counted as "off" in the
      header ("n/m on" counts reachable physical bulbs; none reachable shows "Offline").
- [ ] Per-entity tap toggles exactly that bulb/Room and the widget reflects the new state within
      ~1-2 s — triggered from the app, the tile or the Device Controls panel, not only from the
      widget itself.
- [ ] The refresh/scan action re-reads state, including from a fresh process (bulb switched from
      the official app).
- [ ] The header count ("n/m on") counts visible physical bulbs only; hidden bulbs are neither
      listed nor counted.
- [ ] Only the active home's entities are shown — no rows from another Home.
- [ ] Scanning and empty states render (never an empty dark box), and the empty state's tap starts a
      scan.
- [ ] TalkBack: every tappable element carries a description that names the entity, the state it
      prints (dimming % / On / Off / Offline) and the action ("Turn on"/"Turn off"); the header
      announces "open app" and the empty state "scan now".
- [ ] Legible on both a light and a dark wallpaper at the stock launcher's cell sizes (the widget
      paints the app's M3 surface/primaryContainer roles, day and night).
- [ ] A long bulb name ellipsizes at its end instead of being cut mid-glyph.

## 4. Desktop tray

- [ ] The tray icon appears after start and its tooltip names the app plus the visible-entity count.
- [ ] The menu lists one checkbox per visible bulb/Room with its on/off state and dimming %, and it
      updates while the menu is open when the state changes elsewhere (app window or another
      surface).
- [ ] Clicking an item toggles exactly that entity — no double toggle, no flicker or menu rebuild
      while open.
- [ ] Hidden bulb: not listed (the tray reads the facade's visible set, never re-filters).
- [ ] All On / All Off affect the visible entities of the active home only.
- [ ] Discover triggers a scan and newly found bulbs appear in the menu.
- [ ] Double-click / "Show window" opens the window; "Exit" quits and the last change made inside
      the debounce window is still persisted after a restart.
- [ ] Usable at 125 % and 150 % display scaling (no clipped items or missing icons).

## 5. Haptics and motion (Android)

- [ ] Power toggle gives a felt tap; slider drags tick; opening/closing a sheet and multi-select
      confirmations give feedback.
- [ ] Ajustes -> "Haptic feedback" off: no vibration from app, tile or widget actions.
- [ ] With the system "reduce motion" preference on, animations are reduced while haptics still
      work.
- [ ] Desktop: no vibration path exists and a haptic call never crashes the app.

## 6. Accessibility pass (both platforms, once per release)

- [ ] Every interactive element on the surfaces above is reachable and named with a screen reader
      (TalkBack on Android, Narrator on Windows).
- [ ] Font scale 200 %: labels on the surfaces above are not clipped; the Luces/Ajustes screens stay
      usable.
- [ ] No surface exposes a raw boolean or an internal id as its spoken label.

## Reporting

Record pass/fail per item with the device (model, Android version) and the build SHA, and file any
failure as its own issue referencing #18. Items that cannot be checked without extra hardware (e.g.
API 30 device controls) must say so explicitly rather than being marked done.
