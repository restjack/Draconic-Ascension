# Job 10: Draconic Scythe (Section B)

**Size:** medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/scythe`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Draconic Scythe".

## Decided

- New weapon: a wide sweep that hits everything in an arc, for swarms and mob farms; Looting via modules.
- All four tiers (Drake -> Chaotic), each 1/3 bigger than the one below; **arc 90 -> 120 -> 160 -> 213 degrees**.

## Not decided yet

1. Built on DE's modular weapon code (module grid per tier) or a simpler DA item.
2. Damage, attack speed and reach per tier vs. DE's swords.
3. Who it may not hit (players, pets, villagers, item frames, armour stands).
4. Recipes; model/texture.
5. Whether the Drake tier comes from Netherite like job 04.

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
