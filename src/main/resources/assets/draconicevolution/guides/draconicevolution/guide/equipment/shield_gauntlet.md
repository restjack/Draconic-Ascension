---
navigation:
  title: "Shield Gauntlet"
  parent: equipment/index.md
  icon: draconicascension:draconic_shield_gauntlet
  position: 12
item_ids:
  - draconicascension:drake_shield_gauntlet
  - draconicascension:wyvern_shield_gauntlet
  - draconicascension:draconic_shield_gauntlet
  - draconicascension:chaotic_shield_gauntlet
  - draconicascension:chrono_burst_module
---

# Shield Gauntlet

An **area shield**. Wear it in a Curios hands slot, or hold it in your off hand. While it has energy, hostile mobs can't come inside a sphere around you, and arrows, fireballs and thrown things stop at its edge. You can also plant it as a base defence, and it takes falls and short lava dips for you. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Shield Gauntlet.

| Tier | Radius | Holds | Standby | Active |
|---|---|---|---|---|
| Drake | 2 blocks | 500k OP | 10 OP/t | 400 OP/t |
| Wyvern | 3 blocks | 2M OP | 20 OP/t | 1,000 OP/t |
| Draconic | 5 blocks | 8M OP | 40 OP/t | 2,500 OP/t |
| Chaotic | 8 blocks | 32M OP | 80 OP/t | 6,000 OP/t |

These are the default numbers; the server can change them, and the tooltip shows its own.

## How it works

- On standby it uses a little energy every tick and shows a faint dome in its tier colour. When something hits the shield or you, it turns active for 4 seconds: a brighter dome and much more energy. A small ring ripples on the dome where it was hit.
- With no energy there is no shield.
- Only one gauntlet works at a time: the highest tier that has charge.
- Other players and what they shoot pass through, unless the server turns on `worksInPvp`. Bosses (and Draconic's Chaos Guardian) pass through.
- An arrow or trident a player could pick up drops at the edge; other projectiles are gone, without exploding.
- It works both ways: shots fired from inside stop at the edge too (yours pass while **My shots pass** is on).
- **Explosions:** a blast outside breaks no blocks and hurts no one inside the dome, and a blast inside breaks nothing and hurts no one outside it. Each blast held costs energy (12.5k, 25k, 50k or 100k OP a point of blast power; TNT is 4, a creeper 3). A blast too big for the tier (over 3, 6, 10 or 20 power) breaks the shield and goes through: a Drake gauntlet holds a creeper but not TNT.
- The tooltip shows the charge and the shield's state: not worn, standby, active, off (no charge), broken, and "planted" while it is planted.

## Keys

All three are in Options, Controls, Key Binds, in the Draconic Ascension group.

- **Shield Gauntlet: knockback pulse** (G): the knockback pulse, while you wear a gauntlet.
- **Shield Gauntlet: open settings** (Alt+G): the settings screen, for the gauntlet you wear or hold. Right-clicking with a gauntlet in your main hand opens it too.
- **Shield Gauntlet: plant or pick up the dome** (Alt+P): the planted dome, while you wear a gauntlet.
- **Shield Gauntlet: chrono burst on the block you look at** (Alt+R): with a **Chrono Burst Module** fitted (use the module while you wear the gauntlet), speeds up the machine you look at, 4x for 10 seconds, then waits 30 seconds. It pays a Chrono Crystal's price from the gauntlet's charge and follows the Chrono Crystal's rules. Needs the Chrono Crystal feature.

## Settings

Each gauntlet keeps its own settings:

- **On:** switch the shield off to keep its charge. Off, it uses no energy and does nothing.
- **Size:** from 1 block up to the tier's radius. A smaller shield uses less energy (half the size, a quarter of the energy).
- **Reflect** (Draconic and Chaotic) and **who passes**: see Combat below.
- **Pulse on hit:** the knockback pulse goes off by itself when a hit wakes the shield.
- **Edge damage:** hostile mobs pushed out of the shield take a little damage, for some energy each. Team mates, pets, passive mobs and bosses are never hurt.
- **Your dome:** how you see your own dome: Normal, Faint or Hidden. Others still see it.
- **Ground ring:** the bright ring where the dome meets the ground. Off, the dome fades out toward the ground and leaves no circle, for everyone.
- **My shots pass:** your own arrows and thrown things, and your friends' if friends pass, go out through the shield. Off, they stop at the edge like everyone else's.

## Combat

- **Knockback pulse:** throws hostile and neutral mobs out of the shield. It also goes off by itself when a hit wakes the shield. Each pulse uses energy (25k, 50k, 150k or 400k OP), then waits 3 seconds.
- **Reflect** (Draconic and Chaotic): turn it on in the settings screen. With reflect on, arrows, fireballs, wither skulls, wind charges, snowballs and llama spit fly back at whoever shot them, for extra energy each (25k or 40k OP). Potions, eggs, ender pearls and a player's trident are only stopped.
- **Friends:** the settings screen picks who passes: team and pets, pets only, team only, or nobody. Team mates (FTB Teams, a scoreboard team or a `/rift party`) and their shots pass; tamed pets of you or your team are never pushed. You always pass your own shield.
- **Overload:** more hits than it takes in 2 seconds (5, 10, 20 or 40), or one very heavy hit (6, 12, 24 or 48 damage, a creeper blast for example), break the shield. It stays off for 12, 10, 8 or 6 seconds, shows as a faint grey dome, then comes back by itself.
- **Low power:** a warning plays once when the charge drops under 10%.

## Planted dome

Press the plant key (Alt+P) to leave the dome where you stand, as a base defence. Press it again to pick it up.

- While planted it guards the planted sphere, not you: mobs are kept out of it and projectiles stop at its edge, but a hit on you outside it is not its business.
- It uses half as much energy again as a dome around you (150%), from the gauntlet you still wear.
- It comes back to you by itself when you go more than 32 blocks away, change dimension, log out, die or take the gauntlet off. Nothing is placed in the world, and you have one planted dome at most.
- With the shield down (no charge, or broken) there is nothing to plant.
- It lasts 30 seconds (a Drake one 15), then comes back to you by itself. A ring around the anchor shrinks as its time runs out, and the action bar counts down. Then wait 10 seconds before planting again.
- It keeps mobs inside until it ends, as well as hostile mobs outside. You and your friends walk through.

## Falls and lava

While the shield is up and you are inside it:

- **Falls:** it takes fall damage for you, for 20,000 OP a point (2 points = one heart). Short of energy, it takes what it can pay for and you take the rest.
- **Lava and fire:** it takes lava and fire damage for 2,000 OP a tick, for up to 5 seconds a contact. Then it runs out (the action bar says so) until you have been out of the heat for 3 seconds.
- Neither counts as a hit: they don't wake the shield or break it.

## Charging

The gauntlet keeps its own charge. Nothing can take energy out of it; only the shield spends it.

- **Rift charging:** a worn gauntlet (Curios slot or off hand) is charged by a Rift Charger like any other worn item: on its pad, in its area, or anywhere through a paired Link Card. See [Rift Charger](../energy_network/rift_charger.md).
- **Draconic armor:** once a second it tops itself up from a worn Draconic Evolution chestpiece, leaving the chestpiece at least 25% of its charge so its own shield and flight keep power.
- **An Energy Core:** link the core's crystals to a Rift Charger with the Crystal Binder (or put its power on a Rift channel the charger draws from). The charger then charges the gauntlet as above.
- **Any charger:** Draconic's Draconium Capacitor (with Charge Curios or Charge Held Items on), the Energy Transfuser, a Rift Charger's item slots, or any FE charger.
- Fusing it to the next tier keeps its charge.

Server owners: every number on this page is in `[shieldGauntlet]` in `config/draconicascension-server.toml`. Your own dome and other players' domes can each be made Faint or Hidden on your computer: Mods, Draconic Ascension, Config, or `ownDome` and `otherDomes` in `[shieldGauntlet]` of `config/draconicascension-client.toml`.

## Recipes

The Drake Shield Gauntlet is fused from a vanilla Shield with a Draconium Core, two Draconium Ingots and a Netherite Ingot; each tier above is fused from the one below.

<Recipe id="draconicascension:shield_gauntlet/drake_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/wyvern_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/draconic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:shield_gauntlet/chaotic_shield_gauntlet" fallbackText="This recipe is switched off on this server." />
