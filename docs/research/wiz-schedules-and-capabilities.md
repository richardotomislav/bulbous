# WiZ local protocol — schedules/rhythm, capability detection, server-side clamping

Fact-finding for the Bulbous design grill. Every claim carries a source URL. Claims that no
working code, firmware dump or captured frame confirms are labelled **[SPECULATIVE]**.
Baseline for what the app already knows: `docs/wiz-protocol.md` (this repo).

## Sources actually read (and where they are held locally)

| Source | Type | Local copy |
|---|---|---|
| [`sbidy/pywizlight`](https://github.com/sbidy/pywizlight) `bulb.py`, `bulblibrary.py`, `scenes.py`, `README.md`, issues/PRs | client code + docs | `.scratch/research/pywizlight/` |
| [`home-assistant/core` `homeassistant/components/wiz/`](https://github.com/home-assistant/core/tree/dev/homeassistant/components/wiz) | client code | `.scratch/research/ha-core/` |
| [`gitlab.com/wizlighting/wiz-local-control`](https://gitlab.com/wizlighting/wiz-local-control) | **vendor** UDP library (Node) | `.scratch/research/wiz-local-control/` |
| [`alxgmpr/wiz-re`](https://github.com/alxgmpr/wiz-re) `PROTOCOL.md`, `test_results.json` | firmware dispatch-table RE + UDP dumps (bulb fw 1.30.1, table 1.36.1) | `.scratch/research/ext/` |
| [`LucasAmion/wizlight-rs`](https://github.com/LucasAmion/wizlight-rs) `docs/WIZ_PROTOCOL.md`, `src/protocol/*` | hardware-measured client (fw 1.38.0) | `.scratch/research/wlrs/` |
| [`faq.wizconnected.com`](https://faq.wizconnected.com/hc/en/7-wiz-v2/) schedules/rhythms articles | **vendor** help centre | URL only |
| [`docs.pro.wizconnected.com`](https://docs.pro.wizconnected.com/) | vendor cloud API reference | `.scratch/research/wizpro-docs.html` |

---

## Q1 — Schedules / rhythm in the local protocol

### Q1.1 Which local methods exist?

`setSchd` and `setSchdPset` **exist in the firmware but are not reachable over local UDP.** They are
in the ESP dispatch table with the "MQTT-only" access flag, and a real UDP send returns
`-32600 Invalid Request` (the code the RE notes define as "method is MQTT-only, access denied over
UDP"):

```json
{"method":"setSchdPset","params":{}}
→ {"method":"setSchdPset","env":"pro","error":{"code":-32600,"message":"Invalid Request"}}
```

- Dump: <https://github.com/alxgmpr/wiz-re/blob/main/test_results.json> (`setSchd`, `setSchdPset` both `ERROR(-32600)`).
- Catalog + flag semantics: <https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> — §"MQTT-Only Methods (37)" lists `setSchd` as "Set schedule" and `setSchdPset` as "Set schedule preset"; §"Dispatch Table Architecture" explains `byte1 == 0` means MQTT-only and `-32600` = "method is MQTT-only (access denied over UDP)".
- The vendor's own local-control library has **no schedule API at all** — its message-name constants are only
  `syncPilot, getPilot, firstBeat, registration, getSystemConfig, setPilot, updateOta, lttOtaUpgrade, reset,
  reboot, setSystemConfig, setUserConfig, setFavs, setWiZClick, getPower, setModelConfig`
  (<https://gitlab.com/wizlighting/wiz-local-control/-/blob/master/src/constants.ts>), and its typed message union
  contains no schedule type (<https://gitlab.com/wizlighting/wiz-local-control/-/blob/master/src/classes/types.ts>).
- pywizlight lists `setSchd` / `setSchdPset` under "Set functions" and `syncSchdPset` under "Sync functions" **with no
  parameters and no implementation** — they are a name list, not a spec
  (<https://github.com/sbidy/pywizlight/blob/master/README.md>). `grep` over its `.py` sources finds `schd` only in
  `bulb.py:427` (`get_scene_id`) and a test fixture.
- openHAB's Wiz binding recognises no schedule method
  (<https://github.com/openhab/openhab-addons/blob/main/bundles/org.openhab.binding.wiz/src/main/java/org/openhab/binding/wiz/internal/enums/WizMethodType.java>).
- `achetronic/wizgo` ships `SetRhythm(rhythmId)` as a **stub** whose comment says: *"TODO: Implementation pending as it
  requires deeper reverse engineering to figure out what is needed. There are three potential methods involved:
  setSchdPset, setSchd, setPilot"* (<https://github.com/achetronic/wizgo/blob/master/pkg/wizgo/wizgo.go#L518>).
- The same `setSchdPset` name list appears in
  <https://github.com/choccydev/wizrpc/blob/master/src/model.rs> and
  <https://github.com/Dadido3/D3iot/blob/master/light/drivers/wiz/wifi.go> — again as an enum entry, never as an
  implemented call with parameters.

**Parameters of `setSchdPset`: UNCONFIRMED — no source anywhere documents them.** *[SPECULATIVE]* the payload is a
schedule/preset object pushed by the cloud over the bulb's MQTT link (the only channel the handler is exposed on).
Nobody has published a captured `setSchdPset` frame.

**`getSchdPset` does not exist as far as any source shows.** It is absent from the 74-method firmware catalog
(<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md>), from pywizlight, from the vendor library, from openHAB,
and from every third-party client. *[SPECULATIVE]* it may exist on some firmware as a getter, but there is no evidence.

Only the *ID* is writable locally: `schdPsetId` is accepted as a plain `setPilot` parameter
(<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> §"Undocumented Parameters", and the RE probe
`setPilot {"state":true,"temp":2700,"dimming":100,"schdPsetId":1}` at
<https://github.com/alxgmpr/wiz-re/blob/main/tools/test_effects_and_params.py>).

### Q1.2 What `schdPsetId` means in `getPilot`

`schdPsetId` = the **rhythm preset ID the room's lights are currently following**. It appears in `getPilot` and in the
bulb's `syncPilot` heartbeat only while the bulb is in that mode.

- pywizlight README: *"**schdPsetId** — rhythm id of the room"*, with the exact rhythm example
  `{'method': 'getPilot', …, 'result': {'mac': 'a8bb50a4f94d', 'rssi': -63, 'src': '', 'state': True, 'sceneId': 14,
  'speed': 100, 'dimming': 100, 'schdPsetId': 9}}`
  (<https://github.com/sbidy/pywizlight/blob/master/README.md>; same sample in this repo's `docs/wiz-protocol.md:60`).
- pywizlight's parser treats **presence of the key** as "bulb is in rhythm": `get_scene_id()` returns the virtual id
  `1000` when `schdPsetId` is in the pilot, otherwise the real `sceneId`
  (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py#L426-L429>), and `scenes.py` maps
  `1000: "Rhythm"` plus `SCENES_BY_CLASS` (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py>).
- Independent field dumps agree the key rides in both `getPilot` and `syncPilot`, e.g. openHAB javadoc:
  `getPilot … "temp": 2700, "dimming": 42, "schdPsetId": 5` and
  `syncPilot {"…","rssi":-72,"src":"udp","state":true,"sceneId":0,"temp":3362,"dimming":69,"schdPsetId":5}`
  (<https://github.com/openhab/openhab-addons/blob/main/bundles/org.openhab.binding.wiz/src/main/java/org/openhab/binding/wiz/internal/enums/WizMethodType.java>).
- Real Home Assistant diagnostics from a **tunable-white** bulb in rhythm:
  `getPilot → {"mac":"a8bb50cb7250","rssi":-73,"src":"andr","state":true,"sceneId":14,"schdPsetId":5}` and
  `syncPilot → {"mac":"a8bb50cb7250","rssi":-73,"src":"hb","mqttCd":0,"ts":1674766973,"state":true,"sceneId":14,"schdPsetId":5}`
  (<https://github.com/home-assistant/core/files/10513404/config_entry-wiz-1ceab73e37dc0f90d46c7dface4d60be.json.txt>).
- The firmware RE doc calls it "Scheduler preset ID" (<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md>).

Notes that matter for reading the field:
- The `sceneId` returned alongside (14 = Night light in pywizlight, 13 = Cool white…) is the **step the rhythm is
  currently applying**, not a competing scene. Compare the same bulb's own report outside rhythm:
  `{"sceneId":0,"temp":2700,"dimming":18,"schdPsetId":5}` (same HA diagnostics file).
- `sceneId: 1000` is a **client-side virtual id, not a wire value**: sending it is refused (measured, fw 1.38.0)
  — <https://github.com/LucasAmion/wizlight-rs/blob/main/docs/WIZ_PROTOCOL.md> §Scenes ("`1000` ("Rhythm" in some
  third-party code) was refused").

### Q1.3 Can a local client create/edit a rhythm or schedule?

**No. Local clients can only observe a rhythm and (re)activate it; creating or editing is cloud-only.**

- Create/edit path is MQTT-only firmware-side (§Q1.1) — the bulb's MQTT link terminates at WiZ's cloud.
- Community confirmation of the same conclusion: pywizlight issue #152 ("How to create and set schedules to lights") is
  answered *"There is no way to set a schedule with this package directly, or within the bulbs. You will need a computer
  (or some device like a Raspberry PI) running 24/7… Alternatively, have you checked out the Wiz app? That has
  scheduling built in"* (<https://github.com/sbidy/pywizlight/issues/152>). pywizlight issue #194 ("How does the Rhythm
  effect work?") is still open and unanswered — the local rhythm protocol has no public spec
  (<https://github.com/sbidy/pywizlight/issues/194>).
- Vendor FAQ, verbatim: *"The lights need to be online to receive their schedule configuration from the Cloud and to
  check the time. So if you add/edit/delete schedules while your lights do not have an internet connection, those
  changes will not be applied. They will come into effect as soon as the lights will be able to reach the Cloud and get
  the latest configuration."*
  (<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/620-what-happens-to-schedules-if-my-internet-goes-down>)
- Schedules are a home-level cloud object with cloud-side rules (owner-only editing, max 99 per home, overlap rules,
  sunrise/sunset need the home's location)
  (<https://faq.wizconnected.com/hc/en/7-wiz-v2/section/157-automation-schedules/>). Rhythms are likewise
  room-level objects created/edited in the app
  (<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/644-creating-custom-rhythms>,
  <https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/645-enabling-rhythms>).
- The public WiZ Pro cloud API documents only control queries/mutations — buildings, rooms, floors, "Controlling
  individual light", "Activating the room scene" — no schedule or rhythm CRUD
  (<https://docs.pro.wizconnected.com/>, and the vendor sample app's GraphQL ops:
  <https://gitlab.com/wizlighting/wiz-pro-control/-/tree/master/src/graphqlRequests>).
- What *does* work locally: **selecting/activating the already-provisioned rhythm.** Sending an ON/`setPilot` that
  carries no light mode and no brightness makes the bulb (re)join its rhythm
  (`await light.turn_on(PilotBuilder())` — "To set the light to rhythm mode, create an empty `PilotBuilder`",
  <https://github.com/sbidy/pywizlight/blob/master/README.md>; feature landed in
  <https://github.com/sbidy/pywizlight/pull/2> "Light control now works even when lights are set to a rhythm"; HA does the
  same: "if `scene_id == 1000:  # rhythm` it sends an empty `PilotBuilder`
  <https://github.com/home-assistant/core/blob/dev/homeassistant/components/wiz/light.py>).
- That is also stated vendor-side, and it is a trap: *"Rhythms are triggered when an 'ON' command is received… They
  will **not** be applied if the command contains a light mode **or** a brightness level (e.g. 'Ocean at 20%' will not
  trigger the Rhythm)"* (<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/486-what-are-rhythms>).

### Q1.4 Does the bulb run it autonomously with no client connected?

**Schedules: yes.** Vendor FAQ: *"To maximize reliability, WiZ schedules are stored directly in the memory of the
lights. This means that once a light has received a schedule configuration, it will be able to run the schedules on
time as long as it remains powered on, thanks to its internal clock. Even if your internet connection temporarily goes
down."* Caveats in the same article: a powered-off bulb that reboots without connectivity *"will not be able to check
what time it is, and schedules may not run"*; sunrise/sunset falls back to the last known time
(<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/620-what-happens-to-schedules-if-my-internet-goes-down>).

**Rhythm: yes, bulb-side and persistent.** Rhythms are "applied through any ON command" (app, WiZmote, integrations)
and *"When you power on your light, it will rejoin the Rhythm after a few seconds"*
(<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/486-what-are-rhythms>); enabling a rhythm *"will thus override the
power-on behavior (WiZclick or 'last status' after a few seconds)"*
(<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/645-enabling-rhythms>). The persistent `schdPsetId` in the bulb's own
`getPilot`/`syncPilot` reports is the observable proof that the preset lives on the device.

*[SPECULATIVE]* the rhythm's step table (mode/brightness per light point) is likewise stored on the bulb once pushed,
mirroring the schedules statement; the FAQ says it explicitly only for schedules. The bulb clearly knows *which*
window it is in, because it transitions by itself.

### Q1.5 What do the `syncSchdPset` / `syncUserConfig` heartbeats contain?

They are **bulb→client notification names**, listed by pywizlight under "Sync functions" (no payloads given):
`syncUserConfig`, `syncPilot`, `syncSchdPset`, `syncBroadcastPilot`, `syncSystemConfig`, `syncConfig`, `syncAlarm`
(<https://github.com/sbidy/pywizlight/blob/master/README.md>).

- `syncPilot` payload **is** confirmed — it carries the same fields as `getPilot` plus transport metadata
  (`mac, rssi, src, mqttCd, ts`), and carries `schdPsetId` while in rhythm (dumps above; openHAB javadoc; this repo's
  `docs/wiz-protocol.md:80`).
- `syncSchdPset`: sending it as a *request* over UDP answers `-32601 Method not found`
  (<https://github.com/alxgmpr/wiz-re/blob/main/test_results.json>) — i.e. on the tested firmware it is at best an
  unsolicited notification, and `syncUserConfig` / `syncSystemConfig` / `syncConfig` / `syncAlarm` are **absent from the
  74-method dispatch catalog altogether** (<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md>).
- **Their payload contents are UNCONFIRMED — no captured frame found.** *[SPECULATIVE]* `syncSchdPset` is the momentary
  "schedule/preset changed/activated" notification; `syncUserConfig` mirrors `getUserConfig` (fadeIn/fadeOut/dftDim/…).
  Neither is needed to observe schedules: `getPilot` + `syncPilot` already expose `schdPsetId`.

### Q1.6 One-shot timers on the bulb

**There is no timer/alarm method reachable over local UDP.** The 35 UDP-accessible methods contain no timer
(<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> §"UDP-Accessible Methods (35)"), and the scheduling verbs are
MQTT-only. What exists locally:

- `pulse {"delta":±1-100,"duration":<ms>}` — a one-shot brightness pulse, not a scheduled on/off
  (<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> §"pulse Method"; already in this repo's
  `docs/wiz-protocol.md`).
- `setEffect` with the `stepOff` mode = **delayed turn-off** — the closest thing to a local timer:
  `{"method":"setEffect","params":{"stepOff":{"state":1,"duration":5000,"cct":6500,"sceneId":4}}}` where `duration` is
  raw milliseconds (<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> §Effect System). The same repo's tool
  exposes it as `set-effect --mode stepOff`
  (<https://github.com/alxgmpr/wiz-re/blob/main/tools/wiz_udp.py>). **Caveat: only failed flat-parameter attempts were
  published in `test_results.json`; the nested `stepOff` form is documented from the firmware handler but not shown
  succeeding in the published dump → *[SPECULATIVE]* until probed on hardware.**
- The bulb knows the time (`getTime` returns `utc`, tested OK — <https://github.com/alxgmpr/wiz-re/blob/main/test_results.json>),
  but no `setTimer`/`setTime`/`setAlarm` exists over UDP.

**Conclusion for Q1: timers and schedules must live in the client** (or in the cloud), except for the bulb-side pulse /
possible `stepOff` delay.

---

## Q2 — Capability detection (which bulb supports what)

### Q2.1 Fields that distinguish a white-only (tunable white) bulb from a full-RGB bulb

Nothing on the wire literally says "this device has colour". Capability is derived from **`moduleName` (from
`getSystemConfig` / `getDevInfo`)** plus numeric channel/range fields from **`getModelConfig`** (fw ≥ 1.22) or
**`getUserConfig`** (older firmware).

`moduleName` grammar — `<family>_<identifier>_<revision>`, e.g. `ESP25_SHRGB_01`, `ESP03_SHTW1C_01`,
`ESP05_SHDW_21`, `ESP25_SOCKET_01`:

| Substring in the identifier | Class | Colour | Colour temp | Brightness |
|---|---|---|---|---|
| `RGB` | RGB | yes | yes | yes |
| `DDTW` (fan, tested before `TW`) | FANTW | no | yes | yes |
| `TW` | TW (tunable white) | no | yes | yes |
| `SOCKET` | SOCKET | no | no | no |
| `FANDIM` | FANDIM | no | no | yes |
| anything else | DW (dimmable white) | no | no | yes |

Sources: pywizlight `BulbType.from_data()` — `module_name.split("_")[1]` then `if "RGB" in _identifier … elif "DDTW" …
elif "TW" … elif "SOCKET" … elif "FANDIM" … else DW`, with `_BASE_FEATURE_MAP` mapping class →
`{brightness, color, color_tmp}`
(<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulblibrary.py>); the same grammar, spelled out with the
measured caveat, in <https://github.com/LucasAmion/wizlight-rs/blob/main/src/protocol/model.rs>;
an identical substring table in <https://github.com/jobinrjohnson/wiz-homekit-esp32-bridge/blob/main/docs/WIZ_PROTOCOL.md>.

Numeric fields, and where each lives:

| Field | Method | Meaning |
|---|---|---|
| `moduleName`, `fwVersion`, `typeId`, `drvConf` | `getSystemConfig` | model identity; `drvConf` = `[white_to_color_ratio, white_channels]` on **pre-1.22** firmware |
| `wcr` (white-to-colour ratio), `nowc` (number of white channels: 1 = warm only, 2 = warm+cold) | `getModelConfig` (≥1.22) | replaces `drvConf`; HA/pywizlight pick RGBW vs RGBWW from `nowc` |
| `cctRange` | `getModelConfig` | usable Kelvin window, 4-element `[min, preferred_min, preferred_max, max]` |
| `extRange`, `whiteRange` | `getUserConfig` (older firmware) | extended white range / white range, `[min, max]` |
| `pwmRange`, `pwmFreq`, `drvIface`, `i2cDrv[].chip`, `renderFactor` | `getModelConfig` | driver/PWM detail |
| `dftDim`, `fadeIn`, `fadeOut`, `minDimming`, `opMode`, `po`, `tapSensor` | `getUserConfig` | user settings, no capability info about colour |

- pywizlight reads them exactly like that: `get_bulbtype()` takes `getSystemConfig` (moduleName, fwVersion, typeId,
  `drvConf`) + `getExtendedWhiteRange()` (`getModelConfig.cctRange` first, falling back to `getUserConfig.extRange`/
  `cctRange`) and `modelConfig.nowc` / `modelConfig.wcr`; `getWhiteRange()` reads `getUserConfig.whiteRange`;
  a kelvin list is **mandatory** for RGB/TW (raises `WizLightNotKnownBulb` otherwise)
  (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py#L739-L795>).
- Same fallback chain in two other implementations:
  `for (config, key) in [(&model,"cctRange"), (&user,"extRange"), (&user,"cctRange")]`
  (<https://github.com/jorgeajimenezl/wiz-lights-rs/blob/main/src/light.rs>), and
  `extRange` preferred then `whiteRange` on pre-`getModelConfig` firmware
  (<https://github.com/LucasAmion/wizlight-rs/blob/main/src/protocol/config.rs>).
- Third-party capability probe uses the same three keys in priority order `cctRange → extRange → whiteRange`
  (<https://github.com/Leoglez10/smart-home-local/blob/main/Sources/SmartHomeCore/Vendors/WiZ/WiZCodec.swift>).
- `cctRange` layout is confirmed by two independent sources: `[minK, warmDefaultK, coolDefaultK, maxK]`
  (<https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md> §getModelConfig) and "CCTRange[0]/[3] is the extended
  range, [1]/[2] the native range" (<https://github.com/Dadido3/D3iot/blob/master/light/drivers/wiz/wifi.go>).
- `drvIface`, `i2cDrv` (`chip`/`curr`/`output`) appear in `getModelConfig` and describe the LED driver, not colour
  capability per se (<https://github.com/alxgmpr/wiz-re/blob/main/test_results.json>).

### Q2.2 What pywizlight and the HA `wiz` integration use to decide colour vs colour-temp controls

**pywizlight** — exact call chain and fields:
1. `wizlight.get_bulbtype()` → `BulbType.from_data(module_name, kelvin_list, fw_version, white_channels,
   white_to_color_ratio, fan_speed_range, type_id)`
   (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py#L739-L768>).
2. Class from `moduleName` substring; `Features(color, color_tmp, effect, brightness, dual_head)` from
   `_BASE_FEATURE_MAP` (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulblibrary.py>).
3. Kelvin range = `min()`/`max()` of the kelvin list (`KelvinRange`), not the raw tuple order.
4. Scenes: `getSupportedScenes()` returns `SCENES_BY_CLASS[bulb_type]`, i.e. the full list for RGB, `TW_SCENES` for
   tunable white, `DW_SCENES` for dimmable white — and **`1000 "Rhythm"` is only in the RGB list**
   (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py>). This is the root cause of HA issue
   <https://github.com/home-assistant/core/issues/86753> ("Wiz Tunable White does not have Rhythm effect"; maintainer
   comment identifies `SCENES_BY_CLASS` as the control point). Workaround reported there: selecting the effect as an
   empty string still triggers rhythm.

**Home Assistant `wiz`** — `homeassistant/components/wiz/light.py`, `WizBulbEntity.__init__`:
```python
bulb_type: BulbType = self._device.bulbtype
features: Features = bulb_type.features
color_modes = {ColorMode.ONOFF}
if features.color:      color_modes.add(RGB_WHITE_CHANNELS_COLOR_MODE[bulb_type.white_channels])  # 1→RGBW, 2→RGBWW
if features.color_tmp:  color_modes.add(ColorMode.COLOR_TEMP); self._attr_{min,max}_color_temp_kelvin = kelvin.{min,max}
if features.brightness: color_modes.add(ColorMode.BRIGHTNESS)
```
with `RGB_WHITE_CHANNELS_COLOR_MODE = {1: ColorMode.RGBW, 2: ColorMode.RGBWW}`
(<https://github.com/home-assistant/core/blob/dev/homeassistant/components/wiz/light.py>). Turn-on maps HA attrs to
`PilotBuilder(brightness=…, rgbww=…/rgbw=…/colortemp=…, scene=…)`, and `scene_id == 1000` means rhythm → empty
`PilotBuilder`. The `BulbType`/`Features` objects come from pywizlight's `get_bulbtype()`
(<https://github.com/home-assistant/core/blob/dev/homeassistant/components/wiz/config_flow.py>), and scenes from
`await bulb.getSupportedScenes()` (<https://github.com/home-assistant/core/blob/dev/homeassistant/components/wiz/__init__.py#L67>).
Entity naming also branches on `white_channels == 2` → "RGBWW Tunable"
(<https://github.com/home-assistant/core/blob/dev/homeassistant/components/wiz/utils.py>).

Other clients for cross-checking: Dart `wizlight` advertises "RGB Bulbs | Full color…", "Tunable White | Color
temperature…", "Dimmable White | Brightness only…" (<https://pub.dev/packages/wizlight>) — same module-name-derived
classification.

### Q2.3 What a white-only bulb actually reports

Real HA diagnostics, **WiZ Tunable White CB7250 / `ESP03_SHTW1C_01`, fw 1.28.0**
(<https://github.com/home-assistant/core/files/10513404/config_entry-wiz-1ceab73e37dc0f90d46c7dface4d60be.json.txt>):

```jsonc
// getPilot — CCT mode, no r/g/b
{"mac":"a8bb50cb7250","rssi":-72,"src":"","state":true,"sceneId":0,"temp":2700,"dimming":18,"schdPsetId":5}
// getPilot — while following a rhythm
{"mac":"a8bb50cb7250","rssi":-73,"src":"andr","state":true,"sceneId":14,"schdPsetId":5}

// getSystemConfig — identity only, no colour fields at all
{"mac":"a8bb50cb7250","homeId":"REDACTED","roomId":"REDACTED","rgn":"eu",
 "moduleName":"ESP03_SHTW1C_01","fwVersion":"1.28.0","groupId":0,"ping":0}

// getModelConfig — the capability payload
{"ps":2,"pwmFreq":1000,"pwmRange":[0,100],"wcr":20,"nowc":1,
 "cctRange":[2700,2700,6500,6500],"renderFactor":[255,0,150,255,0,0,40,0,0,0],
 "wizc1":{"mode":[0,0,0,0,0,0,0]},"wizc2":{"mode":[0,0,0,0,0,0,0]}}
```
and the same client's derived view: `"white_range": null`, `"extended_white_range": [2700.0,2700.0,6500.0,6500.0]`,
`"bulb_type": {"features": {"color": false, "color_tmp": true, "effect": true, "brightness": true, "dual_head": false},
"name": "ESP03_SHTW1C_01", "kelvin_range": {"max": 6500, "min": 2700}, "bulb_type": "TW", "fw_version": "1.28.0",
"white_channels": 1, "white_to_color_ratio": 20}`.

Reading of that dump:
- `nowc: 1` = **one white channel** (warm only emitter pair driven as one CCT channel); RGB bulbs measured in the wild
  report `nowc: 1` or `2` plus colour channels (`ESP24_SHRGB_01`: `wcr 20, nowc 1, cctRange [1500,2200,4000,6500]`,
  `i2cDrv[0].curr` has **5** entries = B,G,R,WW,CW —
  <https://github.com/alxgmpr/wiz-re/blob/main/test_results.json>).
- The colour discriminator in practice is `moduleName` (TW vs RGB), **not** `nowc`/`wcr` — those only say how many
  white emitters exist. Confirms pywizlight's design.
- `whiteRange` may legitimately be **absent** on a modern TW bulb (`white_range: null` above; `getModelConfig.cctRange`
  supplied the range instead). Clients must not treat `whiteRange == null` as "not a white bulb".
- A white-only bulb never reports `r`/`g`/`b`; it reports `temp`. `getSystemConfig` gives no capability hint beyond
  `moduleName`/`fwVersion`.
- Old firmware caveat: `moduleName` is missing on fw 1.8.0, and pywizlight then falls back to `typeId`
  (`KNOWN_TYPE_IDS = {0: BulbClass.DW}`) or raises — see comment "Not present in 1.8.0 firmware!"
  (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py#L753>) and
  <https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulblibrary.py>.

---

## Q3 — Server-side clamping

The bulb is **not a reliable validator**. Both "reject with an error" and "accept and clamp silently" occur, and which
one you get **depends on the firmware version and on parameters**.

### Response shapes

- success: `{"method":"setPilot","env":"pro","result":{"success":true}}`
- failure: `{"method":"setPilot","env":"pro","error":{"code":-32602,"message":"Invalid params"}}`
- codes: `-32600` Invalid Request (**MQTT-only method over UDP**), `-32601` Method not found (exists but disabled for
  this hardware), `-32602` Invalid params (method reachable, wrong parameters / restricted by the app's local-control
  scope) — <https://github.com/alxgmpr/wiz-re/blob/main/PROTOCOL.md>. `error` and `result` are mutually exclusive.

### Measured: fw 1.30.1 hardware, `ESP24_SHRGB_01` — **rejection**

Straight from the published UDP dump (<https://github.com/alxgmpr/wiz-re/blob/main/test_results.json>, params →
responses):

| Sent | Response |
|---|---|
| `{"dimming":1}` / `{"dimming":5}` / `{"dimming":9}` | `error -32602 Invalid params` |
| `{"dimming":10}` | `{"success":true}` |
| `{"sceneId":0}` | `error -32602 Invalid params` |
| `{"sceneId":1…20,25,27…32,35}` | `{"success":true}` |
| `{"sceneId":100}` / `{"sceneId":1000}` | `error -32602 Invalid params` |
| `{"state":true,"temp":4000}`, `{"temp":4000,"speed":50}`, `{"temp":3000,"ratio":50}`, RGBWC, `{"cnx":1}`, `{"fadeIn":1000}` | `{"success":true}` |

Same doc, from the firmware side: *"`minDimLevel` is enforced at 10 in firmware. Dimming values 1-9 are **rejected** over
setPilot"*, and *"`setPilot` does NOT support per-command fade — the handler silently ignores `fadeIn`/`fadeOut`
(accepts them without error but does nothing)"* (decompiled).
`setEffect` with a wrong shape (flat `mode` etc.) → `-32602` for every attempt.

### Measured: fw 1.38.0 hardware, `ESP25_SHRGB_01` — **silent clamping**

From a hardware-characterised client (<https://docs.rs/wizlight/latest/wizlight/> and
<https://github.com/LucasAmion/wizlight-rs/blob/main/docs/WIZ_PROTOCOL.md> §"setPilot and setState"):

| Param | Wire behaviour (measured) |
|---|---|
| `dimming` | **any `u8` accepted and silently clamped into `1..=100`**; `0` and `255` both answer `success`, `0` reads back as `1` (0 is *not* off) |
| `temp` | wire bound `1000..=12000`: `999` and `15000` → `-32602`; `1000` and `12000` accepted, then **clamped into the model's `cctRange`** (`12000` reads back `6500`, `1000` reads back `2200` on a 2200-6500 bulb) — "an acknowledgement says nothing about the temperature having been honoured" |
| `speed` | `9` and `201` → `-32602`; `10..=200` accepted (the bulb *does* enforce this) |
| `r/g/b/c/w` | values larger than a byte are truncated |
| `sceneId` | `42..=248` accepted and **silently clamp to `41`**; `37` leaves scene mode and sets 2200 K; `1000` refused; `256..=265` user slots |
| unsupported capability | writing colour to a dimmable-white bulb answers **`success` and does nothing** |
| `ratio` | accepted and ignored on a single-head bulb; `devices: 2` is refused outright |

The same client's source comment states the asymmetry plainly: *"an out-of-range `dimming` is silently clamped and still
reports success, while an out-of-range `temp` errors"*
(<https://github.com/LucasAmion/wizlight-rs/blob/main/src/protocol/types.rs>).

### Reconciling the two

Both are hardware measurements; they disagree on `dimming` below 10 (reject on 1.30.1, clamp on 1.38.0) and on scene-id
range (1.30.1 rejects 100/1000 and accepts 1-35; 1.38.0 accepts up to 248 and clamps to 41). The practical rule for a
client: **enforce your own limits and verify with a follow-up `getPilot`; never trust `success`.** Existing clients do
exactly that — the vendor library validates locally (`temp 1500..9000`, `dimming 1..100`, `speed 20..200`,
`sceneId 1..150`) before sending
(<https://gitlab.com/wizlighting/wiz-local-control/-/blob/master/src/classes/Pilot.ts>); pywizlight clamps
`temp` into `1000..10000` itself (`self.pilot_params["temp"] = min(10000, max(1000, kelvin))`) and clamps dimming to
`max(1, percent)` (<https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py>).

### Firmware/app trap found while checking this

On fw 1.38.0, `setPilot` legitimately returns **`-32602 Invalid params` for perfectly valid parameters** when the WiZ
app's local-communication scope is not "Allow all controls": the reporter resolved it via *Settings → Security →
Allow local → **"Allow all controls"*** (and one commenter reproduced the same failure by toggling back and forth)
(<https://github.com/home-assistant/core/issues/177463>). So `-32602` on write is not always a parameter bug. This
repo's `docs/wiz-protocol.md` only documents the "Allow local communication" toggle, not the sub-scope.

---

## What this means for an app that must work with the phone asleep

1. **Scheduling is not a local feature. Do not promise "create a schedule/rhythm" without the cloud.** The bulb's
   schedule/rhythm *creation* verbs are MQTT-only (`-32600` over UDP) and the vendor FAQ states the configuration is
   pushed from the Cloud while the bulb is online. Only pre-existing schedules/rhythms survive and execute with the
   phone gone, because they live in bulb memory with the bulb's internal clock
   (<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/620-what-happens-to-schedules-if-my-internet-goes-down>).
2. **Timers must live in the app** (or in a foreground service / an always-on host). No timer method is UDP-reachable;
   the *local* one-shot tools are `pulse` (duration ms) and possibly `setEffect.stepOff` (delayed turn-off, unprobed).
   Note both are "relative delay", not "at 07:00".
3. **Rhythm is the one automation a local app can honour and re-assert.** Detect it (`schdPsetId` present in `getPilot`
   or `syncPilot`), show it as a distinct mode, and to (re)activate it send `setPilot {"state":true}` with **no**
   `temp`/`r`/`g`/`b`/`sceneId`/`dimming` — any mode or brightness in the same command suppresses the rhythm
   (<https://faq.wizconnected.com/hc/en/7-wiz-v2/faq/486-what-are-rhythms>). Conversely, any brightness slider move
   silently drops the user out of rhythm — decide the UX for that deliberately.
4. **Capability detection must be advisory, because the bulb never refuses an unsupported write.** Read
   `getSystemConfig.moduleName` (class) + `getModelConfig.cctRange`/`nowc`/`wcr` (fw ≥1.22), falling back to
   `getUserConfig.extRange`/`whiteRange`; gate colour controls on the module-name class, not on `whiteRange` being
   present (it can be `null` on a modern tunable-white bulb). Old firmware (fw 1.8.0) can omit `moduleName`.
5. **Treat every `setPilot` result as a hint, not a fact.** Both clamping and rejection are live behaviours across
   firmware; a `success` may have been clamped into the model's `cctRange` or silently dropped (unsupported capability,
   all-zero colour group). Re-read `getPilot` after a control command, and validate client-side (dimming 10-100,
   temp inside the bulb's `cctRange`, `sceneId` from the class's scene list).
6. **Handle `-32600`/`-32601`/`-32602` as distinct UX states**: `-32600` = "this method needs the cloud",
   `-32601` = "this bulb/firmware does not implement it", `-32602` = "bad params **or** the app's local-communication
   scope blocks writes — check Settings → Security → Allow local → Allow all controls".
7. **The app currently uses none of the capability extras**: `BulbousProtocol.kt` sends only `getPilot`,
   `getSystemConfig`, `setPilot`, `registration` and parses `moduleName`/`cctRange`; it also has no `syncPilot`
   listener on 38900 (`WizConstants.HEARTBEAT_PORT` is declared but unused for listening). Since schedules run
   bulb-side, the missing push channel is not a correctness problem for scheduling — but it *is* how you would notice
   `schdPsetId`/scene changes made by another client.

---

## Unconfirmed / SPECULATIVE (explicit)

- `setSchdPset` parameter schema — **no capture exists**; only the name, and only on the MQTT channel.
- `getSchdPset` — no evidence it exists on any firmware.
- `syncSchdPset` / `syncUserConfig` payload contents — names only; no dumped frame; both absent from the 1.36.1
  dispatch catalog (the former answers `-32601` when sent).
- Whether the rhythm *step table* is stored bulb-side (the schedules FAQ says this for schedules only).
- `setEffect.stepOff` actually working over UDP on current firmware (documented from the handler; the published test
  run only contains failed flat-parameter attempts).
- Exact minimum dimming on fw ≥1.38 (silent clamp measured on `ESP25_SHRGB_01`; reject measured on `ESP24_SHRGB_01`
  fw 1.30.1) — model and firmware both vary.
