# Crystal Weave: next phases (#81)

Status: **built** (branch `ui/81-weave-more`), not seen in game yet. See "Done in this job". Behind the `crystalWeave` feature switch like every Weave block (the
switch gates the recipes; nothing here works without a Weave crystal). Old saves load unchanged.

Done before this plan: Weave Relay / I/O / Tap, sides with redstone, items and fluids (#185, #187), Threads (#189,
#192), pacing, Creative Weave (#181). Plans: `weave-sides-tap.md`.

## Scope of this job

1. **Saved designs on the Crystal Binder** (owner's decision on #81: Binder first, card item later; a paste takes the
   design's colours, with a "keep my colours" toggle).
2. **Energy as a Weave type** (#81 part 3: DE OP / FE between crystals), with tier rates.
3. AE2 (ME), Mekanism chemicals and Botania mana: their APIs are not in the build's Gradle cache or `libs/`, so they
   stay follow-ups (no downloads).

## 1. Designs

A design is a crystal's whole setup, copied onto the Crystal Binder (`draconicascension:weave_design` component):

- every side's redstone, items, fluids (and energy) parts, In and Out: on / off, colour, the face used, filter, speed,
  priority, round-robin, Stock amount, redstone Invert, threshold, toggle, pulse, delay and power level;
- the threads, as offsets from the crystal with the face and the block they were made on;
- the colour names of the network and the comparator colour;
- a name (the network's name, else the crystal's block name) and a count of sides and threads, shown on the Binder's
  tooltip.

How it is used:

- **Copy:** sneak-click a Weave I/O or Tap with the Binder. It still saves the crystal for linking (as before) and now
  also copies its design. A Relay has no design (nothing is copied, linking works as before). The Weave screen's
  Settings window has the same **Copy to Binder** button.
- **Paste:** Settings window of the target crystal, **Paste from Binder** (the Binder in either hand, else the first
  Binder with a design in the inventory). A plain Binder click on a crystal still links / unlinks, so paste has a
  button instead of a click (see "Picked for the owner").
- **Keep my colours:** a toggle next to Paste, saved on the Binder's design. Off (default): the pasted ends take the
  design's colours. On: an end that already had a colour picked on the target keeps it; others take the design's.
- **Sides:** a Weave I/O has no facing, so the player's is used (#319): the design keeps the way the player faced at
  copy, and a paste turns sides and threads by the quarter turns to the way the player faces now (up and down stay).
  A Tap's one side is "its front": Tap to Tap goes front to front (threads turn with it when both Taps face sideways,
  the player's facing is not used), Tap to I/O lands on the Tap's world side turned by the player, I/O to Tap takes the
  I/O side that matches the Tap's facing turned back by the player (else the I/O's only side in use). A design copied
  before #319 has no facing and pastes to the same world sides, as before.
- **Threads** go only where the same block sits at the same offset, within the target's reach, thread count and
  protection rules (the Binder's own rules for a new thread). The rest are left out and the action bar says how many.
  The target's own threads stay; one on the same face takes the design's settings.
- Colours above the target's tier become a free colour of the tier (as a thread paste does today). Colour names only
  fill colours the target network has not named; the network name is never changed.
- Paste is an edit: the owner / team rules and the lock apply (`mayEdit`).

Code: `weave/WeaveDesign` (plain Java: side mapping, rotation, colour pick, summary; unit tests),
`WeaveTile.saveDesign()` / `pasteDesign(...)`, the Binder hook in `Weave.binderClick`, Binder tooltip in
`weave/client/WeaveClient`, Settings rows in `WeaveView`. GameTests: copy from one I/O, paste on another (sides,
colours, a thread onto a matching chest, a thread left out), keep my colours, Tap to Tap with a turn.

## 2. Energy type

A fourth type beside redstone, items and fluids, on sides and threads: **Energy** (save key `e`, after the others;
a save without it loads as Off).

- In takes energy from the block (a generator, an energy core's I/O), Out gives it to machines on the same colour, by
  priority, nearest first or round-robin, at the end's speed (Max, Half, Quarter, Slow), every 10 ticks like items.
- DE's OP is used when both blocks offer it (no 2^31 cap), else Forge Energy (FE). 1 OP = 1 FE, as in DE.
- Per move (every 10 ticks), by the crystal's tier: Drake 20,000, Wyvern 160,000, Draconic 1,280,000, Chaotic
  10,240,000 (2k / 16k / 128k / 1.024M per tick). In `[weave]` as `energyPerMove` per tier. Creative: the Chaotic row
  times 16.
- No filter and no Stock for energy (the More window hides them); threads move energy at the thread speed cap.
- Screen: an Energy tab; the 3D view's "can it take part" bit uses the block's energy capability.

## Done in this job

- [x] Designs: `WeaveDesign` (side map, turns, colour pick), `WeaveTile.copyDesign` / `applyDesign` / `pasteDesign`,
  Binder sneak-click copies (`Weave.binderClick`), Settings **Design** rows (Copy, Paste, Keep my colours), Binder
  tooltip, sneak + right-click in the air clears the design with the rest. Tests: `WeaveDesignTest`,
  `WeaveDesignGameTests` (copy / paste with a thread made and one left out, keep my colours, Tap to Tap turn).
- [x] Energy type: `WeaveSides.ENERGY` (save key `e`), `WeaveMover.energy` (OP through Brandon's Core
  `EnergyUtils`, which also reads Forge Energy), `energyPerMove` in `[weave]`, Energy tab, Jade, `SidesNet.Flow.ENERGY_FACES`
  (appended) for a Tap's face pick. Filter and Keep are greyed for energy and refused on the server. Tests:
  `WeaveEnergyTest`, `WeaveEnergyGameTests` (core to core through one I/O, Half speed, a save without `e` loads Off).
- [x] Guide section (Moving energy, Designs), FEATURES.md entry.

## Not in this job (follow-ups, for the issue)

- [x] Design card item (to share with team mates), and a named list of designs: #318, plan `weave-design-card.md`.
- [ ] Turn a design for a Weave I/O by the player's facing (an I/O has no facing today).
- [ ] Weave Upgrade Kit (raise a Relay, I/O or Tap one tier in place).
- [ ] ME card / ME type (AE2 test build first): AE2 is not in the build's Gradle cache.
- [ ] Chemicals (Mekanism) and mana (Botania): not in the Gradle cache; optional compat later.
- [ ] Riding DE's relay network, Network Map / Catalyst graph, Rift bridge (as listed on #69 / #81).

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| How to paste with the Binder (a plain Binder click on a crystal already links / unlinks) | Sneak-click copies (and saves for linking, as before); **Paste from Binder** button in the target's Settings window | A Binder mode switch (Link / Design); paste on click and move linking to another click |
| Where "keep my colours" lives | A toggle by the Paste button, saved on the Binder's design | A per-player setting; a second Paste button |
| What "keep my colours" keeps | Colours the target end already had picked; new ends take the design's | Keep every target colour, give new ends a free colour |
| Sides of a Weave I/O on paste | Turn by the player's facing at copy and paste (#319; was: same world sides) | Same world sides; the target's facing (an I/O has none) |
| The target's own threads | Kept; a design thread on the same face replaces its settings | Cut threads that are not in the design |
| Colour names | Fill only colours the target network has not named | Overwrite; never paste names |
| Energy rates | 20k / 160k / 1.28M / 10.24M OP per move (x2 per second) | DE crystal rates; one rate for all tiers |
| Energy Stock and filter | None | Stock = keep the block filled to N |
