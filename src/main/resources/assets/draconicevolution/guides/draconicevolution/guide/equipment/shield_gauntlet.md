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

## Combat

- **Knockback pulse:** press the Shield pulse key (G by default) to throw mobs out of the shield. It also goes off by itself when a hit wakes the shield. Each pulse uses energy, then waits a few seconds.
- **Reflect** (Draconic and Chaotic): sneak and press the Shield options key (Alt+G by default) to turn it on. Arrows, fireballs and snowballs then fly back at whoever shot them, for extra energy each. Potions, eggs, ender pearls and a player's trident are only stopped.
- **Friends:** the Shield options key (Alt+G) picks who passes: team and pets, pets only, team only, or nobody. Team mates (FTB Teams, a scoreboard team or a `/rift party`) and their shots pass; tamed pets of you or your team are never pushed. You always pass your own shield.
- **Overload:** too many hits in a short time, or one very heavy hit (a creeper blast), break the shield. It stays off for a few seconds, then comes back by itself.
- **Low power:** a warning plays once when the charge drops under 10%.
- Server owners: radius, energy, active time, PvP, the block list, reflect, the pulse, overload, the warning and the friends defaults are in `[shieldGauntlet]` in `config/draconicascension-server.toml`.

## Recipes

The Wyvern Shield Gauntlet is fused from a vanilla Shield; each tier above is fused from the one below.

<Recipe id="draconicascension:shield_gauntlet/wyvern_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/draconic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/chaotic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
