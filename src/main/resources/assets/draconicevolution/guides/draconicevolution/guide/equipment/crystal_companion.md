---
navigation:
  title: "Crystal Companion"
  parent: equipment/index.md
  icon: draconicascension:crystal_companion
  position: 13
item_ids:
  - draconicascension:crystal_companion
  - draconicascension:companion_core
  - draconicascension:companion_seed
  - draconicascension:companion_charger
  - draconicascension:companion_whistle
---

# Crystal Companion

**Not craftable yet on most servers.** This feature is still being built, so its recipe is switched off by default. Server owners: `/da feature crystalCompanion on` (ops), or set `crystalCompanion = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`. Companions already out stay.

A **Crystal Companion** is a crystal creature that follows you like a tamed wolf: a dark stone body with purple crystal shards, cyan eyes and a glowing heart on its chest. It follows, sits, swims, fights for you, guards a spot, farms or collects items at a chest, and when it dies it can be grown back. It grows through four tiers, from Draconium to Chaos.

<Recipe id="draconicascension:crystal_companion/crystal_companion" fallbackText="The Crystal Companion recipe is switched off on this server." />

## Using it

1. Right-click a block with the **Crystal Companion** item to let it out. It is yours: only you can give it orders or pick it up.
2. It follows you, and when you are far away it jumps to you, like a wolf. It swims, never drowns, and shakes the water off afterwards.
3. Right-click it with an empty hand to make it **sit** or **stand**.
4. Sneak and right-click it with an empty hand to open **its screen**. There you pick its role and its role's settings, choose whether it teleports to you and who can hurt it, change its crystal colour, glow, collar, name tag and sounds, and see its numbers. Its settings stay with it when you pick it up, when it shatters and grows back, and when it moves up a tier.
5. **Pick up** is a button in its screen: it goes back into your inventory as its item and keeps its name, health and settings. The item's tooltip shows its name, health and owner.
6. A name tag names it, or rename it in its screen.

Its tail shows how it feels: up when it is well and following you, down when it is hurt or sitting.

## Roles

Right-click your companion with one of these items to give it a job. It keeps its job when you pick it up and let it out again. Jade and the item's tooltip show its role.

- **Follow** (a bone): it follows you and never fights. A new companion starts like this.
- **Fighter** (a sword): it follows you and defends you like a tamed wolf. It attacks what hurts you and what you attack, and pounces at it.
- **Guard area** (a shield): it stays at the spot where it stands, wanders up to 8 blocks around it and attacks hostile mobs that come in, like an Iron Golem. It does not follow you or jump to you while it guards. Right-click it with a shield again to move its guard spot to where it is now; if you let it out again from its item, it guards where you place it.

A fighting companion never attacks players, its owner, pets, villagers, golems, other companions or creepers, so it never sets a creeper off next to your base. It can be hurt and can die, like any mob.

## Farmer and Collector

These two work at a chest. Stand your companion within 4 blocks of the chest (or any block that holds items, such as a barrel) and right-click it:

- **Farmer** (a hoe): it works the crops up to 8 blocks around the chest, two blocks above or below it. It harvests a crop when it is fully grown and puts the harvest in the chest, then plants the same crop again, with a seed from the chest (or from the harvest if the chest has none). It uses bone meal from the chest on young crops, one every 5 seconds at most. It leaves young crops alone and never tramples farmland. Wheat, carrots, potatoes, beetroot, nether wart and other mods' crops of the same kind are farmed. It also picks ripe **cocoa** pods and plants a cocoa bean from the chest on the same log, and it takes **melons** and **pumpkins** that grew from a stem (never the stem, and never one you placed yourself). Sugar cane is not farmed.
- **Collector** (a hopper): it picks up items dropped up to 8 blocks around the chest and puts them in it, which is handy at a farm or a mob grinder. It also takes XP orbs and holds them for you (up to 10,000 points): come within 4 blocks of it and it drops them as orbs at your feet, so Mending can use them. Picking it up does the same. It never takes back the orbs it gave you.

When the chest is full, the rest of a harvest lands on top of the chest, and the Collector leaves items where they are. A worker stays near its chest and does not follow you. Let it out more than 32 blocks from its chest (or in another dimension) and it follows you until it is back near its chest. Right-click it with the hoe or hopper again next to another chest to move it there. It keeps its chest when you pick it up, when it dies (in its core) and when it regrows. Jade shows its chest and what it is doing.

A Farmer harvests as you: where a claim, spawn protection or a Ward Crystal stops you from breaking blocks, it stops too. A Collector leaves items that were just thrown by a player, items another mod marked as not to be moved by magnets, and companion items, cores and seeds.

## Whistle

The **Companion Whistle** calls your companions back to you. Use it, and every companion of yours that follows you (Follow or Fighter, standing, not on a lead) in your dimension jumps to you, wherever it is. Companions that sit, guard or work stay where you put them. Companions in another dimension or far away in unloaded chunks are not called; the action bar says how many. Sneak and use it to see a list of your companions and where they are. It only ever calls your own companions.

<Recipe id="draconicascension:crystal_companion/companion_whistle" fallbackText="The Companion Whistle recipe is switched off on this server." />

## Colours

Right-click your companion with any **dye** to colour its crystals (one dye is used). The colour stays when you pick it up, when it dies and when it regrows; the tooltip shows it. Sneak and right-click it with a dye to wash the colour off. Draconium and Chaos companions wear a collar band in their tier's colour, like the Wyvern and Draconic bands.

## Healing

- **Amethyst shards:** right-click a hurt companion with an amethyst shard: it heals 4 health and eats the shard.
- **Companion Charger:** a powered charger heals companions within 8 blocks one health every 5 seconds, and a companion standing on top of it every second, for a little power each.

## Death and regrowth

A companion that dies is never lost.

1. It shatters into crystal pieces and leaves a **Dormant Crystal Core** with everything about it: its name, tier, role and owner. The core never despawns, fire, lava and explosions can't hurt it (it floats up out of lava), and if it falls into the void it goes back to its owner, on their next login if they are away.
2. Throw the core into **water** with **glowstone dust** next to it (within 2 blocks). It uses up one glowstone dust and turns into a **Crystal Seed**.
3. Right-click a **Companion Charger** with the seed. With power (from a cable or a crystal binder) it regrows the same companion on top of the charger at full health, still yours. A Draconium companion takes 1M OP over 30 seconds by default. It needs two free blocks on top. Sneak and right-click the charger with an empty hand to take the seed back out.

<Recipe id="draconicascension:crystal_companion/companion_charger" fallbackText="The Companion Charger recipe is switched off on this server." />

## Tiers and upgrades

Every companion starts at **Draconium**. Each tier up it grows bigger, gets more crystals in its tier's colour, and gets stronger:

| Tier | Look | Size | Health | Bite | Work area | Pouch | Extra |
|---|---|---|---|---|---|---|---|
| Draconium | purple | 1x | 30 | 5 | 8 blocks | none | |
| Wyvern | magenta, gold-bronze bands | 1.15x | 40 | 7 | 10 blocks | 3 slots | its bite slows |
| Draconic | orange-gold | 1.3x | 55 | 10 | 12 blocks | 6 slots | its bite knocks back; last stand |
| Chaos | red, glowing cracks | 1.5x | 75 | 14 | 14 blocks | 9 slots | chaos damage through armour, knockback; last stand |

The bite and the work area grow from the server's settings (`damage` and `workRadius`); the table shows the defaults.

There are two ways to upgrade a companion one tier. It keeps its name, role, chest, pouch and owner either way.

- **In the Companion Charger:** right-click the charger with your picked-up companion (or its core, or its seed), then right-click it with the next tier's core: a **Wyvern Core**, an **Awakened Core** or a **Chaotic Core**. With power it regrows on top of the charger one tier up, for that tier's cost (4 times more each tier: 4M OP for Wyvern by default). A picked-up companion or a core waits in the charger until it has its core; a seed alone just regrows at its own tier. To let a picked-up companion out on top of a charger without upgrading it, sneak while you place it.
- **In a crafting table:** your picked-up companion, the next tier's core and four tier materials (Draconium Ingots for Wyvern, Awakened Draconium Ingots for Draconic, Large Chaos Fragments for Chaos). No power needed.

<Recipe id="draconicascension:crystal_companion/upgrade_wyvern" fallbackText="The upgrade recipes are switched off on this server." />

**Last stand:** a Draconic or Chaos companion survives one deadly blow a day: it stays at 1 health with a moment of strong resistance and a burst of light. Jade and the tooltip show when it is ready again. It does not save it from the void.

**Carry pouch:** a Wyvern or higher Farmer or Collector keeps what its chest can't take in a small pouch, and puts it into the chest as soon as there is room. The pouch stays with it when you pick it up. If it dies, the pouch's items drop where it fell, next to its core.

## Advancements

The Draconic Ascension advancement tree has a companion branch: your first companion, its first harvest, the first regrowth, each tier and the first last stand.

## One of each

Each companion has its own id, and the world keeps a list of every companion and where it is: out, picked up, a core or a seed. A copy of a companion's item, core or seed (from a duplication bug or creative) is refused while the companion is out, and an old copy is refused after the companion has moved on, so there is only ever one of each companion. Companions in unloaded chunks count towards the limit too.

The server sets how many one player may have out at once: 3 by default (`maxPerPlayer` in the `[crystalCompanion]` section of `config/draconicascension-server.toml`). The same section sets its bite damage (`damage`, 5 by default; a tamed wolf deals 4), the guard radius (`guardRadius`, 8 blocks), the Farmer and Collector's radius (`workRadius`, 8 blocks; higher tiers add to both), a switch to turn farming off (`farming`, on by default), and the charger's costs: `regrowEnergy` (1M OP for Draconium, 4 times more per tier), `regrowSeconds` (30) and `healEnergy` (1,000 OP per health point).

**For server admins:** `/da companion list <player>` lists a player's companions on the world's list, `/da companion clear <id>` frees the id of a companion that is lost for good (it is refused while its newest item, core or creature can be found), and `/da companion adopt` makes a companion restored from an old backup the real one again (the one you look at, or the nearest). The next holder of a cleared id takes over, and every older copy stays refused, so there are never two of one companion.
