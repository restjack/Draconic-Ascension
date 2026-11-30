# Job 03: Chaos crop (#12)

**Size:** large. **Repo:** `/work/Draconic-Ascension`. **Start from:** `drake-rename-kit-soulbound` after job 01 (can
run after job 02; different files). **New branch:** `feat/chaos-crop`. **Spec:** `docs/DESIGN-BACKLOG.md`, the Chaos
Shard grower item ("Settled 2026-11-29: a Mystical Agriculture Chaos crop" and the bullets under it).

## Two steps: plan first

**Step 1, plan only (no code, no branch).**

- Check the compile-only jars are on Tower: Mystical Agriculture (and its API), AgriTech Evolved (the pack has 2.2.0.7).
  If missing, say which file you need; Eli or the hub gets it. Don't download from anywhere the hub didn't name.
- Read MA's plugin API (crop registration, `crop_enabled` condition) and AgriTech's `agritechevolved:crop` recipe and
  its events `PlanterProcessingTimeEvent`, `PlanterPostHarvestEvent`.
- Reply to the hub with: files to add, how the soft dependencies stay soft (DA must load without MA or AgriTech), your
  proposal for every point under "Not decided yet", and anything in the spec that looks wrong.

Then stop and wait for the hub's answers.

## Decided (from the spec)

- **Chaos Seeds** (MA infusion altar): Prosperity Seed Base + 4 Large Chaos Fragments + 4 Insanium Essence. Tier 6 crop.
- **Chaos Crux** (DA block, under every plant): shaped `EHE / CSC / EWE`; E = Insanium Essence, H = Dragon Heart,
  C = Chaotic Core, S = Chaos Shard, W = Awakened Draconium Block. Holds an OP buffer (~10M) and drives growth on its
  own **timer**, not random ticks, so growth accelerators / Time in a Bottle can't speed it up.
- **Power:** `opPerTick` default **256,000 OP/t** per plant while growing; no power = no growth.
  **Time:** `hoursPerShard` default **6 real hours** (loaded-chunk time) per plant per shard.
- **Output:** Chaos Essence; 9 essence → 1 Medium Chaos Fragment (729 essence = 1 shard). Seeds never multiply.
- **AgriTech planters** (only when AgriTech is loaded): DA ships a planter recipe for Chaos Seeds with soil = Chaos Crux
  (never used up). Use `PlanterProcessingTimeEvent` so the time follows `hoursPerShard` whatever modules are in, and
  `PlanterPostHarvestEvent` to cap the drops so yield modules / fertilizer can't multiply chaos.
- **Chaos Feeder** (DA block, one per planter, placed next to it): takes the same `opPerTick`; the planter grows Chaos
  Seeds only while its feeder is powered. Other crops in that planter aren't affected.
- Recipes use MA's `crop_enabled` condition so the pack can turn the crop off.
- Guide pages: seed, crux, feeder, planter use, power, 6 h / 729 essence per shard (GuideME + Patchouli).

## Not decided yet (propose in step 1)

1. Feeder recipe, buffer size, and how it finds "its" planter (adjacent, which faces, two planters next to one feeder?).
2. Crux and feeder looks (models / textures; reuse DE chaos textures is fine for now).
3. Essence per harvest and harvest interval so that 729 essence comes out every `hoursPerShard`, on the crux and in a
   planter (show the maths).
4. What a player sees when the crop is starved of power (Jade line, crop stops at its stage, particles?).
5. Config file name and keys.

## Done means (step 2)

- Unit tests for the timing / power / essence maths. Build passes with and without MA and AgriTech present (at least
  check DA's classes don't load MA or AgriTech classes when those mods are absent).
- Push `feat/chaos-crop`. Report in the `docs/BUILDER.md` format with the in-game test list.
