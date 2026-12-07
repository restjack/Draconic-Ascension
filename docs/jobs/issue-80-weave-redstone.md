# Issue #80: Crystal Weave part 1 - Weave Relay, Weave I/O and the redstone card (plan)

Branch `job/issue-80-weave-redstone` off `main`. Feature switch `crystalWeave`, **off** until the owner tests it in game.
Part 1 of the **Crystal Weave** (#81, umbrella plan: `docs/jobs/crystal-weave.md`): it builds the two Weave crystals and
the shared link, relay, beam and card system, with only the redstone card. Item and fluid cards (#69) and the rest
come after and reuse all of it.

Design change (owner, 2026-12-06): the one two-way Redstone Crystal became two crystals. The **Weave Relay** carries
traffic; the **Weave I/O** is the interface to blocks and holds **cards** (type, In / Out, channel colour, settings),
Laser IO style. The redstone design below is the old Redstone Crystal's, moved onto the redstone card.

Mockups: `docs/mockups/redstone-crystal/` (`sheet.png` looks A/B/C, `option1-links.png`, `interactive.html` with levers,
beams, channel names and the highlight; `art/look-1..5.png` + `art/overview.png` five block looks; `hd-look1.html` the
picked look in 3D with HD textures).

## The two crystals

- **Weave Relay:** links only. Binder links to other Weave crystals, beams, range and link count by tier. No cards.
- **Weave I/O:** everything a Relay does, plus **card slots**. Each card works on one **target**: one of the crystal's
  six sides (the block touching it) or a **remote target**, a block Binder-linked to the I/O within a short range
  (DE wireless-crystal style, so levers and lamps need not touch the crystal).
- Every Weave crystal passes traffic on, so a chain of Relays (or I/Os) reaches any distance, hop by hop, **both
  ways**: a signal can come back the same route.

## The redstone card

- **Settings:** target, **In** (read the block's power) or **Out** (power the block), **channel colour** (16 dyes),
  Invert, and for Out: threshold, toggle, pulse, delay.
- **Strength 0-15** carried; several In cards on one colour: the strongest wins (like dust). Loop-safe: a colour's
  value on a network is worked out once from all In cards, never fed back round a loop.
- **Channels are per card type:** redstone Red and item Red (#69) are different channels.
- **Channel names**, network-wide per type (set once, every crystal shows them).
- **Highlight (◎)** a channel: outlines every target on that colour at all ends, through walls, ~10 s.
- **Beams** in the channel colour: bright and moving when on, dim / dashed when off, a pulse runs along on change.

## Tiers (numbers in config)

| | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| Colours | 4 | 8 | 16 | 16 |
| Card slots (I/O) | 2 | 4 | 8 | 12 |
| Remote targets (I/O) | 2 | 4 | 8 | 16 |
| Weave links (Relay and I/O) | 2 | 4 | 8 | 16 |
| Range (blocks) | 16 | 32 | 64 | 128 + Rift bridge (15) |

Chaotic vs Draconic: double range and links, more slots, Rift bridge, optional chunk loading (17). Still to decide
(owner): Rift bridge carrying all 16 colours, and a chaos-touched look.

- **Performance:** nothing runs per tick for redstone. A card recomputes only when its target's power changes
  (neighbour update) or a link or card changes; loaded chunks only; caps above.

## Look (owner, 2026-12-06): look 1, Channel ring, red diamond

Reference: `hd-look1.html` (3D, tier and channel toggles, HD 64x / 16x switch) and `art/look-1.png` (16x block model,
every tier). Script for the 16x sheets: `tools/make_redstone_block_art.py`.

- **Base:** DA's crystal tier slab (5 px high, tier stripe, tier pips), same as the other DA crystals.
- **Emitter:** steel plate 6 x 1.5 x 6 px on the slab centre; tier stripe round its side; top has a dark disc with a
  red ring and eight spokes.
- **Gem:** a red **round brilliant** diamond (table, crown, girdle, pavilion to a point), about 8 px across, floating
  ~3 px over the emitter. Slow turn and bob. Glows red with a faint beam down to the emitter while traffic flows;
  dark red when idle. Our own OBJ, drawn by the block entity renderer so it can turn and glow.
- **Weave I/O:** the full look with **16 jewels** in sockets round the slab top, one per dye colour, lit while a card
  on that colour is active. Slots past the tier's colour count are empty sockets (Drake 4, Wyvern 8, Draconic and
  Chaotic 16). Jewel order fixed by dye, so a colour is always in the same spot.
- **Weave Relay:** same slab, emitter and diamond, **no jewels** (plain slab top). To check with the owner.
- **Art:** 16x textures in the mod; 64x versions go to the optional DA HD pack (#78). No DE art.

Art steps (part of build step 2):
1. `tools/make_weave_art.py`: diamond and jewel OBJs, slab / emitter / socket textures (16x and 64x), block model JSON
   for the static parts, Relay and I/O.
2. Renderer: gem (turn, bob, glow, beam) and jewel glow per colour from synced state.
3. In-game check against `hd-look1.html`; picture for the wiki with `tools/capture_wiki.py`.

## First version

| # | Item | Notes |
|---|---|---|
| 1 | Jade hover info | cards and colours with values, network name, link count; team gating like the Sensor (`RiftTeams.seesAll`) |
| 2 | Broken-link warnings | remote target removed or no longer gives / takes power, or a Weave link out of range: red in the screen and Jade, beam flickers; cleaned on Binder click |
| 3 | Beam visibility | client option: always / only while holding the Binder / off; plus a colour filter (show one colour) |
| 4 | Copy / paste settings | sneak-use with the Binder copies cards' settings and channel names; paste onto another I/O |
| 5 | Name the network | one name for the whole linked Weave, shown in the screen, Jade and the highlight banner |
| 6 | Toggle mode (Out) | an Out card flips on each rising edge instead of following the signal |
| 7 | Comparator source | a comparator on the I/O reads one chosen colour's strength |
| 8 | Threshold (Out) | Out card turns on only at strength >= N (0-15), gives full 15 when on |
| 9 | Delay per card | 0-40 ticks, scheduled block tick, no per-tick loop |
| 10 | Pulse mode | Out card gives one pulse of N ticks on change instead of a steady signal |
| 14 | CC:Tweaked | peripheral on the I/O: `getChannels()`, `getChannel(colour)`, `setChannel(colour, strength)`, names; same pattern as `PeripheralSensor` in `compat/DAComputers` |
| 15 | Chaotic Rift bridge | Chaotic I/O sends / receives a colour over a Rift channel, across dimensions; reuses `RiftSignalSender` and the engine's signal store |
| 16 | Clock guard | a colour changing more than N times a second is held (config), crystal shows a warning; stops lag machines |
| 17 | No chunk loading | default: an unloaded end reads 0 (like the Sensor's Rift drop). Optional Chaotic-only upgrade keeps the far chunk loaded, config off by default |
| 18 | Lock / team rules (#14) | owner + team + op edit (`RiftTeams.mayEdit`); lock button stops even team edits; strangers see counts, not names |
| 19 | Sounds | soft click on link / change; client config to turn off |
| 20 | Jewel hover names | look at a jewel: shows that colour's name and value (client side, no packet) |

## Later (not in part 1)

| # | Item | Why later |
|---|---|---|
| 11 | DA blocks listen to a channel | Field, Ward, Pedestal read a colour straight from the Weave; needs a small listener API on each block |
| 12 | Sensor / Core Monitor output onto a channel | same API the other way; do with 11 |
| 13 | Remote item / Tablet page | read and flip channels from anywhere; after the Tablet work settles |
| 21 | Ride DE's relay network | a Weave crystal Binder-linked into a Draconic Evolution relay network sends along DE's existing crystal links to every other Weave crystal on that network (reads `ICrystalLink` links the way `gadget/CrystalPort` does). DE draws only its energy beams, so the highlight and broken-link warnings stop at the DE part. Depends on DE crystal internals: guard it and test it on every DE update. Applies to every card type |

## Build order

1. **Shared Weave system** (every card type uses it): Weave link list in NBT, Binder handling, range / cap checks by
   tier, network id and name, relay graph, beam renderer with colour and state, broken-link check, remote targets.
   Look at `gadget/CrystalPort` and the DE crystal Binder flow first.
2. **Blocks and tiers:** Relay and I/O at four tiers (eight blocks), one block entity class each, the picked look
   (art steps above). No DE art.
3. **Card system:** card items, slots on the I/O, card settings in NBT, a `WeaveCard` type registry so #69 and later
   types plug in without touching the core.
4. **Redstone card logic** as plain Java (`RedstoneChannels`): colours, strongest wins, Invert, threshold, toggle,
   pulse, delay, clock guard. Unit tested without a game.
5. **Screen** in the DA style (`ScreenKit`, with #79 smooth text if it has landed), widths checked with
   `docs/ui/STYLE-CHECK.md`: card list, card editor, targets, channel table with names; highlight packet + client
   outline renderer.
6. **Extras:** Jade, comparator, CC, Rift bridge, lock, sounds, jewel hover, copy / paste, beam options.
7. **Content:** recipes behind the switch (Chaotic also `rift`), guide pages (GuideME + Patchouli), JEI info, quests
   (invisible while off), wiki source `docs/wiki/crystal-weave.md`, FEATURES.md row, config file
   `config/draconicascension-weave.toml` (SERVER).

## Tests

- **Unit** (`RedstoneChannelsTest`): strongest wins, Invert, threshold, toggle, pulse, delay, clock guard, loop safety.
- **GameTests** (`weave/WeaveRedstoneGameTests`):
  - `weave_redstone_send`: lever In card on red, lamp Out card on red, lamp lights / goes off
  - `weave_remote_target`: same with lever and lamp Binder-linked, not touching the I/Os
  - `weave_relay_both_ways`: I/O A -> Relay -> I/O B and back on another colour
  - `weave_strongest_wins`: two In cards 5 and 12 on one colour give 12
  - `weave_unload`: far end unloaded reads 0, back on load
  - `weave_clock_guard`: fast clock is held, warning set
  - `weave_team_lock`: stranger's screen clicks change nothing
- Feature switch row in `FeatureSwitchesTest`, quests in `QuestFilesTest`, links in `SiteLinksTest`.

## Open questions for the owner

- Relay look: no jewels (as above) or something else?
- Recipe costs (near the Sensor's: crafted / 8M / 64M / 256M OP?); card recipes cheap.
- Chaotic extras: Rift bridge on all 16 colours, chaos-touched look.
