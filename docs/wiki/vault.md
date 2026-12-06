# Vaults, Rift Tablet, Rift Terminal (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftVault`; the full in-game
page is `assets/draconicevolution/guides/draconicevolution/guide/machines/rift_vault.md`. Numbers are the defaults in
`config/draconicascension-vault.toml` (a server config; a copy in `<world>/serverconfig/` overrides it for that world).

## Vault

A chest whose items live on a **channel**: every vault of the same tier, scope and three colours opens the same items,
in any dimension. Scope: **Public** (anyone), **Team** (the owner's team), **Personal** (the owner). Colours come from a
**Rift Colour Key** (1 Draconium Ingot + 1 dye = 2, never used up) on one of the three front inlays, or from the
settings page. Breaking a vault never drops the items.

| Tier | Slots | Card slots |
|---|---|---|
| Drake | 60 | 1 |
| Wyvern | 90 | 2 |
| Draconic | 135 | 3 |
| Chaotic | 180 | 4 |

- Drake: fused from a Draconium Chest. Each tier above: fusion, or a **Vault Upgrade Kit** on a placed vault.
- Two matching vaults side by side make a **double** (twice the slots).
- Sides: Off / In / Out / Both each; filter (Allow or Block list, tags, mods); comparator reads the fill.

## Upgrade cards

On the settings page; they belong to the channel. Public channels can't hold cards.

- **Stack** (Drake / Wyvern / Draconic / Chaotic): 4 / 16 / 64 / 1,024 stacks a slot.
- **Void**: destroys listed items pipes bring in (Always or Only when full).
- **Compacting**: 9 ingots or gems into a block.
- **Push / Pull**: Out sides push, In sides pull; power from a Rift channel or a cable.
- **Remote Range**: any Rift Tablet reaches the channel from anywhere.

## Rift Tablet

Opens paired vaults from afar (not the Draconic Tablet).

- **Right-click a vault** (tablet in hand or not): the vault opens as usual.
- **Sneak + right-click a vault** with the tablet: pairs its channel, free. The action bar names the channel and counts
  the pairs (2 of 3), or says why not: no access, paired already, or the tablet is full.
- **Right-click the tablet** in the air (sneaking or not), or press **Alt+V** with it in a hand or a Curios charm slot:
  its list opens. Alt+V again, or Esc, closes the list or a vault screen it opened.

The list (the screen on main, 2026-12-06): the tablet's name, its charge and pair count (2 / 3 paired) with a charge
bar on top. One row per pair, up to 9 at a time (scroll for more): a star, the three colours, the channel name and
tier, a fill bar, and how far the nearest vault is (or its dimension). Favourites first, then the most recently opened,
then the order they were paired. Click a row to open; click the star for a favourite; hold a row 1 s (a red bar fills)
to unpair. A row that can't open is grey with the reason in red: no access, other dimension, too far, low charge, gone.
Hover a row for items, slots, vaults, dimension and the open cost. Your and your team's channels with items but no
vault show under **Lost channels** so they can be emptied.

Each open costs **20,000 OP** (x4 into another dimension). A screen opened from afar moves items only (settings change
at the vault) and closes if the tablet leaves your hand or charm slot.

| Tier | Pairs | Reach | Charge |
|---|---|---|---|
| Drake | 3 | 256 blocks | 2M OP |
| Wyvern | 6 | 1,024 blocks | 8M OP |
| Draconic | 12 | its dimension | 32M OP |
| Chaotic | 24 | any dimension | 128M OP |

Drake: crafted (Draconium Ingots, Tinted Glass, 2 Draconium Cores, a Drake Rift Crystal, an Eye of Ender). Wyvern to
Chaotic: fusion, keeping pairs and charge. Channels with items but no vault show in the list so they can be emptied.
Ops: `/rift vault tablets <player>`, `/rift vault tablet restore <player> <id>` (a lost tablet's pairs onto a new one).

## Rift Terminal

A wall panel (on a floor it faces you). Holds no items. Cable power (OP or FE): it stores 1M OP and uses 100 OP/t for
each open screen, nothing per open. Right-click it (sneaking or not) for its list; with no power it says so. The list
shows your Personal and your team's Team channels (never Public): colours, name, tier, fill bar and dimension. Click a
row to open that vault (items only); there are no pairs, stars or unpairing. Channels with no vault in the terminal's
dimension are grey (other dimension). The vault screen closes when you go more than 8 blocks away, or the terminal is
broken or runs out of power.
