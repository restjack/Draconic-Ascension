# Crystal storage: research notes (nothing built)

Idea: chests that share an inventory over a "channel", plus a tablet that can open several of them remotely.
Date: 2026-12-03. Status: discovery.

## What the pack already has

| Mod | How it links | Size | Remote access | Notes |
|---|---|---|---|---|
| DimStorage 10.0.2 (Dimensional Chest/Tank) | Frequency = channel number + optional owner (private) | 54 slots (fixed), tank too | Dimensional Tablet: bound to ONE chest; also auto-collects listed blocks (dirt, cobble...) into it | Lock button, owner button, auto-eject to block below. Config can ban frequencies/private. |
| Enderthing 1.10.3 | Key item (any item as the "key") on a vanilla ender chest; global or private | 27 (ender chest) | Ender Pack opens one key's inventory | Security card for private automation. |
| Draconium Chest (DE) | none (plain chest) | 260 slots + 3x3 crafting + 5 furnace slots + capacitor | none | Our tier base and look. |
| Ender Storage (old mod, not in pack) | 3 wool colours = frequency; diamond = personal | 27, pouches, tanks | Ender Pouch per frequency | Colour code is the fun part. |

So "one shared inventory per channel, open from anywhere" already exists twice. Our version needs a reason to exist:
tiers, the tablet picking among many chests, and the Draconic look.

## What we can reuse in DA

- **Draconic Tablet** (`tablet/`): already a tiered item (Drake to Chaotic) with a UUID, data saved per tablet in
  `TabletData` (world SavedData), screens with pages (`gadget/client/Tablet*Page.java`), energy, fusion upgrade that
  keeps the UUID. A "Storage" page fits next to Points/Portal/Capture/Settings. No new item needed.
- **SavedData keyed by id** (`TabletData`, `PedestalData`): same pattern for channels; storage lives in the world, not in
  the block, so breaking a chest loses nothing (DimStorage works this way).
- **Feature switch** (`Features.java`): new key, default off until 80%.
- **Fusion upgrade data transfer** (`IFusionDataTransfer`): chest upgrade keeps its channel.

## Design choices to make

1. **Channel key.** (a) number like DimStorage; (b) three-colour code like Ender Storage, but with Draconic dyes or
   crystals; (c) a name typed in the tablet. Recommend (b)+(c): colours on the block for the look, name in the tablet list.
2. **Public/private.** Owner-only, team (FTB Teams is in the pack), or public. Recommend owner + FTB team.
3. **Size per tier.** Proposal (rows of 9): Drake 54, Wyvern 108, Draconic 162, Chaotic 260 (= Draconium Chest).
   What happens when two chests of different tiers share a channel? Recommend: size belongs to the channel, set by the
   highest tier ever placed on it (never shrinks, so no item loss).
4. **Tablet pairing.** Tablet keeps a list of paired channels (shift-click a chest to pair). Max per tier, e.g.
   Drake 1, Wyvern 3, Draconic 6, Chaotic 12. UI: list on the left, chest grid on the right, like the Points page.
5. **Energy.** Opening remotely costs tablet charge (it already has energy); cross-dimension costs more?
6. **Extras, later only:** auto-collect (DimStorage does it), tank version, smelting/crafting from the Draconium Chest,
   Refined Storage link (RS is in the pack: an item handler on the block already makes it work with RS external storage).

## Rough size

Block + block entity + menu + channel SavedData + tablet page + recipes + quest + wiki. Similar to the pedestal job.
Biggest risks: menu sync for 162/260 slots (scrolling screen), and item loss on channel resize: test both first.

## Open questions for Eli

- New block, or a fusion upgrade of the DE Draconium Chest into a "linked" one?
- Colours, number, or name for channels?
- Should a tablet only open chests, or also push items into them (like DimStorage's auto-collect)?
- Do the different tiers share one channel space, or is each tier its own network?

## Decisions (Eli, 2026-12-03)

1. **New block, tiered** Drake to Chaotic. Fusion upgrade between tiers keeps the channel. DE's Draconium Chest untouched.
2. **Channel = 3-colour code on the block + a name** shown in the tablet list.
3. **Tablet opens only**: pair, list, switch, open. No auto-collect (DimStorage covers it).
4. **One shared network** for all tiers. Channel size = highest tier ever placed on it, never shrinks.

Still to set when the job is written: slot counts and pairing limits per tier (proposals above), what the colours are
made from, owner/team rule, energy cost of remote open.

## Picked for v1 (Eli, 2026-12-03)

QoL:
1. Search box in chest and tablet screens (name, @mod, #tag).
2. Sort + "fill existing stacks" buttons.
3. Favourite / recent channels in the tablet.
5. Rename/recolour, done AT THE CHEST only (no accidental change from the tablet).
7. Jade + item tooltip: channel name, colours, owner, tier, fill.
9. Safe guards (many): broken chest keeps colours+name, items stay in the channel, warnings. See list below.
10. Lost-channel recovery: admin command + tablet page listing channels with items but no chest.

Creative:
1. Rift chest look: rift texture inside the lid, glowing colour inlays, rift sound at the chest on remote open.
5. Shared base terminal: wall block listing the team's channels.
9. Fusion upgrade animation: lid burst, channel grows.

Already in DA, reuse: tablet fits a Curios slot (`TabletItem.canEquip`) and has hotkeys (`TabletClient`: wheel, open,
back, home). Add one more: "open storage page / last channel".

## Extra ideas (Eli's + follow-ups)

- **I/O side config** per chest: each side Off / Insert / Extract / Both, plus a master "allow export" toggle.
  Lets a channel be a deposit-only drop box at one base and a full chest at another.
- **Per-chest filter** for inserts (whitelist of items), so hoppers/pipes only push what belongs.
- **Pull/push modes** (later): chest actively pulls from the block behind it or pushes to a chosen side.

## Safe guards list (draft)

- Size never shrinks; downgrade impossible.
- Breaking a chest never drops channel items; tooltip says so.
- Renaming/recolouring into a channel that already exists asks to confirm ("join channel X with N items?").
- Recolour of a chest with items moves only that chest, never the items.
- Last chest on a channel removed: channel kept, listed in recovery.
- Owner/team check on open, insert and extract (pipes too, via the owner of the chest).
- Feature switch off: chests still open, no new recipes (same rule as other features).
- Channel data versioned (like TabletData).

## Names (Eli, 2026-12-03)

- Chest: **Rift Vault** (Drake / Wyvern / Draconic / Chaotic Rift Vault).
- Tablet: **Rift Tablet**, a separate item for vault access (own Curios slot use, own hotkey).
  Decided: kept separate. The Draconic Tablet gets no Vaults page.
- Channels: "Rift Network" in text.

## Second idea round: picks (Eli, 2026-12-03)

Recipes/progression:
- Drake vault = Draconium Chest + Drake Rift Crystal (fusion).
- Tier upgrades by fusion with DE tier cores.
- Rift Tablet from a Drake Tablet frame + Rift Crystal.
- Pairing free; remote open costs energy.
- Chaotic tier needs a Chaos Shard.
- Recipes follow the feature switch.
- JEI: colour-key recipe + channel info page.
- Config: slot count per tier.

Look/sound:
- Rift swirl inside the open lid, tinted by tier.
- Three glowing colour inlays; pulse when someone else has it open.
- Slow lid, hum + rift whoosh.
- Remote open: shimmer at the vault.
- Tier trim colours (Drake orange, Wyvern purple, Draconic gold, Chaotic black/red).
- Item model shows the colour code.
- Tablet screen: animated rift background.
- Emissive inlays (glow in the dark).
(Skipped: fill glow, join flash.)

Automation:
- Item handler per side, following side I/O.
- Refined Storage external storage.
- Pipes, conduits, hoppers.
- Comparator = channel fill.
- Insert whitelist per vault.
- Jade shows the side config.
- Sophisticated Backpacks deposit/restock via the handler.
(Skipped: redstone lock, rate limit, FTB Quests task.)

Server/performance:
- One SavedData for all channels.
- Channels loaded only when used.
- FTB Teams ownership: owner / team / public, set at the vault.
- Admin command: list, move, recover.
- Live sync for several viewers.
- No chunk loading needed.
- Versioned data, temp file then swap.
(Skipped: change log, per-player channel cap.)

Rift Tablet:
- Hotkey toggles: press opens the tablet, press again closes it.
- List: name, colours, tier, fill bar, dimension.
- Favourites + recent on top; long-press unpair.
- Pair: shift + right-click a vault; clear message when locked/unknown.
- Curios slot.
- Shift-click transfer, sort, fill stacks.
- Pairings saved in world data by tablet id; recovery command.
(Skipped: cross-vault search, per-tier pair limit, energy-by-dimension detail.)

## Inspiration: Sophisticated Storage 1.5.136 (in pack)

What it has (from its jar): chests/barrels/shulkers in Copper > Iron > Gold > Diamond > Netherite; tier upgrade items
used on the placed block (no breaking); upgrade slots with ~40 upgrades (stack, filter, hopper, pickup, magnet, void,
compacting, compression, crafting, stonecutter, smelting, feeding, pump, jukebox, alchemy, infinity); Packing Tape (pick
up a full chest); Paintbrush + Decoration Table (recolour wood/trim); Storage Controller + Link + Connector (one GUI for
a group of chests), Storage Input/Output/I/O; slot memory (lock a slot to an item), no-sort slots; settings tab in GUI.

Fits Rift Vault (candidates):
1. **Upgrade slots** on the vault (channel-wide, so every vault on the channel gets them): stack, filter, void, compacting.
   Our own Draconic versions, not theirs.
2. **Stack upgrade** per tier instead of more slots: Chaotic channel stacks x8. Keeps screens small (fixes the 260-slot
   scrolling risk).
3. **Tier upgrade in place**: right-click a placed vault with an upgrade item, as well as fusion.
4. **Slot memory**: lock a slot to an item so it always refills there; settings tab in the vault screen.
5. **No-sort slots**: sort button skips them.
6. **Paintbrush idea for colours**: one "Rift Tuner" tool sets the three colours on a placed vault (only at the vault,
   matches the rename-at-chest rule).
7. **Settings tab** for side I/O, owner/team, export toggle, in one place like theirs.
8. **Void upgrade** on a channel: delete listed overflow items (opt-in, replaces the risky overflow idea).
9. **Crafting tab** in the vault screen (3x3), like their crafting upgrade.
10. **Controller-style terminal** = our creative idea 5 (wall terminal listing team channels).
Avoid copying: their names, textures, the upgrade-tier ladder. Keep the Draconic tier path.

Picked (Eli, 2026-12-03): 1 upgrade slots (channel-wide), 2 stack upgrades by tier, 3 tier upgrade in place (plus
fusion), 4 slot memory, 5 no-sort slots, 7 settings tab, 8 opt-in void upgrade, 9 crafting grid behind a button,
10 wall terminal. Skipped 6 (Rift Tuner): colours set by right-clicking an inlay with a colour key, Ender Storage style.

## Channel identity and privacy (Eli, 2026-12-03; proposal for colours)

Confirmed: no-sort slots (5) and wall terminal (10). Channels are named and set Public / Team / Personal.

Decided (Eli): a channel's key = **scope + 3 colours**.
- Public: colours only. Anyone with the same colours shares it.
- Team: FTB team id + colours. Same colours in another team = a different channel.
- Personal: player UUID + colours. Every player has the whole colour space privately, so two players can both use
  red-red-blue and never meet.
Name = label on the channel (shown in the tablet, terminal, Jade); not part of the key, so renaming never moves items.
Look: a lock gem on the latch shows the scope: none = Public, team gem = Team, owner gem = Personal (Ender Storage
uses a diamond on the latch for personal). Jade/tooltip names the owner or team.
Change scope only at the vault, by the owner; changing it moves the vault to another channel, never the items
(safe-guard: confirm screen shows "you will leave channel X (N items)").
