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
