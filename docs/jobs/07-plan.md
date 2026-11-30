> **Approved by Eli 2026-11-30** ("get job 6 done then 7"): every recommendation in this plan is taken.

# Job 07 step 1 plan: Draconic Tablet

Written by the step 1 plan subagent on branch `feat/tablet` (from `feat/pedestal-ui` at f4eee8b). Not built yet; the
build follows this file once the hub replies. Where the brief's "Decided" section says more, the brief wins. Every
question in section 5 has a recommended answer; unless Eli says otherwise, the build takes the recommendation.

Words used here:
- **tablet entry**: the server-side record of one tablet: its points, active set, home, link and settings.
- **active**: a point with the check mark, so it can be opened. The tier sets how many points can be active.
- **home pedestal**: the one pedestal a tablet is linked to for syncing.

## 0. Headline choices

1. **Package `dev.restjack.draconicascension.tablet`.** The tablet's points live in their own world SavedData,
   `draconicascension:dislocator_tablets`, keyed by a tablet UUID that the item carries. This works like the pedestal's
   data.
2. **Tablet portals** are the pedestal's own portal block (`dislocator_pedestal_portal`). A server-side `TabletPortals`
   manager places and removes them, not a block entity. `PedestalPortalTile` learns a second kind of controller.
3. **Screens** reuse `GadgetView` / `GadgetScreen` through three small hooks (send, accept, still valid), carried by a
   new item packet channel, `TabletNet`. Nothing is tied to a block position.
4. **Curios is a soft dependency with no Curios code and no Curios jar.**
   - The tablet implements DE's `IDEEquipment` and is registered through DE's
     `EquipmentManager.registerCapability`. That call does nothing without Curios; with Curios, DE adds its own
     `CurioWrapper`.
   - A data tag `curios:charm` lists the four tablets.
   - Worn tablets are read through `BrandonsCore.equipmentManager`, as `ChargeService.curios` already does.
5. **Sync** is a 3-way merge with a pure, tested function. Points keep the same UUID on both sides, and each tablet
   remembers the set of UUIDs at its last sync, so deletions spread instead of coming back.
6. **Payment:** a tablet pays when the far side is ready, not when you ask. A failed opening costs nothing, so there
   are no refunds into an item that may have moved.

## 1. Files

### New: server (`tablet/`)

- **`Tablets.java`**: registration, called from `DraconicAscension` right after `Pedestals.register` (DE loaded).
  - 4 items `<tier>_dislocator_tablet`, `stacksTo(1)`, rarity as the pedestal.
  - Data components:
    - `tablet_id`: a UUID, `UUIDUtil.CODEC`, persistent and network-synced.
    - `tablet_op`: a long, persistent and network-synced, so the bar shows on the client.
  - Capabilities, on `RegisterCapabilitiesEvent`:
    - `CapabilityOP.ITEM` → `TabletEnergy`.
    - `Capabilities.Energy.ITEM` → an `EnergyHandler` like DE's `ModularItemEnergy` (`CapabilityData.java:66-99`), so
      FE chargers work too.
    - `EquipmentManager.registerCapability(event, item)` for the Curios slot.
  - Creative tab: `TOOLS_AND_UTILITIES`. DATab already takes every DA item.
  - Listeners:
    - `ServerTickEvent.Post` → `TabletPortals.tick()`;
    - `ServerStoppedEvent` → `TabletPortals.clear()`;
    - `PlayerLoggedOutEvent` → close that player's portals.
- **`TabletItem.java`**: `Item implements IFusionDataTransfer, IDEEquipment`.
  - `use`: opens the screen on the client (`Tablets.openScreen`).
  - On the server, `use` makes sure the stack has a `tablet_id` and an entry. Server ticks also give a missing UUID.
  - `isBarVisible` / `getBarWidth` / `getBarColor`: the charge bar.
  - Tooltip: tier, charge, points (from the synced `tablet_op`; the point count is a client copy), "Wear in a charm
    slot", and the hotkeys.
  - `transferIngredientData`: copies `tablet_id` and `tablet_op` from the catalyst, so tier-up keeps everything.
  - `canEquip`: true. `canRightClickEquip`: false, because right-click opens the screen.
- **`TabletEnergy.java`**: `IOPStorage` over the `tablet_op` component.
  - Capacity comes from the tier's config.
  - **Receive only:** `canExtract() = false`, `maxExtract = 0`. The tablet is never a battery for others.
  - Receive rate: capacity / 20 per tick, so an empty tablet fills in about 1 s from a fast charger.
  - The tablet's own spending goes through `TabletEnergy.spend(stack, op)`, which writes the component directly.
- **`TabletData.java`** (SavedData, `draconicascension:dislocator_tablets`, version 1).
  - `Entry`, one per tablet:

    | Field | What it holds |
    |---|---|
    | `id` | the tablet UUID |
    | `tier` | the last seen tier |
    | `points` | `List<PedestalPoint>`, unlimited |
    | `active` | ordered `List<UUID>` |
    | `home` | a UUID or null |
    | `link` | the home pedestal's UUID, or null |
    | `synced` | the `Set<UUID>` of points at the last sync |
    | `syncedAt` | ms |
    | settings | `autoSync` (default true), `confirmCross` (default true), `pets` (default true) |
    | `lastHolder`, `lastHolderName` | who last used it (shown in the Settings page tooltip) |

  - Points are saved through `PedestalData.savePoint` / `loadPoint`, made package-public static or moved to
    `PedestalPoint`.
- **`TabletLogic.java`** (pure, tested):
  - The tier table and a `Tuning` record (section 3).
  - `activeMax(tier)`, where 0 means unlimited.
  - `why(...)`: the refusal reason, in order:

    | Order | Key | When |
    |---|---|---|
    | 1 | `not_active` | the point isn't active |
    | 2 | `no_cross_dim` | another dimension below Draconic |
    | 3 | `cooldown` | still cooling down |
    | 4 | `max_open` | the tier's portal limit is reached |
    | 5 | `low_charge` | not enough OP |
    | 6 | `no_recall` | Recall home below Draconic |
    | 7 | `no_party` | Party portal below Chaotic |

  - `cost(...)`: `PedestalLogic.openCost` × party multiplier.
  - `placements(...)`: the portal candidate cells (section 2.1).
  - `wheelList(...)`: favourites among the active points, or all active points when none are favourites; 8 a page.
  - `homeTarget(...)`: the order of section 2.2.
  - `activate` / `deactivate`: respects the cap; on a full set, deactivate fails with `active_full`.
  - `captureName(biome, list)`.
- **`TabletSync.java`** (pure, tested): `merge(tablet, pedestal, synced, pedestalCap)` returns a `Result` with the
  points to add to each side, the points to delete from each side, the edits to copy, and the new `synced` set.
  - A point in `synced` that one side no longer has was deleted there, so the other side deletes it too.
  - A point missing from `synced` is new: it is copied, with the same UUID.
  - A point on both sides where the fields differ: the side with the newer `edited` wins (name, icon, fav, and
    x/y/z/yaw only if moved).
  - A brand-new point on both sides at the same place but with different UUIDs (`samePlace`) is kept once. The tablet
    takes the pedestal's UUID.
  - The pedestal's `maxPoints` cap is respected; the number skipped is reported.
- **`TabletPortals.java`**: the server manager for every open tablet portal (`List<TPortal>`, global int ids).
  - The lifecycle is the pedestal's:
    - rise row by row every 4 ticks, never replacing a non-air block;
    - LOADING: a ticket via `PedestalTickets`, the load timeout, `PedestalTravel.blocked` / `landing`;
    - OPEN: walk-through, its timer;
    - CLOSING: sink a row every 3 ticks.
  - **Pay at OPEN.** It finds the tablet by UUID on the opener (hands → curios → main inventory) and spends the cost.
    If the tablet is gone or short, the portal fails ("low charge" / "tablet not found") and the cooldown is cleared.
  - `holds(id, pos)` and `entered(entity, id)` are for `PedestalPortalTile`.
  - Access:
    - a normal portal lets only the opener through;
    - a party portal lets through anyone on the opener's team (`RiftTeams.same`);
    - mobs never go through on their own.
  - Travel: `PedestalTravel.saveBack(sp)`, then `PedestalTravel.send(..., pets = entry.pets)`, and `lastUsed` on the
    tablet point.
  - The cooldown map: player UUID → game tick when it ends. It is in memory, which is fine because portals close on a
    restart anyway.
  - An origin chunk that is unloaded drops its portal: tickets are released and the cells remove themselves.
- **`TabletService.java`**: the server side of the screen, the wheel and the hotkeys.
  - `find(player, tabletId)`: main hand, off hand, curios (`EquipmentManager.findItem` by predicate), in that order.
    Hotkeys use `findWorn(player)`, which looks in the same places and returns the first tablet.
  - `state(player, stack, view)`: the JSON in section 2.6.
  - `act(player, stack, msg)`: the actions in section 2.6.
  - `sync(player, entry, pedestalEntry)`: checks `RiftTeams.mayEdit(pedestal.owner, player)`, applies a
    `TabletSync.Result` to both lists through `PedestalData.changed()`, fills empty pedestal spots like `addPoints`,
    and returns "added N / removed M".
  - Auto-sync runs (when `autoSync` is on and a pedestal is linked):
    - when the screen or the wheel opens;
    - after each tablet point change (capture, rename, remove, fav, icon, home);
    - at most once every 2 s per tablet.
  - The pedestal may be unloaded: its points are in `PedestalData`.
- **`TabletNet.java`**: packets like `GadgetNet`, but not tied to a block.
  - `Up`: JSON of 4,000 chars at most. Its field `tid` is the tablet UUID, or `"worn"` for hotkeys.
  - `Down`: JSON of 200,000 chars at most.
  - Hotkeys send `Up {tid:"worn", a:"back"|"home"|"wheel"|"open"}`. The server re-checks that a tablet is worn or held.

### New: client

- **`tablet/client/TabletClient.java`**
  - Category `key.category.draconicascension.tablet`. Four `KeyMapping`s, `KeyConflictContext.IN_GAME`:
    - `tablet_wheel` = `GLFW_KEY_GRAVE_ACCENT`, no modifier;
    - `tablet_open` = Alt+T (`KeyModifier.ALT`);
    - `tablet_back` = Alt+B;
    - `tablet_home` = Alt+H.
  - On `ClientTickEvent.Post`, with no screen open and a tablet worn or held (client check through
    `ChargeService.curios` + the hands):
    - wheel `isDown` → open `TabletWheelView`;
    - the other three on `consumeClick`.
  - The `TabletNet.Down` handler goes to the open `GadgetScreen`.
  - It keeps the last wheel state per tablet, so the wheel draws at once while the reply is on its way.
- **`gadget/client/GadgetView` + `GadgetScreen`**: three hooks; the pedestal and gadget behaviour stays the same.
  - `transmit(JsonObject)`: by default `GadgetClient.send(pos, msg)`; the tablet uses `TabletNet`.
  - `accepts(JsonObject)`: by default the x/y/z check at `GadgetView.java:274-275`.
  - `stillValid(Minecraft)`: by default today's block and 15-block check (`GadgetScreen.java:23-27`); the tablet checks
    that the tablet is still held or worn.
  - `pos` stays as it is. Item views pass `BlockPos.ZERO` and never use it.
- **`gadget/client/PointText.java`**: point helpers moved out of `PedestalBase` (`stack`, `icon`, `where`, `dimName`,
  `pointTip`, `eta`, `trim`, `drawTrim`, `js` / `jl` / `ji` / `jb` / `objects`), so the tablet views don't copy them.
  `PedestalBase` delegates.
- **`gadget/client/TabletBase.java`** (`extends GadgetView`): the tablet JSON, the tablet id, `send` through
  `TabletNet`, the status line, and actions shared by the screen and the wheel: open, back, home, party, close.
- **`gadget/client/TabletView.java`**: the 316x236 screen with 4 tabs, plus the page builders `TabletPointsPage`,
  `TabletCapturePage`, `TabletPortalPage` and `TabletSettingsPage` (layout in section 2.5).
- **`gadget/client/TabletWheelView.java`**: the frameless hold-to-pick wheel (section 2.4). The release of the wheel
  key (`keyReleased` matching the KeyMapping) calls `RadialWheel.release()`. The mouse wheel turns pages.
  Movement keys are passed through (section 2.4).
- **`gadget/client/TabletShots.java`**, registered in `monitor/client/ScreenExport.java:53-61`:
  - the 4 pages at Draconic;
  - Points at Drake (1 active);
  - the wheel at Wyvern, at Draconic (2 pages) and with no favourites.

### Changed: pedestal code

- **`pedestal/PedestalPortalTile.java`**: a `kind` byte, saved, where 0 is a pedestal and 1 is a tablet.
  - `linkTablet(int id)`.
  - `tick`: a tablet cell asks `TabletPortals.holds(id, pos)`.
  - `entered`: goes to `TabletPortals.entered`.
  - Old cells load as kind 0.
- **`pedestal/PedestalPortalBlock.java`**: a static `state(axis, open, Set<BlockPos> all, BlockPos p)`, moved out of
  `PedestalTile.portalState` (`PedestalTile.java:685-695`) so both controllers draw the same edges.
- **`pedestal/PedestalTravel.java`**: `saveBack(ServerPlayer)` moves here from `PedestalTile.java:786-791` (private
  today), so tablet trips set the Back point too, as job 06 answer 5 says.
- **`pedestal/PedestalPoint.java` + `PedestalData`**:
  - a new `edited` field (ms) for the sync's "newest wins"; it loads as `created` when missing;
  - `PedestalTile` sets it on rename, fav and icon;
  - `PedestalData` stays version 2, because a missing tag is harmless;
  - `savePoint` / `loadPoint` become public, for `TabletData`.
- **`pedestal/PedestalTile.java`**
  - **`onBlockUse` (`:923-952`): the tablet comes first**, before `dislocator` / `capacitor`.
    - Client: sneak + tablet does nothing on the client (the server answers). A plain right-click with the tablet
      opens the pedestal wheel as before.
    - Server: sneak + right-click with the tablet → `TabletService.linkAndSync(sp, stack, entry())`, which links the
      pedestal if the tablet has no link (or is linked elsewhere), then syncs.
    - Messages:
      - "Linked and synced: +N here, +M on the tablet";
      - "You can't edit this pedestal".
    - The tablet's `canExtract=false` already keeps it out of `EnergyUtils.canExtractEnergy`. The explicit check makes
      the order safe whatever an addon does.
  - **`capacitorIn` (`:1359`): skip `TabletItem`.**
  - New action `tsync` (Add page), which needs `mayEdit`:
    - it syncs the first tablet the viewer has (hands → curios → main inventory) and links it;
    - it answers `info:tsync:<added here>:<added on tablet>:<removed>`;
    - with no tablet carried, it answers `no_tablet`.
  - The Add page state gets `tab` (does the viewer carry a tablet; linked to this pedestal?).
- **`gadget/client/PedestalAddPage.java:52`**: the Tablet sync button, 22x14 at 284,152 (an icon button, "sync").
  - Tooltip: "Sync tablet: copies points both ways with the tablet you carry and makes this its home pedestal".
  - Status line: the server's answer.
- **`pedestal/WheelGeo.java`**: `hit(..., innerRotation)` and `start` / `end` / `mid` with a rotation. With 0, the
  pedestal is unchanged. The tablet passes 270° so inner segment 0 (Back) is on the left and 1 (Home) on the right,
  as the mockup shows (`tablet-wheel-mockup.html:173`).
- **`client/RadialWheel.java`**:
  - `setInnerRotation(deg)`;
  - `Model.scroll(int dir)` (default does nothing), called from `mouseScrolled`;
  - `Model.pages()` / `page()` (default 1 / 0): page dots, 5 px, 16 px apart, at radius 114 under the wheel;
  - hold mode already exists.
- **`gadget/client/PointPicture.java`**: rename the first parameter to `ownerId` (a pedestal or tablet UUID). It still
  returns null.

### Resources

- `assets/draconicascension/items/<tier>_dislocator_tablet.json`, `models/item/...`, and
  `textures/item/<tier>_dislocator_tablet.png`, 16 px and DA-drawn by a new `tools/make_tablet_icons.py`: a dark slab
  with a tier-coloured rim (`#5fb0ff`, `#a64dff`, `#ff8a1e`, `#ff3355`, from the mockup) and a purple swirl screen.
  No DE pixels.
- GUI sprites (16 px, added to `tools/make_gadget_assets.py`): `gadget/capture`, `home`, `party`, `sync`, `active`,
  `tablet`, `keys`.
- `data/curios/tags/item/charm.json`: the 4 tablets.
- `data/draconicascension/curios/entities/tablet.json`: `{"entities":["minecraft:player"],"slots":["charm"]}`. DE
  already gives players a charm slot (`Draconic-Evolution/src/main/generated/data/draconicevolution/curios/entities/curio.json`);
  this is a harmless safety copy. Without Curios, both files are ignored.
- Recipes in `data/draconicascension/recipe/tablet/` (section 2.7), with the `neoforge:mod_loaded draconicevolution`
  condition like the pedestal's.
- Lang (`en_us.json`), plain short English:
  - items;
  - 4 keys and the category;
  - all screen and wheel text;
  - messages;
  - the Add page sync button.
- Guide pages:
  - new `equipment/dislocator_tablet` in GuideME `.md` + Patchouli `.json`;
  - the `dislocator_pedestal` pages get a "Tablet sync" paragraph.
- Config: a new `[tablet]` section in `draconicascension-pedestal.toml` (section 3).
- Docs:
  - a backlog "Decided / built" note;
  - STYLE-CHECK rows for the tablet screen and the tablet wheel;
  - README: items, keys, and Curios optional.

### Tests (`src/test/.../tablet/`)

- `TabletLogicTest`:
  - each tier's limits (active 1/4/16/unlimited, portals 1/1/2/3, cross-dimension, recall, party);
  - the order of the `why` checks;
  - party cost ×2;
  - placement candidates for the 4 facings;
  - the wheel list (favourites only, the fallback to all active, 8 a page, 17 favourites = 3 pages);
  - the home target order;
  - activate on a full set.
- `TabletSyncTest`:
  - new on either side;
  - deleted on either side, including after a sync;
  - an edit on both sides, newest wins;
  - the same place with different UUIDs;
  - the pedestal cap;
  - a first sync with an empty `synced` set means a union, with no deletions.
- `WheelGeoTest`: inner rotation 270 with 2 segments (left / right hit), and 0 still as before.
- `TabletEnergyTest`, only if the clamping maths sits in `TabletLogic`: receive clamps to capacity and rate; spending
  never goes below 0.

## 2. Behaviour and layout

### 2.1 Tablet portals (Not decided 1: where they open)

- **Size:** 1 wide x 2 tall. A party portal is 2 wide x 3 tall.
- **Where:** the plane faces you, on your horizontal facing (`player.getDirection()`), at feet level. Candidates are
  tried in this order:
  1. 2 blocks in front;
  2. 3 in front;
  3. 2 in front shifted 2 to the left;
  4. 2 in front shifted 2 to the right;
  5. 3 in front shifted 2 to the left;
  6. 3 in front shifted 2 to the right.

  The first one where every cell is loaded, inside build height and **air** wins. Nothing is ever replaced. With none
  free: "No room: needs 1x2 air in front of you" (or 2x3 for a party portal). Your other open portals count as taken,
  so a second or third portal goes beside the first.
- **Time:** open 10 s (200 ticks), 20 s for a party portal. The same rise and sink as the pedestal; "loading" blocks
  entry until the far side is loaded (the pedestal's timeout, 200 ticks).
- **Who:** only the opener walks through a normal portal (others see "Not your portal"). Pets and leashed mobs go with
  the player when the tablet's Pets setting is on (default on; the config `bringPets` stays the server maximum).
- **Rules** are the pedestal's: wards and claims, safe landing, Back saved on each trip, the arrival cooldown.
- **No two-way return portal** for a tablet trip: Back does that.
- **Cooldown:** 15 s per player, started when you ask for a portal, and cleared if the opening fails. The item also
  shows the vanilla cooldown sweep.
- **Max at once:** 1 / 1 / 2 / 3, per player. A party portal counts as one.

### 2.2 Home (Not decided 2: what sets "home")

- **Home is one tablet point marked ⌂.**
  - On the Points page, the ⌂ button sets it (only one; click again to clear).
  - On the Capture page, the "Make home" toggle sets it for the new point.
- When no point is marked, Recall home goes to the **linked home pedestal's front** (2 blocks in front, facing it,
  like "Add this pedestal" points).
- Otherwise: "No home set: mark a point with ⌂ or link a pedestal".
- Recall home opens a **portal in front of you** (not an instant teleport), with the normal cost and rules.
- **Draconic and up** (mockup: `recall: true` from Draconic, `tablet-ui-mockup.html:110`).
- The home point does not need to be active.
- Alt+H and the wheel's right inner segment use it.

### 2.3 Party portal (Not decided 3: who can follow, how long)

- **Chaotic only.** 2 wide x 3 tall, **open 20 s**, **cost ×2**.
- **Who:** the opener plus **anyone on the opener's team** (FTB Teams through `RiftTeams.same`; without FTB Teams, the
  opener only, so it acts like a normal portal).
- Each traveller's own pets go with them, and each traveller gets their own Back point.
- It counts as one of the Chaotic tablet's 3 portals.

### 2.4 Quick wheel (` held)

- **Opens** when ` goes down with no screen open and a tablet **worn (charm slot) or held in either hand**. The client
  checks; the server checks again on every action.
- **Layout** (frameless, 220x236, the world darkened):
  - **Outer ring:** up to 8 points, the active favourites, or all active points when none are favourites. Each
    segment shows the icon and the name (the mode from `WheelGeo.labelMode`), and the tooltip has the details.
  - Segments that can't open are greyed, with the reason (`why`) in the centre and the status line.
  - **Inner ring**, rotated 270°: Back on the left, Recall home on the right. Home is greyed below Draconic.
  - **Centre:** `PointPicture` (null until job 08), else the hovered icon, the cost ("×4" in red across dimensions),
    or the wait; "cancel" when on the middle.
  - **Page dots** under the wheel; the mouse wheel turns pages.
  - **Status box** 200x24 at y 208: the hovered point, "charge X / Y OP · ready" or "cooldown N s".
- **Release** of ` picks what is under the mouse (a flick past the rim counts, `WheelGeo` "beyond"). Release on the
  middle cancels. Clicks do nothing in hold mode.
- "Ask before other dimension" applies only to the screen. On the wheel the centre shows the ×4 cost, and release
  opens.
- **Movement keeps working:** while the wheel is open, every tick copies the physical state of forward / back / left /
  right / jump / sneak / sprint into their KeyMappings (`KeyMapping.set(key, InputConstants.isKeyDown(...))`), and
  `isPauseScreen()` is false.
- The pick goes up as `{a:"open", p:<id>}`. The server opens it in front, and the wheel closes at once on release.

### 2.5 Screen (Alt+T, or right-click the tablet): 316x236, the frame and numbers of the pedestal screen

- **Frame:**
  - 4 tab icons, 16 px, at y 16: Points / Capture / Portal / Settings;
  - charge bar 60x6 and "21.5M OP" plus "⟳ ready" at the top right, left of the theme and info buttons;
  - page area x 5-311, y 36-204;
  - status box at y 208, 24 tall.
- **Points**
  - The list is 170 px wide:
    - search box (104) and Sort (62: Name / Far / Used / Cost / Active, favourites always on top), using
      `PedestalList.sorted`, where "spot" sort becomes "active first";
    - a header row, then 10 rows of 13 px: icon 10, flags 18 (★ ⌂ ✔), name 84, Far 32, Used 24;
    - "◀ 1/3 ▶", with 50-row server pages as on the pedestal;
    - "3/16 active" beside the search box.
  - The details are 132 px wide:
    - picture box 72x48, the 32 px icon until job 08;
    - 4 lines: name; dimension and x y z; used; cost (×4 note);
    - a name field (32 characters);
    - the button row: Open 36, then ★, ✔ active, ⌂ home, Icon, ✕ (16 each; ✕ needs a second click).
  - The Icon button takes the item in **the hand that isn't holding the tablet** (main hand first). Right-click Icon
    goes back to automatic.
  - Double-click a row opens it.
- **Capture**
  - Left: a view box 140x96, the dimension's default icon and "Pictures come later" until job 08, and "Here: O 412 64
    -96 · Birch Forest".
  - Right column (x 150-306):
    - name field 156, prefilled with the biome name, made unique;
    - Icon button and "from your other hand / automatic";
    - toggles "Active" (on if there is room) and "Make home";
    - a big "Capture this spot" button 156x24 with the line "saved and active (4/16)" or "saved; 16 active already";
    - "Retake picture" 156x20, **disabled** with the tooltip "Pictures come with a later update" (job 08 turns it on).
  - Saves x / y / z, yaw / pitch and the dimension where you stand.
- **Portal**
  - 4 cards of 150x40 (2x2): Open: <selected>, Back, Recall home, Party portal. Each has an icon, a title, the cost,
    or the reason in grey.
  - Under the cards, a well listing open portals (up to 3 rows: name, "loading" or "Ns", ✕ close) and Close all.
  - A line: "Cooldown: ready · 15 s after each portal".
- **Settings**
  - "Home pedestal: <name> (Tier) · O x z", with Sync now (60), Unlink (40), and "Last synced 2m ago · 12 points".
  - Toggles in 2 columns of 22 px rows: Auto-sync, Ask before other dimension, Pets and leashed mobs, and an empty
    cell kept for job 08's "Show pictures".
  - A hotkeys box: 4 lines with the live binds (`KeyMapping.getTranslatedKeyMessage`), and "Change in Controls",
    which opens vanilla's key binds screen.
  - A worn line: "Worn in a charm slot" / "Held" / "Curios not installed: hold it for hotkeys".
  - **Cut:** Sounds (the pedestal cut it too) and "Charge from Rift Link" (the module is gone; Link Cards already
    charge worn Curios).
- Every control has a tooltip and every click a status message (`STYLE-CHECK.md`). Names are trimmed with "…" and
  shown in full in the tooltip.

### 2.6 Server JSON and actions (`TabletNet`)

**State** (Down):
- `tid`, `t` (tier), `e` / `m` (OP), `cd` (cooldown ticks left), `max` (portals at once);
- `open[] {id, n, st, left, party}`;
- `act` / `actMax`, `np`;
- `home` (point id or ""), `homeVia` ("point" | "pedestal" | "");
- `link {n, tier, d, px, pz, edit}`, `syncedAgo`, the settings flags;
- `back {d, px, py, pz, c, why}`;
- `here {d, x, y, z, biome}`;
- `worn`, `ack`, `err`;
- `lib` (Points tab only: 50 rows, `nf`, `pg`);
- `wheel[]` (wheel only, all wheel points);
- `sel` (the selected point, full).

Point rows match the pedestal's `pointJson` keys (`id n d px py pz c ic ica u dist far fav why`) plus `act` and `home`.
Cost, distance and far are measured from the player.

**Actions** (Up): `open {p}`, `back`, `home`, `party {p}`, `close {id}`, `closeall`, `capture {n, icon?, act, home}`,
`rename {p, v}`, `delete {p}`, `fav {p}`, `act {p}`, `sethome {p}` (empty clears), `icon {p, clear?}`, `sync`,
`unlink`, `autosync`, `confirm`, `pets`.
- Every action finds the tablet by `tid` on the sender (hands / curios), or `worn` for hotkeys.
- Values from the client are never trusted: ids are looked up, names are cut to 32, icons are read from the hand.

### 2.7 Recipes and tier-up (Not decided 4)

| Tier | Recipe | Fusion energy |
|---|---|---|
| Drake | shaped `IGI / CAC / IEI`: I Draconium Ingot, G Tinted Glass, C Draconium Core, A Advanced Dislocator, E Ender Eye | — |
| Wyvern | fusion, catalyst Drake tablet: 2 Wyvern Cores + 2 Wyvern Energy Cores, tech wyvern | 8M |
| Draconic | fusion, catalyst Wyvern tablet: 2 Awakened Cores + 2 Draconic Energy Cores, tech draconic | 32M |
| Chaotic | fusion, catalyst Draconic tablet: 2 Chaotic Cores + 2 Chaotic Energy Cores + 2 Large Chaos Fragments, tech chaotic | 128M |

- The fusion energies match the tablet's charge, and they are half of the pedestal's 16M / 128M / 1,024M.
- Tier-up keeps the UUID (points, active set, home, link) and the OP (`transferIngredientData`).
- A higher tier just lifts the caps. Active points above an old cap stay as they are.

### 2.8 Curios (Not decided 5)

- **Soft dependency.** No Curios class is referenced by DA:
  - equipping comes from the `curios:charm` tag plus DE's `EquipmentManager.registerCapability` (DE's `CurioWrapper`
    only loads with Curios);
  - reading worn tablets goes through `BrandonsCore.equipmentManager`.
- Without Curios the tablet works when held (either hand), and the Settings page says so.
- `neoforge.mods.toml` needs no Curios entry. An optional `[[dependencies]] modId="curios" type="optional"` with
  `ordering="NONE"` may be added for documentation only.

## 3. Config (`[tablet]` in `draconicascension-pedestal.toml`)

| Key | Drake / Wyvern / Draconic / Chaotic | Notes |
|---|---|---|
| `activePoints` | 1 / 4 / 16 / 0 | 0 = unlimited |
| `portalsAtOnce` | 1 / 1 / 2 / 3 | |
| `capacity` | 2M / 8M / 32M / 128M OP | locked |
| `crossDimension` | F / F / T / T | |
| `recallHome` | F / F / T / T | |
| `partyPortal` | F / F / F / T | |

Shared keys:

| Key | Default | What it sets |
|---|---|---|
| `enabled` | true | Master switch for tablet portals. |
| `cooldownTicks` | 300 | The 15 s cooldown. |
| `openTicks` | 200 | How long a normal portal stays open. |
| `partyOpenTicks` | 400 | How long a party portal stays open. |
| `partyCostMultiplier` | 2.0 | Party portal cost. |
| `portalWidth` / `portalHeight` | 1 / 2 | Normal portal size. |
| `partyWidth` / `partyHeight` | 2 / 3 | Party portal size. |
| `portalDistance` | 2 | Blocks in front for the first candidate. |
| `receivePerTickDivisor` | 20 | Receive rate = capacity / 20. |
| `maxPoints` | 0 | Points per tablet, 0 = unlimited. |
| `autoSyncMinTicks` | 40 | Shortest gap between auto-syncs. |

Costs (opening 50,000 + 25 per block, ×4 to another dimension), the load timeout, landing, wards, claims, pets and the
arrival cooldown all come from the pedestal's existing keys, so the tablet always costs the same as the pedestal.

## 4. Clashes and spec points, with fixes

1. **Hotkeys:** the mockups show B/V/N/H (`tablet-ui-mockup.html:127`, `tablet-wheel-mockup.html:45,50`). The locked
   keys win: ` / Alt+T / Alt+B / Alt+H.
   - ` is mapped by its key position (GLFW), so on non-US layouts it is the key left of 1. It can be rebound in
     Controls.
2. **"Charge from Rift Link"** (`tablet-ui-mockup.html:304,363`): the Rift Link module was removed (`README.md:197`).
   It is cut. Link Cards already charge items in any slot, Curios too (`riftcharge/LinkCard.java:27`,
   `ChargeService.java:140-141`). The tablet takes OP, so this just works.
3. **Name length:** the mockup has `maxlength="24"` (`tablet-ui-mockup.html:257`); the code has `NAME_MAX = 32`
   (`PedestalTile.java:965`). Use 32, as job 06 decided.
4. **"Sounds" toggle** (`tablet-ui-mockup.html:307`): the pedestal cut Sounds in job 06. Cut it here too.
5. **Pictures:** the picture box, "Retake a picture", "Show pictures" and "6 faces"
   (`tablet-ui-mockup.html:264,306`) are job 08. Places are kept; see section 6.
6. **Inner ring left/right:** the mockup (`tablet-wheel-mockup.html:173`) has them left/right; `WheelGeo` puts inner
   segment 0 at the top (`WheelGeo.java:35-45`). Fix: an inner rotation parameter, default 0.
7. **"Movement keys still work"** (`tablet-wheel-mockup.html:73`): a vanilla Screen stops movement. Fix: pass the
   movement keys through each tick (section 2.4).
8. **Screens and packets are tied to a block:**
   - `GadgetNet` needs a BlockPos within 16 blocks (`GadgetNet.java:25,52-56`);
   - `GadgetView.pos` is final, and `receive` checks x/y/z (`GadgetView.java:45,274-275`);
   - `GadgetScreen` closes beyond 15 blocks (`GadgetScreen.java:23-27`).

   Fix: `TabletNet`, plus the three `GadgetView` hooks (section 1).
9. **Portal cells only know a pedestal** (`PedestalPortalTile.java:31-34,45-50`), and the portal lifecycle lives inside
   `PedestalTile` (`:315-361`, `:573-716`). Fix: a `kind` on the cell, plus `TabletPortals` reusing `PedestalTravel`,
   `PedestalTickets` and the new static `PedestalPortalBlock.state`. The pedestal's own logic is not refactored, to keep
   job 06 safe.
10. **Job 06 note: the tablet before the capacitor path** (`PedestalTile.java:926-928`). Also the client branch
    (`:929-934`): with sneak + tablet it would open the wheel, so it must skip that case. Fixed in `onBlockUse` as in
    section 1.
11. **Job 06 note: capin must skip the tablet** (`PedestalTile.java:1359`). Done, and `canExtract=false` doubles it.
12. **Job 06 note: tablet sync on the Add page** (`PedestalAddPage.java:28,52`, place 284,152). Done as the `tsync`
    action.
13. **The Back point** is set only by pedestal trips, because `saveBack` is private (`PedestalTile.java:786`). It moves
    to `PedestalTravel` and is shared.
14. **Wheel shows "favourites among the active points"** (`tablet-wheel-mockup.html`, How it works). A Drake tablet
    has 1 active point and an empty wheel if that point isn't a favourite. Fix: fall back to all active points when
    none are favourites.
15. **The spec's "Drake 1 point"** (backlog line 41) means 1 *active*. Storage is unlimited (backlog line 48). The plan
    follows line 48.
16. **"Recall home" and "Party portal" tiers** are only in the mockup (`tablet-ui-mockup.html:110-111`: recall from
    Draconic, party on Chaotic). The plan takes them as the spec (questions 2 and 3).
17. **Sync deletions:** a plain two-way merge would bring deleted points back. Fixed by the `synced` set (section 1,
    `TabletSync`).
18. **DE's `DislocatorAdvanced.findDislocator`** also searches the main inventory
    (`DislocatorAdvanced.java:540-557`). The spec says hotkeys work "worn or held", so the tablet's hotkeys don't search
    the inventory. Paying at OPEN does search it, so moving the tablet into the inventory while a portal loads doesn't
    break the trip.

## 5. Questions, each with a recommended answer

1. **Item ids and names?** Recommended: ids `<tier>_dislocator_tablet`, shown as "Drake Dislocator Tablet" (Wyvern /
   Draconic / Chaotic), with "Draconic Tablet" as the family name in the guide. This avoids "Draconic Draconic Tablet"
   and matches the pedestal's naming.
2. **Recall home: a portal or an instant teleport?** Recommended: a **portal in front**, with the same loading, ward and
   landing checks, pets along, and Back saved.
3. **What is home?** Recommended: the point marked ⌂; with none marked, the linked pedestal's front; otherwise
   refused. Draconic and up.
4. **Party portal?** Recommended: Chaotic; opener + FTB team; 20 s; ×2 cost; 2x3; counts as 1 of the 3 portals.
5. **Where do portals open?** Recommended: 1x2, 2 blocks in front at feet level, facing you. The six candidates are in
   section 2.1. Only air, never replacing blocks. 10 s.
6. **Sync model?** Recommended: one linked home pedestal per tablet; a two-way 3-way merge with the same point UUIDs;
   deletions spread; the newest edit wins.
   - Auto-sync on screen or wheel open and after tablet edits.
   - Shift + right-click a pedestal links and syncs.
   - The pedestal's Add page has a Sync button.
7. **Who may sync?** Recommended: whoever may edit the pedestal (`RiftTeams.mayEdit`: owner, team, op). It works with
   the pedestal unloaded and at any distance (`PedestalData` holds the points).
8. **Who may use a tablet?** Recommended: whoever holds or wears it. The item is the key, like DE's Dislocators. There
   is no owner lock.
9. **When is OP taken?** Recommended: when the far side is ready, so a failed opening costs nothing (no refunds into a
   moved item). There is a charge check when you ask, so "low charge" shows at once.
10. **Cooldown scope?** Recommended: per player, 15 s, started when you ask, cleared if the opening fails.
11. **Wheel with no favourites?** Recommended: show all active points (8 a page).
12. **Inner ring?** Recommended: Back on the left, Home on the right, as in the mockup (a `WheelGeo` rotation).
13. **Movement while the wheel is held?** Recommended: yes, pass the movement keys through.
14. **Confirm for other-dimension trips on the wheel and hotkeys?** Recommended: no; the confirm is for the screen only.
    The wheel shows the ×4 cost in red.
15. **Cut from the mockup?** Recommended: Sounds and "Charge from Rift Link". Pictures, Retake and Show pictures wait
    for job 08.
16. **Can the tablet power other things?** Recommended: no. It receives OP only (`canExtract=false`).
17. **Pets toggle on the tablet?** Recommended: yes, per tablet, default on (like the pedestal's).
18. **Import from Dislocators on the tablet?** Recommended: no. Import on the pedestal's Add page, then sync.
19. **Hotkeys with the tablet in the hotbar but not held (no Curios)?** Recommended: no, keep the spec's "worn or held".
    The off hand counts as held.
20. **Two-way return portal for tablet trips to a pedestal point?** Recommended: no; Back covers going back.
21. **Capture in another team's claim or ward?** Recommended: allowed. Opening a portal there is refused anyway, by the
    pedestal's rule.

## 6. Room for job 08 (snapshots)

- `PointPicture.get(ownerId, pointId)` (renamed parameter) feeds:
  - the tablet's Points picture box (72x48);
  - the Capture view box (140x96);
  - the wheel's centre.
- Because synced points keep **the same UUID** on the pedestal and the tablet, job 08 may key pictures by point UUID
  alone and share them.
- A client hook `PointPicture.captured(String ownerId, String pointId)` does nothing for now. `TabletCapturePage` calls
  it when the server confirms a capture (`info:captured:<id>`), so job 08 can take the first picture right there,
  where the player stands.
- The disabled "Retake picture" button (156x20) and its action name `retake {p}` are reserved. The server answers
  `info:later` for now.
- The Settings page keeps one empty toggle cell for "Show pictures".
- `TabletPortals` keeps a `pointId` on each portal, so job 08 can draw the picture on tablet portals like pedestal
  ones.

## 7. Jars

- **No jar is missing for this plan.** It compiles against what is in `libs/` (`Draconic-Evolution-26.1.2-3.1.4-unofficial-1.40.jar`
  for `IDEEquipment` / `EquipmentManager` / `IFusionDataTransfer`, and `BrandonsCore-3.2.1+26.1.2-port.5.jar` for
  `IEquipmentManager` / `CapabilityOP` / `IOPStorage`).
- **No Curios API jar is in `/work/da-pedestal/libs`** (it links to `/work/Draconic-Ascension/libs`), and the plan
  doesn't need one.
  - If Eli wants direct Curios API use instead (for example its own `ICurioItem`), the needed file is
    `curios-neoforge-15.0.0+26.1.2-api.jar`. That is the version the DE fork builds against (`gradle.properties:25`,
    `curios_version=15.0.0+26.1.2`).
  - It is already on Tower at
    `/work/Draconic-Evolution/.gradle/port-work/mirror/top/theillusivec4/curios/curios-neoforge/15.0.0+26.1.2/curios-neoforge-15.0.0+26.1.2-api.jar`
    and could be copied into `libs/`. Nothing downloaded.
  - The pack's own Curios version couldn't be read from any file here. Check it in the instance's mods folder before
    release; the tag and DE-equipment route works with any Curios that reads `curios:charm`.

## 8. What Eli should test in game (step 2)

1. Craft Drake → Chaotic. Points, OP and home survive each fusion.
2. Charge in a Rift Charger, with a Link Card while worn in the charm slot, and in a DE charger. The bar fills.
3. Wear it in the charm slot: ` wheel (hold, point, release; flick past the rim; release in the middle = cancel;
   scroll pages; walk while holding). Alt+T / Alt+B / Alt+H.
4. Without Curios installed: the game loads; the tablet works held in either hand.
5. Portals: 1x2 at 2 blocks in front; a wall at 2 → 3 → sideways; no room → message.
   - A second and third portal at Draconic / Chaotic go beside the first.
   - Only you can pass. Pets follow.
   - The 15 s cooldown; a failed load costs nothing and clears the cooldown.
6. Party portal at Chaotic: a teammate passes, a stranger doesn't. 20 s, ×2 cost.
7. Recall home: the ⌂ point, then a linked pedestal's front, then "No home set".
8. Sync:
   - shift + right-click a pedestal links and syncs;
   - the Add page Sync button;
   - delete on the tablet → gone from the pedestal after the sync, and the reverse;
   - rename on both sides → newest wins;
   - auto-sync off → no change until Sync now.
9. A pedestal right-click with the tablet still opens the pedestal's wheel. Power page capin never takes the tablet.
10. Back: after a tablet trip, Back (Alt+B, the wheel, the pedestal wheel) returns to where you left.
