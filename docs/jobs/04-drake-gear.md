# Job 04: Drake gear from Netherite (Section C)

**Size:** large. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/drake-gear`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Drake gear from Netherite".

## Decided

- Drake tier of DE gear: **pickaxe, sword, chestpiece, bow**, made by upgrading the Netherite version **by fusion**
  with a Draconium Core (smithing table maybe later, not now).
- Drake keeps the tool's vanilla enchantments **and** has a **2x2 module grid, Draconium-tier modules only**.
- Wyvern onward stays as DE has it (modules only); Wyvern's own recipe is not changed. Drake is optional.

### Decided in step 1 (Eli 2026-11-29, in the builder chat: "drawn art", go ahead with the plan)

- **Art:** new DA-drawn textures (3D equipment textures and 2D icons), not retints or copies of DE art. Eli may replace
  them later. They still go at the DE paths DE's renderers build (`assets/draconicevolution/textures/item/equipment/
  draconium_{pickaxe,sword,bow,chestpeice}.png`, `shader_fallback_draconium.png`), drawn from scratch to match the UV
  layout of DE's Wyvern textures (read DE's files for the layout only).
- **Everything else as the step 1 plan proposed:**
  - no fork change;
  - DA subclasses of ModularPickaxe / ModularSword / ModularBow / ModularChestpiece with a 2x2 DRACONIUM host;
  - a DA DETier subclass;
  - DA copies DE's capability registration;
  - its own `draconicascension:drake_tool` model type (tier 0).
- **Stats (DA server config; Netherite / Drake / Wyvern):**
  - pickaxe: speed 9 / 11 / 15, damage 6 / 6.0 / 6.25, swing 1.2 / 1.35 / 1.5;
  - sword: damage 8 / 8.4 / 8.75, swing 1.6 / 1.8 / 2.0;
  - chestpiece: 8 armour, 3 toughness, 0.1 knockback, no shield;
  - bow: DE's 20-tick draw, vanilla arrow damage, about 6k OP a shot.
- **Built-in charge:** 1M OP (16k OP/t in) on the tools, 2M OP on the chestpiece.
- **Drake → Wyvern:** keeps enchantments, modules and OP (DE's IFusionDataTransfer), no refund.
- **Recipes:**
  - Netherite → Drake by fusion: centre item = the Netherite piece, + 1 Draconium Core + 4 Draconium Ingots, Drake
    injectors, 2M OP;
  - bow: vanilla bow + Draconium Core + 2 Netherite Ingots + 2 Draconium Ingots, 2M OP;
  - Drake → Wyvern: 2 Draconium Ingots + 2 Basic Relay Crystals + 1 Wyvern Energy Core, Wyvern injectors, 8M OP. DE's own
    Wyvern recipes stay as they are.
- **Accepted as the plan stated:**
  - no shield at Drake;
  - no AOE on the Drake pickaxe (Draconium AOE is 3x3);
  - the enchanting value stays 12;
  - a custom name or trim is lost in the fusion.
- **Tier word:** don't override DE's `tech_level.draconicevolution.draconium` text. DA's own item names and pages say Drake.
- **Netherite cost:** keep as above (the pack's kubejs couldn't be checked).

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
