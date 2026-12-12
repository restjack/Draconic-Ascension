---
navigation:
  title: "Enchanter Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_enchanter
  position: 8
item_ids:
  - draconicascension:wyvern_enchanter
  - draconicascension:draconic_enchanter
  - draconicascension:chaotic_enchanter
---

# Enchanter Tiers

The **Enchanter** (Wyvern, Draconic and Chaotic) puts the exact enchantment and level you pick on an item, for energy and XP. No random table. The higher tiers go past the vanilla max level. It also merges enchanted books into an item past the anvil's limit, and never says "too expensive". It pairs with Draconic's Disenchanter, which pulls enchantments off onto books.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature enchanter on` (ops), or set `enchanter = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | Highest level | Holds | Takes in |
|---|---|---|---|
| Wyvern Enchanter | the vanilla max (Sharpness V) | 16M OP | 64k OP/t |
| Draconic Enchanter | one above (Sharpness VI) | 128M OP | 512k OP/t |
| Chaotic Enchanter | two above (Sharpness VII) | 1G OP | 4M OP/t |

## Making one

Fusion: the Wyvern Enchanter from an Enchanting Table, the Draconic one from the Wyvern one, the Chaotic one from the Draconic one. It keeps its stored OP.

<Recipe id="draconicascension:enchanter/wyvern_enchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:enchanter/draconic_enchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:enchanter/chaotic_enchanter" fallbackText="This recipe is switched off on this server." />

## Enchanting

Right-click the Enchanter to open its screen, and put the item in the **Item** slot. A plain book works too: it becomes an enchanted book.

- The **Enchantment** row picks from what this item can take: the item's own enchantments list. Click **<** and **>** to step, or click the name for a list with a search box (type part of a name or a mod's name). Ones that can't be raised here are grey, with the reason: one clashes with an enchantment already on the item (Sharpness and Smite, Protection and Fire Protection ...), is at this tier's top level, is kept at its vanilla max, or is a treasure enchantment. Hold the mouse on one to see what it does, its vanilla max, its rarity, the cost of each level here and the mod it comes from.
- The **Level** row goes from one above the item's level up to the tier's cap. Click **-** and **+**.
- The **Price** card shows the cost in OP and XP, your XP, and what merging the book would do.
- Press **Enchant**.

The OP comes from the Enchanter's buffer (cables, or a charged capacitor in the **Battery** slot). The XP comes from the player who presses the button, as points, so it costs the same at any level; players in creative mode pay no XP.

## The price

Every level the item gains costs that level times the enchantment's weight (its anvil cost, 1 for common ones up to 8 for rare ones). Levels above the vanilla max cost far more: four times for the first one, sixteen times for the next. With the default numbers:

| On a sword | OP | XP points |
|---|---|---|
| Sharpness I to V | 3.75M | 300 |
| Sharpness V to VI (Draconic) | 6M | 480 |
| Sharpness VI to VII (Chaotic) | 28M | 2,240 |

## Merging books

Put an enchanted book in the **Book** slot and press **Merge book**. As at the anvil, two equal levels make one more and different levels give the higher one, but only up to the tier's cap. There is no "too expensive". An enchantment the item can't take, or one that clashes, is left out. The book is used up. A merge costs half of what enchanting the same levels costs.

## What stays at vanilla

- **Fortune, Looting, Luck of the Sea, Mending and Quick Charge** never go above their vanilla max.
- One-level enchantments (Silk Touch, Infinity ...) stay at I.
- **Treasure** enchantments (Mending, Frost Walker, Soul Speed ...) can't be picked, and a merge keeps them at their vanilla max. Curses are never offered.

Server owners: everything is in `[enchanter]` in `config/draconicascension-server.toml`: the levels above max per tier, the OP and XP of a cost unit, the factor above vanilla, the merge percent, `allowTreasure`, `raiseSingleLevel` and `blockedEnchantments`. Players see the server's numbers.

## Who may use it

The player who placed it, their team, or an op. Only they can put items in or take them out. Broken, the items inside drop and the OP stays on the Enchanter.
