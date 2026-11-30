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

### Decided in step 1 (Eli 2026-11-30, in the builder chat: "go and build" on the recommendations)

The step 1 plan is approved as written. Its recommendations are the spec:

1. **Portal block:** DA's own portal block (`PedestalPortalBlock` + tile) that uses DE's `draconicevolution:block/portal/*`
   models by reference. No fork change. (DE's `TilePortal`/`Portal` only work with a receptacle: `TilePortal.java:42`,
   `Portal.java:106-127`, `:154-156`.)
2. **Ring:** square ring at distance 3 (7x7 outline). Use the middle 5 cells of each side; corners stay open; the 5x5
   inside stays free.
   - Drake: one 3-wide portal on the front side.
   - Wyvern: one 3-wide per side.
   - Draconic: two 2-wide per side.
   - Chaotic: ten 1-wide, spread 3/2/3/2.
   - All 3 tall.
3. **Open time:** 10 s (200 ticks) at every tier, per-tier config.
4. **Wards and claims:** refuse a portal into a chunk that is FTB-claimed by another team (`WardFtb.claim`, works
   unloaded), or that has a loaded ward with `TP_PLAYER` on whose owner is not on the opener's team (`WardFtb.sameTeam`).
   The guide says a ward whose crystal chunk is unloaded can't block.
5. **Names:** ids `<tier>_dislocator_pedestal`, shown as "Drake Advanced Dislocator Pedestal" (Wyvern / Draconic /
   Chaotic).
6. **Branch:** start from `drake-rename-kit-soulbound` (e40e014) and accept the small text conflicts with
   `feat/compact-generator` when Eli merges. Branch `feat/pedestal`.

Plan defaults, approved:
- **Recipes:**
  - Drake: shaped `OAO / CPC / OBO` (Infused Obsidian, Advanced Dislocator, Draconium Core, DE Dislocator Pedestal,
    Draconium Block).
  - Wyvern: fusion, 2 Wyvern Cores + 2 Dislocator Receptacles + 2 Ender Eyes, 16M.
  - Draconic: 2 Awakened Cores + 2 Awakened Draconium Blocks + 2 Advanced Dislocators, 128M.
  - Chaotic: 2 Chaotic Cores + 4 Large Chaos Fragments, 1,024M.
  - Each fusion uses the lower tier as catalyst, keeping the id, points and settings.
- **Teleport:** through DE's `TargetPos.teleport` / BC `TeleportUtils`.
  - Players only (`allowMobs=false`).
  - Leashed mobs within 10 blocks and the player's own non-sitting tamed pets within 16 blocks go along.
  - DE's queue and cooldown, plus a 3 s arrival cooldown.
- **Points:** in SavedData keyed by pedestal UUID.
  - Per pedestal: owner, name, dimension, position, tier, access, listed, unlimited points, spots.
  - The item keeps the UUID. A duplicate placed while the original exists gets a new UUID and a copied list.
  - Point: uuid, name, x/y/z, dimension, yaw/pitch, icon, favourite, lastUsed, createdAt, optional linked pedestal id.
- **Access:**
  - Use: Private / Team (default) / Public.
  - Edit: owner, team or op (`RiftTeams.mayEdit`).
  - A player without use rights can't walk through another player's portal.
  - CC acts as the owner.
- **Config** (`draconicascension-pedestal.toml`), as in the plan's table:
  - Spots and portals: spots 1/4/8/10, width 3/3/2/1, height 3, ringRadius 3, crossDimension F/F/T/T, openTicks 200.
  - Costs: holdOpen 20,000 OP/t, opening 50,000 + 25 per block, cross-dimension x4.
  - Power: buffer 10M, capacitorFeed / riftFeed 256k OP/t.
  - Loading and landing: loadTimeout 200, landingSearchRadius 4, maxSafeFall 3, ticket radius 1, ticket linger 100.
  - Passengers: bringPets, petRadius 16, leashRadius 10, allowMobs false, arrivalCooldown 60.
  - Rules: respectWards, respectFtbClaims, defaultAccess TEAM, maxPoints 0.
- **Rules:**
  - Paid up front, full refund on a failed check or load timeout.
  - Hold-open closes when the buffer is dry, after a 3 s warning.
  - Several portals may be open at once, each paying.
  - "Next opening in ~N s" uses the 5 s average input.
  - Redstone 15 while loading or open. Comparator 8 loading / 15 open / 0 idle.
  - CC: getPoints, getSpots, open(name), openSpot(n), close, getEnergy / getMaxEnergy, status.
  - Two-way return portal as the plan says.
  - Dislocator slot: a plain Dislocator adds its one point; an Advanced Dislocator adds its whole list (duplicates
    skipped); bound and player dislocators are refused.
- **"Add this pedestal":** a "listed" toggle puts the pedestal in its team's directory, plus "add from team pedestals".
  The point lands 2 blocks in front of that pedestal, facing it.
- **One portal:** 1 wide x 3 tall against the front face.
- **Screen:** a minimal 320x240 test screen (ScreenKit) showing the first 100 points; job 06 replaces it and adds
  paging. The server side is built as JSON actions, as the plan lists.
- **Art:** DA-drawn (procedural) pedestal textures. The portal reuses DE's portal models by reference. No DE pixels are
  copied or retinted.
- **Room for 06-08** exactly as the plan's section 5 describes.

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
