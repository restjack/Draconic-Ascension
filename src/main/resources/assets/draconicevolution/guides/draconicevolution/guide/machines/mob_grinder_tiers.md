---
navigation:
  title: "Mob Grinder Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_mob_grinder
  position: 1
item_ids:
  - draconicascension:wyvern_mob_grinder
  - draconicascension:draconic_mob_grinder
  - draconicascension:chaotic_mob_grinder
  - draconicascension:creative_mob_grinder
---

# Mob Grinder Tiers

Three stronger versions of the [Mob Grinder](grinder.md). Draconic Evolution's own Mob Grinder is the Drake step: the Wyvern tier is fused from it. They work the same way: the kill zone is in front of the face, the filter picks what to kill, drops go into touching inventories and XP goes into a tank. Each tier has a bigger zone, gives Looting, strikes faster and holds far more XP.

| Tier | Largest zone | Looting | Kills a second | XP tank | OP per health point |
|---|---|---|---|---|---|
| Drake: Draconic Evolution's Mob Grinder | 7x7x7 | weapon only | 4 | 8,192 | 80 |
| Wyvern | 11x11x11 | II | 5 | 50,000 | 100 |
| Draconic | 15x15x15 | III | 13.3 | 250,000 | 160 |
| Chaotic | 21x21x21 | V | 40 | 1,500,000 | 256 |

Kills a second is the most it can do: Wyvern strikes every 4 ticks and hits 1 mob, Draconic every 3 ticks and hits 2, Chaotic every 2 ticks and hits 4.

## Zone

The **Zone** button swaps the filter for the zone page. The zone sits in front of the face: at offset 0 it touches the face. Set a radius and an offset on each axis (X, Y, Z), as on the Rift Magnet and Field Crystal; the largest zone is the tier's (11, 15 or 21 across), and the offset goes up to 5, 7 or 10 blocks either way. **Reset** goes back to the largest zone. The outline shows only with **Show area** on.

## Drops

With **Collect drops** on, drops near the zone go into inventories touching the grinder. The **Sides** button picks which sides it puts them into; all six are on at first.

## Looting

Every kill gets the tier's Looting, even with no weapon. A weapon in the weapon slot adds its other enchantments; if its own Looting is higher, that level is used instead (they do not add up). The weapon wears but never breaks.

## Power

A kill costs the OP per health point times the mob's health (at least 5 points), so a zombie costs 2,000 / 3,200 / 5,120 OP. At full speed on zombies that is about 500 / 2,100 / 10,000 OP/t; bigger mobs cost more. It holds 4M / 16M / 64M OP, takes in up to 512k / 2M / 8M OP/t, and only runs with at least 50 points' worth stored. Power it with cables, a charged capacitor in its **Battery** slot (it is drained into the grinder), **Crystal Binder** links from Draconic's relay, wireless or I/O crystals (up to 4, like the Rift Magnet), or a **Rift channel** (the channel button: pick one from the list, right-click for none).

## XP

XP orbs near the zone go into the tank. **XP tank**: Take or Store levels in the screen (Click 1 level, Shift 10, Ctrl all), or pump it out as liquid XP (any liquid XP from another mod, 20 mB a point). A comparator reads how full the XP tank is.

## Owner

The player who places one owns it. Only the owner, their team or an op may change its zone, area, item and XP toggles, drop sides, Rift channel, mob filter or redstone switch, or take or store XP; anyone can still use its slots. One placed by a machine, or from before 1.8.0, belongs to the first player who changes a setting.

## Upgrades

Each tier is made by fusion from the tier below. Wyvern starts from Draconic's own Mob Grinder: its stored XP, filter, OP, weapon and power item go into the new grinder (its tooltip shows the XP). The Wyvern tank holds 50,000 points, so all of Draconic's 8,192 fits; if a server sets a smaller tank, XP above it is lost. From Wyvern up, the filter, settings (zone, sides, channel), OP and XP go with it, and also stay on the item when it is broken.

## Creative Mob Grinder

Creative tab only; no recipe makes it. It runs with no power, with the Chaotic zone, Looting and speed.

<Recipe id="draconicascension:grinder/wyvern_mob_grinder" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:grinder/draconic_mob_grinder" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:grinder/chaotic_mob_grinder" fallbackText="This recipe is switched off on this server." />

Server owners: every number is in `[mobGrinder]` in `config/draconicascension-server.toml`; players see the server's numbers. Draconic's player switch and blacklist for the grinder apply to these too.
