# Draconic Enchanter (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `enchanter`, **on** by
default (new in #422). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/draconic_enchanter.md` (title "Enchanter Tiers").
Numbers are the defaults in `[enchanter]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Draconic Enchanter**, in four tiers (Drake, Wyvern, Draconic and Chaotic). Put an item in, pick the
exact enchantment and level it can take, and pay energy and XP. No random table, no lapis. It also merges enchanted
books into an item past the anvil's limit, with no "too expensive".

| Tier | Highest level | Buffer | Input |
|---|---|---|---|
| Drake (#602) | the vanilla max; adds no new enchantment to an item that has 3; can't learn books (no Auto) | 4M OP | 16k OP/t |
| Wyvern | the vanilla max (Sharpness V) | 16M OP | 64k OP/t |
| Draconic | one above (Sharpness VI) | 128M OP | 512k OP/t |
| Chaotic | two above (Sharpness VII) | 1G OP | 4M OP/t |

- **Pick:** only enchantments the item supports (the game's own lists) and that don't clash with one already on it.
  A plain book works too and becomes an enchanted book.
- **List (#433):** click the enchantment's name for a drop-down list with a search box (name, id or mod). Ones the
  item can hold but that can't be raised here are grey, with the reason (clashes, at the top level, kept at the
  vanilla max, treasure off). The tooltip on each says what it does, its vanilla max, rarity (anvil cost 1 to 8), the
  cost of each level on this tier and the mod it comes from. Modded enchantments use the common
  `enchantment.<mod>.<id>.desc` text when their mod gives one.
- **Level:** from one above the item's level up to the tier's cap.
- **Price (#434):** the step to level L costs `baseOP` (4M) x the enchantment's anvil cost (1 common to 8 rare) x L x
  L, and 20 XP points (`xpPerUnit`) x the anvil cost x L. Each level above the vanilla max costs four times more again
  (`steepFactor`). Each other enchantment on the item adds 25% (`workCostPercent`). Sharpness I: 4M OP and 20 XP; I to
  V: 220M and 300; V to VI: 576M and 480; VI to VII: 3.14G and 2,240.
- **XP:** taken at once as points from the player who presses the button, so the price is the same at any level.
  Creative players pay none.
- **Pay over time:** the OP is paid from the buffer as it arrives; the item changes when it is paid, so a step may
  cost more than the buffer holds. The slots are locked while it works. **Cancel** gives the OP back to the buffer and
  the XP back to the player.
- **Learn book:** an enchanted book in the Book slot teaches the Enchanter every enchantment on it up to the book's
  level (curses left out); the book is used up. Learned levels cost no XP and 150% of the OP (`learnedOpPercent`); the
  tier's cap still applies. The **Library** list shows what it knows. Kept on the broken block ("Knows N
  enchantments") and through the Fusion upgrade.
- **Merge:** an enchanted book in the Book slot. Two equal levels make the next one, different levels give the higher,
  up to the tier's cap. Enchantments the item can't take or that clash are left out. Half the enchant price
  (`mergeCostPercent` = 50). The book is used up.
- **Power:** OP or RF in from any side, or a charged capacitor in the Battery slot.
- **Jade:** stored energy, the tier's cap, "Auto: On" with the number of jobs while Auto is on, the Control mode when
  it is not Always on; with details, the owner.

## Automation (#435)

- **Job list** (Settings window): up to 8 jobs, each an enchantment and the level it should reach, done in order.
  **Add** offers learned enchantments only. The window shows the list's price for the item in the slot.
- **Auto** (off by default): each item in the Item slot gets every job that fits it, each only up to the learned level
  and the tier's cap, so it is paid in OP alone, never XP. Then it goes to the **Output** slot. Jobs that don't fit
  (wrong item, a clash, already at that level, not learned) are skipped; an item no job fits is passed on.
- **Sides:** the shared 3D Sides window, Off / In / Out / Both per side, every side Off until set (also in old saves).
  In: pipes and hoppers put items into the Item slot, only while Auto is on. Out: they take from the output.
- **Control tab** (Always on by default): while it says off, no job is paid, Auto or by hand; energy still comes in.
- Cancel on an Auto job also turns Auto off.
- ComputerCraft: `getAuto` and `getJobList`; `getItems` includes the output slot.

## Rules

- Fortune, Looting, Luck of the Sea, Mending and Quick Charge stay at their vanilla max (`blockedEnchantments`; `mod:*`
  blocks a whole mod).
- One-level enchantments (Silk Touch, Infinity) stay at I unless `raiseSingleLevel = true`.
- Treasure enchantments are not offered unless `allowTreasure = true`; a merge keeps them at their vanilla max. Curses
  are never offered.
- The server checks every request: the player (owner, team or op), the item, the level, the cap and the price.
- Breaking it drops the items inside; the stored OP and the learned enchantments stay on the block item. A running
  job's paid OP goes back to the stored OP and its XP drops as orbs.

## Recipes

On by default. To turn them off, set `enchanter = false` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature enchanter off`), then `/reload`.

- Drake (#602): fusion of an Enchanting Table with a Draconium Core, two Draconium Ingots, two Bookshelves and a
  Lapis Block (draconium level, 2M OP).
- Wyvern: fusion of the Drake Enchanter with two Wyvern Cores, two Draconium Blocks, two Bookshelves and two Lapis
  Blocks (16M OP).
- Draconic: fusion from the Wyvern Enchanter with two Awakened Cores, two Awakened Draconium Blocks and a Nether Star
  (128M OP).
- Chaotic: fusion from the Draconic Enchanter with two Chaotic Cores and four Large Chaos Fragments (1G OP).
