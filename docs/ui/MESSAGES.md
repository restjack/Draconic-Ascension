# Chat and action-bar messages (#133)

Every line DA puts in a player's chat or action bar, with who gets it and whether it is on by default. Part of #65
(one UI style). Command replies are in [COMMANDS.md](COMMANDS.md); alerts follow the alerts model in
[STYLE-GUIDE.md](STYLE-GUIDE.md#alerts-123). `FeedbackTest` fails when a file sends a line by itself (not through the
shared parts below) or sends lines and is missing from this list.

## Rules

- **Action bar** for short feedback on what you just did (a click, a right-click, an item used). No prefix; it fades.
- **Chat** only for things worth keeping: a code to write down, what came back when a block was placed again, what
  happened while you were away (death, failover), a world event near you. Chat lines start with the block's or the
  feature's name in brackets: **"[Rift Charger] Rift Charger settings restored"**. Alerts use the same prefix
  ("[Monitor] Main core: Below 10% (now 8.5%)").
- **One colour set** for messages and command replies (`ui.Feedback.Kind`; `CommandFeedback` uses it too):

  | Kind | Colour | Used for |
  |---|---|---|
  | Info | light purple | what something is ("Tank: 4k / 16k mB"), headings, the chat prefix |
  | Row | grey | detail lines, small switches that change nothing that matters |
  | Done | green | a change was made ("Injector upgraded to Draconic") |
  | Notice | gold | nothing changed, a warning, news for another player |
  | Fail | red | refused or failed; the text says what to do next |

  A refusal for someone else's block is `TeamAccess.blocked` (red), the same everywhere.
- **Nothing reaches other players by default** (owner rule 13). A line for another player is sent only when the
  player who owns the setting, or the server owner, switched it on. World events near you (the Chaos Guardian ritual)
  are the one exception, see the table.
- **Alerts** (a watched thing turned bad) use `ui.Alerts` / `ui.AlertSender`: chat, toast, sound and team ways, each
  with a Test; Team off by default. Sounds go through `ui.UiSounds` ([SOUNDS.md](SOUNDS.md)). No message here plays a
  sound of its own.
- Code: `ui.Feedback.bar` (action bar), `ui.Feedback.chat` (chat with the prefix), `ui.Feedback.everyone` (chat to the
  whole server: only a notice the player switched on), `ui.CommandFeedback.tell` (a command's news for another player).

## Lines that reach other players

| Line | Where | Who gets it | Default | Switch |
|---|---|---|---|---|
| "[Celestial Manipulator] Alex: Day" (time, weather, lock or speed changed) | `CelestialTile` | everyone on the server | **off** | the block's Chat notice; new blocks follow `noticeByDefault` (false) |
| Alerts, Team way | `AlertSender` (Monitor) | the owner's team, online | **off** | Alerts page, "Also to my team" |
| Ward Crystal low power | `WardCrystalTile` via `AlertSender` (#167) | the owner, online; the team only with the switch | owner on, **team off** (new crystals) | Rules page, "Low-power warning" and the team switch beside it |
| "[Rift charging] Your charger: Alex's charging switched to your charger (...)" | `ChargeService` via `AlertSender` (#167) | the charger's owner (chat) | **off** (changed in #133) | config `alertChargerOwner` |
| Party invite / joined | `RiftCommands` | the invited player / the leader | n/a | the command itself names them |
| "[Chaos Guardian] The summoning crystals wake..." and the end lines | `GuardianRespawn` | everyone within 128 blocks of the ritual | on | none: a world event, like a boss; they hear it and see it anyway |

## Every line

Way: **Bar** = action bar, **Chat** = chat. Colour = the Kind above. Everything here goes to the player who acted,
unless the "Who" column says otherwise.

| Where (code) | When | Way | Colour | Lang keys |
|---|---|---|---|---|
| `TeamAccess`, `MachineOwner`, `TeamProtection` | changing or breaking someone else's block | Bar | Fail | `msg.draconicascension.access.*` |
| `SolarCrystalTile` | capacitor right-clicked in; someone else's block | Bar | Info; Fail | `solar_crystal.capacitor`, `access.*` |
| `CompactGeneratorTile` | right-click with a bucket: tank level; someone else's block | Bar | Info; Fail | `compact_generator.tank`, `access.*` |
| `TileFusionConductor` | someone else's block | Bar | Fail | `access.*` |
| `InjectorKits` | kit used on an injector | Bar | Done; Fail | `injector_kit.done`, `.already`, `.too_low`, `.crafting` |
| `SoulSpawners`, `SoulSpawnerTile` | Soul Spawner Kit used on a spawner; a soul put in or taken out | Bar | Done; Fail | `soul_spawner_kit.done`, `.already`, `.too_low`; `soul_spawner.soul_in`, `.soul_out` (#16) |
| `TrophyPedestalBlock` | spin switched | Bar | Row | `trophy_pedestal.spin_on` / `spin_off` |
| `GlyphTileBlock` | Glyph Tile rune turned with a click (#356) | Bar | Info | `glyph.rune`, `rune.draconicascension.glyph.*` |
| `ElevatorBlock` | Elevator Crystal: no crystal in range, the target has no room, short of power (#358) | Bar | Fail (at most once a second per player) | `elevator.none`, `elevator.blocked` (with `elevator.above` / `.below`), `elevator.no_power` |
| `CrystalCompanion` | Crystal Companion: a stranger right-clicks it (#613) | Bar | Fail | `crystal_companion.not_yours` |
| `CompanionItem` | Crystal Companion item: refused to let it out (a stranger's, already out, an old copy (#613 part 3), the per-player limit) (#613) | Bar | Fail | `crystal_companion.not_yours`, `crystal_companion.already_out`, `crystal_companion.old_copy`, `crystal_companion.limit` |
| `CrystalCompanion` | Crystal Companion: an old copy can't be picked up (#613 part 3) | Bar | Fail | `crystal_companion.old_copy` |
| `CompanionLoop` | Crystal Companion item, core or seed fell into the void and came back to its owner, now or on their next login (#613 part 3) | Bar | Done | `crystal_companion.void_return` |
| `CompanionChargerTile` | Companion Charger: seed put in, or refused (holds one, empty seed, already out, old copy); right-click status line (#613 part 3) | Bar | Done; Fail; Info / Fail by state | `companion_charger.inserted`, `.full`, `.empty_seed`, `crystal_companion.already_out`, `.old_copy`, `companion_charger.status.*` |
| `CompanionWhistleItem` | Companion Whistle: how many companions came, stayed, are in another dimension or unloaded, or had no room; sneak-use lists them in chat (#613 part 6) | Bar; Chat | Done / Info | `companion_whistle.called`, `.stays`, `.other_dimension`, `.unloaded`, `.no_room`, `.none`, `companion_whistle.list.*` |
| `CrystalCompanion` | Crystal Companion dyed or washed (#613 part 6) | Bar | Done | `crystal_companion.dye.set`, `crystal_companion.dye.washed` |
| `CompanionScreen` | Crystal Companion screen: a message from someone who is no longer its owner (#671) | Bar | Fail | `crystal_companion.not_yours` |
| `ChaosLanceItem` | Chaos Lance short of charge (#374) | Bar | Fail (at most once a second per player) | `chaos_lance.no_power` |
| `LaserDrillItem` | Laser Drill out of energy (#375) | Bar | Fail (at most once a second per player) | `laser_drill.no_power` |
| `LaserDrillItem` | Laser Drill dig line: blocks left and the energy a block, only while a dig is running, fading after it ends; "Locked" added while sneak holds the dig to its outline (#375 part 2, #396, #402, #406) | Bar | Info (twice a second; waits 2 s after a refusal or warning) | `laser_drill.bar`, `laser_drill.bar.left`, `laser_drill.bar.locked`, `laser_drill.bar.left.locked` |
| `LaserDrillItem` | Laser Drill summary: size, range and where drops go, once when the drill comes into a hand or a setting changes, then fades (#402) | Bar | Info (once; not while firing; waits for a refusal or warning) | `laser_drill.bar.summary`, `laser_drill.bar.*` |
| `LaserDrillItem` | Laser Drill below 10% energy (#375 part 2) | Bar | Notice (once each time it drops below the line) | `laser_drill.low_power` |
| `ShieldService` | Shield Gauntlet keys: pulse refused (shield down, cooldown, charge), friends setting, reflect on / off or refused, no gauntlet worn (#500 step 2) | Bar | Done / Notice / Fail (once per key press) | `shield_gauntlet.pulse.*`, `shield_gauntlet.friends.set`, `shield_gauntlet.reflect.*`, `shield_gauntlet.none` |
| `ShieldService` | Shield Gauntlet broken, and back up (#500 step 2) | Bar | Fail, then Done (once per break) | `shield_gauntlet.broken`, `shield_gauntlet.restored` |
| `ShieldService` | Shield Gauntlet below its low-power line (#500 step 2) | Bar | Notice (once each time it drops below the line) | `shield_gauntlet.low_power` |
| `ShieldService` | Shield Gauntlet dome planted, picked up, picked up by itself (too far), nothing to plant (#500 step 3) | Bar | Done / Notice / Fail (once per key press or pick-up) | `shield_gauntlet.plant.*` |
| `ShieldService` | Shield Gauntlet fire cover used up for this contact (#500 step 3) | Bar | Notice (once per contact) | `shield_gauntlet.fire_used_up` |
| `LaserDrillItem` | Laser Drill sneak lock let go by the server: too far from the locked outline, or part of it not loaded (#406) | Bar | Notice (at most once a second; the mining bar waits 2 s) | `laser_drill.lock.far`, `laser_drill.lock.unloaded` |
| `LaserDrillItem` | Laser Drill aimed at a chest or machine without sneaking, or a linked container that took not all drops (#375 part 3) | Bar | Notice (at most once a second; the mining bar waits 2 s) | `laser_drill.usable`, `laser_drill.link.*` |
| `LaserDrillLink` | Laser Drill Rift Link: linked, unlinked, or not allowed (#375 part 3) | Bar | Done / Fail | `laser_drill.link.linked`, `laser_drill.link.unlinked`, `laser_drill.link.not_allowed` |
| `LaserDrillItem` | Laser Drill part 3b: the linked Rift Tank too far, in another dimension, not allowed, gone or full; no torches for the Light Placer; no blocks for Fill Holes (#375 part 3b) | Bar | Notice (at most once a second; the mining bar waits 2 s) | `laser_drill.tank.*`, `laser_drill.no_torches`, `laser_drill.no_fill` |
| `LaserDrillTank` | Laser Drill Tank Link: linked, unlinked, a tank with no key, or not allowed (#375 part 3b) | Bar | Done / Fail | `laser_drill.tank.linked`, `laser_drill.tank.unlinked`, `laser_drill.tank.no_key`, `laser_drill.tank.not_allowed` |
| `LaserDrillPing` | Laser Drill Ore Locate: how many ores within how far, none, or short of energy (#375 part 3b) | Bar | Done (found), Row (none), Fail (no energy) | `laser_drill.ping.found`, `laser_drill.ping.none`, `laser_drill.ping.no_power` |
| `LaserDrillUndo` | Laser Drill undo (#418): what came back, what had no item, what can't come back from an item, protected, changed, chests never put back, a dig cut short; refusals: undo off, nothing to undo, no drill, too far, another dimension | Chat ("[Laser Drill] ...") for the result; Bar for refusals | Done / Notice / Row; Fail or Notice | `laser_drill.undo.*`, `from.laser_drill` |
| `LaserRestoreArea` | Laser Restore area (#438): a corner marked, the box too big, another job running, nothing to cancel, a corner forgotten; the job's progress (now and then while held, or on use), why it stopped or waits, goes on after a restart; started, cancelled, done, its Undo full | Bar for corners, progress and stops; Chat ("[Laser Drill] ...") for started, cancelled, done and Undo full | Done / Info / Notice / Fail | `laser_drill.restore.area.*`, `laser_drill.undo.area*`, `from.laser_drill` |
| `LaserDrillRestore` | Laser Restore store Take out (#467): the store is empty; all taken out; part taken out (inventory full, the rest stays in the store); nothing fit | Bar (empty); Chat ("[Laser Drill] ...") for the rest | Notice; Done / Notice / Fail | `laser_drill.restore.take_out.*`, `from.laser_drill` |
| `LaunchPadBlock` | Launch Pad strength or angle set with a click; short of power (#357) | Bar | Done (strength, angle), Notice (strength while redstone sets it), Fail (no power, at most once a second) | `launch_pad.strength`, `launch_pad.strength_redstone`, `launch_pad.angle`, `launch_pad.no_power` |
| `PlanterHooks` | AgriTech planter growing Chaos Seeds right-clicked with fertilizer: refused (#385) | Bar | Notice | `chaos_planter.no_fertilizer` |
| `LightMode` | light's redstone mode changed with a click | Bar | Info, mode word gold | `RedstoneControl.LINE` |
| `PictureCapture` (client) | point picture taken / gave up | Bar | Done; Notice | `picture.taken`, `picture.gave_up` |
| `CatalystClient`, `CatalystRenderer` (client) | Network Monitor flows shown / hidden / too many lines | Bar | Row; Notice | `crystal_catalyst.overlay_*` |
| `MonitorPackets` (the Monitor's screen packets, #657) | look saved, core on / off, limits saved, pylon mode, core not loaded; Rift channel picked / refused (#107) | Bar | Done; Fail; pylon mode in Draconic's own colours | `core_monitor.*`, `core_monitor.rift.*` |
| `CompactCoreBinding` (#107) | Compact Core saved to a Crystal Binder | Chat (Draconic's binder line) | Done green | `core_monitor.compact_saved` |
| `MonitorAlerts` (the Monitor's alerts, #657) via `AlertSender` | a watched level turned bad; on a Rift channel (#96, #107) also flow low, member offline, no source, someone joined; Test buttons | Chat, toast, sound | Info prefix, what happened red | `ui.draconicascension.alerts.*` |
| `RiftCrystalTile` | placed again with its settings (rejoined / pick a channel); Reset; someone else's block | Chat; Bar | Done / Notice; Done; Fail | `rift.restored`, `rift.restored_no_channel`, `rift.reset` |
| `RiftContent` | someone else's Rift block | Bar | Fail | `access.*` |
| `RiftItems` | Dimensional upgrade used | Bar | Done; Notice (not needed, already); Fail (not yours) | `rift.upgrade_*`, `rift.no_edit` |
| `GuideBook` (via `GuideNet`) | a Guide button (every Info window, the Rift screens' Info page, #256 / #272) pressed without GuideME | Chat "[Guide]" | Notice | `guide_missing` |
| `RiftCommands` | party invite / joined, to the other player | Chat | Notice | `command.draconicascension.rift.party_invite`, `.party_added` |
| `DevShowcase` (#601) | the powered showcase bound (or none found) when da:powered_bind runs the bind from a scheduled function, whose own replies are silent | Chat "[Showcase]" | Info; Fail red | none (a capture tool's English line, as its command replies) |
| `ChargerTile` | Link Card paired / refused / full; placed again; someone else's charger | Bar; Chat (restored) | Done; Fail | `rift_charger.*`, `rift_card.not_yours` |
| `LinkCard` | card bound (code) / re-bound; card info; not yours | Chat "[Link Card]"; Bar | Done / Notice; Info; Fail | `rift_card.*` |
| `ChargeService` via `AlertSender` (#167) | your charging failed over / came back / stopped; the charger owner's copy | Alert: chat + toast to you; chat to the owner | what happened Done / Notice / Fail; Notice | `rift_page.switch.*` |
| `WardCrystalTile` | placed on a warded chunk; placed again (settings restored); food added / full; Reset | Chat; Chat; Bar; Bar | Notice; Done / Notice; Done / Notice; Done | `ward_crystal.placed_overlap*`, `.restored`, `.food_*`, `.reset` |
| `WardCrystalTile` via `AlertSender` (#167) | low power (once, when the ward turns low) | Alert: chat + toast; Team way with "Also to my team" | what happened gold | `ward_crystal.alert_at`, `.alert_low` |
| `Soulbound` | after respawn: pieces kept; pieces dropped for lack of power | Chat "[Soulbound]" | Done; Fail | `soulbound.kept`, `soulbound.no_power` |
| `GuardianRespawn` | crystal placed (count, refusals); ritual started, stopped, done | Bar; Chat "[Chaos Guardian]" to everyone within 128 blocks | Info / Fail; Info / Notice | `guardian_respawn.*` |
| `PedestalTile` | portal opened / refused; points added; battery in; placed again; tablet sync | Bar; Chat (restored) | Done; Fail | `dislocator_pedestal.*`, `dislocator_tablet.sync_no_edit` |
| `TabletPortals`, `TabletService` | tablet portal opened / refused; hotkey with no tablet; opening | Bar | Done / Info; Fail | `dislocator_tablet.*` |
| `TabletWheelView` (client) | quick wheel refusal | Bar | Fail | the server's reason |
| `VaultTile`, `RiftTerminalTile` | locked vault, broken channel, terminal without power | Bar | Fail | `vault.draconicascension.msg.locked.*`, `.broken`, `tablet.why.power` |
| `VaultKitItem` | vault kit used / wrong tier / not enough kits | Bar | Done; Fail | `vault...msg.kit_*` |
| `WeaveKitItem` | Weave kit used / wrong tier / too low / top tier (#320); another team's locked crystal: the team message | Bar | Done; Fail | `weave_kit.done`, `.already`, `.too_low`, `.top` |
| `WeaveDesignCardItem` | Design card written by a sneak-click, wiped in the air (#318); copying a Relay or another team's crystal refused. Saved designs (in `WeaveTile`): saved, replaced, renamed, deleted, list full, name taken, no name, row changed; card written / none / no written card / newer version | Bar | Done; Row; Notice; Fail | `weave.card.*`, `weave.list.*`, `weave.design.copied.card` |
| `WeaveLogicCardItem`, `WeaveLogicCards` | Logic card gate picked in the air (#670); card put in a Weave I/O; refused: switched off, no logic slots (Relay, Tap), slots full; another team's crystal: the team message | Bar | Row; Done; Fail | `weave.logic.*` |
| `VaultNetwork` | upgrade refused; upgrade done; items moved up (chat, "[<tier> Vault]"); re-keyed; lower tier still has items (chat "[Rift Vault]"); other notes | Bar; Chat | Fail; Done; Notice | `vault...msg.*` |
| `RiftRemote` | Vault Tablet paired / refused / codes | Bar | Done; Fail; Row | `vault.draconicascension.tablet.*` |
| `CelestialTile` | the Chat notice (see above) | Chat to everyone, only when on | Notice | `celestial.notice*` |
| `Weave`, `WeaveTile`, `WeaveCard`, `WeaveStrands` | Crystal Binder: crystal saved, linked, unlinked; saved crystal cleared; refused (other dimension, saved crystal gone, same crystal, links full, too far). Threads (#189): made, pasted, fixed, copied; already there; refused (a Relay, protected, full, too far, nothing to do, needs power); scroll on a threaded face shows its new state; scroll on the crystal shows the picked thread (#191: "Thread 2/4 · Furnace (top) · Items In · Red"). Old card: set its block; colour picked; clicked on an I/O makes a thread; refused (not set, other dimension, too far, full) | Bar | Done; Row; Notice; Fail. Threads: Done; Notice; Fail; Row (scroll). Card: Done; Row; Done; Notice/Fail | `weave.*` (#80: moved onto `ui.Feedback`) |
| `TankTile`, `BucketCard` | Rift Tank: bucket on an unlinked tank, no access, no Vault with these colours. Bucket Card: linked; not linked yet; tank has no colours; channel gone; too far; picked up, poured, next slot; nothing to pick up or pour | Bar | Fail. Card: Done; Fail; Fail; Fail; Fail; Done, Done, Row; Fail | `msg.draconicascension.rift_tank.*`, `msg.draconicascension.bucket_card.*` (#11) |
| `RepairStationTile` | someone else's station: its pipe sides not changed (#436) | Bar | Fail | `access.*` |
| `EnchanterTile` | someone else's Enchanter: its pipe sides not changed (#435) | Bar | Fail | `access.*` |
| `DisenchanterTile` | someone else's Disenchanter: its pipe sides not changed (#499); a Pull's reply (pulled, or why not) goes to the screen's status line, not a message | Bar | Fail | `access.*` |
| `QuarryTile` | the Crystal Quarry's job is done: chat to the owner if online (#511), with the chunks and blocks mined and where; button replies (started, stopped, refused and why) go to the screen's status line, not a message | Chat | Done | `msg.draconicascension.quarry.finished` |
| `QuarryTile` | #511 part 2: the next queued job started after one finished: chat to the owner if online, with where and how many still wait | Chat | Notice | `msg.draconicascension.quarry.next_chat` |
| `QuarryJobNotes` | #511 part 5: alert to the owner when the quarry stops (no power, storage full, blocked, stopped at a find); held 5 s, once per cause, at most every 5 minutes; muted from the Job page (the finished chat above is muted too) | Chat (the owner's alert channels) | Fail / Notice | `info.draconicascension.quarry.alert.*` |
| `QuarryMarker` | #511 part 2: marking a quarry's box with the Laser Drill: linked, first corner, box set (the quarry's reply), refused, cancelled, link lost | Action bar | Done / Notice / Fail | `msg.draconicascension.quarry.mark.*`, the quarry's `msg.draconicascension.quarry.marked` / refusal |
| `QuarryModuleItem` | #511 part 4b: sneak-using a Rift Output quarry module on a Rift Vault: linked to its channel, or refused (a channel the player may not use) | Action bar | Done / Fail | `msg.draconicascension.quarry.module.rift_link.*` |
| `QuarryRemoteItem` | #511 part 5: the Quarry Remote: linked to a quarry, refused (not the owner's team), not linked; use in the air: the working chunk as a map waypoint in chat | Action bar / Chat | Done / Fail / Notice | `msg.draconicascension.quarry.remote.*` |
| `ChronoBurst` | #513: the Chrono burst key: started, or refused (feature off, no module, running, cooldown, nothing aimed at, blocked, ward or claim, no machine, a faster crystal, another burst, too little charge); the burst ended (time up, switched off, gauntlet off, machine gone, out of charge) | Action bar | Done / Notice / Fail / Row (once per key press or end) | `msg.draconicascension.chrono_burst.*` |
| `ChronoBurstModuleItem` | #513: the Chrono Burst Module fitted into a worn Shield Gauntlet, or refused (none worn, every worn one has one) | Action bar | Done / Fail | `msg.draconicascension.chrono_burst.fitted`, `.no_gauntlet`, `.already` |

Not in this list: lines inside a screen (the status box at the bottom of DA screens), Jade lines ([JADE.md](JADE.md))
and tooltips. Those are not chat.
