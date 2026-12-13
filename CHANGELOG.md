# Changelog

All notable changes to Draconic Ascension, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/): each version has Added, Changed, Fixed and Removed parts.

Every job that lands on `main` adds one plain-language line under **Unreleased** (what a player notices, with the issue
number). At release time the Unreleased section becomes the version's section, and the GitHub release notes are copied
from it. Also bump `update.json` (the Mods list update check) to the new version. Older versions (1.8.x and before)
are in the README's changelog and the GitHub releases.

## [Unreleased]

Needs Draconic Evolution `3.1.4-unofficial-1.45` (crystal effect batching, #430), Brandon's Core `port.7` and
CodeChicken Lib `port.3`.

### Added

- Laser Drill (#375) with modules: Shears (#416), Liquid Void (#417), Muffler (#419), Undo of the last digs (#418),
  a module wheel and guide (#404, #405), sneak lock (#406), Creative Laser Drill with every module built in (#401).
- Chaos Lance in four tiers (#374) and a Creative Chaos Lance (#428).
- Repair Station in three tiers (#421), with sides, redstone control, an output slot and refused items passed on (#436).
- Enchanter in three tiers (#422) that goes past vanilla levels, with a searchable drop-down picker and enchantment
  descriptions (#433), level-squared pricing paid over time, learned books and a library view (#434).
- Laser Drill Restore module, part 1 (off by default): refills holes only where the world seed had solid ground, ores
  come back as their stone; structures, claims and wards are left alone, and restores can be undone (#437).
- Soul Spawner tiers, screen and upgrades (#16, #227, #313, #314).
- Crystal Weave: threads, energy strands, fluid threads, I/O design cards and upgrade kits (#81, #185-#192, #217,
  #228, #285, #318-#326).
- Network map in the guide (#10, #246, #279).
- Decorative blocks: connecting and inner-corner pieces, HD resource packs, crystal doors and trapdoors, double doors,
  stone walls and pillars, glyph tiles, rune circles, launch pads, elevator crystals, framed and clear crystal glass,
  decorative pipes, dragon statues (#71, #78, #221, #224, #298, #349, #354-#358, #362-#365, #371-#373, #378).
- Creative tabs per tier and a JEI "da" alias (#379, #380); Creative tier items (#181, #193, #215).
- The Mods list shows links to the issue tracker and the wiki, credits, and an "update available" notice from
  `update.json` (#442).
- `/da report` (ops) makes a short bug report to paste into a GitHub issue: versions, feature switches, changed
  config and the last DA warnings, with no personal data; it is copied to your clipboard (#453).
- `/da export` (ops) moves your Rift Vault items into vanilla shulker boxes in barrels next to you, so nothing is
  lost if DA is removed from a world; `/da export all` does every player's, and both ask you to confirm first (#451).
- The Draconic Ascension advancement tab grows from 10 to 39 advancements that walk you up the tiers: Rift, Vault,
  portal, Weave, every machine family, Drake and Chaotic gear; a feature that is switched off shows none (#444).
- ComputerCraft: computers can read Repair Stations, Enchanters, Compact Generators, Mob Grinders, Solar Crystals,
  Rift Vaults, Rift Tanks, Rift Chargers and Ward Crystals, and set the redstone mode of an owned Repair Station,
  Compact Generator, Mob Grinder or Solar Crystal (#460).
- With FTB Quests installed, a "Draconic Ascension Path" quest chapter that follows the advancements from Draconium
  to the Chaotic tier, with small XP rewards; turn on `questChapter` in the startup config to add it once, and a pack can edit or delete
  it (#445).
- Enchanter automation: a job list and an Auto switch (off by default) that put every listed enchantment the Enchanter
  has learned on each item that comes in, paid in energy only (no XP), with an output slot, pipe sides (all off until
  you set them), redstone control, and items no job fits passed on (#435).
- Laser Drill Restore module, part 2: missing ground glows faintly while you hold the drill, and a Restore options
  page on the wheel adds Topsoil only (fill just the top layers), Plants (grass, flowers and, as an option, saplings
  back on restored grass), and Flowing water; holes beside lava or obsidian are left open (#437).
- Laser Restore, part 3: a Mine ores option on the Restore page (off by default) mines the ores in the grid and puts
  dirt or stone back at once; dirt and stone the drill digs go to its own Restore store first, which filling uses before
  your inventory; options now follow the drill's tier (Wyvern: dirt and stone, a small grid; Draconic: Original and
  Plants; Chaotic: Flowing water), and Original costs more energy (#437).
- Laser Restore area restore (Chaotic and Creative drills): turn on Area on the Restore page, use the drill on two
  corners, and the whole box between them is filled back in the background, a few columns a tick, in loaded chunks
  only; it stops when blocks or energy run out and goes on when refilled, shows its progress on the drill, sneak + use
  cancels it, and one Undo takes the whole job back (#438).
- Laser Restore store: Shift + click the middle of the Restore page to take the dirt and stone out of the drill's
  store into your inventory; what doesn't fit stays in the store, and the page shows how full the store is (#467).
- Laser Drill Restore area: the box shows in the world while you hold the drill, from the first corner to the block
  you aim at (red when it is too big), and the running job's box (#469).
- Bug report and feature request forms on GitHub: the bug form asks for the versions, steps, `/da report` and the log,
  and the Mods list issue link opens the forms (#454).
- Laser Restore takes the blocks it needs from the drill's linked Rift Vault (Rift Link module, Chest on) after its
  store and your inventory, for hand use and area jobs, under the Vault's access rules; Undo puts them back in the
  Vault (#476).
- Laser Restore: a Keep fill tile on the drill's Restore tab (off by default) puts the dirt, stone and biome surface
  blocks (sand, gravel, terracotta...) you dig into the drill's store, up to its size; with it off they drop as usual.
  Undo of a dig also takes blocks back out of the store (#479).
- Laser Restore preview: with Restore on, the drill's Restore tab says what the next fill puts down and whether you
  have the blocks ("Fills 49 blocks: 30 Dirt, 15 Grass Block, 4 Stone; you have 41 (store 20, inventory 21)", red when
  short); in Area mode it counts the marked box (#478).

### Changed

- Flat look for every Rift, crystal, power, machine and portal screen (#196, #210-#214), with stats cards, info pages
  and shared controls (#229-#281).
- Much lower render cost: batched crystal draws (#260), steel parts and Compact Cores drawn on the GPU (#359, #425),
  cheaper idle Celestial Manipulators, Rift Chargers, Rift and Solar Crystals (#426), Solar Crystal glass on the GPU
  (#431), batched Chaos Lance and Rift beams (#427, #426), a simpler idle Portal Pedestal look (#429).
- The Laser Drill with the Shears module aims at plants by their outline (#423).
- A too-old Draconic Evolution, Brandon's Core or CodeChicken Lib now shows a clear message at start naming the
  version needed, instead of crashing later (#455).
- Clearer names for DA's keys in Controls ("Rift Charging: open your charging page", "Portal Tablet: open a portal
  Back"); the default keys were checked against common mods and kept (#452).
- Shorter item tooltips: every DA item and block item shows what it is and its key state; numbers, tier limits and
  hints show while you hold Shift ("Hold Shift for details") (#447).
- Smaller world saves over long play: a broken Vault Terminal's pins, pairs of removed Vault and Tank channels,
  Rift Tank channels with no tank and nothing in them, and tablets never paired or given a point are no longer kept
  (#449).
- Less network traffic: a Crystal Network Monitor watching a loaded core no longer sends its "last seen" time
  every second; it is sent once, when the core is no longer loaded (#448).
- Pack makers: every DA recipe can be added, replaced or removed with a datapack or a KubeJS `event.custom` script,
  listed with examples in `docs/RECIPES-SCRIPTING.md`; a Rift Vault Compacting card stops using a removed block
  recipe after `/reload`, not only after a restart (#459).
- Less network traffic from busy blocks: Core Monitors, Rift Crystals, Solar Crystals, Rift Tanks, Mob Grinders,
  Field Crystals, Weaves and Compact Generators send only what changed, or only to players close enough to see it;
  open Solar Crystal and Repair Station screens update their energy 5 times a second (#462).
- Every push and pull request is built and tested on GitHub Actions, with Draconic Evolution, Brandon's Core and
  CodeChicken Lib built from the public forks at pinned commits (`ci/forks.properties`) (#461).
- Test builds are marked as dev builds: the jar, the Mods list and `/da report` show a version like
  `1.11.0-dev+4c521a7` (`.dirty` for uncommitted changes); only official releases get the plain number (#464).
- The Enchanter library view shows learned enchantments in plain text with their level, and missing ones greyed (#465).
- The Compact Core's floating orb has a new nebula swirl inside (soft spiral arms, bright threads and star specks, same
  cyan or orange) and turns at half its old speed (#441).
- The Rift portal rim is a new graphite rail with a glowing cyan channel, and DA's crystals show a calm web of soft
  light veins in the tier colour that drifts slowly up the crystal, with no jump once an hour (#441).
- The Laser Drill wheel's Restore page help line says Shift + click on the middle takes the blocks out when the
  drill's store has some (#467, #470).
- The Laser Drill wheel shows a Restore slice whenever a Restore module is fitted (the Creative drill too): "Restore
  off" while it is switched off, and a click turns it on and opens the Restore page (#471).
- Laser Restore works on superflat worlds: it fills holes back from the world's layer list (never bedrock) instead of
  saying the ground can't be read; void worlds still show the message (#472).
- The Laser Drill's V wheel is now a settings strip just above the hotbar: hold V, pick a tab (Dig, Items, Restore,
  Modules, Sound) with Shift + scroll or 1-5, scroll along the tiles and click to change. Depth and Range are gone: the
  drill digs one layer a swing (hold use to keep going) at its full reach, and older drills load that way (#473).
- The Laser Drill strip's Mode tile draws its pattern (red dug, teal ore, grey stays) and the Size tile draws the
  square as a grid at its size; the info line wraps to a third line instead of cutting off with "..." (#474).
- Laser Restore's Dirt & stone follows the biome: deserts get sand and sandstone back, badlands red sand and
  terracotta, snowy slopes snow blocks, restored grass in snowy biomes gets a snow layer, and gravel, podzol or
  mycelium come back where the world had them; each takes its own item, and superflat worlds are unchanged (#477).
- Laser Restore's Dirt & stone puts stone back on bare peaks (no more grass and dirt there), netherrack, soul sand,
  soul soil, nylium, basalt and blackstone in the Nether, and end stone in the End; it never puts back bedrock, and
  Keep fill keeps these blocks too (#481).
- Machines share one Control side tab: click it for a Control panel with the four modes (Always on, With signal,
  Without signal, Always off), why the machine is idle and the signal it gets; right-click still steps the mode. The tab
  turns red while the machine waits for redstone, and the status line says "Off" or "Waiting for redstone" (#482).
- The Control tab is on the Rift Charger and the Weave I/O and Weave Tap too (Always on by default, so nothing changes
  until you set it), and Solar, Field, Ward and Rift Crystals, the Compact Energy Core and the Rift Magnet now say "Off"
  or "Waiting for redstone" instead of "Stopped (redstone control)" (#487).
- The Rift screen's member list and the Draconic HUD on old Rift devices also say "Off" or "Waiting for redstone"
  for a member stopped by its Control, instead of "Stopped (redstone control)" (#490).
- The Laser Drill's guide page, JEI pages and tooltips now describe the settings strip instead of the old V wheel, and
  the guide covers the whole Restore module: its store, Keep fill and Take out, the tiers, where blocks come from
  (store, inventory, then a linked Rift Vault), the preview line, area restore, superflat worlds and Undo (#424).

### Fixed

- Rift Crystals no longer all run their once-a-second work on the same tick (#426).
- Many smaller fixes from the UI review and the perf pass (#209, #219, #234, #238, #271, #280, #383, #386, #409).
- The Sides window (Repair Station and other machines) now stays fully on screen on small screens, and its picture
  in the screen export is no longer cut off (#439).
- ComputerCraft: the Fusion Conductor, Rift Magnet, Compact Energy Core and Portal Pedestal now keep ComputerCraft's
  own item, fluid and energy methods next to DA's; every DA method name stays the same (#463).
- A dev build no longer gets `.dirty` in its version just for untracked files; only changes to tracked files count, and
  the Enchanter's price line says "1 job" instead of "1 jobs" (#466).
- The Compact Energy Core's inner sphere now shows its outside (the near half was hidden, so you saw the inside of
  the far half), and the top of the sphere is no longer flat and dark (#468).
- Rift Vaults no longer vanish 64 blocks away (the closed vault is now part of the world's block mesh), Fusion
  Conductors and Animated Decorative Crystals are drawn as far as your render distance, and Rift Crystals with their
  floating disc are drawn to 128 blocks instead of 64 (#480).
- The Rift Tank's three key jewels now sit centred on its top plate as small gems, and a tank with no key
  colours shows a clean plate instead of grey squares (#485).
- The Control panel's mode rows now show the same icons as the Control tab (power sign, lit and unlit torch, crossed
  power sign), and a machine placed next to a redstone signal that was already on now sees it at once, so its status
  line, Control panel and tab always agree instead of saying "Running" while the tab waits for redstone (#488).
- Laser Restore in Area mode no longer shows the hand grid's faint hole glow (a use marks box corners there); the
  box outline is the only mark, and the server skips that work (#486).
- Holding a Laser Drill with Restore on costs the server far less: the hole glow and the strip's block count are
  worked out a share at a time and only again when you aim somewhere new or half a second has passed, and a large
  Area box is counted in smaller steps (the "Counting N%" line shows for a few seconds longer) (#489).

## [1.10.0] - 2026-12-08

### Added

- Smooth screen text (Roboto) on by default (#79); DA's own animated crystal shader with an Animated crystals option
  (#174).
- The Monitor, which also watches a Draconic Reactor (#107, #15); Drake Compact Energy Core (#116) and Drake Rift
  Magnet (#121); `/da config` (#75) and `/da feature`; What to Build Next guide pages (#10); Rift Charger on the Energy
  Transfuser (#108); Celestial Manipulator pendant look (#72).

### Changed

- The UI review (#65): every DA screen, word, tooltip, Jade line, sound and command reviewed.
- Config is three files (common, server, client); old files move in once and become `*.toml.moved` (#134, #165).
  `decorative` is on by default for new files; Rift Charger fees follow the Rift rule (`feeModel`).
- Renames, ids kept: Crystal Network Monitor, Portal Pedestal, Portal Tablet, Vault Tablet, Vault Terminal, Vault
  Colour Key, Sensor, Scythe, Chaos Planter Feeder. The guide is GuideME only (#82).
- New blocks and packets: the server and every player update together.

### Removed

- Rift Meter (now a Monitor), inverted lights, Creative Rift Void Crystal, Rift Crystal slots, wireless redstone, chat
  alerts and the Energy Core section, the channel log, Sensor channel send and Energy watch, the Compact Generator
  charge slot, Field Crystal Oxygen and Food (now on the Ward Crystal). Old worlds convert, nothing is lost.

## [1.9.2] - 2026-12-07

### Added

- Config button in the Mods list, with a name and tooltip for every DA option (server files in single player only).
- Own crystal art (#70): a six-sided crystal shape and its own far texture, and a halo behind the pedestal orb.

### Changed

- Config option comments reviewed (#77); feature switches warn that recipes change after `/reload`. No key renames.
  Works with a 1.9.1 server or players.

## [1.9.1] - 2026-12-06

### Changed

- Injector Upgrade Kits, the Soulbound module, Looting modules and the Draconic Sensor are on by default. An existing
  `config/draconicascension-common.toml` keeps its old values.
- Renaming a row in the Vault list names the channel for everyone who may use it.
- Own art for the Compact Generator, Mob Grinder, Celestial Manipulator, Chaos Crux, Chaos Feeder, Chaos Summoning
  Crystal, the Fusion Conductor's ring, beam and particles, and the Looting and Soulbound icons. A new Field Crystal
  starts with its outline hidden.

### Fixed

- The Vault Tablet and Vault Terminal list drew no rows.

## [1.9.0] - 2026-12-06

### Added

- Vault Tablet (Drake to Chaotic), Vault Terminal and Remote Range card; a new list screen; 13 Vault quests, guide and
  JEI pages.
- A Draconic Ascension advancement tab, a "Draconic Ascension" guide section, tiered block bases, and 84 decorative
  blocks (off by default).

### Changed

- Vaults are on by default. Players need CodeChicken Lib `port.3`.
- Teams: every owned block uses one Personal / Team / Public rule; new optional `protectOwnedBlocks`.

### Fixed

- The Vault lid flickered; a placed Mob Grinder lost its OP on restart; the Chaos Summoning ritual could load chunks.
