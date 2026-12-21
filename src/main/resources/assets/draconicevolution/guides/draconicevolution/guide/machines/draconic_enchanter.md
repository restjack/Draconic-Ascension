---
navigation:
  title: "Enchanter Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_enchanter
  position: 8
item_ids:
  - draconicascension:drake_enchanter
  - draconicascension:wyvern_enchanter
  - draconicascension:draconic_enchanter
  - draconicascension:chaotic_enchanter
---

# Enchanter Tiers

The **Enchanter** (Drake, Wyvern, Draconic and Chaotic) puts the exact enchantment and level you pick on an item, for energy and XP. No random table. The higher tiers go past the vanilla max level. It also merges enchanted books into an item past the anvil's limit, and never says "too expensive". It pairs with Draconic's Disenchanter, which pulls enchantments off onto books.

| Tier | Highest level | Holds | Takes in |
|---|---|---|---|
| Drake Enchanter | the vanilla max; at most 3 enchantments on an item; can't learn books | 4M OP | 16k OP/t |
| Wyvern Enchanter | the vanilla max (Sharpness V) | 16M OP | 64k OP/t |
| Draconic Enchanter | one above (Sharpness VI) | 128M OP | 512k OP/t |
| Chaotic Enchanter | two above (Sharpness VII) | 1G OP | 4M OP/t |

## Making one

Fusion: the Drake Enchanter from an Enchanting Table with a Draconium Core, two Draconium Ingots, two Bookshelves and a Lapis Block; the Wyvern one from the Drake one, the Draconic one from the Wyvern one, the Chaotic one from the Draconic one. It keeps its stored OP.

<Recipe id="draconicascension:enchanter/drake_enchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:enchanter/wyvern_enchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:enchanter/draconic_enchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:enchanter/chaotic_enchanter" fallbackText="This recipe is switched off on this server." />

## Enchanting

Right-click the Enchanter to open its screen, and put the item in the **Item** slot. A plain book works too: it becomes an enchanted book.

- The **Enchantment** row picks from what this item can take: the item's own enchantments list. Click the left and right arrows to step, or click the name for a list with a search box (type part of a name or a mod's name). Ones that can't be raised here are grey, with the reason: one clashes with an enchantment already on the item (Sharpness and Smite, Protection and Fire Protection ...), is at this tier's top level, is kept at its vanilla max, is a treasure enchantment, or (Drake) the item already has 3 enchantments. Hold the mouse on one to see what it does, its vanilla max, its rarity, the cost of each level here and the mod it comes from.
- The **Level** row goes from one above the item's level up to the tier's cap. Click **-** and **+**.
- The **Price** card shows the cost in OP and XP, your XP, and what merging the book would do.
- Press **Enchant**.

The XP comes from the player who presses the button, as points, so it costs the same at any level; players in creative mode pay no XP. It is taken at once. The OP is paid **over time** from the Enchanter's buffer (cables, or a charged capacitor in the **Battery** slot): the **Progress** bar fills as the energy arrives, and the item changes when it is paid, so a step may cost more than the buffer holds. While it works its slots are locked. **Cancel** stops the job: the OP paid so far goes back into the buffer and the XP back to you.

## The price

Each level is paid once. The step to level L costs 4M OP times the enchantment's rarity (its anvil cost, 1 for common ones up to 8 for rare ones) times L times L. The XP of that step is 20 points times the rarity times L. Levels above the vanilla max cost far more: four times for the first one, sixteen times for the next. Each other enchantment already on the item adds 25% to both (the work cost). With the default numbers, on a sword with nothing else on it:

| On a sword | OP | XP points |
|---|---|---|
| Sharpness I | 4M | 20 |
| Sharpness I to V | 220M | 300 |
| Sharpness V to VI (Draconic) | 576M | 480 |
| Sharpness VI to VII (Chaotic) | 3.14G | 2,240 |

## The Drake Enchanter

The first tier, for early power. It goes up to the vanilla max, as the Wyvern one does, but:

- It adds **no new enchantment** to an item that already has **3** (curses count). Raising one already on the item still works, and a book merge leaves out the new ones past 3.
- It **can't learn books**, so it has no learned levels, no Auto and no job list. A Disenchanter's **Feed Enchanter** does nothing next to it.

The Wyvern Enchanter has neither limit.

## Learning books

Wyvern and up. Put an enchanted book in the **Book** slot and press **Learn book**: the Enchanter learns every enchantment on it, up to the book's level, and the book is used up. A higher book raises what it knows; two lower books don't add up. Levels it has learned cost **no XP** and 150% of the OP. The tier's cap still applies.

**Library** opens a list of every enchantment: learned ones lit with their level, the rest grey. **Fits item** shows only what the item in the slot can hold. Broken, the Enchanter keeps what it learned on its item ("Knows N enchantments") and the Fusion upgrade carries it over.

## Automation

The Enchanter can work on its own with what it has learned, so it never needs XP.

- **Job list** (in the Settings window): up to 8 jobs, each an enchantment and the level it should reach ("Sharpness V, Unbreaking III"), done in order. **Add** picks a learned enchantment; **-**, **+** and **x** change or remove a job. The window shows the price of the list for the item in the slot.
- **Auto** (off by default): each item in the **Item** slot gets every job on the list that fits it, each only up to the level the Enchanter has learned and the tier's cap, paid in OP alone. Then it goes to the **Output** slot. A job that doesn't fit (wrong item, a clash, already at that level, not learned) is skipped, and an item no job fits is passed on to the output, so nothing blocks the next one.
- **Sides:** with the side tab's Sides window, set each side to Off, In, Out or Both. Pipes and hoppers put items into the Item slot on In sides (only while Auto is on) and take them from the output on Out sides. Every side is Off until you set it.
- **Control:** the Control tab (Always on, With signal, Without signal, Always off). While it is off the Enchanter pays no job, Auto or your own, but still takes in energy.
- **Cancel** on an Auto job also turns Auto off.

## Merging books

Put an enchanted book in the **Book** slot and press **Merge book**. As at the anvil, two equal levels make one more and different levels give the higher one, but only up to the tier's cap. There is no "too expensive". An enchantment the item can't take, or one that clashes, is left out. The book is used up. A merge costs half of what enchanting the same levels costs.

## What stays at vanilla

- **Fortune, Looting, Luck of the Sea, Mending and Quick Charge** never go above their vanilla max.
- One-level enchantments (Silk Touch, Infinity ...) stay at I.
- **Treasure** enchantments (Mending, Frost Walker, Soul Speed ...) can't be picked, and a merge keeps them at their vanilla max. Curses are never offered.

Server owners: everything is in `[enchanter]` in `config/draconicascension-server.toml`: per tier the levels above max, the price (`costPercent`), the most enchantments on an item (`maxEnchantments`) and book learning (`learnBooks`); `baseOP`, `xpPerUnit`, the factor above vanilla (`steepFactor`), `mergeCostPercent`, `workCostPercent`, `learnedOpPercent`, `allowTreasure`, `raiseSingleLevel` and `blockedEnchantments`. Players see the server's numbers.

## Who may use it

The player who placed it, their team, or an op. Only they can put items in or take them out by hand. Broken, the items inside drop and the OP and the learned enchantments stay on the Enchanter. A job still running when it breaks gives its paid OP back to the stored OP and drops its XP as orbs.
