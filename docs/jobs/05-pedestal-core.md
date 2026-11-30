# Job 05: Advanced Dislocator Pedestal, part 1: block, power, portals (Section C)

**Size:** large. **Start from:** `drake-rename-kit-soulbound` (or `main` once 1.6.0 is merged; the hub's start message says which). **New branch:** `feat/pedestal`.
**Spec:** `docs/DESIGN-BACKLOG.md`, item "Advanced Dislocator Pedestal + Draconic Tablet" (all bullets) and the
"Picked ... LOCKED IN" block near the top (**capacitor feed 256k OP/t**; mockups show 128k, the locked value wins).
Mockups: `docs/mockups/pedestal-3d-mockup.html`, `docs/mockups/dislocator-pedestal-mockup.html`.

The pedestal is split into jobs 05 (this), 06 (screens + wheel), 07 (tablet), 08 (snapshots). This part has **no
snapshot rendering** (portals show a plain swirl for now) and only the minimum UI needed to test.

## Decided (from the spec)

- Tiers: Drake 1 / Wyvern 4 / Draconic 8 (cross-dimension) / Chaotic 10 portal spots. Points: **unlimited stored**,
  the tier sets how many are active (on a spot).
- Portals: walk-through, rise from the floor, sink when closed, DE's own portal block; a circle of **radius 3** around
  the pedestal at every tier; widths Drake 3 / Wyvern 3 / Draconic 2 / Chaotic 1, all 3 tall. "One portal" toggle: a
  single portal next to the pedestal.
- Open ~10 s; any tier can **hold open** while powered (20,000 OP/t).
- Power: 50,000 OP per opening + 25 OP per block, x4 to another dimension; buffer 10M OP; capacitor slot (256k OP/t
  feed); built-in power crystal (Crystal Binder link or Rift channel), look **C Spires**.
- Safety: preload the destination chunk; **nobody goes through until it is loaded** (portal shows loading); safe
  landing check; no portal into another team's ward. Pets and mounts go with their player.
- Adding points: Dislocator slot (DE Dislocator = its one point; Advanced Dislocator = tick which of its list, names
  kept; the item is handed back), "Add this pedestal". Points saved on the server.
- Redstone + comparator while a portal is open or loading; CC: Tweaked peripheral (open a portal by name); low-power
  warning with the time until the next opening is affordable.
- Two-way: if the destination has its own pedestal, a return portal opens there while yours is open.

## Not decided yet

1. Block layout (one block or multiblock); how portal blocks are placed and removed safely (never replace player
   blocks; what if the ring is obstructed?).
2. Teleport: reuse DE's teleport code or vanilla; how mounts and leashed pets follow.
3. Recipes per tier and tier-up (fusion with the lower tier as catalyst, like the Compact Generator?).
4. Where points are stored (block entity vs. per-player/team saved data) so job 07's tablet can sync with it.
5. Who can use / edit a pedestal (owner, team, public toggle?).
6. Config keys and defaults (= the numbers above).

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
