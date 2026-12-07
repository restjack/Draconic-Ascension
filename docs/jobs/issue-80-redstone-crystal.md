# Issue #80: Redstone Crystal (plan)

Branch `job/issue-80-redstone-crystal` off `main`. Feature switch `redstoneCrystal`, **off** until the owner tests it in game.
First of the #69 crystal family: the link, relay and beam parts are written so item and fluid crystals reuse them.

Mockups: `docs/mockups/redstone-crystal/` (`sheet.png` looks A/B/C, `option1-links.png`, `interactive.html` with levers,
beams, channel names and the highlight; `art/look-1..5.png` + `art/overview.png` five block looks; `hd-look1.html` the
picked look in 3D with HD textures).

## Picked look (owner, 2026-12-06): look 1, Channel ring, red diamond

Reference: `hd-look1.html` (3D, tier and channel toggles, HD 64x / 16x switch) and `art/look-1.png` (16x block model,
every tier). Script for the 16x sheets: `tools/make_redstone_block_art.py`.

- **Base:** DA's crystal tier slab (5 px high, tier stripe, tier pips), same as the other DA crystals.
- **Emitter:** steel plate 6 x 1.5 x 6 px on the slab centre; tier stripe round its side; top has a dark disc with a
  red ring and eight spokes.
- **Gem:** a red **round brilliant** diamond (table, crown, girdle, pavilion to a point), about 8 px across, floating
  ~3 px over the emitter. Slow turn and bob. Glows red with a faint beam down to the emitter while any channel is on;
  dark red and still lit by nothing when all are off. Our own OBJ (made by a script like `make_crystal_shapes.py`),
  drawn by the block entity renderer so it can turn and glow.
- **Jewels:** 16 small cut jewels in steel sockets on the edge of a 5 x 5 grid on the slab top, one per dye colour.
  On = glowing in its colour, off = dark. Slots past the tier's colour count are empty sockets (Drake 4, Wyvern 8,
  Draconic and Chaotic 16). Jewel order fixed by dye, so a colour is always in the same spot.
- **Art:** 16x textures in the mod; 64x versions go to the optional DA HD pack (#78). No DE art.

Art steps (part of build step 2):
1. `tools/make_redstone_crystal_art.py`: diamond and jewel OBJs, slab / emitter / socket textures (16x and 64x),
   block model JSON for the static parts.
2. Renderer: gem (turn, bob, glow, beam) and jewel glow per channel from the synced channel values.
3. In-game check against `hd-look1.html`; picture for the wiki with `tools/capture_wiki.py`.

## Agreed design (the core)

- **One block, two ways.** A single Redstone Crystal both reads and writes redstone; no sender / receiver pair. Look:
  channel ring with a red diamond (below).
- **Direct links to redstone blocks** with the Crystal Binder, DE wireless-crystal style: no levers glued to faces.
  Each link has a colour, a direction (In = read the block, Out = power the block), strength handling and Invert.
  Inputs: lever, button, pressure plate, daylight sensor, any block that gives power. Outputs: lamp, door, piston,
  comparator, any block that takes power.
- **Relay links** between crystals carry all 16 colours **both ways**, so a signal can come back the same route.
- **16 dye colours**, strength 0-15, several inputs on one colour: the strongest wins (like dust). Loop-safe: a colour's
  value on a network is worked out once from all inputs, never fed back round a loop.
- **Beams** in the channel colour: bright and moving when on, dim / dashed when off, a pulse runs along on change.
- **Channel names**, network-wide (set once, every crystal on the network shows them).
- **Highlight (◎)** a channel: outlines every linked block on that colour at both ends, through walls, ~10 s.
- **Screen:** link list (block, colour, In/Out, strength, Invert, unlink), channel table with names and live values.
- **Tiers** (numbers in config):

| | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| Colours | 4 | 8 | 16 | 16 |
| Block links | 4 | 8 | 16 | 32 |
| Relay links | 2 | 4 | 8 | 8 |
| Range (blocks) | 16 | 32 | 64 | 64 + Rift bridge (15) |

- **Performance:** nothing runs per tick. A crystal recomputes only when a linked block's power changes (neighbour
  update) or a link changes; loaded chunks only; link caps above.

## First version

| # | Item | Notes |
|---|---|---|
| 1 | Jade hover info | colours in use with values, network name, links count; team gating like the Sensor (`RiftTeams.seesAll`) |
| 2 | Broken-link warnings | block removed or no longer gives/takes power: link shows red in the screen and Jade, beam flickers; cleaned on Binder click |
| 3 | Beam visibility | client option: always / only while holding the Binder / off; plus a dye filter (show one colour) |
| 4 | Copy / paste settings | sneak-use with the Binder (or a blank card) copies colours, names, Invert; paste onto another crystal |
| 5 | Name the network | one name for the whole linked network, shown in the screen, Jade and the highlight banner |
| 6 | Toggle mode (outputs) | an Out link flips on each rising edge instead of following the signal (one lever press = door stays open) |
| 7 | Comparator source | a comparator on the crystal reads one chosen colour's strength |
| 8 | Threshold (outputs) | Out link turns on only at strength >= N (0-15), gives full 15 when on |
| 9 | Delay per link | 0-40 ticks, scheduled block tick, no per-tick loop |
| 10 | Pulse mode | Out link gives one pulse of N ticks on change instead of a steady signal |
| 14 | CC:Tweaked | peripheral: `getChannels()`, `getChannel(colour)`, `setChannel(colour, strength)`, names; same pattern as `PeripheralSensor` in `compat/DAComputers` |
| 15 | Chaotic Rift bridge | Chaotic crystal sends / receives a colour over a Rift channel, across dimensions; reuses `RiftSignalSender` and the engine's signal store |
| 16 | Clock guard | a colour changing more than N times a second is held (config), crystal shows a warning; stops lag machines |
| 17 | No chunk loading | default: unloaded end reads 0 (like the Sensor's Rift drop). Optional Chaotic-only upgrade keeps the far chunk loaded, config off by default |
| 18 | Lock / team rules (#14) | owner + team + op edit (`RiftTeams.mayEdit`); lock button stops even team edits; strangers see counts, not names |
| 19 | Sounds | soft click on link / change; client config to turn off |
| 20 | Gem hover names | look at a gem segment: shows that colour's name and value (client side, no packet) |

## Later (not in the first version)

| # | Item | Why later |
|---|---|---|
| 11 | DA blocks listen to a channel | Field, Ward, Pedestal read a colour straight from the network; needs a small listener API on each block |
| 12 | Sensor / Core Monitor output onto a channel | same API the other way; do with 11 |
| 13 | Remote item / Tablet page | read and flip channels from anywhere; after the Tablet work settles |
| 21 | Ride DE's relay network | a Redstone Crystal Binder-linked into a Draconic Evolution relay network sends its colours along DE's existing crystal links to every other Redstone Crystal on that network (reads `ICrystalLink` links the way `gadget/CrystalPort` does). DE draws only its energy beams, so the highlight and broken-link warnings stop at the DE part. Depends on DE crystal internals: guard it and test it on every DE update. Same routing as #69's item and fluid crystals |

## Build order

1. **Shared link system** (for #69 too): link list in NBT, Binder handling, range / cap checks by tier, beam renderer
   with colour and state, broken-link check. Look at `gadget/CrystalPort` and the DE crystal Binder flow first.
2. **Block and tiers:** four blocks, one block entity, the picked look (art steps above). No DE art.
3. **Signal logic** as plain Java (`RedstoneNet`): colours, strongest wins, Invert, threshold, toggle, pulse, delay,
   clock guard. Unit tested without a game.
4. **Network:** relay links, network id and name, channel names, recompute on change only, chunk unload.
5. **Screen** in the DA style (`ScreenKit`), widths checked with `docs/ui/STYLE-CHECK.md`; highlight packet + client
   outline renderer.
6. **Extras:** Jade, comparator, CC, Rift bridge, lock, sounds, gem hover, copy / paste, beam options.
7. **Content:** recipes behind the switch (Chaotic also `rift`), guide pages (GuideME + Patchouli), JEI info, quests
   (invisible while off), wiki source `docs/wiki/redstone-crystal.md`, FEATURES.md row, config file
   `config/draconicascension-redstone.toml` (SERVER).

## Tests

- **Unit** (`RedstoneNetTest`): strongest wins, Invert, threshold, toggle, pulse, delay, clock guard, loop safety.
- **GameTests** (`redstone/RedstoneCrystalGameTests`):
  - `redstone_send`: lever In on red, lamp Out on red, lamp lights / goes off
  - `redstone_relay_both_ways`: A -> relay -> B and back on another colour
  - `redstone_strongest_wins`: two inputs 5 and 12 on one colour give 12
  - `redstone_unload`: far end unloaded reads 0, back on load
  - `redstone_clock_guard`: fast clock is held, warning set
  - `redstone_team_lock`: stranger's screen clicks change nothing
- Feature switch row in `FeatureSwitchesTest`, quests in `QuestFilesTest`, links in `SiteLinksTest`.

## Open questions for the owner

- Name: Redstone Crystal, Signal Crystal or Pulse Crystal.
- Recipe costs (sit near the Sensor's: crafted / 8M / 64M / 256M OP?).
- Signal Shard (small linkable block) still wanted later, or are direct links enough?
