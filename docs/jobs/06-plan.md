# Job 06 step 1 plan (approved by Eli 2026-11-30: "get job 6 done", all recommendations taken)

Written by the step 1 plan subagent. The build follows this file, and the brief's "Decided" sections win where they say
more.

## 1. Files

### Client
- **`gadget/client/GadgetView`**
  - A `decorate(JsonObject msg)` hook that adds view state to every Up message, including "get".
  - A `keyPressed(int key)` hook for keys 1-0 and Tab.
  - A "frameless" option: no window background, for the wheel.
- **`gadget/client/GadgetScreen`**
  - Passes key presses to the view, unless a text field has focus.
  - Draws a darkened world behind a frameless view.
- **`gadget/client/PedestalView`**: rewrite as the full screen.
  - Heading, theme and info buttons, 5 page tabs, shared status box.
  - Sends `v:{tab, pg, sort, q}` with every message.
- **New page builders in `gadget/client`** (GadgetView is package-private): `PedestalPortalsPage`, `PedestalPointsPage`,
  `PedestalAddPage`, `PedestalPowerPage`, `PedestalSettingsPage`. Each builds into a container that is shown only while
  its tab is picked.
- **New `gadget/client/PedestalWheelView`**: the wheel, a frameless GadgetView using the same JSON.
- **New `client/RadialWheel`**: the shared wheel element, reused by job 07.
  - Drawn with `GuiRender.colouredQuad` (`GuiRender.java:1133`), one quad per 4°.
  - Up to 20 outer and 4 inner segments, plus a centre disc.
  - A tooltip per segment.
  - Two modes: click (pedestal) and hold-then-release (tablet).
- **`pedestal/client/PedestalClient`**: wires up `openWheel` and `openScreen`.
- **`Pedestals`**: `openScreen(pos)` plus `openWheel(pos)`.
- **New `gadget/client/PedestalShots`**, registered in `monitor/client/ScreenExport`. Shots:
  - the 5 pages at Wyvern;
  - the wheel at Drake, Draconic and Chaotic;
  - the wheel in One portal mode.

### Server
- **`pedestal/PedestalTile`**
  - `screenState` reads the client's `v` and sends:
    - `slots`: the tier's spot assignment with a full point summary, always.
    - `spots`: the open state of each physical spot.
    - `lib`: 50 sorted and filtered rows, only when `tab` = Points, plus `nf` (rows that match) and `np` (all points).
    - `dis`: the Dislocators in the viewer's inventory, with their locations, only when `tab` = Add.
    - `cap`: id, charge, max.
    - `hist`: 60 samples, one per second, of input and buffer %.
    - `back`: the viewer's Back point, with cost and ETA.
    - `pets`.
    - Size: about 250 chars per row, so a page is about 12k, far under the 200k cap.
  - New actions:
    - `back`: opens on the first free spot, or the single portal.
    - `import {inv, picks[], h}`: reads the item again and checks the list hash.
    - `capin`: takes the fullest OP item, skipping Dislocators (and the tablet later).
    - `capout`: to the inventory, or dropped.
    - `pets`: toggle.
    - `icon` changes: the server takes the main-hand item and checks its registry id; `{p, clear:true}` goes back to
      automatic.
  - `onBlockUse`:
    - right-click opens the wheel;
    - sneak + right-click with an empty hand opens the full screen;
    - sneak + empty hand no longer takes the capacitor out (that is on the Power page now);
    - right-click with a Dislocator or OP item behaves as before.
  - `travel()`: saves the player's departure place as their Back point before `PedestalTravel.send`, and respects
    `entry.pets`.
  - Keeps the 60-second per-second history.
  - `Open` gets a `PedestalPoint transientPoint` for Back; `o.point` stays null.
- **`pedestal/PedestalData`**
  - `Entry.pets`, default true.
  - A server-wide map from player UUID to Back point, saved in NBT.
  - `version` 2; the loader accepts version 1.
- **`pedestal/PedestalTravel`**: a `pets` flag on `send`. Pets go only if the config allows it and this pedestal does.
- **New pure classes:**
  - `PedestalList`, shared with the tablet:
    - favourites first;
    - sort by spot, name, distance (other dimensions last), last used (newest first) or cost;
    - search by case-insensitive part of the name;
    - `page(pg, 50)`, `ago(ms)`, distance text such as "N 2.3k", `defaultIcon(dim, linkedTier)`.
  - `PedestalHistory`: the 60-second ring.
  - `WheelGeo`: segment angles and the hit test.

### Resources and docs
- Lang: all new keys in plain short English; remove `info.test`.
- DA-drawn 16 px sprites under `textures/gui/gadget/`: portals, points, add, power, settings, back, manage, locate.
- Guide pages: equipment/dislocator_pedestal (GuideME and Patchouli), covering the wheel, pages, keys 1-0, icons, Back,
  favourites and click slots.
- Tests:
  - `PedestalListTest`: sort, favourites, search, paging, `ago`, default icon.
  - `WheelGeoTest`: 1, 4, 8, 10 and 20 spots, inner ring, centre, gaps.
  - `PedestalHistoryTest`.
  - Back logic in `PedestalLogicTest`.
- Docs: a backlog "Decided" note and a STYLE-CHECK row for the pedestal screens and wheel.

## 2. Layout and behaviour

### 1. Window (316x236)
- **Frame:** tabs are 5 icons of 16 px at y 16, then the tab name. Page area: x 5-311, y 36-204. Status box at y 208, 24 px
  tall.
- **Portals page**
  - Ring well 84x84 on the left, with Back and Close all under it.
  - Right side, 217 px wide:
    - search box (150) and Sort (62);
    - a header row, then rows of 13 px: 9 shown, mouse-wheel scroll up to 20;
    - Open, Close and Locate along the bottom.
  - Columns (213 px): # 10, icon 10, name 75 with ★ and ↔ inside, Far 32, Used 28, State 58.
  - The Cost column is dropped: cost shows in the tooltip and in the status line for the selected row, and sorting by
    cost stays.
- **Points page**
  - List 120 px wide: search, sort cycle button, 10 rows, "◀ 1/3 ▶".
  - Details 181 px wide:
    - a 72x48 picture box, showing a 32 px item icon until job 08;
    - 5 info lines;
    - a name field;
    - Spot, ★, Icon, and Remove (click twice).
  - Refresh and the picture age wait for job 08. The landing line moves to a tooltip: "checked when it opens".
- **Add page**
  - Dislocator slot 18x18 with a 2-line label and Add.
  - Tick list, 9 rows of 13 px: tick 12, name 150, place 90, cost 40.
  - Bottom row: the Listed toggle and "Add team pedestals".
  - The tablet hint waits for job 07.
- **Power page**
  - Energy bar 14x164.
  - 3 text lines: buffer, input, crystal links.
  - Rift channel cycle button (150) and capacitor slot 18x18.
  - Cost box with 4 lines.
  - 60 s graph, about 287x60.
  - Crystal and Rift power are shown separately, because both feed at once.
- **Settings page**
  - 2 columns of 22 px rows: One portal, Hold open, Who can use, Listed, Pets and leashed mobs, Pedestal name.
  - Redstone out and Computer are info buttons: tooltip plus a status message.
  - Redstone in and Sounds are dropped.
  - One empty cell is kept for job 08's "Show pictures".
- **Wheel**
  - No window; the world is darkened behind it.
  - Outer ring: radius 100, inner edge 44, 2° gaps.
  - Inner ring, radius 26-44: Back, Manage (opens the full screen), Close all.
  - Centre disc, radius 26: the hovered point's icon and cost, or "ready in ~N s". A click on the centre cancels.
  - A 2-line status box, 200x24, under the wheel.
  - Labels:
    - number, icon and name;
    - full names up to 4 spots, 6 letters up to 10, icon only above 10;
    - the full text is always in the tooltip.

### 2. Opening
- Right-click with an empty hand, or with any item that isn't a Dislocator or an OP item, opens the wheel.
- Sneak + right-click with an empty hand, the Manage segment, or Tab in the wheel opens the full screen.
- Keys 1-0 open spots 1-10 in the wheel and on the Portals page (not while typing).
- The `` ` `` key comes with job 07.

### 3. Icons
- Automatic by default:
  - Overworld: grass block.
  - Nether: netherrack.
  - End: end stone.
  - Other dimensions: ender pearl.
  - A point made from a pedestal: that pedestal's tier item.
- To override, hold an item and click Icon; right-click Icon goes back to automatic.
- The server reads the main hand and checks the id in the registry.

## 3. Clashes, with their fixes
1. Only the first 100 points were sent (`PedestalTile.java:905,934`): fixed by server-side sort, search and 50-row pages.
2. In One portal mode `spots` has 1 entry: fixed by the new `slots`.
3. The `icon` action trusted any string (`PedestalTile.java:1070-1074`): it now reads the main hand with a registry check.
4. Point names: 32 characters everywhere.
5. Open time: 200 ticks at every tier, from the config.
6. Power: crystal and Rift are shown separately.
7. The Listed toggle and "Add team pedestals" replace the mockup's "Add this pedestal".
8. Redstone in, Sounds, the landing check before opening, and "last used by you" are cut. Pets becomes a flag per
   pedestal.
9. Job 07: the tablet must be checked before the capacitor path (`PedestalTile.java:865`), and `capin` must skip it.
10. Up to 20 spots (`PedestalConfig.java:37`): the wheel handles 20; keys reach 1-10.
11. The pedestal views stay in `gadget.client`.

## 4. Answers (recommendations taken)
1. **Slots:** click-to-fill in the JSON screen, no separate menu.
   - Dislocator: click picks the next Dislocator you carry; right-click clears. The item never leaves your inventory.
   - Capacitor: click an empty slot to put in your fullest OP item; click a full slot to take it out. Hoppers still
     work.
2. **Clicks:** right-click = wheel; sneak + right-click = full screen; the capacitor comes out from the Power page.
3. **Cost column:** dropped from the Portals list; cost stays in the tooltip, the status line and the sort.
4. **Cut or moved:** Redstone in, Sounds and the landing line are cut. Refresh and Show pictures wait for job 08; the
   tablet hint waits for job 07.
5. **Back point:**
   - one per player, server-wide, set on every pedestal trip (and tablet trip in job 07);
   - opens on the first free spot, or the single portal;
   - normal cost and cross-dimension rules;
   - not saved as a library point.
6. **Pets:** a toggle per pedestal, default on; the config stays the server-wide maximum.
7. **Name length:** 32 everywhere.
8. **Library pages:** 50 rows, sorted and searched on the server.
9. **Locate:** a 30 s outline using `FieldHighlight`, like the Solar Crystal. A button on the Portals page, and
   right-click on a wheel segment.
10. **Drag:**
    - Portals page: drag a row onto a ring segment to move or swap it.
    - Points page: "Spot: #n" click cycles, right-click goes back, shift-click = none.
11. **One portal mode:** the wheel shows the tier's spot points, and picking one opens it in the single portal (`openp`).
12. **A point not on a spot:** opens only in One portal mode (Open button on the Points page). Otherwise put it on a
    spot first.

## 5. Room for jobs 07 and 08
**Job 07 (tablet):**
- `RadialWheel` has hold-then-release mode, pages of 8, inner entries and a centre hook.
- `PedestalList` and the `slots` / `lib` JSON are shared with the tablet screen.
- The Back point is per player, server-wide.
- The Add page keeps a bottom-row place for Tablet sync.
- Clash 9 is flagged for job 07.

**Job 08 (snapshots):**
- A client hook `PointPicture.get(pedestalId, pointId)` returns null for now. It feeds the Points picture box and the
  wheel's centre.
- A Settings cell and a Refresh button place are reserved.
- UUIDs are stable keys.
