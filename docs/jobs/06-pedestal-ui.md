# Job 06: Pedestal part 2: screens and radial wheel (Section C)

**Size:** medium-large. **Start from:** `feat/pedestal` (job 05, after the hub reviewed it). **New branch:**
`feat/pedestal-ui`. **Spec:** same item as job 05. Mockups: `docs/mockups/pedestal-ui-mockup.html`,
`docs/mockups/dislocator-pedestal-mockup.html`. Screens follow `docs/ui/STYLE-CHECK.md` and `ScreenKit`.

## Decided

- Pedestal screen pages: **Portals / Points / Power / Settings** and **Add points**; the list shows distance ("Far"),
  last used, and which spot each point is on ("Spot" button / "Put on spot #", drag or swap).
- A radial wheel picks which point opens.
- Improvements in: (1) Back point; (2) sort by name / distance / last used / cost + search; (3) an item icon per point;
  (4) number keys 1-0 open spots 1-10; (5) favourites pinned to the top; (12) low-power "next opening in ~N s".

### Decided in step 1 (Eli 2026-11-30: "get job 6 done", every recommendation of the step 1 plan taken)

The full approved plan is in `docs/jobs/06-plan.md` (files, layout numbers, clashes and fixes, answers, room for 07/08).
Build exactly that. The headline choices:
- click-to-fill slots in the JSON screen;
- right-click opens the wheel, sneak + right-click the full screen;
- Back point per player, server-wide;
- 50-row server-side library pages with sort and search;
- a pets toggle per pedestal;
- 32-character names;
- Locate included;
- drag onto the ring;
- One portal mode opens through `openp`.

## Not decided yet

1. Which mockup parts don't fit 320x240 and what you'd cut or move.
2. How the wheel opens (right-click the pedestal, a key while near it?).
3. Icons: automatic from the destination, or player-chosen item?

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
