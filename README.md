# Draconic Ascension

[![Build](https://github.com/restjack/Draconic-Ascension/actions/workflows/build.yml/badge.svg)](https://github.com/restjack/Draconic-Ascension/actions/workflows/build.yml)

**An unofficial add-on for [Draconic Evolution](https://github.com/Draconic-Inc/Draconic-Evolution)** (Minecraft
26.1.2, NeoForge), made for an FTB Evolution 2 server. It adds blocks, items and gear to every part of Draconic
Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Not affiliated with or endorsed by the
Draconic Evolution authors: please don't report problems with this add-on to them.

<table>
  <tr>
    <td><img src=".github/readme/rift_crystals_flow.webp" alt="Rift Crystals moving power into their portal rings"></td>
    <td><img src=".github/readme/rift_charger_player.webp" alt="Rift Charger charging a player"></td>
  </tr>
  <tr>
    <td align="center"><b>Rift Crystals</b>: wireless power over channels</td>
    <td align="center"><b>Rift Charger</b>: charges you on the pad, in an area, or anywhere</td>
  </tr>
  <tr>
    <td><img src=".github/readme/compact_core_charged.webp" alt="Compact Energy Core charging"></td>
    <td><img src=".github/readme/ward_map.webp" alt="Ward Crystal map"></td>
  </tr>
  <tr>
    <td align="center"><b>Compact Energy Core</b>: a mini Draconic core in one block</td>
    <td align="center"><b>Ward Crystal</b>: protect the chunks you paint</td>
  </tr>
</table>

Every block in 3D, with its screens: **[the wiki](https://restjack.github.io/Draconic-Ascension/)**. What DA adds to
each part of Draconic's guide: [docs/wiki/what-da-adds.md](docs/wiki/what-da-adds.md). In game, DA's pages are in
Draconic's own guide (needs GuideME).

## Requirements

On the server **and** on every player's game:

| Mod | Version |
|---|---|
| Minecraft / NeoForge | 26.1.2 / 26.1.2.126 or newer |
| Draconic Evolution (our 26.1.2 fork) | `3.1.4-unofficial-1.45` or newer |
| Brandon's Core | `3.2.1+26.1.2-port.7` or newer |
| CodeChicken Lib | `4.7.0+26.1.2-port.3` or newer |

An older Draconic Evolution, Brandon's Core or CodeChicken Lib is refused at start with a message that names the
version needed. See [Getting Draconic Evolution](#getting-draconic-evolution) for where these come from.

Recommended: **GuideME** (without it there is no in-game DA guide). Optional, each turns on more: JEI, Jade,
CC: Tweaked, Curios, FTB Teams, FTB Chunks, FTB Quests, Mystical Agriculture, AgriTech Evolved.

## Install

1. Download the jar from [Releases](https://github.com/restjack/Draconic-Ascension/releases). Each release is tagged
   `vX.Y.Z`, the same as the mod version.
2. Put it in `mods/` next to Draconic Evolution, Brandon's Core and CodeChicken Lib, on the server and every player.

**Versions.** Releases have a plain number (`1.10.0`). Every other build, including one you build yourself, is a dev
build named after the next release and the commit it was built from: `1.11.0-dev+4c521a7` (`.dirty` at the end when
the code had changes not yet committed). The Mods list, the jar name and `/da report` all show it.

**Feature switches.** Each feature's recipes have a switch in `[features]` of `config/draconicascension-common.toml`.
All of them are on by default. A server can switch one off: its recipes then don't load and JEI doesn't show them.
An op uses `/da feature <key> off` (or `on`), then `/reload`. The list, and when a switch may go on:
[docs/FEATURES.md](docs/FEATURES.md).

**Pack installer.** Two things are only for packs and are off unless switched on in
`config/draconicascension-startup.toml` (read at game start):

- `packInstaller = true`: the Draconic Ascension pack's own setup. It copies the pack's quest chapters into
  `config/ftbquests/`, sets Draconic's `chaosIslandSeparation` to 2000 and renames the pack's old KubeJS scripts.
  Leave it off when you use the mod on its own.
- `questChapter = true`: with FTB Quests, copies the "Draconic Ascension Path" quest chapter (it follows the
  advancements from Draconium to the Chaotic tier) into `config/ftbquests/quests/` once. A pack can edit or delete it:
  it is never overwritten and does not come back once deleted. Not used together with `packInstaller`.

### Getting Draconic Evolution

There is no official 26.1.2 build of Draconic Evolution, and its licence does not allow anyone to upload its jars (or
Brandon's Core's) publicly, so build them from the public forks. The exact commits DA is built and tested with are
pinned in [ci/forks.properties](ci/forks.properties):

- [restjack/Draconic-Evolution](https://github.com/restjack/Draconic-Evolution) (branch `release/1.8.0`,
  `3.1.4-unofficial-1.45`)
- [restjack/BrandonsCore](https://github.com/restjack/BrandonsCore) (`port.7`)
- [restjack/CodeChickenLib](https://github.com/restjack/CodeChickenLib/tree/port/26.1.2-restjack) (`port.3`)

With Git, Python 3.8+ and a JDK 25, from a clone of this repo: `bash ci/build-forks.sh <work folder> libs` builds all
three from those commits and puts the jars in `libs/`. Or build them from the Draconic Evolution fork alone:
`git clone -b release/1.8.0 https://github.com/restjack/Draconic-Evolution.git`, then in that folder
`python gradle/build-port.py assemble`. The fork's
[README](https://github.com/restjack/Draconic-Evolution/tree/release/1.8.0#building-incl-windows-traps) lists the
Windows traps.

CodeChicken Lib (LGPL) can also be downloaded ready-made from
[its `port.3` release](https://github.com/restjack/CodeChickenLib/releases/tag/v4.7.0%2B26.1.2-port.3). Players need
`port.3` too, not only the server: with `port.2` no Draconic sounds play. Sharing the built jars privately with your
own modpack or server players is covered by brandon3055's modpack permission; don't upload them anywhere public.

### Building DA

`bash ./gradlew build` (Java 25). It compiles against other mods' jars that are not in this repo: put the three jars
above in `libs/`, plus the ones listed in [ci/mods.txt](ci/mods.txt) (`bash ci/fetch-mods.sh libs` fetches them). Every push
is built and tested the same way on GitHub Actions (the badge above). Dev tools for the wiki's 3D viewer and screen
shots: [docs/EXPORTS.md](docs/EXPORTS.md). Recipes for pack makers (datapacks, KubeJS):
[docs/RECIPES-SCRIPTING.md](docs/RECIPES-SCRIPTING.md).

## Features

One line each; the link has the details.

**Power**

- **Rift Crystals** (Drake to Chaotic, Creative): wireless power over channels, across dimensions at Chaotic, with
  Owner / Manager / Member roles. [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#rift-crystal)
- **Rift Charger** and Link Card: charges players' armour, tools and Curios on the pad, in an area or anywhere.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#rift-charger)
- **Compact Energy Core** (Drake to Chaotic): a one-block energy store; can be a Rift channel's store.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#compact-core)
- **Monitor**: a wall screen (1x1 to 4x4) for an energy core, a Rift channel or a reactor, with alarms and redstone.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#core-monitor)
- **Field Crystal**: powers every machine in a box from a Draconic crystal network.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#field-crystal)
- **Crystal Network Monitor**: where a crystal network's power goes.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#crystal-catalyst)
- **Solar Crystal** (Drake to Chaotic): power from sunlight.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#solar-crystal)
- **Compact Generator** (Drake to Chaotic): a fuel generator well above Draconic's own.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#compact-generator)
- **Chaotic Rift Nexus**: links its owner's Rift power, Vaults and Tanks across dimensions.
  [Wiki source](docs/wiki/rift-nexus.md)
- **Crystal Weave**: Weave Relays, I/Os, Taps and Threads move redstone colours, items, fluids and energy
  over one network. [Wiki source](docs/wiki/crystal-weave.md)

**Storage**

- **Vaults** (Drake to Chaotic), Vault Tablet and Vault Terminal: chests whose items live on a channel; open them from
  afar. [Wiki source](docs/wiki/vault.md)
- **Rift Tanks** (Drake to Chaotic), Fluid Filter Card, Bucket Card: tanks with the same colours share their fluids.
  [Wiki source](docs/wiki/rift-tanks.md)

**Fusion crafting**

- **Fusion Conductor**: sits on a Fusion Crafting Core and runs it from pipes.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#fusion-conductor)
- **Injector Upgrade Kits**: raise a placed injector one tier. [Wiki source](docs/wiki/injector-kits.md)

**Tools, armour and modules**

- **Crystal Laser Drill** (Drake to Chaotic, Creative): a hand-held mining laser with a module grid. Hold V for
  the settings strip above the hotbar; Undo puts your last digs back; the Restore module (Wyvern and up) fills
  holes back to the ground the world first had, also on superflat worlds, with a preview of what it will put down and
  Area restore of a whole box on Chaotic. [Wiki source](docs/wiki/laser-drill.md)
- **Chaos Lance** (Drake to Chaotic, Creative): a beam weapon that runs on stored energy.
  [Wiki source](docs/wiki/chaos-lance.md)
- **Shield Gauntlet** (Wyvern to Chaotic): worn in the Curios hands slot or the off hand; an area shield
  that keeps mobs out, stops or reflects projectiles, can be planted as a dome, and covers falls and lava.
  [Wiki source](docs/wiki/shield-gauntlet.md)
- **Drake gear**: pickaxe, sword, bow and chestpiece between Netherite and Wyvern.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#drake-gear)
- **Scythe** (Drake to Chaotic) and Looting modules: a full hit also hits every mob in an arc.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#draconic-scythe), [Looting](docs/wiki/looting.md)
- **Soulbound module**: the piece stays with you when you die. [Wiki source](docs/wiki/soulbound.md)
- **Portal Pedestal** and **Portal Tablet** (Drake to Chaotic): walk-through portals to saved points.
  [Pedestal](https://restjack.github.io/Draconic-Ascension/block.html#dislocator-pedestal),
  [Tablet](https://restjack.github.io/Draconic-Ascension/block.html#draconic-tablet)
- **Rift Magnet** (Drake to Chaotic): pulls items and XP into a buffer.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#rift-magnet)

**Machines**

- **Enchanter** (Wyvern to Chaotic): pick an enchantment and its level, up to two past the vanilla max; merge
  books past the anvil's limit; automation with a job list. [Wiki source](docs/wiki/draconic-enchanter.md)
- **Repair Station** (Wyvern to Chaotic): repairs an item with energy, no XP.
  [Wiki source](docs/wiki/repair-station.md)
- **Disenchanter** (Wyvern to Chaotic): takes enchantments off an item onto books, one, all or a level at a
  time; splits enchanted books; can feed an Enchanter. [Wiki source](docs/wiki/disenchanter.md)
- **Crystal Quarry** (Drake to Chaotic, Creative): a 3x3 multiblock that mines a lane of chunks, a box or a tunnel
  into storage next to it, with a job queue, modules, and the land put back as it digs.
  [Wiki source](docs/wiki/crystal-quarry.md)
- **Soul Spawner** tiers: kits that turn Draconic's Stabilized Spawner into a tiered Soul Spawner.
  [Wiki source](docs/wiki/soul-spawner.md)
- **Mob Grinder** and **Celestial Manipulator** tiers (Wyvern to Chaotic): bigger, faster versions of Draconic's own.
  [Grinder](https://restjack.github.io/Draconic-Ascension/block.html#mob-grinder),
  [Manipulator](https://restjack.github.io/Draconic-Ascension/block.html#celestial-manipulator)
- **Ward Crystal** (Drake to Chaotic): protects the chunks you paint on its map; keeps players' air and food full there.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#ward-crystal)
- **Sensor** (Drake to Chaotic): redstone from weather, time, mobs, players or items. [Wiki source](docs/wiki/sensor.md)
- **Elevator Crystals**: jump to go up to the next one, sneak to go down.
  [Wiki source](docs/wiki/elevator-crystal.md)
- **Launch Pads**: fling a player who steps on one. [Wiki source](docs/wiki/launch-pad.md)
- **Control tab**: machines share one side tab for redstone control (Always on, With signal, Without signal, Always
  off); it turns red while the machine waits for redstone. [Wiki source](docs/wiki/control-tab.md)

**Endgame**

- **Chaos Guardian respawn**: four Chaos Summoning Crystals regrow a beaten island's Chaos Crystal.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#guardian-respawn)
- **Chaos crop** (needs Mystical Agriculture): grow Chaos Shards.
  [Wiki](https://restjack.github.io/Draconic-Ascension/block.html#chaos-crop)

**Building and more**

- **Decorative blocks** (Drake to Chaotic): a stone building set, crystal glass, doors, lights, Rift lamps, statues,
  pipes and more. [Wiki source](docs/wiki/decorative.md), [HD resource pack](docs/wiki/hd-resource-pack.md)
- **What to build next**: guide pages and an advancement tab that walk you up the tiers.
  [Wiki source](docs/wiki/progression.md)
- **ComputerCraft** (CC: Tweaked): most DA machines are peripherals. [Methods](docs/wiki/computercraft.md)
- Draconium ore added to old chunks, Draconium ore in other mods' crushers, vanilla enchantments on Draconic gear,
  and sneak + right-click with any wrench to pick up a DA block with its settings.

## Commands

Ops only, except `/da report`, which every player may run. The full list, with the Rift commands: [docs/ui/COMMANDS.md](docs/ui/COMMANDS.md).

- `/da report`: a short bug report (versions, feature switches, changed config, the last DA warnings, no personal
  data), copied to your clipboard to paste into an issue. A player who is not an op gets the versions and feature
  switches only.
- `/da feature [<key> [on|off]]`: list or switch the feature switches (then `/reload`).
- `/da config list|get|set <file> <path> [<value>]`: read and change any config option in game, also on a dedicated
  server ([docs/wiki/server-config.md](docs/wiki/server-config.md)).
- `/da export`, `/da export all [<pos>]`, `/da export confirm`: see below.

### Removing DA safely

Items in Rift Vaults are lost if DA is removed from a world. Before removing it, run `/da export` (your own Vault
channels) or `/da export all` (every channel); each says what it would move, and `/da export confirm` within 30
seconds moves the items into shulker boxes in barrels next to you (or at `<pos>`). Team and Public channels are listed
in a player's own export but not moved. Rift Tank fluids, liquid XP and power can't go into a vanilla container: they
are listed and left alone. Machine inventories stay in the world to empty by hand.

## Reporting a bug

Use the [issue forms](https://github.com/restjack/Draconic-Ascension/issues/new/choose): the bug form asks for the
versions, the steps and the log. Please:

- Give the **full DA version** from the Mods list or the jar name, including any `-dev+...` part, and the Draconic
  Evolution, Brandon's Core and CodeChicken Lib versions. Try the latest release first: the bug may be fixed already.
- Paste the output of **`/da report`** (any player may run it; it is copied to the clipboard, and an op's full report is also written to the log).

Ideas go in the feature request form.

## Changelog

What changed in each version, with an **Unreleased** part for what is on `main`: [CHANGELOG.md](CHANGELOG.md). The
GitHub releases have the same notes.

## Credits

- **Draconic Evolution** and **Brandon's Core**: brandon3055 and the Draconic-Inc team. This add-on builds on their mod
  and uses its textures, models and code at runtime; it is published under Draconic Evolution's licence terms
  (CoFH "Don't Be a Jerk").
- The Minecraft 26.1.2 port of Draconic Evolution by **TasteFu1**, built on **MehanikTMYT**'s migration.
- **CodeChicken Lib** and **Quack**: covers1624.
- Made by restjack for a friends' server.

## Licence

CoFH "Don't Be a Jerk" licence, the same one Draconic Evolution uses: see [LICENSE.md](LICENSE.md). Parts derived from
Draconic Evolution stay brandon3055's under that licence.
