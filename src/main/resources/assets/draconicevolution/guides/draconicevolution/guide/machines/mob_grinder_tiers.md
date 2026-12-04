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
---

# Mob Grinder Tiers

Three stronger versions of the [Mob Grinder](grinder.md). They work the same way: the kill zone is in front of the face, the filter picks what to kill, drops go into touching inventories and XP goes into a tank. Each tier has a bigger zone, gives Looting, strikes faster and holds far more XP.

| Tier | Largest zone | Looting | Kills a second | XP tank | OP per health point |
|---|---|---|---|---|---|
| Mob Grinder (Draconic) | 7x7x7 | weapon only | 4 | 8,192 | 80 |
| Wyvern | 11x11x11 | II | 5 | 50,000 | 100 |
| Draconic | 15x15x15 | III | 13.3 | 250,000 | 160 |
| Chaotic | 21x21x21 | V | 40 | 1,500,000 | 256 |

Kills a second is the most it can do: Wyvern strikes every 4 ticks and hits 1 mob, Draconic every 3 ticks and hits 2, Chaotic every 2 ticks and hits 4.

## Looting

Every kill gets the tier's Looting, even with no weapon. A weapon in the weapon slot adds its other enchantments; if its own Looting is higher, that level is used instead (they do not add up). The weapon wears but never breaks.

## Power

A kill costs the OP per health point times the mob's health (at least 5 points), so a zombie costs 2,000 / 3,200 / 5,120 OP. It holds 4M / 16M / 64M OP, takes in up to 512k / 2M / 8M OP/t, and only runs with at least 50 points' worth stored. Power it with cables or a charged capacitor in its power slot.

## XP

XP orbs near the zone go into the tank. Take or store levels in the screen (1 level, Shift 10, Ctrl all), or pump it out as liquid XP (any liquid XP from another mod, 20 mB a point). A comparator reads how full the tank is.

## Owner

The player who places one owns it. Only the owner, their team or an op may change its zone, area, item and XP toggles, mob filter or redstone switch, or take or store XP; anyone can still use its slots. One placed by a machine, or from before 1.8.0, belongs to the first player who changes a setting.

## Upgrades

Each tier is made by fusion from the tier below. Wyvern starts from Draconic's own Mob Grinder: its stored XP, filter, OP, weapon and power item go into the new grinder (its tooltip shows the XP). The Wyvern tank holds 50,000 points, so all of Draconic's 8,192 fits; if a server sets a smaller tank, XP above it is lost. From Wyvern up, the filter, settings, OP and XP go with it, and also stay on the item when it is broken.

<Recipe id="draconicascension:grinder/wyvern_mob_grinder" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:grinder/draconic_mob_grinder" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:grinder/chaotic_mob_grinder" fallbackText="This recipe is switched off on this server." />

Server owners: every number is in `serverconfig/draconicascension-grinder.toml` inside the world folder; players see the server's numbers. Draconic's player switch and blacklist for the grinder apply to these too.
