# Draconic Ascension

**An unofficial add-on for [Draconic Evolution](https://github.com/Draconic-Inc/Draconic-Evolution)**, made for our
FTB Evolution 2 server (Minecraft 26.1.2, NeoForge 26.1.2). Not affiliated with or endorsed by the Draconic Evolution
authors. Please don't report problems with this add-on to them.

It needs our Draconic Evolution 26.1.2 port with the hooks this add-on uses:
**[restjack/Draconic-Evolution](https://github.com/restjack/Draconic-Evolution)** (branch `release/1.8.0`,
`unofficial-1.43` or newer), plus Brandon's Core and CodeChicken Lib builds that match it (sources:
[restjack/BrandonsCore](https://github.com/restjack/BrandonsCore), [restjack/CodeChickenLib](https://github.com/restjack/CodeChickenLib/tree/port/26.1.2-restjack)).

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

> **Status 2026-11-29:** branch `drake-rename-kit-soulbound` adds the Drake rename, Injector Upgrade Kits and the
> Soulbound module. Written without a build: not compiled or tested yet. See [Handoff](#handoff-branch-drake-rename-kit-soulbound-2026-11-29).

More in [Pictures](#pictures). Every block in 3D, with its screens: **[the wiki](https://restjack.github.io/Draconic-Ascension/)**.

## What it adds

| Feature | What it does |
|---|---|
| **Field Crystals** (4 tiers) | One crystal powers every energy machine in a box around it, fed from Draconic's energy crystal network. Screen to set the box, mode, redstone, which machines get power<br><br><img src=".github/readme/anim/field-crystal.webp" width="300" alt="Field Crystals"> <img src=".github/readme/field_crystal_screen.webp" width="300" alt="Field Crystals screen"> |
| **Ward Crystals** (4 tiers) | Protect chunks you pick on a map (FTB Chunks style): block hostile / passive / chosen mobs from spawning, keep endermen and shulkers from teleporting out or in, stop mob griefing and creeper / ghast / wither block damage, optional paid chunk loading (off by default). Paid per chunk from the crystal network, 30 s grace buffer. Bosses, spawners, eggs, breeding, commands, tamed and named mobs untouched. Its Players page keeps players' air and food full in warded chunks. Every number in `config/draconicascension-common.toml`, section `wardCrystal`<br><br><img src=".github/readme/anim/ward-crystal.webp" width="300" alt="Ward Crystals"> <img src=".github/readme/ward_map.webp" width="300" alt="Ward Crystals screen"> |
| **Crystal Network Monitor** | Overview of a whole Draconic energy network: links, flow, alerts, a world overlay<br><br><img src=".github/readme/anim/crystal-catalyst.webp" width="300" alt="Crystal Network Monitor"> <img src=".github/readme/crystal_catalyst_screen.webp" width="300" alt="Crystal Network Monitor screen"> |
| **Fusion Conductor** | Sits on a Fusion Crafting Core and automates it: auto-craft, push output, recipe lock (JEI "+"), batch count, capacitor speed tiers, redstone modes, CC: Tweaked peripheral, Jade lines<br><br><img src=".github/readme/anim/fusion-conductor.webp" width="300" alt="Fusion Conductor"> <img src=".github/readme/fusion_conductor_screen.webp" width="300" alt="Fusion Conductor screen"> |
| **Monitor** | Wall screen (1x1 up to 4x4) for a Draconic energy core, a Compact Energy Core or a Rift channel: live numbers, graphs, alerts, I/O limits, reserve, redstone output, CC: Tweaked peripheral<br><br><img src=".github/readme/anim/core-monitor.webp" width="300" alt="Core Monitor"> <img src=".github/readme/core_monitor_settings.webp" width="300" alt="Core Monitor screen"> |
| **Rift** (Drake + 3 tiers + Creative) | Wireless OP over long distances on channels (private / team / public), across dimensions at Chaotic. Fee per transfer (lower for higher tiers), Owner / Manager / Member roles, a Meter with an alarm, load balancing, links into Draconic crystal networks. See [Rift](#rift-da-140-wireless-power-over-channels)<br><br><img src=".github/readme/anim/rift-crystal.webp" width="300" alt="Rift"> <img src=".github/readme/rift_screen_channel.webp" width="300" alt="Rift screen"> |
| **Rift Charger** (4 tiers) + Link Card | Charges players' armour, tools and Curios: on the pad, in an area, or anywhere with a paired Link Card; backup chargers and a per-player charging page<br><br><img src=".github/readme/anim/rift-charger.webp" width="300" alt="Rift Charger"> <img src=".github/readme/rift_charger_screen.webp" width="300" alt="Rift Charger screen"> |
| **Rift Magnet** (Drake, Wyvern, Draconic, Chaotic) | Pulls items and XP into its buffer, with filters, XP tank and side output; runs on channel or cable power<br><br><img src=".github/readme/anim/rift-magnet.webp" width="300" alt="Rift Magnet"> <img src=".github/readme/rift_magnet_screen.webp" width="300" alt="Rift Magnet screen"> |
| **Compact Energy Core** (4 tiers) | One-block energy store for the mid game, looks like a mini Draconic core; can be a Rift channel's storage<br><br><img src=".github/readme/anim/compact-core.webp" width="300" alt="Compact Energy Core"> <img src=".github/readme/compact_core_screen.webp" width="300" alt="Compact Energy Core screen"> |
| **Sensor** (Drake → Wyvern → Draconic → Chaotic) | Redstone from what it watches, no power: rain, thunder or a time window (Drake); mobs and players nearby, strength by count (Wyvern, up to 8 blocks); filters for players, mobs and items on the ground, a "Seen" list, comparator, Jade (Draconic, 32 blocks); a whole Ward (Chaotic, 64 blocks). Crafted from DE's Rain Sensor, then Entity Detectors by fusion. Config `[sensor]` in `draconicascension-server.toml` |
| **Injector Upgrade Kits** (Wyvern, Draconic, Chaotic) | Right-click a placed Draconic Fusion Crafting Injector to raise it one tier (Drake → Wyvern → Draconic → Chaotic) without breaking it: it keeps its facing, its item and its single item / stack mode. One kit per step, made by fusion from the same parts as Draconic's own injector upgrade plus a core |
| **Soulbound module** (Wyvern) | A Draconic Evolution module for Wyvern, Draconic and Chaotic gear: the piece it is in stays with you when you die and comes back in its slot on respawn (never on the ground or in a grave). Costs 4M OP from the piece each time (config `[soulbound]` in `draconicascension-server.toml`) |
| **Chaos Guardian respawn** | Fight a beaten Chaos Island again: place four Chaos Summoning Crystals (End Crystal + 2 Large Chaos Fragments + Awakened Draconium Ingot each) due north, east, south and west of where its Chaos Crystal stood. The crystal regrows and Draconic's fight resets; same reward as the first time. 24 h cooldown per island, optional harder repeat fights (+25% health and shield each, up to +100%, off by default). Config `[guardianRespawn]` in `draconicascension-server.toml`. Needs the fork's per-entity Guardian shield cap (branch `release/1.7.0`) |
| **Compact Generator** (Drake, Wyvern, Draconic, Chaotic) | Fuel generator above Draconic's own: 512 / 2,048 / 8,192 / 32,768 OP/t in Normal mode, five modes (Eco Plus to Performance Plus), gives power to the blocks on its Out sides (all six to start). Every tier burns items from four fuel slots; Draconic and Chaotic also burn fluids from a tank (lava, or pack fuels through the `draconicascension:fluid_fuels` data map). No charge slot. Fusion upgrade keeps settings, sides, tank and stored OP. Server config `[compactGenerator]` in `config/draconicascension-server.toml` (synced to players) |
| **Chaos crop** (needs Mystical Agriculture) | Grow Chaos Shards instead of farming the Chaos Guardian. Chaos Seeds (infusion: Prosperity Seed Base, 4 Large Chaos Fragments, 4 Insanium Essence) on farmland over a **Chaos Crux**; the crux grows the crop on its own timer for 256,000 OP/t (no power, no growth; accelerators, bone meal and Time in a Bottle do nothing). 9 Chaos Essence per harvest, 9 essence = 1 Small Chaos Fragment, 729 = 1 shard every 6 h per plant. With AgriTech Evolved, a planter with a crux as soil grows them too while a powered **Chaos Planter Feeder** sits next to it; modules and fertilizer can't speed it up or multiply it. Config `[chaosCrop]` in `draconicascension-common.toml` |
| **Drake gear** (pickaxe, sword, bow, chestpiece) | A tier between Netherite and Wyvern: fuse a Netherite pickaxe, sword or chestplate (or a bow) with a Draconium Core. Keeps its enchantments and gets a 2x2 grid for Draconium modules, 1M OP built in (chestpiece 2M). Fuse it on to Wyvern later, keeping enchantments, modules and OP. Stats in `[drakeGear]` of `draconicascension-server.toml` (server config) |
| **Scythe** (Drake, Wyvern, Draconic, Chaotic) + **Looting modules** | A Draconic modular weapon for swarms and mob farms: a full-strength hit also hits every mob in an arc in front of you (90° / 120° / 160° / 213°, 3 / 4 / 5.3 / 7.1 blocks). Leaves players, pets, villagers and named mobs alone by default. Fused from a Netherite Hoe and on up the tiers; Looting I-IV comes from scythe-only modules. Numbers in `[scythe]` of `draconicascension-server.toml` (server config) |
| **Celestial Manipulator tiers** (Wyvern, Draconic, Chaotic) | Fusion upgrades for Draconic's Celestial Manipulator, cheaper at each tier. Wyvern: redstone modes (pulse, signal strength picks the action, skip every night). Draconic: weather lock (holds clear, rain or storm while powered) and skips up to 7 days. Chaotic: time speed (the day runs 0x to 8x; day length only, no extra ticks) and skips up to 30 days. Who may use each tier is set in `[celestialManipulator]` of `config/draconicascension-server.toml` (server config, synced to players) (default: Draconic and Chaotic for the owner, their team and operators). Looks like a crystal pendant turning over the tier slab: slow when idle, fast during a skip, still while the weather lock holds, at the day speed while the time speed is set; the older ring and orb model is `look = "CLASSIC"` in `[celestialManipulator]` of `config/draconicascension-client.toml` (this computer only) |
| **Mob Grinder tiers** (Wyvern, Draconic, Chaotic) | Stronger versions of Draconic's Mob Grinder, each made by fusion from the one below: kill zone up to 11 / 15 / 21 blocks a side, Looting II / III / V on every kill (or the weapon's, if higher), up to 5 / 13.3 / 40 kills a second, XP tank of 50k / 250k / 1.5M points that pumps can drain as liquid XP. Same filter, weapon slot and drop push as Draconic's; Draconic's grinder's XP, filter and weapon carry into the Wyvern tier. Server config `[mobGrinder]` in `config/draconicascension-server.toml` (sent to players) |
| **Portal Pedestal** (Drake, Wyvern, Draconic, Chaotic; was Advanced Dislocator Pedestal) | Opens walk-through portals to saved points on a circle around it (1 / 4 / 8 / 10 portal spots, radius 3, each portal facing the pedestal; Draconic and Chaotic cross dimensions; a "One portal" mode for small rooms). Portals are thin glowing panes in a dark frame (a swirl while loading, then the far side's picture), lit at night; the orb on top is the power crystal and shows filling / low / not linked. Portals rise from the floor, stay open 10 s or held open while powered, and only let anyone through once the far side is loaded and checked (safe landing, no other team's claim or locked ward). 50,000 OP + 25 per block (x4 to another dimension), 10M OP buffer fed by cable, Crystal Binder link, Rift channel or the **Battery** slot. Points come from Dislocators (right-click the pedestal with one; an empty pedestal says so) and from your team's listed pedestals (two-way return portals). Redstone + comparator, CC: Tweaked peripheral, Jade. Fusion upgrade keeps points and settings. Right-click opens a **radial wheel** (pick a spot, Back, Close all; keys 1-0); sneak + right-click the full screen: Portals (ring view, drag a point onto a spot), Points (search, sort, favourites, item icons, 50 a page), Add points (tick a Dislocator's locations), Power (crystal and Rift input apart, Battery slot, 60 s graph), Settings (Settings and Permissions groups, incl. pets on/off). **Back** returns you to where you last left through a pedestal portal; **Locate** outlines a point for 30 s. **Pictures:** each point gets a picture of its far side, taken on your own computer when you first arrive there (only you see it); shown on the open portal, in the wheel's middle and on the Points page, darker at night, with **Refresh** (new one next visit), "old" / "moved" badges and a per-player **Show pictures** toggle. Config `[pedestal]` in `draconicascension-common.toml`; picture size and disk caps in `[pictures]` of the client's `draconicascension-client.toml` |
| **Portal Tablet** (Drake, Wyvern, Draconic, Chaotic; was Draconic Tablet / Dislocator Tablet) | A handheld pedestal: opens a walk-through portal **in front of you** (1x2, air only) to a saved point. Unlimited points; the tier sets how many are **active** (1 / 4 / 16 / all) and how many portals at once (1 / 1 / 2 / 3); Draconic and up cross dimensions and have **Recall home**; Chaotic has a 2x3 **party portal** your team can follow. Charge 2M / 8M / 32M / 128M OP (receive only), paid when the far side is ready; 15 s cooldown; same costs and rules as the pedestal. Screen: Points (✔ active, ★ favourite, ⌂ home, icons), Capture (save where you stand), Portal (Open, Back, Recall home, Party, open portals), Settings. **Hotkeys** while held or worn in a Curios charm slot: hold **`** for the quick wheel, **Alt+T** open, **Alt+B** Back, **Alt+H** Recall home (all in Controls). **Syncs with a pedestal** (shift + right-click it, or its Sync tablet button): both ways, deletions and renames spread. Curios is optional (soft, through Draconic's own Curios support). **Pictures** as on the pedestal (shared with synced points): Capture takes the new point's picture at once, **Retake picture** redoes the one you stand at. Config: the `[tablet]` section of `draconicascension-common.toml` |
| **Wrench pick-up** | Sneak + right-click any Draconic Ascension block with a wrench (any item in `#c:tools/wrench`: Pipez, Powah, AE2, RFTools, Refined Storage... wrenches) to put it straight into your inventory, settings and stored energy kept |
| Draconic quest chapter | FTB Quests chapter for Draconic Evolution, copied into `config/ftbquests/` at start (pack installer only, see below)<br><br><img src="src/main/resources/assets/draconicascension/textures/quests/draconic_evolution_title.png" width="320" alt="Draconic quest chapter"> |
| Draconic Ascension quest chapter | FTB Quests chapter that teaches the tier ladder (Drake → Wyvern → Draconic → Chaotic), one column per tier, each opened by that tier's core quest in the Draconic chapter; matching "The Tier Ladder" guide page under Fusion Crafting |
| Advancements | A Draconic Ascension advancement tab for players without FTB Quests: the four tier cores, first Rift Crystal, first Vault, first tablet, Guardian respawned, Chaos crop harvested. A milestone whose feature switch is off does not load |
| Draconium retrogen | Adds Draconium ore to chunks generated before Draconic Evolution was installed (once per chunk) |
| Recipe fixes | Mystical Agriculture Draconium ore infusion; Draconium ore in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech; switch `crusherOreRecipes` in `[features]` in `config/draconicascension-common.toml`) |
| **Feature switches** | Each feature's recipes have an on/off switch in the `[features]` section of `config/draconicascension-common.toml`. Features still being tested are off by default: their items stay registered and placed blocks keep working, but they can't be crafted and JEI doesn't show their recipes. Change a value and run `/reload`. Which features are on, and when one may go on: [`docs/FEATURES.md`](docs/FEATURES.md) |
| Enchantments | Lets Draconic tools and armour take a chosen set of vanilla enchantments |
| Chaos Island spacing | Sets Draconic's `chaosIslandSeparation` to 2000 (fits our End world border; pack installer only, see below) |

**Pack installer (1.8.0).** Copying our quest chapters into `config/ftbquests/`, setting `chaosIslandSeparation` to
2000 and renaming our old KubeJS scripts is for the Draconic Ascension pack only, and is **off** unless
`config/draconicascension-startup.toml` says `packInstaller = true`. On its own the mod leaves your quests, Draconic's
config and your scripts alone. Our pack ships that file in its config overrides:

```toml
packInstaller = true
```

An instance our pack set up before 1.8.0 (it has `config/draconicascension/backup/` or
`config/ftbquests/quests/chapters/draconic_ascension.json5`, and no startup file) gets the file written with `true` once,
so it keeps working until the pack ships the file. Delete those, or set the value to `false`, to turn it off.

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
- **Settings travel with the crystal:** a broken crystal keeps its settings on the item (tooltip "Saved settings: ..."); placed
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
| **Drake Rift Crystal** | The cheap way in: 4k OP/t, 500 blocks, same dimension. Crafted. (Called the Rift Gate in the first test builds; placed Gates turn into Drake crystals.) |
| **Wyvern / Draconic / Chaotic Rift Crystal** | 256k / 8M / 128M OP/t. Reach: 2,000 blocks / the whole dimension / anywhere. Only Chaotic crosses dimensions by itself. Made by Fusion: Drake → Wyvern → Draconic → Chaotic. Settings carry over. |
| **Creative Rift Crystal** | For pack makers and testing; no recipe. Its **Creative** page has a **Source / Void** switch. Source: unlimited power, no fee. Void: an energy trash can that destroys every OP it receives, as an output on its channel, from cables or blocks on its In sides (all of them by default), and from Draconic crystals linked to it; it also works without a channel. Its intake limit is a preset (1k to 1G OP/t, or Unlimited) or a typed value (`2.5M`, `10k`). The page shows intake now, the 10 s average, the peak and the total destroyed (both can be reset). The comparator reads the intake. (The Creative Rift Void Crystal became the Creative Rift Crystal in Void mode in #128; placed ones keep their settings.) |
| **Monitor on a channel** | The Monitor (it took over the Rift Meter) shows a channel's flow, store and members; a comparator reads the value you pick. Its alarm gives redstone, a bell and chat alerts when the store is low, a member is offline, no source is left, the flow drops below a set amount or someone joins. |
| **Compact Energy Core: Channel storage** | Switch it on in a core's screen and pick a channel: the core becomes that channel's store. Spare channel power fills it; Output crystals draw from it when no Input crystal is sending. |
| **Rift Dimensional Upgrade** | Right-click a Drake, Wyvern or Draconic crystal so it can cross dimensions, at a higher fee. |

### Look

Each crystal has a **portal ring** floating about a block above it, tilted and slowly turning: a Draconium rim around an End-portal starfield. While power moves, the starfield takes the channel colour and turns faster. When idle it is dim and slow. A beam drawn like Draconic's own crystal energy beam runs from the crystal into the centre of the ring and ends there. It is in the channel colour, brighter and wider with flow (8 steps). Thinner beams of the same kind link crystals on the same channel within 48 blocks. The **Sky beam** toggle on the Extras page turns off the crystal-to-ring beam, but the ring stays.

### How it works

- **Mode.** Input sends into the channel, Output takes from it, and Send + Receive does both. Send + Receive sends what is above half its buffer and fills up to half, so two of them never ping-pong.
- **Power in and out.** Link a crystal into a Draconic crystal network with the Crystal Binder, like a relay crystal (it takes as many links as a relay of its tier: 8 / 16 / 32 / 64). The Charger and Magnet also link straight to relay, wireless and I/O crystals (up to 4 links). Or set each side to Off, In (takes power from the block there) or Out (gives power to it) in the Sides picker. Cables only connect on In and Out sides.
- **Permission check.** An input crystal refuses a Draconic network that draws from blocks in another team's FTB claim.
- **Fee.** 2% next door, plus 0.5% per 1000 blocks up to 6%, and 8% across dimensions (x1.5 with the upgrade), then scaled by tier: Drake x1, Wyvern x0.75, Draconic x0.5, Chaotic x0.25, Creative free; a transfer pays the average of its two crystals. Server config can switch to a flat OP per tick instead. Fees are spent, so a loop of crystals always loses power.
- **Balancing.** Each channel picks Priority, Round-robin, Fill evenly or Lowest % first. An Overflow output only gets what is left. Several inputs are drained evenly.
- **Visibility and roles.** Visibility is Private (owner + allow list), Team or Public (anyone joins). Roles are Owner, Manager and Member; Blocked keeps one player off, even on a Team or Public channel.
- **Teams.** Teams come from FTB Teams if installed, else your vanilla scoreboard team, else `/rift party`. If a player leaves a team, their crystals stop and keep their settings.
- **Settings follow the crystal.** Breaking or Fusion-upgrading a crystal keeps its settings. Placed again, it rejoins its channel. Copy, Paste and Reset are on the Extras page; Shift-right-click with an empty hand also resets.
- **Extras.**
  - **Surge**: x2 rate for 10 s at +4% fee, then a 60 s cooldown.
  - **Chunk loading**: keeps the crystal's own chunk loaded for 5k OP/t. It is free where a Ward Crystal already loads that chunk.
  - **Sky beam**: the beam from the crystal into its portal ring, in the channel colour, brighter with more flow.
  - An Energy Core or pylon next to the crystal is filled and drawn freely, like any block on an In or Out side (the Reserve / Emergency limits were removed in #95).
- **Comparators.** Every Rift block has redstone control (ignore / with signal / without) and a comparator output.
- **Alerts.** A Monitor watching the channel rings, gives a redstone signal and sends chat alerts when a member goes offline, the source is lost or the store runs low. (The crystal's chat alerts were removed in #95; the Monitor's came with #96 and #107.)
- **Safety.** The engine handles one record per channel per tick, has a work limit per tick, and puts idle channels to sleep. An unloaded crystal is offline, and its power stays in it. A failed delivery goes back to the source. Saved data has a version number.

### Commands

`/rift help` lists the commands you may use. The full list, with the old forms that still work: [docs/ui/COMMANDS.md](docs/ui/COMMANDS.md).

- `/rift stats` (admin): server load per channel.
- `/rift list`, `/rift show <channel>` (admin).
- `/rift set <channel> owner|visibility|name`, `/rift delete <channel>` (admin).
- `/rift party create|invite|accept|leave|show`: the built-in team list, used only without FTB Teams or a scoreboard team. `invite` sends an invite, and the player joins with `/rift party accept <leader>` within 5 minutes.
- `/rift prune <channel>` (ops): removes members whose block is not loaded. Real blocks join again when their chunk loads.

### For pack makers and other mods

- `dev.restjack.draconicascension.rift.api.RiftApi.channels()` lets other mods draw, feed, view and list channels and read their history.
- Events are posted on the NeoForge bus (`RiftEvent$ChannelCreated`, `$ChannelRemoved`, `$Membership`, `$CrystalState`, `$Flow`, `$ChannelLow`). In KubeJS:
  `NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => ...)`.

Every number is in `[rift]` in `config/draconicascension-common.toml`. The guide pages are in the Draconic guide under Energy Transport, and the "?" button on every Rift screen opens them.

## Rift charging (DA 1.4.0)

Wireless charging for players, on top of the Rift channel system. Every number below is a starting value in the
**server config** `[riftCharging]` in `config/draconicascension-server.toml` (a copy in `<world>/serverconfig/` overrides it for that world).

### Rift Charger

A pad in four tiers. Each tier keeps what the tiers below it can do.

| Tier | Charges | Per player | Total | Link Cards |
|---|---|---|---|---|
| Drake | Players standing on the pad | 32k OP/t | 32k OP/t | - |
| Wyvern | + everyone allowed inside its area (box up to 8 blocks out) | 64k OP/t | 128k OP/t | - |
| Draconic | + players with a paired Link Card, whole dimension (area up to 16) | 1M OP/t | 4M OP/t | up to 8 |
| Chaotic | + players with a paired Link Card, any dimension (area up to 32) | 16M OP/t | 64M OP/t | up to 32 |

- **Built on DE's Energy Transfuser:** the Drake charger is crafted from one, and has its **four item slots**, each set
  to **charge** (the charger charges the item) or **discharge** (the item's power fills the charger). Pipes put items in
  and take them out when done.
- **Power:** linked Draconic crystals (Crystal Binder), cables next to it, items in its discharge slots, or a **Rift
  channel** it draws from (picked in its screen).
- **Cost:** the Rift channel fee rule (`feeModel = RIFT`): power from its own buffer pays one Rift hop from the charger
  to the player ("playerCharge" purpose, lower at higher tiers); power drawn live from a channel pays the channel's own
  fee; a player in another dimension (Chaotic) pays the cross-dimension hop. `feeModel = FLAT` brings back the old 10%
  (+15% across dimensions). Pad and area charging need no card and no upkeep. Each paired Link Card costs **upkeep**
  while its owner is online: 1,000 OP/t (Draconic), 4,000 OP/t (Chaotic).
- **Area** (Wyvern and up): radius and offset per axis like the Rift Magnet, copy / paste / reset. A new charger starts
  at 4 blocks out on every side. The area is outlined in the world while the screen is open; "Show area" keeps it shown.
- **Who it charges:** the owner picks only me / my team / anyone. That applies to the pad, the area and pairing.
- Crafted: Drake on a crafting table; Wyvern, Draconic and Chaotic by fusion, each upgrading the tier below. Breaking it
  keeps its settings on the item, and the fusion upgrade carries them over.

### Link Card

- Personal, like Powah's binding card: **right-click the air** to bind a blank card to yourself. A card bound to
  someone else only tells you whose it is.
- **Pair it:** right-click a Draconic or Chaotic charger with your card (a blank one binds to you first). The card stays
  in your inventory or a Curios slot and charges you while you carry it. Pairing at another charger moves it there.
- The tooltip shows who it belongs to and where it is paired.
- The charger's screen lists every paired card: owner, Charging / Ready / Not carried / Offline, OP/t in the last
  second, Primary / Backup and priority, and **Revoke** (that card must be paired again).

### Backup power

You can be charged by several chargers: pads and areas you stand in, plus the charger your card is paired at. Your
paired charger is your Primary; others act as Backups and only cover what is missing. Only the charger that actually
sends power pays the fee. You get a chat message when charging switches to a backup and back.

### Charging page (key K)

- Turn groups on or off: Armor, Curios, Offhand, Hotbar, Main inventory.
- **Pin** slots: click slots in the grid; with pins set, only pinned slots charge.
- **Charging order:** armor first, Curios first, held items first, or inventory first.
- **Only charge below X%**, **skip batteries and capacitors** (on by default; a server can force it on), **pause all**.
- **Charger list:** the chargers your cards are paired with and their state (Active / Standby / Offline / No power /
  Not carried / Refused), which one charges you now, and a **Locate** eye. You see where a charger is only if you own
  it, share its team, or its owner allows it; otherwise just its dimension.
- **Revoke all my cards** turns off every Link Card bound to you so far.

### Curios

Optional. With Curios installed, Curios slots can be charged and pinned, and a Link Card in a Curios slot counts. The Portal Tablet fits a charm slot (its hotkeys then work without holding it); without Curios it works held.

The old Binding Cards became Link Cards. The Rift Link chestpiece module was removed.

## Gadgets (DA 1.4.0)

### Compact Energy Core

A one-block energy store for the mid game: no stabilizers, no multiblock. Three tiers, each holding less than the Draconic
Energy Core one step up.

| Tier | Stores | In / out per tick |
|---|---|---|
| Wyvern | 64M OP | 512k OP/t |
| Draconic | 1G OP | 4M OP/t |
| Chaotic | 16G OP | 32M OP/t |

- Right-click for its screen: energy, flow in and out, time to full or empty, and its six sides in the Sides picker. Each
  side is **In** (takes power), **Out** (gives power to the block there) or **Off**. "Every side" buttons and a
  redstone mode for the Out sides (Ignore / with signal / without signal).
- Works with OP and FE cables, Draconic crystals and anything that reads energy. Comparator output follows how full it is.
- **Channel storage:** switch it on and pick a Rift channel; the core becomes that channel's store (spare channel power fills it,
  Output crystals draw from it when no Input crystal is sending). Power through its sides works at the same time.
- Looks like a mini Draconic Energy Core: the orb grows and brightens as it fills; 1 / 2 / 3 rings by tier.
- Breaking it keeps the energy, the side settings and the storage setting on the item. Fusion-upgrading (lower tier as the catalyst) keeps them.
- Recipes (Fusion): Wyvern from a Draconic Energy Core block with Wyvern cores, Wyvern energy cores and Draconium blocks;
  Draconic and Chaotic upgrade the tier below with Awakened / Chaotic parts.

### Rift Magnet

Pulls dropped items and XP orbs from a cube around it into an 18-slot buffer and an XP tank.

| Tier | Range | XP tank |
|---|---|---|
| Drake | 4 blocks | 10,000 points |
| Wyvern | 8 blocks | 50,000 points |
| Draconic | 16 blocks | 250,000 points |
| Chaotic | 32 blocks | 1,500,000 points |

- **Power:** a small upkeep every tick while on (more for a bigger area), plus OP for every item and XP point. It takes power
  from a cable on any side, or from a **Rift channel** picked on its screen (you see the channels you may draw from).
- **Area box:** a radius and offset per axis (-/+, shift: 10), copy / paste / reset; no edge past the tier's reach.
- **Show area:** the box is outlined while the screen is open; "Show area" keeps the outline shown and makes the
  "Pulse Antenna" send pulses out to the edge of the box. Turn it off and both stop.
- **Filter:** off, allow list or deny list. Type an item id (`minecraft:cobblestone`), a whole mod (`@create`) or an item
  tag (`#c:ores`), or add the item in your hand (shift: its mod). Up to 32 entries.
- **XP:** stored in the tank. *Take* or *Store* levels from the screen (Click 1 level, Shift 10, Ctrl all), the same
  XP panel as the Mob Grinder; pumps and pipes can pull it as liquid XP (20 mB a point) when a mod adds a fluid in the
  `c:experience` tag.
- **Output:** set a side to *Out* (Sides button) and the buffer goes into the chest or pipe there; hoppers and pipes may
  also take from it. *Take the buffer* moves it into your inventory.
- Leaves alone items a player threw in the last 3 seconds, so you can drop things next to it.
- **Claims and wards:** the server key `respectClaims` (on by default) decides for every magnet: it skips other teams'
  FTB Chunks claims and active Ward Crystals. A magnet with no owner skips every claimed or warded chunk. The status box
  shows the rule.
- Redstone mode, comparator output (buffer fill), and a "buffer full" warning in the status box and in Jade.
- Only the owner's team (or an operator) can change it. Breaking it keeps settings, XP and energy on the item; the buffer
  drops. The fusion upgrade keeps everything.

### Ward Crystal: Oxygen and Food

Two toggles on the Ward Crystal's **Players** page (moved from the Field Crystal in #110). Both help players standing in
the crystal's warded chunks while the ward runs, and are paid from its buffer, never from the ward's own next second.

- **Oxygen:** keeps every player's air full (under water, or in a dimension that uses the air bar). 2,000 OP per tick for
  each player who is short of air.
- **Food:** feeds hungry players once a second from food stored in the crystal. Fill it by right-clicking the crystal with
  food or by piping / hoppering food into it (food that leaves a bowl or bottle is refused). 20,000 OP per food point.
  The store holds 640 points per tier (Drake 640 .. Chaotic 2,560). Breaking the crystal drops the stored food.

An older Field Crystal with food stored hands it to the Ward Crystal that wards its chunk when the world loads (or drops
it on the block as food), and its Oxygen / Food switches turn on in that ward when the same player owns both.

### ComputerCraft

With CC: Tweaked installed:

- `rift_magnet`: `getState`, `isEnabled`/`setEnabled`, `getRange`/`setRange`/`getMaxRange`, `getEnergy`,
  `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getBuffer`, `getStats`, `getFilterMode`/`setFilterMode`, `getFilter`,
  `addFilter`/`removeFilter`, and Rift channels as the magnet's owner sees them: `getChannel`, `listChannels`,
  `getChannelInfo(id)`, `setChannel(id or nil)`.
- `compact_energy_core`: `getEnergy`, `getEnergyCapacity`, `getInputRate`, `getOutputRate`, `getMaxRate`, `getTier`,
  `getSides`, `setSide(face, "input"|"output"|"off")`.

### Config

All numbers above live in `config/draconicascension-common.toml` (capacities and rates, magnet ranges, tanks, upkeep and
per-item / per-XP costs, throw delay, pull interval, whether magnets respect claims and wards, the Ward Crystal's Oxygen and Food costs and food store,
switches to turn Oxygen or Food off, and the Field Crystal's largest box radius per tier: `fieldCrystal.drakeMaxRadius` ...
`chaoticMaxRadius`, default 4 / 6 / 8 / 12).

Ops can read and change any option in game, also on a dedicated server: `/da config list|get|set <file> <path>
[<value>]` (#75; [docs/wiki/server-config.md](docs/wiki/server-config.md)).

## Handoff (branch drake-rename-kit-soulbound, 2026-11-29)

Three commits, written on a machine with no JDK: **nothing here has been compiled, run or tested.** Our Draconic
Evolution fork has a matching branch, `drake-lang` (one commit, lang and guide text only).

**What changed**

1. **Basic → Drake.** Every DA `basic_*` id, lang key, config key and texture is now `drake_*`. `Renames.java` is the one
   rename table: `DraconicAscension.aliasRenamed` adds an alias from every old name to the new id on each block and item
   register, and `aliasFrom` adds the old mod namespaces (`evotweaks:basic_field_crystal`). The Rift Gate chain points straight
   at `drake_rift_crystal`. Config values under the old `basic` keys reset to defaults. No tier is stored as a word, so
   nothing else converts. The fork's `drake-lang` renames DE's own Basic crystals and the Draconium injector to Drake on screen.
2. **Injector Upgrade Kits** (`injector/InjectorKits.java`): three items, fusion recipes, guide page.
3. **Soulbound module** (`soulbound/Soulbound.java`): module, item, recipe, attachment, server config, guide page.

**Build and test on the desktop**

- `gradlew build` here (runs the unit tests, including the new `RenamesTest`). Build the fork from `drake-lang` (or merge it).
- Things not checked against real classes (no Minecraft or NeoForge sources on the machine it was written on):
  `DeferredRegister.getEntries()` / `addAlias` on registers before they go on the bus; `Level.removeBlockEntity` then
  `setBlock` giving the upgraded injector a fresh tile on the **client** too (if the client keeps the old tile, the fusion
  screen may show the old tier until a relog); `GameRules.KEEP_INVENTORY` / `getGameRules().get(...)` in 26.1;
  `EquipmentManager.getEquipmentInventory` clearing a Curios slot; `IEventBus.addListener(priority, true, ...)`.

**Test list**

1. Old world: place `basic_*` crystals / charger / solar / ward and a Rift Gate with the current main jar, then load with this
   build. Each loads as its Drake block with its settings; items in chests and inventories are Drake items; no
   "missing registry" warnings for `basic_*` in the log. Every Drake block's name, tooltip, screen tier label and guide page
   say Drake; JEI shows the renamed recipes.
2. Config: a fresh start writes `drakeMaxRadius` and `[drake]` sections; nothing still says `basic`.
3. Fork `drake-lang`: DE's crystals read "Drake Energy Relay Crystal" etc., the injector "Drake Fusion Crafting Injector".
4. Kits: craft each by fusion (JEI shows them). Right-click a Drake injector facing sideways with an item in it and stack mode:
   it becomes Wyvern, same facing, item still inside, same mode, kit gone (not in creative). Then Wyvern → Draconic →
   Chaotic. A wrong-tier kit and a Chaotic injector are refused with a message. Start a fusion craft and try a kit on one
   of its injectors: refused. After an upgrade, the core crafts a recipe that needs the new tier without re-placing anything.
   In someone else's claim the kit does nothing.
5. Soulbound: install in a charged Draconic chestpiece and a Draconic sword (one in a hotbar slot, one in an armour slot) and
   die: both stay out of the grave, come back in the same slots on respawn, and each lost 4M OP. A piece with under 4M OP
   lands in the grave with a red chat line. Die with an Undying module ready: nothing taken, no OP spent. `/gamerule
   keepInventory true`: no OP spent. Log out while dead, log in, respawn: pieces come back. A soulbound piece in a Curios slot
   comes back into the inventory. Try to install it in Draconium-tier gear: refused (tier). Install two in one piece: refused.

## Changelog

The full changelog, with an **Unreleased** section for what is on `main`, is in [CHANGELOG.md](CHANGELOG.md).

- **1.10.0** (2026-12-08)
  - The UI review (#65): every DA screen, word, tooltip, Jade line, sound and command reviewed; side column, shared
    Locate, number steps, sides and redstone controls, status icons, lists that follow the theme. Smooth screen text
    (Roboto) on by default (#79). DA's own aurora crystal shader, with an Animated crystals client option (#174).
  - New: the Rift Meter and Core Monitor are one **Monitor** (#107), which can also watch a Draconic Reactor (#15);
    Drake Compact Energy Core (#116) and Drake Rift Magnet (#121); `/da config` (#75) and `/da feature`; What to Build
    Next guide pages (#10); Rift Charger on the Energy Transfuser (#108); Celestial Manipulator pendant look (#72).
  - Removed or merged, nothing lost in old worlds: Rift Meter, inverted lights, Creative Rift Void Crystal, Rift Crystal
    slots, wireless redstone, chat alerts and Energy Core section, channel log, Sensor channel send and Energy watch,
    Compact Generator charge slot, Field Crystal Oxygen and Food (now on the Ward Crystal).
  - Config: three files (common, server, client); old files move in once and become `*.toml.moved` (#134, #165).
    `decorative` on by default for new files; Rift Charger fees follow the Rift rule (`feeModel`).
  - Renames (ids kept): Crystal Network Monitor, Portal Pedestal, Portal Tablet, Vault Tablet, Vault Terminal, Vault
    Colour Key, Sensor, Scythe, Chaos Planter Feeder. Guide is GuideME only (#82).
  - New blocks and packets: the server and every player update together.
- **1.9.2** (2026-12-07)
  - Config button in the Mods list: NeoForge's config screen with a name and tooltip for every DA option, section and
    file (server files in single player only).
  - Config option comments reviewed (#77); feature switches warn that recipes change after `/reload`. No key renames.
  - Own crystal art (#70): six-sided crystal shape on the Catalyst, Field, Ward, Rift and Solar Crystals and the Fusion
    Conductor, own far-crystal texture, and a halo behind the Dislocator Pedestal orb.
  - No packet changes: works with a 1.9.1 server or players.
- **1.9.1** (2026-12-06)
  - Injector Upgrade Kits, the Soulbound module, Looting modules and the Draconic Sensor are on by default
    (`injectorKits`, `soulbound`, `looting`, `sensor` in `[features]`). An existing `config/draconicascension-common.toml`
    keeps its old values: set them to `true` there.
  - Fixed: the Vault Tablet and Vault Terminal list drew no rows (its clip box was passed as a size where corners were
    expected). Renaming a row now sets the channel's own name for everyone who may use it, instead of a private label
    on that tablet or terminal that an unpaired row lost.
  - Own art in place of Draconic Evolution's textures and models: Compact Generator, Mob Grinder (own swords, no fan), Celestial
    Manipulator (full-block hit box), Chaos Crux, Chaos Feeder, Chaos Summoning Crystal, Fusion Conductor ring, beam and
    particles (its crystal is still Draconic's), and the Looting and Soulbound module icons.
  - A newly placed Field Crystal starts with its area outline hidden; placed crystals keep their setting.
  - The Rift list packet changed: the server and every player update together.
- **1.9.0** (2026-12-06)
  - Players need CodeChicken Lib `4.7.0+26.1.2-port.3` (from the Draconic Evolution fork's `release/1.8.0` build), not
    only the server: Brandon's Core `port.6` sends its sound and entity packets in a form only `port.3` reads, so with
    `port.2` no Draconic sounds play. Draconic Evolution `3.1.4-unofficial-1.43` and Brandon's Core `port.6` as in
    1.8.0. New blocks and items: the server and every player update together.
  - **Vaults are on by default** (`riftVault` in `[features]` of `config/draconicascension-common.toml`; set it to
    `false` to hide them). Tested in game.
  - New: **Vault Tablet** (Drake to Chaotic): 3 / 6 / 12 / 24 paired vault channels, 2M / 8M / 32M / 128M OP, reach 256
    blocks / 1,024 blocks / its dimension / any dimension; pairing is free, an open costs 20,000 OP (x4 into another
    dimension). Right-click reopens the last vault, sneak + right-click lists; Alt+V toggles the list and the remote
    screen; works from a Curios charm slot. Pairs are kept in `rift_tablet.dat`, with `/rift vault tablets` and
    `/rift vault tablet restore` for ops.
  - New: **Vault Terminal**, a wall panel listing your, your team's and Public channels with a vault in its dimension;
    100 OP/t from cable power per open screen. New: **Remote Range card**, so any paired tablet reaches that channel
    from anywhere. Server config section `[riftVault.remote]`.
  - The tablet and terminal list (design A): search, sort, All / Public / Team / Personal filter with counts, Pinned /
    Recent / Channels / Lost sections, rows with tier stripe, colour keys, fill bar and distance, rename and unpair on
    hover (unpair takes two clicks), a right-click menu, and a message for every click. Fits the 320x240 screen with
    no cut text.
  - 13 Vault quests, GuideME and Patchouli pages and JEI info pages for the tablet, terminal and card.
  - Vault screen: the Light theme switch is gone (always light), no gap on the Screen card, 6 px settings scrollbar.
  - Fixed: the Vault's lid flickered (z-fighting) where it meets the base, on every tier, single and double.
  - Compact Generator, Chaos Summoning Crystal (Guardian respawn), Celestial Manipulator tiers, Mob Grinder tiers and
    Drake gear are finished to 90% (only the art in issue #70 and the multiplayer server test are left):
    - Fixed: a placed Mob Grinder lost its OP on a chunk unload or restart (older saves start at 0 OP).
    - The Celestial Manipulator config is now a server config (same file), so tooltips show the server's numbers.
    - Fixed: the Chaos Summoning ritual loaded a chunk each tick if a crystal's chunk unloaded mid-ritual; it now stops.
    - JEI's Compact Generator and Drake gear pages say their OP numbers are defaults (the tooltip shows the server's).
    - Fixed: the Drake Chestpiece's armour numbers could be read half-built in single player.
    - Fixed: a Mob Grinder config reload could run before the config was loaded.
    - Drake gear has our own art: icons, bow drawing frames, and the held and worn 3D model skins (graphite and
      Drake blue), made by `tools/make_drake_gear_art.py`. The old recoloured Wyvern icons are gone.
  - Teams: every owned block uses one Personal / Team / Public rule (FTB Teams, a scoreboard team or `/rift party`),
    one "This belongs to <owner>'s team." line, ops always allowed. Wording: Private is now Personal; the charger's
    Only mine / My team / Anyone is Personal / Team / Public; Celestial's Owner lock is Team lock. New optional
    `protectOwnedBlocks` in `config/draconicascension-teams.toml` (off): only the owner, their team or an op can
    break or wrench an owned block.
  - New: a Draconic Ascension advancement tab with 10 milestones; each loads only when its feature is on.
  - New: a "Draconic Ascension" section in Draconic's guide (GuideME and Patchouli), one page per Draconic section.
  - New tiered block bases (our own art) for crystals, Compact Energy Core, Rift Magnet, Rift Charger, Sensor and
    Vaults, made by `tools/make_block_bases.py`.
  - New, off by default (`decorative`): 84 decorative blocks in four tiers (stone set, rune stone, energy trim, crystal
    fences, gates and walls, crystal lights, Rift lamps, lanterns, trophy pedestal; inverted lights and lamps).
  - Still off, now at 75%: Injector Upgrade Kits (adventure mode can't upgrade; the client no longer swings on a
    refused kit), Soulbound (fake players skipped), Looting modules (GameTests and quests), Draconic Sensor (team
    privacy on screen and in Jade, "offline" alert on unload, a channel with no loaded member reads 0, server config).
  - Config path: NeoForge 26.1 keeps server configs in the instance's `config/` folder
    (`config/draconicascension-*.toml`), not only in `<world>/serverconfig/` (a copy there still overrides it for that
    world). The README and the five features' guide pages and config comments now say so.

- **1.8.2** (2026-12-05)
  - The red "Hold the tablet, or wear it in a charm slot" hint is gone: pressing the key left of 1 or Alt+T / B / H
    without a tablet held or worn does nothing (other mods use those keys).

- **1.8.1** (2026-12-05)
  - Fixed: a server (or single-player world) with some mods' recipes failed to start with `Failed to load datapacks`
    (`StackOverflowError`): the chaos recipe filter now skips a recipe it can't write and checks its fields instead.

- **1.8.0** (2026-12-05)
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

- **1.7.4** (2026-12-03)
  - Quests for the 1.7 features in the Draconic Ascension chapter's tier columns: Compact Generator, Pedestal,
    Tablet, Scythe, Celestial Manipulator and Mob Grinder tiers, Drake gear (with a "Drake to Wyvern" step), the
    Chaos Summoning Crystal and the Chaos Feeder.
  - Jade on the Chaos Summoning Crystal: ritual state (ready, charging, cooldown) and crystals found (n / 4).
  - The Drake bow's inventory icon animates while it is drawn.
  - Players see the server's numbers for the pedestal, tablet and Chaos Crop in tooltips and Jade.
  - New tooltip lines on Chaos Seeds and Chaos Essence; Patchouli fusion pages for the pedestal and tablet tiers.
  - Performance: past 24 blocks a pedestal draws only its orb and beams; AgriTech planters growing Chaos Seeds save
    only when their state changes.

- **1.7.3** (2026-12-02)
  - Chaos Crop is now craftable by default (needs Mystical Agriculture; the seeds and crux need Mystical Agradditions, the
    feeder AgriTech Evolved). New quest in the Chaotic column. A server with an existing
    `config/draconicascension-common.toml` sets `chaosCrop = true` in `[features]` and runs `/reload`.
  - Fixed: an AgriTech planter growing Chaos Seeds without power no longer shows its stage creeping up.
  - The Chaos Crux tooltip now explains the planter use (soil slot, with a Chaos Feeder next to the planter).

- **1.7.2** (2026-12-02)
  - Drake gear is held as Draconic's 3D models again (with the Drake glow); new Drake-blue inventory icons made from
    Draconic's own Wyvern icons.
  - Scythes: new "Rift Edge" look for all four tiers: crescent blade, tier gem and handle wraps, shimmering rift runes,
    and a thicker held model whose runes glow in the dark.
  - Now craftable by default: Advanced Dislocator Pedestal, Draconic Tablet, Mob Grinder tiers, Compact Generator,
    Celestial Manipulator tiers, Chaos Summoning Crystal, Drake gear and Scythes. A server that already has
    `config/draconicascension-common.toml` keeps the values written in it: set these keys to `true` in `[features]`
    and run `/reload`. Looting modules, Injector Upgrade Kits, Soulbound, Chaos Crop and the Sensor stay off.
- **1.7.1** (2026-12-02)
  - Fixed: the Mob Grinder, Compact Generator and Celestial Manipulator showed at full block size when held.
  - Hover text for the Core Monitor and the Chaos Summoning Crystal.
  - A beaten Chaos Island's crystal broken by an explosion now starts the island's cooldown too.
  - Advanced Dislocator Pedestal: an Open all button next to Close all.
  - Screens: cut-off or overlapping text fixed on the Mob Grinder, Rift Charger, Rift Crystal (Extras), Ward Crystal
    (Wards), the Pedestal and Tablet quick wheels, the Tablet header and a few smaller spots.
  - Matching Draconic Evolution fork build `3.1.4-unofficial-1.42`: Draconic Evolution's own Dislocator portal is an
    animated, glowing purple swirl instead of black. 1.41 still works with DA 1.7.1; only the portal look differs.
- **1.7.0** (2026-11-30; 1.6.0 was never tagged, so everything since 1.5.0 is in this release)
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
- **1.5.0** Solar Crystal: 4 tiers, sun-tracking gimbal with a cored crystal, sends power to linked relays then its
  output faces, capacitor slot multiplies the buffer, sky dial with sunset countdown. Config: `draconicascension-solar.toml`.
- **1.4.0** Rift: wireless power channels, Rift Charger (4 tiers) and Link Cards, Rift Meter with alarm, Rift Magnet, Compact Energy Core, Field Crystal Oxygen and Food toggles, ComputerCraft methods. Design: `docs/RIFT-DESIGN.md`.
- **1.3.0** Ward Crystal: map zoom / pan, no double warding (`allowOverlap`), other crystals on the map and in the hover
  panel, Locate, Wards page, settings kept on the item and through the fusion upgrade, Copy / Paste / Reset.

The Fusion Conductor and Core Monitor switches and the Conductor tier settings live in Draconic's own config
(`config/brandon3055/DraconicEvolution.cfg`, sections Extras and Fusion Conductor).

**Old worlds:** these blocks used to live in our Evo Tweaks mod (`evotweaks:`) and in the Draconic fork
(`draconicevolution:fusion_conductor`, `draconicevolution:core_monitor`). Registry aliases load the old ids as the new
ones, so placed blocks, their settings and items keep working.

## Pictures

Each block's screen is next to it in [What it adds](#what-it-adds). Larger shots:

**Crystal Network Monitor**: where a Draconic energy network's power goes (graph, crystals, machines, alerts):

![Crystal Network Monitor](.github/readme/crystal_catalyst.webp)


**Fusion Conductor** on a Fusion Crafting Core:

![Fusion Conductor](.github/readme/fusion_conductor.webp)


**Rift Crystals** moving power: a Draconic-style beam runs from each crystal into its floating portal ring, and links run
to crystals on the same channel:

![Rift Crystals moving power](.github/readme/rift_crystals_flow.webp)

![Rift Crystal tiers](.github/readme/rift_crystal_tiers.webp)

The Creative Rift Crystal in Void mode, for testing (the old Creative Rift Void Crystal; the shot shows its old screen):


![Creative Rift Crystal in Void mode, old screen](.github/readme/rift_void_screen.webp)

<img src=".github/readme/anim/void-crystal.webp" width="300" alt="Creative Rift Crystal in Void mode"> <img src=".github/readme/anim/rift-meter.webp" width="300" alt="Rift Meter"> <img src=".github/readme/anim/items.webp" width="300" alt="Rift items">

**Rift Charger** (Charge Pad): rings rise around a player standing on it. Then the **Rift Magnet** (Pulse Antenna) with its
pull box:

![Rift Charger charging a player](.github/readme/rift_charger_player.webp)

![Rift Magnet with its box](.github/readme/rift_magnet.webp)


**Compact Energy Core**: a small Draconic energy core on a slab, one to three rings by tier:

![Wyvern Compact Energy Core](.github/readme/compact_core_wyvern.webp)

![Chaotic Compact Energy Core](.github/readme/compact_core_chaotic.webp)

Charging from a Draconic crystal network, the orb grows and brightens:

![Chaotic Compact Energy Core, charging](.github/readme/compact_core_charged.webp)


**Field Crystal** with its box shown:

![Field Crystal](.github/readme/field_crystal.webp)

**Ward Crystal**:

![Ward Crystal](.github/readme/ward_crystal.webp)


**Core Monitor** on a 4x4 wall, watching a charging Tier 2 energy core:

![Core Monitor, 4x4 screen](.github/readme/core_monitor_4x4.webp)

Smaller screens fit the space they have (2x2 and 3x1 here):

![Core Monitor, 2x2 screen](.github/readme/core_monitor_2x2.webp)

![Core Monitor, 3x1 screen](.github/readme/core_monitor_3x1.webp)


## Install

Server **and** every player: put the jar in `mods/` next to the Draconic Evolution fork, Brandon's Core and
CodeChicken Lib. Recommended: GuideME, which shows the in-game guide (DA's pages are in Draconic's guide; without
GuideME there is no in-game DA guide). Optional: JEI, Jade, CC: Tweaked, FTB Quests, Mystical Agriculture.

Download the jar from [Releases](https://github.com/restjack/Draconic-Ascension/releases). Each release is tagged
`vX.Y.Z`, the same as the mod version.

**Getting Draconic Evolution for 26.1.2.** There is no official 26.1.2 build, and Draconic Evolution's licence does not
allow anyone to upload its jars (or Brandon's Core's) publicly, so build them yourself from our fork. It takes one
command and builds all three jars:

1. Install Git, Python 3.8+ and a JDK 25.
2. `git clone -b release/1.8.0 https://github.com/restjack/Draconic-Evolution.git`
3. In that folder: `python gradle/build-port.py assemble`
4. Take `Draconic-Evolution-26.1.2-3.1.4-unofficial-1.43.jar` from `.gradle/port-work/Draconic-Evolution/build/libs`,
   and `BrandonsCore-3.2.1+26.1.2-port.7.jar` and `codechickenlib-4.7.0+26.1.2-port.3.jar` from `.gradle/port-work/deps`.

Players need CodeChicken Lib `port.3` too, not only the server: with `port.2` no Draconic sounds play. The fork's
[README](https://github.com/restjack/Draconic-Evolution/tree/release/1.8.0#building-incl-windows-traps)
lists the Windows traps. CodeChicken Lib (LGPL) can also be downloaded ready-made from
[its `port.3` release](https://github.com/restjack/CodeChickenLib/releases/tag/v4.7.0%2B26.1.2-port.3); it is the
same jar the build above makes. Brandon's Core must be `port.7` or newer for the batched
crystal draws (#260); with an older one DA quietly draws each crystal on its own. Sharing the built jars
privately with your own modpack or server players is covered by brandon3055's modpack permission; don't upload them
anywhere public.

Or build it yourself:

```
gradlew build
```

The build compiles against other mods' jars that are not in this repo. Put these in `libs/` first (Java 25):

- the Draconic Evolution fork, Brandon's Core and CodeChicken Lib (built from the fork, see above)
- Quack (maven.covers1624.net)
- JEI and Jade (NeoForge builds for 26.1)
- CC: Tweaked forge-api, core-api and common-api (maven.squiddev.cc)
- FTB Teams and FTB Chunks (NeoForge, maven.ftb.dev)

Dev tools for the wiki (3D viewer shapes and screen shots): see [docs/EXPORTS.md](docs/EXPORTS.md).

Found a bug or have an idea? Use the [issue forms](https://github.com/restjack/Draconic-Ascension/issues/new/choose) (#454);
for a bug, paste the output of `/da report`.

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
