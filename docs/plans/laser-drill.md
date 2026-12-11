# Crystal Laser Drill (#375)

From the ideas list (#348, I9): a hand-held mining laser in the spirit of Mining Gadgets, with DA's own art and code.
Hold use to send a beam at blocks; they crack and break over time, each on its own timer by hardness. It runs on DE OP,
Rift charging fills it, and it comes in Drake, Wyvern, Draconic and Chaotic. Upgrades go in a DE module grid. The issue
body is the full spec; this plan splits it into parts that can each be merged and tested alone.

Behind a new `laserDrill` switch in `[features]`, off by default (like `chaosLance`, `launchPad` and `elevator`): the
switch gates the recipes and the quests, the items are always registered.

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

## Left for the owner

- In game (part 1): how the beam looks and where it starts, the break times and energy against the pack, the area
  size and placement, the first-pass 16x icon.
- The AE2 link needs its own OK.
