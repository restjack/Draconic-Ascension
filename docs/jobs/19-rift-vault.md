# Job 19: Rift Vault, Rift Tablet, Rift Terminal (Section D)

**Size:** very large: built in 3 parts, one branch each, each reviewed before the next.
**Start from:** `main` (1.7.4 or later). **Branches:** `feat/rift-vault`, `feat/rift-tablet`, `feat/rift-vault-upgrades`.
**Spec:** this file. Background, every idea round and Eli's picks: `docs/research/crystal-storage.md`.
**Feature switch:** new key `riftVault`, default **off** until 80% (`Features.java` + `docs/FEATURES.md`).

## What it is

Tiered chests that share an inventory over a **Rift Network channel**, a separate handheld **Rift Tablet** that opens
paired vaults from anywhere, and a wall **Rift Terminal** that lists a team's channels. Ideas taken from DimStorage,
Ender Storage and Sophisticated Storage; names, textures and code are our own.

## Decided (Eli, 2026-12-03)

**Channel**
- Key = **scope + 3 colours**. Scope: Public (colours only), Team (FTB team id + colours), Personal (player UUID +
  colours). Every player and team has the whole colour space.
- **Name** is a label on the channel (tablet, terminal, Jade). Not part of the key: renaming never moves items.
- Colours set by **right-clicking one of the three inlays with a colour key**, at the vault only.
- Name, colours and scope change **only at the vault**, scope only by the owner.
- **One network for all tiers.** Channel size = highest tier ever placed on it, never shrinks.
- Items live in **one world SavedData for all channels** (like `TabletData`), loaded on first use, versioned, written to
  a temp file then swapped. No chunk loading needed.
- Several players can view one channel live.

**Rift Vault (block)**
- New block, tiers Drake / Wyvern / Draconic / Chaotic. Drake = DE Draconium Chest + Drake Rift Crystal (fusion).
  Tier-up by fusion with DE tier cores **and** in place (right-click a placed vault with an upgrade item).
  Chaotic needs a Chaos Shard. Recipes follow the switch.
- Lock gem on the latch shows scope: none = Public, team gem = Team, owner gem = Personal.
- Screen: search box (name, `@mod`, `#tag`), sort, fill-existing-stacks, slot memory, no-sort slots, settings tab
  (side I/O, export toggle, scope), crafting 3x3 behind a button, favourite/recent not needed here.
- Automation: item handler per side following side I/O (Off / Insert / Extract / Both) + master export toggle; insert
  whitelist per vault; comparator = channel fill; works with RS external storage, pipes, conduits, hoppers,
  Sophisticated Backpacks deposit/restock. Pipes act as the vault's owner.
- Jade + item tooltip: channel name, colours, scope, owner/team, tier, fill, side config.
- Look/sound: rift swirl inside the open lid (tier tint), three emissive colour inlays that pulse while someone else has
  it open, slow lid with hum + rift whoosh, tier trim colours (Drake orange, Wyvern purple, Draconic gold, Chaotic
  black/red), item model shows the colour code, shimmer at the vault on remote open, fusion upgrade lid-burst.

**Upgrades (channel-wide, Draconic versions of our own)**
- Upgrade slots on the channel: **stack** (by tier, keeps screens small), **filter**, **opt-in void** (deletes listed
  overflow), compacting.

**Rift Tablet (separate item; the Draconic/Dislocator Tablet gets no vault page)**
- Hotkey toggles: press opens the tablet, press again closes it. Curios slot (same soft way as job 07).
- List: name, colours, tier, fill bar, dimension; favourites + recent on top; long-press unpair.
- Pair: shift + right-click a vault; clear message when locked or unknown.
- Pairing is free; remote open costs tablet charge.
- Shift-click transfer, sort, fill stacks.
- Pairings saved in world data by tablet id (like `TabletData`); recovery command.

**Rift Terminal (wall block)**
- Lists the player's and team's channels (same list as the tablet), opens one. Power from cables, no per-open cost.
  Holds no items.

**Safe guards (all required)**
- Size never shrinks; no downgrade.
- Breaking a vault never drops channel items; it drops a vault that keeps colours, name and scope. Tooltip says so.
- Joining an existing channel (colours or scope change) shows a confirm screen: "join channel X (N items)?" / "you will
  leave channel X (N items)".
- Recolouring or rescoping moves only the vault, never items.
- Last vault removed: channel kept and listed for recovery.
- Owner/team checked on open, insert, extract (pipes too).
- Switch off: placed vaults still open, no new recipes.

**Admin / recovery**
- Command: list channels (scope, owner, colours, name, tier, item count), move, recover; tablet page lists channels
  with items but no vault.

**Docs**
- JEI: colour key recipe + channel info page. GuideME + Patchouli pages. Quest(s) in the DA chapter (invisible while
  the switch is off, `QuestFilesTest` rules). Wiki card.

## Decided (part 1) (Eli, 2026-12-03)

The step 1 plan is `docs/jobs/19-plan.md`. All six of its open points were answered yes:

1. **Storage:** one SavedData file per channel (`rift_vault/<uuid>`) plus a small index (`draconicascension:rift_vault`).
2. **Slots and stack multiplier per tier:** Drake 60 slots x2, Wyvern 90 x4, Draconic 135 x8, Chaotic 180 x16, so a
   slot holds 128 / 256 / 512 / 1,024 of a 64-stack item and a channel 7,680 / 23,040 / 69,120 / 184,320.
   Unstackable items stay at 1 per slot. (First built as x1 / x2 / x4 / x8; raised after Eli's first in-game test,
   2026-12-03, because the Drake vault is fused from a Draconium Chest, 260 x 64 = 16,640 items, so from Wyvern up a
   vault must not feel like a downgrade. Slot counts unchanged.)
3. **Lock gem:** visual only. Scope is set in the settings tab.
4. **In-place tier-up:** kit items, made by fusion.
5. **Limits,** both in the config: 1 MB per channel, 64 KB per item.
6. **Guide:** a short guide page in part 1.

The plan's other proposals stand: the colour key (one item, 16 dye colours, Draconium Ingot + dye makes 2, never used
up), the team-leave rule, the ids and the `/rift vault` commands.

Two additions:

- **A. Change only at the vault.** Scope, name and colours can be changed only when the vault screen was opened at
  the block. The menu carries an opened-at-block flag that the server sets and checks on every change action. When
  the screen is opened remotely (the Rift Tablet, part 2) those controls are hidden or disabled, and the server refuses
  the change anyway. Built in part 1 so part 2 needs no rework; unit-tested in the pure logic.
- **B. OP costs.** 1,024M OP for the Chaotic kit is too steep: vault and kit fusion costs follow DA's other tier
  fusion recipes.

Part 1 is built in two runs: 2a "safe storage" and 2b "screen and look" (the plan's section 6).

Run 2a's six choices, approved as built (Eli, 2026-12-03):

1. A new vault starts on the placer's Personal white/white/white channel.
2. Side I/O and export follow rule A, so they change only at the vault.
3. Vaults always drop (no `survives_explosion`) and are blast resistant.
4. White keys carry no component and stack.
5. A number-key swap of two different items with a vault slot does nothing.
6. `/rift vault move` always takes an owner, with `-` for Public.

Bundles on a vault slot stay as they are (Eli, 2026-12-05):

- Bundle on the cursor right-clicked over a vault slot takes nothing; an empty-cursor right-click on a bundle in a vault slot moves one stack out of it, no dupe (the 2d fix); revisit only if players ask.

Run 2e, hide the channel box (Eli, 2026-12-05, built with the hub's defaults):

- A 7th button "i" at the bottom of the button column, a lit toggle like the others; hidden, the screen is `INFO_W + GAP` (148 px) narrower and hovering "i" lists the box's lines. Saved per player in the CLIENT config `riftVault.showInfo` (default shown), the same for every vault. While the settings tab is open the box's room comes back (the page needs 418 px); while the crafting 3x3 shows the window is at least 368 wide so the 3x3 fits. The button column is now 7 x 18 = 126 high, so Drake and Wyvern screens are 14 px taller.

## Changes from runs 2f and 2g (Eli, 2026-12-05; `docs/jobs/19-run-2f-2g.md`)

These replace the points above where they clash (the 2f/2g brief's "Decided" section, decision 19):

- **Per-tier channels** replace "one network for all tiers": the key becomes scope + 3 colours + tier, so Red/Red/Blue
  Drake and Red/Red/Blue Wyvern are different stores. Existing channels migrate to the tier they have now. Upgrading a
  vault moves its channel's items and cards up a tier, after a confirm. *Built in run 2g* (index version 2; a
  non-Public channel with a slot over one stack got a free stack card of its tier).
- **Upgrade cards** replace the per-tier stack multipliers (part 1 decision 2, x2 / x4 / x8 / x16) and their config:
  the tier sets the slots and the card slots, a stack card sets the stack size. *Built in run 2g* (Stack, Void,
  Compacting and Push / Pull cards; Remote Range waits for part 2).
- **Upgrades move into part 1** (`feat/rift-vault`) instead of part 3 (`feat/rift-vault-upgrades`). Part 3 keeps the
  quests, the wiki and the later cards. *Cards built in run 2g.*
- **The filter is a vault setting**, not an upgrade: an Allow or Block list of 18 items plus tag and mod chips, in the
  settings page. *Built in run 2f* (the old insert whitelist reads back as an Allow list).
- **The export switch is removed everywhere** (`Change.EXPORT`, `mayExtract`, Jade, lang, tests). The sides alone
  decide; new Team and Personal vaults start with every side on In, Public on Both. Run 2a choice 2 and the run 2d
  audit fix 6 (export off for Personal and Team) are covered by that In default; old saves with export off migrate
  Both to In and Out to Off. *Built in run 2f.*
- **Sides are named from the latch** (Front, Back, Left, Right, Top, Bottom) and saved that way, so a vault keeps its
  layout when it is picked up and placed facing another way. *Built in run 2f.*
- **No-sort marks are pins:** Sort leaves them alone and pipes never take from them. *Built in run 2f.*
- **Rule A covers cards:** only a player who may change the vault's settings, at the vault itself, may move cards (a
  Rift Tablet screen can't). *Built in run 2g.*
- **`/rift vault move` takes a tier** (optional; without one the channel keeps its tier). *Built in run 2g.*
- **An admin move to Public refuses or ejects cards** (Public channels can't hold cards); the same for any re-key of a
  channel that holds cards. *Built in run 2g:* the move is refused while the channel holds cards the target
  can't take (Public, fewer card slots, or a stack card above the new tier); take them out first.

- **Double vaults** (run 2g): two vaults of the same tier, colours and scope side by side, facing the same way, join
  (sneak-place doesn't); the channel's slots double for good; one set of sides; each half keeps its own inlays and
  latch; an upgrade costs 2 kits. More than 10 rows scroll. *Built in run 2g.*
- **Later (not in 2g):** Remote Range card (part 2), Level Emitter, Restock, Feeding, Smelting, Rift Tank and Alarm
  cards, card tiers for other cards, small card icons next to the fill bar.

## Screen redesign (Eli, 2026-12-05; branch `fix/vault-forged-look`, merged into `feat/rift-vault`)

Replaces the 2f screen points above where they clash:

- **Names:** the blocks are the Drake / Wyvern / Draconic / Chaotic **Vault** (ids keep `<tier>_rift_vault`); the kits
  are Vault Upgrade Kits; the screen title is "%s Vault" (plus " · double"). "Rift" stays in the Rift Colour Key and the
  Push / Pull card's "Rift channel" power.
- **Layout (Sophisticated Storage style):** the header shows only the title; the grid under it (at most 10 rows, then a
  scrollbar); the player 3x9 and hotbar centred at the bottom on a narrower lower panel joined under the top one, with
  an "Inventory" label and the crafting 3x3 to their right. **No armour slots, offhand or player model.**
- **Buttons:** one column on a tab past the panel's right edge: Settings, Sort, Fill, Deposit, Restock, Pin, Search
  (button 6, counting from 0); Search opens its field in the header. While the settings page is open the tab shows
  only the Settings button.
- **Settings page** (restyled: light cards, vanilla buttons, title-case headings): **Storage** first (the fill bar; its
  tooltip shows the slots, the per-slot limit and the stack card, or "no stack card"), then Channel (name, colours,
  scope), Screen, Automation, **Upgrade cards** (with the Void and Push / Pull panels), Filter, Vaults on this channel.
- **Colours on the settings page:** click a colour to open a 16-colour palette (Shift-click sets all three); nothing is
  sent until **Apply**, which re-keys once (same tier; cards stay with their channel; a double splits, as with a colour
  key); **Undo** drops the picks. The screen reopens on the settings page after the re-key.
- **Who's viewing** is gone from the screen (the heads and the Screen switch); the client config field and the packet
  stay.
- **Upgrade cards stay on the settings page.** Eli decided against a left-side upgrade tab.
- The window fits 960 x 540 (GUI scale 2 at 1080p) for every tier, single and double: at most 480 x 304 (a Draconic or
  Chaotic double with the crafting 3x3). At GUI scale 4 the grid gets fewer columns and rows (the crafting 3x3's extra
  10 px counted).

## Decided (part 2) (Eli, 2026-12-05)

- **Rift Tablet:** 4 tiers (Drake / Wyvern / Draconic / Chaotic), 3 / 6 / 12 / 24 pairs, 2M / 8M / 32M / 128M OP.
  Pairing free; a remote open costs 20,000 OP, x4 into another dimension. Reach to the nearest vault of the channel:
  256 blocks / 1,024 blocks / its whole dimension / any dimension. A **Remote Range card** on the channel: any tablet,
  anywhere. Channels with items and no vault (lost) are listed and open from anywhere.
- **Colour key** stays 1 Draconium Ingot + 1 dye = 2 keys.
- **Light theme** switch removed (the screen is always light).
- Proposed, not objected: hotkey **Alt+V** (toggle); **Rift Terminal** one tier, cable power (100 OP/t per open
  screen, 1M OP store, no per-open cost), channels with a vault in its own dimension, stay within 8 blocks; ids
  `<tier>_rift_tablet`, `rift_terminal`, `remote_range_card`.

## Not decided yet (propose numbers in step 1)

1. Slots per tier (research proposal: Drake 54, Wyvern 108, Draconic 162, Chaotic 260) and stack multiplier per tier,
   so no screen needs heavy scrolling.
2. Colour key material and colour count (16 dyes? crystal-tinted?).
3. Rift Tablet: tiers or one item; charge; cost per remote open; pair limit (research: 1 / 3 / 6 / 12, not picked).
4. Rift Tablet hotkey default (Draconic Tablet uses ` , Alt+T, Alt+B, Alt+H).
5. Upgrade item recipes and how many upgrade slots per tier.
6. Team scope when a player leaves a team: who keeps access.
7. Terminal power use and range (same dimension only?).
8. Block and item ids (`<tier>_rift_vault`, `<tier>_rift_tablet`, `rift_terminal`, `rift_colour_key`?).

## Parts

1. **`feat/rift-vault`**: channel SavedData, vault block in 4 tiers, colour keys, scope + lock gem, screen (search,
   sort, fill, slot memory, no-sort, settings tab, crafting button), side I/O + handler, comparator, Jade, safe guards,
   admin command, renderer + sounds, recipes, switch. Biggest risk first: big-channel menu sync and resize with no item
   loss (unit-test the channel model).
2. **`feat/rift-tablet`**: Rift Tablet item, pairing data, list screen, hotkey toggle, Curios, remote open + cost,
   recovery page; Rift Terminal block.
3. **`feat/rift-vault-upgrades`**: upgrade slots, stack / filter / void / compacting upgrades; guide pages, quests,
   wiki.

## Two steps per part: plan first

**Step 1, plan only (no code, no branch).** Read this file, the research notes, and the DA code it copies from
(`tablet/` for SavedData and screens, `pedestal/` for block entity + data, `Features.java`). Reply to the hub with:
files to add or change, a one-line proposal with numbers for every point under "Not decided yet" that this part
touches, and anything here that clashes with the code. Then stop. **Step 2** starts only after the hub replies.

## Done means (each part)

- What the part lists, with lang, loot, config, recipes behind `riftVault`.
- Unit tests for the pure logic (channel key, resize-never-shrinks, side I/O rules, pairing). `./gradlew build` passes.
- Push only that part's branch. Report in the `docs/BUILDER.md` format with an in-game test list that covers every
  safe guard.
