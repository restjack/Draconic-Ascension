> **Approved by Eli 2026-11-30**: every recommendation taken.

# Job 12 plan: Mob Grinder upgrades

Brief: `docs/jobs/12-mob-grinder.md`. Spec: `docs/DESIGN-BACKLOG.md`, "Mob Grinder upgrades" (tiers for DE's Grinder:
range, Looting, speed, XP collected into a tank).

## What DE's Grinder is today (fork source, read 2026-11-30)

- `TileGrinder` (fork `blocks/tileentity/TileGrinder.java`): kill zone = cube of side `2 x aoe - 1` placed `aoe` blocks in
  front of the face, `aoe` 1..4 (largest 7x7x7). One kill every 5 ticks (4 a second). Cost = `grinderEnergyPerHeart`
  (DE config, default 80) OP per health point, at least 5 points; runs only with 50 x that stored (4,000 OP). 1M OP
  buffer, 128k OP/t in. Weapon slot: a fake player holds the weapon, so its own enchantments (Looting) apply; it loses
  durability but never breaks. Items go into touching inventories; XP orbs (killZone + 4) into an 8,192-point store,
  take/store levels in the screen, pipe out as liquid XP (fork eli.8, any `c:experience` fluid, 20 mB a point).
- Hooks for a DA add-on: none. Everything that would change per tier is fixed or private (see Clashes).

## Decision: how upgrades attach

**DA tier blocks crafted from DE's Grinder by fusion** (the Compact Generator pattern): Wyvern, Draconic and Chaotic Mob
Grinder, one DA block entity. DE's Grinder stays as it is and counts as the Drake tier (it is the catalyst for Wyvern).
No fork change.

- Kits (in-place swap of DE's grinder) were the other option: they would need DE's block entity to accept DA's numbers,
  which it can't (below), so a kit would still have to swap in a DA block. Fusion is the same result with less code and
  matches the Compact Generator; breaking and re-placing a grinder costs nothing important (DA tiers keep their settings).
- Modules: DE's grinder has no module host.
- Fork change (a protected constructor taking a block entity type, plus overridable range / XP / kill-rate getters) would
  let DA subclass `TileGrinder`, but DE's renderer and menu are tied to DE's own block and type, so DA would still need
  its own renderer and screen. Not worth a fork change; not needed.

## Proposal for every "Not decided yet" point

1. **Add-on or fork change:** DA add-on, 3 DA blocks `wyvern_mob_grinder`, `draconic_mob_grinder`, `chaotic_mob_grinder`
   (one block entity `mob_grinder`). Hooks in DE: none usable (see Clashes); DA reuses Brandon's Core's `EntityFilter`
   and `GuiEntityFilter` (same filter UI as DE's), DE's grinder model, fan and sword models by resource path, and DE's
   `allowGrindingPlayers` / `grinderBlackList` config.
2. **Numbers per tier** (Drake = DE's grinder, for comparison):

   | | Drake (DE) | Wyvern | Draconic | Chaotic |
   |---|---|---|---|---|
   | Largest zone | 7x7x7 | 11x11x11 | 15x15x15 | 21x21x21 |
   | Looting (at least) | weapon only | II | III | V |
   | Strike every | 5 ticks | 4 ticks | 3 ticks | 2 ticks |
   | Mobs per strike | 1 | 1 | 2 | 4 |
   | Kills a second (most) | 4 | 5 | 13.3 | 40 |
   | XP tank (points) | 8,192 | 50,000 | 250,000 | 1,500,000 |

   - Looting: the grinder's level is a floor: it uses the higher of its own level and the weapon's (no stacking). With no
     weapon it still gets its Looting.
   - XP tank: the same sizes as the Rift Magnet's tanks. Liquid XP out to pumps and pipes: any fluid in `c:experience`
     (the first one in the tag is offered), 20 mB per point, drain only (as DE's fork and the Rift Magnet). Comparator =
     XP tank fill, so a full tank can switch on a pump.
3. **Power per tier:** OP per health point killed (at least 5 points, as DE): Wyvern 100, Draconic 160, Chaotic 256
   (DE 80). Buffer 4M / 16M / 64M OP, input 512k / 2M / 8M OP/t, runs with at least 50 x the per-point cost stored (as
   DE). No upkeep while idle. A zombie (20 HP) costs 2,000 / 3,200 / 5,120 OP. Charge slot takes a capacitor.
4. **Recipes** (fusion, lower tier as catalyst; settings, filter, OP and XP carry over):
   - Wyvern: DE Mob Grinder + 2 Wyvern Cores + 2 Draconium Blocks + 2 Wither Skeleton Skulls; Wyvern tier, 16M OP.
   - Draconic: Wyvern grinder + 2 Awakened Cores + 2 Awakened Draconium Blocks + 1 Nether Star; Draconic tier, 128M OP.
   - Chaotic: Draconic grinder + 2 Chaotic Cores + 4 Large Chaos Fragments; Chaotic tier, 1,024M OP.
   (Same energy steps as the Compact Generator.)

## Files

New, `src/main/java/dev/restjack/draconicascension/grinder/`:
- `MobGrinders.java`: registration (3 blocks, items with fusion data transfer, block entity, menu, data component, config, capabilities, creative tab).
- `MobGrinderBlock.java`: facing + active states (DE's grinder model and glowing eyes), comparator, tooltip.
- `MobGrinderTile.java`: kill logic, Looting weapon copy, fake player, item push, XP orbs into the tank, liquid XP, take/store packets, entity filter, save + item data.
- `GrinderLogic.java`: pure maths (no Minecraft): tiers, tuning, zone, kills a second, Looting floor, strike cost / damage, XP tank, vanilla level maths, zone cycling, formatting.
- `GrinderConfig.java`: `draconicascension-grinder.toml` (SERVER since 2026-11-30, synced to players; was COMMON), every number above per tier.
- `GrinderMenu.java`: player, weapon slot, charge slot.
- `client/GrinderClient.java`, `client/GrinderScreen.java` (ScreenKit, fits 320x240), `client/GrinderRenderer.java` (DE's fan, two swords, zone outline).
- `compat/DAJadeGrinder.java` + two lines in `compat/DAJade.java`.
- `DraconicAscension.java`: two register lines.

Resources: blockstates + item models (DE's grinder model + DA tier band), band model + 3 band textures (drawn
procedurally), lang, loot tables (copy the settings component), fusion recipes, pickaxe tag, GuideME page
`guide/machines/mob_grinder_tiers.md` + Patchouli entry `entries/machines/mob_grinder_tiers.json`.

Tests: `src/test/java/dev/restjack/draconicascension/grinder/GrinderLogicTest.java`.

Docs: README row, backlog "Decided / built" note, this plan, the brief's Decided section.

## Clashes with the code (DA-only route avoids them all)

- `TileGrinder.java:148` `super(DEContent.TILE_GRINDER.get(), pos, state)`: the type is fixed, so a DA subclass on a DA
  block fails the block entity's valid-block check, and a world reload would rebuild it as a plain `TileGrinder`.
- `TileGrinder.java:145` `private int killRate = 5`, `:543` `getMaxAOE()` returns 4, `:547` `getXPStorageCapacity()`
  returns 8192: no per-tier hook without a fork change.
- `TileGrinder.java:321` the weapon is put in the fake player's hand as is: Looting can only come from the weapon. DA
  hands the fake player a copy with Looting raised to the tier's floor, then wears the real weapon.
- `TileGrinder.java:556-557` one static fake player for every grinder, made in the first grinder's world. DA asks
  NeoForge's `FakePlayerFactory` per world (it caches) with its own profile.
- `TileGrinder.java:391` 100 ticks between empty scans; DA uses 40 (the zones are bigger, so a 5 s wait shows).
- `RenderTileGrinder.java:78` renders only on DE's own block; `GrinderMenu.java:25` uses DE's menu type;
  `EntityFilterState.java:11` is package-private. So DA has its own renderer, menu and filter save (same idea).
- Spec wording "XP collected into a tank": DE's grinder already stores XP (8,192) and pipes it (fork eli.8); the DA
  tiers make that tank bigger. Nothing wrong, just already half there.

## Questions with recommended answers

1. Upgrade route: fusion from DE's Grinder (recommended) or kits in place? **Fusion.**
2. Does a weapon's Looting add to the tier's? **No, the higher one counts** (stacking would make Chaotic Looting 8+).
3. Keep DE's zone shape (cube in front, centred on the grinder's height)? **Yes**, only the largest size grows; the
   screen button still steps it 1..max like DE's.
4. Does DE's grinder's stored XP or filter carry into the Wyvern fusion? **No** (DE's item data is DE's format); the
   guide says to take the XP out first. DA tiers carry everything up.
   **Changed (Eli, 2026-11-30):** DE's item does carry them (Brandon's Core `custom_data.bc_tile_data`: `bc_managed_data.stored_xp`,
   `entity_filter`, `bc_caps.energy` / `inventory`), so the Wyvern fusion reads them: XP into the tank (above it is lost),
   same filter NBT, OP, weapon and power item.
5. Comparator output: **XP tank fill**.
6. Push liquid XP out on its own? **No**, pumps and pipes pull it (like the Rift Magnet), so nothing is wasted into a
   tank that can't take it.
7. Config file: **own file `draconicascension-grinder.toml`**, like the generator.
