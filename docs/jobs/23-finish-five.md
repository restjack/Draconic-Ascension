# Job 23: finish five features (except art)

Features: `compactGenerator`, `guardianRespawn`, `celestial`, `mobGrinder`, `drakeGear`. Branch `feature-finish-five` off
`main` 1f02812 (DA 1.8.2). Art (point 3) stays as it is. The wiki (point 4's last column) is the wiki session's.

## Plan: what is left per point, and how it is checked

| Point | How checked | Result in the repo |
|---|---|---|
| 1 Looks | Eli in game (list below) | ? |
| 2 Functions | Eli in game (tested once 2026-12-02; quick recheck below) | ? |
| 4 Guide, quest, JEI | Read both guide formats, quests, JEI info | Y (all five) |
| 5 Dedicated server | Code: config type, client classes; then Eli on the AMP server | code Y, server ? |
| 6 Old worlds | No ids, properties or save keys changed since 1.8.0 | Y |
| 7 Balance | Compared with the FTB Evolution 2 pack (below) | Y, no number changes proposed |
| 8 Polish | `LangKeysTest`, Jade providers, tooltips | Y |
| 9 No optional mods | `OptionalModsTest`, `SoftDependencyTest` cover all five packages | Y |
| 10 Performance | Code read; then Eli with many placed | code Y, game ? |

## Fixed in code

- **Mob Grinder lost its OP on reload.** A placed grinder saved XP, filter and owner but not its OP, so a chunk unload or
  a server restart emptied it (only a broken grinder's item kept it). Now saved as `mg.e`; older saves read 0.
  GameTest `grinder_keeps_op_in_world_save`.
- **Celestial Manipulator config is now SERVER** (was COMMON). Same file, `config/draconicascension-celestial.toml`, so
  nothing is lost; players now see the server's costs and rules in tooltips. Back to defaults on leaving a world.
- **Chaos Summoning ritual** no longer loads a chunk each tick if a crystal's chunk unloads mid-ritual: an unloaded
  crystal counts as gone and the ritual stops ("broken").
- **Config path in guides and README:** NeoForge 26.1 keeps SERVER configs in `config/`, not `<world>/serverconfig/`
  (the play instance has them there). The five features' GuideME and Patchouli pages and README now say `config/`.
  Other features (vault, scythe, soulbound, rift charging) still say `serverconfig/`: follow-up, not this job.
- New `DistSafetyTest`: the five packages' common code names no client class.

## Balance against FTB Evolution 2 (no changes proposed)

The pack has no Mekanism, Thermal, Industrial Foregoing, Mob Grinding Utils, Cyclic or Botania.

- **Compact Generator** 512 / 2,048 / 8,192 / 32,768 OP/t, 50-80 OP per burn tick (coal = 80k-128k OP). Pack: Powah
  Furnator up to 4,096 (Nitro), Powah fuel 30 FE per burn tick, Just Dire Things Fluid Generator 5,000, Oritech fuel
  generator 8,192, Powah Nitro reactor 64,000 per block. Drake sits at a Niotic Furnator; Chaotic (1.024B OP fusion,
  4 large chaos fragments) is about 4x Oritech and half a Nitro reactor block. Fine for endgame.
- **Mob Grinder** Wyvern / Draconic / Chaotic: Looting II / III / V, up to 5 / 13 / 40 kills a second, 100 / 160 / 256
  OP per heart point (DE's grinder 80). Pack's mob loot is mostly Hostile Neural Networks (256 FE/t a Loot Fabricator)
  and spawn-limited farms; the grinder kills what spawns, so the kill rate is capped by spawning. Fine.
- **Celestial** weather 128k / 64k / 32k OP, skip 160 / 80 / 40 OP per tick, Chaotic 8x day at 12,288 OP/t. Pack:
  Energized Power Weather and Time Controllers (8.4M FE buffer), Occultism rituals (free, slow), Time in a Bottle.
  DA's are dearer to build and server-wide by design; Draconic and Chaotic default to owner + team + ops. Fine.
- **Chaos Summoning Crystal** 24 h cooldown per island; nothing in the pack respawns the Chaos Guardian. Fine.
- **Drake gear** pickaxe speed 11 (Netherite 9, Wyvern 15), sword 8.4 (Netherite 8, Wyvern about 8.75), chestpiece
  armour 8 / toughness 3 (= Netherite) plus DE's shield and 2M OP. Sits between Netherite and Wyvern as meant.

## Performance notes (code)

- Generator: no scans; one fan model per block; renderer draws to 64 blocks (vanilla default). OK.
- Grinder: one entity search per strike (2-4 ticks, 40-tick wait when idle), loot sweep every 20 ticks. Two swords
  and the fan per block; its render box covers the zone so swords can fly to targets. OK; check many placed.
- Celestial: no scans; a few map lookups a tick; one server-wide lock and speed holder. Particles client-side only.
- Summoning ritual: 4 block reads a tick for 5 s; 52 small particle packets every 2 ticks while it runs. OK.
- Drake gear: items only.

## In-game test list for Eli (DA Test instance, then the AMP server)

For each feature: held in hand, in the inventory, placed, in JEI, in its screen. Then:

**Compact Generators (Drake, Wyvern, Draconic, Chaotic)**
- [ ] Each tier burns its fuel (Drake / Wyvern items, Draconic / Chaotic lava) and pushes OP into a neighbour.
- [ ] Modes change output; redstone setting works; fusion upgrade keeps mode, OP and tank.
- [ ] Draconic / Chaotic: does the flame gauge stay steady while burning lava? (code suggests it may flicker)
- [ ] 20+ placed and running: FPS and server TPS fine.

**Chaos Summoning Crystal**
- [ ] Four crystals around a beaten Chaos Island centre start the ritual; beams, then a new Chaos Crystal + Guardian.
- [ ] Jade line on a crystal; cooldown message on a second try.
- [ ] Walk away (far enough to unload) mid-ritual: it stops with "broken", nothing lags.

**Celestial Manipulators (Wyvern, Draconic, Chaotic)**
- [ ] Clear / rain / storm, skip to sunrise/night, multi-day skip; Wyvern redstone modes; Draconic weather lock;
      Chaotic time speed, back to 1x when broken.
- [ ] Tooltip numbers match the server's `config/draconicascension-celestial.toml` (change one on the server, rejoin).

**Mob Grinders (Wyvern, Draconic, Chaotic)**
- [ ] Kills in the zone, Looting applied, XP tank fills and pumps out; filter and weapon slot work.
- [ ] **New:** fill a grinder with OP, leave the area (or restart), come back: OP is still there.
- [ ] 10+ placed with "Show area" on: FPS fine.

**Drake gear (bow, chestpiece, pickaxe, sword)**
- [ ] Fusion from Netherite / bow; each works and uses OP; chestpiece shield; upgrade to Wyvern keeps modules and OP.
- [ ] Held / worn / in GUI look right (third person too).

**AMP server (point 5, Eli):** each of the above once on the server; no disconnects; tooltips show the server's numbers.
