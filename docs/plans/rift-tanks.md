# Rift Tanks: fluids on colour-key channels (#11)

Status: plan only. Nothing is built yet. The owner reviews the picks below before any slice is built.

## Goal

Power moves through the Rift and items through the Vault; fluids have nothing. A **Tank** (Drake / Wyvern / Draconic /
Chaotic) does for fluids what the Vault does for items: every tank with the same three colours, scope and tier shares
one store of fluids, kept on the server, not in the block. Pipes fill and drain it through its sides, the Vault Tablet
and Vault Terminal list and open it, and the Push / Pull card moves fluids without pipes.

The Rift design's rule 2 ("energy only, no items or fluids") is about Rift Crystal channels. The Vault already has its
own colour-key channels apart from them; tanks follow the Vault, not the Rift Crystal.

## What exists to reuse

| Part | Where | Use for tanks |
|---|---|---|
| Channel key | `vault/VaultKey.java` | As is: scope (Public / Team / Personal), owner, 3 colours, tier; string form and old-text parsing. A tank key is a `VaultKey` held in the tank index, so a tank and a vault with the same colours are different stores. |
| Rules without Minecraft types | `vault/VaultLogic.java` | Side modes (Off / In / Out / Both, `mayInsert`, `mayExtract`, `defaultMode`: Public Both, Team and Personal In), `mayUse`, `automationAllowed`, `mayTakeOver`, `comparator`, tier helpers. |
| Store model | `vault/VaultModel.java` | Generic over the key, so it works for fluids as is: a slot is one fluid and an amount in mB (int). `maxStack` = mB per tank for the tier, multiplier 1. Slot memory = "Keep for", pins = pipes skip, locked slots = a fluid whose mod is gone, the data budget = fluid components. |
| Upgrade move | `vault/VaultUpgrade.java` | Generic: moves a channel's fluids up a tier, all or nothing. |
| Cards | `vault/VaultCards.java`, `VaultCardItem.java`, `VaultPushPull.java`, `VaultVoid.java` | Push / Pull, Void and Remote Range rules. Stack and Compacting do not apply to fluids. |
| Index and channel files | `vault/VaultData.java`, `vault/VaultItems.java` | Pattern for `TankData` (index) and `TankFluids` (one file per channel): versioned, raw data kept for unreadable entries, bad slot indexes logged and kept. |
| Channel service | `vault/VaultNetwork.java` | Pattern for `TankNetwork`: obtain, join, leave, re-key with a confirm, team names, lost channels, Locate. |
| Pipe side | `vault/VaultSideHandler.java` | Pattern for `TankSideHandler` on `ResourceHandler<FluidResource>`: null side reads Public only, pins skipped, Void slot. |
| Sides | `vault/VaultSides.java`, `ui/SidesPopup`, `ui/SidesIso` | Sides saved relative to the block's facing; the shared picker. |
| Filter | `vault/VaultFilter.java`, `ui/FilterList`, `ui/FilterEditor` (#120) | Allow / Block list of fluids with `#c:` tag and mod chips. |
| Colour Key | `vault/ColourKeyItem.java`, `VaultBlock.inlayAt` | Same item on the tank's three inlays. |
| Tablet and Terminal | `vault/RiftRemote.java`, `RiftTabletLogic.java`, `RiftListLogic.java`, `RiftTabletData.java`, `RiftTerminalTile.java`, `vault/client/RiftListScreen.java` | Tank channels listed beside vault channels; remote open of the tank screen. Pairs name a channel by id. |
| Kits | `vault/VaultKitItem.java` | The same Vault Upgrade Kits upgrade a tank (pick below). |
| Fluid handling in DA | `generator/CompactGeneratorTile.java` (`FluidStacksResourceHandler`, `FluidUtil`, bucket slot), `grinder/MobGrinderTile.java` (`SnapshotJournal` tank), `ui/XpTanks.java` | Transactions, bucket fill and drain, mB words. |
| Fluid bar | Brandon's Core `GuiFluidTank` (used by `GeneratorScreen`) | Each row's fill bar and the fluid sprite. |
| Screen parts | `ui/SideButtons`, `ui/SidePanel`, `ui/ListColours`, `ui/StatusBox`, `ui/StatusState`, `ui/StatusLine`, `ui/NumberFormat`, `ui/LocateButton`, `ui/SavedSettings`, `ui/KeyHints` | The whole tank screen; no new look parts. |
| Jade, JEI | `compat/DAJadeVault.java`, `compat/JadeLines.java`, `compat/DAJeiVault.java`, `compat/JeiInfo.java` | Same line order; info pages. |
| Config | `vault/VaultConfig.java`, `ConfigBuilders.SERVER`, `Features.java` | `[riftTank]` section, feature switch `riftTank`. |
| Commands | `vault/VaultCommands.java`, `ui/CommandHelp` | `/rift tank ...` beside `/rift vault ...`. |

The Monitor (#107) watches an Energy Core, a Compact Core or a Rift channel; it does not watch vaults, and tanks don't
change it (a tank watch is listed under "Open"). The Crystal Weave's colours are redstone colours on a Weave network
(`weave/RedstoneChannels`), not channels with stores: nothing there changes, and the tank's words say "tank channel"
so the two are not mixed up.

## How the channel model extends to fluids

- A tank's channel is its `VaultKey`: scope, owner (player or team), three colours, tier. Each tier is its own channel,
  as for vaults (run 2g): Red Red Blue Drake and Red Red Blue Wyvern are different stores.
- Tank channels live in their own index (`TankData`), so a tank never sees a vault's items and a vault never sees a
  tank's fluids, even with the same colours. The Colour Key, the colour names, the scope words and the re-key confirm are
  the same.
- Recolouring a tank moves the tank to another channel, never the fluids. A tank channel with fluids and no tanks left
  is "lost": listed on the Tablet and Terminal (Lost section) so its fluids can be taken out, and `/rift tank move`
  puts it on new colours.
- Rule A as for vaults: settings change only at a tank; a remote screen (Tablet, Terminal) can fill and drain only.
- Pipes act as the tank's owner: a tank whose owner left the key's team stops its pipes and cards; a current member may
  take it over.

## Blocks and items

| Id | Shown name | What |
|---|---|---|
| `drake_rift_tank`, `wyvern_rift_tank`, `draconic_rift_tank`, `chaotic_rift_tank` | Drake / Wyvern / Draconic / Chaotic Tank | The block (block entity `rift_tank`), three inlays on the front like the Vault, a window showing the fullest fluid. |
| (none new) | Vault Colour Key | Works on tank inlays too; tooltip says "Vaults and Tanks". |
| (none new) | Vault Upgrade Kits, Push / Pull, Void, Remote Range cards | Work on tanks too. |

No new tablet or terminal: the Vault Tablet and Vault Terminal list both.

## Tiers and capacity (server config, `[riftTank]`)

| Tier | Fluids (tanks a channel has) | mB per fluid | Total | Card slots |
|---|---|---|---|---|
| Drake | 2 | 64,000 (64 buckets) | 128,000 mB | 1 |
| Wyvern | 4 | 256,000 | 1.02M mB | 2 |
| Draconic | 8 | 1,024,000 | 8.19M mB | 3 |
| Chaotic | 16 | 4,096,000 | 65.5M mB | 4 |

- Every fluid is allowed on every tier (no hot-fluid rule).
- Like the Vault: a channel's fluid count only grows; lowering a number in the config never deletes fluid (amounts over
  a lower capacity stay until taken out).
- The model counts mB in an int, so the config caps mB per fluid at 1,000,000,000 (a test checks the cap).
- No double tanks and no capacity card in the first build (picks below).

## Recipes (behind `riftTank`, like the Vault's behind `riftVault`)

Every recipe has the conditions `neoforge:mod_loaded draconicevolution` and `draconicascension:config riftTank`.

| Result | Recipe |
|---|---|
| Drake Tank | Fusion, catalyst `minecraft:cauldron`; Drake Rift Crystal, 2 Draconium Ingots, 2 Buckets; draconium tech, 2M OP |
| Wyvern / Draconic / Chaotic Tank | Fusion, catalyst the tank one tier lower, the same ingredients, tech level and OP as the Vault's tier step (`recipe/rift_vault/<tier>_rift_vault.json`) |
| Tier upgrade in place | The existing Vault Upgrade Kits, used on a placed tank |

JEI shows the fusion recipes in Draconic's category; an info page tells the channel rules.

## Pipes, buckets and cards

- **Fluid capability** (`Capabilities.Fluid.BLOCK`) per side: one `ResourceHandler<FluidResource>` with a slot per
  fluid, filtered by the side's mode, the tank's filter and the owner's access. A null side reads a Public tank only and
  never moves fluid. Kept slots ("Keep for") take only their fluid; pinned slots never give to pipes.
- **Bucket on the block**: right-click with a bucket or any fluid container puts it in or takes the selected fluid out
  (the player's access counts, not the side modes). Sneak-right-click opens the screen as usual.
- **Push / Pull card**: Out sides push into the block next to them, In sides pull; "Here only" or "Every tank"; power
  from a Rift channel or a cable, each working tank with its own OP store (the Vault's rules). Numbers in
  `[riftTank.pushPull]`: 256 OP/t upkeep while it moves fluid, 100 OP a bucket (half of an item's 200 OP), 1,000 mB
  per side every 10 ticks, 1M OP store.
- **Void card**: Always / Only when full, by fluid, pipe inserts only (as the Vault).
- **Remote Range card**: any Vault Tablet reaches the channel from anywhere.
- Stack and Compacting cards are refused on tanks ("Not for tanks"). Public channels hold no cards (as vaults).

## Screens

Brandon's Core screen in the Vault's family (`VaultPanel`, Forged skin), but with the shared side column (#86), since
every new screen uses it.

- **Header**: title only, "Drake Tank: Red Red Blue" (the channel name when it has one).
- **List box** (`ListColours`, sunken): one row per fluid slot: the fluid's sprite, its name, a fill bar
  (`GuiFluidTank` style) and "45.2k / 64k mB" (`NumberFormat.shortNum` plus "mB"; the full numbers with commas in the
  tooltip). Empty rows say "Empty"; a kept row shows the kept fluid greyed with a lock; a locked (unreadable) row says
  so in red. Scrolls past 8 rows (Chaotic has 16).
- **Clicks on a row** (the Vault's habit of clicks on slots): with a filled container on the cursor, click empties it
  in; with an empty one, click fills it from that row; Shift does the whole stack of containers. Alt-click: Keep for
  this fluid on / off (at the tank only). A bucket In slot and Out slot beside the list do the same for hoppers' sake.
- **Player inventory** below, as the Vault.
- **Status box** (`StatusBox`, `StatusState`, mapped in `TankLogic.statusState` with a test): ✔ Ready; ⌛ Push / Pull
  waiting for power, ⌛ Channel full; ✖ Owner left the team (pipes stopped), ✖ Disabled. Click messages follow
  `[screens] messages`.
- **Side buttons**, in the shared order: 1 **Sides** (`SidesPopup`), 4 block action **Sort** (fullest first; skips
  kept and pinned rows), 5 **Settings**, 6 **Info**. Settings is a page like the Vault's: Channel card (colours from the
  palette with Apply / Undo, name, scope), Cards, Filter (fluids, tag and mod chips), Tanks on this channel (with
  Locate), Copy / Paste / Reset. Info: what it does, its numbers, the Guide button.
- **Remote screen** (Tablet, Terminal): the same list and clicks; no side buttons but Info; settings refused (rule A).
- Every window fits 960 x 540 (`TankLayoutTest`, like `VaultLayoutTest`).

### Vault Tablet and Vault Terminal

- The list (`RiftListLogic`) gets tank rows beside vault rows: a small drop icon instead of the chest, fill as
  "45.2k / 128k mB" and a percent, sorted by the same rules (fill uses mB used over capacity). The search also matches
  the word "tank". The All / Public / Team / Personal chips stay; no new chip.
- Pairing a tank works like a vault (right-click the tank with the tablet); a tank pair counts toward the tablet's pair
  limit. Opening costs the same OP; reach and the cross-dimension cost are the same.
- `rift_tablet.dat` is not changed: a pair names a channel id, and the server looks the id up in the vault index, then
  the tank index.

## Jade

Line order as `JADE.md`: channel (colours, tier, scope), "Fluids: 2 of 2 · 45%", up to three fluids with amounts
("Water 45.2k mB"); details: sides, filter, owner (`JadeLines`). Lang keys shared with the screen. A row in `JADE.md`
and `JadeCoverageTest`.

## Comparator

Fill of the whole channel, 0 to 15 (`VaultLogic.comparator` on mB used and capacity).

## Guide, quests, wiki

- GuideME page `machines/rift_tank.md` (Drake to Chaotic, colours, sides, cards, Tablet and Terminal), with the "Not
  craftable yet" note while the switch is off; rows in the Draconic Ascension machines table and the tier ladder.
- About five quests after the Vault's, invisible while off.
- Wiki source `docs/wiki/tank.md` (the wiki session publishes it; `site/` is not edited here).
- `docs/FEATURES.md` row for `riftTank`; `docs/ui/COMMANDS.md` for `/rift tank`.

## Config

- Feature switch `riftTank`, **off** by default, `/da feature riftTank on`, lang keys (`ConfigLangTest`).
- Server config `[riftTank]` in `config/draconicascension-server.toml`: per tier `fluids`, `mbPerFluid`, `cardSlots`;
  `channelDataKB`, `fluidDataKB`; `[riftTank.pushPull]` `upkeep`, `perBucket`, `mbPerSide`, `interval`,
  `store`. The Tablet and Terminal numbers stay in `[riftVault.remote]` (one tablet for both).
- No client config at first.

## Save format

- Index: `data/draconicascension/rift_tank.dat` (`TankData`, version 1): per channel id, key, name, tier, fluid slots,
  card summary, created, owner name, members ("dimension|x|y|z"), mB and slots used for lists.
- Fluids: `data/draconicascension/rift_tank/<uuid>.dat` (`TankFluids`, version 1): the game's data version, then per
  slot `FluidResource` (codec, `.result()`, never `getOrThrow`) and an int amount, Keep for, pinned; the cards. A fluid
  whose mod is gone keeps its raw data, is written back unchanged and its slot is locked. A slot index out of range is
  logged and kept, never used to grow the channel.
- Block entity: key string, owner, sides (relative to facing), filter, Push / Pull "here", the Push / Pull OP store.
- Item (broken block): the colours and settings in a `rift_tank_data` component, one aqua "Saved settings" line
  (`SavedSettings`); untouched tanks still stack. The fluid stays on the channel, not on the item.

**Old saves: nothing changes.** Tanks are new blocks with their own index and files. The vault index, vault channel
files, `rift_tablet.dat`, vault blocks and their items are not touched (Tablet pairs keep their format). No
`Migrations` line is needed; if a later slice moves a tank setting or slot, it gets `Migrations` / `LoadMigrations`
lines with tests.

## Protection

- Who may use a channel: `VaultLogic.mayUse` (Public anyone, Team its members, Personal its player, ops pass).
- New Team and Personal tanks start with every side on In, so a pipe someone puts against it can fill it but never
  drain it until the owner sets Out or Both.
- Null side: reads a Public tank only, never moves fluid.
- Re-key asks first when the old or new channel has fluid; a tier upgrade asks first and is refused when the fluids
  don't fit (nothing moves).
- Breaking a tank never loses fluid (it is on the channel). Blast resistance and break time as the Vault's tier
  (`ui.BreakTimes`).
- Data budget per channel (fluids with components) so a channel can't grow the save without limit; packets keep the
  Vault's size limits and `NetRate` limits.
- Ops: `/rift tank list | show | move` (lost channels, re-key), as `/rift vault`.

## Slices in build order

Each slice builds and passes `build runGameTestServer` alone; the switch stays off until the last.

| # | Slice | Needs the real client | Tests |
|---|---|---|---|
| 1 | This plan | No | `PublicRepoTest` |
| 2 | `TankLogic` (tier numbers, int cap, card kinds allowed, status state, comparator), `VaultModel<String>` as a fluid store (capacity per tier, Keep for, pins, locked, budget), `TankConfig`, feature switch `riftTank` (off) | No | `TankLogicTest`, `TankModelTest`, `FeatureSwitchesTest`, `ConfigLangTest` |
| 3 | `TankData`, `TankFluids`, `TankNetwork` (obtain, join, leave, re-key, lost), `/rift tank` commands | No | `TankFilesTest` (round trip, unreadable fluid kept raw, bad index), `CommandHelpTest`; GameTest: save, reload, same fluids |
| 4 | Block, tile, item, inlays and Colour Key, per-side fluid handler, filter, bucket click, re-key confirm, saved settings, comparator, Jade, lang; placeholder art | No | GameTests: two tanks on one key share fluid; another tier is another store; recolour moves the tank not the fluid; side modes In / Out / Off; Personal tank refuses another player's bucket; null side; broken tank keeps the fluid on the channel. `JadeCoverageTest`, `LangKeysTest` |
| 5 | Screen: list box, row clicks, bucket slots, status box, side column (Sides, Sort, Settings, Info), settings page | Yes: look | `TankLayoutTest`, status mapping test, `ListColoursTest`, `StatusColourTest`; owner checks in game |
| 6 | Cards on tanks (Push / Pull, Void, Remote Range; Stack and Compacting refused) and the tier upgrade (kits, fusion) | No | `TankCardsTest`; GameTests: push / pull with and without power, Void both modes, upgrade moves fluids, refused when full |
| 7 | Vault Tablet and Vault Terminal: tank rows, pairing, remote open | Yes: look | `RiftListLogicTest` (tank rows, fill in mB, search "tank"); GameTests: pair and open a tank, reach, pair limit shared |
| 8 | Recipes behind the switch, JEI info, guide page, quests, wiki source, `FEATURES.md`, `COMMANDS.md` | Look only | `GuideNamesTest`, `QuestFilesTest`, `PublicRepoTest` |
| 9 | Renderer (inlays, fluid window), block and item art; in-game check; switch on | Yes | owner |

Art needed (own art only): a tank model and textures per tier (the Vault's frame with a glass front), item models. The
Vault's art tool is the starting point; the PC hub exports it.

## Picked for the owner

| Question | My pick | Other options |
|---|---|---|
| Shown names | Drake / Wyvern / Draconic / Chaotic **Tank** (ids `*_rift_tank`), matching "Drake Vault" | "Drake Rift Tank"; "Drake Fluid Vault" |
| Same colours on a vault and a tank | Two different stores (own index) | One channel holds both items and fluids (one list row, a vault index migration) |
| Fluids per tier | 2 / 4 / 8 / 16 | 1 / 2 / 4 / 8; one fluid per tier, like a plain tank |
| mB per fluid | 64 / 256 / 1,024 / 4,096 buckets | Half or double; a capacity card (the Stack card idea) instead of big tier numbers |
| Capacity card | None at first | Reuse Stack cards as a capacity multiplier (needs long amounts) |
| Fluid types by tier | Every fluid on every tier | Hot fluids (lava and hotter) only from Wyvern |
| Double tanks | No | Yes, as double vaults (twice the fluids) |
| Drake recipe | Fusion on a Cauldron: Drake Rift Crystal, 2 Draconium Ingots, 2 Buckets, 2M OP | Fusion on DE's Draconium Chest as the Vault; a crafting-table recipe |
| Upgrade kits | The Vault Upgrade Kits also upgrade tanks | Own Tank Upgrade Kits (3 items, 3 recipes) |
| Cards | Same card items; Push / Pull, Void, Remote Range work on tanks | Own fluid cards |
| Push / Pull cost | 256 OP/t upkeep while moving, 100 OP a bucket, 1,000 mB a side every 10 ticks | Same per-bucket cost as per item (200 OP) |
| Amounts on screens | mB with `shortNum` ("45.2k mB"), full in the tooltip (the issue says mB) | Buckets ("45.2 B") above 1,000 mB |
| Tablet list | Tank rows mixed with vault rows, drop icon, no new chip | A Vaults / Tanks chip; a separate Tanks tab |
| Tablet pairs | Shared limit (a tank pair counts like a vault pair) | Separate tank pair limit |
| Bucket on the block | Right-click puts in / takes out | Screen only |
| Side column | Shared `SideButtons` with Info (the Vault keeps its own tab) | The Vault's own side tab and no Info |
| Feature switch | `riftTank`, off until tested in game | Under `riftVault` |

## Risks and open questions

- **Int amounts**: `VaultModel` counts in int. Fine up to the config cap (1,000,000,000 mB a fluid); a capacity card
  would need a long model first.
- **Mods with odd fluids**: fluids with big components fill the data budget; refused with a message, never lost.
  Fluids from a removed mod lock their row (kept raw), as vault items do.
- **Pipe load**: many pipes on many tanks of one channel all hit one store; it is one map lookup a call, like the
  Vault. Push / Pull rounds stay every 10 ticks.
- **Tablet list size**: tank rows add to the list packet (400 kB limit); a player with many channels might hit it.
  Same cap as now; checked in the Tablet GameTest.
- **Screen look**: the row list, the fluid sprites on the light and dark themes and the Forged skin with the shared
  side column need the owner's look in game (slice 5).
- **Name clash**: "Vault Colour Key", "Vault Tablet", "Vault Terminal" and "Vault Upgrade Kit" now also serve tanks.
  Tooltips say so; renaming them is a separate question (shown names only, ids stay).
- Open for later: a Monitor tank watch (fill alarms, comparator from afar); Crystal Weave fluid cards (not planned);
  a creative tank.
