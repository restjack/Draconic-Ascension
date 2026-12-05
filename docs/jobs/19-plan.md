# Job 19, part 1 (`feat/rift-vault`): step 1 plan

I read `origin/main` at 9e75e91 in `/work/da-vault-read`, plus the NeoForge 26.1.2.126 jar, the MC 26.1.2 sources in the Gradle cache, and the jars in `/work/Draconic-Ascension/libs`. No code, no branch, no file writes.

Six things need the hub's answer before step 2:
- **Storage layout:** the brief's single SavedData file, or the per-channel files I propose (Clash 1).
- **Stack multiplier:** built into the tier, as I propose (Clash 5).
- **Lock gem:** a visual only, or a real item.
- **In-place tier-up:** kit items, or something else.
- **Data limits:** 1 MB per channel and 64 KB per item.
- **Guide page:** a short one in part 1, which the tests force (Clash 9).

## 1. Files

New package `dev.restjack.draconicascension.vault`, built like `grinder/` and `pedestal/`. About 5,600 lines of Java and 1,500 lines of resources.

**Pure logic, no Minecraft imports, so it can be unit-tested (about 850 lines)**
- `VaultLogic.java`: tier names, slot and multiplier tables, side I/O rules, scope and access rules, comparator maths.
- `VaultKey.java`: a record of scope, owner or team UUID and 3 colours, with a stable string form and parse.
- `VaultModel.java`: the channel inventory, generic over the item key type. Insert and extract with a simulate option, capacity per slot, grow-only resize, sort, fill existing stacks, slot memory, no-sort slots, the data budget and the fill level.
- `VaultSearch.java`: parses and matches the search box (name, `@mod`, `#tag`).

**Server side (about 2,900 lines)**
- `RiftVaults.java`: registers the 4 tier blocks and items, the block entity, the menu, the components, the colour key, the 3 kits, the config, the capabilities and the creative tab. One line goes in `DraconicAscension.java` next to `MobGrinders` (`DraconicAscension.java:60`).
- `VaultConfig.java`: a SERVER config `draconicascension-vault.toml` with slots, multiplier and limits per tier. NeoForge syncs SERVER configs itself, as `MobGrinders.java:137-139` relies on, so `TuningSync` needs no change.
- `VaultData.java`: the SavedData, versioned, with a migration step like `RiftData.java:96-99`, using a level-aware codec (Clash 2).
- `VaultChannel.java`: id, key, name, tier, slot count, members (`dim|pos`), created time and settings, wrapped round `VaultModel`.
- `VaultStorage.java`: one `ResourceHandler<ItemResource>` plus `SnapshotJournal` per channel, the same pattern as `MagnetTile.java:368-389`. Every vault, menu and pipe uses this one object.
- `VaultSideHandler.java`: the per-side view. It applies the side mode, the export toggle, the whitelist and the vault owner's access, and looks up the channel again on every call.
- `VaultAccess.java`: owner, team and op checks through `RiftTeams.of/same` (`RiftTeams.java:24-49`) and `RiftEngine.admin` (`RiftEngine.java:133`), cached for one tick.
- `VaultLive.java`: runtime only. Loaded vaults per channel, viewer counts, comparator updates once per tick, and closing menus when a channel is re-keyed or resized.
- `VaultBlock.java`: facing, comparator, hit test for the 3 inlays and the latch, tooltip.
- `VaultTile.java`: extends `TileBCore`. Holds the key, owner, side config, export toggle, whitelist and lid state. Joins and leaves the channel's member list, writes the data component, gives Jade its data, and implements `GadgetNet.Screen` for the confirm flow (`GadgetNet.java:16-21`).
- `VaultItem.java`: the block item. `IFusionDataTransfer` keeps the key on tier-up, like `Pedestals.java:97-106`. Tooltip says "items stay in the channel".
- `VaultKitItem.java`: in-place tier-up, the same flow as `InjectorKits.java:104-153` (`onItemUseFirst`, then `setBlock`).
- `ColourKeyItem.java`: a colour component, 0 to 15.
- `VaultMenu.java`: extends `DETileMenu` like `GrinderMenu.java:11`. Channel slots, player inventory, the crafting 3x3 and its own quick-move. Screen actions use the built-in `sendPacketToServer(id, buf)` (CCL `ModularGuiContainerMenu`), so no new payload is needed.
- `VaultSlot.java`: a `ModularSlot` over `IItemHandler.of(storage)`. It reports the slot capacity and limits one pick-up to the item's normal max stack (Clash 5).
- `VaultCommands.java`: `/rift vault ...`. It registers a second `rift` root, which Brigadier merges with the existing one, so `RiftCommands.java:25` is not touched.

**Client (about 1,400 lines)**
- `client/VaultClient.java`: registers the screen, renderer, special item renderer and confirm handler. One line goes in `DraconicAscension.java:64-82`.
- `client/VaultScreen.java`: Brandon's Core `ContainerGuiProvider` like `GrinderScreen.java:62`, using `ScreenKit`, 320x240. Grid plus scroll, search, sort, fill, settings tab, crafting button, status line.
- `client/VaultConfirmScreen.java`: the join and leave confirm.
- `client/VaultRenderer.java`: lid, rift swirl, inlays, lock gem, tier trim, the pulse while someone else has it open.
- `client/VaultItemRenderer.java`: the colour code on the item, the same pattern as `RiftItemRenderer` (registered at `RiftClient.java:26`).
- `client/VaultShots.java`: screen export, like the other `*Shots` classes.

**Compat (about 120 lines)**
- `compat/DAJadeVault.java`, plus 2 lines in `DAJade.java:38-52`. `OptionalModsTest.isJadeFile` already matches the name.
- `compat/DAJei.java`: subtypes for the colour key's component.

**Resources (about 1,500 lines)**
- 4 blockstates, the block and item models, 8 item definitions (4 vaults, 1 key, 3 kits).
- 4 loot tables with `copy_components` of `rift_vault_data`, like `loot_table/blocks/wyvern_mob_grinder.json`.
- Pickaxe tag.
- `sounds.json`. DA registers no sounds yet, so this is the first. It points at vanilla events until real audio exists.
- Placeholder textures.
- About 130 lang lines.
- `recipe/rift_vault/`: 4 fusion, 3 kit and 16 colour-key recipes.
- A short guide page in both formats: `guide/machines/rift_vault.md` and `entries/machines/rift_vault.json` (Clash 9).

**Changed files**
- `Features.java:24-45`: add `riftVault`, off.
- `docs/FEATURES.md`: a row in both tables.
- `FeatureSwitchesTest`: 21 → 22 at line 103, a `rift_vault` folder entry (line 46), an `OFF_PAGES` entry (line 63).
- `en_us.json`.

## 2. Not decided yet: proposals

**1. Slots and stack multiplier.** The grid is 15 columns × 18 px = 270 px, with 6 rows visible (108 px). Header, grid, player inventory and status line add up to about 226 of the 240 px.

| Tier | Slots | Rows | Scroll | Multiplier | Stack-equivalents | Most items |
|---|---|---|---|---|---|---|
| Drake | 60 | 4 | none | x1 | 60 | 3,840 |
| Wyvern | 90 | 6 | none | x2 | 180 | 11,520 |
| Draconic | 135 | 9 | 3 rows | x4 | 540 | 34,560 |
| Chaotic | 180 | 12 | 6 rows | x8 | 1,440 | 92,160 (180 × 512) |

- Chaotic is about 5x the 260-slot Draconium Chest. No screen scrolls more than one page.
- The multiplier applies only to items whose max stack is above 1. Tools stay one per slot, which avoids huge tool stacks.
- Part 3's stack upgrade would then double this, capped by tier.

**2. Colour key.** One item, `rift_colour_key`, in the 16 dye colours, with the colour in a component. That gives 4,096 codes per scope.
- Recipe: shapeless, 1 Draconium Ingot + 1 dye → 2 keys of that colour. Draconic material, cheap, and every colour shows in JEI.
- The key is not used up, like a tool.
- Crystal tints would add nothing that dyes don't.

**6. Leaving a team.** A Team channel belongs to the team.
- A player who leaves loses access at once. Their items stay with the team.
- Vaults the leaver placed keep their channel, but automation (which acts as the vault owner) stops. Jade shows "owner left the team".
- Any current team member can press "Take over" in the settings tab to become the vault owner.
- A team that is gone leaves its channels listed as orphans for admin recovery.
- Personal means that UUID only. Ops can always get in.

**8. Ids.**
- Blocks and items: `drake_rift_vault`, `wyvern_rift_vault`, `draconic_rift_vault`, `chaotic_rift_vault`.
- Block entity and menu: `rift_vault`.
- Items: `rift_colour_key`, `wyvern_rift_vault_kit`, `draconic_rift_vault_kit`, `chaotic_rift_vault_kit`.
- Components: `rift_vault_data` (CustomData), `rift_colour` (int).
- SavedData: `draconicascension:rift_vault` (the index), plus `rift_vault/<uuid>` per channel (Clash 1).
- Command: `/rift vault list [public|team|personal|<player>]`, `info <channel>`, `orphans`, `move <channel> <scope> [owner] <c1> <c2> <c3>` (re-key; refused if the target key is in use), `recover <channel> [player]` (gives a Drake vault keyed to that channel). All need permission level 2.
- Config: `draconicascension-vault.toml`. Recipe folder: `rift_vault/`. Sounds: `block.rift_vault.open`, `.close`, `.hum`.

**5, as far as part 1 touches it (in-place tier-up).** Right-click with a kit. Each kit is a fusion recipe whose catalyst is the DE tier core and whose ingredients match that tier's fusion upgrade:
- Wyvern: 2 Wyvern Cores + 2 Draconium Blocks + Drake Rift Crystal. Wyvern tech, 16M OP.
- Draconic: 2 Awakened Cores + 2 Awakened Draconium Blocks + Wyvern Rift Crystal. 128M OP.
- Chaotic: 2 Chaotic Cores + 2 Chaos Shards + Draconic Rift Crystal. 1,024M OP.

The vault fusion recipes use the same sets plus the lower vault as catalyst. Drake: Draconium Chest catalyst + Drake Rift Crystal + 2 Draconium Ingots + 2 Ender Eyes, Draconium tech, 4M OP. Energy follows `generator/*.json`.

**Other open points I found**
- **Lock gem:** a visual only. Scope is set in the settings tab by the owner, so no gem items or recipes.
- **Who changes what:** name and colours by anyone with access to the vault's channel; scope only by the vault owner.
- **Lower-tier vault on a bigger channel:** it shows the whole channel, which follows from "one network". So a vault's tier only raises channel size.
- **Crafting grid:** belongs to the open screen and goes back to the player on close, like a crafting table. It is never stored in the channel.
- **Slot memory and no-sort:** saved on the channel, because the slots are the channel's.
- **Insert whitelist:** up to 18 items per vault. The handler is built in the first step-2 run, the screen for it in the second.
- **Comparator:** used slots ÷ slots.
- **Empty channels:** a channel with no items and no vaults is deleted. One with items is kept as an orphan.
- **Two switches?** Vault recipes use Rift Crystals, so they could also carry `rift`, like `sensor/chaotic_sensor.json`. Proposal: `riftVault` only, since `rift` is on.

## 3. Clashes

1. **"One SavedData for all channels, loaded on first use."** A SavedData loads whole on `computeIfAbsent` and stays cached. The whole file is re-encoded on the main thread at every save if any channel changed (`SavedDataStorage.collectDirtyTagsToSave`), so lazy loading per channel isn't possible with one file.
   - Proposal: one small index SavedData (keys, names, owners, tier, item counts, members) plus one SavedData file per channel, id `rift_vault/<uuid>`. NeoForge supports subfolders (the comment in `SavedDataStorage.tryWrite`).
   - Fallback if the hub keeps one file: the per-channel limits in section 4.
2. **TabletData's codec pattern has no registry access** (`TabletData.java:142-144`: `CompoundTag.CODEC.xmap`). Items need registry ops. Use NeoForge's level-aware `SavedDataType(id, Factory, Factory<Codec>)` (`SavedDataType.java`, the "Neo" constructor) and pass `level.registryAccess()` into load and save.
3. **ItemStack codec caps count at 99** (`ItemStack.MAP_CODEC`: `intRange(1, 99)`). Saving 512 would make `getOrThrow` crash the save. NeoForge's `ItemStacksResourceHandler` serializes through that same codec, so it can't be used either. Store `ItemResource.CODEC` plus an int count. The network stream codec writes a VarInt, so counts above 99 sync fine.
4. **IItemHandler is deprecated for removal** (`@Deprecated(since="1.21.9", forRemoval=true)` in 26.1.2.126). Automation uses `ResourceHandler<ItemResource>`, as `Pedestals.java:132` and `MagnetTile.java:78` do. But Brandon's Core / CCL `ModularSlot` still extends `SlotItemHandler` (IItemHandler only). So the one deprecated bridge, `IItemHandler.of(storage)`, sits in `VaultSlot` alone and can be swapped in one file later.
5. **Vanilla pick-up takes the whole slot.** `Slot.tryRemove` (`Slot.java:128-135`) would put 512 items on the cursor. `VaultSlot.remove` clamps to the item's max stack, and `quickMoveStack` is our own. The model tests cover this.
6. **"Temp file then swap" already happens.** `SavedDataStorage.tryWrite` → `IOUtilities.writeNbtCompressed` writes atomically, and the read side cleans up temp files. No code needed.
7. **`setRemoved` also fires on chunk unload.** Leaving the member list must happen in `preRemoveSideEffects` (`BlockEntity.java:264`), as `MagnetTile.java:743` and `RiftDeviceTile.java:166` do. Wrench pick-up (`Dismantle.java`) goes through the same removal and `getDrops`, so the key travels with the item.
8. **FTB may only be named in `RiftTeams` and `WardFtb`** (`OptionalModsTest.java:87`). The vault uses `RiftTeams.of` and `same`, which also give a scoreboard or `/rift party` fallback without FTB, and work for offline owners (`RiftTeams.java:62`).
9. **The tests force docs into part 1.**
   - `FeatureSwitchesTest` requires a guide page in both formats with the "Not craftable yet" note for every off feature (lines 166-180). So part 1 needs a short page, which part 3 expands.
   - `JeiInfoTest` needs `jei.draconicascension.info.rift_vault`, `rift_colour_key` and `rift_vault_kit`.
   - Every recipe needs a `neoforge:mod_loaded` condition next to the switch (line 121).
   - `riftVault` must gate at least one recipe (line 147).
   - Quests can wait for part 3; if added, they must be invisible.
10. **Brandon's Core screens are available.** `GrinderScreen.java:62` and `GrinderMenu.java:11` show the pattern; DE's `DraconiumChestGui` already handles 260 slots.
11. **Packet size.** The full inventory goes in one packet, and vanilla allows 2 MB compressed / 8 MB uncompressed (`CompressionDecoder.java:13-14`). A channel full of book-heavy shulkers could kick players, so each channel needs a data limit (section 4).
12. **Shared storage across chunks and dimensions.** No chunk loading is needed: vaults only point at world data.
    - Dupes are avoided only if every path goes through the one `VaultStorage` and one journal. A pipe that extracts from vault A and inserts into vault B on the same channel, then rolls back, must restore one shared state.
    - Mutators refuse calls that are not on the server thread (return 0), in case a threading mod runs dimensions on other threads.
13. **Draconium Chest as the fusion catalyst.** DE keeps its `main_inv` with `setInternalManaged` and no `saveTile`, so its items drop on break and the catalyst item should carry no inventory. Eli should check this in game, so no items vanish in fusion.
14. **Capability caching.** Pipes keep the handler, so the handler looks up the channel each call. Changing the key or side config calls `level.invalidateCapabilities(pos)`. Client side returns null.

## 4. Safety

- **One copy of every item.** Items live only in the channel's `VaultStorage`. Block entities, items and menus hold a key, never a copy. Menus point their slots straight at the storage, the way the ender chest does, and all work happens on the server thread.
- **Breaking a vault** (pickaxe, explosion that survives, wrench) drops a vault item carrying key, name, scope, owner and side config. The channel keeps its items. If it was the last vault, the channel is listed by `/rift vault orphans` and can be re-keyed or recovered.
- **Size never shrinks.** The channel stores its own slot count and tier. Effective size = max(stored, config for that tier). Lowering the config never deletes anything: slots over capacity stay and can only be emptied.
- **Resize** appends slots and never reorders them. Open menus on that channel are closed with a status message, so slot lists rebuild cleanly.
- **Re-key.** Changing colours or scope moves only the vault. Each step is stated by the server, confirmed with a nonce, and re-checked on "yes" (same vault, same key in hand, in reach, owner for scope).
  - If either channel holds items, the confirm screen says "join channel X (N items)?" or "you will leave channel X (N items)".
  - Menus opened through that vault close (`stillValid` compares channel ids).
- **Access** is checked on open, insert and extract. Pipes act as the vault owner, and the check is cached one tick. Ops always get in.
- **Switch off:** recipes don't load. Blocks, items and kits stay registered and keep working; placed vaults open and keep their automation.
- **Saving.** Each slot is encoded with `.result()`, never `getOrThrow`. An item that won't decode (its mod was removed) is kept as raw NBT, written back unchanged, and its slot stays locked. Nothing is ever dropped silently. Reading saved data has no size cap in MC (`NbtAccounter.unlimitedHeap`, `SavedDataStorage.java:126`), so our own limits keep files sane.
- **Limits, both in the config.**
  - A data limit per channel, default 1 MB of encoded components. This keeps the open-screen packet well under 2 MB compressed. The size is measured once per new kind of item and cached.
  - A per-item limit, default 64 KB. Inserts over either limit are refused, with a status line or nothing moved for pipes.
  - Most items per channel: Chaotic 180 × 512 = 92,160. Plain items cost about 50 bytes per slot, so about 9 KB for a full Chaotic channel.

## 5. Unit tests (JUnit and Gson only, no Minecraft classes)

- `vault/VaultModelTest`:
  - insert, extract and simulate leave the state unchanged on simulate
  - capacity × multiplier, with non-stackables staying 1
  - resize never shrinks, and a lower config keeps the over-capacity counts
  - sort skips memory and no-sort slots and moves every item exactly once (totals checked before and after)
  - fill-existing
  - routing to memory slots
  - the data limit refuses an insert
  - the clamp on pick-up to max stack
  - fill and comparator values
  - a random insert/extract sequence keeps the totals (dupe and loss check)
- `vault/VaultKeyTest`:
  - same colours in different scopes or owners give different keys
  - the string form round-trips, and bad strings are refused
  - renaming leaves the key alone
- `vault/VaultLogicTest`:
  - side I/O table (Off / Insert / Extract / Both × the export toggle × the whitelist)
  - access matrix (Public, Team, Personal × owner, member, left team, op)
  - the leave-team rule
  - tier and slot tables, and the confirm rules (when to ask)
- `vault/VaultSearchTest`: name, `@mod`, `#tag`, mixed queries, case.
- `vault/VaultFilesTest`, like `PedestalFilesTest`:
  - each tier has a blockstate, item definition, loot table with `copy_components`, and recipe
  - both guide pages show all 4 tiers
  - Patchouli fusion pages match the recipes
- Updated: `FeatureSwitchesTest` (22, folder, off page). `LangKeysTest` gets a `FAMILIES` entry if messages are built from codes.

## 6. Step-2 split

Two runs on `feat/rift-vault`. Each ends with a green `./gradlew build` and a report.

**Run 2a, "safe storage":**
- the feature switch, config and pure model with its tests
- SavedData, channel and storage
- the 4 tiers, the colour key, the kits and fusion data transfer
- scope and access, the side handler, whitelist logic and comparator
- confirm flow, admin command and Jade
- loot tables, recipes, lang, the short guide page and JEI info
- a plain screen: grid plus scroll, status line, and a basic settings tab (side I/O, export, scope)

After 2a everything is playable and every safety guard can be tested in game. This is the brief's "biggest risk first".

**Run 2b, "screen and look":**
- search, sort, fill, slot memory, no-sort, the crafting 3x3, the whitelist screen
- renderer (lid, swirl, inlays, gem, trim, pulse), sounds, the item colour-code renderer, the kit upgrade burst
- `VaultShots`

If 2b runs long, renderer and sounds can become a third run (2c).

### Critical Files for Implementation
- /work/da-vault-read/src/main/java/dev/restjack/draconicascension/tablet/TabletData.java
- /work/da-vault-read/src/main/java/dev/restjack/draconicascension/grinder/MobGrinders.java
- /work/da-vault-read/src/main/java/dev/restjack/draconicascension/riftmagnet/MagnetTile.java
- /work/da-vault-read/src/main/java/dev/restjack/draconicascension/rift/RiftTeams.java
- /work/da-vault-read/src/test/java/dev/restjack/draconicascension/FeatureSwitchesTest.java
