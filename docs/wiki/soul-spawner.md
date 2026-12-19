# Soul Spawner Tiers (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `soulSpawner`, **on** by
default (issue #16). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/soul_spawner_tiers.md`. The plan with every pick is
`docs/plans/spawner-tiers.md`.

## What it does

Three stronger versions of Draconic Evolution's **Stabilized Mob Spawner**, which is the Drake step: the Wyvern,
Draconic and Chaotic **Soul Spawner**. Put in a Mob Soul or a spawn egg and it spawns that mob around it (9x3x9, as Draconic's), more often and
more at a time, and pays OP for every mob by its health. No player needs to be near, and the mob's own spawn rules
(light, ground) are ignored; free space is always needed.

| Tier | Wait | Mobs per spawn | Mobs a second | Waits at (its mob near) | OP per health point | Buffer | Input |
|---|---|---|---|---|---|---|---|
| Drake: Draconic Evolution's Stabilized Mob Spawner (Chaotic core) | 1.25 to 5 s | 12 | 3.8 | 36 | none | - | - |
| Wyvern | 2 to 4 s | 12 | 4 | 36 | 50 | 2M | 128k OP/t |
| Draconic | 1 to 2 s | 16 | 10.7 | 48 | 80 | 8M | 512k OP/t |
| Chaotic | 0.5 to 1.5 s | 24 | 24 | 72 | 128 | 32M | 2M OP/t |

The same tier Mob Grinder kills faster (5 / 13.3 / 40 a second) and pays twice the OP per health point.

- **Kits:** a Soul Spawner Kit swaps a placed spawner for the next tier in place. The Wyvern kit takes Draconic's
  Stabilized Spawner with any core (the core comes back, the soul stays); the Draconic and Chaotic kits take the Soul
  Spawner one tier below (soul, OP and redstone setting stay). A Soul Spawner item goes up in the Fusion Crafter too:
  the spawner as the catalyst, the next kit as the ingredient (soul, OP and settings carried).
- **The soul:** right-click with a Mob Soul (the old one comes back) or a spawn egg; sneak + right-click with an empty
  hand takes it out. A broken Soul Spawner keeps its soul and OP on the item.
- **Limits:** it waits while its own mob is near (the spawn area plus 4 blocks), while 100 mobs of any kind are within
  16 blocks, and when all Soul Spawners in the dimension made 200 mobs this tick. Ward Crystals set to block spawners
  and claim mods stop it. Draconic's soul blacklist or whitelist and its boss rule apply. Mobs are kept from
  despawning for 30 s. Server owners can block mobs for the Soul Spawners only (`blockedMobs`).
- **Redstone:** a signal stops it, as Draconic's spawner.
- **Upgrade cards (#313):** five card slots on the spawner's screen (Wyvern uses 2, Draconic 3, Chaotic 5; one of each
  card). Speed: 75% of the wait. Count: 125% of the mobs a spawn. Range: a 13x3x13 spawn area and a longer player
  check. No Player: no player needed (only where the server sets `playerRange`). Light: ignores the mob's spawn rules
  (only where the server turns `ignoreSpawnRules` off). Each card in use adds 25 / 25 / 10 / 50 / 25% to the OP a mob;
  a card that does nothing costs nothing. The cards stay on the spawner item and through kits.
- **Jade:** state, OP, soul, mob cap, the cards in use, next spawn, mobs made, redstone.
- **Creative Soul Spawner:** for testing (creative tab only, no recipe). Chaotic numbers, needs no power; the limits
  still apply.

## Recipes

Fusion, on by default (to turn them off: `/da feature soulSpawner off`, or `soulSpawner = false` in `[features]` of
`config/draconicascension-common.toml`, then `/reload`):

- **Wyvern kit:** Wyvern Core catalyst; Wyvern Core, 2 Draconium Blocks, 2 Ghast Tears, Wither Skeleton Skull. 16M OP.
- **Draconic kit:** Draconic Core catalyst; Draconic Core, 2 Awakened Draconium Blocks, 2 Ghast Tears, Nether Star.
  128M OP.
- **Chaotic kit:** Chaotic Core catalyst; Chaotic Core, 4 Large Chaos Fragments, Nether Star. 512M OP.
- **Upgrade a carried spawner:** Wyvern Soul Spawner catalyst + Draconic kit, 1M OP; Draconic Soul Spawner catalyst +
  Chaotic kit, 4M OP.

## Config

`[soulSpawner]` in `config/draconicascension-server.toml` (players see the server's numbers):

| Key | Default | What |
|---|---|---|
| `enabled` | `true` | Master switch: false = they spawn nothing |
| `maxMobsNearby` | `100` | Waits while this many mobs are within 16 blocks |
| `maxSpawnsPerTick` | `200` | Most mobs all Soul Spawners in one dimension make in a tick |
| `obeyMobCap` | `false` | Also stop at the dimension's natural mob cap |
| `keepSeconds` | `30` | Seconds a spawned mob is kept from despawning |
| `blockedMobs` | `[]` | Mobs they never make: ids (`"minecraft:wither"`) or a whole mod (`"somemod:*"`); on top of Draconic's `spawnerList` |
| `<tier>.minDelayTicks` / `maxDelayTicks` | 40-80 / 20-40 / 10-30 | Wait between spawns |
| `<tier>.mobsPerSpawn` | 12 / 16 / 24 | Mobs a spawn |
| `<tier>.localCap` | 36 / 48 / 72 | Waits at this many of its own mob nearby |
| `<tier>.opPerHealthPoint` | 50 / 80 / 128 | OP per health point (at least 5 points) |
| `<tier>.bufferOP` / `inputPerTick` | 2M / 8M / 32M; 128k / 512k / 2M | Energy |
| `<tier>.ignoreSpawnRules` | `true` | Ignore light and ground rules |
| `<tier>.upgradeSlots` | 2 / 3 / 5 | Upgrade card slots that work (#313) |
| `<tier>.playerRange` | `0` | Waits until a player is this close; 0 = no player needed (#313) |
| `upgrades.speedDelayPercent` | `75` | Speed card: the wait, % of the tier's |
| `upgrades.countPercent` | `125` | Count card: mobs a spawn, % of the tier's (at least 1 more) |
| `upgrades.rangeSpawnArea` | `6` | Range card: blocks around on X and Z (13x3x13) |
| `upgrades.rangePlayerPercent` | `200` | Range card: the player check, % of `playerRange` |
| `upgrades.<card>CostPercent` | 25 / 25 / 10 / 50 / 25 | Extra OP a mob per card (speed, count, range, noPlayer, light) |
| `features.soulSpawner` | `false` | Recipes on (`config/draconicascension-common.toml`) |
