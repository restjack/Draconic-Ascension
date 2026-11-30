# Job 09: Draconic Sensor (Section B)

**Size:** medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/draconic-sensor`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Draconic Sensor".

## Decided

- One tiered DA block that replaces DE's Rain Sensor and Basic / Advanced Entity Detector (DE's blocks stay; the
  Sensor is crafted from the DE one it replaces).
- Drake: rain, thunder, time of day -> redstone. Wyvern: + mobs / players within 8 blocks, signal strength by count.
  Draconic: + filters (player names, mob types, items on the ground), 32 blocks, list of who triggered it, comparator,
  Jade. Chaotic: + whole ward or area, energy levels (core, reactor, channel store), and sends its signal over a
  **Rift channel** to any receiver.

### Decided in step 1 (Eli 2026-11-30, recommendations taken)

The full approved plan is in `docs/jobs/09-plan.md`. Build exactly that. Headlines:
- **Package:** `sensor/`; blocks `drake/wyvern/draconic/chaotic_sensor`, one block entity, config `draconicascension-sensor.toml`.
- **Recipes:** Drake shaped around DE's Rain Sensor; Wyvern / Draconic / Chaotic by fusion with the lower tier as catalyst
  (Entity Detector, Advanced Entity Detector, Drake Rift Crystal), settings kept.
- **Screen:** GadgetView pattern, 316 x 230, one watch picked per sensor, Draconic filter list and "Seen" list.
- **Rift:** Chaotic sensor is a wireless sender on a channel; receivers are Rift Crystals in Receive mode; 1 tick delay.
- **Scan rate:** 1 s for weather / time; entity scans at least 20 / 10 / 5 ticks (Wyvern / Draconic / Chaotic), wards 20.
- **Power:** none.

## Not decided yet

1. Recipes per tier and tier-up.
2. Screen layout.
3. The Rift-channel signal: what receives it (new receiver block or existing Rift blocks), format, delay.
4. Scan rate per tier (server tick cost).
5. Power use, if any.

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read the spec item, the code it touches (DA and, if needed, the fork in
`/work/Draconic-Evolution`) and how DA already does similar things. Reply to the hub with: files to add or change, a
one-line proposal (with numbers) for every point under "Not decided yet", and anything in the spec that looks wrong or
clashes with the code. Then stop: the hub takes the open points to Eli and replies. **Step 2** (build) starts only after
that reply.

## Done means (step 2)

- Blocks / items / screens / recipes / lang / loot / config as the plan says; guide pages in GuideME + Patchouli.
- Unit tests for the pure logic. `bash ./gradlew build --no-daemon` passes.
- Push only this job's branch. Report in the `docs/BUILDER.md` format with the in-game test list.
