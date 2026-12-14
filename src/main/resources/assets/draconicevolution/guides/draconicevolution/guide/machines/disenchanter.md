---
navigation:
  title: "Disenchanter Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_disenchanter
  position: 25
item_ids:
  - draconicascension:wyvern_disenchanter
  - draconicascension:draconic_disenchanter
  - draconicascension:chaotic_disenchanter
---

# Disenchanter Tiers

A **Disenchanter** takes enchantments off the item in its slot: the one you pick, or all of them. Each enchantment goes onto its own enchanted book, made from a plain book in its book slot. It works with any enchantment, from vanilla, datapacks or other mods. It comes in three tiers: the Wyvern, Draconic and Chaotic Disenchanter.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature disenchanter on` (ops), or set `disenchanter = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | What it does to the item | Holds | Auto: one press every |
|---|---|---|---|
| Wyvern | Wears it down a tenth of its durability for each enchantment it takes (never breaks it: one point is always left) | 1M OP | 2 seconds |
| Draconic | Leaves it as it was | 4M OP | 1 second |
| Chaotic | Leaves it as it was and sets its anvil repair cost back to 0 | 16M OP | half a second |

## Using it

1. Put an enchanted item or an enchanted book in the **In** slot, and plain books in the **Books** slot.
2. Pick **All** or one enchantment in **Pull which**. The list greys the ones that stay on, with the reason.
3. Pick a mode on the pill under the card, and press the button. The card shows the books it uses and what it costs.

The pick and the mode stay for the next items.

## Modes

- **Pull** takes the whole enchantment onto its own book: Sharpness V becomes a Sharpness V book.
- **Split level** takes one level onto a level I book and leaves the rest: Sharpness V becomes Sharpness IV on the item plus a Sharpness I book. An enchantment at level I can't be split: use Pull.
- **Drop level** takes one level off with no book and gives XP back: 5 XP for each point of the level it drops. It costs nothing. The XP goes to the player who pressed the button; with Auto it comes out as XP orbs on top of the block (with the liquid XP cost, see below, into the XP tank first).

**Enchanted books** can go in too. Pull splits a book into one book for each enchantment on it, one plain book each. Split level and Drop level work on a book's levels. A book left with nothing turns back into a plain book.

## What a press costs

Each enchantment it takes is worth **points**: its level times its rarity (1 for common ones up to 8 for very rare ones). Sharpness V is 5 points, Mending I is 4. Split level counts the one level it takes. The server picks what a point costs:

- **Energy** (the default): 20,000 OP a point, from the block's store. Energy goes in from cables, crystals and Rift Crystals (OP or RF).
- **XP levels**: 1 level a point, rounded up for the whole press, from the player who presses the button (creative players pay nothing). Auto waits for a player, except for Drop level, which costs nothing.
- **Liquid XP**: the XP those levels hold counted from level 0 (5 levels: 55 XP; 20 mB a point). It comes from the block's own **XP tank** (30,000 XP), then from **Rift Tanks** right next to it ([Rift Tank](rift_tank.md)). Auto works.

The tier tooltip, the card and the Info window show the server's numbers.

### Liquid XP

- Pipes fill the XP tank with any mod's liquid XP (fluids in the `c:experience` tag), and can pump it out again.
- **Store** and **Take** in Settings move your own XP into the XP tank (up to its room) and back out: click for 1 level, Shift-click for 10, Ctrl-click for all of it. Only the owner or their team. Works with every cost type.
- A **Rift Tank** next to it gives XP from its channel on the tank's side that faces the Disenchanter, when that side is set **Out** or **Both**. Rift Tanks keep XP as points, so this works with no liquid XP mod: store XP into the tank from its screen. A tank away from its home dimension pays its usual energy for it.
- With the liquid XP cost, **Drop level** puts its XP back into the XP tank, then into a Rift Tank next to it on a side set **In** or **Both**, while there is room. Only what does not fit goes to the player, or out as orbs.
- The card's tooltip shows the liquid XP it can reach. Breaking the block lets its XP tank out as XP orbs.

## What stays on

**The server** decides first: curses stay on, and so do levels above an enchantment's normal max (Sharpness X), unless the server allows them. The server can also keep a list of enchantments that may be taken (allow) or never taken (deny).

**The block's own filter** (in **Settings**, for the owner) comes after the server's rules:

- **Skip curses**: curses stay on the item, even when the server lets them be pulled.
- **Keep the picked one**: puts the enchantment picked in Pull which on the block's keep list. A kept enchantment is never pulled, split or dropped here, by a press or by Auto. Pick it again and switch Keep off to take it off the list; **Clear** empties the list.

The filter is saved on the block.

## Automation

- **Auto** (a side button, off by default) presses by itself from each item that comes in, then moves the item on to the **Out** slot. An item with nothing it may take moves on too, so nothing blocks the input.
- Pipes and hoppers put plain books into the book slot, and items into the item slot (only while Auto is on), and take from the Out slot and the six book outputs. The **Sides** button sets each side In, Out, Both or Off; every side is Both until you change it.
- The **Control** tab (redstone) sets when it works: always, with a signal, without one, or never. While it is stopped nothing is taken off or moved on; it still takes in energy.
- **Feed Enchanter** (in Settings, off by default) hands the books it makes to a [Draconic Enchanter](draconic_enchanter.md) right next to it, which learns them into its library, so it can then put those levels on items with no XP. A book that teaches the Enchanter nothing new (a curse, or a level it already knows) stays in the book outputs for pipes. Both blocks must belong to one player or team.

## Computers

With CC: Tweaked, a computer next to it (or on a wired modem) sees a `disenchanter` peripheral. It reads the state, energy, the XP tank, the slots, the enchantments on the item and which ones it may take, the mode, the pick, Auto, what the next press costs, the filter and the Control. It can set the mode, the pick, Auto, the filter and the Control, but only on a block a player owns. It never presses the button itself: Auto does that.

## Good to know

- Server owners: everything above is in `[disenchanter]` in `config/draconicascension-server.toml`: the cost type (`energy`, `xp` or `liquid_xp`) and its numbers, the XP tank, the Wyvern wear, curses, over-max levels, the allow and deny lists, the modes and books, and each tier's store, input and Auto pace. Players see the server's numbers.
- Only the owner, their team or an op can press its button or change its settings. Breaking it drops its items; its stored energy is lost.
- Jade shows its state, mode, pick, plain books, its energy or its XP tank, and Feed Enchanter when it is on.

## Recipes

The Wyvern Disenchanter is fused from Draconic Evolution's Disenchanter with Wyvern Cores, Draconium Blocks, bookshelves and grindstones. Each tier above is fused from the one below: Awakened Cores with Awakened Draconium Blocks and amethyst blocks, then Chaotic Cores with Large Chaos Fragments and an anvil.

<Recipe id="draconicascension:disenchanter/wyvern_disenchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:disenchanter/draconic_disenchanter" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:disenchanter/chaotic_disenchanter" fallbackText="This recipe is switched off on this server." />
