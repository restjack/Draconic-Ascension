---
navigation:
  title: "Shield Gauntlet"
  parent: equipment/index.md
  icon: draconicascension:draconic_shield_gauntlet
  position: 12
item_ids:
  - draconicascension:wyvern_shield_gauntlet
  - draconicascension:draconic_shield_gauntlet
  - draconicascension:chaotic_shield_gauntlet
---

# Shield Gauntlet

An **area shield**. Wear it in a Curios hands slot, or hold it in your off hand. While it has energy, hostile mobs can't come inside a sphere around you, and arrows, fireballs and thrown things stop at its edge. It comes in three tiers: the Wyvern, Draconic and Chaotic Shield Gauntlet, with a radius of 3, 5 and 8 blocks.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature shieldGauntlet on` (ops), or set `shieldGauntlet = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

- On standby it uses a little energy every tick and shows a faint dome. When something hits the shield or you, it turns active for 4 seconds: a brighter dome and much more energy.
- With no energy there is no shield.
- Only one gauntlet works at a time: the highest tier that has charge.
- Other players and what they shoot pass through, unless the server turns on `worksInPvp`. Bosses pass through.
- An arrow or trident a player could pick up drops at the edge; other projectiles are gone, without exploding.
- Charge it on a Rift Charger or in any charger. Fusing it to the next tier keeps its charge.
- Server owners: radius, energy, active time, PvP and the block list are in `[shieldGauntlet]` in `config/draconicascension-server.toml`.

## Recipes

The Wyvern Shield Gauntlet is fused from a vanilla Shield; each tier above is fused from the one below.

<Recipe id="draconicascension:shield_gauntlet/wyvern_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/draconic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/chaotic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
