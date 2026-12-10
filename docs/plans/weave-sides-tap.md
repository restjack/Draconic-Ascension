# Crystal Weave: one machine-side crystal with the 3D sides view (#185)

Status: **plan only, for the owner's review.** No code is built for this yet. The owner picks an option (A, B or C
below) and answers the "Picked for the owner" table, then the build goes slice by slice.

> **Note (#215):** since #189 the wireless cards are gone: they became **Weave Threads**, made with the Crystal Binder
> (an old card clicked on an I/O makes a thread; cards in saves load as threads). This plan is kept as it was written,
> so "cards" and "wireless" below mean the Weave before #189.

## Goal

The owner's model (LaserIO-like):

1. A Weave crystal sits next to a machine (or a chest, a tank, a lever).
2. Clicking it opens a screen with the **3D sides view** from #182: the crystal (or the machine) in the middle, its In /
   Out faces, the neighbour blocks drawn around it, the same as on the Rift Vault and the Rift Tank.
3. In that screen the player sets each side: In / Out (and Stock), what moves (redstone, items, fluids), the channel
   colour, the filter, priority and so on. No card item is needed for a block the crystal touches.
4. The Crystal Binder links the crystal to a **Weave Relay** (for distance) or straight to another crystal.

Today the Weave I/O does part of this (redstone per side), item and fluid moves need **card items**, and the screen
lists six side buttons over two pages next to a squeezed 16-row channel list (owner's picture, 2026-12-09).

## What exists today

### The 3D sides view (#182) on the Vault and the Tank

| Part | Where | What it does |
|---|---|---|
| Picker | `ui/SidesPicker` | One per block. A `Host` gives each side's saved int, sends changes, says messages. `world(...)` for blocks that save sides by world side, `fromFront(...)` for the Vault (saved from its front). `at(pos, flow)` turns on the 3D view. Layouts: `DRAWING` (picture + legend) and `FULL` (picture + six-row list + legend). Left-click a face or row = next state, right-click = back. |
| 3D scene | `ui/SidesScene`, `ui/SidesSceneRender`, `ui/SceneView` | The real block and its real neighbours (see-through), drawn by Minecraft through a picture-in-picture renderer. Faces washed in the state's colour with In / Out chevrons, moving beams to the neighbours, a red dashed beam and "!" when a side moves something into a block that takes no part, compass floor with "You", drag to turn, wheel to zoom, corner buttons (neighbours, beams, reset). Falls back to the flat drawing when the square is under 88 px, the block is far, or the player's `sides3d` setting is off. |
| "Can the neighbour take it" | `ui/SidesNet` | The client asks the server for one bit per side for a `Flow` (`ITEMS`, `ENERGY`, `FLUIDS`, and `ITEM_FACES` / `FLUID_FACES` for a block's own faces). |
| Window | `ui/SidesPopup` | The picker in a window over the screen, opened from the **Sides** side button (STYLE-GUIDE "Side buttons", order 1). 150 px scene + list. |
| Rift Vault | `vault/client/VaultSettingsPage.sidesPicker()` | `fromFront(SideControl.VAULT, ...)`, vault look, `halfWidth` for a double vault, `at(menu.pos, Flow.ITEMS)`, drawn inline on the settings page. |
| Rift Tank | `tank/client/TankScreen.sides()` | `world(SideControl.VAULT, ...)`, `at(tile::getBlockPos, Flow.FLUIDS)`, in a `SidesPopup` from the side column. Shift-click a side changes its rate, Ctrl-click its fluid. |
| Weave card face | `gadget/client/WeaveView.facePicker()` | #182 step 6: the card's **target** block in the middle, `Flow.ITEM_FACES` / `FLUID_FACES`, one face is "Used". It already uses the picker as a single-face pick by mapping the clicked face to "the one picked". |

What the shared widget lacks for the Weave (all additive, the Vault and the Tank keep their behaviour):

- **Select mode**: a click picks a side (shows its settings in a panel) instead of cycling its state. Picked face and
  list row get a mark.
- **Per-type states on one face**: a Weave side can be redstone In and items Out at once. The face shows a summary
  state (Off / In / Out / Both over all types) and the list row names the types.
- A **`REDSTONE`** `Flow` for the warning bits (appended last, so old ids keep their place).

### How the Weave I/O stores things today (`weave/WeaveTile`)

Saved under the tile tag `weave`:

| Key | What |
|---|---|
| `links` | long array: linked Weave crystals (both ends list each other) |
| `ch`, `side` | runtime channel strengths and side outputs (kept so a reload doesn't flicker) |
| `name`, `cn` | network name; 16 channel names |
| `own`, `ownn`, `lock`, `cmp` | owner, owner name, lock, comparator colour |
| `sides` | 6 compounds, one per world side: `s` (`WeaveCard.Settings`: `tg` target, `out`, `c` colour, `inv`, `th`, `tog`, `pu`, `de`), `on`, `set` (player picked it; else the side guesses from the block it touches), `st` / `tm` (redstone timers). **Redstone only.** |
| `wireless` | list of cards: `s`, `on`, `set`, `st`, `tm`, `at` (target block), `face` (target face, item / fluid), `fl` (`WeaveCard.Flow`: `m` mode In / Out / Stock, `p` priority, `rr`, `n` stock, `fm` filter mode, `f` filter list), `item` (card item id) |
| `cards`, `rem` | pre-release format (side cards); read once, turned into side settings, the card items drop |

Cards: `WeaveCard` items (`weave_redstone_card`, `weave_item_card`, `weave_fluid_card`) carry the same data on the item
(`draconicascension:weave_card` component) so a card taken out keeps its settings. Item and fluid moves:
`WeaveMover` (every 10 ticks an In card takes from its target face and gives to Out / Stock cards of the same type and
colour on the Weave, by priority, nearest first or round-robin, through NeoForge transfer handlers). Network:
`WeaveNet.collect` (linked crystals, loaded chunks only), redstone worked out once per change (`RedstoneChannels`).
Numbers per tier: `WeaveLogic` / `WeaveConfig` (`[weave]` in the server config).

## The options

### A. Keep the Weave I/O with cards, add a separate small Tap

- The Weave I/O screen gets the 3D sides view for its six redstone sides (select a face, its settings in a panel);
  the channel list and status line are tidied.
- New block **Weave Tap** (4 tiers): a small crystal placed on a block's face, facing it. Its screen shows the target
  block in 3D; the player picks the face it works on, Push / Pull / Stock, item or fluid, colour, filter, priority. It
  reuses `WeaveMover` and `WeaveCard.Flow` (a built-in card, no item). Binder-links to a Relay or another crystal.
- Cards stay as they are (wireless targets and item / fluid moves from the I/O).

Save compat: nothing old changes. The Tap is new data. The I/O screen change is display only.

Cost: two kinds of machine-side crystal with two screens and two ways to do the same thing (an item card in an I/O
vs a Tap). Item / fluid on a block next to an I/O still needs a card item.

### B. One machine-side crystal replaces the I/O; settings in the UI, no card items; Relays only for distance

- New block **Weave Port** (name to pick), 4 tiers, placed next to a machine. Screen: 3D view, each side set in the UI
  for redstone, items and fluids (all a card does today, per side and type). Binder links Port to Relay or Port to Port.
- The Weave I/O and the three cards stop being made (no recipes, hidden from the tab and JEI). Relays stay.

Save compat (the hard part):

- An I/O can't become a Port by id alone: it has six sides touching six blocks **and** wireless cards reading blocks
  up to 24 blocks away; a Port has no wireless targets. So the I/O stays registered and **keeps working** as a hidden
  legacy block (`Migrations.hidden`, like the removed blocks in `docs/ui/MIGRATIONS.md`); its screen and saved data are
  unchanged. Breaking it gives the I/O item back; the item can't be crafted any more.
- Optional one-way convert (Shift-right-click with a Port item, or a button): an I/O with only side settings and cards
  whose target touches it becomes a Port with the same settings; cards targeting farther blocks drop as items. Uses the
  `handover` path (`LoadMigrations.HandsOver` / `TakesOver`) with tests.
- Card items in chests stay real items (owner rule: nothing lost). They do nothing new; a card right-clicked on a Port
  could copy its colour, mode and filter onto the face it points at.

Cost: two crystal families live side by side for old worlds; the remote-target feature (#80: levers and lamps that
don't touch the crystal) is gone for new builds unless Ports go everywhere.

### C. Mix (recommended)

The Weave I/O **becomes** the owner's machine-side crystal; cards stay only for what touching can't do.

- **Weave I/O, same blocks and ids:** each of its six sides gets per-type settings set in the screen: **redstone**
  (today's: Off / In / Out, colour, Invert, threshold, toggle, pulse, delay), **items** and **fluids** (Off / In / Out /
  Stock, colour, filter, priority, round-robin, Stock amount, and optionally which face of the neighbour it uses, as
  the card face pick does today). A block next to the I/O needs no card.
- **Screen:** the 3D sides view in select mode (click a face: its settings in the panel below, with Redstone / Items /
  Fluids tabs for that side), a tidy channel list and a short status line. Wireless cards get a "Cards" view (side
  column button) in the same panel style.
- **Weave Tap = a one-sided I/O:** a small crystal on one face of a block, facing it (DE Energy I/O crystal style),
  same tile class and settings model, one side only, so it fits where a full block doesn't (on a chest, between
  machines). Its screen is the same 3D view with the **target block** in the middle (pick its face) and the same panel.
- **Cards stay** for remote targets (a block that doesn't touch the crystal, within the remote range). Item and fluid
  cards that target a block touching the I/O keep working; the screen shows them on that side's panel.
- **Binder:** link I/O or Tap to a Relay (distance) or straight to another I/O or Tap (works today for crystals).
- Relays unchanged.

Save compat:

- Ids, block entity type and every saved key stay. Old `sides` compounds load as the redstone part of each side.
- New keys are added beside them: `sides[i].items` and `sides[i].fluids` (`on`, `c` colour, `face`, `fl` a
  `WeaveCard.Flow`), written only once a part is on or set, missing in old saves = Off. Nothing moves, so no `LoadMigrations` step is needed; the tests prove it (an old-format tag loads
  with every redstone setting, every card and its `Flow`, and items / fluids Off).
- Cards in I/Os and in chests are untouched.
- If the owner later wants cards on touching blocks turned into side settings: an opt-in button "Move to side" (card
  goes to the player, settings to the side), never automatic.

Why C: it is the owner's model (crystal next to the machine, settings in the 3D view, Binder to Relay or crystal) with
no new crystal family to keep alive, no legacy block, and no lost feature. The Tap is the small form of the same
crystal, not a second system. B is cleaner on paper but leaves old I/Os as a hidden legacy block with its own screen
and drops remote targets.

## What each option covers

| Issue / follow-up | A | B | C |
|---|---|---|---|
| #185 item 1: 3D sides picker on the I/O | yes (redstone sides) | yes (Port) | yes (all types per side) |
| #185 item 2: small crystal on a block, pick side, Push / Pull, filter, Binder to Relay | yes (Tap) | yes (Port is the crystal; small form optional) | yes (Tap = one-sided I/O) |
| #185 item 3: tidy channel list and status line | yes | yes (new screen) | yes |
| #80 Weave I/O + redstone card | kept | I/O and redstone card become legacy; redstone per side on the Port; remote redstone targets gone | kept; redstone per side as today, card for remote |
| #80 first-version extras (Jade, comparator, CC, lock, copy / paste, beams, clock guard) | unchanged | all to redo on the Port | unchanged, extended to the new per-type data |
| #80 Chaotic Rift bridge (open) | unchanged | on the Port | unchanged |
| #81 umbrella: "a card works on a target: a side or a remote target" | unchanged | replaced by "a side of the Port"; remote targets dropped | side settings for touching blocks, cards for remote; the umbrella text needs the update |
| #81 parts 3-5 (energy, ME, chemical / mana cards) | new card types | new per-side types on the Port | new per-side types (cards only if remote is wanted) |
| #69 follow-up: Chaotic Rift bridge | open | open | open |
| #69 follow-up: Network Map and Catalyst graph | open | open | open |
| #69 follow-up: flow beams in the card colour | open | open | open (beams per side colour fit the 3D view) |
| #69 follow-up: quests | Tap quest only | Port quests | done here (I/O + Tap quests, invisible while `crystalWeave` is off) |
| #69 follow-up: remove one filter entry in the screen | open | done by the new panel | done by the new panel |
| #69 follow-up: ride DE's relay network | open | open | open |
| #69 follow-up: energy / ME / chemical / mana cards | as cards | as Port side types | as side types (and cards for remote) |

## Design for option C

### Shared widget changes (ui package, one class per part)

- `SidesPicker.select(IntSupplier picked, IntConsumer pick)`: in select mode a click on a face or a row picks the
  side; the host still names states and details. The picked face gets the accent outline in the 3D view and the
  picked row a green bar (STYLE-GUIDE: a picked row is marked by more than colour). Key hint "Click: show this side".
- `SidesNet.Flow.REDSTONE` appended (bit = the neighbour is not air), so an Out side into air warns.
- Face state for a Weave side: Off when every type is Off, In / Out when all on types agree, Both when they differ.
  Done in the Weave host (`code(side)`), not in the widget.
- Unit tests next to the existing picker tests: select mode never cycles, the face-state summary table.

### Weave I/O screen (298 x 212, fits 320 x 240 with the side column)

- Row 1: network name field, set, links.
- Left: the 3D view (96 px) with the six-side list beside it (side, the block it touches, the summary word).
- Under it, the picked side's panel: header "North · Chest" with Redstone / Items / Fluids tabs; line 1 mode,
  colour, value, auto / take, problem; line 2 the type's options (redstone: Invert, toggle, threshold, pulse, delay;
  items / fluids: face, round-robin, priority, Stock, filter mode, add held, entries with remove).
- Right: the channel list as one sunken list (`ListColours`), 9 px rows, swatch, name, value right-aligned, hover and
  click to name; only the tier's colours.
- Status line short, state first: "Waiting (every side is Off)", "Working: 3 colours on"; second line
  "Links 0/16 · Weave: 1 crystal · Cards 0/16". Jade says the same (`WeaveLogic.status`).
- Side column: Comparator colour (today), **Cards** (the wireless cards in the same panel), Settings, Info.

### Weave Tap

- Blocks `drake_weave_tap` ... `chaotic_weave_tap`, a `facing` property, placed against a block (faces it), small
  shape. Same tile class as the I/O with one side (or a subclass with its own block entity type); tier numbers from
  `WeaveLogic` (items / mB per move, link range). Links: 1 (it is small; a Relay carries further).
- Works through `WeaveMover` and `WeaveCard.Flow`; redstone on a Tap too (same side model), so a Tap on a lever or a
  lamp works.
- Art: own placeholder model (small plate, steel emitter, a turned gem cube), DA textures only (`weave_emitter_*`,
  `weave_gem`, crystal tier side). No Draconic Evolution pixels. Final art goes to the PC hub.
- Recipes behind `crystalWeave`, lang, Jade (it is a Weave crystal, so `DAJadeWeave` lists its one side), guide
  section in `machines/crystal_weave.md`, a quest invisible while the switch is off.

### Network rule

Only Binder links join crystals (today's rule), plus the existing in-crystal pair. An earlier idea (an unlinked Tap
talks to Taps and I/Os in range on its own) is left out: the owner's model links with the Binder, and a range search
would be a second, hidden way to join. Kept in "Picked for the owner" in case it is wanted.

### Save-compat tests

- Unit: `Settings` / `Flow` round-trip (exists), new side data round-trip, an old `sides` compound with no item / fluid
  keys loads as Off.
- GameTest: place an I/O, load a tag in the old format (redstone sides set, an item card, a redstone card, a legacy
  `cards` / `rem` entry), check every value and the card items are as before; save and load again.
- GameTest: I/O side set to items In on a chest next to it, a Tap set to Out on another chest, Binder-linked through a
  Relay: items move. Same with fluids. A Tap Binder-linked to a Relay (the link list on both ends).

## Build slices (after the owner's pick)

1. Shared widget: select mode, `REDSTONE` flow, tests. Vault and Tank unchanged (their screens checked in game).
2. I/O screen: 3D view, side panel (redstone only, today's data), channel list, status line.
3. Per-side items and fluids: saved data (additive keys), `WeaveMover` ends from sides as well as cards, panel tabs,
   old-save tests.
4. Weave Tap block, tile, model, recipes, lang, Jade, guide, quest, GameTests.
5. Docs: #81 umbrella text, FEATURES.md row, wiki source; list for the PC hub (art, screen export).

## Done so far (2026-12-09, owner picked C)

1. Shared widget: `SidesPicker.select(...)` (select mode), `SideSelect` (pure: click action, face summary),
   `SidesNet.Flow.REDSTONE`, picked-face outline. Vault and Tank unchanged.
2. Screen: `WeaveView` rebuilt as above, 298 x 216 (the status box needed 4 px more than planned). Tap: same screen,
   its target block in the middle of the 3D view; a face click there picks the item / fluid face.
3. Per-side items and fluids: `WeaveTile` side parts (`Slot` with no card stack), `WeaveMover` ends from `movers()`,
   saved as `items` / `fluids` (not `it` / `fl` as first written above). Jade lists side parts that are on.
4. Weave Tap: `WeaveTapBlock` (`facing`), same `WeaveTile` (`tap()`, only the facing side, no cards, 1 link),
   placeholder model, recipes, lang, Jade, guide section, Drake Weave I/O and Drake Weave Tap quests (invisible while
   the switch is off), `WeaveTapGameTests` (old save loads, side parts save, Tap moves items through a Relay,
   Binder link to a Relay and the second link refused).
5. Docs: FEATURES.md, wiki "what DA adds", this plan.

Not done yet: cards on touching blocks are shown in the Cards list, not on their side's panel; no fluid GameTest
through a Tap (items only; the same `WeaveMover` path); the "Move to side" button.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Which model | C: the Weave I/O becomes the machine-side crystal (per-side redstone, items, fluids in the UI), Tap = its one-sided form, cards only for remote targets | A: I/O with cards plus a separate Tap; B: new Port replaces the I/O, I/O and cards become legacy |
| Small crystal's name | Weave Tap | Weave Port, Weave Node, Weave Socket |
| Tap tiers | Four (Drake to Chaotic), like every Weave crystal | One block, speed from the network |
| Tap links | 1 Binder link | The tier's link count |
| Joining without links | No: Binder links only (plus the in-crystal pair) | Unlinked Taps join Taps and I/Os within the remote range on the same colour |
| Item / fluid cards on touching blocks | Keep working, shown on that side's panel; "Move to side" button later if wanted | Convert automatically on load (rejected: moves items, owner rule) |
| Screen size | 298 x 212 | 316 x 226 (more room, closer to 320 with the side column) |
| Face pick for a side's items / fluids | Default the touching face; can pick another face of the neighbour | Touching face only |
| Tap recipe (Drake) | Shapeless: draconium ingot, hopper, ender pearl, redstone make 2 Drake Taps; higher tiers upgrade a Tap the way the I/O tiers go up | Crafted from an I/O |

## Not in this plan

Chaotic Rift bridge, Network Map / Catalyst graph, flow beams by colour, riding DE's relay network, energy / ME /
chemical / mana types: still the #69 and #81 follow-ups, each easier to add as a per-side type under option C.
