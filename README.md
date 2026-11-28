# Draconic Ascension

**An unofficial add-on for [Draconic Evolution](https://github.com/Draconic-Inc/Draconic-Evolution)**, made for our
FTB Evolution 2 server (Minecraft 26.1.2, NeoForge 26.1.2). Not affiliated with or endorsed by the Draconic Evolution
authors. Please don't report problems with this add-on to them.

It needs our Draconic Evolution 26.1.2 port with the hooks this add-on uses:
**[restjack/Draconic-Evolution](https://github.com/restjack/Draconic-Evolution)** (branch `eli/upstream-fixes`,
`unofficial-1.38` or newer), plus Brandon's Core and CodeChicken Lib builds that match it.

## What it adds

| Feature | What it does |
|---|---|
| **Field Crystals** (4 tiers) | One crystal powers every energy machine in a box around it, fed from Draconic's energy crystal network. Screen to set the box, mode, redstone, which machines get power |
| **Ward Crystals** (4 tiers) | Protect chunks you pick on a map (FTB Chunks style): block hostile / passive / chosen mobs from spawning, keep endermen and shulkers from teleporting out or in, stop mob griefing and creeper / ghast / wither block damage, optional paid chunk loading (off by default). Paid per chunk from the crystal network, 30 s grace buffer. Bosses, spawners, eggs, breeding, commands, tamed and named mobs untouched. Every number in `config/draconicascension-common.toml`, section `wardCrystal` |
| **Crystal Catalyst** | Overview of a whole Draconic energy network: links, flow, alerts, a world overlay |
| **Fusion Conductor** | Sits on a Fusion Crafting Core and automates it: auto-craft, push output, recipe lock (JEI "+"), batch count, capacitor speed tiers, redstone modes, CC: Tweaked peripheral, Jade lines |
| **Core Monitor** | Wall screen (1x1 up to 4x4) for a Draconic energy core: live numbers, graphs, alerts, I/O limits, reserve, redstone output, CC: Tweaked peripheral |
| **Rift** (Gate + 3 tiers + Creative) | Wireless OP over long distances on channels (private / team / public), across dimensions at Chaotic. Fee per transfer, roles, keys, relays, cells, meters, alarms, load balancing, links into Draconic crystal networks. See [Rift](#rift-da-140-wireless-power-over-channels) |
| **Rift Charger** + Binding Cards | Charges bound players' armour, tools and Curios from a Rift channel, with backup chargers and a per-player charging page; also a Rift Link armour module |
| **Rift Magnet** (3 tiers) | Pulls items and XP into its buffer, with filters, XP tank and side output; runs on channel or cable power |
| **Compact Energy Core** (3 tiers) | One-block energy store for the mid game |
| **Wrench pick-up** | Sneak + right-click any Draconic Ascension block with a wrench (any item in `#c:tools/wrench`: Pipez, Powah, AE2, RFTools, Refined Storage... wrenches) to put it straight into your inventory, settings and stored energy kept |
| Draconic quest chapter | FTB Quests chapter for Draconic Evolution, copied into `config/ftbquests/` at start |
| Draconium retrogen | Adds Draconium ore to chunks generated before Draconic Evolution was installed (once per chunk) |
| Recipe fixes | Mystical Agriculture Draconium ore infusion; Draconium ore in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech; switch `crusherOreRecipes` in `config/draconicascension-common.toml`) |
| Enchantments | Lets Draconic tools and armour take a chosen set of vanilla enchantments |
| Chaos Island spacing | Sets Draconic's `chaosIslandSeparation` to 2000 (fits our End world border) |

### Ward Crystal

- **Map:** paint chunks to ward (and, with the anchor toggle, to keep loaded); right-click erases, Fill reach, Clear.
  Mouse wheel zooms 1x / 2x / 3x around the cursor; middle-drag or the arrow keys move a zoomed map; a corner label and a
  mini outline show where you are; the magnifier button resets the zoom.
- **No double warding:** a chunk another crystal already wards can't be painted (config `allowOverlap`, default
  `false`). Overlaps that already exist in a world stay and are counted on the Wards page.
- **Other crystals:** your team's crystals show as violet diamonds on the map (an edge arrow when off the view); hovering a
  chunk names the crystal covering it (tier, position, owner, running or not). Other teams' wards only show as "Another
  team's ward": no position, owner, marker or Locate.
- **Locate:** outlines a crystal in the world for 30 s, visible through walls (map button, or a row on the Wards page).
- **Wards page:** your team's crystals in this dimension (loaded ones): position, tier, chunks, OP/t, status, totals and an
  overlap count. Copy / Paste settings between your team's crystals ("Include chunk pattern" toggle, off by default;
  the pattern is shifted, trimmed to reach / budget and skips other crystals' chunks), and Reset.
- **Settings travel with the crystal:** a broken crystal keeps its settings on the item (tooltip "Configured: ..."); placed
  again, everything comes back with the pattern re-applied around the new spot (you're told what was skipped). The fusion
  upgrade to the next tier keeps them too. Shift + right-click with an empty hand resets a crystal (owner / team only).
- Placing a crystal in a chunk another crystal wards tells you which one.

Quick test: two crystals side by side, try to paint into the other's area (refused, named); zoom and pan the Chaotic map;
hover the other crystal's chunks and Locate it; break a configured crystal, check the tooltip, place it elsewhere; upgrade
one by fusion and place it; Copy on one, Paste (with and without pattern) on another; shift + right-click to reset; a
second team's crystal shows no position.

## Rift (DA 1.4.0): wireless power over channels

Rift moves OP over long distances on **channels**. A channel belongs to a player or a team and lives on the server, not in a block. Every block on it is listed on its **Network** page.

### Blocks and items

| Block / item | What it does |
|---|---|
| **Rift Gate** | The cheap way in: 4k OP/t, 500 blocks, same dimension. Crafted. |
| **Wyvern / Draconic / Chaotic Rift Crystal** | 256k / 8M / 128M OP/t. Reach: 2,000 blocks / the whole dimension / anywhere. Only Chaotic crosses dimensions by itself. Made by Fusion: Gate → Wyvern → Draconic → Chaotic. Settings carry over. |
| **Creative Rift Crystal** | Unlimited power, no fee. For pack makers and testing. |
| **Rift Relay** | While online, cuts the long-distance and cross-dimension part of the channel's fee by 25%. Up to 3 relays count. |
| **Rift Cell** | The channel's own store (256M OP each). Spare power fills it, and outputs draw from it when the inputs stop. It keeps its energy when broken. |
| **Rift Alarm** | Rings a bell and gives a redstone signal when the store is low, a member is offline, or the channel has no source. |
| **Rift Meter** | Shows the channel's flow, store and members. A comparator reads the value you pick. |
| **Rift Dimensional Upgrade** | Right-click a Gate, Wyvern or Draconic crystal so it can cross dimensions, at a higher fee. |
| **Rift Keystone / Rift Key** | Issue a Key from a public channel's page. Whoever right-clicks the Key joins the channel. Revoke turns every Key off. |
| **Rift Binder** | A Crystal Binder that also opens a Rift crystal's network page from anywhere. |

### How it works

- **Mode.** Input sends into the channel, Output takes from it, and Send + Receive does both. Send + Receive sends what is above half its buffer and fills up to half, so two of them never ping-pong.
- **Power in and out.** Link a crystal into a Draconic crystal network with the Crystal Binder, like a relay crystal. Or set each side to Push, Pull or Off. Cables only connect on push and pull sides.
- **Permission check.** An input crystal refuses a Draconic network that draws from blocks in another team's FTB claim.
- **Fee.** About 2% next door, plus 0.5% per 1000 blocks up to 6%, and 8% across dimensions (x1.5 with the upgrade). Server config can switch to a flat OP per tick instead. Fees are spent, so a loop of crystals always loses power.
- **Balancing.** Each channel picks Priority, Round-robin, Fill evenly or Lowest % first. An Overflow output only gets what is left. Several inputs are drained evenly.
- **Visibility and roles.** Visibility is Private, Team or Public. Roles are Owner, Manager, Member, Send only, Receive only and Viewer.
- **Teams.** Teams come from FTB Teams if installed, else your vanilla scoreboard team, else `/rift party`. If a player leaves a team, their crystals stop and keep their settings.
- **Settings follow the crystal.** Breaking or Fusion-upgrading a crystal keeps its settings. Placed again, it rejoins its channel. Copy, Paste and Reset are on the Extras page; Shift-right-click with an empty hand also resets.
- **Extras.**
  - **Surge**: x2 rate for 10 s at +4% fee, then a 60 s cooldown.
  - **Chunk loading**: keeps the crystal's own chunk loaded for 5k OP/t. It is free where a Ward Crystal already loads that chunk.
  - **Sky beam**: shown in the channel colour, brighter with more flow.
  - **Energy Core**: a core or pylon next to the crystal follows Reserve (only send while the core is above X%) and Emergency (only fill it below Y%).
- **Wireless redstone.** A crystal can send its redstone signal over the channel or give out the channel's signal.
- **Comparators.** Every Rift block has redstone control (ignore / with signal / without) and a comparator output.
- **Alerts.** You get a chat line when an output runs dry, a member goes offline, the channel loses its source, or someone joins. Each player can mute each type on the Extras page.
- **Safety.** The engine handles one record per channel per tick, has a work limit per tick, and puts idle channels to sleep. An unloaded crystal is offline, and its power stays in it. A failed delivery goes back to the source. Saved data has a version number.

### Commands

- `/rift stats` (admin): server load per channel.
- `/rift list`, `/rift inspect <channel>` (admin).
- `/rift set <channel> owner|visibility|name|delete` (admin).
- `/rift party create|add|leave|list`: the built-in team list, used only without FTB Teams or a scoreboard team.

### For pack makers and other mods

- `dev.restjack.draconicascension.rift.api.RiftApi.channels()` lets other mods draw, feed, view and list channels and read their signal or history.
- Events are posted on the NeoForge bus (`RiftEvent$ChannelCreated`, `$ChannelRemoved`, `$Membership`, `$CrystalState`, `$Flow`, `$ChannelLow`, `$Signal`). In KubeJS:
  `NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => ...)`.

Every number is in `config/draconicascension-rift.toml`. The guide pages are in the Draconic guide under Energy Transport, and the "?" button on every Rift screen opens them.

## Rift charging (DA 1.4.0)

Wireless charging for players, on top of the Rift channel system. Every number below is a starting value in the
**server config** `world/serverconfig/draconicascension-rift-charging.toml`.

### Rift Charger

A block in three tiers. It charges the players whose **Binding Card** is inside it.

| Tier | Reach | Dimensions | Card slots | Per card | Total |
|---|---|---|---|---|---|
| Wyvern | 32 blocks | Same | 2 | 64k OP/t | 128k OP/t |
| Draconic | Whole dimension | Same | 6 | 1M OP/t | 4M OP/t |
| Chaotic | Anywhere | Any, with a Dimensional card | 12 | 16M OP/t | 64M OP/t |

- **Power:** cables next to it, a battery or capacitor in its **battery slot**, or a **Rift channel** it draws from
  (picked in its screen). Its **charge slot** charges any item put in it.
- **Cost:** a charging fee (10%) on power from its own buffer; power drawn live from a channel pays the channel's own
  fee instead, never both. Plus a small upkeep (64 OP/t) per active card, even when nothing needs power.
- **Owner controls:** which cards it accepts (only mine / my team / anyone), whether Dimensional cards are allowed, a
  rate limit per card, a player priority per card (who is served first when it runs short), a name, and
  "show location to bound players".
- **Highlight** button outlines the charger in the world for 30 s.
- Crafted with fusion (Wyvern from a Wyvern Wireless Crystal; each tier upgrades the one below). Breaking it keeps its
  settings on the item, and the fusion upgrade carries them over. Cards and slot items drop.
- Others can't open your charger, but they can **put their own bound card in** (right-click the charger with it) and
  **take theirs back** (sneak + right-click with an empty hand), if you accept their cards.

### Binding Cards

- **Right-click** a blank card to bind it to yourself. **Right-click another player** with it to ask them: they get an
  [Accept] / [Decline] message in chat.
- **Local** cards work within the charger's reach. **Dimensional** cards (fusion from a Local card) also work from
  other dimensions in a Chaotic charger, for an extra 15% fee.
- **Copies:** craft a bound card with blank cards of the same kind; you get that many copies and keep the original.
  All copies share one hidden code.
- **Revoke all my cards** (charging page) turns off every card and copy bound to you so far.

### Backup power

One card can sit in several chargers. Each card slot is **Primary** or **Backup** with a priority number. Once a tick
the server picks the best online Primary that has power; Backups only cover what is missing when the Primary is
offline, empty or can't keep up. Only the charger that actually sends power pays the fee.
You get a chat message when charging switches to a backup ("Charging switched to backup (Nether base)") and back; the
charger's owner is told too when it is someone else.

### Charging page (key K)

- Turn groups on or off: Armor, Curios, Offhand, Hotbar, Main inventory.
- **Pin** slots: click slots in the grid; with pins set, only pinned slots charge.
- **Charging order:** armor first, Curios first, held items first, or inventory first.
- **Only charge below X%**, **skip batteries and capacitors** (on by default; a server can force it on), **pause all**.
- **Charger list:** every charger holding your card with its state (Active / Standby / Offline / No power / Too far /
  Revoked / Refused), which one charges you now, Primary / Backup and priority (click to change), and a **Locate** eye.
  You see where a charger is only if you own it, share its team, or its owner allows it; otherwise just its dimension.

### Rift Link module

A Draconic chestpiece module (Wyvern, Draconic, Chaotic) that charges you straight from a Rift channel, with no
charger or card. Pick the channel on the charging page. Wyvern works within 256 blocks of the channel's nearest
crystal, Draconic anywhere in a dimension the channel has a crystal in, Chaotic from any dimension. Higher tiers
deliver more (32k / 512k / 8M OP/t) for a lower overhead (20% / 12% / 6%), plus a small upkeep while linked.
Chargers come first; the module covers what they can't.

### Curios

Optional. With Curios installed, Curios slots can be charged and pinned, and a Rift Link chestpiece worn in a Curios
slot counts.

## Gadgets (DA 1.4.0)

### Compact Energy Core

A one-block energy store for the mid game: no stabilizers, no multiblock. Three tiers, each holding less than the Draconic
Energy Core one step up.

| Tier | Stores | In / out per tick |
|---|---|---|
| Wyvern | 64M OP | 512k OP/t |
| Draconic | 1G OP | 4M OP/t |
| Chaotic | 16G OP | 32M OP/t |

- Right-click for its screen: energy, flow in and out, time to full or empty, and the six faces laid out as a net. Each
  face is **Input** (takes power), **Output** (pushes power into the block there) or **Off**. "All faces" buttons and a
  redstone mode for the outputs (Ignore / with signal / without signal).
- Works with OP and FE cables, Draconic crystals and anything that reads energy. Comparator output follows how full it is.
- Breaking it keeps the energy and the face settings on the item. Fusion-upgrading (lower tier as the catalyst) keeps both.
- Recipes (Fusion): Wyvern from a Draconic Energy Core block with Wyvern cores, Wyvern energy cores and Draconium blocks;
  Draconic and Chaotic upgrade the tier below with Awakened / Chaotic parts.

### Rift Magnet

Pulls dropped items and XP orbs from a cube around it into an 18-slot buffer and an XP tank.

| Tier | Range | XP tank |
|---|---|---|
| Wyvern | 8 blocks | 50,000 points |
| Draconic | 16 blocks | 250,000 points |
| Chaotic | 32 blocks | 1,500,000 points |

- **Power:** a small upkeep every tick while on (more for a bigger area), plus OP for every item and XP point. It takes power
  from a cable on any face, or from a **Rift channel** picked on its screen (you see the channels you may draw from).
- **Range slider** to shrink the area, **Show area** to see the box.
- **Filter:** off, allow list or deny list. Type an item id (`minecraft:cobblestone`), a whole mod (`@create`) or an item
  tag (`#c:ores`), or add the item in your hand (shift: its mod). Up to 32 entries.
- **XP:** stored in the tank. *Take all* or *Take one level* from the screen; pumps and pipes can pull it as liquid XP
  (20 mB per point) when a mod adds a fluid in the `c:experience` tag.
- **Output:** turn on *Push* for any face and the buffer goes into the chest or pipe there; hoppers and pipes may also
  pull from it. *Take the buffer* moves it into your inventory.
- Leaves alone items a player threw in the last 3 seconds, so you can drop things next to it.
- **Respect claims and wards** (on by default): skips other teams' FTB Chunks claims and active Ward Crystals.
- Redstone mode, comparator output (buffer fill), and a "buffer full" warning in the status box and in Jade.
- Only the owner's team (or an operator) can change it. Breaking it keeps settings, XP and energy on the item; the buffer
  drops. The fusion upgrade keeps everything.

### Field Crystal: Oxygen and Food

Two more toggles on the Field Crystal screen. Both help players standing inside the crystal's area and are paid from its
buffer.

- **Oxygen:** keeps every player's air full (under water, or in a dimension that uses the air bar). 2,000 OP per tick for
  each player who is short of air.
- **Food:** feeds hungry players once a second from food stored in the crystal. Fill it by right-clicking the crystal with
  food or by piping / hoppering food into it (food that leaves a bowl or bottle is refused). 20,000 OP per food point.
  The store holds 640 points per tier (Basic 640 .. Chaotic 2,560).

### ComputerCraft

With CC: Tweaked installed:

- `rift_magnet`: `getState`, `isEnabled`/`setEnabled`, `getRange`/`setRange`/`getMaxRange`, `getEnergy`,
  `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getBuffer`, `getStats`, `getFilterMode`/`setFilterMode`, `getFilter`,
  `addFilter`/`removeFilter`, and Rift channels as the magnet's owner sees them: `getChannel`, `listChannels`,
  `getChannelInfo(id)`, `setChannel(id or nil)`.
- `compact_energy_core`: `getEnergy`, `getEnergyCapacity`, `getInputRate`, `getOutputRate`, `getMaxRate`, `getTier`,
  `getSides`, `setSide(face, "input"|"output"|"off")`.

### Config

All numbers above live in `config/draconicascension-gadgets.toml` (capacities and rates, magnet ranges, tanks, upkeep and
per-item / per-XP costs, throw delay, pull interval, whether "respect claims" is allowed, Oxygen and Food costs and buffer,
and switches to turn Oxygen or Food off).

## Changelog

- **1.4.0** Rift: wireless power channels, Rift Charger and Binding Cards, Rift Link module, Rift Magnet, Compact Energy Core, Field Crystal Oxygen and Food toggles, ComputerCraft methods. Design: `docs/RIFT-DESIGN.md`.
- **1.3.0** Ward Crystal: map zoom / pan, no double warding (`allowOverlap`), other crystals on the map and in the hover
  panel, Locate, Wards page, settings kept on the item and through the fusion upgrade, Copy / Paste / Reset.

The Fusion Conductor and Core Monitor switches and the Conductor tier settings live in Draconic's own config
(`config/brandon3055/DraconicEvolution.cfg`, sections Extras and Fusion Conductor).

**Old worlds:** these blocks used to live in our Evo Tweaks mod (`evotweaks:`) and in the Draconic fork
(`draconicevolution:fusion_conductor`, `draconicevolution:core_monitor`). Registry aliases load the old ids as the new
ones, so placed blocks, their settings and items keep working.

## Pictures

**Core Monitor** on a 4x4 wall, watching a charging Tier 2 energy core:

![Core Monitor, 4x4 screen](.github/readme/core_monitor_4x4.webp)

Smaller screens fit the space they have (2x2 and 3x1 here):

![Core Monitor, 2x2 screen](.github/readme/core_monitor_2x2.webp)

![Core Monitor, 3x1 screen](.github/readme/core_monitor_3x1.webp)

Settings window, Stats tab (live net flow, 5 min / 1 h / 24 h):

![Core Monitor settings, Stats tab](.github/readme/core_monitor_settings.webp)

## Install

Server **and** every player: put the jar in `mods/` next to the Draconic Evolution fork, Brandon's Core and
CodeChicken Lib. Optional: JEI, Jade, CC: Tweaked, FTB Quests, Mystical Agriculture.

There are no release downloads. Build it yourself:

```
gradlew build
```

The build compiles against other mods' jars that are not in this repo: put the Draconic Evolution fork, Brandon's
Core, CodeChicken Lib, Quack, JEI, Jade and CC: Tweaked jars in `libs/` first (Java 25).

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
