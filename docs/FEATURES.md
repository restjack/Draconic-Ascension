# Feature switches

Every Draconic Ascension feature has a switch that decides whether its recipes load. A switch that is off means the feature can't be crafted and JEI doesn't show its recipes. The items and blocks stay registered: ops can `/give` them for testing, and anything already placed keeps working (a feature's own `enabled` setting, where it has one, still decides whether it works).

Features still being tested are **off by default**. A feature may go on at **80%** (see the definition of done below).

Priority (Eli, 2026-12-02): `injectorKits`, `soulbound`, `looting` and `sensor` are low-priority work in progress and stay off for now.

## Switching a feature on

- **For everyone (a release):** change its default in `src/main/java/dev/restjack/draconicascension/Features.java` and its row below in the same commit. Remove any `"invisible": true` flag from its quests in `src/main/resources/draconicascension/install/config/ftbquests/quests/chapters/draconic_ascension.json5`, and the "Not craftable yet" note from its guide pages (GuideME `.md` and Patchouli `.json`). `FeatureSwitchesTest` checks this table against `Features.java`.
- **On one server:** set the key in the `[features]` section of `config/draconicascension-common.toml` (`crusherOreRecipes` is at the top of that file), save, then run `/reload`. No restart is needed. Players need nothing on their side.
- `features.wardCrystal` only gates the Ward Crystal recipes; the `[wardCrystal]` section holds its numbers.
- Recipes in more than one feature need every key: the Looting modules need `looting` and `scythe`, the Chaotic Sensor needs `sensor` and `rift`. A key the mod doesn't know counts as on.

## Definition of done (Eli, 2026-11-30): when a switch may go on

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

Points 1-11 are the list above: **Y** seen in the repo, **N** missing, **?** can't be judged from the repo (needs an in-game check), **-** doesn't apply. Point 4 is split out in the next table. Point 8 shows the Jade part only; for items, which have no Jade line (`tablet`, `scythe`), it shows the names and tooltips, which `LangKeysTest` checks. Tested in game: the Solar Crystal (Eli, 2026-11-30); the Pedestal, Tablet, Mob Grinder, Compact Generator, Celestial Manipulator, Chaos Summoning Crystal, Drake gear and Scythes in the DA Test instance, then switched on at 80% (Eli, 2026-12-02); the Chaos Crop the same way, with Mystical Agradditions and AgriTech (Eli, 2026-12-02); the Chaos Crux and Chaos Feeder look and the Tablet icon, both final (Eli, 2026-12-03).

Job 19, part 1, run 2a (2026-12-03) for `riftVault`: the storage, blocks, items, recipes and a plain screen. Point 1 is N (no renderer: the colours are not shown on the block yet; run 2b), 3 is N (placeholder art), 6 is Y (new block, no old worlds), 8 is Y (Jade lines, tooltips, `LangKeysTest`), 9 is Y (`OptionalModsTest`: Jade only in `DAJadeVault`, FTB only through `RiftTeams`). Left: the 2b screen (search, sort, fill, slot memory, crafting grid, whitelist screen), the renderer and sounds, quests, the wiki, every in-game check.

Run 2b (2026-12-03): the full screen (search, sort, fill existing stacks, slot memory, no-sort slots, crafting 3x3, insert whitelist), the renderer, the item colour code, sounds, the kit burst, the remote-open shimmer hook and `VaultShots`. 45%: part 1 is built but nothing is tested in game yet, and parts 2 (Rift Tablet, Rift Terminal) and 3 (upgrades, quests, wiki) are not built. Point 1 is ? (the renderer and item model are there, untested in game), 3 is Y (Eli's approved look, 2026-12-03, `docs/jobs/19-vault-design.md`; the sounds are vanilla events behind DA names), 10 is ? (42 quads a vault, 8 more while open, body and inlays only past 24 blocks). Left: every in-game check, parts 2 and 3, quests, the wiki.

Run 2c (2026-12-03), fixes from Eli's first in-game test of the 3f71685 jar: stacks x2 / x4 / x8 / x16 (Drake 7,680 items to Chaotic 184,320; the Drake vault must not hold less than the Draconium Chest it is made from from Wyvern up), a screen sized from the channel so every slot shows (15x4 to 18x10, scrolling only when the window doesn't fit), no cut-off text, the swirl drawn additively (it flickered), inlays truly full-bright (they were normal-shaded) with dark dyes lifted, the vault item's display transforms spelled out, Jade's channel size apart from the fill, and "<1%". Still 45%: nothing of 2c is tested in game yet. Point 1 stays ? (renderer fixes untested), 8 is Y (Jade wording), 10 is ? (4 swirl quads now, not 8; up to 180 slot elements on the screen).

Run 2d (2026-12-04), the 13 fixes from the hub's audit of 4957612 (`docs/jobs/19-audit-fixes.md`): a vault slot hands its menu one stack and writes in-place changes back through the channel's rules (the bundle dupe and loss), refused items go back to the player, no new stack per slot per tick, one normal stack per shift-click, slot memories in the data budget, Export off by default on Personal and Team vaults, unencodable items kept, the item data fixer on load, corrupt slot indexes capped, server-only unload, a steady look clock, whitelist by item, and no leaked viewer count. Unit-tested in the pure model (`VaultSlotCacheTest` replays vanilla's bundle click order); no GameTest. Still 45%: none of it is tested in game, and parts 2 and 3 are not built. Point 6 stays Y (channel files go to version 3 and still read 1 and 2; old whitelists lose their components on read).

Run 2e (2026-12-05), Eli's "hide the extra information" toggle: a 7th button "i" under the vault screen's buttons hides the channel box (the screen is 148 px narrower; hover "i" to read the same lines), remembered per player in a new CLIENT config (`draconicascension-vault-client.toml`, `riftVault.showInfo`, default shown). The layout is now a pure, unit-tested `VaultLayout` (every tier and slot count, both states, no overlaps). Still 45%: untested in game. Point 8 stays Y (`LangKeysTest`, plus the new keys in `VaultLayoutTest`).

Run 2f (2026-12-05), the screen and settings redesign (`docs/jobs/19-run-2f-2g.md`): the "Forged" skin from our own `tools/make_vault_gui.py` textures, no info panel (the 2e "i" toggle and `showInfo` are gone; the client config keeps the new Screen switches, the sort order, the last 5 searches and the locked slots), a title with the channel name and the tier, a fill bar, who's viewing, a search box synced with JEI, 6 buttons (Settings, Sort with 6 orders, Fill, Deposit, Restock, Pin), pop-up hints or a status line, the survival-style player area (armour, offhand), Ctrl+Shift-click, the wheel's one item, Alt-click locks, and a settings page of cards (Channel, Screen, Automation with an isometric vault, Filter, Vaults on this channel with Ping, Copy / Paste / Reset). Data: sides saved relative to the latch, the export switch removed (new Team and Personal vaults start on In), the whitelist became an Allow / Block filter with tag and mod chips, no-sort marks became pins that pipes skip; old saves migrate. GameTests: pipe vs pin, tag filter. Still 45%: none of it is tested in game. Point 6 stays Y (old sides, export and whitelist migrate on read; `VaultSidesTest`), 8 is Y (`VaultClientBitsTest` checks the screen's keys).

Run 2g (2026-12-05), per-tier channels, upgrade cards and double vaults (`docs/jobs/19-run-2f-2g.md`): the key carries the tier (index version 2 migrates; lower-tier vaults on a grown channel join their own, empty, tier), cards in the channel file (version 4): Drake / Wyvern / Draconic / Chaotic Stack (4 / 16 / 64 / 1,024 stacks a slot, one stack without a card), Void (Always / Only when full, tray, day count), Compacting (`#c:ingots` / `#c:gems` that craft back) and Push / Pull (Rift channel or cable power per vault); kits and fusion move items and cards up a tier after a confirm; double vaults (twice the slots, scrolling past 10 rows); 7 card recipes behind `riftVault`. Unit tests for keys, migration, cards, void, upgrade and push/pull; GameTests for both void modes, the kit move and push/pull with and without power. Still 45%: none of it is tested in game. Point 6 is Y (index v1 to v2 and channel files v3 to v4 read on load, free stack card for non-Public channels over one stack; `VaultMigrationTest`).

Screen redesign (2026-12-05, `fix/vault-forged-look` merged into `feat/rift-vault`): the blocks are Drake / Wyvern / Draconic / Chaotic Vault (the ids keep `rift_vault`), a Sophisticated Storage style screen (title-only header, the grid, the player 3x9 and hotbar centred on a lower panel with the crafting 3x3 to the right, no armour, offhand or player model), the buttons in a side tab (Settings, Sort, Fill, Deposit, Restock, Pin, Search; Search opens a field in the header), a restyled settings page that starts with a Storage card (the fill bar and the stack card), colours picked from a palette and sent in one re-key with Apply / Undo, the Upgrade cards on the settings page (no left tab, Eli), and no "who's viewing" heads. Every window fits 960 x 540, doubles included (`VaultLayoutTest`). Still 45%: none of it is tested in game.

Job 17 (2026-12-03) for `chaosCrop`, `pedestal`, `tablet` and `scythe`: point 6 is Y because there has been no public release yet, so there are no old worlds to load (Eli). Point 9 is Y from `OptionalModsTest` and `SoftDependencyTest`. What is left is in-game checks, at roughly 2-3% each, and the wiki (point 4, owned by the hub): `chaosCrop` 90 (left: 1, 10, wiki), `pedestal`, `tablet` and `scythe` 85 (left: 1, 2, 5, 7, 10, wiki). The check list is in `docs/jobs/17-plan.md`.

| Key | Recipes and items | Default | % | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `rift` | `rift/`: Rift Crystals (Drake to Chaotic), Rift Meter, Dimensional Upgrade | on | 90 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `riftCharging` | `rift_charging/`: Rift Chargers (Drake to Chaotic), Rift Link Card | on | 85 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `gadgets` | `gadgets/`: Compact Energy Cores, Rift Magnets (Wyvern to Chaotic) | on | 85 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `fieldCrystal` | `field_crystal/`: Field Crystals | on | 90 | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `wardCrystal` | `ward_crystal/`: Ward Crystals | on | 90 | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `machines` | `machines/`, `crystal_catalyst.json`: Crystal Catalyst, Fusion Conductor, Core Monitor | on | 90 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `solarCrystal` | `solar_crystal/`: Solar Crystals | on | 90 | ? | Y | ? | ? | ? | ? | ? | ? | ? | ? | Y |
| `crusherOreRecipes` | `compat/`: Draconium ore in other mods' crushers (top level of the toml, not in `[features]`) | on | 90 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | Y |
| `injectorKits` | `injector_kit/`: Injector Upgrade Kits (Wyvern to Chaotic) | off | 65 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | N |
| `soulbound` | `modules/item_wyvern_soulbound.json`: Wyvern Soulbound Module | off | 65 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | N |
| `looting` | `modules/item_*_looting.json`: Looting Modules (also need `scythe`) | off | 60 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | N |
| `compactGenerator` | `generator/`: Compact Generators | on | 80 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `chaosCrop` | `chaos_crop/`: Chaos Seeds, Chaos Crux, Chaos Feeder, fragments from essence, AgriTech planter | on | 90 | ? | Y | Y | ? | Y | Y | Y | Y | Y | ? | Y |
| `guardianRespawn` | `guardian/`: Chaos Summoning Crystal | on | 80 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `celestial` | `celestial/`: Celestial Manipulator tiers | on | 80 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `mobGrinder` | `grinder/`: Mob Grinder tiers | on | 80 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | Y |
| `sensor` | `sensor/`: Draconic Sensors (the Chaotic one also needs `rift`) | off | 50 | ? | ? | ? | ? | ? | ? | ? | Y | ? | ? | N |
| `pedestal` | `pedestal/`: Advanced Dislocator Pedestals | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `tablet` | `tablet/`: Draconic Tablets | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `drakeGear` | `drake_gear/`: Drake gear and its Drake to Wyvern upgrades | on | 80 | ? | ? | ? | ? | ? | ? | ? | - | ? | ? | Y |
| `scythe` | `scythe/`: Draconic Scythes | on | 85 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | Y |
| `riftVault` | `rift_vault/`: Vaults (Drake to Chaotic), Rift Colour Keys, Upgrade Kits | off | 45 | ? | ? | Y | ? | ? | Y | ? | Y | Y | ? | N |

`mysticalagriculture/ore_infusion/draconium_ore.json` (a recipe fix, not a feature) has no switch.

### Point 4: guides and links

| Key | Guide page (both formats) | Quest | JEI recipe | Wiki |
|---|---|---|---|---|
| `rift` | Y | Y | Y | ? |
| `riftCharging` | Y | Y | Y | ? |
| `gadgets` | Y | Y | Y | ? |
| `fieldCrystal` | Y | Y | Y | ? |
| `wardCrystal` | Y | Y | Y | ? |
| `machines` | Y | Y | Y | ? |
| `solarCrystal` | Y | Y | Y | ? |
| `crusherOreRecipes` | - | - | Y | ? |
| `injectorKits` | Y | Y | Y | ? |
| `soulbound` | Y | Y | Y | ? |
| `looting` | Y | N | Y | ? |
| `compactGenerator` | Y | Y | Y | ? |
| `chaosCrop` | Y | Y | Y | ? |
| `guardianRespawn` | Y | Y | Y | ? |
| `celestial` | Y | Y | Y | ? |
| `mobGrinder` | Y | Y | Y | ? |
| `sensor` | Y | N | Y | ? |
| `pedestal` | Y | Y | Y | ? |
| `tablet` | Y | Y | Y | ? |
| `drakeGear` | Y | Y | Y | ? |
| `scythe` | Y | Y | Y | ? |
| `riftVault` | Y (short) | N | Y | ? |

The off features' guide pages carry a "Not craftable yet on most servers" note, and every GuideME recipe box has a fallback text for a recipe that is switched off. Their quests (Wyvern, Draconic and Chaotic injector kits, Wyvern Soulbound) are invisible until the feature goes on.
