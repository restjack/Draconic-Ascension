# Vaults, Vault Tablet, Vault Terminal (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftVault`; the full in-game
page is `assets/draconicevolution/guides/draconicevolution/guide/machines/rift_vault.md`. Numbers are the defaults in
`[riftVault]` in `config/draconicascension-server.toml`.

## Vault

A chest whose items live on a **channel**: every vault of the same tier, scope and three colours opens the same items,
in any dimension. Scope: **Public** (anyone), **Team** (the owner's team), **Personal** (the owner). Colours come from a
**Vault Colour Key** (1 Draconium Ingot + 1 dye = 2, never used up) on one of the three front inlays, or from the
settings page. Breaking a vault never drops the items.

| Tier | Slots | Card slots |
|---|---|---|
| Drake | 60 | 1 |
| Wyvern | 90 | 2 |
| Draconic | 135 | 3 |
| Chaotic | 180 | 4 |

- Drake: fused from a Draconium Chest. Each tier above: fusion, or a **Vault Upgrade Kit** on a placed vault.
- Two matching vaults side by side make a **double** (twice the slots).
- Sides: Off / In / Out / Both each; filter (Allow or Deny list, tags, mods); comparator reads the fill.

## Upgrade cards

On the settings page; they belong to the channel. Public channels can't hold cards.

- **Stack** (Drake / Wyvern / Draconic / Chaotic): 4 / 16 / 64 / 1,024 stacks a slot.
- **Void**: destroys listed items pipes bring in (Always or Only when full).
- **Compacting**: 9 ingots or gems into a block.
- **Push / Pull**: Out sides push, In sides pull; power from a Rift channel or a cable.
- **Remote Range**: any Vault Tablet reaches the channel from anywhere.

## Vault Tablet

Opens paired vaults from afar (not the Portal Tablet). Sneak + right-click a vault to pair it (free).

- **Right-click the tablet:** reopens the vault it opened last (and pays for it). With nothing opened yet, or when that
  open is refused, the list opens instead.
- **Sneak + right-click the tablet**, or press **Alt+V** (in a hand or a Curios charm slot): the list. Alt+V again or
  Esc closes it.
- **The list** (design A, 314 x 231): the tablet's name and pairs used on top; the charge bar with its numbers; the
  open cost on its own line. A search box (name, label, colours, tier, owner, dimension), a sort menu (Name, Tier,
  Distance, Fill) with a reverse button, and All / Public / Team / Personal chips with counts.
- **Sections:** Pinned, Recent (the last 5 opened, newest first), Channels, then Lost (your and your team's channels
  with items but no vault, so you can empty them).
- **A row:** a tier stripe, a pin star, the three key colours, the name (or your label) with tier and owner, a fill bar
  with used / total slots, and the distance or the dimension. A row that can't open is dimmed with the reason in red
  (no access, other dim, out of reach, low charge, gone).
- **Click** a row to open it; click the star to pin it. **Hover** a row for rename (a names the channel for everyone) and
  unpair (click twice). **Right-click** a row for the menu: Open (with the cost), Pin / Unpin, Rename, Unpair. Every
  click answers in a short pop-up over the bottom of the list.
- **Tooltip:** items ("1 item", "2 items"), slots, vaults, the dimension by name ("The Nether"), the open cost.

Each open costs **20,000 OP** (x4 into another dimension). A screen opened from afar moves items only; settings change
at the vault.

| Tier | Pairs | Reach | Charge |
|---|---|---|---|
| Drake | 3 | 256 blocks | 2M OP |
| Wyvern | 6 | 1,024 blocks | 8M OP |
| Draconic | 12 | its dimension | 32M OP |
| Chaotic | 24 | any dimension | 128M OP |

Drake: crafted (Draconium Ingots, Tinted Glass, 2 Draconium Cores, a Drake Rift Crystal, an Eye of Ender). Wyvern to
Chaotic: fusion, keeping pairs and charge. Channels with items but no vault show in the list so they can be emptied.
Ops: `/rift vault tablet list <player>`, `/rift vault tablet restore <player> <id>` (a lost tablet's pairs onto a new one).

## Vault Terminal

A wall panel. **Right-click** it to reopen the vault you opened last there; **sneak + right-click** (or nothing opened
yet) for its list: Public channels and your and your team's Personal and Team channels. It opens channels with a vault
in its dimension, plus lost ones (items only). The list is the tablet's (design A): the power bar and numbers, a status line
(Ready, 100 OP/t per open screen; No power; Near the 8-block limit) on its own line, search, sort, filter chips and the same sections. Pins, labels and Recent are
yours on that terminal; there is no pairing or unpairing. Holds no items. Cable power (OP or FE): 100 OP/t per open
screen, nothing per open. Stay within 8 blocks.
