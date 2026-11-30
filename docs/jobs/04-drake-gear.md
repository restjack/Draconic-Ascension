# Job 04: Drake gear from Netherite (Section C)

**Size:** large. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/drake-gear`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Drake gear from Netherite".

## Decided

- Drake tier of DE gear: **pickaxe, sword, chestpiece, bow**, made by upgrading the Netherite version **by fusion**
  with a Draconium Core (smithing table maybe later, not now).
- Drake keeps the tool's vanilla enchantments **and** has a **2x2 module grid, Draconium-tier modules only**.
- Wyvern onward stays as DE has it (modules only); Wyvern's own recipe is not changed. Drake is optional.

## Not decided yet

1. Whether DE's modular-item code can host a lower tier from DA without a fork change (check the tech-level
   handling). If it needs the fork, say exactly what and why.
2. Stats per item (mining speed, damage, bow draw, chestpiece armour/shield), between Netherite and Wyvern.
3. What happens to vanilla enchantments when a Drake piece is fused up to Wyvern (kept, dropped, refunded?).
4. Fusion recipe per item (injector tier, energy, ingredients besides the Netherite piece + Draconium Core).
5. Looks: a retint of DE's Wyvern art is fine for now.
6. How hard Netherite is in FTB Evolution 2 (from pack data you can see); say if the cost should change.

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
