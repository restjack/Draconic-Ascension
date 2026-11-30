# Job 11: Celestial Manipulator tiers (Section B)

**Size:** medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/celestial-tiers`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Celestial Manipulator tiers".

## Decided

- Drake = DE's current one-shot time / weather change. Wyvern = the same but cheaper + redstone triggers (e.g. skip
  night on a signal). Draconic = weather lock (stays clear while powered) + longer time skips. Chaotic = whole
  dimension + time speed (day runs faster or slower).
- Higher tiers need op or team permission on a server (time and weather affect everyone).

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
