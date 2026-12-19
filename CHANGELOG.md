# Changelog

All notable changes to Draconic Ascension, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/): each version has Added, Changed, Fixed and Removed parts.

Every job that lands on `main` adds one plain-language line under **Unreleased** (what a player notices, with the issue
number). At release time the Unreleased section becomes the version's section, and the GitHub release notes are copied
from it. Also bump `update.json` (the Mods list update check) to the new version. Versions 1.8.2 and before were
moved here from the README (#475) as they were written there, without the Added / Changed parts.

## [Unreleased]

Needs Draconic Evolution `3.1.4-unofficial-1.45` (crystal effect batching, #430), Brandon's Core `port.7` and
CodeChicken Lib `port.3`.

### Added

- Drake Shield Gauntlet (#602): a new first tier below Wyvern, fused from a Shield with a Netherite Ingot and Draconium
  parts. A 2-block dome, 500k charge, holds a creeper blast but not TNT, plants for 15 s; the Wyvern one is now fused from it.
  Its settings screen greys the Reflect switch (also on Wyvern), with a tooltip naming the lowest tier that reflects.
- Drake Disenchanter (#602): a new first tier below Wyvern, crafted around Draconic Evolution's Disenchanter. One
  enchantment a press, no Split level, wears the item a fifth for each; the Wyvern one is now fused from it.
- Drake Enchanter (#602): a new first tier below Wyvern, fused from an Enchanting Table with Draconium parts. Up to the
  vanilla max, no new enchantment past 3 on an item, no book learning (so no Auto); the Wyvern one is now fused from it.
  Its Library, Learn book and job list Add buttons are greyed, with a tooltip naming the tier that learns books.
- Drake Repair Station (#602): a new first tier below Wyvern, crafted from an Anvil, Iron Blocks, Draconium Ingots and
  Cores. It repairs vanilla gear below diamond, a point every 4 ticks at a quarter more energy; the Wyvern one is now
  fused from it and takes diamond gear. A server config still on the old default tier rules is updated once (logged).
- Crystal Quarry **Flatten** shape (#586): a flat build site at one Y. It mines everything above the level and fills
  each column below it from its own ground up (caves stay open), with dirt and stone from storage and the biome's surface
  on top. Built in (no Restore module). Waits when out of blocks; holes deeper than 32 are left open and reported; the
  level can't be above the land; kept structure parts above it go on the Finds list. Box's Quick shape Flatten now
  switches to it. Its Setup estimate is read from the ground: the blocks above the level to cut and the gaps under it to
  fill (shown apart in the tooltip, the fill at the Restore's cost), not every cell up to the sky.
- Crystal Quarry on JourneyMap (#583): with JourneyMap installed, each of your and your team's quarries shows a waypoint
  at the controller and its job area's outline on the map, coloured by state (violet mining, teal restoring, amber
  waiting, green done, grey idle). Show on map switch on the Quarry settings window (on by default). Without JourneyMap
  nothing changes; Xaero's maps are not supported (no public API).
- Crystal Quarry ore report (#582): the Jobs card's tooltip lists the ores mined by type (most first) and the totals
  (blocks mined, Filter voids, liquids cleared); a Job reports window keeps the last 5 finished jobs, and the job's
  end in chat names its ores (Alerts on Problems + done).
- Crystal Quarry Access on the Quarry settings window (#584): Owner only, Team (the default, as before) or Anyone, for
  who may open the screen, change it, start and stop it and take modules out. A stranger can no longer open a Team quarry's
  screen to look. The Info window and Jade show the owner and the access.
- Crystal Quarry: sneak + wrench picks up the controller with its modules, settings, queue, job, held items and
  stored power, all back when placed; its tooltip lists them (#579). Broken any other way, the modules drop as items.
- Crystal Quarry picks up loose items lying in the chunk it works on (#588), about once a second, into Output like
  mined drops (the Filter's Void rules apply). Built in. Items just thrown by a player, or only just dropped, are left.
- Crystal Quarry Restore puts water back (#577): where the land had water when its chunk was mined, water sources go
  back over the filled ground (free), and the edge ice against the water outside becomes water again. Lava stays out.
- Chrono Crystal (#587): sped-up DA machines show their real power (measured over the last second) and Jade says
  "Sped up 16x by Chrono Crystal"; the Quarry's Jobs card and Readout multiply speed and time left; the crystal's list
  shows each machine's normal and current draw next to the crystal's cost, with both totals; a server switch
  (`speedDaBlocks`) stops crystals speeding up DA blocks.
- Chrono Crystal (#590): Growth speeds up only growing plants (crops, saplings, cane, berries, budding amethyst and
  more), not grass, leaves or ice; storage, energy crystals, Rift and Weave blocks, wards and other unsafe blocks are
  never sped up, and the list shows them greyed with the reason.
- Crystal Quarry Filter module has a Trash switch (#580): junk blocks (cobblestone, dirt, gravel, andesite, tuff,
  netherrack and the like) are destroyed instead of stored, no Laser Drill needed. Restore keeps its dirt and stone, and
  the Jobs card counts what was trashed. Off at first.
- Crystal Quarry XP Collector module (#581): mined ores' XP goes into the controller's XP tank (by tier) or the Rift
  Output's Rift Tank; take it as levels on the Modules tab or as liquid XP into a tank on an Output side. On by default
  (#599; new servers: on; existing config files keep their value); a server that switches `[crystalQuarry.xpCollector]
  enabled` off sees "XP off on this server" on the module's row, and the module then uses no power.
- Crystal Quarry build helper (#578): using a controller that is not formed, or holding a quarry part near it, shows an
  outline of each casing and the crystal: green where placed, red where missing or blocked.
- Crystal Quarry sounds and progress ring (#585): a soft hum while it mines (lower while it restores), start and stop
  sounds, all at the quarry's Sound volume; a ring round the crystal fills with the job's progress in the state colours;
  the floating crystal pulses faster at higher speed. The ring follows the Quarry animation setting (none with Off).
- Chrono Crystal (#559): the screen is laid out like the Field Crystal's: Rad and Off per axis move and shape the cube
  (Show range draws it in the world), and a list of the machines and growing blocks in range with All / Allow / Deny,
  a tick box and a speed per row (Off up to the tier's speed) with that row's power a tick.
- Guide: the Creative blocks are on their block's page, a Cards page lists every card, and a test checks that
  every DA block and item is on a guide page (#551).
- Chrono Crystal in four tiers and a Creative one (#512): speeds up machines and growing crops in a
  cube around it, 2x to 16x, for energy for each block it speeds up.
- Laser Drill (#375) with modules: Shears (#416), Liquid Void (#417), Muffler (#419), Undo of the last digs (#418),
  a module wheel and guide (#404, #405), sneak lock (#406), Creative Laser Drill with every module built in (#401).
- Chaos Lance in four tiers (#374) and a Creative Chaos Lance (#428).
- Repair Station in three tiers (#421), with sides, redstone control, an output slot and refused items passed on (#436).
- Enchanter in three tiers (#422) that goes past vanilla levels, with a searchable drop-down picker and enchantment
  descriptions (#433), level-squared pricing paid over time, learned books and a library view (#434).
- Laser Drill Restore module, part 1: refills holes only where the world seed had solid ground, ores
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
- `/da chunks` (ops) lists every DA block that keeps chunks loaded (Crystal Quarries, Rift and Ward Crystals,
  Pedestal portals) with its owner, place and chunk count, click a row to teleport there; `/da chunks release` drops
  one block's chunk tickets (#544).
- `/da quarry` (ops) lists the Crystal Quarries with their state, progress and power, shows one quarry's job,
  and stops or starts one from anywhere (#545).
- `/da owner` (ops) shows who owns a DA block and hands a machine to another player or clears its owner, for
  machines left locked by a player who has gone (#546).
- `/da report` (ops) makes a short bug report to paste into a GitHub issue: versions, feature switches, changed
  config and the last DA warnings, with no personal data; it is copied to your clipboard (#453).
- `/da export` (ops) moves your Rift Vault items into vanilla shulker boxes in barrels next to you, so nothing is
  lost if DA is removed from a world; `/da export all` does every player's, and both ask you to confirm first (#451).
- `/da ward` (ops): list every Ward Crystal (also ones whose chunk is not loaded), show one Ward's area and settings,
  and switch a Ward off or back on without breaking it (#547).
- `/da celestial` (ops): see which Celestial Manipulators lock the weather or change time speed, and clear one or
  all of them (#548).
- `/da retrogen` (ops): whether retrogen is working, how many chunks are done and waiting, and the last chunk's
  dimension; `/da retrogen show` adds its place (#549).
- Every player may now run `/da report`: players get a short version with the versions and feature switches only,
  ops still get the full report (#550).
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
- A Getting Started page in the guide's Draconic Ascension section (what to build first, power, the Rift network, the
  Control tab, the advancement tab), and JEI Information pages that now say how to power each machine and tool (#446).
- Disenchanter in three tiers: pulls one picked enchantment or all of them off an item onto their own
  books, any mod's enchantments too; Wyvern wears the item, Chaotic also resets its anvil repair cost (#499).
- Disenchanter modes: Split level (Sharpness V becomes IV plus a Sharpness I book), Drop level (one level off for XP
  back), and the book splitter (an enchanted book with several enchantments becomes one book each) (#499 step 2).
- Disenchanter links: a liquid XP cost (from its own XP tank or a Rift Tank next to it; Drop level puts the XP back as
  liquid), a filter on each block (skip curses, keep enchantments such as Mending), a ComputerCraft peripheral, Feed
  Enchanter (its books teach a Draconic Enchanter next to it), and a full guide page and JEI page (#499 step 3).
- Shield Gauntlet in three tiers: worn in a Curios hands slot or held in the off hand, it keeps
  hostile mobs out of a sphere around you and stops arrows and thrown things at its edge, for stored energy; it wakes
  up when something hits it, and a faint dome shows it (#500 step 1).
- Shield Gauntlet combat: a knockback pulse (G, and by itself on a hit), reflect on Draconic and Chaotic (sneak + Alt+G
  sends arrows and fireballs back at the shooter), team mates and pets pass (Alt+G picks who), and too many or too heavy
  hits break the shield for a few seconds, with a low-power warning (#500 step 2).
- Shield Gauntlet utility: plant the dome as a base defence (Alt+P), it takes falls and a few seconds of lava for
  energy, tops itself up from worn Draconic armor, shows a ripple where it is hit and "broken" while broken, and the dome
  can be made faint or hidden on your computer (#500 step 3).
- Disenchanter: Store and Take in Settings put your own XP into its XP tank and take it back out (click 1 level,
  Shift 10, Ctrl all; owner or team only) (#504).
- Shield Gauntlet settings screen (Alt+G, or right-click it in your main hand): on / off, a smaller size that uses less
  energy, reflect, who passes, pulse on hit, edge damage that zaps hostile mobs it pushes out, your own dome's look and
  the ground ring. The dome has a new look: a drifting hex grid, brighter edges, a ground ring, and an anchor and beam
  when planted (#506).
- Shield Gauntlet works both ways: explosions outside it break nothing inside and blasts inside break nothing
  outside (for energy; a huge blast breaks it), shots from inside stop at the edge unless "My shots pass" is on, and a
  planted dome keeps mobs in until it ends. A planted dome now lasts 30 seconds, with a countdown on the dome and your
  screen, then a short wait before the next (#509).
- Crystal Quarry: a 3x3 multiblock (Quarry Controller in Drake to Chaotic plus Creative, eight
  Quarry Casings, the Quarry Crystal on top) that mines a lane of chunks, one at a time, from the top down to a Y you
  pick, into storage touching a casing. Power goes into any casing; it waits instead of dropping items when storage
  is full, and waits at the world border, claims and other players' Ward Crystals. Keeps its chunks loaded while it
  works (server setting) (#511).
- Crystal Quarry part 2: Box mode (an exact width, length and height, typed or marked with two Laser Drill corners,
  also above the quarry to cut into a hill; presets Flatten mountain, Basement and Clear to sky), Tunnel mode (3x3 to
  9x9 at a set Y, laying a floor and torches from storage next to it), a see-through preview of the area with a chunk,
  energy and time estimate, a job queue, and a pause for quarries whose owner has been away for days (#511).
- Crystal Quarry part 3: a crystal frame over the chunk being mined, with pylons that fill purple to orange, glowing
  rails, a gantry and laser, a scan light, ore flashes, a fold-and-walk to the next chunk and a beacon on finish; client
  setting "Quarry animation" Full / Light / Off (#511).
- Crystal Quarry part 4a: module slots (2 / 4 / 6 / 8 by tier) for the Laser Drill's own modules: Fortune or Silk
  Touch, Shears, Liquid Void (sources into a Rift Tank next to it), Muffler, Filter and Restore (ores only, stone put
  back), each switchable with its cost on the new Modules page; the Creative quarry has them all built in, and the
  fusion upgrade keeps the job and modules (#511).
- Crystal Quarry part 4b: the quarry's own modules: Speed and Efficiency (stack 1 / 2 / 3 / 4 by tier), Ore Scanner
  (skips chunks with no ores, with a map of the job on the Job page), Extra Head (a second and third head, each mining
  its own chunk), Auto-Smelt, Safe Edges, Clean Cut, Mob Guard, Lava to Power, Rift Output (to a Rift Vault channel)
  and Overclock (Chaotic only, off unless the server allows it); the Creative quarry has them all built in (#511).
- Crystal Quarry part 5: a Quarry Remote that shows a linked quarry's state, job %, time left, power and storage
  fill from anywhere; chat alerts when it stops (no power, storage full, blocked, a find, done), which the owner can
  mute; it stops at spawners, chests, geodes and structures until you press Continue; a beacon over the working chunk;
  and the same numbers in an overlay while holding the remote or a Shield Gauntlet, and in Jade (#511).
- Chrono Burst Module for the Shield Gauntlet (#513, with the Chrono Crystal): fit it into a worn
  gauntlet, then Alt+R speeds up the machine you look at, 4x for 10 seconds with a 30 second wait, paid from the
  gauntlet's charge; the time left shows next to the hotbar.
- Crystal Quarry redstone Control (Always on / With signal / Without signal / Always off) on a new Control tab, read
  from the controller or any casing. A redstone pause keeps the job, lets the mined chunk go and carries on where it
  stopped. A comparator on a casing or the controller reads the job: 0 no job, 1 to 14 while mining, 15 done (#515).
- Crystal Quarry Restore and Sides tabs (#517): pick what Restore puts back, when (each chunk or after the job) and
  where it takes blocks from, and set each chest or tank next to the quarry to Out, In, Both or Off in a 3D view.
- Crystal Quarry: Fill (Restore only) on the Setup page fills a Box or Lane back without mining it, and Restore now
  on the Restore tab fills the last finished job back. The shape comes from the saved ground, else the seed, else level
  ground; it fills only air and costs only the Restore cost (#519).
- Crystal Quarry: a Restore button on the Job page fills the job's area (or the Setup area) back without mining, also
  where it was dug by hand. The first press shows the blocks, power and missing items, a second press starts it; it
  stops and resumes like a job (#527).
- Crystal Quarry: a Heads setting in the Quarry settings window picks how many mining heads it uses, 1 up to what its
  Extra Heads and tier allow; speed, power and the strips follow the heads in use (#554).

### Changed

- Draconic Evolution's own Mob Grinder, Celestial Manipulator, Stabilized Mob Spawner and Drake Fusion Crafting
  Injector are named as the Drake step of their ladders (#602): in the Wyvern tier's tooltip, JEI and the guide tables.
- Crystal Quarry tier on every part (#603): with Jade, a casing or the Quarry Crystal of a formed quarry now says "Part
  of a **Draconic** Crystal Quarry", the tier in its colour, and the controller says "Draconic Crystal Quarry". Unformed
  parts keep "Not part of a formed Crystal Quarry".
- The Laser Drill modules the Crystal Quarry also takes drop "Laser" from their names: Fortune, Silk Touch, Shears,
  Liquid Void, Filter and Restore Module (the item ids stay, so worlds and recipes are unchanged). Their tooltips now
  hold for both machines: the first line fits both, then a "Laser Drill: ..." and a "Crystal Quarry: ..." line where
  they differ. The quarry's Modules tab tooltip now names its own modules too, and its guide page says Liquid
  Void sends a source to the Rift Output's Rift Tank first, else a tank touching a casing (#604).
- Showcase datapack (#601): `/function da:powered_showcase` now powers and links itself a second after it builds, in
  any game (no dev run or JVM flag). `/da devshowcase bind`, which it runs, is now there for ops (permission level 2)
  in every game; it only touches blocks inside the showcase marker's box and leaves Rift and Weave blocks another
  player owns alone.
- **GPU glass** (#431) and the Compact Energy Core's **GPU shell** (#596) client options are now on by default (faster
  with many crystals and cores in view; overlapping see-through parts can draw in another order). A client config file
  you already have keeps its saved value.
- Crystal Quarry Sides page (#600): says that Out and Both sides also send liquids and liquid XP, notes in grey when
  no liquid XP mod is installed (XP then stays in the tank or goes to the Rift Tank), and its tooltip gives the XP order:
  Rift Tank, then the controller's tank, then out of the sides.
- Compact Energy Core (#596): better FPS with many cores in view while they fill or drain (Creative cores too): their
  rings are now built once for each fill and kept on the graphics card, instead of every frame. The look is the same.
  Client setting Kept rings (compactCore section, on by default) gives the old way back, to compare.
- Compact Energy Core (#596): new client setting GPU shell (compactCore section, **off by default**): the see-through
  shell round the orb is kept on the graphics card and only moved and tinted each frame, for better FPS with many cores
  in view. Where it overlaps glass, other core shells or Solar Crystal glass they may draw in another order, so it stays
  off until checked in game. Needs GPU steel on.
- Crystal Quarry Restore with Extra Heads, As it digs and Flatten (#595): the heads mine a piece together, each its
  strip, and now each also fills back its own strip at one head's speed, so all of them show the teal swarm. The total
  speed is the same as before (the built-in head no longer fills the whole piece at all heads' speed).
- Crystal Quarry Restore with Extra Heads (#593): in a Restore only job and in the fill pass at the end of a dig, every
  head at work now fills its own piece at one head's speed, so all of them show the teal swarm. The total speed is the
  same as before (one head no longer fills at all heads' speed); a head with no piece left waits for the others.
- Crystal Quarry animation **Light** is now much cheaper to draw (#592): one shard and one laser for each head instead
  of three shards and their rays, a shorter arc, the chunk's outline without its corner beams, and a few break
  particles a block instead of the full burst. Full looks as before; Off still shows each head's beam only.
- Screens (#569): buttons that showed a text character draw sharp HD icons: the vault list's search, sort, direction,
  rename and remove, the Portal Tablet and Pedestal page arrows, the "no side" cross on the sides cube and the Fusion
  Conductor's arrow; the Network Monitor's note key is a swatch; the Solar Crystal has the light flat slots; the
  Rift Charger's and Charging page's own icons are redrawn in the flat HD style (the old art stays in the jar).
- Screens: status icons and other icon characters (tick, hourglass, cross, stars, house, arrows) are drawn from DA's
  own sharp glyphs at every GUI scale, in the smooth and the pixel font, instead of the game's thin fallback (#568).
- Weave I/O (#565): the 16 channel jewels on top now show the channels: dark when nothing uses the colour, lit in
  its colour with a soft glow when a side, thread or link uses it, pulsing while something moved on it in the last
  second, and all grey while the I/O's Control stops it.
- Crystal Quarry Restore looks like the quarry at work (#574): each head's shards hover over the block it puts back,
  their beams meet on it and its arc runs to the crystal, all in teal; the place beam (Full and Light) and the block's
  place sound come per head at the Sound volume.
- Crystal Quarry Sides tab: the four key rows beside the view are gone, the shared legend under it shows the modes; the
  view stays at the shared 104 px (#564).
- Crystal Quarry: Rift Output also carries liquids (#576): sneak and use it on a Rift Tank, and water and lava
  sources from Liquid Void and Drain only go to that channel first, then a tank touching a casing, else they are
  voided. Its tooltip and the Modules tab show both links.
- Crystal Quarry: the Mine row's "Liquids only" is called "Drain only" again, and its tooltip and the guide say
  where the liquid goes: a tank touching a casing (side Out or Both), else it is voided (#575).
- Recipe balance (#567). Easier, no Nether Star before Wyvern: the Drake Compact Energy Core takes a Wyvern Energy
  Controller in place of Draconic's Energy Core block; the Drake Portal Tablet and Pedestal take a plain Dislocator;
  the Wyvern Weave Relay, I/O and Tap take a Wyvern Energy Relay Crystal and a Draconium Core (4M OP; the Wyvern Kit
  keeps its Wyvern Core); the Crystal Network Monitor is a Drake craft (a Drake relay crystal, a Draconium Core,
  redstone). Harder: the Drake Quarry Controller takes a Drake Pickaxe and a Wyvern Energy Controller (a
  Diamond Pickaxe and one more Draconium Core on servers with Drake gear switched off); the Field
  Crystals fuse for 8M / 32M / 512M OP and the Draconic one takes 2 Awakened Draconium Ingots; the Wyvern Soulbound
  Module takes a Wyvern Core. The Chaotic Injector Kit takes a Dragon Heart in place of the Dragon Egg, and the
  Chaotic Weave crystals and Kit, Rift Tank, Elevator, Launch Pad and Sensor take 2 Large Chaos Fragments.
- Sides: every In / Out view looks the same (#564): one size on a screen and one in the Sides window, the same
  backdrop, floor, corner buttons and legend, with only an edge in the block's colour. The Crystal Quarry's Sides tab
  is now the same 3D view (turned toward you, fitted, with the corner buttons and legend), and the flat drawing kept
  for remote screens sits in the same framed square.
- Crystal Quarry: each head's shard cluster is linked back to the big crystal by a curved energy arc (a pulse runs out
  along it in Full, a plain arc in Light, none at Off), and the crystal is smaller and floats lower over the
  controller (#558).
- Crystal Quarry: clouds no longer draw over the big crystal over the controller; it now has a faint glowing body
  that keeps clouds behind it (#555).
- Chrono Crystal (#566): it no longer speeds up the Chaos Crux, the Chaos Planter Feeder or AgriTech planters, so a
  planter farm can't grow Chaos Fragments past the Chaos Guardian.
- Field Crystal screen (#563): "Links" shows once (in the tier box, no longer on the status line too), and machine
  names stay on one line (a long one ends in "..."; the tooltip has it whole).
- Chrono Crystal (#560): the dial ring is the tier colour and lies round the crystal's foot, clear of the crystal;
  the Control, Settings and Info windows open one at a time; opening one keeps the real state on the status line;
  Jade shows the stored energy once (its own FE bar is gone).
- Chrono Crystal: the Drake crystal now takes a Dragon Heart (in place of the sugar), so it comes after the Ender
  Dragon (#561). The Draconic one now needs 2 Awakened Cores, a Draconic Energy Core and 2 Awakened Draconium Ingots
  (128M OP), the Chaotic one 2 Chaotic Cores, a Chaotic Energy Core and a Chaos Shard (1,000M OP) (#567).
- Crystal Quarry is slower: 1 / 2 / 6 / 16 / 48 blocks a second by tier (was 2 / 4 / 16 / 64 / 128), and each
  Extra Head adds half a head's speed instead of a whole one (new `extraHeadPercent`, 50). An old server file still
  at the old speeds gets the new ones once; speeds you had changed stay (#572).
- The jar (#552): a new Mods list description of the mod as it is now, DA's licence in `META-INF/LICENSE.md`, the
  mod name and version in the jar manifest (shown in crash reports), and a smaller jar: the old inverted lights and
  lamps, which become the plain block when their chunk loads, have one look each instead of every state.
- Crystal Quarry: old wording fixed in tooltips, messages and the JEI page: the Ore Scanner's map is on the Jobs tab,
  "Mine: Liquids only" in place of "Drain only", Cancel job in place of "Clear it", the box presets by their button
  names, and the JEI page says a quarry mines a lane, a box or a tunnel (#542).
- Crystal Quarry: a retired Laser Muffler now points to the Sound volume in Quarry settings (it named the Modules
  page), and the Liquid Void tooltip reads "Needed for Mine: Liquids only" (#553).
- The 14 features that were off by default are now on: Crystal Weave, Soul Spawners, Rift Nexus, Launch Pads,
  Elevator Crystals, Chaos Lances, Laser Drills and the Restore module, Enchanters, Repair Stations, Disenchanters,
  Shield Gauntlets, Crystal Quarries and Chrono Crystals (the owner's decision). Servers can still switch any of them
  off in the config.
- A config file from before 1.11.0 gets those 14 features switched on once, at the first start (one line in the log
  lists them; recipes have them at once, no /reload needed). Switching one off again afterwards sticks: the file
  records the update in a new `configVersion` line and it never runs again. Other switches keep their value.
- The Crystal Quarry's guide page, tooltips, JEI pages and screen info say power can go into the controller, any
  casing or the Quarry Crystal of a formed quarry (#524).
- Laser Drill modules the Crystal Quarry also takes (Fortune, Silk Touch, Shears, Liquid Void, Muffler, Filter, Restore)
  say "Fits a Laser Drill or a Crystal Quarry" while Crystal Quarries are on, with a line on what Liquid Void, Muffler,
  Filter and Restore do in a quarry; the JEI pages and both guide pages match (#529).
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
- The Enchanter's guide page explains the new prices, paying over time, learning books and automation, and Jade shows
  "Auto: On" with the number of jobs and the Enchanter's redstone mode (#492).
- Guide pages, JEI pages and status lines catch up with the game: the Crystal Weave page covers the Control tab,
  protected threads and the Chaotic recipes' Small Chaos Fragments; the Rift Tank says its side rate only limits the
  Push / Pull Card; the Rift Charger, Soul Spawner, Generator and Rift pages name the Control tab; the Soul Spawner's
  status line and Jade now say "Waiting for redstone" like the other machines instead of "Stopped (redstone control)";
  the longest JEI pages (Laser Drill, Laser Restore and others) are shorter, with the detail in the guide (#494).
- Mob Grinder and Repair Station: when the Control stops them, Jade (and the screen) now says the Control panel's words,
  "Waiting for redstone (needs a signal)" or "(needs no signal)", instead of "Stopped by its Control"; a Repair Station
  turned off in the server config now says so (#497).
- Shield Gauntlet: the creative tabs (Combat and DA's Items tab) now show a fully charged copy of each
  tier next to the empty one, so testing needs no charger (#505).
- Every Creative block now glows in one Creative colour, the Creative Rift Crystal's pink: the Rift Charger, Field
  Crystal, Compact Energy Core, Solar Crystal, Dislocator Pedestal and its portal, Celestial Manipulator, Rift Vault
  swirl, Mob Grinder area outline, Elevator and Launch Pad sparks, and the Laser Drill and Chaos Lance beams (were
  white or Chaotic red). They still work on Chaotic numbers (#503).
- Crystal Quarry Overclock module: 2x speed now costs 3x the power a tick (+50% a block), not 3x a block (#511).
- Chrono Crystals: only a running crystal claims the blocks where cubes overlap. One with no power, switched off or
  stopped by redstone no longer keeps a weaker powered crystal from speeding them up (#512).
- Crystal Quarry Speed module: +50% power a block each (was +25%), the same power rule as Overclock (#511).
- Crystal Quarry Restore module: after the job it now fills the holes back to the land's first shape (the seed's, or
  level ground with grass or the old top block), from the dirt and stone in the storage, paid per block put back. The
  old "ores only, stone put back" is the new Ores only switch on the Setup page, free and with no module (#511).
- Crystal Quarry looks formed: the casings' purple stripes glow as one ring round the base, and the crystal gives light
  and pulses (dim purple idle, brighter while mining, amber while waiting, green when done). A broken quarry goes dark,
  so a missing part is easy to spot (#514).
- Crystal Quarry: water and lava in the area no longer pour into the pit. Before a layer is mined, water freezes to
  packed ice and lava turns to obsidian (sources) or cobblestone (flowing), then they are mined like blocks, for one
  block's power each. Liquid Void and Lava to Power still take the liquid first, and a new Drain only switch (with Liquid
  Void) just empties a lake or a lava pool (#516).
- Crystal Quarry: its screen, tooltips, Jade and the Quarry Remote always write energy in OP, like its energy bar
  (the status line said "0 RF stored") (#519).

- Crystal Quarry Restore tab redesign (#527): two choices only. Put land back is Off (the default) or As it digs (each
  chunk is filled before the quarry moves on). Fill with is Like before (the saved ground, else the seed, else level
  ground) or Dirt and stone (every gap made solid, grass on top). Timing, Take from, Reserve, the buffer, the block
  switches and the second on/off switch are gone.
- Crystal Quarry Restore: the blocks always come from the storage. Dirt alone fills with dirt, stone alone fills with
  stone, both put dirt on top; cobblestone counts as stone and places stone (#527).
- Crystal Quarry Restore: the Restore tab shows what the land needs and what the storage has ("Dirt: needs ..., has
  ...") and has its own Restore button; Fill is gone from the Setup page and the tab no longer has a Start/Stop row
  (#527).
- Crystal Quarry Restore: filling goes chunk by chunk at the quarry's digging speed (Speed modules and extra heads
  count), with a beam and a place sound. The Job page shows the progress ("Filled 3,200 / 8,100 blocks (40%)") (#527).
- Crystal Quarry Restore: out of blocks, the quarry shows "Waiting for blocks" in amber and carries on when more come
  in (#527).
- Crystal Quarry Restore: Put land back and the Restore button need the Restore module; without it they are grey and
  say "Needs the Restore module". Old saves load: Restore that was on becomes As it digs when the module is fitted,
  else Off, and blocks in the old buffer go to the quarry's held items (#527).
- Crystal Quarry Setup page (#533): Ores only is removed (an old job with it digs, and says so once in chat); a new
  top row Mine: Everything or Liquids only (was Drain); Shape on its own row; Show area in world on its own line; the
  estimate says what the chunk count is ("12 chunks: 4 long, 3 wide").
- Crystal Quarry Box setup (#536): Size is width x length with - and + on each (Shift: 16), the height comes from
  Top Y and Depth to Y and shows as "7 high"; the presets (Flatten, Basement, Clear sky) have a full-width row; the
  area preview's corners are thin fixed posts that no longer seem to move as you walk round them.
- Crystal Quarry Setup (#532): Depth to Y has a Max button (straight to the bottom of the world: -64 in the
  Overworld, 0 in the Nether and End); Turn at the end is removed (a Box does the same at any width), and old jobs and
  queue entries with Turn load as the Box covering the same chunks.
- Crystal Quarry Tunnel (#537): Start after (- n +, Shift: 16) begins the tunnel further out along its way, and a
  linked Laser Drill can mark its start anywhere in range (start block, then a block along its way); the preview,
  estimate and chunk count follow it, and the floor and lights still go in. Old tunnels start just past the casings.
- Crystal Quarry Setup (#538): one layout for every shape: Shape, Where (one name for direction and side, with Mark
  to link the Laser Drill in hand, and the marked spot with an x to clear it), Start after (a Box too), Size, the
  heights with how far above or below the quarry they are, Quick shape (Flatten, Basement, Clear sky) on its own row,
  Mine (not for a Tunnel, which always digs), then Show area and the estimate. A Tunnel shows the floor blocks and
  torches in storage.
- Crystal Quarry modules trimmed (#530): Overclock (Speed does the same), Safe Edges (the edge is kept safe built in:
  a top-layer block under sand or gravel stays unless Clean Cut is on) and the Muffler (now a Sound volume setting, in
  Quarry settings since #535) no longer go in. One already in comes out into the storage when the world loads; a Muffler that was on
  sets the Sound volume to 20%. A new "All modules" side button lists every module, what it does, its power, how many fit
  and whether it is in; the Modules page shows each module's power in OP/t and a base + modules = total line.
- Crystal Quarry: Job and Queue are one **Jobs** tab (#534): a card for the job now (name, progress bar with the
  percent and time left, chunk, power, warnings only when they apply), a summary when a job ends (chunks, blocks, time,
  OP), the queue as **Up next** with a time for each job and a total, and a map with a legend, north arrow and the
  controller's chunk marked. Click a queued job to edit it on Setup and Save it back. Start on the Jobs tab runs the
  first job waiting; Clear is now Cancel job; Queue is now Add to queue, on Setup only; Restore, Modules and Sides have
  no button row.
- Crystal Quarry: a new **Quarry settings** side button (#535) holds Alerts, Beacon, Keep structures and geodes and the
  Sound volume (moved from the Modules page). Alerts is Off (new quarries), Problems only or Problems + done; waiting for
  blocks is now a problem too. The Beacon is off by default and shows violet while it works, amber while it waits, red
  for a problem and green when done. The quarry no longer stops at finds (Stop at finds and Continue are gone):
  spawners and storage are always left, and Keep structures and geodes (on by default) leaves structure pieces, geodes
  and dungeon walls whole. Each find goes on the job's Finds list on the Jobs tab. A save paused at a find carries on.
- Crystal Quarry: Extra Heads now work in the same chunk as the built-in head, each mining its own strip of it, and go
  on to the next chunk together. Only the controller's chunk and the one being mined are loaded. A job saved with heads
  on different chunks carries on: the extra heads hand their chunks back and join the built-in head (#520).
- Crystal Quarry: the frame of pylons, rails and gantry is replaced by the "Swarm" look (#521): a big crystal floats over
  the controller, turning and pulsing, and sends out a cluster of three shards for each mining head. Their beams meet on
  the block being mined, sparks drift home (gold after an ore) and small markers show the chunk's corners. Purple while
  mining, amber on low power, green when done: the shards fly home and a beam goes up. Quarry animation Light drops the
  sparks; Off shows each head's beam only.
- Crystal Quarry: the area preview also marks every chunk border inside the area, in fainter, thinner lines than the
  outer edge, so each chunk the job covers shows (#523).

### Fixed

- Crystal Quarry swarm heads, mining beams and the Quarry Crystal's edges mostly missing with Draconic Evolution 1.47,
  only a flat see-through diamond left over the controller (#598): Draconic 1.47 skips effects out of view, and DA's
  batched beams were checked at the world's origin instead of where they are. Each batch now gives the box round its
  own beams, so Rift Crystal and Chaos Lance beams show again too.
- Crystal Quarry Restore after a job dug over a pit that was already there put back nothing (#594): that job had saved
  the pit's floor as its ground. Saved ground now counts column by column, only where it is above the ground now and
  only when saved here by this controller; other columns use the world seed, else level ground. The Restore tab's needs
  after a job match what the fill puts back, the Restore tooltip shows the ground source (columns saved, world seed,
  level) before the first press too, the first press warns when almost nothing would be put back, and the server log
  gets one line per Restore with the counts.
- Crystal Quarry Restore of a mined area with no saved ground now uses the world seed (#589): the seed is checked
  against the undug ground round the area, not the pit, so it no longer falls back to level ground. The ground scan
  (quarry and Laser Drill) also counts ores, `c:` stones and gravels and other mods' natural stone, and the Restore
  cost tooltip says where each chunk's ground comes from (saved, world seed or level).
- Crystal Quarry: each head's beams now land on the block whose break particles and sound play: the break effect comes
  with the head's block update, and the beam point reaches the new block before the next one (#557).
- Crystal Quarry Restore: when it waits for dirt and stone it says why: a storage that holds some but whose side
  only takes items in (a new Team or Personal Rift Vault) is named with that side; it also takes from the Rift
  Output's vault; the status line says Restoring chunk, and the Jobs card says waiting instead of a time (#573).
- Crystal Quarry: Keep structures and geodes mines fossils, like mineshafts, so none is left floating in the pit (#571).
- Crystal Quarry: when a chunk is done it is swept once: sand or gravel that fell into the pit and stray blocks
  are mined (not what Keep structures, the edge seals or the sand rule keep); the end message gives the count (#570).
- Crystal Quarry: the running frame is a full outline round the chunk being mined, level on uneven ground, with
  a beam down each corner to the layer being dug, in place of the four corner brackets (#556).
- Crystal Quarry: with Extra Heads, a head that gets a layer ahead waits for the others, so the heads go down
  together and the pit floor stays even (#557).
- Crystal Quarry: a Draconic Evolution Energy I/O Crystal set to Output on the Quarry Crystal or a casing now fills
  the quarry to the top; it gave nothing before, because the parts had no block entity (#562).
- Crystal Quarry fixes from a code review (#540): an idle or stopped quarry lets go of its own chunk after a server
  restart; cables placed before the quarry was built get power in once it forms; an old Turn lane too wide for the
  tier loads as a plain Lane (it was refused or dropped from the queue); held enchanted books and other items with
  data-pack parts survive a reload (also a Soul Spawner's card slots); a box may start at most its tier's tunnel range
  from the quarry; Mine: Liquids only belongs to each job, so it no longer carries over to queued jobs; Save #n works
  with a full queue; Mark and Liquids only work while editing a queued job during a running one; an old Creative
  quarry with its Muffler on loads muffled; a Rift Output moved to the held items keeps its channel; the Ore Scanner no
  longer skips Tunnel pieces; the dropped controller no longer carries the kept ground; another player's refused press
  no longer shows on everyone's status line.
- The retired quarry modules (Overclock, Safe Edges) no longer show in DA's creative tab or in JEI, where their info
  page still said to use them on a Quarry Controller. Old ones in a world still load and come out of a quarry (#542).
- Decorative Crystal: the look of a placed crystal can no longer be changed by a player who may not build there
  (adventure mode, spawn protection, or a protection mod that blocks it there) (#541).
- Disenchanter: only the owner, their team or an op can put items in or take them out; the target accepts only an
  enchantment id of up to 128 characters (#541).
- Core Monitor: the alert test and the pylon locate are refused for players who may not change the Monitor, so a
  stranger is no longer told who gets the owner's alerts (#541).
- Crystal Quarry: the server answers a player's info asks at most once every 5 ticks per kind (overlay or remote) (#541).
- Crystal Quarry: mined blocks now break with their own sound (stone like stone, dirt like dirt) and break particles,
  at most twice a second a head and at the quarry's Sound volume, and each head's beam ends on the block it is mining
  (#526).
- Crystal Quarry: the Job page's Restore button no longer covers the "Stop at finds" switch; it has its own row under
  the map (#528).
- Crystal Quarry: after a world reload, a resumed job's frame stands at the land's height round the area again, not
  small down in the pit (#528), and its corner beams reach down to the layer being mined and follow it (#525).
- Crystal Quarry: after a world reload, a stopped job names its real chunk again instead of "chunk 0, 0" (#528).
- Crystal Quarry: power piped into the Quarry Crystal on top of a formed quarry now reaches the controller,
  like power into a casing (#524).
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
- The site's 3D block viewer matches the game again: current slab models and textures for every block, the Drake
  Rift Magnet, every Compact Energy Core tier with its own core sphere, Creative Field, Ward and Charger slabs, and the
  Portal Pedestal models (#495).
- ComputerCraft: a computer can no longer change a Compact Energy Core or Rift Magnet that no player owns, the same
  rule as the other DA machines (#494).
- The Laser Tank Link's JEI page says the Remote Range card only works from a loaded tank on the channel, as the
  Bucket Card's page does (#498).
- The Creative Rift Charger's glowing rings, sparkles and area box now use the Chaotic colours, like the Creative Field
  Crystal, instead of Wyvern purple (#496).
- Shield Gauntlets can be clicked and moved in any inventory again, so one fits in the Curios hands slot; the gauntlet
  works in the off hand or a Curios hands slot, and only the working one shows a shield mode in its tooltip (#501).
- Shield Gauntlets, Chaos Lances, Laser Drills and Portal and Vault Tablets no longer bob down and up in the hand (or
  reset mining) each time the Rift network or a worn chestpiece charges them (#508).
- Crystal Quarry: using any Quarry Casing or the Quarry Crystal of a built quarry now opens the controller's screen
  (or puts a module in), since the controller is boxed in; an unbuilt controller says what is missing (#511).
- Crystal Quarry: the Setup estimate, the Job page and the chunk limit now all count the chunks a job touches, so a
  16 x 16 box off the chunk grid shows 4 chunks everywhere (#519).
- Crystal Quarry: the energy bar and the Job page show the live draw in OP a tick, and a Creative quarry's bar is
  full and says "Creative: free" instead of an empty 1,000 OP store (#519).
- Crystal Quarry: a box over a lake ends as an empty hole. Ice made inside the area is mined at the end, and only the
  spots on the outer edge with water or lava still outside stay sealed (#519).
- Crystal Quarry Sides 3D view (#531): the coloured side boxes no longer flicker or show only partly as the view
  turns; blocks in front now hide them evenly from every angle.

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

## [1.8.2] - 2026-12-05

- The red "Hold the tablet, or wear it in a charm slot" hint is gone: pressing the key left of 1 or Alt+T / B / H
  without a tablet held or worn does nothing (other mods use those keys).

## [1.8.1] - 2026-12-05

- Fixed: a server (or single-player world) with some mods' recipes failed to start with `Failed to load datapacks`
  (`StackOverflowError`): the chaos recipe filter now skips a recipe it can't write and checks its fields instead.

## [1.8.0] - 2026-12-05

- Needs Draconic Evolution fork build `3.1.4-unofficial-1.43` and Brandon's Core `port.6` (JEI's item list shows
  beside every Brandon's Core screen again). Network version changed: server and players update together.
- New, **off by default** (`riftVault = true` in `[features]` of `config/draconicascension-common.toml` to try it):
  Vaults (Drake to Chaotic) that share storage over Rift channels, Vault Colour Keys, Vault Upgrade Kits, upgrade cards
  (Stack, Void, Compacting, Push / Pull), double vaults and `/rift vault` for ops. The Vault Tablet and Terminal come
  later.
- Jade: every DA provider has its own name in Jade's config.
- Chaos Crop: other mods' recipes that take Chaos Seeds or make Chaos Essence (Mystical Automation's Farmer) are
  removed when recipes load, so the crop's OP cost, Crux timer and planter cap can't be skipped.
- Rift Magnet: the per-magnet "respect claims" switch is gone; the server key `respectClaims` (was
  `allowRespectClaims`, on by default) applies to every magnet, and an unowned magnet leaves every claimed or warded
  chunk alone.
- Pedestal: walking back through a return portal needs the origin pedestal's access, and every walker is checked
  against claims and ward teleport locks at the landing, with the pedestal owner's rights (team and FTB allies) for
  anyone the pedestal lets in.
- Pedestal and Tablet: portals may keep at most 90 chunks loaded per player (a full Chaotic pedestal) and 256 server-wide (new config keys
  `maxLoadedChunksPerPlayer` and `maxLoadedChunksServer`); one more is refused with a message.
- Chaos Guardian respawn: an island grid point needs a real island (End Stone around it), and an island DA never
  saw broken starts its cooldown the first time a ritual looks at it, so the cooldown can't be skipped.
- Rift: a channel's Compact Energy Cores follow reach, the cross-dimension rule and the pair's fee, like crystals
  (filling and drawing both pay it).
- Fixed: a Mob Grinder XP request for a huge number of levels could hang the server (now at most 10,000 levels, and
  the XP maths no longer loops).
- Fixed: Rift Crystals checked claims and wards on only about 1 in 20 crystals; now every crystal checks every 5 s.
- Fixed: a possible crash from Ward Crystal spawn checks during world generation.
- Performance: an idle Fusion Conductor rescans recipes every 5 s instead of every half second; Field Crystals skip
  block entities that take no OP and save only when their targets change.
- Frame rate: Field, Ward, Rift and Catalyst crystals, the Compact Energy Core and the Fusion Conductor build their
  models once and only turn them each frame. Past 40 blocks, Field Crystal and Fusion Conductor arcs, Conductor
  injector beams and Rift beams are not drawn; past 32 blocks, the Compact Core's swirl shell; past 64 blocks, the
  Crystal Network Monitor's model (its overlay still reaches 160).
- Crystal Network Monitor overlay: a very big network draws its 4,000 lines nearest you (with a note saying so) instead of
  all of them; the moving dashes no longer copy every line each frame.
- Rift: only a block's owner or their team (or an op) can move it to another channel; channel managers keep its
  settings and the remote on/off. A Drake crystal's chunk-load switch is refused with a message (its buffer can't
  pay). Channels list at most 256 roles. Power fed through the Rift API follows reach and pays fees.
- Privacy: Crystal Network Monitor positions and the overlay, Rift Charger card holders and the Rift flow graph are shown only
  to the owner, their team or an op; others see status and counts.
- Ward Crystal: chunks another team claims leave the ward within 30 s; a ward that stays down or off for 10 minutes
  lets its own chunk unload.
- Screens: refreshes are rate-limited per player (the Ward map to once every 2 s).
- Fixed: a channel manager could move another player's crystal; an admin's ownership transfer recorded the old
  owner under the admin's name; breaking a crystal sent a "member offline" alert; a crystal could pass twice its rate
  in one tick when something drew from it; charge slots charged whole stacks; a channel's once-a-second pass could be
  skipped under load; the Ward option check accepted a bad flag.
- Performance: a starved Rift Magnet waits a second between channel draws; Rift charging skips players whose items
  are full for a second; the ward spawn check uses a type set; Rift member lookups no longer copy the member list.
- Fixed: a Field Crystal powering more than 32 machines showed no arcs; it now shows the 32 nearest.
- Pack installer: copying our quest chapters, setting `chaosIslandSeparation` and renaming old KubeJS scripts now
  needs `packInstaller = true` in `config/draconicascension-startup.toml` (our pack ships it; older pack instances get
  it written once).
- Compact Generator and Mob Grinder have an owner: only the owner, their team or an op change their settings,
  filter or redstone switch, or take and store grinder XP.
- Celestial Manipulator: weather lock and time speed changes are always announced and logged; the cooldown starts
  when a run starts and survives a restart.
- Pedestal: closing a loading portal refunds its OP (also across a chunk unload); held-open portals re-check their
  landing; claims and wards are checked where you land; powered gear is never put in the capacitor slot; 500 points
  by default; a broken pedestal's list is forgotten after 90 days.
- Wrench pick-up skips unbreakable and out-of-reach blocks and keeps the Fusion Conductor's stored OP.
- Soulbound: pieces come back at once when another mod cancels the death late; one unreadable saved piece no longer
  loses the rest.
- Fixed: a stacked fuel's container item was lost in the Compact Generator; Retrogen re-read a broken KubeJS file
  every tick; bad retrogen markers could throw; point pictures could stop being taken; logging out kept other
  worlds' Catalyst, Field Crystal, Rift beam and tablet data; bad screen data from the server could throw.
- Performance: Jade's Summoning Crystal status is cached for a second per island.

## [1.7.4] - 2026-12-03

- Quests for the 1.7 features in the Draconic Ascension chapter's tier columns: Compact Generator, Pedestal,
  Tablet, Scythe, Celestial Manipulator and Mob Grinder tiers, Drake gear (with a "Drake to Wyvern" step), the
  Chaos Summoning Crystal and the Chaos Feeder.
- Jade on the Chaos Summoning Crystal: ritual state (ready, charging, cooldown) and crystals found (n / 4).
- The Drake bow's inventory icon animates while it is drawn.
- Players see the server's numbers for the pedestal, tablet and Chaos Crop in tooltips and Jade.
- New tooltip lines on Chaos Seeds and Chaos Essence; Patchouli fusion pages for the pedestal and tablet tiers.
- Performance: past 24 blocks a pedestal draws only its orb and beams; AgriTech planters growing Chaos Seeds save
  only when their state changes.

## [1.7.3] - 2026-12-02

- Chaos Crop is now craftable by default (needs Mystical Agriculture; the seeds and crux need Mystical Agradditions, the
  feeder AgriTech Evolved). New quest in the Chaotic column. A server with an existing
  `config/draconicascension-common.toml` sets `chaosCrop = true` in `[features]` and runs `/reload`.
- Fixed: an AgriTech planter growing Chaos Seeds without power no longer shows its stage creeping up.
- The Chaos Crux tooltip now explains the planter use (soil slot, with a Chaos Feeder next to the planter).

## [1.7.2] - 2026-12-02

- Drake gear is held as Draconic's 3D models again (with the Drake glow); new Drake-blue inventory icons made from
  Draconic's own Wyvern icons.
- Scythes: new "Rift Edge" look for all four tiers: crescent blade, tier gem and handle wraps, shimmering rift runes,
  and a thicker held model whose runes glow in the dark.
- Now craftable by default: Advanced Dislocator Pedestal, Draconic Tablet, Mob Grinder tiers, Compact Generator,
  Celestial Manipulator tiers, Chaos Summoning Crystal, Drake gear and Scythes. A server that already has
  `config/draconicascension-common.toml` keeps the values written in it: set these keys to `true` in `[features]`
  and run `/reload`. Looting modules, Injector Upgrade Kits, Soulbound, Chaos Crop and the Sensor stay off.

## [1.7.1] - 2026-12-02

- Fixed: the Mob Grinder, Compact Generator and Celestial Manipulator showed at full block size when held.
- Hover text for the Core Monitor and the Chaos Summoning Crystal.
- A beaten Chaos Island's crystal broken by an explosion now starts the island's cooldown too.
- Advanced Dislocator Pedestal: an Open all button next to Close all.
- Screens: cut-off or overlapping text fixed on the Mob Grinder, Rift Charger, Rift Crystal (Extras), Ward Crystal
  (Wards), the Pedestal and Tablet quick wheels, the Tablet header and a few smaller spots.
- Matching Draconic Evolution fork build `3.1.4-unofficial-1.42`: Draconic Evolution's own Dislocator portal is an
  animated, glowing purple swirl instead of black. 1.41 still works with DA 1.7.1; only the portal look differs.

## [1.7.0] - 2026-11-30

1.6.0 was never tagged, so everything since 1.5.0 is in this release.

- Drake rename, Injector Upgrade Kits and Soulbound module (details below).
- Draconic Ascension quest chapter and a tier ladder guide page (Drake → Wyvern → Draconic → Chaotic).
- Chaos Guardian respawn: four Chaos Summoning Crystals around a beaten Chaos Island bring its Guardian back. Needs the
  matching Draconic Evolution fork build, `3.1.4-unofficial-1.41` (per-Guardian shield cap).
- Compact Generator (Drake, Wyvern, Draconic, Chaotic): a fuel generator stronger than Draconic's own; the lower two
  burn items, the upper two burn lava or other fluid fuels.
- Chaos crop (needs Mystical Agriculture): grow Chaos Shards from Chaos Seeds on a powered Chaos Crux instead of
  fighting the Chaos Guardian.
- Drake gear: a pickaxe, sword, bow and chestpiece between Netherite and Wyvern, fused from Netherite gear, with a
  small module grid.
- Scythe (Drake to Chaotic): a modular weapon that hits every mob in an arc in front of you, plus scythe-only
  Looting modules.
- Draconic Sensor (Drake to Chaotic): gives a redstone signal from weather, time, nearby mobs and players, items,
  Wards and stored energy; the Chaotic one can send it over a Rift channel.
- Celestial Manipulator tiers (Wyvern, Draconic, Chaotic): redstone modes, weather lock, multi-day skips and day speed.
- Mob Grinder tiers (Wyvern, Draconic, Chaotic): bigger kill zone, more Looting, faster kills and an XP tank.
- Advanced Dislocator Pedestal (Drake to Chaotic): walk-through portals to saved points on a circle around it, with a
  full screen and a quick radial wheel.
- Draconic Tablet (Drake to Chaotic): a handheld pedestal that opens a portal in front of you, with hotkeys and sync
  with a pedestal.
- Portal snapshots: each saved point gets a picture of its far side, shown on the open portal, in the wheel and on the
  Points page.
- **Basic is now Drake.** The lowest tier of every Draconic Ascension block is called Drake (ladder Drake → Wyvern →
  Draconic → Chaotic): ids `drake_field_crystal`, `drake_ward_crystal`, `drake_rift_crystal`, `drake_rift_charger`,
  `drake_solar_crystal`, lang keys, config keys (`fieldCrystal.drakeMaxRadius`, the `[drake]` sections: old `basic`
  config values reset to the defaults) and textures. Old `basic_*` ids (and `rift_gate`, and `evotweaks:basic_field_crystal`)
  still load as the new blocks and items through registry aliases; one rename table drives them all
  (`Renames.java`). Our Draconic Evolution fork (branch `drake-lang`) shows DE's own Basic crystals and the Draconium
  Fusion Crafting Injector as Drake too (display only, DE ids unchanged).
- **Injector Upgrade Kits.** Wyvern / Draconic / Chaotic kit: right-click a Fusion Crafting Injector of the tier just
  below to swap it in place for the next tier (facing, item and single item / stack mode kept; refused while its core is
  crafting). Fusion recipes: Draconic's own injector step, with a Draconium / Wyvern / Draconic core as the catalyst.
  Guide page under Fusion Crafting.
- **Soulbound module.** `item_wyvern_soulbound`, a 1x1 Wyvern-tier module for any module grid (one per piece). On death
  the piece is taken out before drops and graveless's grave, kept on the player and put back on respawn; costs
  `opPerTrigger` OP (default 4M) from the piece, or it drops if it can't pay (`keepWithoutPower` to keep it anyway).
  Server config `draconicascension-soulbound.toml`. Guide page under Equipment.

## [1.5.0] - 2026-11-29

- Solar Crystal: 4 tiers, sun-tracking gimbal with a cored crystal, sends power to linked relays then its
  output faces, capacitor slot multiplies the buffer, sky dial with sunset countdown. Config: `draconicascension-solar.toml`.

## [1.4.0] - 2026-11-29

- Rift: wireless power channels, Rift Charger (4 tiers) and Link Cards, Rift Meter with alarm, Rift Magnet, Compact Energy Core, Field Crystal Oxygen and Food toggles, ComputerCraft methods. Design: `docs/RIFT-DESIGN.md`.

## [1.3.0]

- Ward Crystal: map zoom / pan, no double warding (`allowOverlap`), other crystals on the map and in the hover
  panel, Locate, Wards page, settings kept on the item and through the fusion upgrade, Copy / Paste / Reset.

## Notes from the old README

These two notes stood under the README's changelog; they describe the mod as it was at 1.8.x.

The Fusion Conductor and Core Monitor switches and the Conductor tier settings live in Draconic's own config
(`config/brandon3055/DraconicEvolution.cfg`, sections Extras and Fusion Conductor).

**Old worlds:** these blocks used to live in our Evo Tweaks mod (`evotweaks:`) and in the Draconic fork
(`draconicevolution:fusion_conductor`, `draconicevolution:core_monitor`). Registry aliases load the old ids as the new
ones, so placed blocks, their settings and items keep working.
