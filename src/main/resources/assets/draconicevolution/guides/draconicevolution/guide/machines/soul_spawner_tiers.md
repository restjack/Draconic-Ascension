---
navigation:
  title: "Soul Spawner Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_soul_spawner
  position: 2
item_ids:
  - draconicascension:wyvern_soul_spawner
  - draconicascension:draconic_soul_spawner
  - draconicascension:chaotic_soul_spawner
  - draconicascension:creative_soul_spawner
  - draconicascension:wyvern_soul_spawner_kit
  - draconicascension:draconic_soul_spawner_kit
  - draconicascension:chaotic_soul_spawner_kit
---

# Soul Spawner Tiers

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature soulSpawner on` (ops), or set `soulSpawner = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

Three stronger versions of Draconic's Stabilized Spawner. Put in a Mob Soul (or a spawn egg) and it spawns that mob around it, in a 9x3x9 area, like Draconic's spawner. Each tier spawns more mobs, more often, and pays OP for every mob it makes. No player needs to be nearby, and the mob's own spawn rules (light, ground) are ignored: only free space counts.

| Tier | Wait between spawns | Mobs per spawn | Mobs a second | Waits at (its mob nearby) | OP per health point |
|---|---|---|---|---|---|
| Draconic's spawner, Chaotic core | 1.25 to 5 s | 12 | 3.8 | 36 | none |
| Wyvern | 2 to 4 s | 12 | 4 | 36 | 50 |
| Draconic | 1 to 2 s | 16 | 10.7 | 48 | 80 |
| Chaotic | 0.5 to 1.5 s | 24 | 24 | 72 | 128 |

A matched [Mob Grinder](mob_grinder_tiers.md) of the same tier kills faster than the spawner makes mobs, so it never falls behind.

## Making one

A **Soul Spawner Kit** turns a placed spawner into the next tier without breaking it: right-click the spawner with the kit. The **Wyvern** kit takes Draconic's Stabilized Spawner with any core in it; the core you put in comes back to you, and the soul stays. The **Draconic** kit takes the Wyvern Soul Spawner, the **Chaotic** kit the Draconic one; the soul, the stored OP and the redstone setting stay. The kit is used up.

<Recipe id="draconicascension:soul_spawner/wyvern_soul_spawner_kit" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/draconic_soul_spawner_kit" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/chaotic_soul_spawner_kit" fallbackText="This recipe is switched off on this server." />

A Soul Spawner you carry goes up in the **Fusion Crafter** too: put it in the middle (it keeps its soul, OP and settings) and the next kit on an injector.

<Recipe id="draconicascension:soul_spawner/draconic_soul_spawner" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/chaotic_soul_spawner" fallbackText="This recipe is switched off on this server." />

## The soul

Right-click with a **Mob Soul** to put it in (the soul inside comes back to you), or with a **spawn egg** to set its mob. Sneak + right-click with an empty hand takes the soul out. Broken, the spawner keeps its soul and OP on the item: nothing is lost (Draconic's spawner loses its soul when broken).

## Power

A mob costs the OP per health point times its health (at least 5 points), so a zombie costs 1,000 / 1,600 / 2,560 OP: half of what the same tier grinder pays to kill it. It holds 2M / 8M / 32M OP and takes in up to 128k / 512k / 2M OP/t from cables.

## Limits

- It waits while its own mob is near (the spawn area plus 4 blocks): 36 / 48 / 72 of them.
- It waits while 100 mobs of any kind are within 16 blocks, so mobs nobody kills don't pile up.
- All Soul Spawners in a dimension make at most 200 mobs in one tick; the rest wait a tick.
- Ward Crystals set to block spawners, and claim mods, stop it in their area.
- Draconic's soul blacklist (or whitelist) and its boss rule apply. Server owners can also block mobs for the Soul Spawners only with `blockedMobs`.
- Mobs it makes are kept from despawning for 30 seconds, as Draconic's.

A redstone signal stops it, as Draconic's spawner. Jade shows its state, OP, soul, the next spawn and how many mobs it made.

Server owners: every number is in `[soulSpawner]` in `config/draconicascension-server.toml`; players see the server's numbers. `obeyMobCap = true` also stops it at the dimension's natural mob cap.

## Creative Soul Spawner

For testing: creative tab only, no recipe. It runs on the Chaotic numbers and needs no power. The limits above still apply. No kit takes it.
