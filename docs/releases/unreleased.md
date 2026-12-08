<!--
Notes for the next release, gathered as changes are merged. At release time copy into docs/releases/<version>.md
following TEMPLATE.md, and delete this file.
-->
## Changes

- **DA's own crystal shader (#174):** the Ward, Field, Solar and Rift crystals, the Crystal Network Monitor and the
  Fusion Conductor now draw with Draconic Ascension's own animated "aurora" shader (two wavy light ribbons in the tier
  colour, drifting up) instead of Draconic Evolution's energy-crystal shader, on the placed block and the item. Far
  away they still show the plain crystal texture. A new client option, **Animated crystals** (`animatedCrystals` in
  `[crystals]` of `draconicascension-client.toml`, on by default), shows the plain texture everywhere when turned off.
- **Change the config in game (#75):** ops can read and change Draconic Ascension's config on a running server:
  `/da config list <file> [<section>]`, `/da config get <file> <path>` and `/da config set <file> <path> <value>`
  (`<file>` is `common`, `server` or `startup`; tab completes the option names). The value is checked against the
  option's range, saved to the file and used at once; players get the new numbers. The reply names the old and new
  value, and says when an option waits for a restart.
- **Smooth screen text (#79):** a new client option, **Smooth screen text** (Mods, Draconic Ascension, Config, or
  `smoothText` in `[screens]` of `draconicascension-client.toml`; on by default, turn it off for the pixel font), draws the text of every Draconic
  Ascension screen with a smooth font (Roboto) instead of the pixel font. The Roboto font and its Apache 2.0 licence
  are in the jar.
- **Screens look more alike (#65):** energy amounts and rates, percents and On / Off words use the shared number format
  and state colours on more screens; the Portal Tablet's charge line and settings page no longer run past their edge.
- **Rift Vault review (#130):** the vault list on the settings page has the Locate eye (click the eye or the row,
  30 s). "Status line" and "Pop-up hints" are now one choice for every DA screen (`[screens] messages` in
  `draconicascension-client.toml`); a changed setting from before is moved over on the first start. A new
  **Controls** card lists the hidden clicks and keys (Ctrl+Shift-click, mouse wheel, Alt-click, Alt+V). Every DA
  hotkey is now in one **Draconic Ascension** group in Controls; your bindings stay.
- **Guide is GuideME only (#82):** Draconic Ascension's guide pages now ship for GuideME only; the Patchouli copies
  are gone. The "?" button on Rift screens opens the GuideME page, or says in chat that GuideME is not installed.
- **Jade says what the screens say (#105):** every Draconic Ascension Jade line uses the screen's words and short
  numbers: "Stored: 1.23M / 4M OP (31%)", "In · Out" for flow, "Redstone: With signal" (now also on Rift Crystals and
  Rift devices), the Rift screen's flow, surge and Void limit lines, and times like "5 min".
- **Sensor screen (#118):** the family is now called **Sensor** (the Drake, Wyvern, Draconic and Chaotic Sensor keep
  their names). What it watches is picked from a list of every watch; ones a higher tier opens are greyed with "opens
  at ...". The filter uses the shared filter editor (the + held item button first, typing as the fallback). Hours,
  range, scan time, On at and Full at step 1 / 10 / 100 / 1000 with Click / Shift / Ctrl / Ctrl+Shift, or click the
  number to type it. The screen says the comparator reads the value before Invert.
- **One channel screen (#93):** the Rift Charger, the Compact Core's storage channel, the Rift Vault's push card, the
  Rift Magnet's power source and the Portal Pedestal's power page (#156) now pick a channel from the same list as the Rift Crystal (click the channel button; right-click still steps back
  one). The Rift Crystal's members and roles list is wider.
- **Compact Generator (#117):** Draconic and Chaotic generators now burn items from 4 fuel slots too, and burn their
  tank first. A fuel bucket put in a fuel slot is poured into the tank. A new **Sides** button picks which sides push
  power (Out or Off); all six are Out to start, as before. The fusion upgrade keeps the Out sides with the mode,
  redstone setting, stored OP and tank.
- **Portal Pedestal and Portal Tablet (#124, #84):** the Advanced Dislocator Pedestal is now called the **Portal
  Pedestal** (Drake to Chaotic), and the tablet the **Portal Tablet** (it had two names, Draconic Tablet and Dislocator
  Tablet). Placed pedestals, tablets and their points are unchanged. An empty pedestal now says "Right-click me with a
  Dislocator to add its points" on its wheel and Portals page. Cables alone light the orb (it stayed grey before). The
  capacitor slot is labelled **Battery**, the Settings page is grouped into Settings and Permissions, and the info
  button has a quick start: power it, add points, open a portal.
- **Core Monitor (#123):** one tab row: Display, Control, Pylons, Alerts, Redstone, Stats, plus an Info page ("Watch
  and control an Energy Core", quick start, owner, computers). Locate is the eye next to Core power. Warn and alarm
  levels, the ETA target and the core's rate limits step 1 / 10 / 100 / 1000 with Click / Shift / Ctrl / Ctrl+Shift
  (limits in 1k OP/t), or click the number to type it ("2.5M", "Unlimited"); limits are sent at once, no Save button.
  Each alert way (chat, toast, sound, team) has its own Test button; switching one on no longer sends a test. The
  player who places a monitor owns it; the owner, their team and ops may change it, and a teammate who relinks it no
  longer becomes the owner. New monitors show OP (Mine / RF / FE / J are still there); placed ones keep their unit.
  All the text on the in-world screen ("Full in", "Last seen", "CHARGING", ...) can now be translated.
- **Drake Compact Energy Core (#116):** a new first tier, 4M OP and 64k OP/t, made on a crafting table from
  Draconic's Energy Core block, two Draconium Cores, Draconium Ingots and Redstone Blocks. As a channel's storage it
  counts as a Drake crystal (500 blocks, same dimension). The Wyvern Compact Energy Core is now a Fusion upgrade of the
  Drake one (energy and settings carry up), like every other tier ladder.
- **Drake Rift Magnet (#121):** a new first tier: reach 4 blocks, 10,000 XP tank, made on a crafting table from
  Draconic's Magnet, two Draconium Cores, Draconium Ingots and Hoppers. The Wyvern Rift Magnet is now a Fusion upgrade
  of the Drake one (settings, XP and energy carry up).
- **Rift Magnet channel power fixed (#121):** a magnet drawing from a Rift channel counted as one tier lower than it is
  (a Wyvern magnet reached like a Drake crystal). Each magnet now draws as its own tier, so it reaches farther and its
  fees follow its tier.
- **Small fixes (#159):** click messages on the Rift Crystal and Crystal Network Monitor screens show for 2 s like
  every other screen. The Core Monitor header is just "Core Monitor"; its panel size is on the Info page. The Crystal
  Network Monitor says "1 warning", not "1 warnings".
- **Small fixes (#160):** the Crystal Network Monitor and its Jade line also say "1 crystal" and "1 machine". Click
  messages on the Rift Vault and Ward screens show for 2 s like every other screen (they stayed 5 s). A full Rift
  Magnet buffer points to an Out side next to a chest.
- **Chat and action-bar messages (#133):** one look for every message. The action bar is for short feedback; chat
  is only for things worth keeping, and those lines now start with the block's or feature's name, like
  "[Rift Charger] Rift Charger settings restored" or "[Soulbound] Soulbound kept 3 piece(s) for you". Colours match the
  command replies: green when something changed (many of these were purple before), gold when nothing changed or for
  a warning, red when refused, purple for information. The Celestial Manipulator's chat notice now starts with the
  block's name instead of "[Celestial]".
- **Ward Crystal low-power warning (#133):** goes to the owner; a new team switch beside it on the Rules page also
  sends it to the team. New crystals start with the team switch off. Crystals placed before this update keep warning
  their team.
- **Creative tab and JEI order (#137):** the Draconic Ascension creative tab is grouped: power, machines, storage,
  travel, gear, then decorative blocks, and each family goes Drake, Wyvern, Draconic, Chaotic (decorative blocks go
  tier by tier). JEI's list follows the same order. Old names still find renamed blocks and items in JEI's search for
  a while, for example "Crystal Catalyst", "Advanced Dislocator Pedestal", "Rift Tablet" or "Inverted Rift Lamp". A
  few JEI information pages now say what the item does first, like the tooltips.
- **Monitor (#107, #96):** the Core Monitor and the Rift Meter are now one block, the **Monitor**. What you link it
  to sets what it watches: an Energy Core or a Compact Energy Core (Shift-click it with a Crystal Binder, then the
  Monitor), or a Rift channel (pick it on the Control page). Every kind has the same pages: Display, Control, Alerts
  and Redstone; Energy Cores add Pylons and Stats. The Alerts page holds the alarm level, the Rift conditions (flow
  below, member offline, no source) and a new **Someone joined** alert (off by default), plus a **Bell**. The
  Redstone page adds **On while the alarm rings**, the comparator (Store / Flow / Members online on a channel) and
  **Alarm works** (the Meter's redstone control). A Monitor watches a channel without joining it. JEI still finds it
  as "Rift Meter" and "Core Monitor".
- **Watch a Draconic Reactor (#15):** a Monitor can now watch a reactor. Shift-right-click the reactor core, a
  stabilizer or an injector with a Crystal Binder, then right-click a panel. The screen shows **REACTOR**, the state and
  temperature, the field strength as the big percent, saturation, fuel used, and what the reactor gives (made minus the
  field's input). Alarms: field below the alarm level (a 10% level moves to 20% on the first reactor link),
  temperature above 8,000 C, fuel used at a set percent (off), and Critical. The redstone choices read the reactor
  (Fill level = field), the comparator reads the temperature, Jade and the `getReactor()` peripheral call show it.
  **Shut down on alarm** (off by default) presses the reactor's own Shutdown once when the alarm starts. Guide page
  "Watching the Reactor" under Endgame.
- **What to Build Next (#10):** new guide pages in the Draconic Ascension section of the guide (GuideME): a start page
  and one page per tier, Drake to Chaotic, with what to build there in a good order and a link to each block's page.
  The same text is kept for the wiki in `docs/wiki/progression.md`.

## Removed / changed

### For players

| What | What happens in your world | What to use now |
|---|---|---|
| Wireless redstone on the Rift Crystal (Send / Give, "Signal N" in the Control row) (#90) | Crystals that were set to Send or Give load as Off; their channel, sides, rates and every other setting are kept. A crystal no longer gives out redstone. Items carrying saved crystal settings load the same way. | Nothing yet: redstone over distance comes back with the Crystal Weave redstone card. |
| Inverted Crystal Light (every tier and rainbow) and Inverted Rift Lamp (every tier) (#129) | Placed ones become the plain Crystal Light / Rift Lamp of the same tier with a redstone mode that keeps them working the same way (light: With signal, lamp: Without signal); shape, facing and colour are kept. Old items in chests still place them that way. They can no longer be crafted and are not in the creative tab or JEI. | The plain light, lamp or Crystal Lantern: each now has a redstone mode, Always on / With signal / Without signal. Sneak + use a lamp or lantern with an empty hand for the next mode; a Crystal Light's mode is a row in its shape screen. |
| Creative Rift Void Crystal (#128) | It is now the **Creative Rift Crystal in Void mode**. Placed ones keep their channel, intake limit, sides, redstone setting, total destroyed and peak, and keep destroying power. Old items in chests place a Creative Rift Crystal in Void mode, with any settings they carry. It is no longer in the creative tab or JEI. | The Creative Rift Crystal: its new **Creative** page has a **Source / Void** switch. Void keeps the intake limit (presets, Unlimited, or type a value in the shared number box), now / 10 s average / peak / total destroyed, the resets and the comparator. |
| Chaotic Sensor sending its signal on a Rift channel (#118) | Sensors that were set to send load as not sending and leave the channel's member list on their first tick; every other setting is kept. The Chaotic Sensor's recipe takes a Calibrated Sculk Sensor instead of a Drake Rift Crystal and no longer needs the `rift` switch. | Nothing yet: redstone over distance comes back with the Crystal Weave redstone card. |
| Sensor "Energy level" watch (linked core, reactor next to it, Rift channel store) (#118) | Sensors set to Energy level load on Rain, with Invert, hours, range, scan time, On at / Full at and the filter kept. A Crystal Binder no longer links a core to a sensor. | Energy to redstone is the Monitor's job: its redstone output (fill level, below the alarm, full, draining, while the alarm rings) for a core or a Rift channel (#107). |
| Field Crystal Oxygen and Food (#110) | They move to the **Ward Crystal**. An old Field Crystal hands its stored food to the same owner's Ward Crystal that wards its chunk, or drops it on the block as cooked beef and dried kelp worth the same points; nothing is lost. Its Oxygen / Food switches turn on in that ward. The Field Crystal keeps powering machines as before. | The Ward Crystal's new **Players** page: Oxygen and Food for every player in its warded chunks, paid from its buffer. Feed it food by right-click, hopper or pipe. |
| Channel log on the Rift Crystal's Channel page (#93) | Gone from every screen; old log lines in your world are dropped on load. Nothing else about your channels changes. | Server owners can write who joined, left or changed what to the server log (see below). |
| Compact Generator charge slot (#117), and the Draconic / Chaotic bucket in / out slots | Items in the charge slot move to the fuel slots if they are fuel and fit, else drop on the generator; nothing is lost. Buckets already in the old bucket slots stay where they are: a full one is poured into the tank, an empty one can be taken out by hand, hopper or pipe. | A Rift Charger or Draconic's Energy Transfuser to charge items; any fuel slot for buckets. |
| Rift Crystal item slots (charge an item from the channel, battery feeds the channel; Extras page) (#95) | Items still in an old crystal's slots drop on the crystal the first time it ticks after load (or when it is broken before that); nothing is lost. Hoppers and pipes no longer put items into Rift Crystals. | A Rift Charger: four Transfuser-style slots that charge or discharge, and it can run on a Rift channel. |
| Rift Meter (#107) | Placed Meters become **Monitors** set to their channel when their chunk loads, facing an open side. They keep the channel, alarm conditions (store low becomes the Monitor's Alarm below), flow below, bell, redstone control (now "Alarm works"), alarm output (now "On while the alarm rings"), comparator choice and owner. The old Meter leaves the channel's member list: a Monitor watches without joining. Meters in chests and inventories become Monitor items; ones carrying settings start on their channel when placed. The Rift Meter recipe is gone. | The **Monitor**: craft it with the Monitor recipe (it no longer needs Draconic's `coreMonitor` switch when `rift` is on) and pick a channel on its Control page. |
| Rift chat alerts (lost its source, output ran dry, member offline, someone joined) and their switches on the Rift Crystal and Rift Meter screens (#95) | No more chat lines. Your on / off choices are dropped on load. `/rift alerts` only says where the alerts went. | A Monitor watching the channel (#107): its alarm, bell, redstone and chat alerts cover a member offline, no source, a low store, low flow and someone joining (#96). |
| Rift Crystal Energy Core section on the Extras page (Reserve / Emergency limits) (#95) | A Draconic Energy Core or pylon next to a crystal is now filled and drawn freely, like any other block on an In or Out side. Old Reserve / Emergency values load without errors and are dropped; every other setting is kept. | Limit what moves with the crystal's rate limit, priority or redstone control. |
| Celestial Manipulator comparator reading 15 while a skip runs (#122) | The comparator now has one meaning: how full the buffer is (0 when empty, 15 when full). A running skip shows on the screen, in the status box and in Jade instead. Saved redstone modes keep their meaning; a broken saved mode loads as Off. | Watch the status box or Jade; there is no redstone signal for a running skip yet. |
| Wyvern Compact Energy Core recipe: Draconic's Energy Core block as the Fusion catalyst (#116) | Placed Wyvern, Draconic and Chaotic cores and their items keep their tier, energy and settings. | Make a Drake Compact Energy Core (crafting table, with the Energy Core block in the middle) and put it in as the Wyvern Fusion catalyst. |
| Wyvern Rift Magnet recipe: Draconic's Advanced Magnet as the Fusion catalyst (#121) | Placed Wyvern, Draconic and Chaotic magnets and their items keep their tier, settings, XP and energy. | Make a Drake Rift Magnet (crafting table, with Draconic's Magnet in the middle) and put it in as the Wyvern Fusion catalyst. |
| Rift Charger failover priority (charger screen and the K page) tried lower numbers first (#149) | It now tries **higher numbers first**, like the Rift Crystal. Saved numbers (0 to 9) are kept as they are, so if you set several chargers' priorities, the order they are tried in flips. Primaries still come before Backups, and pads / areas before card Backups. | Check your chargers on the K page and swap the numbers if you want the old order. |

### For server owners

- **Charger owner alert off by default (#133):** `alertChargerOwner` in the Rift charging section of
  `draconicascension-server.toml` now defaults to false, so a charger's owner is no longer told when someone else's
  charging fails over to their charger unless you switch it on. A config file that already has the line keeps its
  value. Nothing else changes.

- **Breaking follows the block's own lock (#161):** with `protectOwnedBlocks` on, a block can only be broken by someone
  its own lock lets change it. A Ward Crystal with Owner lock on, or Sharing on Personal, can no longer be broken by
  the owner's team (the owner and operators still can). A Rift channel manager can't break another player's Rift
  block. With the switch off (the default) nothing changes.
- **Scythe spares your whole team (#161):** the Scythe's sweep now skips players on your FTB Teams team or `/rift
  party`, not only scoreboard teams.
- **Config files merged (#134):** Draconic Ascension now has three config files in `config/`:
  `draconicascension-common.toml` (crafting switches, crystals, Rift, Portal Pedestal and Tablet, Solar, Chaos crop),
  `draconicascension-server.toml` (machines, gear, teams; sent to players) and `draconicascension-client.toml` (Rift
  Vault screen, point pictures). The Crystal Weave and start-up files stay as they are. Every feature keeps its own
  section with the same keys; Drake gear, Scythe, Soulbound and Guardian respawn are now under `[drakeGear]`,
  `[scythe]`, `[soulbound]` and `[guardianRespawn]`. On the first start the old files are read once, every value goes
  into the new file, and each old file is renamed to `*.toml.moved` (kept for you to check, never read again). A pack's
  old files in `defaultconfigs/` become a new default file there (the old ones stay); old files in a world's
  `serverconfig/` move into that world's own `draconicascension-server.toml`. Packs that ship config files: ship the
  three new files from now on.
- **Config review (#77):** every option's comment (the Config screen's tooltip) was checked: units added, old wording
  removed, clearer names in the Config screen, short tooltips for the long ones. These options now need a world or
  server restart, and the Config screen asks for one after a change (placed blocks read them only when they load):
  the Rift Charger `buffer`, the Rift Magnet `energyBuffer`, the Vault's `pushPull.store` and `terminalStore`, Rift
  `bufferTicks` and `chunkLoadingPerPlayer`, and the Ward Crystal tiers' `range`, `maxChunks` and `extraLoadedChunks`.
  `packInstaller` in the start-up file needs a game restart. No default changed.
- **Config follow-ups (#165):** the Portal Pedestal's `ticketRadius` applies at once again: an open portal keeps the
  radius it opened with and frees exactly those chunks when it closes. Lowering the Ward Crystal's
  `maxLoadedChunksServer` now unloads the chunks over the cap within a second (extra chunks before a crystal's own),
  and also on a restart. Players on a server now see the server's Rift, Ward Crystal, Rift Magnet, Compact Energy Core
  and Field Crystal numbers in tooltips, not their own config file's. A Rift Charger, Rift Magnet, Rift Vault or Vault
  Terminal holding more OP than a lowered `buffer`, `energyBuffer`, `store` or `terminalStore` drops the extra OP when it
  loads after the restart.
- **Config names (#165):** in `draconicascension-common.toml` the `[pedestal]` and `[tablet]` sections are now
  `[portalPedestal]` and `[portalTablet]`, and `crusherOreRecipes` moved from the top of the file into `[features]`.
  On the first start every value moves to its new place, also in a pack's `defaultconfigs/` file; nothing to do. Packs
  that ship the common file: ship it with the new names. A world whose old `serverconfig/` files were moved now saves
  in-game config changes made in that first session to the world's own file, not to `config/`.

- **Rift Crystal wireless redstone removed (#90):** old crystals and items with Send / Give load as Off; nothing else
  in their saved data changes. No config or command changes.

- **Sensor: Rift channel send and Energy level watch removed (#118):** old sensors and items load as described above;
  the removed keys (`pon`, `pfull`, `src`, `cdim`, `cpos`, `chan`) are no longer read or saved. Config:
  `energyMinScanTicks` in `[sensor]` in `draconicascension-server.toml` is no longer read (an old line in the file is ignored).
  Recipes: the Chaotic Sensor's fusion recipe needs only the `sensor` switch. The CC: Tweaked peripheral keeps its
  name `draconic_sensor`; `getWatch` no longer returns "energy".
- **Rift API (public API change, #118):** `RiftApi.channels().signal(UUID)` (`RiftChannels.signal`) and the `RiftEvent.Signal` event are removed
  (the channel signal is gone with the Sensor's send). Mods or scripts that call or listen to them need updating.

- **Field Crystal Oxygen and Food moved to the Ward Crystal (#110):** the five oxygen / food entries in
  `draconicascension-common.toml` move from the `fieldCrystal` section to a new `wardCrystal` section with the same
  names and defaults; old `fieldCrystal` lines are ignored. Old Field Crystals move their stored food once, on their
  first second after load.

- **Drake Compact Energy Core (#116):** a new `drake` section in `[compactEnergyCore]` of
  `draconicascension-common.toml` (`capacity` 4,000,000, `ratePerTick` 64,000), added to old files on start. The
  Wyvern core's Fusion recipe takes the Drake core as its catalyst (`gadgets` switch). The CC: Tweaked peripheral's
  `getTier` can now return "drake". No saved data changes: the tier is in the block id.

- **Drake Rift Magnet (#121):** a new `drake` section in `[riftMagnet]` of `draconicascension-common.toml` (`range` 4,
  `xpTank` 10,000, `energyBuffer` 250,000), added to old files on start. Its upkeep is half of `upkeepPerTick`. The
  Wyvern magnet's Fusion recipe takes the Drake magnet as its catalyst (`gadgets` switch). No saved data changes: the
  tier is in the block id. Magnets on a Rift channel now draw as their own tier (they drew one tier low before), so
  their reach and fees change while `drawsCountAsChaotic` is off (the default).

- **Rift Charger failover now tries higher numbers first (#149):** same direction as the Rift Crystal's priority. Saved
  priorities (0 to 9) are not changed, so players with several chargers may find them tried in the opposite order.
  No config, command or saved-data changes.

- **Compact Generator charge slot removed (#117):** saved data keeps its 5-slot inventory; the old charge slot (4) is
  hidden and takes nothing, and what is in it moves or drops on the generator's first tick after load. Out sides save
  as `faces` (one bit per side) in the generator's data and on its item, only when not all on; old generators have
  none and load with every side on. Hoppers and pipes can now put fuel into a Draconic / Chaotic generator's 4 fuel
  slots (before, only slot 0 took a fuel bucket). No config or command changes.

- **Inverted lights removed (#129):** the 9 old ids (`*_inverted_crystal_light`, `*_inverted_rift_lamp`) stay
  registered, hidden, so old worlds and items load; placed ones are swapped for the plain block with `mode=...` when
  their chunk loads. Their recipes (both ways) are gone, so datapacks or scripts that used those recipe ids need
  updating. No config or command changes.

- **Creative Rift Void Crystal merged (#128):** the block id `creative_rift_void_crystal` is now an alias of
  `creative_rift_crystal` (same block entity type, `rift_crystal`), so placed ones load with all their data; the tile
  sees the old void's saved totals and switches to Void mode. The item id stays registered, hidden, and places a
  Creative Rift Crystal in Void mode. Crystal settings (items, clipboards) gain a `void` flag on Creative crystals.
  Commands or datapacks that place or give `creative_rift_void_crystal` as a block need `creative_rift_crystal` now.
  No config or command changes.

- **Channel log removed, server-log lines instead (#93):** Rift data saved before this release drops each channel's
  `log` list on load (data version 2). Config: `logSize` in `[rift]` in `draconicascension-common.toml` is no longer read (an old line
  is ignored). New `[auditLog]` section in `draconicascension-common.toml`: `riftChannels` (off by default) writes
  joins, removals and channel changes to the server log; `celestial` (on by default) keeps the Celestial
  Manipulator's lines, which were always on before.

- **Rift Crystal clean-up (#95):** item slots, chat alerts and the Energy Core section are removed.
  - Saved data: a crystal's old `rc_slots` items drop on its first tick after load and are not saved again; its
    settings (block, item, clipboard) no longer read or save `res` / `emg`. Rift data saved before this release drops
    the players' alert `mutes` on load (data version 3).
  - Config: `dischargeSlotDirect` in `[rift]` in `draconicascension-common.toml` is no longer read (an old line is ignored).
  - Command: `/rift alerts` (and `on` / `off`) stays but only answers with one line pointing to the Monitor (#107).
  - The Rift Crystal no longer offers an item capability (hoppers, pipes). The `rift_crystal_slots` menu is gone.
    `RiftEvent` events (source lost, ran dry, crystal on / off, membership) still fire as before.


- **Rift Meter merged into the Monitor (#107):** the block id `rift_meter` (and its old ids `rift_relay`,
  `rift_alarm`) stays registered, hidden, with its `rift_device` block entity; a placed one is swapped for a
  `core_monitor` when its chunk loads, and its saved data (channel, alarms, redstone, comparator, owner) moves to the
  Monitor's new keys (`watch`, `rift_ch`, `flow_below`, `alarm_rs`, `cmp`, ...). The `rift_meter` item id is an alias
  of `core_monitor`; its `draconicascension:rift_settings` component is kept and read by the Monitor. Recipe
  `draconicascension:rift/rift_meter` is removed; datapacks or scripts that used it, or give `rift_meter`, need
  `core_monitor`. The `core_monitor` recipe now loads when `machines` is on and either Draconic's `coreMonitor` or
  `rift` is on; with `coreMonitor` off, Monitors still watch Compact Cores and Rift channels. `alarmDefaultPercent` in
  `[rift]` is now only the alarm level for an old Meter that never saved one. CC: Tweaked: the `draconic_monitor` peripheral adds `getWatch()` and `getChannel()`.

- **GuideME is now recommended:** without GuideME a pack has no in-game Draconic Ascension guide. Nothing else
  changes: no blocks, items, saved data or config keys.
