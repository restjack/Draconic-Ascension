# Feature switches

Every Draconic Ascension feature has a switch that decides whether its recipes load. A switch that is off means the feature can't be crafted and JEI doesn't show its recipes. The items and blocks stay registered: ops can `/give` them for testing, and anything already placed keeps working (a feature's own `enabled` setting, where it has one, still decides whether it works).

A feature that isn't ready yet is **off by default**. A feature may go on at **80%** (see the definition of done below).

Priority (the owner, 2026-12-02): `injectorKits`, `soulbound`, `looting` and `sensor` were low-priority work in progress and stayed off until the owner switched them on for 1.9.1 (2026-12-06). `decorative` is new in 1.10.0 and on by default in new config files (the owner's decision, 2026-12-07, below the 80% bar: decoration only, nothing to lose); a server that already has a config file keeps it off until the owner switches it on.

## Switching a feature on

- **For everyone (a release):** change its default in `src/main/java/dev/restjack/draconicascension/Features.java` and its row below in the same commit. Remove any `"invisible": true` flag from its quests in `src/main/resources/draconicascension/install/config/ftbquests/quests/chapters/draconic_ascension.json5`, and the "Not craftable yet" note from its guide pages (GuideME `.md`). `FeatureSwitchesTest` checks this table against `Features.java`.
- **On one server:** set the key in the `[features]` section of `config/draconicascension-common.toml` (`crusherOreRecipes` too; it was at the top of the file before #165), save, then run `/reload`. That needs NeoForge's config watcher: packs that turn it off in `config/fml.toml` (`disableConfigWatcher = true`, as FTB Evolution 2 does) read the file only at startup. Without a restart, an op runs `/da feature <key> on|off` (sets the live value and saves the file; `/da feature` lists them all), then `/reload`. Players need nothing on their side. In single player the Mods list's Config button (Draconic Ascension, Config, Features) does the same; the recipes still change only after `/reload` or rejoining the world.
- `features.wardCrystal` only gates the Ward Crystal recipes; the `[wardCrystal]` section holds its numbers.
- Recipes in more than one feature need every key: the Looting modules need `looting` and `scythe`. (The Chaotic Sensor needed `sensor` and `rift` until #118.) A key the mod doesn't know counts as on.

## Definition of done (the owner, 2026-11-30): when a switch may go on

A feature is **100%** when all of this holds. It may be switched on at **80%** (works, may still wait for art):
1. **Item / block:** looks right held, placed in the world and in GUIs, with no missing textures.
2. **Functions** all work as designed.
3. **Art** is final (not placeholder).
4. **Guides and links:** guide page, quest entry, JEI recipe, wiki page, and links between them work.
5. **Dedicated server:** tested on a server, client and server stay in sync, no client-only crash, server config wins.
6. **Old worlds:** load cleanly, with renamed or older blocks migrating without loss.
7. **Balance** checked against the pack (recipe cost, OP use and output).
8. **Polish:** names, tooltips and Jade lines are complete.
9. **No crash without the optional mods** (Mystical Agriculture, AgriTech, CC: Tweaked, FTB, Jade).
10. **Performance** OK (many renderers or particles, many placed).
11. **Its switch is on.**

## The switches

Points 1-11 are the list above: **Y** seen in the repo, **N** missing, **?** can't be judged from the repo (needs an in-game check), **-** doesn't apply. Point 4 is split out in the next table. Point 8 shows the Jade part only; for items, which have no Jade line (`tablet`, `scythe`), it shows the names and tooltips, which `LangKeysTest` checks. Tested in game: the Solar Crystal (the owner, 2026-11-30); the Pedestal, Tablet, Mob Grinder, Compact Generator, Celestial Manipulator, Chaos Summoning Crystal, Drake gear and Scythes in the DA Test instance, then switched on at 80% (the owner, 2026-12-02); the Chaos Crop the same way, with Mystical Agradditions and AgriTech (the owner, 2026-12-02); the Chaos Crux and Chaos Feeder look and the Tablet icon, both final (the owner, 2026-12-03).

Job 19, part 1, run 2a (2026-12-03) for `riftVault`: the storage, blocks, items, recipes and a plain screen. Point 1 is N (no renderer: the colours are not shown on the block yet; run 2b), 3 is N (placeholder art), 6 is Y (new block, no old worlds), 8 is Y (Jade lines, tooltips, `LangKeysTest`), 9 is Y (`OptionalModsTest`: Jade only in `DAJadeVault`, FTB only through `RiftTeams`). Left: the 2b screen (search, sort, fill, slot memory, crafting grid, whitelist screen), the renderer and sounds, quests, the wiki, every in-game check.

Run 2b (2026-12-03): the full screen (search, sort, fill existing stacks, slot memory, no-sort slots, crafting 3x3, insert whitelist), the renderer, the item colour code, sounds, the kit burst, the remote-open shimmer hook and `VaultShots`. 45%: part 1 is built but nothing is tested in game yet, and parts 2 (Vault Tablet, Rift Terminal) and 3 (upgrades, quests, wiki) are not built. Point 1 is ? (the renderer and item model are there, untested in game), 3 is Y (the owner's approved look, 2026-12-03, `docs/jobs/19-vault-design.md`; the sounds are vanilla events behind DA names), 10 is ? (42 quads a vault, 8 more while open, body and inlays only past 24 blocks). Left: every in-game check, parts 2 and 3, quests, the wiki.

Run 2c (2026-12-03), fixes from the owner's first in-game test of the 3f71685 jar: stacks x2 / x4 / x8 / x16 (Drake 7,680 items to Chaotic 184,320; the Drake vault must not hold less than the Draconium Chest it is made from from Wyvern up), a screen sized from the channel so every slot shows (15x4 to 18x10, scrolling only when the window doesn't fit), no cut-off text, the swirl drawn additively (it flickered), inlays truly full-bright (they were normal-shaded) with dark dyes lifted, the vault item's display transforms spelled out, Jade's channel size apart from the fill, and "<1%". Still 45%: nothing of 2c is tested in game yet. Point 1 stays ? (renderer fixes untested), 8 is Y (Jade wording), 10 is ? (4 swirl quads now, not 8; up to 180 slot elements on the screen).

Run 2d (2026-12-04), the 13 fixes from the hub's audit of 4957612 (`docs/jobs/19-audit-fixes.md`): a vault slot hands its menu one stack and writes in-place changes back through the channel's rules (the bundle dupe and loss), refused items go back to the player, no new stack per slot per tick, one normal stack per shift-click, slot memories in the data budget, Export off by default on Personal and Team vaults, unencodable items kept, the item data fixer on load, corrupt slot indexes capped, server-only unload, a steady look clock, whitelist by item, and no leaked viewer count. Unit-tested in the pure model (`VaultSlotCacheTest` replays vanilla's bundle click order); no GameTest. Still 45%: none of it is tested in game, and parts 2 and 3 are not built. Point 6 stays Y (channel files go to version 3 and still read 1 and 2; old whitelists lose their components on read).

Run 2e (2026-12-05), the owner's "hide the extra information" toggle: a 7th button "i" under the vault screen's buttons hides the channel box (the screen is 148 px narrower; hover "i" to read the same lines), remembered per player in a new CLIENT config (`[riftVault]` in `draconicascension-client.toml`, `riftVault.showInfo`, default shown). The layout is now a pure, unit-tested `VaultLayout` (every tier and slot count, both states, no overlaps). Still 45%: untested in game. Point 8 stays Y (`LangKeysTest`, plus the new keys in `VaultLayoutTest`).

Run 2f (2026-12-05), the screen and settings redesign (`docs/jobs/19-run-2f-2g.md`): the "Forged" skin from our own `tools/make_vault_gui.py` textures, no info panel (the 2e "i" toggle and `showInfo` are gone; the client config keeps the new Screen switches, the sort order, the last 5 searches and the locked slots), a title with the channel name and the tier, a fill bar, who's viewing, a search box synced with JEI, 6 buttons (Settings, Sort with 6 orders, Fill, Deposit, Restock, Pin), pop-up hints or a status line, the survival-style player area (armour, offhand), Ctrl+Shift-click, the wheel's one item, Alt-click locks, and a settings page of cards (Channel, Screen, Automation with an isometric vault, Filter, Vaults on this channel with Ping, Copy / Paste / Reset). Data: sides saved relative to the latch, the export switch removed (new Team and Personal vaults start on In), the whitelist became an Allow / Block filter with tag and mod chips, no-sort marks became pins that pipes skip; old saves migrate. GameTests: pipe vs pin, tag filter. Still 45%: none of it is tested in game. Point 6 stays Y (old sides, export and whitelist migrate on read; `VaultSidesTest`), 8 is Y (`VaultClientBitsTest` checks the screen's keys).

Run 2g (2026-12-05), per-tier channels, upgrade cards and double vaults (`docs/jobs/19-run-2f-2g.md`): the key carries the tier (index version 2 migrates; lower-tier vaults on a grown channel join their own, empty, tier), cards in the channel file (version 4): Drake / Wyvern / Draconic / Chaotic Stack (4 / 16 / 64 / 1,024 stacks a slot, one stack without a card), Void (Always / Only when full, tray, day count), Compacting (`#c:ingots` / `#c:gems` that craft back) and Push / Pull (the card's name; Out sides push, In sides pull, #87; Rift channel or cable power per vault); kits and fusion move items and cards up a tier after a confirm; double vaults (twice the slots, scrolling past 10 rows); 7 card recipes behind `riftVault`. Unit tests for keys, migration, cards, void, upgrade and push/pull; GameTests for both void modes, the kit move and push/pull with and without power. Still 45%: none of it is tested in game. Point 6 is Y (index v1 to v2 and channel files v3 to v4 read on load, free stack card for non-Public channels over one stack; `VaultMigrationTest`).

Screen redesign (2026-12-05, `fix/vault-forged-look` merged into `feat/rift-vault`): the blocks are Drake / Wyvern / Draconic / Chaotic Vault (the ids keep `rift_vault`), a Sophisticated Storage style screen (title-only header, the grid, the player 3x9 and hotbar centred on a lower panel with the crafting 3x3 to the right, no armour, offhand or player model), the buttons in a side tab (Settings, Sort, Fill, Deposit, Restock, Pin, Search; Search opens a field in the header), a restyled settings page that starts with a Storage card (the fill bar and the stack card), colours picked from a palette and sent in one re-key with Apply / Undo, the Upgrade cards on the settings page (no left tab, the owner), and no "who's viewing" heads. Every window fits 960 x 540, doubles included (`VaultLayoutTest`). Still 45%: none of it is tested in game.

Part 1 tested in game (the owner, 2026-12-05): run 2g (per-tier channels, upgrade cards, double vaults, colours) works. Then parts 2 and 3 (2026-12-05, branch `feat/rift-tablet`): the **Rift Tablet** (Drake / Wyvern / Draconic / Chaotic: 3 / 6 / 12 / 24 pairs, 2M / 8M / 32M / 128M OP, reach 256 blocks / 1,024 blocks / its dimension / any dimension; pairing free, 20,000 OP an open, x4 into another dimension; Alt+V toggles, Curios charm slot; favourites, recent, hold to unpair; lost channels listed; pairs in `rift_tablet.dat` with `/rift vault tablets` and `/rift vault tablet restore`), the **Rift Terminal** (wall panel, your and your team's channels with a vault in its dimension, cable power 100 OP/t a screen), the **Remote Range card**, and `[riftVault.remote]` in the server config. Screen cleanups: the dead Light theme switch is gone (the screen is always light), the Screen card has no gap, the settings scrollbar is 6 px. Part 3: 13 quests (invisible while off), the full GuideME and Patchouli page, JEI info pages, `docs/wiki/vault.md` for the wiki. Unit tests (`RiftTabletLogicTest`) and GameTests (pair and open, pair limit, reach and charge, terminal power). 75%: part 1 is tested in game, parts 2 and 3 are not yet. Point 1 is Y (part 1 seen in game), 2 is ? (the tablet and terminal untested), 3 is Y for the vault (the tablet and terminal art is our own tool's first pass, `tools/make_rift_remote_assets.py`). Parts 2 and 3 tested in game (the owner, 2026-12-05): switched on, 85%. Point 2 is Y.

Job 23 (2026-12-05) for `compactGenerator`, `guardianRespawn`, `celestial`, `mobGrinder` and `drakeGear` (`docs/jobs/23-finish-five.md`): 90%. Point 6 is Y (no id, property or save key changed since 1.8.0; the grinder's new saved OP reads 0 from older saves), 7 is Y (checked against the FTB Evolution 2 pack, no number changes), 8 is Y, 9 is Y (`OptionalModsTest`, `SoftDependencyTest`, new `DistSafetyTest`). Fixed: a placed Mob Grinder lost its OP on reload; the Celestial config is now SERVER (same `config/` file), so tooltips show the server's numbers; the summoning ritual no longer loads chunks. Left: 1, 2, 5 (live server) and 10 in game (the list is in the job file), art, the wiki.

Issue #7 (2026-12-06) for `soulbound` (`docs/jobs/issue-7-soulbound.md`): 75%, still off (the owner, 2026-12-02: off until he tests it in game). Fixed: another mod's fake player (deployer, turtle) no longer has its soulbound gear kept forever (it never respawns; the gear drops as before); a death cancelled late is now caught for players not in the player list too. 8 GameTests (`SoulboundGameTests`): death and respawn back in the same slots (`/kill`'s damage), a taken slot, no power, a cancelled death, a late cancel, keepInventory, other fake players, the End exit, the saved list. Point 6 is Y (no id, attachment or config key changed since 1.6.0; the saved list skips unreadable entries), 8 is Y (name and tooltips, `LangKeysTest`; no Jade line, an item), 9 is Y (the GameTest server has no Curios, grave mod, Jade or FTB), 10 is Y (work only on a death and a respawn; one empty-map check a tick). Guide pages in both formats updated; the wiki source is `docs/wiki/soulbound.md` (not on gh-pages yet, so point 4's wiki stays ?). Left: 1, 2 (graves, Curios), 3 (the icon is our own `tools/make_kit_icons.py` first pass), 5 and 7 in game, the wiki publish, the switch.

Job 17 (2026-12-03) for `chaosCrop`, `pedestal`, `tablet` and `scythe`: point 6 is Y because there has been no public release yet, so there are no old worlds to load (the owner). Point 9 is Y from `OptionalModsTest` and `SoftDependencyTest`. What is left is in-game checks, at roughly 2-3% each, and the wiki (point 4, owned by the hub): `chaosCrop` 90 (left: 1, 10, wiki), `pedestal`, `tablet` and `scythe` 85 (left: 1, 2, 5, 7, 10, wiki). The check list is in `docs/jobs/17-plan.md`.

Issue #8 (2026-12-06, branch `job/issue-8-looting`, `docs/jobs/issue-8-looting.md`) for `looting`: 75%, still off (the owner, 2026-12-02). Four GameTests (`LootingGameTests`): the level per tier, no stacking with the enchantment, where a module fits (own tier and up, scythes only, one per scythe) and a real kill whose drops count the Looting. Four invisible quests, the guide's Looting part in both formats (fit table, mob drops only, main hand, Mob Grinder), a fuller JEI page, `docs/wiki/looting.md`. Point 6 is Y (no id or save change), 8 is Y (names, tooltips, `LangKeysTest`), 9 is Y (no optional-mod code), 10 is Y (one event listener that returns at once for anything but a scythe). Left, in game: 1, 2, 3 (the module sprites are DA's first pass), 5, 7, and the wiki page on the site.

| Key | Recipes and items | Default | % | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `rift` | `rift/`: Rift Crystals (Drake to Chaotic), Dimensional Upgrade; Monitors can watch a channel | on | 90 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `riftCharging` | `rift_charging/`: Rift Chargers (Drake to Chaotic), Link Card | on | 85 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `gadgets` | `gadgets/`: Compact Energy Cores (Drake to Chaotic), Rift Magnets (Drake to Chaotic) | on | 85 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `fieldCrystal` | `field_crystal/`: Field Crystals | on | 90 | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `wardCrystal` | `ward_crystal/`: Ward Crystals | on | 90 | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `machines` | `machines/`, `crystal_catalyst.json`: Crystal Network Monitor, Fusion Conductor, Monitor (cores, Rift channels, reactors) | on | 90 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `solarCrystal` | `solar_crystal/`: Solar Crystals | on | 90 | ? | Y | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `crusherOreRecipes` | `compat/`: Draconium ore in other mods' crushers (in `[features]`; at the top level before #165) | on | 90 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | Y |
| `injectorKits` | `injector_kit/`: Injector Upgrade Kits (Wyvern to Chaotic) | on | 80 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | Y |
| `soulbound` | `modules/item_wyvern_soulbound.json`: Wyvern Soulbound Module | on | 80 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | Y |
| `looting` | `modules/item_*_looting.json`: Looting Modules (also need `scythe`) | on | 80 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | Y |
| `compactGenerator` | `generator/`: Compact Generators (point 3: Draconic's model, own art in #70; point 5: code checked in #4, server test left) | on | 90 | ? | ? | N | ? | ? | Y | Y | Y | Y | ? | Y |
| `chaosCrop` | `chaos_crop/`: Chaos Seeds, Chaos Crux, Chaos Planter Feeder, fragments from essence, AgriTech planter | on | 90 | ? | Y | Y | ? | Y | Y | Y | Y | Y | ? | Y |
| `guardianRespawn` | `guardian/`: Chaos Summoning Crystal (point 3: Draconic's Chaos Crystal texture, own art in #70; point 5: code checked in #4, server test left) | on | 90 | ? | ? | N | ? | ? | Y | Y | Y | Y | ? | Y |
| `celestial` | `celestial/`: Celestial Manipulator tiers (point 3: Draconic's model, own art in #70; point 5: code checked in #4, server test left) | on | 90 | ? | ? | N | ? | ? | Y | Y | Y | Y | ? | Y |
| `mobGrinder` | `grinder/`: Mob Grinder tiers (point 3: Draconic's model, own art in #70; point 5: code checked in #4, server test left) | on | 90 | ? | ? | N | ? | ? | Y | Y | Y | Y | ? | Y |
| `sensor` | `sensor/`: Sensors (Drake to Chaotic) | on | 80 | ? | ? | ? | ? | ? | Y | Y | Y | Y | ? | Y |
| `pedestal` | `pedestal/`: Portal Pedestals | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `tablet` | `tablet/`: Portal Tablets | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `drakeGear` | `drake_gear/`: Drake gear and its Drake to Wyvern upgrades (point 3: own icons and model skins from #4, not seen in game yet; point 5: code checked in #4, server test left) | on | 90 | ? | ? | ? | ? | ? | Y | Y | - | Y | ? | Y |
| `scythe` | `scythe/`: Scythes | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `riftVault` | `rift_vault/`: Vaults (Drake to Chaotic), Vault Colour Keys, Upgrade Kits, Upgrade Cards, Vault Tablets, Vault Terminal | on | 85 | Y | Y | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `decorative` | `deco/`: decorative blocks (Drake to Chaotic): building set (with walls, pillars, capitals, bases and glyph floor tiles that join into rune squares), crystal walls, fences, gates, doors and trapdoors, rune stone, energy trim, crystal lights, Rift lamps, crystal lanterns, trophy pedestals, the Decorative Crystal (#224) | on | 60 | ? | ? | Y | Y | ? | Y | ? | - | Y | ? | Y |
| `crystalWeave` | `crystal_weave/`: Weave Relays, Weave I/Os and Weave Taps (Drake to Chaotic), Weave Threads | off | 40 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | Y |
| `riftTank` | `rift_tank/`: Rift Tanks (Drake to Chaotic), Fluid Filter Card, Bucket Card | on | 40 | ? | ? | ? | ? | ? | Y | ? | Y | Y | ? | Y |
| `soulSpawner` | `soul_spawner/`: Soul Spawner Kits (Wyvern to Chaotic); a kit swaps Draconic's Stabilized Spawner for a Soul Spawner in place | off | 50 | ? | ? | N | ? | ? | Y | ? | Y | Y | ? | N |
| `riftNexus` | `rift_nexus/`: Chaotic Rift Nexus (links its owner's Rift power, Vaults and Tanks across dimensions for an OP upkeep) | off | 40 | ? | ? | N | ? | ? | Y | ? | Y | Y | Y | ? |
| `launchPad` | `launch_pad/`: Launch Pads (Drake to Chaotic; a Creative one in the creative tab): fling a player who steps on one, aimed by facing and angle, strength by click or redstone, a little energy a launch | off | 50 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | N |
| `elevator` | `elevator/`: Elevator Crystals (Drake to Chaotic; a Creative one in the creative tab): jump to go up to the next one straight above, sneak to go down, a little energy a trip | off | 50 | ? | ? | ? | ? | ? | Y | ? | Y | Y | Y | N |

`mysticalagriculture/ore_infusion/draconium_ore.json` (a recipe fix, not a feature) has no switch.

Issue #9 (2026-12-06, branch `job/issue-9-sensor`, `docs/jobs/issue-9-sensor.md`) for `sensor`: 75%, still off (the owner, 2026-12-02: off until he tests it in game). Fixed: a stranger's screen and Jade no longer show the filter entries, the Seen names, the linked core's position or the channel (run 4a's rule: the owner's team or an op see them); an unloaded Chaotic sensor now drops off its channel's signal with the same "offline" alert as a crystal, and a channel left with no loaded member no longer keeps its last wireless signal (`RiftEngine`); long channel names are trimmed on the screen's button (full in the tooltip), and the stats box's tooltip shows its lines in full. The config is now SERVER (same file, `[sensor]` in `config/draconicascension-server.toml`), so tooltips show the server's ranges, and its numbers are read once per load, not every tick. The energy sources are one reader each (`SensorSources`), ready for issue #15's reactor values. 3 GameTests (`SensorGameTests`): redstone, neighbour, comparator and the lit eye at 0 to 5 counts with On at 2 and Full at 4, Invert, a filter and the Seen list; settings from screen clicks through a save, the item and a stranger's clicks; the wireless link (send, Invert, chunk unload and load). Four quests (Drake to Chaotic Sensor), invisible while off. Point 6 is Y (a new block, no public release), 7 is Y (fusion 8M / 64M / 256M OP, between the Vault's and the Celestial Manipulator's; no power use, scans limited by the config), 8 is Y (Jade on Draconic and Chaotic as the spec says, tooltips, `LangKeysTest`), 9 is Y (`OptionalModsTest`: Jade only in `SensorJade`, CC only through `DAComputers`; `DistSafetyTest` now covers `sensor/`). Point 4: the guide pages (both formats, now with the recipes), the quests and JEI (recipes from DE's fusion category, the info page) are Y; the wiki source is `docs/wiki/sensor.md` (not on gh-pages yet, so it stays ?). Left: 1, 2, 5 and 10 in game, 3 (the textures are a first pass with no `tools/` script), the wiki publish, the switch.

### Point 4: guides and links

| Key | Guide page (GuideME) | Quest | JEI recipe | Wiki |
|---|---|---|---|---|
| `rift` | Y | Y | Y | Y |
| `riftCharging` | Y | Y | Y | Y |
| `gadgets` | Y | Y | Y | Y |
| `fieldCrystal` | Y | Y | Y | Y |
| `wardCrystal` | Y | Y | Y | Y |
| `machines` | Y | Y | Y | Y |
| `solarCrystal` | Y | Y | Y | Y |
| `crusherOreRecipes` | - | - | Y | Y |
| `injectorKits` | Y | Y | Y | ? |
| `soulbound` | Y | Y | Y | ? |
| `looting` | Y | Y | Y | ? |
| `compactGenerator` | Y | Y | Y | Y |
| `chaosCrop` | Y | Y | Y | Y |
| `guardianRespawn` | Y | Y | Y | Y |
| `celestial` | Y | Y | Y | Y |
| `mobGrinder` | Y | Y | Y | Y |
| `sensor` | Y | Y | Y | ? |
| `pedestal` | Y | Y | Y | Y |
| `tablet` | Y | Y | Y | Y |
| `drakeGear` | Y | Y | Y | Y |
| `scythe` | Y | Y | Y | Y |
| `riftVault` | Y | Y | Y | ? |
| `decorative` | Y | Y | Y | ? |
| `crystalWeave` | Y | - | Y | ? |
| `riftTank` | Y | - | Y | ? |
| `soulSpawner` | Y | Y | Y | ? |
| `riftNexus` | Y | Y | Y | ? |
| `launchPad` | Y | Y | Y | ? |
| `elevator` | Y | Y | Y | ? |

The off features' guide pages carry a "Not craftable yet on most servers" note, and every GuideME recipe box has a fallback text for a recipe that is switched off. Their quests are invisible until the feature goes on (of these, only `decorative` can still be off: on an older config file, until it is switched on).

Since #82 (2026-12-07) the guide ships for GuideME only: the Patchouli copies are gone. Older notes on this page that
say "both formats" or "GuideME and Patchouli" describe the guide as it was then.

Issue #80 (2026-12-07) for `crystalWeave`, Crystal Weave part 1: Weave Relay and Weave I/O at four tiers, the redstone card (In / Out, 16 colours, strongest wins, Invert, threshold, toggle, pulse, delay, clock guard), Binder links and remote In targets, network and colour names, comparator colour, owner lock, Jade, a read-only CC peripheral, our own art (`tools/make_weave_art.py`), recipes, the GuideME page, `RedstoneChannelsTest` and GameTests (`WeaveGameTests`). 40%, off until the owner tests it in game. Point 6 is Y (new blocks), 8 is Y (names, tooltips, Jade, `LangKeysTest`), 9 is Y (Jade only in `DAJadeWeave`, CC only through `DAComputers`), 10 is Y (no per-tick work: a crystal recomputes its network only on a change). Not in part 1: Out to a remote target, the Rift bridge, the highlight, beam options, copy / paste, jewel hover names, quests, the wiki page. Left: 1, 2, 3, 5 and 7 in game.

Issue #69 (2026-12-08) for `crystalWeave`, Crystal Weave part 2: **Weave Item Card** and **Weave Fluid Card** (XP as the `c:experience` fluid). A card goes in an I/O like a wireless card and works on one face of its block (the clicked face; the screen's face button shows the block in 3D to change it, #182 step 6). In / Out / Stock, colour channels per type, priority, round-robin, Stock amount, a 9-entry filter (ids, @mod, #tag, Allow / Deny); In cards move every 10 ticks, 8-64 items or 1,000-64,000 mB by tier, highest priority then nearest first, never back to their own block, skipping full or unloaded ends (`WeaveMover`, `WeaveLogic.order`). Recipes, art, guide section, `WeaveRoutingTest`, GameTests (`WeaveFlowGameTests`: chest to chest, Stock with a filter, cauldron water). Point 10 changes: an I/O with item or fluid cards works every 10 ticks. Not in part 2: the Rift bridge, the Network Map and Catalyst graph, flow beams in the card colour, quests, a speed upgrade. Not seen in game yet.

Issue #185 (2026-12-09) for `crystalWeave`, Crystal Weave sides and Tap (plan `docs/plans/weave-sides-tap.md`, option C): each Weave I/O side now has item and fluid parts beside its redstone (Off / In / Out / Stock, colour, priority, round-robin, face, filter), moved by `WeaveMover` like a card on the touching block; saves add `items` / `fluids` under each side and old saves load unchanged (`WeaveTapGameTests`). New **Weave Tap** at four tiers: a one-sided I/O placed against one block, one Binder link, no wireless cards, placeholder art from our own textures. The screen is rebuilt round the 3D sides view (select mode, #182) with Redstone / Items / Fluids tabs; a Tap's view shows its target block. Drake Weave I/O and Drake Weave Tap quests, invisible while the switch is off. Not seen in game yet.

Issue #189 (2026-12-09) for `crystalWeave`, **Weave Threads** (mockup v7): a thread joins a Weave I/O or Tap to one face of a block further away and works like one more side (rows 6+ in the screen, `WeaveTile.WeaveThread`). The Crystal Binder makes it: sneak-click the crystal, click a face; a smart default from the block and face (`WeaveThreads.smart`: furnace top items Out, bottom items In, side items Out with a `#minecraft:coals` filter; other item blocks In, tanks fluids Out, levers redstone In; lamps and doors refused: a thread can't give power) and a colour reused from a thread to the same block and face kind, else an opposite end, else a free one. Scroll on a threaded face steps its mode, sneak-scroll its colour (#189); on the crystal, sneak-scroll picks a thread (client only, its line glows) and scroll steps it (#191, `WeaveStrands.Scroll` face 6+k, `WeaveTile.scrollPicked`). Sneak-click copies, click pastes. No thread reaches into a chunk another team's active Ward Crystal guards (`WeaveTile.foreignWard`). #192: a thread's block is checked again while it runs (`WeaveTile.checkThreads`, every `threadCheckSeconds` (5) and within a second of a Ward Crystal change, `WardIndex.changes`; loaded blocks only, nothing without threads): another team's FTB claim or active Ward Crystal (judged for the crystal's owner) stops the thread with a "protected" note (status line, Jade, screen row, red line), and the next check that finds it free starts it again. Limits in `[weave]`: 2/4/8/16 threads (`wirelessCards`), reach 8/12/16/24 (`remoteRange`), speed capped at Half (`threadSpeed`). Lines from the gem to the face (red when the block changed), Binder strands, Jade on the crystal and on the target block, a colour Name box in the screen. The Wireless, Item and Fluid Cards lost their recipes and creative tab entry; old cards in a crystal become threads on load (the item drops at the crystal), a held card clicked on an I/O makes one.

Issue #81 (2026-12-09) for `crystalWeave`, Weave designs and energy (plan `docs/plans/weave-next.md`): **designs** on the Crystal Binder: sneak-clicking a Weave I/O or Tap copies its whole setup (sides, threads as offsets, colour names, comparator colour; `WeaveTile.copyDesign`, item component `draconicascension:weave_design`), and **Paste** in another crystal's Settings puts it there (`applyDesign`): an I/O's sides turned by the player's facing at copy and paste (#319; up and down stay, a design from before #319 pastes to the same sides), a Tap front to front (threads turn with it), threads only where the same block sits at the same offset within reach and the thread count, with a "keep my colours" toggle saved on the Binder (`WeaveDesign`, `WeaveDesignTest`, `WeaveDesignGameTests`). **Energy** is a fourth side and thread type (save key `e`, added last: older saves load with energy Off): OP (or FE through Brandon's Core) from In ends to Out ends of the same colour, 20k / 160k / 1.28M / 10.24M OP per move by tier (`energyPerMove` in `[weave]`, Creative 16 times Chaotic), no filter or Stock (`WeaveMover.energy`, `WeaveEnergyTest`, `WeaveEnergyGameTests`). Energy tab in the screen, `SidesNet.Flow.ENERGY_FACES` for a Tap's face pick. Not seen in game yet.

Issue #320 (2026-12-10) for `crystalWeave`, **Weave Upgrade Kit** (plan `docs/plans/weave-upgrade-kit.md`): Wyvern, Draconic and Chaotic kits (`WeaveKitItem`, one kit for Relay, I/O and Tap) raise a placed Weave crystal one tier in place, like the Vault and Injector kits. The old block entity's whole state goes into the next tier's (`WeaveTile.takeForKit` / `upgradedFrom`): links, sides, threads, colours, filters, names, owner and lock; a Tap keeps its facing; nothing drops; the network recomputes at once with the new tier. Wrong tier, two tiers up, Chaotic or Creative, and another team's locked crystal are refused with the kit kept. Fusion recipes behind the switch, our own art (the Vault kit recoloured), JEI info, guide section, a quest (invisible while the switch is off), sound `block.weave.upgrade` through `UiSounds.weaveUpgrade` (`WeaveKitTest`, `WeaveKitGameTests`). Not seen in game yet.

Issue #318 (2026-12-10) for `crystalWeave`, **Weave Design Card and saved designs** (plan `docs/plans/weave-design-card.md`): a card item (`weave_design_card`, `WeaveDesignCardItem`) holds one design in the same `draconicascension:weave_design` component as the Binder, plus its name; sneak + right-click a Weave I/O or Tap writes it, Copy in Settings writes a card held in a hand, Paste reads a card held in a hand before the Binder, sneak + right-click the air wipes it, and a written card plus 1 to 8 blank cards craft copies (`WeaveDesignCopyRecipe`, type `draconicascension:weave_design_copy`). The Crystal Binder keeps up to 8 named designs (names up to 24 characters) in a new component `draconicascension:weave_designs`, so Binders from before keep their design; the Settings window's **Saved designs** window saves, pastes, renames, deletes and moves designs to and from cards (`WeaveDesignCard`, plain Java). Version 1 and 2 designs keep every key, so #319's player turn still works and old designs paste to the same sides. Recipes behind the switch, our own art (the Weave card recoloured, `tools/make_weave_design_card.py`), JEI info, guide sections, a quest (invisible while the switch is off) (`WeaveDesignCardTest`, `WeaveDesignCardGameTests`). Not seen in game yet.

Issue #67 (2026-12-06) for `decorative`: 84 blocks, 21 per tier (incl. inverted crystal light and Rift lamp), in the looks the owner picked from `docs/mockups/deco-*.html` (building set C, rune stone C, energy trim B, crystal light B, Rift lamp B, crystal lantern C, fences, gates and walls C, trophy pedestal C). Art from `tools/make_deco_blocks.py` (our own, final unless the in-game look says otherwise), recipes behind `decorative`, the guide page (both formats), 4 quests (visible once the switch is on: by default in new config files from 1.10.0), `docs/wiki/decorative.md`, `DecoFilesTest` and GameTests (light and redstone, lamp, trim joining, pedestal). 60%: nothing is seen in game yet. Point 6 is Y (new blocks), 8 is Y (names and the four tooltips; Jade shows the redstone mode of the Crystal Light, Rift Lamp and Crystal Lantern, the Crystal Light's shape, and the Trophy Pedestal's item and owner; the other blocks are plain and have no Jade lines), 9 is Y (no optional mod used), 7 is - (decoration, cheap on purpose). Left: 1, 2, 5 and 10 in game (many lights and trims placed), the wiki upload.

Crystal light shapes (2026-12-06): the owner found the cluster rough in game; after rounds of model-rendered mockups (`docs/mockups/deco-lights-v2.html`, `deco-light-forms.html`) he chose "build them all". Each crystal light (and inverted) has a `shape` property, 36 shapes (designs A-H and the 28 crystal forms), cube by default; sneak + use opens a picture picker (`LightShapeScreen`, packet `LightShapeNet`), the item keeps its shape in the `block_state` component and the loot table copies it. Models from `tools/make_deco_blocks.py` (shapes drawn by `make_deco_lights_v2.py` and `make_deco_light_forms.py`). Not seen in game yet; turned elements (E, F-H arms, form 20) need a look.

Crystal light fixes and rainbow (2026-12-06, after the owner's test of 4e1e254): z-fighting on the lights and the closed fence gate fixed (`tools/model_faces.py` nudges coplanar overlapping faces apart; `ModelOverlapTest` fails on any in `models/block`). Jade shows the light's shape. New Rainbow Crystal Light and its inverted one (86 blocks now): all 36 shapes, the textures are 12 hues blended frame to frame (`interpolate`), one light of each tier make 4, one more invisible quest.

Light redstone modes (#129, 2026-12-07): the inverted lights are gone as separate blocks. Crystal Light, Rift Lamp and Crystal Lantern have a `mode` block state (`LightMode`, words from `RedstoneControl.LIGHT`): Always on / With signal / Without signal; new lights start as before (light Without signal, lamp With signal, lantern Always on). Sneak + use with an empty hand steps a lamp or lantern; the Crystal Light's shape screen has a mode row (packet `LightShapeNet.SetMode`). Tooltips show the mode and a key hint, Jade shows it when not Always on, a broken light keeps a changed mode. The 9 old inverted ids stay registered as hidden blocks of the same class (`Migrations.hidden`: no creative tab, recipe or JEI entry); `Migrations` lines move placed ones to the plain block in the other mode on chunk load, and old items place the plain block. The lantern got an off look (its model with no glowing parts). Not seen in game yet: the mode row, the lantern off look.
Issue #6 (2026-12-06) for `injectorKits` (`docs/jobs/issue-6-injector-kits.md`): 75%, still off (the owner, 2026-12-02: off until he tests it in game). Fixed: adventure mode no longer upgrades injectors (the kit is a plain item there); a refused kit no longer swings on the client (the client asks the same question; the server still decides). 6 GameTests (`InjectorKitGameTests`): Drake to Chaotic in place (facing, item, single item / stack mode, a fresh block entity, nothing dropped), wrong tier and same or higher tier refused (kit kept, item kept), a crafting core refused without cancelling the craft, the core relinking the new injector, the kit used up (kept in creative), adventure mode. Point 6 is Y (no saved data of its own; DE's block ids and block entity unchanged), 8 is Y (names, tooltips and action-bar lines, `LangKeysTest`; no Jade line, an item), 9 is Y (only Draconic Evolution, a hard dependency), 10 is Y (work only on a right-click). Guide pages in both formats updated; the wiki source is `docs/wiki/injector-kits.md` (not on gh-pages yet, so point 4's wiki stays ?). Left: 1, 2, 3 (the icons are our own `tools/make_kit_icons.py` first pass), 5 and 7 in game, the wiki publish, the switch.

Issue #116 (2026-12-08) for `gadgets`: a **Drake Compact Energy Core** (4M OP, 64k OP/t; crafting table: Draconic's Energy Core block between two Draconium Cores, with Draconium Ingots and Redstone Blocks, the Drake Compact Generator's pattern). The Wyvern core's fusion now takes the Drake core as its catalyst (was Draconic's Energy Core block); energy and settings carry up. As channel storage it counts as a Drake crystal (500 blocks, same dimension). The tier is in the block id, so old Wyvern / Draconic / Chaotic cores and items keep their tier and settings (`CompactCoreGameTests`). Art: the item orb is the Wyvern orb recoloured to Drake blue, the block uses the Drake crystal slab; the placed orb has no ring (Wyvern 1, Draconic 2, Chaotic 3). Not seen in game yet. The row's percent stays 85.

Issue #121 (2026-12-08) for `gadgets`: a **Drake Rift Magnet** (reach 4 blocks, XP tank 10,000, 250k OP buffer, half the base upkeep; crafting table: Draconic's Magnet between two Draconium Cores, with Draconium Ingots and Hoppers, the Drake gadgets' pattern). The Wyvern magnet's fusion now takes the Drake magnet as its catalyst (was Draconic's Advanced Magnet); settings, XP and energy carry up. The magnet code moved to the DA tier scale like the core (MIGRATIONS.md way 2): the tier is in the block id, so old Wyvern / Draconic / Chaotic magnets and items keep their tier and settings (`MagnetGameTests`). This also fixed a bug from #145: a magnet asked the Rift for power one tier low (a Wyvern magnet drew as a Drake crystal: 500 blocks of reach instead of 2,000), now each draws as its own tier. Art: the Wyvern magnet textures recoloured to Drake blue, on the Drake crystal slab. Consistency check: box picker, filter editor, XP panel, sides picker, redstone control, status box and channel picker were already shared; Copy / Paste / Reset to Settings waits for #86. Not seen in game yet. The row's percent stays 85.

Issue #79 (2026-12-08), not a feature switch: a client option **Smooth screen text** (`smoothText` in `[screens]` of
`config/draconicascension-client.toml`, also in Mods, Draconic Ascension, Config; **on** by default since the in-game check). On, every DA
screen (block screens, the Portal Tablet and Pedestal wheels, the Vault Tablet / Terminal list, the channel picker, the
light shape picker) draws its text with Roboto (Apache 2.0, licence in the jar) instead of the pixel font; icon
characters stay pixel. Draconic Evolution's, vanilla's and Jade's text and the Monitor's in-world screen stay pixel.
Not seen in game in both looks yet.

Issue #301 (2026-12-10), not a feature switch: a client option **Energy unit** (`energyUnit` in `[units]` of
`config/draconicascension-client.toml`, also in Mods, Draconic Ascension, Config, Units; **RF** by default, or OP). DA's
own text (screens, Info pages, tooltips, Jade, chat, JEI's info pages, the config screen's option names) shows energy as
RF, RF/t and RF/s, or with OP as OP, OP/t and OP/s; the numbers stay the same (1:1). Draconic Evolution's own screens,
the guide pages (part of Draconic's guide) and the config files' comments keep OP; the Core Monitor keeps its own unit
picker. Lang values write the unit as `{E}` / `{E/t}` / `{E/s}`, filled in as the text is shown, so chat lines from the
server follow each player's choice (`ui/EnergyUnit`, `ui/UnitLanguage`, `client/EnergyLanguage`, `EnergyUnitTest`).
A change shows at once; JEI's info pages follow on the next world join. Plan: `docs/plans/energy-unit.md`. Not seen in
game yet.

Issue #75 (2026-12-08), not a feature switch: ops can read and change any option of the common, server and startup
config files in game with `/da config list|get|set <file> <path> [<value>]`, also on a dedicated server where the Mods
list's Config screen can't reach the server's files. The value is checked against the option's type and range, saved,
and loaded at once (players get the new numbers); options that need a restart say so. Wiki source:
`docs/wiki/server-config.md`.

## Behaviour notes (1.8.0)

Rule changes that players or server owners will notice (job 21 audit fixes):

- **`gadgets`, Rift Magnet claims:** the per-magnet "Respect claims and wards" switch is gone. The server key `respectClaims` in
  `[riftMagnet]` of `config/draconicascension-common.toml` (was `allowRespectClaims`) decides for every magnet: when it is `true` (the default), a
  magnet leaves items and XP alone in another team's FTB Chunks claim or an active foreign Ward Crystal area. A magnet with
  no owner (placed by a machine and never edited) leaves every claimed or warded chunk alone. The screen shows the rule
  in its status box. Old magnets' saved switch is ignored.
- **`pedestal`, return portals:** a return portal (opened on the far pedestal when a pedestal sends someone there) now
  also needs the origin pedestal's access: walking back through it is refused unless that pedestal lets you use it and
  is loaded. Every walker through any portal is also checked against claims and ward teleport locks at the landing
  when they go through, not only the player who opened it. A player the pedestal lets in (both pedestals, for a return
  portal) is checked with the pedestal owner's rights (the owner, run 4b): the owner's team and FTB allies, so a friend on the
  access list may walk into the owner's claimed base. A player the pedestal doesn't allow is refused; mobs use the
  opener's rights. Opening a portal uses the owner's rights the same way.
- **`chaosCrop`:** other mods' recipes that take Chaos Seeds or make Chaos Essence (Mystical Automation's Farmer, copied
  AgriTech crops) are removed after recipes load; each removal is logged.
- **`rift`, channel stores:** a Compact Energy Core with "Channel storage" on now has a place and a tier like a
  crystal (Wyvern, Draconic or Chaotic core = that Rift tier, no Dimensional upgrade). Power into it and out of it
  follows the same reach and cross-dimension rules as between two crystals: a Wyvern core reaches 2,000 blocks in its
  own dimension, a Draconic core its whole dimension, a Chaotic core any dimension (to an end that may cross too). Each
  leg pays that pair's fee (distance, dimension, tiers); filling a core now costs a fee too, and drawing from it pays the
  pair's fee instead of the flat base fee. A core out of reach of everything just sits idle. The same rules apply when
  another mod draws through the Rift API.
- **`guardianRespawn`, cooldown:** a summoning ritual at one of Draconic's island grid points (an island DA never saw
  broken) needs a real Chaos Island there: End Stone in at least 12 of 81 columns sampled within 32 blocks of the
  centre, down to 60 blocks below it. Empty grid points are refused (logged as "Chaos Guardian respawn refused").
  An island whose Chaos Crystal is gone but was never recorded is recorded the first time a ritual looks at it and
  starts its cooldown (`cooldownHours`, 24 by default) then. A finished ritual also starts the clock, so a crystal
  that disappears without a break or explosion still leaves the island on cooldown.
- **`pedestal` and `tablet`, chunk cap:** portals load the chunks around their destination (`ticketRadius`, 3x3 by
  default) while they load, stay open and linger. New keys in `[portalPedestal.loading]` of
  `[portalPedestal]` (`[pedestal]` before #165) in `config/draconicascension-common.toml`: `maxLoadedChunksServer` (256) and `maxLoadedChunksPerPlayer` (90, so 10
  portals at radius 1: one full Chaotic pedestal), 0 = no cap. A pedestal portal counts for the player who opened it, or the pedestal's owner
  (computers); a tablet portal for its holder. Held-open portals and the linger after a close count. Opening one more
  portal over either cap is refused with "Too many chunks loaded by portals" (computers get `chunk_cap`); the refusal is
  logged.
- **Client, distance detail (run 3):** far block models draw less. Past 40 blocks: Field Crystal power arcs, Fusion
  Conductor arcs and injector beams, and Rift beams (a link beam stays while any part of it is within 40 blocks). Past
  32 blocks: the Compact Energy Core's swirl shell (the inner orb and rings stay). Past 64 blocks: the Crystal Network Monitor's
  crystal and map (its world overlay keeps its 160 block range). Closer than that everything looks as before.
- **`fieldCrystal`, arcs:** with more than 32 machines in range, the 32 nearest the crystal get arcs (before: none).
- **`catalyst`, overlay:** above 4,000 fixed lines (links, rings, machine boxes), only the 4,000 nearest the player are
  drawn, picked again after moving 8 blocks, with an action-bar note "showing the nearest 4,000 of N lines" once when
  that starts. Flow dashes far from the player are left out with them.
- **`rift`, moving a crystal between channels (run 4a):** joining, creating and leaving a channel from a Rift block's
  screen now needs the block's owner or their team (or an op). A channel manager can still change the block's settings
  and switch members on and off from the network page, but no longer takes someone else's crystal off its channel; the
  screen says "Only the owner or their team may move this block to another channel".
- **Who sees what (run 4a):** the owner, their team or an op see a block's full data; anyone else sees its status and
  counts only.
  - Crystal Network Monitor: a stranger gets the totals, the crystal, machine and warning counts and the redstone state; no
    positions, block names or owner, and no world overlay. The lists say "Only the owner's team sees the crystals and
    machines".
  - Rift Charger: the paired Link Cards (player names and codes) are listed only for the owner's team; others see how
    many there are. The cards and the owner are no longer in the block's sync to every nearby client.
  - Rift network page: the 60-second flow graph goes only to players who may view the channel.
- **`rift`, chunk loading on a Drake crystal (run 4a):** switching chunk loading on is refused when the crystal's buffer
  can't hold one second of the cost (`chunkLoadCost` x 20, 100,000 OP by default; a Drake holds 8,192), with "This
  crystal can't pay for chunk loading ...". Switching it off always works.
- **`rift`, channel roles (run 4a):** a channel lists at most 256 players with a role; adding one more says "This channel
  already lists 256 players". Players already listed can still be changed or removed.
- **`ward`, claims (run 4a):** with `respectClaims` on, a chunk another team claims after it was warded leaves the ward
  (and its chunk loading) within 30 seconds, and on the first second after the crystal loads. The crystal's own chunk
  stays. Each drop is logged.
- **`ward`, own-chunk ticket (run 4a):** a ward with chunk loading on keeps its own chunk loaded for 10 minutes after it
  goes DOWN (no power) or OFF (redstone), so cable power or a signal can bring it back. After that the ticket goes, and
  the chunk unloads like any other; the ward takes it again once it is running.
- **Screens (run 4a):** screen reads are limited per player: a screen refresh at most every 5 ticks per block, the Ward
  Crystal map every 40 ticks (2 s). A map asked for sooner is answered as a plain refresh, so reopening the map within 2 s
  shows it on the next 10-second map refresh.
- **Rift API `feed` (run 4a):** power fed into a channel through the API (by other mods; no DA block calls it since
  the crystal's item slots went in #95 and the Charger's slots fill its own buffer, #108) reaches only members and
  Compact Cores in range of the feeder, and each pair pays its fee, like a crystal sending it.
- **Compact Generator and Mob Grinder owner (run 4b):** the player who places one owns it (saved with the block, not
  on its item). Only the owner, their team or an op may change the generator's mode, the grinder's zone, area, item and
  XP toggles and its mob filter, either one's redstone switch, or take or store grinder XP. Anyone else gets "Only
  <owner>'s team can change this machine". One placed by a machine, or from before 1.8.0, belongs to the first player who
  changes a setting. The fuel, weapon and charge slots are unchanged.
- **Dismantle (run 4b):** sneak + right-click with a wrench no longer picks up blocks that can't be broken (a pedestal's
  portal) or blocks out of reach. A Fusion Conductor picked up this way now keeps its stored OP on the item, as when
  broken by hand.
- **`pedestal`, refunds and landings (run 4b):** closing a portal before its far side was ready (the Close button, a
  lost portal block) gives back all the OP it took. A pedestal whose chunk unloads, or a server that stops, while a
  portal is loading saves that OP back into its buffer. A right-click with a powered tool, weapon or armour no longer
  puts it in the capacitor slot (the same rule as the Power page button). The landing is checked for claims and ward
  locks where the player actually lands, not only at the point; and when someone walks through a portal held open, the
  landing is checked again (still a floor and room): if it was built over, the nearest safe place is used, and with none
  left the portal closes with "The landing was built over ...".
- **Soulbound (run 4b):** if another mod cancels a death after Soulbound took the pieces, they come back (with their
  OP) at the end of that tick instead of waiting for a respawn that never comes. A saved kept piece that can no longer be
  read (an item from a removed mod) is skipped with a log warning; the others still come back.
- **Soulbound, fake players (issue #7):** another mod's fake player (a deployer, a turtle) that dies keeps nothing: it
  never respawns, so its soulbound gear drops as it would without the module.
- **`pedestal`, saved data (run 4b):** a pedestal holds at most 500 points by default (`maxPoints` in `[portalPedestal]`, was
  0 = unlimited; existing lists over 500 keep their points but can't add more). The saved list of a pedestal that was
  broken and not placed again is forgotten after 90 days (its item then starts empty); pedestals broken before 1.8.0
  count from the first start on 1.8.0. The tablet's point limit is unchanged.
- **Pack installer opt-in (run 4b):** the installer (quest chapters into `config/ftbquests/`, Draconic's
  `chaosIslandSeparation` = 2000, renaming our old KubeJS scripts) runs only with `packInstaller = true` in
  `config/draconicascension-startup.toml` (default `false`). Our pack ships the file with `true`; an instance set up by
  the pack before 1.8.0 (it has `config/draconicascension/backup/` or our quest chapter, and no startup file) gets it
  written with `true` once at start.

Issue #16 (2026-12-09) for `soulSpawner`, Soul Spawner tiers (`docs/plans/spawner-tiers.md`): Wyvern, Draconic and Chaotic Soul Spawners above Draconic's Stabilized Spawner, made in place by Soul Spawner Kits (the Wyvern kit takes Draconic's spawner of any core tier and gives the core back; then one kit per step). OP per mob by health, delay and batch per tier, the local cap, a nearby cap, a per-dimension tick budget, an optional natural mob cap, Draconic's soul list and boss rule, PositionCheck (Ward Crystals, claims), a despawn keep, redstone (a signal stops it), Jade, the soul kept on the broken item, recipes, the guide page, three invisible quests, the wiki source `docs/wiki/soul-spawner.md`. 12 GameTests (`SpawnerGameTests`) and `SpawnerLogicTest`. 50%, off until the owner tests it in game. Point 3 is N (placeholder art: our crystal slab textures with the vanilla cage; first-pass kit icons), 6 is Y (new blocks, no old data; Draconic's spawner is only changed by a kit), 8 is Y (names, tooltips, Jade, `LangKeysTest`), 9 is Y (Jade only in `DAJadeSpawner`). Part 2 (#16, second job): the Creative Soul Spawner (#181 pattern), the fusion upgrade for a carried spawner (lower spawner + next kit), `blockedMobs`, balance rules in `SpawnerLogicTest`, 4 more GameTests (nearby cap, tick budget, Creative, fusion data). Left: the renderer (soul mob in the cage), final art, a screen, in-game balance, the server test, the wiki publish, the switch.

Issue #12 (2026-12-10) for `riftNexus`, the Chaotic capstone (plan `docs/plans/chaotic-capstone.md`): one block, the **Chaotic Rift Nexus** (fusion: Chaotic Rift Crystal catalyst, 2 Chaotic Cores, 2 Chaos Shards from the Chaos Guardian, 2 Large Chaos Fragments, a Dragon Heart; 2B OP). While its upkeep is paid (250k OP/t, once a second, from a 300M OP buffer; `[riftNexus]` in the server file) its owner's and the owner's team's Rift power channels cross dimensions at every tier for the normal cross fee (`RiftLogic.fees(..., linked)`, `RiftEngine.LINKED`), Vault Tablets and Terminals open their vaults in other dimensions for the same-dimension cost (`RiftRemote.near` / `linked`), and Draconic and Chaotic tanks pay nothing away from home (`TankTile.away`). Short of power it pauses and starts again at 5 seconds of upkeep; the link is never saved and nothing is moved or deleted. One working Nexus per owner (others Standby). Flat screen, Jade, JEI page, guide page `endgame/rift_nexus.md`, an invisible quest, wiki source `docs/wiki/rift-nexus.md`, export shots. `NexusLogicTest` and 4 GameTests (`NexusGameTests`: two dimensions linked, upkeep drain, upkeep failure keeps everything, switch off). The switch off also stops placed ones. 40%, off. Point 3 is N (placeholder: DA's Chaotic rune stone textures), 6 is Y (a new block; the networks only change while a Nexus is linked), 8 is Y (`LangKeysTest`), 9 is Y (Jade only in `DAJadeNexus`), 10 is Y (once a second per Nexus, a look-up in a short list per channel, counts every 5 s from the saved lists). Left: 1, 2, 5, 7 (balance against the pack) in game, final art, the Drake / Wyvern tank merge, the wiki publish, the switch.

Issue #357 (2026-12-10) for `launchPad`, Launch Pads: Drake, Wyvern, Draconic and Chaotic Launch Pads and a Creative one. A low plate that flings a player who steps on it the way it faces (set from where the placer looks), at one of five angles (90 to 30 degrees, sneak + right-click; the top shows a ring or 1 to 4 chevrons), at a strength step set by right-click (Drake 4 steps to Chaotic 10) or by the redstone signal (15 = the top step). A little energy a launch from its own buffer (OP or FE in; none on Creative); short of it a soft click and smoke. No fall damage after a launch until the player lands (an entity attachment that is never saved: cleared on landing, on any other damage or after `fallGuardSeconds`). `flingMobsAndItems` (server, off) also launches mobs and items. Entities come from `stepOn`, a per-entity cooldown stops repeats, the block entity never ticks and the state changes only on a click. Jade (ready, stored, step, angle), JEI page, guide page `machines/launch_pad.md`, four invisible quests, wiki source `docs/wiki/launch-pad.md`, the showcase row, our own art (`tools/make_launch_pads.py`, 16x, 32x, 64x). `LaunchMathTest` and GameTests (`LaunchPadGameTests`). 50%, off. Point 3 is ? (our own first-pass art, not yet seen in game), 6 is Y (new blocks), 8 is Y (`LangKeysTest`), 9 is Y (Jade only in `DAJadeLaunchPad`), 10 is Y (no tick, no scan). Left: 1, 2, 5 and 7 (the speeds and costs against the pack) in game, the wiki publish, the switch.

Issue #358 (2026-12-10) for `elevator`, Elevator Crystals: Drake, Wyvern, Draconic and Chaotic Elevator Crystals and a Creative one. A full block to stand on: jump to go to the next Elevator Crystal straight above, sneak to go to the next one below (`ElevatorMath.find`: the nearest one within the range of the one you leave, Drake 24 to Chaotic 256 blocks, through at most `floorBlocks` = 16 solid blocks; any tier counts; a target needs 2 free blocks on top, one without room is skipped and counted as floor, and if nothing else is found the bar says it has no room). Arrival on the target's top centre, yaw and pitch kept, no motion carried over. A little energy a trip from the crystal you leave (OP or FE in; none on Creative); short of it, or no target, a soft click and a bar line at most once a second. Input: the client watches the jump and sneak keys only while its player stands on one and sends `ElevatorNet.Use` on a fresh press; the server checks the block under the player, the target, the energy, a 10-tick cooldown and a 4-tick gap between tries. No ticking, no scans. Jade (ready, stored, range), JEI page, guide page `machines/elevator_crystal.md`, four invisible quests, wiki source `docs/wiki/elevator-crystal.md`, the showcase row (z 93, a second crystal 4 above each), our own art (`tools/make_elevators.py`, 16x, 32x, 64x). `ElevatorMathTest` and GameTests (`ElevatorGameTests`). 50%, off. Point 3 is ? (our own first-pass art, not yet seen in game), 6 is Y (new blocks), 8 is Y (`LangKeysTest`), 9 is Y (Jade only in `DAJadeElevator`), 10 is Y (no tick, no scan; one column search per press). Left: 1, 2, 5 and 7 (how the keys feel, ranges and costs against the pack) in game, the wiki publish, the switch.
