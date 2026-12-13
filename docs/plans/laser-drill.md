# Crystal Laser Drill (#375)

From the ideas list (#348, I9): a hand-held mining laser in the spirit of Mining Gadgets, with DA's own art and code.
Hold use to send a beam at blocks; they crack and break over time, each on its own timer by hardness. It runs on DE OP,
Rift charging fills it, and it comes in Drake, Wyvern, Draconic and Chaotic. Upgrades go in a DE module grid. The issue
body is the full spec; this plan splits it into parts that can each be merged and tested alone.

Behind a new `laserDrill` switch in `[features]`, off by default (like `chaosLance`, `launchPad` and `elevator`): the
switch gates the recipes and the quests, the items are always registered.

## Since this plan (main, 2026-12)

The parts below say what was built at the time. Later issues changed some of it; the in-game guide page
(`guide/equipment/laser_drill.md`) and `docs/wiki/laser-drill.md` describe the drill as it is now:

- **Module grids** (#400): Drake 4x4, Wyvern 5x5, Draconic 7x7, Chaotic 8x8 (not 2x2 to 5x5), and every module can be
  switched off while it stays fitted. Plan: `docs/plans/laser-drill-grids-power.md`.
- **Settings strip** (#473, #474): the V wheel is gone. Holding V opens a strip above the hotbar with five tabs (Dig,
  Items, Restore, Modules, Sound) and a tile per setting (`LaserStrip`, `client/LaserDrillStrip`). Depth and Range are
  gone: Area and Ore only always dig one layer a swing (hold use to keep going) and the beam always has its full reach;
  drills saved with another depth or range load that way. The lang keys keep the `laser_drill_wheel` prefix.
- **More modules:** Shears (#416), Liquid Void (#417), Muffler (#419), Undo of the last digs (#418) and the Laser
  Restore module (#437, own switch `laserRestore`: filling holes back to the world seed's ground, with its store, Keep
  fill, Take out, area restore #438, superflat #472, biome surface #477 and #481, Rift Vault supply #476 and the
  preview #478).

## Parts

Each part is one branch merge with its own unit tests and GameTests. Later parts build on earlier ones; none needs a
change to the DE or BC forks.

1. **Core drill.** Four items `<tier>_laser_drill`, one class `laserdrill/LaserDrillItem`. A DE module host (grid
   Drake 2x2, Wyvern 3x3, Draconic 4x4, Chaotic 5x5) that takes DE's energy and mining-tool modules. Built-in OP,
   receive only, so Rift charging fills it and never drains it. Hold use: the area in front of the hit face (size from
   DE's AOE module, capped by the tier), per-block break timers by hardness and DE speed modules, crack stages on every
   block at once, OP per block, the normal block-break event (claims, spawn protection, other mods can cancel it), the
   immune tag, tile entities skipped (config `mineTileEntities`), never the block under the player's feet. Drops through
   DE's own collection (junk filter, Ender Collection, then at the player's feet). A plain beam on every client from
   the holding hand to the hit point, in the tier colour. Config `[laserDrill]`, the feature switch, fusion recipes,
   lang (names, tooltip, bar lines). `LaserDrillMathTest` and `LaserDrillGameTests`.
   Also a first-pass 16x icon in the Look A style, the item model files, the JEI page, the guide page and the tab line
   (see "Tab placement").
2. **Modes and the wheel.** Modes Area (width 1x1 to 9x9 by tier, depth 1 to 3), Ore only (`c:ores`), Vein (16 / 32 /
   64 / 128 blocks by tier), Tunnel (length 8 to 64, digs forward while held). The settings wheel on V (DA key
   category): 8 slices Mode / Size / Depth / Range / Filter / Magnet / Chest / Floor, scroll on a slice to change it,
   the Mode pop-up, volume. "Keep floor" becomes a setting (default on). The mining action bar (area, range,
   destination, OP and blocks left), the low-energy warning at 10% and the fizzle at 0.
3. **DA modules and extras.** A new `LASER_DRILL_CATEGORY` and `item_<tier>_laser_*` modules for what DE lacks: Range
   (+4 blocks each), Silk Touch / Fortune I-III (one or the other), Magnet (into the inventory, overflow on the floor),
   Efficiency (-15% OP each, up to -45%), Light Placer, Freeze, Smelt (Draconic and up, not with Silk Touch), Fill
   holes, Ore ping, XP (to the player or a Rift Tank as `c:experience`). Drop routing: the Rift Link module (sneak +
   use on a container; range by tier, cross-dimension fee at Chaotic, team and claim checks, full chest falls back to
   the inventory, then the floor) and the Rift Tank link (lava and water pulled into a linked Rift Tank instead of
   freezing). Config `hurtsMobs` (off). Module recipes in DE's style.
4. **Filters and JEI drag-to-filter.** The Filter module (9 slots at Drake to 27 at Chaotic; item or tag per slot;
   Keep / Void / Chest per slot; one "everything else" rule; preset button for cobblestone, deepslate, dirt, gravel,
   netherrack, tuff). The filter screen (shared side column, `ScreenKit`), the JEI ghost-ingredient handler (drag an
   item from JEI onto a slot, as `DAJeiVault` does for the Vault).
5. **Look and polish.** Look A "Rift emitter" art (steel shaft and bands, tier energy strip, a floating tier crystal in
   two crossed rings; Chaotic black steel with red cracks), the item renderer (crystal turns and bobs, rings spin faster
   while drilling), HD art. The thick player-anchored beam that wobbles with
   movement, particles at the hit point, Chaotic red arcs, the area outline in the tier colour, the hum loop. The guide
   page and JEI page brought up to date, quests, showcase stand, FEATURES row update, the wiki page source.

**Later (needs a separate OK, not planned here):** the AE2 link (drops straight into ME storage, paired like AE2's
wireless terminals). It needs the AE2 dependency (#322).

## What DE's modules cover and what DA adds

The drill's grid takes DE's `ENERGY` and `MINING_TOOL` categories, so DE's own modules fit and work through DE's
module API (no DE change):

| Spec item | Covered by | Part |
|---|---|---|
| Energy (more OP) | DE Energy modules (`energy_storage`) | 1 |
| Speed (mining speed) | DE Speed modules (`speed`, summed, up to 8) | 1 |
| Size (3x3 to 9x9) | DE AOE module (`aoe`), capped by the tier's max size; the grid's "Mining AOE" slider picks a smaller one | 1 |
| Void Junk | DE Junk Filter (`junk_filter`, DE's own filter screen) until the DA Filter module lands | 1 (DE), 4 (DA) |
| Auto-collect | DE Ender Collection (`ender_collection`, into the ender chest) | 1 |
| Range | DA Range module | 3 |
| Silk Touch / Fortune | DA modules (enchantment level given through `GetEnchantmentLevelEvent`, as the Scythe's Looting) | 3 |
| Magnet | DA module (DE's `vacuum` type has no behaviour) | 3 |
| Efficiency | DA module | 3 |
| Light Placer, Freeze, Smelt, Fill holes, Ore ping, XP | DA modules | 3 |
| Rift Link, Rift Tank link | DA modules | 3 |
| Filter (Keep / Void / Chest) | DA module and screen | 4 |

DE's Damage module does not fit (no `MELEE_WEAPON` category); the drill is not a weapon.

## Part 1: what was built

- **Items:** `drake_laser_drill`, `wyvern_laser_drill`, `draconic_laser_drill`, `chaotic_laser_drill`, registered in
  `laserdrill/LaserDrills` (always). Stack size 1, fire resistant, tier rarity. Shown name "Drake Laser Drill" and so on.
- **Module host:** `LaserDrillItem` is a DE modular energy item (`IModularEnergyItem`) but not a DE mining tool, so a
  left-click is a plain hand hit and never DE's instant AOE break. The host is `ModuleHostImpl` at the tier's tech level
  (Drake = `DRACONIUM`, so Draconium modules only), with categories `ENERGY` and `MINING_TOOL`, and the grid property
  `mining_aoe` (DE's own name and lang) from 0 to the smaller of the AOE module and the tier's max. Host, OP and FE
  capabilities registered the way the Scythe and Drake gear do.
- **Energy:** `ModularOPStorage` with the tier's built-in OP plus DE Energy modules, receive only (`setIOMode`), so
  Rift Chargers and any charger fill it, the Rift charging page never counts it as a battery, nothing drains it.
- **Mining** (`LaserDrillItem.drillTick`, server, every tick the use key is held): a ray from the eye up to the
  tier's range (collision shapes, fluids ignored). The area is a square of the size setting in the plane of the hit
  face, centred on the hit block (`LaserDrillMath.area`). Each block gets its own timer: ticks =
  `ticksPerHardness` x hardness / (tier speed x (1 + DE speed modules)), at least 2 (`LaserDrillMath.breakTicks`).
  All blocks crack at once (vanilla crack stages, one breaker id per block); a block that leaves the area loses its
  progress. When a timer is done the block costs the tier's OP and breaks: the block-break event first (claims, FTB
  Chunks, spawn protection and other mods can cancel it), then a normal player break with the drill as the tool (break
  sound and particles, vanilla XP orbs). Skipped: air and fluids, unbreakable blocks (hardness below 0), the tag
  `draconicascension:laser_drill_immune` (empty; packs add to it), blocks with a block entity unless
  `mineTileEntities`, and the block under the player's feet. Out of OP: the beam stops, a fizzle and a bar line.
  Creative players mine for free (still timed).
- **Drops:** collected per tick and handed to DE's `ModuleHelper.handleItemCollection`: the Junk Filter voids, Ender
  Collection fills the ender chest, the rest drops at the player's feet, ready to pick up.
- **Beam (client):** every player in sight who is using a drill gets a Rift beam (`RiftBeamFX.free`, hung on the
  Chaos Lance's `BeamAnchor`) from a little in front of the holding hand to where that player's look hits, in the tier
  colour, with a slight width wobble. Built from what vanilla already syncs (who is using which item, where they
  look), so no packet. Cracks are vanilla's, so every client sees them.
- **Config:** `[laserDrill]` in the server file (`LaserDrillConfig`): `ticksPerHardness`, `mineTileEntities`, and per
  tier `maxSize`, `range`, `speed`, `energyPerBlock`, `capacity`, `receive`.
- **Data:** fusion recipes in `recipe/laser_drill/` (switch `laserDrill`), the immune tag (empty), lang (names,
  tooltip, bar lines, config), JEI page `laser_drill`, guide page `equipment/laser_drill.md` (with the "not craftable
  yet" note), FEATURES row, sounds and messages lists. Art: `tools/make_laser_drill.py` (16x, Look A first pass: steel
  shaft, tier energy strip, steel bands, a tier crystal in two crossed rings; Chaotic black steel with red cracks; no
  Pillow).
- **Tests:** `LaserDrillMathTest` (numbers per tier, area shapes per face, break ticks, size cap, costs) and
  `LaserDrillGameTests` (a 3x3 of stone breaks all at once on stone's tick for nine blocks of OP, the cobblestone lands
  at the player's feet; a cancelled break event keeps the block and costs nothing; looking down, the block under the
  feet stays; nothing breaks at 0 OP; obsidian takes its full time; the store takes a charge and gives none out).

## Part 2: what was built

- **Settings on the item:** a DA data component `laser_drill_settings` (mode, depth, tunnel length, range, keep floor,
  volume), saved by name with defaults for missing fields, so an older drill loads with the defaults and later parts can
  add fields. The size stays Draconic's "Mining AOE" grid setting (`mining_aoe`), so the grid and the wheel show the
  same value. Fusion to the next tier keeps the settings (on top of Draconic's own transfer).
- **Modes** (`LaserDrillItem.Aim`, maths in `LaserDrillMath`):
  - **Area:** the size square in the plane of the hit face, 1 to 3 layers deep (`LaserDrillMath.area`).
  - **Ore only:** the same square and depth, only blocks in `c:ores`; the rest stays.
  - **Vein:** aiming at an ore (`c:ores`) locks a vein: the blocks of that same block joined by a face, an edge or a
    corner, within range, nearest first, up to the tier's limit (`LaserDrillMath.vein`; config `veinLimit` per tier,
    16 / 32 / 64 / 128). All of them crack at once, each on its own timer. The vein stays while the beam is on one of its
    blocks or next to one (a broken block lets the beam through to the stone behind); aiming elsewhere forgets it.
    Aimed at anything else, Vein does nothing and the bar says "aim at an ore".
  - **Tunnel:** the hit face locks a tunnel of the size square and the set length (8 to 64) going straight in
    (`LaserDrillMath.tunnelLayer` / `tunnelIndex`). Each tick the first layer that still has blocks is worked, so it digs
    forward a layer at a time while use is held and the beam stays inside the tunnel; a layer out of range waits until
    you walk closer. Aiming outside the tunnel starts a new one.
- **Keep floor** is the Floor setting (on by default); off, the block underfoot can break too.
- **Range** setting: steps of 4 blocks up to the tier's range; the full range is kept as 0, so part 3's Range module
  adds to it. The client beam uses it too.
- **Volume:** 0 to 100% in steps of 10. At 100 the break effect is vanilla's; below it the same particles and the
  block's break sound turned down (none at 0). The fizzle and the low-energy note follow it; part 5's hum will too.
- **The wheel** (`laserdrill/client/LaserDrillWheel`, on DA's shared `RadialWheel`): hold V (`key.draconicascension.
  laser_drill_wheel`, DA key group, rebindable) with a drill in either hand. No window, the game not paused, letting go
  closes it. Outer ring clockwise from the top: Mode / Size / Depth / Range / Filter / Magnet / Chest / Floor. A click
  or the mouse wheel up is one step on, a right-click or the mouse wheel down one step back. The inner ring is the Mode
  pop-up (the four modes, the current one glows). The middle shows the drill and the volume; scroll there for the
  volume, a click closes. In Tunnel mode the Depth slice is the tunnel length; in Vein mode Size and Depth are greyed
  (the vein sets its own size). Filter, Magnet and Chest are greyed with "comes with its module in a later update".
  Size without an AOE module is greyed ("put an AOE module in"). A tooltip on every slice and a status line under the
  wheel (what the mouse is on, or what just changed).
- **Packet:** `LaserDrillNet.Set(hand, key, value)`, client to server. The server checks the hand holds a drill, clamps
  the value and saves it; a later-part setting is refused. A change clears the blocks in progress and any locked vein
  or tunnel.
- **Mining action bar:** twice a second while drilling: the mode and size ("Area 3x3, 1 deep", "Vein, up to 16 blocks",
  "Tunnel 3x3, 16 long"), the range, where drops go (at your feet, or your ender chest with Ender Collection), the
  energy stored (or "free in creative") and the blocks left (in progress for Area and Ore only, the vein's, or the
  tunnel's from its front layer on). It waits 2 s after a refusal or the low-energy warning.
- **Low-energy warning:** when a break takes the drill below 10%, a gold action bar line and a low note only the player
  hears; once per drop below the line (charged above it, the next drop warns again). At 0 the part 1 fizzle stays.
- **Tooltip:** the mode and the wheel key ("Mode: Area. Hold V for the settings wheel.").
- **Tests:** `LaserDrillMathTest` (vein limits per tier, nearest first, corner joins; tunnel layers and inside / beside /
  past the end; Ore only keeps; settings clamp and steps; range steps; the 10% line) and `LaserDrillModeGameTests`
  (Area two deep; Ore only leaves the stone; Vein stops at the Drake limit and ignores stone; Tunnel goes a layer at a
  time and leaves the block beside it; Floor off; the settings the server keeps; the low-energy warning).

## Part 3a: what was built

Part 3 is split in two (the brief allows it): 3a is the modules that change what the drill mines and where the drops
go; 3b (next) is the world modules and the tank.

- **Module API:** `laserdrill/LaserModules` registers DA's modules through Draconic's module registry
  (`DEModules.MODULE_KEY`, `DraconicAPI.addModuleProvider`), the Scythe's pattern. A new `LaserModules.CATEGORY` that
  only the drill's host lists, so they fit nothing else; the drill's grid still takes Draconic's own modules. Module ids
  `<tier>_laser_<name>`, items `item_<tier>_laser_<name>`, all 1x1.
  - **Range** (Wyvern, Draconic, Chaotic): +4 / +8 / +12 blocks; several add up, capped at 64. The wheel's Range slice
    and the client beam use it.
  - **Efficiency** (Wyvern, Draconic, Chaotic): -15% / -30% / -45% OP a block; several add up, at most -45%.
  - **Fortune** (Wyvern I, Draconic II, Chaotic III) and **Silk Touch** (one tier): given to the loot through
    `GetEnchantmentLevelEvent` while the drill breaks a block (the tool the loot sees, so it works from the off hand
    too). They refuse to share a grid (Draconic's `areModulesCompatible`).
  - **Magnet** (one tier): drops into the inventory, the rest at the feet. The wheel's Magnet slice turns it off.
  - **Smelt** (Draconic tech level, so Draconic and Chaotic drills): each drop with a furnace recipe comes out smelted,
    with the furnace's XP. Refuses Silk Touch.
  - **XP** (one tier): the blocks' XP (taken in `BlockDropsEvent`, so no orbs) and the smelting XP go to the player.
  - **Rift Link** (one tier): `laserdrill/LaserDrillLink`. Sneak + use on anything with an item handler links it (a
    data component `laser_drill_link` on the drill, kept through fusion); the same container again unlinks. Reach by
    tier (config `linkRange`): 64 / 256 / the whole dimension / any dimension, for `crossDimensionFee` OP an item
    (50). A Rift Vault is linked by its channel and reached from anywhere by a Wyvern drill or better, for free. Checks
    at link time and at every delivery: spawn protection, an owned DA block's team rule, an FTB Chunks claim (own or
    allied team only), a Vault channel's scope. Full, too far, another dimension, not loaded, not allowed or gone: the
    rest goes to the inventory, then the floor, with a gold note on the action bar.
- **Drop order** (`laserdrill/LaserDrillDrops`): Smelt, Draconic's Junk Filter, the Rift Link container, Draconic's Ender
  Collection, the inventory (Magnet, or what the link did not take), the feet. The mining bar names where drops go.
- **Usable blocks:** the beam waits on a block with a block entity or a screen (chest, machine, crafting table) unless
  the player sneaks; a gold note says so.
- **`hurtsMobs`** (config, off): every 10 ticks the first living thing on the beam takes 2 damage as a player hit (a
  player only where PvP allows).
- **Wheel:** Magnet and Chest slices work with their modules ("-" without, Chest "not linked" until linked; the
  tooltip shows the link). Filter stays greyed for part 4.
- **Art:** `tools/make_laser_modules.py` draws a 16x glyph per kind over DA's own module chip (`module/base_<tier>`).
- **Data:** recipes in `recipe/laser_drill/modules/` in Draconic's module style (switch `laserDrill`), lang, JEI pages
  per module family, tab families, guide page section, config `hurtsMobs`, `crossDimensionFee`, `linkRange`.
- **Tests:** `LaserDrillMathTest` (Magnet / Chest settings and old saves, range with modules, efficiency, link reach and
  fee, smelting XP) and `LaserModuleGameTests` (Range reaches a far wall and lets the wheel go further, Efficiency
  cost, Silk Touch drop, Fortune III and the clashes, Smelt ingot, XP to the player with no orbs, Magnet on and off,
  Rift Link in / off / unlink, full and out-of-reach fallback, usable blocks and sneaking, `hurtsMobs`).

## Part 3b: what was built

The rest of part 3: the world modules, the Rift Tank link and XP into a Rift Tank. Five more DA modules, all one tier at
Draconium (they fit every drill), ids `drake_laser_<name>`, items `item_drake_laser_<name>`:

- **Light Placer** (`laser_light`): after each tick's breaks, one torch from the inventory on a just-dug spot (lowest
  first, so it lands on the floor; else on a wall) where the light is below 8 (block or sky light, whichever is higher;
  the spot's lit neighbours count one less, as the light engine lags a moment), at least 6 blocks from the drill's last
  16 torches, so a tunnel gets one about every 7 blocks. The beam leaves torches alone while the module is in. No
  torches: a gold note. Wheel slice **Light** on / off.
- **Freeze** (`laser_freeze`): lava and water in the area, or right next to a block that just broke, turn solid: lava
  to stone, water to packed ice. Frozen blocks in the area are mined like any other; the ones beside it seal the walls.
- **Fill Holes** (`laser_fill`): Tunnel mode only. As each layer is dug, air and fluid in the ring around it (left and
  right walls, roof, floor; not the corners) is filled with the wheel's block from the inventory, never where the
  player stands. Wheel slice **Fill**: off, cobblestone (default), cobbled deepslate, stone, deepslate, netherrack, dirt,
  glass. No blocks: a gold note.
- **Ore Ping**, shown as "Ore Locate" (the style guide's word for showing things through walls; ids say ping)
  (`laser_ping`, `laserdrill/LaserDrillPing`): sneak and use while the drill aims at nothing within its
  range; every `c:ores` block within 8 / 16 / 24 / 32 blocks (config `orePingRange`) in loaded chunks, the nearest 256,
  is outlined through walls in the ore's map colour for 5 seconds (`client/OrePingMarks`, LocateMarks' line drawing,
  packet `LaserDrillNet.Ping`). 10,000 OP a ping (config `orePingCost`), again after 2 seconds.
- **Tank Link** (`laser_tank_link`, `laserdrill/LaserDrillTank`): sneak and use on a Rift Tank links its channel (data
  component `laser_drill_tank`, kept through fusion); on a tank of the same channel again unlinks. It goes before the
  Rift Link (a Rift Tank holds items too). Built on the Rift Tank's own channel code, as the Bucket Card: the channel by
  key, `TankTile.mayUse`, `TankTile.channelHandler`, and the Remote Range card (a tank on the channel holding one lets
  it work from anywhere); without the card the reach is the Rift Link's by tier. Lava and water sources the beam meets
  (the same blocks Freeze looks at) are pulled in a bucket each, only when the channel takes all of it; the rest
  freezes with Freeze. Wheel slice **Tank**: off / fluids (default) / fluids and XP; "not linked" until linked.
- **XP into a Rift Tank**: with the XP module and Tank on "fluids and XP", the blocks' and Smelt's XP goes into the
  channel's XP store (points, up to its cap); what doesn't fit goes to the player. No liquid-XP mod is needed (the
  tank keeps XP as points; its XP panel hands it out).
- **Wheel:** 11 slices now: the 8 of part 2, then Light, Fill and Tank (keys 9 to 11; the volume stays the middle,
  key 8). Each is greyed with "put a ... module in" without its module.
- **Placing:** torches, fill blocks and frozen blocks go down as the player places them: spawn protection, then the
  place event (claims and other mods can cancel; the block goes back). Creative needs no items. None of it takes energy.
- **Data:** recipes in `recipe/laser_drill/modules/` (switch `laserDrill`), art from `tools/make_laser_modules.py`
  (torch, snowflake, patched wall, rings, a drop in a rift ring), lang, JEI pages, tab families, guide page sections,
  config `orePingCost` and `orePingRange`.
- **Tests:** `LaserDrillMathTest` (the new settings and old saves, the wheel's slice keys, Fill and Tank steps, light
  and spacing, the Fill ring, XP into a tank, the ping's reach and nearest-first cut) and `LaserWorldGameTests` (Light
  Placer spot, spacing, light, no torches, creative and the beam leaving torches; Freeze lava and water; Fill Holes
  around a 3-block tunnel with a water gap; Tank Link lava and water in, XP on fluids and on fluids-and-XP, Tank off
  freezes, unlink; Ore Ping finds the ore, only at the air while sneaking, its energy, the wait, no energy).

## Part 4: what was built

- **Filter module** (`laser_filter`, `item_drake_laser_filter`): one tier at Draconium, so it fits every drill. The
  drill's tier sets the boxes: 9 Drake, 15 Wyvern, 21 Draconic, 27 Chaotic (`LaserFilter.slots`).
- **Rules** (`laserdrill/LaserFilter`, plain Java, and `LaserFilters`): each box holds one item, or one of that item's
  tags, and an action: **Keep** (never into the linked container; on to Ender Collection, the inventory or the feet),
  **Void** (gone) or **Chest** (the usual way: into the linked container when there is one). One **Everything else**
  rule covers drops no box names (Chest at first, so a new filter changes nothing). The lowest box that names a drop
  decides. **Preset** adds Void boxes for cobblestone, cobbled deepslate, dirt, gravel, netherrack and tuff in the first
  empty boxes, skipping items already listed. Saved on the drill as the component `laser_drill_filter` (on / off,
  everything else, the boxes by number), kept when the module comes out and through fusion. A drill saved before part 4
  has no component and reads as the empty filter, so nothing in an old save changes.
- **Drop order** (`LaserDrillDrops`): Filter (the drops as mined), Smelt, Draconic's Junk Filter, the linked container
  (all but Keep drops), Ender Collection, the inventory (Magnet, or what the container did not take), the feet.
- **Wheel:** the Filter slice works with the module: click or scroll turns the filter on or off; Shift + click opens the
  filter screen (packet `LaserDrillNet.OpenFilter`; the server checks the drill and the module). Its tooltip shows the
  boxes in use. Without the module it is greyed, "put a Laser Filter module in".
- **Filter screen** (`laserdrill/client/LaserFilterScreen`, menu `LaserFilterMenu`): the flat look (style guide 1b),
  220 x 236, `ScreenKit` / `DaContainerScreen`, title only, side column Settings (theme) and Info (text, a stats card,
  the Guide button to the drill's page). 27 ghost boxes in three rows of 9; the ones the tier lacks are greyed with a
  lock. Click a box with an item to put it there (nothing is used up), click empty-handed to pick it, Shift + click for
  its next action, right-click to empty it. Each filled box shows its item, a `#` for a tag, and its action letter (K,
  V, C) in the action's colour. Under the boxes: the picked box's Keep / Void / Chest pill and its Item / Tag button
  (click: next tag of the item, `c:` tags first, then back to the item; right-click: back), the Everything else pill,
  the Filter switch, Preset and Clear; then the soft status box (state with its icon, or the last click) and the player
  inventory. The drill can't be moved while the screen is open. Every edit is one menu packet
  (`LaserFilterMenu.PKT_EDIT` to `LaserFilters.edit`); the drill item syncs back.
- **JEI:** `compat/DAJeiLaserFilter`, a ghost-ingredient handler (JEI's supported API): drag an item from JEI's list onto
  a box (the tier's boxes, `LaserFilter.boxes`, the same the screen draws); JEI's shift-click puts it in the first empty
  box. EMI runs JEI plugins, so EMI with JEI installed works too.
- **Data:** recipe `laser_drill/modules/item_drake_laser_filter` (switch `laserDrill`), art from
  `tools/make_laser_modules.py` (a funnel with a green drop out and a red cross), lang, JEI page, tab family, guide
  page section, `GuidePages` entry `laser_filter`.
- **Tests:** `LaserFilterTest` (boxes per tier, first box wins, everything else, off, boxes past the tier, set keeps the
  action, one rule a box, preset, first free box, tag steps, action steps, the screen's boxes and JEI's targets) and
  `LaserFilterGameTests` (Void by item, by tag and as everything else; Keep skips a linked chest; Chest with everything
  else on Keep; off on the wheel and without the module; before Smelt; the screen's edits, boxes per tier, tag steps).

## Part 5a: what was built

Part 5 is split in two (the brief allows it): 5a is everything in the game (the look, sound, quests, showcase); 5b
(next) is the HD art at 32x and 64x for the drill and its modules and the wiki page source.

- **Head renderer** (`laserdrill/client/LaserDrillItemRenderer`, a special item model `draconicascension:laser_drill`):
  in a hand (and on a head) the item is the flat shaft (`<tier>_laser_drill_shaft`, the icon without its head, with a
  prong) plus a 3D head: the Rift Crystal's own crystal model and aurora shader in the tier's Rift colour, floating at
  the end of the shaft, held in two crossed steel rings (the Rift Crystal's ring band, `RiftModel.ring`; the Chaotic
  drill's are black steel). The crystal turns slowly and bobs along the shaft; the rings turn about the shaft the
  opposite ways and spin up fast while the holder drills, then slow down (`LaserDrillLook.spinUp`, half a second either
  way). In a GUI slot, on the ground and in an item frame the item keeps its flat icon (display-context select, as the
  Scythe). Cost: one crystal and two rings per held drill, as a held Rift Crystal.
- **Beam** (`client/DrillBeams`): thicker (half-width 0.1, part 1 drew 0.06) and anchored to the player: `RiftBeamFX`
  got a `Follow` hook, so the drill's beam is re-aimed every frame at the frame's partial tick (start in front of the
  hand, end where the look hits) and stays on the hand while walking and turning. Its start lags a little behind a
  quick turn and it swells up to 35% while moving, then settles (`LaserDrillLook.lag`, `motion`, `beamWidth`).
- **Fix from 3a:** the client no longer draws the beam (nor its sparks, arcs or hum) while the drill waits on a chest
  or machine: it asks the same `LaserDrillItem.usable` as the server, with the holder's sneak.
- **Hit point:** every client draws tier dust every tick, an electric spark every other tick and a crumb of the block
  every third tick at the hit face; the server's dust packet every 4 ticks is gone.
- **Chaotic arcs** (`client/DrillMarks`): while a Chaotic drill fires, 3 small jagged red arcs (one white-hot) jump out
  of the hit face, a new shape every 2 ticks (`LaserDrillLook.arcs`, fixed per seed).
- **Outline** (`client/DrillMarks`, local player only): while a drill is held and aimed at a block in range, the blocks
  it would work are outlined in the tier colour, soft while held and bright while drilling: Area and Ore only as one
  box (size and depth), Tunnel as one box over the whole length from the hit face, Vein as a box per block of the vein
  under the cross-hair (the server's search and limit; searched again only when the aim moves to another block).
  Worked out from `LaserDrillMath` on the client, so no packet. Nothing on chests and machines, air or fluids.
- **Hum** (`client/DrillHum`): a loop of the new sound event `item.laser_drill.hum` (sounds.json points it at vanilla's
  beacon hum; no DA sound file) that follows the player while the beam fires, pitch 0.7 (Drake) up to 1.06
  (Chaotic), 0.4 times the wheel's volume (silent at 0); everyone near hears it. Subtitle "Laser Drill hums".
- **Quests:** one per tier under the Chaos Lances (invisible while `laserDrill` is off): the Drake one after the Drake
  Rift Crystal and the Drake Pickaxe, each next after the one before and its tier's Rift Crystal, linking the guide.
- **Showcase stand:** `da:laser_drill_showcase` (armour stands holding the four drills up, the drills and all 20 laser
  modules in item frames, the drills on the floor) and `capture_wiki.py --only laser` (camera spots untested).
- **Docs:** the guide page's "What you see and hear", the sound list, FEATURES.
- **Art:** `tools/make_laser_drill.py` also draws the four shafts, the `_held` models and the new item definitions.
- **Tests:** `LaserDrillLookTest` (spin-up, angles, bob, the head inside the item, lag and width, arcs, the outline
  box, the hum, the item definitions, the shafts, the hum's sound entry) and `QuestFilesTest.laserDrillQuests`.

## Part 5b: what was built

- **HD art** (32x in `src/hdpack`, 64x in `src/hdpack64`, the optional HD resource packs), drawn natively at each size
  with `tools/hdkit.py` (anti-aliased shapes; never an upscale), run by `tools/make_hd_pack.py`:
  - `tools/make_laser_drill.py --scale N`: the four icons (steel shaft with lit and dark edges and brushed grain, the
    tier energy strip with a bright centre line, two steel bands, the crystal as a long cut diamond in a glow, one ring
    facing you and one edge-on along the shaft; Chaotic black steel with red cracks) and the four held shafts.
  - `tools/make_laser_modules.py --scale N`: the 20 laser module glyphs redrawn as shapes with the same dark outline,
    and DA's module chips (`module/base_<tier>`, also under the Looting and Soulbound modules) with a finer bevel,
    an inset panel and gold pins.
  The first DA item textures in the HD packs; every other item stays 16x.
- **Wiki page source** `docs/wiki/laser-drill.md`; the HD pack's wiki page names the new item textures.
- **Tests:** `LaserDrillLookTest.hdPacksHaveTheDrillAndItsModules`; `HdPackTest` checks sizes and sources as for blocks.

## Tab placement

#379 split DA's creative tab into Blocks, Deco and Items while part 1 was being built. Part 1 was merged onto it and
adds `laser_drill` to the gear family in `TabOrder` (group and the Items tab), after the Chaos Lance. The drills are
also in the vanilla Tools tab.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Item name and id | "Drake Laser Drill", id `drake_laser_drill` (tier word first, as everywhere) | "Drake Crystal Laser Drill" |
| Modular base | a DE modular energy item with mining-tool modules, not a DE mining tool (no left-click AOE) | extend DE's modular pickaxe |
| Size without an AOE module | 1x1; DE's AOE module sets the size, capped by the tier (3x3 / 5x5 / 7x7 / 9x9) | always the tier's max |
| Area placement | centred on the hit block, in the plane of the hit face | DE's hammer offset (bottom row at the feet on walls) |
| Mining time | 6 ticks x hardness / (tier speed x (1 + speed modules)), at least 2 ticks (stone 9 ticks at Drake, obsidian 15 s at Drake, 3.75 s at Chaotic) | vanilla's break-speed formula; a flat time per block |
| Energy | the spec's numbers (600 / 900 / 1,400 / 2,000 OP a block; 1M / 4M / 16M / 64M built in); fill rate capacity / 100 a tick; charged only when a block breaks | a cost per tick of firing |
| Ranges | the spec's 12 / 16 / 24 / 32 blocks | longer |
| Drops in part 1 | DE's collection: Junk Filter, Ender Collection, then at the player's feet | at each block |
| XP in part 1 | vanilla orbs at the block | to the player (comes with part 3) |
| `minecraft:dragon_immune` | not skipped: it holds obsidian, which the spec wants mined slowly; the blocks in it that matter (bedrock, portal frames) are unbreakable anyway | skip the whole tag (no obsidian) |
| Keep floor in part 1 | always on (the switch comes with the wheel in part 2) | off until part 2 |
| Rift crystal core (recipe) | the tier's own Rift Crystal | a new crystal core item |
| Recipes | Drake: fusion of the Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and 2 Draconium ingots (2M OP). Wyvern / Draconic / Chaotic: fusion from the previous drill with that tier's Rift Crystal, core and energy core, plus an End Crystal / a Nether Star / a Large Chaos Fragment (8M / 32M / 128M OP) | other ingredients |
| Fusion | keeps modules, OP and enchantments (DE's data transfer), also from the Drake Pickaxe | a fresh drill |
| Beam start | a little in front of the holding hand, as the Chaos Lance | from the eye |
| Hurts mobs | not in part 1; `hurtsMobs` (off) comes with part 3 | in part 1 |
| Light Placer light (part 3) | torches from the inventory | a DA Crystal Light (costly to make) |
| Fill holes block (part 3) | cobblestone from the inventory; another block picked in the wheel | any block in the off hand |
| Filter sizes (part 4) | 9 / 15 / 21 / 27 slots (Drake to Chaotic) | 9 / 18 / 27 / 27 |
| JEI / EMI drag (part 4) | JEI's ghost-ingredient handler (EMI runs JEI plugins when both are installed) | a native EMI plugin (needs the EMI API jar, not in the build) |
| Module tiers (part 3) | Range, Efficiency and Fortune in three tiers (Wyvern, Draconic, Chaotic), the rest one tier | one tier each |
| Tab | Items tab, gear group, after the Chaos Lance | its own group |
| Switch | `laserDrill`, off by default | on |
| Where the wheel's settings live (part 2) | a DA data component on the drill; the size stays Draconic's "Mining AOE" grid setting | all as Draconic grid properties (Draconic has no list property in this version, so modes would show as bare numbers in its grid) |
| Mode pop-up (part 2) | the wheel's inner ring holds the four modes, always shown | a separate pop-up when the Mode slice is clicked |
| Wheel key and feel (part 2) | hold V, let go to close; the game not paused; movement keys do not pass through | press to open, press again to close; walk while it is open as the Portal Tablet wheel does |
| Changing a slice (part 2) | click or mouse wheel up: next; right-click or mouse wheel down: back; sent at once | an Apply button |
| Volume place (part 2) | the wheel's middle (scroll there) | a ninth slice |
| Vein start and shape (part 2) | only on a `c:ores` block; the same block joined by faces, edges or corners, within range, nearest first | any block (a tree feller too); faces only |
| Vein timing (part 2) | the whole vein cracks at once, each block on its own timer | one block after another |
| Tunnel length slice (part 2) | the Depth slice turns into Length in Tunnel mode (8 to 64 in steps of 8, default 16, not capped by tier) | its own slice; a cap by tier |
| Tunnel shape (part 2) | locked at the first hit face, the size square, one layer at a time | the area follows where you look |
| Range setting (part 2) | steps of 4 up to the tier's range; the full range kept as "full" so part 3's Range module adds | any number of blocks |
| Volume effect (part 2) | 0 to 100% in steps of 10; breaks, fizzle and the low note (part 5's hum later); at 100 vanilla's break effect | the hum only |
| Filter / Magnet / Chest slices before their modules (part 2) | shown greyed, "comes with its module in a later update" | hidden until parts 3 and 4 |
| Size slice without an AOE module (part 2) | greyed, "put an AOE module in" | a free 3x3 |
| Mining bar (part 2) | twice a second while drilling, held back 2 s after a refusal or warning | only when something changes |
| Low-energy warning (part 2) | once each drop below 10%: a gold bar line and a low note only the player hears | repeat every few seconds while low |
| Vein limit (part 2) | config `veinLimit` per tier (16 / 32 / 64 / 128) | fixed numbers |
| Settings through fusion (part 2) | kept when the drill is fused to the next tier | reset to the defaults |
| Silk Touch and Fortune (part 3) | one or the other: the grid refuses the second (Draconic's install check) | both fit, a wheel switch picks |
| Module tech levels (part 3) | Range, Efficiency, Fortune at Wyvern / Draconic / Chaotic (so not in a Drake drill); Silk Touch, Magnet, XP, Rift Link at Draconium (every drill); Smelt at Draconic | every one-tier module at Wyvern |
| Range module steps (part 3) | +4 per tier step (Wyvern +4, Draconic +8, Chaotic +12), several add up, cap 64 | +4 each whatever the tier |
| Efficiency steps (part 3) | -15% per tier step, several add up, at most -45% | one per drill |
| Drop order (part 3) | Smelt, Junk Filter, linked container, Ender Collection, inventory, feet | Ender Collection before the container |
| Linked container full or out of reach (part 3) | the rest goes to the inventory even without a Magnet, then the feet | the feet |
| Rift Link unlink (part 3) | sneak + use the linked container again | a wheel button |
| Cross-dimension fee (part 3) | 50 OP an item (config), paid for what goes in; none to a Rift Vault | a percent of the block cost |
| Rift Vault link (part 3) | by channel, from anywhere and any dimension with a Wyvern drill or better, free; a Drake drill uses its 64 blocks | only loaded vaults |
| Who may use the linked container (part 3) | spawn protection, the owned-block team rule, FTB Chunks claim of your or an allied team, the Vault scope; checked at link and every delivery | link time only |
| Unloaded linked chest (part 3) | counts as out of reach (inventory), never force-loads | loads the chunk |
| Usable block (part 3) | a block entity or a block with a screen; the beam waits, a note says "sneak to fire" | only blocks with a screen |
| `hurtsMobs` (part 3) | 2 damage every 10 ticks to the first mob on the beam, as a player hit; no energy | damage scaled by tier |
| XP module (part 3) | block XP and Smelt XP straight to the player; without it, vanilla orbs at the block (Smelt XP as orbs at the player) | always to the player |
| Smelt with Fortune (part 3) | allowed: Fortune's extra raw ore smelts too | Smelt refuses Fortune |
| Module art (part 3) | a glyph per kind on DA's own tier chip, same glyph every tier | a different glyph per tier |
| Part 3b module tiers | all five one tier at Draconium (every drill) | Ore Ping reach as module tiers instead of drill tiers |
| Light Placer: when it is dark (part 3b) | raw light below 8 (block or sky), at least 6 blocks from its last torches, one torch a tick | every N blocks of tunnel whatever the light; a light-level setting on the wheel |
| Light Placer and the beam (part 3b) | the beam leaves torches alone while the module is in | the beam mines them like any block |
| Freeze blocks (part 3b) | lava to stone, water to packed ice (plain ice melts by torches) | water to ice; lava to obsidian (slow to mine); cobblestone for both |
| Freeze reach (part 3b) | fluids in the area and right next to a block that just broke | the area only; a whole shell around the area every tick |
| Freeze switch (part 3b) | none on the wheel: the module is on while fitted | a Freeze slice (a twelfth slice) |
| Fill Holes where (part 3b) | Tunnel mode only, the ring around each layer (walls, roof, floor, no corners) | every mode's area sides; corners too |
| Fill Holes blocks (part 3b) | the wheel steps off / cobblestone / cobbled deepslate / stone / deepslate / netherrack / dirt / glass | any block in the off hand |
| Ore Ping's shown name (part 3b) | "Laser Ore Locate Module", "Ore Locate" on the bar (STYLE-GUIDE: Ping becomes Locate); ids keep `laser_ping` | "Ore Ping" (the issue's word; the lang check refuses it) |
| Ore Ping trigger (part 3b) | sneak + use while no block is within the drill's range | a key; sneak + use anywhere |
| Ore Ping numbers (part 3b) | 8 / 16 / 24 / 32 blocks by drill tier, 10,000 OP, 5 s outlines, 2 s wait, nearest 256 ores, loaded chunks only | a percent of the drill's store; ores by tag picked on the wheel |
| Tank Link reach (part 3b) | the Rift Link's reach by drill tier, or anywhere with a Remote Range card on the channel (as the Bucket Card); no energy | the Bucket Card's 64 blocks for every tier; a fee across dimensions |
| Tank Link pulls (part 3b) | whole sources only, a bucket each, only when the channel takes all of it; flowing fluid is left (or frozen) | flowing fluid too, as part buckets |
| Tank and Rift Link on one Rift Tank (part 3b) | sneak + use on a Rift Tank links the tank when a Tank Link module is in | the Rift Link takes it (it holds items) |
| Tank slice (part 3b) | off / fluids (default) / fluids and XP | separate Tank and XP switches |
| XP into a Rift Tank (part 3b) | as points into the channel's XP store, up to its cap, the rest to the player; no liquid-XP mod needed | only when a mod adds liquid XP |
| Filter boxes (part 4) | by drill tier, 9 / 15 / 21 / 27, from one Filter module (Draconium, every drill) | a Filter module in four tiers that sets the boxes |
| Where the filter is kept (part 4) | a DA component on the drill: it stays when the module comes out, and through fusion | inside the module (lost when it comes out) |
| Filter and Draconic's Junk Filter (part 4) | the Laser Filter first, then Smelt, then the Junk Filter still voids what it lists; both may be fitted | the grid refuses the Junk Filter next to the Filter; the Junk Filter first |
| Filter and Smelt (part 4) | the Filter sees the drops as mined (before Smelt), so a cobblestone box and the preset still work with Smelt | after Smelt (boxes would name stone and ingots) |
| Keep (part 4) | never into the linked container; on to Ender Collection, the inventory (Magnet) or the feet | always into the inventory |
| Everything else at first (part 4) | Chest, the usual way, so a new filter changes nothing | Keep; Void |
| A new box's action (part 4) | Void (Keep when everything else voids) | always Keep |
| Item or tag (part 4) | an Item / Tag button steps through the box item's own tags (`c:` first) and back | a typed tag field (the shared filter's text box) |
| Opening the filter screen (part 4) | Shift + click on the wheel's Filter slice; click and scroll turn it on or off | a key of its own; sneak + use at the air (Ore Locate has it) |
| Filter on / off (part 4) | on the wheel and as a switch on the screen, kept with the filter | on the wheel only |
| Box clicks (part 4) | ghost boxes: click with an item puts it (nothing used up), empty-handed picks, Shift + click next action, right-click empties | real slots that take a copy |
| Boxes the tier lacks (part 4) | shown greyed with a lock and "fuse it to the next tier for more" | hidden |
| Preset items (part 4) | cobblestone, cobbled deepslate (what deepslate drops), dirt, gravel, netherrack, tuff, as Void in the first empty boxes; listed items skipped | deepslate itself; the preset replaces every box |
| JEI (part 4) | the ghost handler's drag, plus JEI's shift-click into the first empty box | drag only |
| Screen without the module (part 4) | doesn't open; the slice says "put a Laser Filter module in" | opens to edit before the module is in |
| Filter recipe (part 4) | iron, two comparators, a hopper and a module core | other ingredients |
| Box marks (part 4) | the action's letter (K / V / C) in its colour and a `#` for a tag, over the item | coloured corners only |
| Part 5 split (part 5) | 5a: everything in game (renderer, beam, outline, particles, arcs, hum, quests, showcase); 5b: HD art and the wiki page | one commit |
| Where the 3D head shows (part 5) | in a hand and on a head; a GUI slot, the ground and item frames keep the flat icon | 3D everywhere (small and busy in a slot) |
| Head parts (part 5) | the Rift Crystal's crystal model and aurora shader, two crossed steel rings through the shaft line turning opposite ways | a new crystal model; rings across the shaft |
| Ring speeds (part 5) | 0.05 rad a tick idle, +0.5 while drilling, half a second to spin up or down | a fixed fast spin while drilling |
| Beam width (part 5) | half-width 0.1, up to 35% wider while moving | 0.08 (the lance's); no swell |
| Beam sway (part 5) | the start lags 0.006 blocks per degree turned a tick (at most 0.14) and settles | a bent beam (needs a new beam mesh) |
| Hit particles (part 5) | client side for everyone: tier dust, electric sparks, block crumbs; the server's dust packet removed | keep the server's dust too |
| Chaotic arcs (part 5) | 3 jagged red lines out of the hit face, new every 2 ticks | arcs along the whole beam |
| Outline (part 5) | the local player only, whenever a drill is held and aims in range; soft held, bright drilling; Vein per block, others one box | only while drilling; every player's |
| Hum (part 5) | vanilla beacon hum as a DA sound event, pitch by tier, 0.4 x the wheel's volume, everyone near hears it | conduit hum; only the holder hears it |
| Quests (part 5) | one per drill tier under the Chaos Lances; none for the modules | a quest per module |
| HD module chips (part 5b) | the shared chips `module/base_<tier>` at HD too, so Looting and Soulbound modules get them | only the laser glyphs at HD over a 16x chip |
| HD icon design (part 5b) | the 16x layout redrawn as smooth shapes (one ring facing, one edge-on) | new detail only at HD |
| Showcase (part 5) | its own function (stands, frames, floor) and `--only laser` in the capture tool, like the Drake gear | rows in `da:all_showcase` |

## Left for the owner

- In game (part 1): how the beam looks and where it starts, the break times and energy against the pack, the area
  size and placement, the first-pass 16x icon.
- In game (part 2): the wheel's look (slice labels, icons, the inner ring, the middle), whether V clashes with another
  mod's key, Vein and Tunnel feel, the mining bar's length on a narrow screen, the volume steps.
- In game (part 3a): the module icons, the module recipes' cost, the Rift Link feel (linking, the notes, a Rift
  Vault far away), the "sneak to fire" rule on chests, Fortune and Smelt drops, and whether 2 damage for `hurtsMobs`
  is right.
- In game (part 3b): the five module icons and recipes, the 11-slice wheel (labels may be tight), where torches land
  and how often, packed ice for water, the Fill ring in a real tunnel, the Ore Ping outlines (colour, how long, how far,
  the cost) and a Rift Tank far away or across dimensions.
- In game (part 4): the filter screen's look in both themes and both fonts (the pills' width, the action letters over
  the items, the locked boxes, the Settings and Info windows), the Shift + click on the wheel's Filter slice, the Laser
  Filter module icon, JEI drag and shift-click onto the boxes (and with EMI), the Keep / Void / Chest routing with a
  linked chest.
- In game (part 5a): the 3D head in first and third person and on an armour stand (size, where it sits on the shaft,
  the crystal's colour, the Chaotic black rings), the ring spin-up, the thick beam while walking, turning and jumping
  (does it stay on the hand), the outline in each mode (Vein's boxes, Tunnel's long box), the sparks and the Chaotic
  arcs, the hum's loop (gaps, pitch per tier, the volume steps), that nothing shows on a chest, the quests with the
  switch on, the showcase stand and its camera spots.
- In game (part 5b): the HD pack on, at 32x and 64x: the drill icons and shafts, the module icons (the outline
  weight, the chip's bevel), and the Looting and Soulbound modules on the new HD chips.
- The AE2 link needs its own OK.
