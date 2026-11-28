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

## Changelog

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
