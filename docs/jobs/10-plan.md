> **Approved by Eli 2026-11-30**: every recommendation taken.

# Job 10 plan: Draconic Scythe (step 1)

Spec: `docs/DESIGN-BACKLOG.md`, "Draconic Scythe". Brief: `docs/jobs/10-draconic-scythe.md`. Branch `feat/scythe` from
`drake-rename-kit-soulbound` (e40e014). Read for this plan: DE's `ModularSword`, `ModularStaff`, `IModularMelee`,
`IModularTieredItem`, `IModularItem`, `DETier`, `EquipCfg`, `ModuleCfg`, `DEModules`, `ModuleTypes`, `ModuleCategory`,
`ModuleTypeImpl`, `ModuleImpl`, `ModuleItem`, `CapabilityData`, `IFusionDataTransfer`, `MultiModAtlasHolder`, DE's
generated item models and recipes; DA's `soulbound/Soulbound.java` (a DA module in DE's grid) and the job 04 Drake gear
branch (`origin/feat/drake-gear`, `drakegear/`).

## How it works (one paragraph)

Four items, `drake_scythe`, `wyvern_scythe`, `draconic_scythe`, `chaotic_scythe`: DA subclasses of DE's `ModularSword`
(so module grid, OP, damage and speed modules, junk filter, vacuum, ender collection, Reaper, fusion data transfer all
come from DE). The scythe replaces DE's swing in `onLeftClickEntity`: on a full-strength hit (attack charge > 0.9, as
DE's own AOE) it also hits every other living thing in a flat arc in front of the player, out to the tier's radius,
sorted nearest first, paying DE's normal OP per hit (`energyAttack` x damage) and stopping when the OP runs out. A new
DA **Looting module** (4 tiers) fits scythes only and gives Looting through NeoForge's `GetEnchantmentLevelEvent`.

## Files

New:

| File | What |
|---|---|
| `src/main/java/.../scythe/Scythes.java` | registers items, modules, config, capabilities (copy of DE's `CapabilityData` for our items), creative tab, looting event |
| `src/main/java/.../scythe/ScytheItem.java` | `extends ModularSword`: grid, OP, multipliers, the sweep, tooltip, fusion enchantment filter |
| `src/main/java/.../scythe/ScytheConfig.java` | server config `draconicascension-scythe.toml` |
| `src/main/java/.../scythe/ScytheMath.java` | pure maths (no Minecraft classes): tier arcs / radii, arc and reach tests, who may be hit, damage scaling |
| `src/main/java/.../scythe/LootingData.java` | module data record (level) |
| `src/test/java/.../scythe/ScytheMathTest.java`, `ScytheFilesTest.java` | unit tests (maths; every file / lang key present) |
| `assets/draconicascension/items/{tier}_scythe.json`, `models/item/{tier}_scythe.json`, `textures/item/{tier}_scythe.png` | flat 2D models, DA-drawn 16x16 textures |
| `assets/draconicascension/items/item_{tier}_looting.json`, `models/item/item_{tier}_looting.json`, `textures/module/{tier}_looting.png` | module items (DE module frame `draconicevolution:item/module/<tier>` + our sprite, like Soulbound) |
| `data/draconicascension/recipe/scythe/{tier}_scythe.json` | fusion recipes |
| `data/draconicascension/recipe/modules/item_{tier}_looting.json` | shaped recipes |
| `assets/draconicevolution/guides/draconicevolution/guide/equipment/scythe.md` | GuideME page (position 9) |
| `assets/draconicevolution/patchouli_books/guide/en_us/entries/equipment/scythe.json` | Patchouli entry (sortnum 9) |

Changed: `DraconicAscension.java` (one register line), `lang/en_us.json`, item tags
`minecraft:enchantable/{weapon,melee_weapon,sharp_weapon,fire_aspect}.json` and new `c:tools/melee_weapon.json`,
`README.md` (feature row), `docs/DESIGN-BACKLOG.md` (built note), the brief.

## Proposals for "Not decided yet"

1. **DE modular code, not a simple item.** `ScytheItem extends ModularSword` at each tech level. Grid: Drake fixed
   **2x2** (DE's `ModuleCfg.toolWidth` has no Draconium case and gives 1x1; same choice as Drake gear), Wyvern / Draconic /
   Chaotic DE's tool grids (default 4x4 / 6x5 / 8x6). Built-in OP: Drake **1,000,000 OP, 16,000 OP/t** (like Drake
   gear); Wyvern+ DE's base (0, energy modules as on DE's swords). DE's **AOE module is not accepted** (the arc is the
   scythe's own AOE; avoids two sweeps). Instead the grid's config screen gets a **"Sweep Radius"** slider (0 to the
   tier's radius; 0 = plain single hits, handy next to pets).
2. **Numbers.** DE's tier values times a scythe multiplier (config): damage x **8** (sword 7, staff 9), swing x **1.0**
   (sword 1.6, staff 0.5). Every swept target takes **100 %** of the hit (config `sweepDamage`), scaled by attack charge
   like DE's AOE. Reach of the click stays vanilla (3 blocks); the sweep radius is the scythe's reach, **x4/3 per tier**
   like the arc. Vertical: 1.5 blocks above and below the player's box. At most **64** targets a swing (config).

   | Tier | Arc | Radius | Damage | Attack speed | Compare: DE sword (dmg / speed) |
   |---|---|---|---|---|---|
   | Drake | 90° | 3.0 | 9.0 | 1.13 | Drake sword (job 04) 8.4 / 1.8 |
   | Wyvern | 120° | 4.0 | 10.0 | 1.25 | 8.75 / 2.0 |
   | Draconic | 160° | 5.33 | 14.0 | 1.5 | 12.25 / 2.4 |
   | Chaotic | 213° | 7.11 | 20.0 | 2.0 | 17.5 / 3.2 |

   Single-target DPS is about 70 % of the same-tier sword; a crowd is where it wins. Damage modules add as on swords.
3. **Never swept** (the clicked target is a normal vanilla hit and is always hit): the player and allies (same team),
   the player's own mount and passengers, armour stands, invulnerable / spectator entities; item frames, paintings and
   other non-living entities are never looked at. **Spared by default, each a server config switch:** players
   (`sparePlayers`, and when off still only where PvP allows), tamed pets of anyone plus player-built iron and snow golems
   (`sparePets`), villagers / wandering traders / other NPCs (`spareVillagers`), name-tagged mobs (`spareNamed`).
4. **Recipes (fusion, DE injectors):**
   - Drake: Netherite Hoe + Draconium Core + 4 Draconium Ingots, Drake injectors, 2M OP.
   - Wyvern: Drake Scythe + Wyvern Energy Core + 2 Basic Relay Crystals + 2 Draconium Ingots, Wyvern, 8M OP (job 04's Drake -> Wyvern step).
   - Draconic: Wyvern Scythe + Wyvern Core + Draconic Energy Core + 2 Awakened Draconium Ingots + 4 Netherite Ingots, Draconic, 32M OP (DE's Draconic sword).
   - Chaotic: Draconic Scythe + Chaotic Core + Chaotic Energy Core + 6 Awakened Draconium Ingots, Chaotic, 128M OP (DE's Chaotic sword).
   - Each step keeps modules, OP and enchantments (DE's fusion data transfer); enchantments a scythe can't hold (a hoe's
     Fortune, Efficiency...) are dropped in the Netherite Hoe step.
   - **Looting modules (shaped):** Drake `IEI/RBR/IEI` (iron, emerald, rabbit's foot, module core); Wyvern `IEI/ABA/IEI`
     (Draconium ingot, emerald block, 2 Drake modules, Draconium Core); Draconic `IPI/ABA/IPI` (awakened nugget, dragon's
     breath, 2 Wyvern modules, Wyvern Core); Chaotic `CCC/ABA/CCC` (medium chaos fragment, 2 Draconic modules, Awakened
     Core). Same shapes as DE's damage-module ladder.
   - **Looting levels:** Drake I, Wyvern II, Draconic III, Chaotic IV; 1x1, one per scythe; a Looting enchantment on the
     scythe doesn't stack (the higher counts).
   - **Model / texture:** flat 2D handheld models; four 16x16 textures drawn by DA (curved blade on a long handle, blade
     in the tier colour: Drake blue, Wyvern purple, Draconic orange, Chaotic red) and four 16x16 module sprites (a
     clover-and-coin "luck" mark) on DE's own module frames. Not copies or retints of DE art.
5. **Drake from Netherite: yes.** Vanilla has no scythe, so the Netherite **Hoe** is the centre item. No code
   dependency on job 04 (`feat/drake-gear` isn't merged): the scythe has its own classes.

## Clashes and things to know

- DE's swords already sweep: `IModularMelee.java:56` (`aoeAngle = 100`) hits a 100° arc around the target with an AOE
  module (radius `aoe x 1.5`, `IModularMelee.java:40`). So the Drake scythe's 90° is narrower than a Wyvern sword with an
  AOE module; the scythe's edge is that it needs no module, starts at Drake, grows to 213° and gets Looting.
- DE has no Looting module (`ModuleTypes.java:17-52`); DA adds a module type and a scythe-only module category, the way
  Soulbound adds one (`soulbound/Soulbound.java`). DE's own swords don't take it (DE balance unchanged).
- DE registers module-host, OP and FE capabilities only for its own items (`init/CapabilityData.java:74-90`, private
  helpers); the scythe copies that registration (as job 04 did), and the module items get `DECapabilities.Module.ITEM`
  (as Soulbound does).
- DE's `draconicevolution:modular_tool` item model rejects tier 0 and draws DE's 3D sword; flat models are used for all four.
- `ModularSword` already clears `ATTRIBUTE_MODIFIERS` (`ModularSword.java:36`), so DE's live attribute data works; no
  `DETier` subclass is needed (job 04's constructor-order trap doesn't apply: the scythe uses DE's own tier values).
- Vanilla's own sweep only runs for items in `#minecraft:swords` (NeoForge `canPerformAction(SWORD_SWEEP)`); the scythe
  stays out of that tag, so vanilla never sweeps the mobs it spares. (Corrected while building: the plan first said vanilla's
  sweep would still run.)
- Looting goes through `GetEnchantmentLevelEvent`, so loot tables, Looting-aware mods and DE's ender collection all see
  it. The module doesn't show as an enchantment in the tooltip; the scythe's tooltip shows it.
- Merge with job 04 later: both add a line to `DraconicAscension.java`, lang lines, enchantable tags, a README row and a
  backlog note; textual conflicts only.

## Questions (each with the recommended answer, taken)

1. AOE module on the scythe? **No**; a Sweep Radius slider instead.
2. Sweep with no target (swing at air)? **No**, only on a hit, like vanilla's and DE's sweeps (no extra packet).
3. Looting IV at Chaotic (above vanilla's III)? **Yes**, end-game farm tool; levels are fixed in code.
4. Looting module on DE's swords too? **No**, scythes only.
5. Extra click reach? **No**, the sweep radius is the reach.
6. Built-in OP on Wyvern+? **No**, energy modules as on DE gear; Drake 1M built in.
