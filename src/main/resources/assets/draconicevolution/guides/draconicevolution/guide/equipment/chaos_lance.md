---
navigation:
  title: "Chaos Lance"
  parent: equipment/index.md
  icon: draconicascension:draconic_chaos_lance
  position: 10
item_ids:
  - draconicascension:drake_chaos_lance
  - draconicascension:wyvern_chaos_lance
  - draconicascension:draconic_chaos_lance
  - draconicascension:chaotic_chaos_lance
  - draconicascension:creative_chaos_lance
---

# Chaos Lance

A hand-held **beam weapon**. Right-click to fire: a crystal beam in the tier colour hits what you look at, at once. Each shot uses energy stored in the lance. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Chaos Lance. Higher tiers hit harder, reach farther and pierce more targets, and each shot costs more.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature chaosLance on` (ops), or set `chaosLance = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | Damage | Range | Targets in a line | Energy a shot | Holds |
|---|---|---|---|---|---|
| Drake | 8 | 16 blocks | 1 | 4,000 OP | 400,000 OP |
| Wyvern | 12 | 24 blocks | 2 | 16,000 OP | 1.6M OP |
| Draconic | 18 | 32 blocks | 3 | 64,000 OP | 6.4M OP |
| Chaotic | 28 | 48 blocks | 4 | 256,000 OP | 25.6M OP |

A full lance holds 100 shots at every tier.

## Firing

- The beam goes straight where you look and stops at the first solid block or at the tier's range. It never breaks or changes blocks.
- It hits the first living thing on its line, then goes on through to the next ones, up to the tier's number of targets, nearest first.
- After a shot you wait **1 second** before the next one (the hotbar slot shows it). The wait is yours, not the lance's: swapping lances doesn't skip it.
- Every shot costs its energy, hit or miss. With too little charge it gives a soft click and says so on the action bar. In creative mode it is free.

## Who it leaves alone

The beam never hurts you, your team, your mount or armour stands, and by default it passes through **other players**. Server owners can let it hit players where PvP and teams allow (`hitPlayers` in `[chaosLance]`). The thing you aim at, the first one on the line, is always hit, like a sword's target. Further along the line the beam leaves alone pets, villagers and mobs with a name tag, as the [Scythe](scythe.md)'s sweep does.

## Creative Chaos Lance

For creative mode, tests, showcases and map makers: in the creative tab only, and no recipe makes it. It fires like the other lances, with its own numbers:

- **40 damage, 64 blocks, up to 8 targets** in a line (never less than the Chaotic lance).
- It **needs no energy**, in survival too, and has no charge or charge bar.
- **No wait** between shots by default.
- Its beam, sparks and crystal are white.

Server owners: its numbers are in `[chaosLance.creative]` in `config/draconicascension-server.toml` (`damage`, `range`, `pierce`, `cooldownTicks`).

## Charging

The lance only takes energy in; it never powers anything else. Charge it on a [Rift Charger](../energy_network/rift_charger.md): stand on its pad, stand in its area, or carry a paired Link Card. Any Draconic charger or other charger (OP or RF) works too. It fills in about 5 seconds when the charger can give that much. The charge bar under the item shows how full it is, and the tooltip shows the charge, the damage, the range and the cost.

## Good to know

- Server owners: damage, range, targets, energy a shot, how much it holds, the wait between shots and `hitPlayers` are in `[chaosLance]` in `config/draconicascension-server.toml`; players see the server's numbers.
- Fusing a lance to the next tier keeps its charge.

## Recipes

The Drake Chaos Lance is crafted from Draconium, a Draconium Core, an End Crystal and a Blaze Rod. Each tier above is fused from the one below: a Wyvern Core, a Wyvern Energy Core and two End Crystals; an Awakened Core, a Draconic Energy Core, a Nether Star and an End Crystal; a Chaotic Core, a Chaotic Energy Core and two Large Chaos Fragments.

<Recipe id="draconicascension:chaos_lance/drake_chaos_lance" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chaos_lance/wyvern_chaos_lance" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chaos_lance/draconic_chaos_lance" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chaos_lance/chaotic_chaos_lance" fallbackText="This recipe is switched off on this server." />
