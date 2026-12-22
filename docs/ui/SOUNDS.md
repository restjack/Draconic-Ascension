# DA sounds (#140)

Every sound DA plays, as the base for the volume and repeat check. DA ships **no sound files**: every sound is
vanilla, played through vanilla or Brandon's Core, or one of DA's sound events (the Rift Vault's, the Weave's, the Laser Drill's hum), which point at vanilla
sounds (`assets/draconicascension/sounds.json`).

Shared set: `ui.UiSounds` (#140) holds the click, the alarm bell and the repeat gap. `UiSoundsFilesTest` fails the
build if a file plays the click or the bell itself, or if a file that plays a sound is missing from this list.

How to read the numbers: volume 1 is vanilla full volume. Above 1 a sound is not louder, it carries further
(16 blocks x volume). Pitch 1 is the normal pitch; lower is deeper.

## Screens

| What | Where | Sound | Vol / pitch | Repeats |
|---|---|---|---|---|
| Button press | every Brandon's Core `GuiButton` (most DA buttons, toggles, tabs) | `ui.button.click` | UI, pitch 1 | once per press |
| Row, cell, toggle and list clicks | DA's own clickable parts: `UiSounds.Client.click()` (Ward Crystal, Rift Crystal, Catalyst, Field Crystal, Rift Charger, Magnet and Sensor filters, Rift Vault panels, Channel list, Sides picker, Light shape, radial wheels, tablet and pedestal pages, Rift Vault search clear) | `ui.button.click` | UI, pitch 1 | once per click; drags and empty space are silent |
| Light shape picker | `LightShapeScreen` | click | as above | mode cycle and shape pick |

Same click everywhere: Brandon's Core's default press sound is the vanilla UI click at pitch 1, and `UiSounds`
plays the same one. A click on empty space, a header or a "no row here" message stays silent; the status line says
why.

## Alarms and alerts

| What | Where | Sound | Vol / pitch | Repeats |
|---|---|---|---|---|
| Alert, Sound way (Core Monitor and every block on the shared alerts, #123) | `AlertSender` via `UiSounds.alarmTo` | `block.note_block.bell` | 1 / 0.6, only the player hears it | once per turn to bad (`Alerts.Edge`) |
| Alert Test button | `AlertSender.test` via `UiSounds.alarmTo` | bell | 1 / 0.6 | once per press |
| Monitor bell (Bell on; was the Rift Meter's sound, every kind since #107) | `TileCoreMonitor` via `UiSounds.alarmAt` | bell | 1 / 0.6, everyone near | every 2 s while alarming (`UiSounds.ALARM_GAP_TICKS`); was 1.5 volume |

## Portals, vaults and machines

| What | Where | Sound | Vol / pitch | Repeats |
|---|---|---|---|---|
| Portal opens (pedestal or tablet, both ends) | `PedestalPortalTile.opened` | `block.respawn_anchor.charge` | 0.6 / 0.8 | once per portal (new in #140; portals were silent) |
| Portal closes | `PedestalPortalTile.closing` | `block.respawn_anchor.deplete` | 0.5 / 0.8 | once per portal (new in #140) |
| Pedestal or tablet trip (whoosh) | `PedestalTravel.send` via `UiSounds.whoosh` | `entity.player.teleport` | 0.4 / 1.2, players; where you leave and where you land | once per traveller per 1 s (`UiSounds.TRAVEL_GAP_TICKS`, `UiSounds.Gaps`); new in #162, trips were silent |
| Rift Vault lid opens (first viewer) | `VaultTile.viewerOpened` | `rift_vault.open` (ender chest open) + `rift_vault.whoosh` (enderman teleport) | 0.5 / 0.75 and 0.25 / 0.6 | once per opening, not per viewer |
| Rift Vault lid closes (last viewer) | `VaultTile.viewerClosed` | `rift_vault.close` (ender chest close) + `rift_vault.chime` (amethyst chime) | 0.5 / 0.7 and 0.4 / 0.6 | once |
| Rift Vault locked to you | `VaultTile.open` | `block.chest.locked` | 1 / 1 | once per try (vanilla's own locked chest) |
| Rift Vault hum, lid open | `VaultBlock.animateTick` | `rift_vault.hum` (beacon ambient) | 0.25 / 0.6, client only | rare: a third of the random display ticks |
| Rift Vault remote shimmer | `VaultEffects.shimmer` | `rift_vault.remote` (respawn anchor charge) | 0.3 / 1.4 | once per remote open |
| Rift Vault kit tier-up | `VaultEffects.burst` | `rift_vault.upgrade` (beacon power select) + `rift_vault.upgrade_fill` (end portal frame fill) | 0.6 / 1 and 0.6 / 0.8 | once |
| Rift Vault colour change | `VaultNetwork.applyRekey` | `rift_vault.colour` (amethyst hit) | 0.6 / 0.8 to 1.55 by colour | once |
| Mob Grinder strike | `MobGrinderTile` | `item.trident.throw` | 0.7 / 0.55-0.65 | at most every 0.5 s (`UiSounds.MACHINE_GAP_TICKS`); was 1 volume on every strike (every 2-4 ticks) |
| Celestial Manipulator weather set | `CelestialTile` | `block.beacon.power_select` | 1 / 0.6 | once |
| Celestial Manipulator time warp starts / ends | `CelestialTile` | `block.beacon.activate` / `block.beacon.deactivate` | 1 / 1.2 | once each |
| Injector Kit upgrade | `InjectorKits` | `block.smithing_table.use` | 0.8 / 1.2 | once per use |
| Soul Spawner Kit upgrade; soul put in | `SoulSpawners`, `SoulSpawnerTile` | `block.smithing_table.use`; `particle.soul_escape` | 0.8 / 1.2; 1 / 1 | once per use (#16) |
| Dismantle (sneak + wrench) | `Dismantle` | the block's own break sound | half-way to full / 0.8 of its pitch | once |
| Scythe sweep | `ScytheItem` | `entity.player.attack.sweep` | 1 / 0.8, players | once per swing (vanilla attack cooldown) |
| Guardian respawn ritual starts | `GuardianRespawn.tryStart` | `block.end_portal.spawn` | 4 / 0.8, hostile | once (4 = heard to 64 blocks, on purpose) |
| Chaos Guardian returns | `GuardianRespawn` | `entity.wither.spawn` | 4 / 0.6, hostile | once |
| Crystal Weave link, thread made / unlink (#189: wireless cards became threads) | `WeaveTile` via `UiSounds.weave` | `block.amethyst_block.chime` / `hit` | 0.5 / 1.4, at the crystal clicked first | once per link or thread; at most every 0.5 s per crystal (`UiSounds.WEAVE_GAP_TICKS`, #80): a held right-click with the binder was a chime every 4 ticks |
| Weave Upgrade Kit (#320) | `WeaveKitItem` via `UiSounds.weaveUpgrade` | `block.weave.upgrade` (`block.beacon.power_select`), then the Weave chime | 0.6 / 1.4, then 0.5 / 1.4 | once per kit use |
| Rift Tank bucket, bucket slot, cauldron, liquid XP, upgrade | `TankTile` | `item.bucket.fill` / `empty`, `entity.experience_orb.pickup`, `block.beacon.power_select` | 0.3 (upgrade 0.8), at the tank | once per click or per container moved (every 5 ticks at most); off with the tank's Sounds setting (#11) |
| Crystal Fence Gate stack opens / closes by redstone (#311) | `CrystalGateBlock.neighborChanged` | the gate's own sounds (iron trapdoor open / close) | 1 / 0.9-1, like a vanilla gate | once per stack, at the gate that changed (a single gate plays vanilla's) |
| Crystal Door opens / closes, by hand or redstone (#298) | `CrystalOpenings.openByHand`, vanilla `DoorBlock`, `CrystalDoorBlock.neighborChanged` (double door, #362) | iron door open / close | 1 / 0.9-1, like a vanilla door | once per use or signal change (both halves move as one; a double door (#362) plays once, at the door used or powered) |
| Decorative Crystal picker click (#224) | `DecoCrystalScreen` via `UiSounds.Client.click` | the shared UI click | client only, at the player | once per click on a style, tier or option |
| Crystal Trapdoor opens / closes, by hand or redstone (#349) | `CrystalOpenings.openByHand`, vanilla `TrapDoorBlock` | iron trapdoor open / close | 1 / 0.9-1, like a vanilla trapdoor | once per use or signal change |
| Glyph Tile rune turned; pressed / let go (#356) | `GlyphTileBlock` | `block.deepslate_bricks.hit`; stone pressure plate click on / off | 0.6 / 1.2; like a stone plate | once per click; once per press and per release (it re-checks every 20 ticks with no sound) |
| Launch Pad strength or angle set (#357) | `LaunchPadBlock` | `block.comparator.click` | 0.5 / 0.8-1.4 by strength step | once per click |
| Launch Pad launch (#357) | `LaunchPadBlock` | `entity.breeze.jump` + `block.amethyst_block.chime` | 0.7 / 0.9-1.3 and 0.4 / 1.2-1.6 by strength | once per launch; the same entity waits `cooldownTicks` (10) |
| Launch Pad short of power (#357) | `LaunchPadBlock` | `block.dispenser.fail` | 0.4 / 1.4 | at most once a second per entity standing on it |
| Elevator Crystal trip (#358) | `ElevatorBlock` via `UiSounds.whoosh` | the teleport whoosh + `block.amethyst_block.chime` | whoosh as shared; chime 0.4 / 1.5 up, 1.1 down | at both ends, once per trip; the same player waits `cooldownTicks` (10) |
| Crystal Companion let out (#613) | `CompanionItem` | `block.amethyst_block.resonate` | 1 / 1 | once per place |
| Crystal Companion picked up (#613) | `CrystalCompanion` | `block.amethyst_block.chime` | 1 / 1.2 | once per pick-up |
| Crystal Companion shakes off water (#613) | `CrystalCompanion` | `entity.wolf.shake` | the wolf's volume / 1.1-1.3 | once per shake, after leaving water |
| Crystal Companion shatters (#613 part 3) | `CompanionLoop` | `block.amethyst_cluster.break` + `block.glass.break` | 1.2 / 0.8 and 1 / 0.9 | once per death |
| Crystal Companion fed an amethyst shard (#613 part 3) | `CrystalCompanion` | `block.amethyst_block.chime` | 1 / 1.6 | once per shard |
| Core turns into a seed in water with glowstone (#613 part 3) | `CompanionLoop` | `block.amethyst_block.resonate` + `block.brewing_stand.brew` | 1 / 1.2 and 0.8 / 1.4 | once per ritual |
| Companion Charger: seed put in, taken out, companion regrown (#613 part 3) | `CompanionChargerTile` | `block.amethyst_block.place`; `block.amethyst_block.hit`; `block.amethyst_block.resonate` + `block.beacon.power_select` | 1 / 1; 1 / 1; 1.2 / 0.9 and 0.8 / 1.5 | once per use; once per regrowth |
| Collector puts an item away, takes an XP orb, gives its XP to its owner (#613 part 4) | `CompanionWork` | `entity.item.pickup`; `entity.experience_orb.pickup` | 0.3 / 1.2; 0.2 / 1.4; 0.3 / 1 | once per item or orb; once when the owner comes near |
| Companion Whistle used (#613 part 6) | `CompanionWhistleItem` | `block.amethyst_block.resonate` | 1 / 1.8 | once per call (2 s cooldown) |
| Crystal Companion dyed, washed, arrives at a whistle call (#613 part 6) | `CrystalCompanion` | `item.dye.use`; `item.bucket.empty`; `block.amethyst_block.chime` | 1 / 1; 1 / 1; 1 / 1.5 | once per dye or call |
| Elevator Crystal refused (#358) | `ElevatorBlock` | `block.dispenser.fail` | 0.4 / 1.4 | at most once a second per player |
| Chaos Lance shot (#374) | `ChaosLanceItem` | `block.beacon.power_select` at the player + `block.amethyst_block.resonate` where the beam stops | 0.5 / 1.4-1.85 by tier; 0.5 / 1.6 | once per shot; the same player waits `cooldownTicks` (20) |
| Chaos Lance short of charge (#374) | `ChaosLanceItem` | `block.dispenser.fail` | 0.4 / 1.4 | at most once a second per player |
| Laser Drill out of energy (#375) | `LaserDrillItem` | `block.fire.extinguish` | 0.4 / 1.6, times the drill's Laser hum (#403) and Muffler (#419), then each player's client option "Laser Drill sounds" (#420) | at most once a second per player; silent at hum 0 or muted, or OFF on that computer |
| Laser Drill block breaks (#375, #403) | `LaserDrillItem.digSound` (`breakBlock` with config `oneBreakSoundPerDig` off), through `LaserDrillItem.drillSound` and `LaserDrillClient.playSound` (#420) | the block's own break sound: the aimed block's, else the one that broke most | the block's sound times the drill's Break sounds, pitch x0.8; a dig of more blocks a bit louder (x1.1 per extra block, at most x1.4) | once per dig (#403; before: once per block, up to 49+ at 7x7); config off: once per block as before. Everyone near hears the one sound, each at their client option "Laser Drill sounds" (#420: FULL, QUIET 30%, OFF). Silent at 0 or muted (particles stay, per block) |
| Laser Drill low energy (#375 part 2) | `LaserDrillItem.lowWarning` | `block.note_block.bass` | 0.6 / 0.6, times the drill's Laser hum (#403) and the client option "Laser Drill sounds" (#420); only the player hears it | once each time it drops below 10% |
| Laser Drill Ore Locate (#375 part 3b) | `LaserDrillPing.ping` | `block.note_block.chime` | 0.6 / 1.4, times the drill's Laser hum (#403) and the client option "Laser Drill sounds" (#420); only the player hears it | once per use (at most every 2 s) |
| Laser Drill hum (#375 part 5) | `DrillHum` (started by `DrillBeams`) | `item.laser_drill.hum` (sounds.json: vanilla `block.beacon.ambient`) | 0.4 times the drill's Laser hum (#403), its Muffler (#419) and each player's client option "Laser Drill sounds" (#420); pitch 0.7 (Drake) to 1.06 (Chaotic); everyone near hears it | a loop while the beam fires; stops when it stops, at hum 0 or muted |
| Dragon Bust / Dragon Head growl when its redstone signal comes on (#377) | `DragonStatueBlock.growl` (block event; also for a statue on a powered Trophy Pedestal) | `entity.ender_dragon.growl` | 0.3 / 1.4-1.6, each player's computer | once per signal coming on (not per bite); off with the client option "Statue growl" |
| Draconic Enchanter enchant or merge (#422) | `EnchanterTile.finish` | `block.enchantment_table.use` | 1 / 1 | once per enchant or merge the server accepts; a refused request plays nothing (the status line says why) |
| Disenchanter pull (#499) | `DisenchanterTile.pullNow` | `block.enchantment_table.use` | 1 / 0.8 | once per pull the server accepts (Pull or Auto); a refused pull plays nothing (the status line says why) |
| Crystal Quarry formed / unformed (#511) | `QuarryTile.checkFormed` | `block.beacon.activate` / `block.beacon.deactivate` | 0.8 / 1.2 and 0.8 / 1 | once when the 3x3 multiblock forms (with end rod sparks) or a part is broken (with smoke) |
| Crystal Quarry job done (#511) | `QuarryTile.finish` | `entity.player.levelup` | 0.6 / 1.4 | once when the job's last chunk is done |
| Crystal Quarry running hum, start and stop (#585) | `QuarryHum` (client only, at the controller, started by `QuarryFrameFx`) | `block.beacon.ambient` loop; `block.beacon.power_select` / `block.beacon.deactivate` | hum 0.3, pitch 1.1 mining / 0.8 restoring; start 0.5 / 1.4, stop 0.4 / 1.5; all times the quarry's Sound volume (none at 0), Blocks volume | the loop while it mines or restores and a player is within 24 blocks; start and stop once each time it starts or stops working (no stop sound when it finishes) |
| Crystal Quarry frame folds / unfolds (#511 part 3) | `QuarryFrameFx` (client only, at the frame) | `block.piston.contract` / `block.piston.extend` | 0.3 / 0.7 (a fifth with a Muffler, part 4), Blocks volume | once each when the frame folds and unfolds to walk to the next chunk (client setting Full only) |
| Shield Gauntlet stops a projectile (#500) | `ShieldService.stop` | `item.shield.block` + electric sparks where it stopped | 0.5 / 1.3 | once per projectile stopped |
| Shield Gauntlet reflects a projectile (#500 step 2) | `ShieldService.reflect` | `entity.breeze.deflect` + electric sparks | 0.7 / 1.2 | once per projectile sent back |
| Shield Gauntlet knockback pulse (#500 step 2) | `ShieldService.pulse` | `entity.wind_charge.wind_burst` + a small gust | 0.8 / 0.9 | once per pulse (key or on a hit; at most once per cooldown) |
| Shield Gauntlet breaks (#500 step 2) | `ShieldService.breakShield` | `item.shield.break` + a ring of sparks at the edge | 1 / 0.8 | once per break |
| Shield Gauntlet back up after a break (#500 step 2) | `ShieldService.restore` | `block.beacon.activate`; only the wearer hears it | 0.5 / 1.6 | once per break |
| Shield Gauntlet low power (#500 step 2) | `ShieldService.lowPower` | `block.note_block.bass`; only the wearer hears it | 0.6 / 0.6 | once each time it drops under the line |
| Shield Gauntlet dome planted (#500 step 3) | `ShieldService.plant` | `block.beacon.power_select` at the dome | 0.6 / 1.4 | once per key press |
| Shield Gauntlet dome picked up (#500 step 3) | `ShieldService.pickUp` | `block.beacon.deactivate`; only the wearer hears it | 0.5 / 1.4 | once per pick-up |
| Shared sounds | `UiSounds` | click, bell, teleport whoosh and Weave chime | see above | see above |

Guardian sounds stay local (#162): vanilla plays the Wither's spawn and the dragon's death to every player (a global
event), but Chaos Islands share the End with other players, so a global sound would reach people who have nothing
to do with the fight. At 4 they carry 64 blocks, which covers the island and the people at the ritual.

## Block sounds (break, place, step)

Vanilla sound types on the blocks; not changed here.

| Blocks | Sound type |
|---|---|
| Machines (generators, grinders, gadgets, sensors, pedestals, Rift Vaults, Celestial, Chaos crop) | `METAL` |
| Portal cells | `GLASS` |
| Respawn crystal | `AMETHYST` |
| Deco: bricks / trim, pedestal, lamp / lantern / cluster | `DEEPSLATE_BRICKS` / `METAL` / `LANTERN`, `AMETHYST_CLUSTER`; the deco gate uses the iron trapdoor open / close; the Crystal Door (#298) and Crystal Trapdoor (#349) are `DEEPSLATE_BRICKS` with the iron door / trapdoor open / close (`CrystalOpenings.BLOCK_SET`); the Decorative Crystal (#224) is `AMETHYST_CLUSTER` |

## Needs an in-game listen

1. Mob Grinder at the fastest tier with a full mob farm: the strike once every half second, at 0.7, should not drown
   other machines.
2. Monitor bell (was the Rift Meter alarm) at volume 1 (was 1.5): heard to 16 blocks now, not 24. Loud enough from where people stand?
3. Portal open / close (respawn anchor charge / deplete): fits the portal look? Not too loud next to a busy pedestal?
4. Alert bell and the Monitor's bell sound the same (one bell).
5. Clicks on the newly clicking parts (tablet and pedestal pages, radial wheels, Light shape, Rift Vault search
   clear): one click per action, no double click.
6. Guardian ritual sounds at 4 (64 blocks): fine for a once-a-fight event?
7. Pedestal and tablet trips (#162): the soft whoosh where you leave and where you land; one whoosh, not two, when a
   pet or leashed mob comes along; a quick hop straight back stays quiet for a second.
8. Crystal Weave (#80): the chime when a link or a thread is made (#189: threads replaced the wireless cards), the hit when a link comes out, at 0.5:
   soft next to a busy redstone build, still heard? Holding right-click with the binder gives one sound, not a
   stream.
9. Crystal Door (#298): the iron door open / close sound, once per use, and once (not twice, one per half) when a
   signal opens it. A double door (#362): one sound for both doors, by hand or by a signal.
10. Crystal Trapdoor (#349): the iron trapdoor open / close sound, once per use or signal change.
11. Laser Drill (#403): a 7x7 dig plays one break sound, a bit louder than one block, not a stream; a second player
    near hears one sound per dig too. Mute on the Volume slice silences breaks, hum, fizzle and pings; unmute brings
    both levels back.
