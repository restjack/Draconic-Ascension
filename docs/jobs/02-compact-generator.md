# Job 02: Compact Generator (#7)

**Size:** medium. **Repo:** `/work/Draconic-Ascension`. **Start from:** `drake-rename-kit-soulbound` after job 01.
**New branch:** `feat/compact-generator`. **Spec:** `docs/DESIGN-BACKLOG.md`, item "Compact Generator".

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read the spec, DE's `TileGenerator` (fork source, `/work/Draconic-Evolution`)
and how DA builds its other tiered, powered blocks (Field Crystal, Solar Crystal). Reply to the hub with:

- the files you would add or change;
- your proposal for every point under "Not decided yet" below (one line each, with a number where one is needed);
- anything in the spec that looks wrong or clashes with the code.

Then stop. The hub takes the open points to Eli and replies with the answers. **Step 2** (build) starts only after that reply.

## Decided (from the spec, don't change)

| | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| Output, Normal mode | 512 OP/t | 2,048 OP/t | 8,192 OP/t | 32,768 OP/t |
| OP per burn tick (fuel value) | 50 | 60 | 70 | 80 |
| Fuel | solid | solid | **fluid** | **fluid** |

- Base value 40 OP per burn tick × tier bonus 1.25 / 1.5 / 1.75 / 2. Coal (1,600 burn ticks) = 80k / 96k / 112k / 128k OP.
- Fluid value = the fluid's burn time per mB × the tier's OP per burn tick (lava = 20 burn ticks/mB).
  Read burn times from the game's fuel data (data maps / `getBurnTime`), not a hard-coded list, so pack fuels work.
- **Modes** (same five as DE, softer steps): Eco Plus 0.25× output / 2× energy per fuel; Eco 0.5× / 1.5×; Normal 1× / 1×;
  Performance 1.5× / 0.75×; Performance Plus 2× / 0.5×. (Chaotic Performance Plus = 65,536 OP/t.)
- Tier ladder names: Drake → Wyvern → Draconic → Chaotic (Section A names).

## Not decided yet (propose in step 1)

1. One block with a tier, or four blocks? How a player goes up a tier (upgrade kit like the Injector kits, a recipe that
   takes the lower tier, or both).
2. Recipes for each tier (DE cores / ingots; a lower tier as an input?).
3. Energy buffer per tier, output rate to neighbours (push or pull?), and the fluid tank size for Draconic / Chaotic.
4. Does Draconic / Chaotic also accept solid fuel (spec says solid burns too fast), or fluid only?
5. Screen: pages and controls (mode switch, redstone control, fuel / buffer bars), following `docs/ui/STYLE-CHECK.md`.
6. Look: DE generator model retinted per tier, or a new model. Jade readout. Comparator output.
7. Config keys (rates, values, mode multipliers) and their defaults (= the table above).

## Done means (step 2)

- Block(s), block entity, screen, recipes, lang, loot tables, guide pages (GuideME + Patchouli), config.
- Unit tests for the pure maths (output per mode, OP per fuel, fluid value).
- `bash ./gradlew build --no-daemon` passes. Push `feat/compact-generator`. Report in the `docs/BUILDER.md` format,
  with the in-game test list.
