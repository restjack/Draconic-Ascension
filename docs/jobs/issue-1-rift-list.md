# Issue #1: Rift Tablet and Rift Terminal, compact list screen (design A)

Branch `job/issue-1-rift-list`, from `feat/rift-tablet` at `a701539` (design A) and `07fe9a7` (lid seam, issue #2).
Spec: `docs/mockups/rift-remote-A.html`. Tower, 2026-12-06.

## Goal

Finish the Rift Tablet's channel list and the Rift Terminal's screen as mockup A. Check it against the issue's list,
fill the gaps, and test what can be tested without a game.

## What a701539 and earlier commits already built

| Issue box | Before this job | This job |
|---|---|---|
| Wider panel; charge / power on its own line | built (322 x 231, cost on its own line) | 314 x 231, so it fits 320 x 240 with its frame (style rule); places in `RiftListLayout` |
| Search, sort (name, tier, distance, fill), asc/desc | built | moved to `RiftListLogic`, unit-tested; the sort button no longer cuts "Sort: Distance"; the menu shows the arrow of the sort in use |
| Filter chips with counts | built | unit-tested; a click on an empty chip now answers |
| Sections Pinned / Recent / Channels / Lost | built | moved to `RiftListLogic`, unit-tested |
| Rows: stripe, star, keys, tier + owner, fill bar + slots, distance / dimension | built | fill and where columns widened (66 / 50 px): "4,096/4,096 slots", "The Nether", "out of reach", "low charge" and distances up to 30,000,000 m are no longer cut |
| Hover rename / unpair; right-click menu | built | every click now answers (see below); a greyed menu "Open" says why |
| Right-click reopens the last vault; Sneak + right-click lists | built (tablet 8231897, terminal a701539) | GameTest for the list actions |
| Tooltip fixes ("1 item", plain dimension names) | built | unit-tested (`plural`, `dimName`) |
| Tested in game | no | no (Eli) |

## Gaps found and fixed

1. **Over the style rule's width:** 322 + frame was 326 wide. Now 314 + 2 x 2 = 318.
2. **Cut text:** the sort button ("Sort: Distance"), the slots line at 4 digits, and the where column ("The Nether",
   "out of reach", "low charge", long distances) were trimmed with "...". Fixed in the layout; `RiftListLayoutTest`
   checks every en_us text of the screen against Minecraft's default font widths.
3. **No message on most clicks** (style rule): filter, sort, reverse, star, rename, menu, the scrollbar and closing a
   menu gave none, and open / unpair used the action bar, which is hard to see behind the screen. Now a pop-up hint
   over the bottom of the list answers every click for about 2 s, like the vault screen's pop-ups.
4. **Short numbers:** 18,400,000 showed as "18M"; now "18.4M" (one decimal under 100), as in the mockup.
5. **No layout or logic tests** for this screen: added `RiftListLogicTest` (16 tests), `RiftListLayoutTest` (8) and
   the GameTest `rift_list_pin_label_recent_unpair`.

## Files

- `vault/RiftListLogic.java` (new): search, filter, counts, sort, sections, dimension names, short numbers. No MC types.
- `vault/RiftListLayout.java` (new): the window size and every part's place; `cols(rowW)` for the row columns.
- `vault/client/RiftListScreen.java`: uses both; the pop-up hint; click messages.
- `vault/RiftRemote.java`: `act` package-private for the GameTest (no behaviour change).
- Lang: 18 `screen.draconicascension.rift_list.msg.*` keys.
- Docs: `docs/wiki/vault.md`, the GuideME page and the Patchouli entry (a new "Tablet list" page), `docs/ui/STYLE-CHECK.md`.

## Numbers

No balance numbers change, so no new config values. Screen sizes (GUI px): window 314 x 231, frame 2, list 149 high,
rows 19, fill column 66, where column 50, sort button 74, name column 131 (126 with the scrollbar).

## Decided (Tower, 2026-12-05, needs Eli review)

- Window 314 wide (mockup 310, a701539 322): fits the 320 x 240 rule with the 2 px frame.
- Click answers are a pop-up over the list's bottom, not the action bar (the action bar sits behind the screen).
  Server refusals (pairing, an open from a right-click on the tablet) still use the action bar, as before.
- Reverse turns the whole order round; the sections stay in place, and Recent keeps "opened last first" whatever the
  sort (as in the mockup).
- Picking the sort already in use reverses it; picking another starts in its normal order (a701539's behaviour, kept).
- Short numbers keep one decimal under 100 (18.4M, 99.5M, 128M).
- A modded dimension name wider than 50 px is trimmed in the row (full in the tooltip), like other long names.
- No `ScreenKit` buttons: the list has no theme or info button (design A's dark skin is fixed), so nothing in
  `ScreenKit` applies. It follows the rest of the style rule (tooltips, click messages, no cut text).
- No config switch: nothing here is hard to undo (no save format change).

## Site cards (for the issue #5 branch, after merging)

`site/*.html` is not edited here. On `job/issue-5-wiki-fixes`, replace the two lines that start
`  { cat: "Rift", st: "built", name: "Rift Tablet"` and `  { cat: "Rift", st: "built", name: "Rift Terminal"` in both
`site/block.html` and `site/index.html` with these two lines (recipe, tiers and cfg are unchanged):

```js
  { cat: "Rift", st: "built", name: "Rift Tablet", chips: ["Drake to Chaotic", "next release"], what: "Opens paired vaults from afar. Not the Draconic Tablet.", use: "Right-click a vault (tablet in hand or not): it opens as usual. Sneak + right-click a vault with the tablet: pairs its channel, free; the action bar names the channel and counts the pairs (2 of 3), or says why not (no access, paired already, tablet full). Right-click the tablet: reopens the vault it opened last and pays the open cost; with nothing opened yet, or if that open is refused, the list opens instead. Sneak + right-click the tablet, or press Alt+V with it in a hand or a Curios charm slot: the list. Alt+V again, or Esc, closes the list or a vault screen it opened. Each open costs 20,000 OP, x4 into another dimension. A screen opened from afar moves items only (change settings at the vault) and closes if the tablet leaves your hand or charm slot.", recipe: "Drake: crafted from Draconium ingots, Tinted Glass, 2 Draconium cores, a Drake Rift Crystal and an Eye of Ender. Wyvern to Chaotic: fusion on the tier below, keeping pairs and charge.", tiers: T(["Tier", "Pairs", "Reach", "Charge"], ["Drake", "3", "256 blocks", "2M OP"], ["Wyvern", "6", "1,024 blocks", "8M OP"], ["Draconic", "12", "its dimension", "32M OP"], ["Chaotic", "24", "any dimension", "128M OP"]), tips: ["The list (design A): the tablet's name and the pairs used (2 / 3 paired) on top, then the charge bar with its numbers, then the open cost on its own line. Under that: a search box (name, label, colours, tier, owner, dimension), a sort menu (Name, Tier, Distance, Fill) with a button that reverses it, and All / Public / Team / Personal chips with counts.", "Rows come in sections: Pinned, Recent (the last 5 opened, newest first), Channels, and Lost (your and your team's channels with items but no vault, so you can empty them). Each row: a tier stripe, a star, the three colours, the name (or your label) with tier and owner, a fill bar with used / total slots, and the distance or the dimension.", "Click a row to open it; click the star to pin it. Hover a row for rename (a label for this tablet only: Enter saves, Esc cancels, empty resets) and unpair (click twice). Right-click a row for the menu: Open (with the cost), Pin / Unpin, Rename, Unpair. Every click answers in a short pop-up at the bottom of the list.", "A row that can't open is dimmed with the reason in red: no access, other dim, out of reach, low charge, or gone. Hover a row for its items (1 item, 2 items), slots, vaults, the dimension by name (The Nether) and the open cost.", "A Remote Range card on a channel lets any tablet reach it.", "Lost a tablet? An op runs /rift vault tablets <player>, then /rift vault tablet restore <player> <id> to put its pairs on a new one."], cfg: C("config/draconicascension-vault.toml (server config, sent to players)", ["riftVault.remote.<tier>Tablet.pairs", "3 / 6 / 12 / 24", "Channels a tablet can pair."], ["riftVault.remote.<tier>Tablet.capacity", "2M / 8M / 32M / 128M", "OP the tablet holds."], ["riftVault.remote.<tier>Tablet.reach", "256 / 1024 / -1 / -2", "Blocks to the nearest vault; -1 = whole dimension, -2 = any dimension."], ["riftVault.remote.openCost", "20000", "OP per open."], ["riftVault.remote.crossDimensionMultiplier", "4", "Cost multiplier into another dimension."]) },
  { cat: "Rift", st: "built", name: "Rift Terminal", chips: ["wall block", "next release"], what: "A wall panel that lists Public channels, your Personal channels and your team's Team channels, and opens those with a vault in its dimension. It holds no items.", use: "Place it on a wall (on a floor it faces you) and power it with a cable (OP or FE). Right-click it: reopens the vault you opened last at this terminal; sneak + right-click it (or right-click before you opened anything): its list. With no power it says so and opens nothing. The list is the Rift Tablet's (design A): the power bar with its numbers on top, the use (-100 OP/t while open) on its own line, search, sort (Name, Tier, Distance, Fill, reversible), All / Public / Team / Personal chips with counts, and Pinned / Recent / Channels / Lost sections. Click a row to open that vault; there is no pairing or unpairing. Channels with no vault in the terminal's dimension are dimmed (other dim). The vault screen moves items only and closes when you go more than 8 blocks away, or the terminal is broken or runs out of power.", recipe: "Crafted from Draconium ingots, Tinted Glass, a Drake Rift Crystal and a Draconium core.", tips: ["It costs nothing per open, only 100 OP a tick per open screen.", "Pins, labels and Recent are kept for each player at each terminal. Hover a row to rename it; right-click a row for Open, Pin / Unpin, Rename."], cfg: C("config/draconicascension-vault.toml (server config, sent to players)", ["riftVault.remote.terminalUse", "100", "OP per tick for each open screen."], ["riftVault.remote.terminalStore", "1000000", "Its own OP store, filled by a cable."]) },
```

## What to test in game

1. Open the tablet list (sneak + right-click the tablet, or Alt+V) at GUI scale 2, 3 and 4: nothing is cut off, the
   window fits, and the open cost is on its own line under the charge bar.
2. Search, each sort, the reverse arrow and each filter chip: the order and the counts are right, and every click
   shows a short pop-up at the bottom of the list.
3. Pin a row (star or right-click menu): it moves to Pinned. Open one: it goes to the top of Recent.
4. Hover a row: rename (Enter saves, Esc cancels, empty resets) and unpair (click twice). Right-click a row: the menu.
5. Right-click the tablet: the last vault reopens (20,000 OP). Sneak + right-click: the list.
6. Rift Terminal: right-click reopens your last vault there, sneak + right-click lists; its menu has no Unpair.
7. A channel holding 1 item says "1 item" in its tooltip; a Nether channel says "The Nether".
