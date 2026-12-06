# Vaults, Rift Tablet, Rift Terminal (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftVault`; the full in-game
page is `assets/draconicevolution/guides/draconicevolution/guide/machines/rift_vault.md`. Numbers are the defaults in
`config/draconicascension-vault.toml`.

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

Opens paired vaults from afar (not the Draconic Tablet). Sneak + right-click a vault to pair it (free). Right-click the
tablet to reopen the vault it opened last; sneak + right-click it or press **Alt+V** (in a hand or a Curios charm slot)
for the list; Alt+V again closes. Click a row to open; search, sort, filter All / Public / Team / Personal, pin a row
with its star; hover a row to rename (a label) or unpair (click twice), or right-click it for the menu. Each open costs **20,000 OP** (x4 into another dimension). A screen opened
from afar moves items only; settings change at the vault.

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

A wall panel. Right-click reopens the vault you opened last there; sneak + right-click lists Public channels and your and your team's Personal and Team channels with a vault in its dimension, and opens one (items
only). Holds no items. Cable power (OP or FE): 100 OP/t per open screen, nothing per open. Stay within 8 blocks.
