# Job 12: Mob Grinder upgrades (Section B)

**Size:** small-medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/grinder-upgrades`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Mob Grinder upgrades".

## Decided

- Tiers for DE's Grinder: range, Looting, speed, XP collected into a tank.

## Not decided yet

1. DA add-on (upgrade items or a DA block) or a fork change to DE's Grinder; say which hooks exist.
2. Numbers per tier (range, Looting level, kill rate, XP tank size, which XP fluid).
3. Power use per tier.
4. Recipes.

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
