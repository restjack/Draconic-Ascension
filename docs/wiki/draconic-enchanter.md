# Draconic Enchanter (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `enchanter`, **off** by
default (new in #422). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/draconic_enchanter.md` (title "Enchanter Tiers").
Numbers are the defaults in `[enchanter]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Draconic Enchanter**, in three tiers (Wyvern, Draconic and Chaotic). Put an item in, pick the
exact enchantment and level it can take, and pay energy and XP. No random table, no lapis. It also merges enchanted
books into an item past the anvil's limit, with no "too expensive".

| Tier | Highest level | Buffer | Input |
|---|---|---|---|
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
- **Price:** each level gained costs the level times the enchantment's anvil weight, in units of 250,000 OP and 20 XP
  points. Each level above the vanilla max costs four times more again (`steepFactor`). Sharpness I to V: 3.75M OP and
  300 XP points; V to VI: 6M and 480; VI to VII: 28M and 2,240.
- **XP:** taken as points from the player who presses the button, so the price is the same at any level. Creative
  players pay none.
- **Merge:** an enchanted book in the Book slot. Two equal levels make the next one, different levels give the higher,
  up to the tier's cap. Enchantments the item can't take or that clash are left out. Half the enchant price
  (`mergeCostPercent` = 50). The book is used up.
- **Power:** OP or RF in from any side, or a charged capacitor in the Battery slot.
- **Jade:** stored energy, the tier's cap, the owner.

## Rules

- Fortune, Looting, Luck of the Sea, Mending and Quick Charge stay at their vanilla max (`blockedEnchantments`; `mod:*`
  blocks a whole mod).
- One-level enchantments (Silk Touch, Infinity) stay at I unless `raiseSingleLevel = true`.
- Treasure enchantments are not offered unless `allowTreasure = true`; a merge keeps them at their vanilla max. Curses
  are never offered.
- The server checks every request: the player (owner, team or op), the item, the level, the cap and the price.
- Breaking it drops the items inside; the stored OP stays on the block item.

## Recipes

Off by default. To turn them on, set `enchanter = true` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature enchanter on`), then `/reload`.

- Wyvern: fusion of an Enchanting Table with two Wyvern Cores, two Draconium Blocks, two Bookshelves and two Lapis
  Blocks (16M OP).
- Draconic: fusion from the Wyvern Enchanter with two Awakened Cores, two Awakened Draconium Blocks and a Nether Star
  (128M OP).
- Chaotic: fusion from the Draconic Enchanter with two Chaotic Cores and four Large Chaos Fragments (1G OP).
