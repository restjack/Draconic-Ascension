# Job 12: Mob Grinder upgrades (Section B)

**Size:** small-medium. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/grinder-upgrades`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Mob Grinder upgrades".

## Decided

- Tiers for DE's Grinder: range, Looting, speed, XP collected into a tank.

### Decided in step 1 (Eli 2026-11-30, recommendations taken)

Full plan: `docs/jobs/12-plan.md`. In short:

- DA add-on, no fork change: Wyvern, Draconic and Chaotic Mob Grinder blocks (one DA block entity), each made by fusion
  from the tier below; DE's Grinder is the Drake tier and the Wyvern catalyst. Settings, filter, OP and XP carry over.
- Largest zone 11 / 15 / 21 cubed; Looting at least II / III / V (higher of tier and weapon); a strike every
  4 / 3 / 2 ticks hitting 1 / 2 / 4 mobs (5 / 13.3 / 40 kills a second at most); XP tank 50k / 250k / 1.5M points,
  liquid XP out (any `c:experience` fluid, 20 mB a point); comparator = tank fill.
- Power: 100 / 160 / 256 OP per health point (at least 5), buffer 4M / 16M / 64M, input 512k / 2M / 8M OP/t.
- Recipes: Wyvern = DE Grinder + 2 Wyvern Cores + 2 Draconium Blocks + 2 Wither Skeleton Skulls (16M OP);
  Draconic = + 2 Awakened Cores + 2 Awakened Draconium Blocks + 1 Nether Star (128M); Chaotic = + 2 Chaotic Cores +
  4 Large Chaos Fragments (1,024M).
- Config `draconicascension-grinder.toml`.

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
