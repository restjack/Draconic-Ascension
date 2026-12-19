# Disenchanters (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `disenchanter`, **on** by
default (new in #499). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/disenchanter.md` (title "Disenchanter Tiers").
Numbers are the defaults in `[disenchanter]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Disenchanter**, in four tiers (Drake, Wyvern, Draconic and Chaotic): an item slot, a plain book slot,
an item output, six book outputs and an energy store. It takes enchantments off the item, each onto its own enchanted
book made from a plain book. It reads the item's enchantments component, so vanilla, datapack and other mods'
enchantments all work with no code of their own.

| Tier | The item | Buffer | Input a tick | Auto: a press every |
|---|---|---|---|---|
| Drake (#602) | worn down `drakeDamage` (0.2) of its max durability per enchantment taken; never broken. One enchantment a press (`pullAll` off: "Next one" in place of All), no Split level (`splitLevel` off) | 250k | 12.5k | 80 ticks |
| Wyvern | worn down `wyvernDamage` (0.1) of its max durability per enchantment taken; never broken (one point left) | 1M | 50k | 40 ticks |
| Draconic | left as it was | 4M | 200k | 20 ticks |
| Chaotic | left as it was, anvil repair cost set back to 0 | 16M | 800k | 10 ticks |

## Modes

The target is All or one enchantment on the item; the mode is picked on a pill under the card. Both are saved on the
block.

- **Pull**: the whole enchantment onto its own book.
- **Split level** (`splitLevels`, on): one level onto a level I book; the item keeps the rest (Sharpness V: IV plus a
  Sharpness I book). Level I is refused ("use Pull").
- **Drop level** (`dropLevels`, on): one level off, no book, no cost. XP back: `dropXpPerPoint` (5) for each point of the
  dropped level. To the player who pressed; with Auto as XP orbs on top; with the liquid XP cost into the XP tank first.
- **Enchanted books** (`splitBooks`, on): Pull splits a book into one book per enchantment; Split level and Drop level
  work on a book's levels; a book left with nothing turns back into a plain book (into the book slot when there is room).

## Cost

Points: each enchantment taken, its level times its anvil cost (1 common to 8 very rare); Split level counts one
level. `costType` picks how a point is paid:

- `energy` (default): `opPerPoint` (20,000 OP) a point, from the block's store.
- `xp`: `xpLevelsPerPoint` (1.0) levels a point, rounded up for the press, from the player who pressed (creative pays
  nothing). Auto waits, except for Drop level.
- `liquid_xp`: the XP points those levels hold from level 0 (vanilla's table: 5 levels 55 points, 30 levels 1,395;
  20 mB a point). Paid from the block's own XP tank (`xpTankPoints`, 30,000 points), then from Rift Tanks next to it.
  Auto works.

### Liquid XP

- The XP tank is a fluid tank for pipes: any fluid in `c:experience` goes in and comes out (20 mB a point).
- Store / Take by hand (#504): the shared XP panel in Settings (`XpPanel`, Click 1 level, Shift 10, Ctrl all), owner or team only (`mayEdit`), Store capped at the tank's room; any cost type.
- A Rift Tank right next to it gives XP from its channel through the tank's facing side when that side is Out or
  Both, and takes Drop level's XP back on a side set In or Both (not in Drain mode). Rift Tanks keep XP as points, so
  this needs no liquid XP mod. The usual rules of the tank hold: its owner check, a side kept for another fluid, its
  XP room, and the energy a tank away from its home dimension pays (`TankTile.machineXp`).
- Drop level with `liquid_xp`: the XP tank first, then Rift Tanks, then the player who pressed or orbs.
- Breaking the block lets the XP tank out as orbs.

## Filters

Server, first (deny wins over allow):

- `allowCurses` (false): curses stay on.
- `overMaxLevels` (false): levels above the normal max stay on.
- `allowList` / `denyList`: patterns, an id (`minecraft:sharpness`, `*` for any letters), a tag
  (`#minecraft:curse`) or a mod or datapack (`@somemod`).

The block's own filter, after the server's (Settings, the owner only; saved on the block; Auto follows it):

- **Skip curses**: curses stay on even when the server allows them.
- **Keep list**: enchantments it never pulls, splits or drops ("Keep the picked one" adds or removes the picked one;
  Clear empties it). Entries take the same patterns as the server lists (a computer can set those), up to 32.

## Automation

- **Auto** (off): presses by itself on each item that comes in, then moves it to the item output; an item with nothing
  it may take moves on too, so the input never blocks.
- Pipes put plain books into the book slot and items into the item slot (only while Auto is on), and take from the item
  output and the book outputs. Sides: In, Out, Both or Off each, all Both by default.
- The shared **Control** tab (redstone modes): while it says stop nothing is taken off or moved on; energy still goes in.
- **Feed Enchanter** (Settings, off): every half second the enchanted books in the book outputs go to a DA Enchanter
  right next to it, which learns them into its library (#434: curses left out, each up to the book's level; learned
  levels then cost no XP). A book that teaches nothing new stays for pipes. Both blocks need an owner, and the same
  owner or team. Only while the Disenchanter runs and the Enchanters' master switch is on.
- Jade: state, mode, pick, Auto, plain books, energy (energy cost) or the XP tank, Feed Enchanter.

## ComputerCraft

Peripheral type `disenchanter` (see [computercraft.md](computercraft.md)). Read: state, tier, energy, the XP tank, the
slots, the item's enchantments with whether each can be taken and why not, mode, target, Auto, the next press's cost,
the filter, the redstone mode. Set: mode, target, Auto, filter and the redstone mode, each refused on a block no player
owns. A computer never presses the button; Auto does.

## Recipes

On by default. To turn them off, set `disenchanter = false` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature disenchanter off`), then `/reload`.

- Drake (#602): shaped craft around Draconic Evolution's Disenchanter: Draconium Ingot, Grindstone, Draconium Ingot /
  Draconium Core, DE Disenchanter, Draconium Core / Draconium Ingot, Bookshelf, Draconium Ingot. DE's own Disenchanter
  still works one enchantment at a time for XP levels; the Drake one adds energy, Auto, pipes and the modes.
- Wyvern: fusion from the Drake Disenchanter with two Wyvern Cores, two Draconium Blocks, two bookshelves
  and two grindstones (16M OP).
- Draconic: fusion from a Wyvern Disenchanter with two Awakened Cores, two Awakened Draconium Blocks and two amethyst
  blocks (128M OP).
- Chaotic: fusion from a Draconic Disenchanter with two Chaotic Cores, four Large Chaos Fragments and an anvil
  (1,024M OP).
