# Jade: every DA block (#138)

Which Jade provider shows each DA block, and what it says. Part of #65; the wording rules are in
[STYLE-GUIDE.md](STYLE-GUIDE.md) section 3, "Jade" (#105). `JadeCoverageTest` fails when a DA block class is in
neither column below, so a new block gets a provider or a reason here.

## Line order (the same on every block)

1. **State**: the screen's status line in its colour and icon (`StatusBox`), when the block has one.
2. **Stored**: `JadeLines.stored`, gold.
3. **Key values**: flow (`JadeLines.flow`, aqua), output, progress, XP (`JadeLines.xp`, green), item.
4. **Modes and channel**. A Rift channel line is in the channel's own colour, the colour of its sigil in the
   channel list (`JadeLines.channel`, #162); "No channel" is grey (`JadeLines.noChannel`). Channel lines under
   details stay dark grey like every detail line.
5. **Redstone**: `RedstoneButton.jadeLine` ("Redstone: With signal", hidden when Always on), or
   `JadeLines.redstoneOutput` for a block that gives a signal ("Redstone output: Fill level", hidden when Off).
   Nothing but details follows it (#162; `JadeWordsTest.redstoneLineAfterKeyValues`).
6. **With details** (Jade's details key): extra numbers, then **Owner** last (`JadeLines.ownerDetail`, dark grey).
   The Trophy Pedestal shows its owner always: who placed it is what it is for.

## Blocks with a provider

| Block (shown name) | Block class | Provider | Lines |
|---|---|---|---|
| Fusion Conductor | `FusionConductor` | `DAJade` | status, stored, speed, injectors off, locked recipe, redstone; details: crafts, owner |
| Monitor (was Core Monitor and Rift Meter, #107) | `CoreMonitor` | `DAJadeMonitor` (#138) | state word or "Not linked" / "No Rift channel", stored, flow, channel in its colour (Rift), redstone (when the alarm works), redstone output; details: owner |
| Compact Energy Core (4 tiers) | `CompactCoreBlock` | `DAJadeGadgets` | stored, flow, redstone; details: faces |
| Rift Magnet (3 tiers) | `MagnetBlock` | `DAJadeGadgets` | state, stored, store slots, XP, channel, redstone; details: box and upkeep (#162: channel before redstone) |
| Compact Generator (4 tiers) | `CompactGeneratorBlock` | `DAJadeGenerator` | stored, rate, fuel left, tank, redstone (#162) |
| Chaos Crux | `ChaosCruxBlock` | `DAJadeCrop` | stored, crop progress |
| Chaos Planter Feeder | `ChaosFeederBlock` | `DAJadeCrop` | stored, planter it feeds |
| Celestial Manipulator (4 tiers) | `CelestialBlock` | `DAJadeCelestial` | stored, running, lock, speed, redstone; details: owner (#138: was always shown) |
| Mob Grinder (3 tiers) | `MobGrinderBlock` | `DAJadeGrinder` | state (#138: first, coloured), stored, zone, XP, kills, redstone (#162) |
| Soul Spawner (3 tiers, #16) | `SoulSpawnerBlock` | `DAJadeSpawner` | state (first, coloured: the screen's words), stored, soul mob, Mob cap "n / max" (#314), "Upgrades: Speed, Count" (the cards in use, #313), next spawn (while running), mobs made, Mob Grinders reaching it (#314), redstone |
| Portal Pedestal (4 tiers) | `PedestalBlock` | `DAJadePedestal` | stored, portals, points, hold; details: Use, channel, owner |
| Chaos Summoning Crystal | `SummoningCrystalBlock` | `DAJadeSummoning` | state, crystals |
| Vault (4 tiers) | `VaultBlock` | `DAJadeVault` | key, size, fill, Push / Pull power while its port is open (#178: the card on Cable and working here; a cable or a crystal fills it); details: sides, filter, how power gets in, owner |
| Vault Terminal | `RiftTerminalBlock` | `DAJadeTerminal` (#138) | state ("Ready" / "No power"), stored. #299: runs after Jade's own lines, like `DAJadeTank`, so Jade's FE bar is taken out (`JadeWordsTest`) |
| Rift Tank | `TankBlock` | `DAJadeTank` (#11) | channel colours and fill, or "Not linked"; stored OP (Jade's own bars show the fluids). #284: runs after Jade's own lines, like `RiftJade`, so Jade's FE bar is taken out (`JadeWordsTest`) |
| Draconic Enchanter (3 tiers, #422) | `EnchanterBlock` | `DAJadeEnchanter` | stored OP, the tier's cap ("up to 2 levels above their vanilla max"), "Auto: On · N on the job list" while Auto is on (#435, #492), "Redstone: <mode>" when not Always on; details: owner |
| Chaotic Rift Nexus | `NexusBlock` | `DAJadeNexus` (#12) | state line (Linked / Paused / Standby / Off, with its icon), stored OP, upkeep while linked; details: owner |
| Solar Crystal (4 tiers) | `SolarCrystalBlock` | `DAJadeSolar` | state (#138: now first), stored, output, comparator, redstone (#162) |
| Crystal Network Monitor | `CatalystBlock` | `DAJadeCatalyst` | state with counts, stored, flow, redstone output |
| Field Crystal (4 tiers) | `FieldCrystalBlock` | `DAJadeCrystals` (#138) | state ("Powering 3 of 5 machines"), stored, redstone; details: owner. #299: runs after Jade's own lines, like `DAJadeTank`, so Jade's FE bar is taken out (`JadeWordsTest`) |
| Ward Crystal (4 tiers) | `WardCrystalBlock` | `DAJadeCrystals` (#138) | state ("Running (4 / 9 chunks warded, ...)"), stored, redstone; details: owner. #299: runs after Jade's own lines, like `DAJadeTank`, so Jade's FE bar is taken out (`JadeWordsTest`) |
| Rift Crystal, Creative Rift Crystal | `RiftCrystalBlock` | `RiftJade` | channel, state, mode, sides, flow, buffer, alarm, Void, surge, redstone (#162); details: channel totals, owner |
| Rift Meter (hidden since #107; an old one turns into a Monitor when its chunk loads) | `RiftDeviceBlock` | `RiftJade` | channel, state, alarm, redstone (#162); details: owner |
| Rift Charger (4 tiers) | `ChargerBlock` | `ChargeJade` | cards, channel, last second, upkeep; details: owner |
| Sensor (4 tiers) | `SensorBlock` | `SensorJade` | watch, value, redstone output, seen; details: owner |
| Repair Station (3 tiers, #421) | `RepairStationBlock` | `DAJadeRepair` | state (the screen's words: Repairing with the speed, Done, Waiting, Skipped and why), the item's durability while one is in, stored. After Jade's own lines, like `DAJadeLaunchPad`, so Jade's FE bar is taken out |
| Disenchanter (3 tiers, #499) | `DisenchanterBlock` | `DAJadeDisenchanter` | state (the screen's words; a Control stop in the Control panel's words, as #497), the mode (Pull, Split level, Drop level; #499 step 2), what is picked (All or one enchantment), Auto, plain books, stored (only while pulls cost energy), its XP tank (liquid XP cost, or while it holds XP; the shared XP line) and Feed Enchanter (#499 step 3). After Jade's own lines, so Jade's FE bar is taken out |
| Crystal Quarry: Controller (5 tiers), Casing, Crystal (#511) | `QuarryControllerBlock`, `QuarryPartBlock`, `QuarryCrystalBlock` | `DAJadeQuarry` | controller: state (the screen's words), the job's chunk and layer, items held for want of room, stored (not on Creative; Jade's FE bar is taken out). Casing and crystal: part of a formed quarry or not |
| Chrono Crystal (5 tiers, #512) | `ChronoCrystalBlock` | `DAJadeChrono` | state (the screen's words), speed and the machines and growing blocks it speeds up, OP a tick (not on Creative), stored, owner (with details). #560: after Jade's own lines, so Jade's FE bar is taken out |
| Any block a Chrono Crystal or burst speeds up (#587) | every `Block` (server data only while sped up) | `DAJadeChrono` (`chrono_sped`) | "Sped up 16x by Chrono Crystal" (`ChronoSpeed.at`); for a DA machine with the game-tick meter (`GameTickIO`) also "Draws 518k OP/t (normal 32.4k OP/t)": measured over the last second, normal = measured / speed |
| Elevator Crystal (4 tiers and Creative, #358) | `ElevatorBlock` | `DAJadeElevator` | state (Ready / No power), stored (not on Creative), range and floor limit. No target search (that runs only on a key press). After Jade's own lines, like `DAJadeLaunchPad`, so Jade's FE bar is taken out |
| Crystal Companion (entity, #613) | `CrystalCompanion` (entity) | `DAJadeCompanion` | tier, owner (server sends the name). Jade's own health line stays |
| Companion Charger (#613 part 3) | `CompanionChargerBlock` | `DAJadeCompanion` (`companion_charger`) | state (the right-click line: empty, regrowing with the percent, waiting for power, room, the limit, or refused), stored |
| Launch Pad (4 tiers and Creative, #357) | `LaunchPadBlock` | `DAJadeLaunchPad` | state (Ready / No power), stored (not on Creative), the strength step it launches at now ("(redstone)" while a signal sets it), angle and way. Runs after Jade's own lines, like `DAJadeTerminal`, so Jade's FE bar is taken out |
| Weave I/O, Weave Relay, Weave Tap (#185) | `WeaveBlock`, `WeaveTapBlock` (extends it, so the same provider) | `DAJadeWeave` (#80) | state (the screen's line), links and crystals, one line per link (#188: the crystal at the other end, how far, and up to three channels crossing it, → out of this crystal, ← in, ↔ both ways; four links, the rest with details), then one line per side, type and direction that is on: side, colour, type, In or Out, and the power (redstone) or the rate per 10 ticks (items, fluids) (#187) (aqua with a signal, grey at 0, gold held, red can't work), then one line per thread end that is on, in the same words with its block and face (#189: the wireless cards became threads; red when broken or protected, #192), network name; details: colour strengths, owner. No power, no redstone control: no stored or redstone line |
| Crystal Light, Inverted, Rainbow | `CrystalLightBlock` | `DAJadeLight` | shape, light mode |
| Rift Lamp, Inverted | `RiftLampBlock` | `DAJadeLight` | light mode |
| Crystal Lantern | `PillarLanternBlock` | `DAJadeLight` | light mode |
| Trophy Pedestal (4 tiers) | `TrophyPedestalBlock` | `DAJadeTrophy` | item, owner |

## Blocks with no provider

| Block (shown name) | Block class | Why |
|---|---|---|
| Pedestal Portal | `PedestalPortalBlock` | lives a few seconds; Jade shows its name |
| Energy Trim | `EnergyTrimBlock` | decoration, no state |
| Polished Stone, Rift Rune Stone (#71) | `JoiningBlock` | decoration; the joined sides only change the look |
| Crystal Fence Gate (#311) | `CrystalGateBlock` | decoration; up / down only join stacked gates into one look |
| Crystal Door (#298) | `CrystalDoorBlock` | decoration; a door, open / closed shows in the look |
| Crystal Trapdoor (#349) | `CrystalTrapdoorBlock` | decoration; a trapdoor, open / closed shows in the look |
| Stone and Crystal Walls (#354) | `DecoWallBlock` | decoration; a wall, which sides join shows in the look |
| Crystal Fence (#354) | `CrystalFenceBlock` | decoration; a fence, which sides join shows in the look |
| Stone Pillar (#355) | `StonePillarBlock` | decoration; axis and caps show in the look |
| Stone Capital (#355) | `StoneCapitalBlock` | decoration; the sides only change the look |
| Stone Base (#364) | `StoneBaseBlock` | decoration; the sides only change the look |
| Crystal Glass, Tinted Crystal Glass (#371), Clear Crystal Glass (#378) | `CrystalGlassBlock` | decoration; the joined sides only change the look |
| Dragon Bust, Dragon Head (#372) | `DragonStatueBlock` | decoration; only a facing, shown in the look |
| Decorative Pipe (#373) | `DecoPipeBlock` | decoration; carries nothing, the joined sides only change the look |
| Glyph Tile (#356) | `GlyphTileBlock` | decoration; rune, glow and pressed show in the look (the lamps show no power in Jade either) |
| Decorative Crystal (#224) | `DecoCrystalBlock` | decoration; style, tier and options show in the look (the picker and the item tooltip name them) |
| Chaos crop | `ChaosCropBlock` | Mystical Agriculture's crop; the Chaos Crux and planter lines give its progress |
| Bricks, tiles, chiseled, stairs, slabs, walls, fences, gates | vanilla classes | decoration, no state |
