# DA screens vs the style rule

The rule: fits 320x240, a tooltip on every control, a status message on every click, toggles green when on and grey with a red corner when off, no cut-off or shrunk text.

- **Before** = the check of 2026-11-28 22:24 (screenshots in `ingame/old/`).
- **After** = after the fixes of 2026-11-28 23:04 (screenshots in `ingame/`).

Window sizes are measured from the screenshots: crop size / 2, minus the 4 px margin. The rest comes from the code plus a look at every screenshot. Hover tooltips and click messages are not in the pictures (the export never clicks), so those are checked in the code only and need an in-game test.

Shared fix for every screen: `ScreenKit` (new, `dev.restjack.draconicascension.ScreenKit`). It wraps Brandon's Core's theme and info buttons, so clicking them now reports "Light theme" / "Dark theme" / "Info panel opened/closed". It also gives every screen one "Still loading, try again in a moment" message for clicks that arrive before the screen's first data.

| Screen | Size before → after | Fits | Tooltips | Click messages | Toggles | Cut / shrunk text |
|---|---|---|---|---|---|---|
| Core Monitor settings | 352x252 → **316x236** | no → **yes** | none → **every control** | none → **every click** (new status box) | purple boxes → **green / grey + red corner** (radios: green dot) | footer cut → **fixed** (long help moved to tooltips) |
| Rift Crystal | 312x236 | yes | yes | partly → **yes** (theme, loading, 2nd Delete click) | yes | shrunk in 5 places → **fixed** (wider/2-line boxes, 2-line Network totals, shorter text). Coordinates of ±10,000 or more in the Network list are trimmed, full in the row tooltip |
| Rift Meter | 312x236 | yes | yes | partly → **yes** | yes | alarm line shrunk to 50% → **fixed** (new -/+ rows, full size) |
| Creative Rift Void Crystal | 312x236 | yes | yes | partly → **yes** | partly → **yes**: intake presets now count as toggles (pick-one radio buttons), so they are green when picked and grey + red corner otherwise | Network page as Rift Crystal |
| Compact Energy Core | 316x142 | yes | partly → **yes** (status box) | yes (+ loading) | yes | near limit → fits (about 243 of 281 px worst case) |
| Rift Magnet | 312x236 | yes | partly → **yes** (status box, scrollbar, face letters) | yes, **except dragging the scrollbar** (Brandon's slider has no click hook; a "scrolled" message would only be noise) | yes | 3 cut stats → **fixed** (wider stats box, "Buffer: N items", "Pulled" on 2 lines) |
| Rift Charger | 316x236 | yes | partly → **yes** (Basic upgrade line, info box) | yes (+ theme, info icon, loading) | yes | Basic line cut → **fixed** ("Wyvern+: area. Draconic+: Link Cards"); card rows: only a long player name is trimmed (full in row tooltip); "Not carried" became "Away" |
| Rift slots screen | 180x190 → **220x190** | yes | partly → **yes** (slot lines, status box) | partly → **yes** (instant local message on slot change) | n/a | cut lines → **fixed** (169 px lines, shorter text); long item names trimmed, full in tooltip |
| Charging page (key K) | 316x236 | yes | partly → **yes** (status box, "%" label) | partly → **yes** (loading, info icon) | yes | rows: dimension moved to the row tooltip; only a long charger or owner name is trimmed, full in the row tooltip |
| Field Crystal | 312x236 | yes | yes | partly → **yes** (theme, info, storage/last-s zones) | yes | settings line, header and storage column → **fixed**; long machine names trimmed, full in name tooltip |
| Ward Crystal | 312x236 | yes | yes | partly → **yes**, **except** a click on the map margin outside any chunk | yes | shrinking (about 15 places) → **fixed**; text is trimmed, not scaled. Wards list columns re-spaced. Coordinates of ±10,000 or more and stats of 10,000+/min are trimmed, full in the tooltip |
| Crystal Catalyst | 312x236 | yes | yes | partly → **yes** (theme, info, empty graph click, loading) | yes | names cut at 80 px → **fixed** (wider columns, colour square for "fed by", kind tags on the graph); alerts **wrap to 2 lines**; very long modded names are trimmed, full in the row/node tooltip |
| Fusion Conductor | 226x276 → **320x216** | no → **yes** | yes (+ batch -/+ wording) | partly → **yes** (lock set/clear, batch -/+, no-core cases, theme, info) | yes (`DEToggles`) | legend drops entries → **wraps to 2 rows**; status text area 4 lines |
| Advanced Dislocator Pedestal (job 06, new) | **316x236**, 5 pages | yes | **every control** (rows, ring segments, slots, column headers by hover position) | **every click** (status box; server errors and "added N" come back in it) | tabs and toggles green / grey + red corner (`GadgetView.toggle`); tick boxes green / grey + red corner | names trimmed with "…" (full in the row tooltip); extreme coordinates trimmed in the Points details, full in the tooltip |
| Pedestal radial wheel (job 06, new) | **220x236**, no window | yes | every segment, the middle, the status box | every click, also between segments ("Nothing there") | n/a | labels: full names up to 4 spots, 6 letters up to 10, icon only above 10 (full name in the tooltip); the 200 px status box trims a few long messages (full on hover) |
| Draconic Tablet screen (job 07, new) | **316x236**, 4 pages | yes | **every control** (rows and column headers by hover position, flags, cards, open-portal rows, key lines) | **every click** (status box; server refusals and "synced +N" come back in it; "Change in Controls" opens the key binds screen) | tabs and toggles green / grey + red corner (`GadgetView.toggle`) | names trimmed with "…" in rows and cards (full in the tooltip); texts kept short for the 132 px details column (refusal reasons such as "Needs Draconic+", full reasons in the tooltips) |
| Tablet quick wheel (job 07, new) | **220x236**, no window, game not paused | yes | every segment, the inner Back / Recall home, the middle, the status box | hold-to-pick: no clicks; letting go picks, and a refusal or the server's answer shows in the action bar (the wheel closes at once); scrolling pages says "Page N of M" | n/a | labels as the pedestal wheel (8 a page: 6 letters); the 194 px status box trims long point names (full on hover) |
| Point pictures (job 08, on the pedestal and tablet screens) | no size change: Points picture box 72x48, pedestal Refresh 51x14 in the reserved place, Show pictures in the reserved Settings cells, wheel centre picture 40x26 | yes | picture box (age, badges, when the next one is taken), Refresh, Show pictures, Capture view box, Retake | Refresh on / off, Show pictures on / off, Retake ("Looking for a point here…", then "New picture…" or "No tablet point within 4 blocks"), a click on the tablet picture box (Refresh); pictures off in the config or for this pedestal / tablet say so | Show pictures green / grey + red corner (`GadgetView.toggle`) | badge text is one short word ("old", "moved", ⟳); the wheel's cost line under the picture is trimmed to 36 px (full in the segment tooltip) |

## Points not fully met

- **Rift Magnet:** dragging the filter scrollbar gives no status message (Brandon's Core's slider has no click hook).
- **Ward Crystal:** a click on the map's margin, outside any chunk, gives no message.
- **Trimmed with full text in the tooltip** (allowed by the rule only for long names):
  - extreme coordinates (±10,000 and up) in the Rift Network list and the Ward lists
  - Ward stats of 10,000+/min
  - 3+ line Catalyst alerts with very long modded names
- **Pedestal screens (job 06):** not exported yet (the export can't run on Tower); `PedestalShots` adds 9 shots (5 pages at Wyvern, the wheel at Drake / Draconic / Chaotic, One portal mode). A click on the Portals page's small ring between segments says "Nothing there"; the bars of the 60 s graph give no click message (no click there).
- **Text widths:** the agents checked these with Minecraft's font table, not in game. The screenshots show no cut or shrunk text at the sample values, but extreme values or long names need a look in game.
- **Tablet screens (job 07):** not exported yet (the export can't run on Tower); `TabletShots` adds 8 shots (4 pages at Draconic, Points at Drake, the wheel at Wyvern, at Draconic with 2 pages and with no favourites). The disabled-looking "Retake picture" button still answers a click ("Pictures come with a later update") instead of being truly disabled, so every click has a message.
- **Point pictures (job 08):** can't be checked here (no game on Tower). The disabled-looking "Retake picture" of job 07 is now a normal button. In the screen export (no world) every picture box shows the point's icon, as before.
