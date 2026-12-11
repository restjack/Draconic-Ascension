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
  - draconicascension:spawner_speed_card
  - draconicascension:spawner_count_card
  - draconicascension:spawner_range_card
  - draconicascension:spawner_no_player_card
  - draconicascension:spawner_light_card
---

# Soul Spawner Tiers

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature soulSpawner on` (ops), or set `soulSpawner = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

Three stronger versions of Draconic's Stabilized Spawner. Put in a Mob Soul (or a spawn egg) and it spawns that mob around it, in a 9x3x9 area, like Draconic's spawner. Each tier spawns more mobs, more often, and pays OP for every mob it makes. No player needs to be nearby, and the mob's own spawn rules (light, ground) are ignored: only free space counts. Upgrade cards make it faster, bigger or wider (see **Upgrade cards** below).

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

- It waits while its own mob is near (the spawn area plus 4 blocks): 36 / 48 / 72 of them. This is the **mob cap**: you can set it lower on the spawner's screen (Settings), from 1 up to the tier's number.
- It waits while 100 mobs of any kind are within 16 blocks, so mobs nobody kills don't pile up.
- All Soul Spawners in a dimension make at most 200 mobs in one tick; the rest wait a tick.
- Ward Crystals set to block spawners, and claim mods, stop it in their area.
- Draconic's soul blacklist (or whitelist) and its boss rule apply. Server owners can also block mobs for the Soul Spawners only with `blockedMobs`.
- Mobs it makes are kept from despawning for 30 seconds, as Draconic's.

## The screen

Right-click the spawner with an empty hand to open its screen. It shows the mob, the tier, the stored OP, the time to the next spawn, how many mobs each spawn makes, what one mob costs, how many it has made, and the **Mob cap** row: how many of its mob are near now against the cap ("12 / 36"). The status box at the bottom says why it waits, in green (working), amber (waiting) or red (stopped). Jade shows the same line:

| Status line | Colour | What to do |
|---|---|---|
| Running | green | Nothing: it is spawning. |
| Waiting (no soul inside) | amber | Put in a Mob Soul or a spawn egg. |
| Low power (too little stored for one mob) | red | Feed it OP. |
| Stopped (redstone control) | red | Change the signal or the Redstone setting. |
| Off (turned off in the server config) | red | Server owners: `enabled` in `[soulSpawner]`. |
| Waiting (too many mobs nearby) | amber | Its mob cap is reached, or 100 mobs of any kind are within 16 blocks: kill some, or raise the cap. |
| Stopped (this soul is not allowed here) | red | The mob is on a blocked list: use another soul. |
| Waiting (no player in range) | amber | Only when the server sets a `playerRange`: come closer, or put in a No Player card. |
| Waiting (too bright for this mob) | amber | Only when the server turns the mob spawn rules back on: make the area dark. |
| Waiting (no free spot in the area) | amber | Every spot it tried was full, or a Ward Crystal or claim refused it: clear the area. |

**Mob cap**: open **Settings** on the side and use the **-** and **+** buttons (Shift-click: steps of 10), or click the number and type one. It goes from 1 to the tier's number (36 / 48 / 72 by default). A spawner set to the top follows the server's number. The cap is kept when you break the spawner or raise its tier with a kit.

The **Redstone** button on the side picks **Always on**, **With signal** or **Without signal** (click for the next, right-click for the one before). A new spawner is Always on. A spawner made from Draconic's spawner with the Wyvern kit starts on Without signal, Draconic's own rule (a signal stops it). The **Info** button lists the tier's numbers (with the cards).

The spawner glows while it spawns, and stays lit for 2 seconds after it stops, so it does not flicker at the edge of its power. Jade shows its state (the same line as the screen), OP, soul, the mob cap ("Mob cap: 12 / 36"), the cards in use, the next spawn, how many mobs it made, and how many [Mob Grinders](mob_grinder_tiers.md) reach into its spawn area.

Server owners: every number is in `[soulSpawner]` in `config/draconicascension-server.toml`; players see the server's numbers. `obeyMobCap = true` also stops it at the dimension's natural mob cap.

## Upgrade cards

The **Upgrades** row on the screen has five card slots. Drop a card in, or Shift-click it from your inventory. The Wyvern tier uses 2 slots, Draconic 3 and Chaotic 5; a slot the tier lacks has a red bar. One card of each kind. Each card in use makes every mob cost a little more OP. The cards stay in the spawner when you break it (they come back when you place it) and when you raise its tier.

| Card | What it does | Extra OP a mob |
|---|---|---|
| Speed | Waits 75% as long between spawns | +25% |
| Count | 25% more mobs each spawn (at least 1 more) | +25% |
| Range | Spawn area 13x3x13 (from 9x3x9); a player check reaches twice as far | +10% |
| No Player | No player needed nearby | +50% |
| Light | Ignores the mob's spawn rules (light, ground); free space is still needed | +25% |

The Soul Spawners need no player and ignore spawn rules by default, so **No Player** and **Light** only do something on a server that sets a `playerRange` or turns `ignoreSpawnRules` off. A card that does nothing costs nothing. The screen's card, the Info window and Jade show the rates and costs with the cards.

<Recipe id="draconicascension:soul_spawner/spawner_speed_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/spawner_count_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/spawner_range_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/spawner_no_player_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:soul_spawner/spawner_light_card" fallbackText="This recipe is switched off on this server." />

Server owners: the card numbers and costs are in `[soulSpawner.upgrades]`; each tier's `upgradeSlots` and `playerRange` (0 = no player needed) are in its own section.

## Creative Soul Spawner

For testing: creative tab only, no recipe. It runs on the Chaotic numbers and needs no power. The limits above still apply. No kit takes it.
