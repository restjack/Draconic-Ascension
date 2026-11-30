# Job 07: Draconic Tablet (Section C)

**Size:** large. **Start from:** `feat/pedestal-ui` (job 06, reviewed). **New branch:** `feat/tablet`.
**Spec:** the Tablet bullets of the Pedestal item in `docs/DESIGN-BACKLOG.md` + the LOCKED IN block (hotkeys, tablet
charge). Mockups: `docs/mockups/tablet-ui-mockup.html`, `docs/mockups/tablet-wheel-mockup.html` (they show the old
keys B/V/N/H: the locked keys win).

## Decided

- A handheld pedestal in tiers: active points Drake 1 / Wyvern 4 / Draconic 16 / Chaotic unlimited (unlimited stored,
  a check mark picks the active ones); 1-3 portals at once; **cooldown 15 s** at every tier.
- **Charge 2M / 8M / 32M / 128M OP.** Same opening costs as the pedestal.
- Pages Points / Capture / Portal / Settings. "Capture" a point where you stand; sync with a pedestal (auto, or
  shift + right-click the pedestal). Recall home; party portal.
- **Curio (charm slot)**; while worn or held, hotkeys work without opening it: **quick wheel = ` (grave accent)**, hold
  to pick (8 favourites a page, inner ring Back / Recall home, picture of the far side in the middle, release to open,
  middle = cancel); **Open tablet = Alt+T, Back = Alt+B, Recall home = Alt+H**. All rebindable in Controls.
- DA must not depend on Evo Tweaks.

## Not decided yet

1. Where a tablet's portal(s) open (in front of the player? space checks).
2. What sets "home".
3. Party portal: who can follow, how long it stays.
4. Recipes per tier and tier-up.
5. Curios as a soft or hard dependency.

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
