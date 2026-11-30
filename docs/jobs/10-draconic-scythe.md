# Job 10: Draconic Scythe (Section B)

**Size:** medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/scythe`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Draconic Scythe".

## Decided

- New weapon: a wide sweep that hits everything in an arc, for swarms and mob farms; Looting via modules.
- All four tiers (Drake -> Chaotic), each 1/3 bigger than the one below; **arc 90 -> 120 -> 160 -> 213 degrees**.

### Decided in step 1 (Eli 2026-11-30, recommendations taken)

Everything as `docs/jobs/10-plan.md` proposes. In short:

- DA subclass of DE's `ModularSword` per tier (`drake_scythe` ... `chaotic_scythe`); Drake 2x2 grid + 1M OP built in,
  Wyvern+ DE's tool grids; DE's AOE module not accepted, a "Sweep Radius" slider instead.
- Arc 90 / 120 / 160 / 213°, radius 3.0 / 4.0 / 5.33 / 7.11 blocks (x4/3 per tier), damage = DE tier value x 8, attack
  speed = tier value x 1.0 (9.0 / 1.13, 10 / 1.25, 14 / 1.5, 20 / 2.0); swept targets take 100 % of the hit; max 64 a swing.
- Spared by default (server config): players, pets and player-built golems, villagers / NPCs, name-tagged mobs; never
  swept: self, allies, own mount, armour stands, non-living entities.
- Fusion recipes: Netherite Hoe -> Drake -> Wyvern -> Draconic -> Chaotic (numbers in the plan); Looting module
  Drake I / Wyvern II / Draconic III / Chaotic IV, scythes only, shaped recipes.
- Flat 2D models, DA-drawn textures. Drake from Netherite: yes (Netherite Hoe), no dependency on job 04.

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
