# Job 11: Celestial Manipulator tiers (Section B)

**Size:** medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/celestial-tiers`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Celestial Manipulator tiers".

## Decided

- Drake = DE's current one-shot time / weather change. Wyvern = the same but cheaper + redstone triggers (e.g. skip
  night on a signal). Draconic = weather lock (stays clear while powered) + longer time skips. Chaotic = whole
  dimension + time speed (day runs faster or slower).
- Higher tiers need op or team permission on a server (time and weather affect everyone).

### Decided in step 1 (Eli 2026-11-30, recommendations taken)

Full plan with numbers, clashes and answers: `docs/jobs/11-plan.md`. In short:

1. DA's own `wyvern_` / `draconic_` / `chaotic_celestial_manipulator` (one block entity); Drake stays DE's block,
   untouched; no fork change.
2. Power: buffer 16M / 64M / 256M; clear or rain 128k / 64k / 32k, storm 192k / 96k / 48k; 160 / 80 / 40 OP per
   skipped tick; longest skip 1 / 7 / 30 days; weather lock 256 (Draconic) / 128 (Chaotic) OP/t; time speed 4,096 OP/t
   per step; cooldown 30 / 10 / 0 s.
3. Permission per tier in the config (`ANYONE` / `TEAM` / `OP`): Wyvern ANYONE (+ owner lock), Draconic and Chaotic
   TEAM (owner, owner's team, operators; the single-player host counts as an operator).
4. Time speed = the 26.1 Overworld clock rate (0, 1/4, 1/2, 1, 2, 4, 8): day length only, no tick rate; reset to 1
   when the block stops, breaks, unloads or the server stops.
5. Fusion tier-up from the tier below (Wyvern from DE's block), settings and OP kept.

## Not decided yet

1. A DA block wrapping DE's, or a fork change to DE's block (prefer DA).
2. Power cost per action / per tick.
3. The exact permission rule (op level, FTB Teams rank, config).
4. How time speed works without breaking other mods (day-time only, not tick rate).
5. Recipes and tier-up.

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
