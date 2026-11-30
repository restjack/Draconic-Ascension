# Job 08: Portal snapshots (Section C)

**Size:** medium. **Start from:** `feat/tablet` (job 07, reviewed). **New branch:** `feat/portal-snapshots`.
**Spec:** the snapshot part of the Pedestal item in `docs/DESIGN-BACKLOG.md`.

## Decided

- A portal shows a **snapshot** of the far side, **per player, stored on the client**. The first one is taken
  automatically when the point is saved; **Refresh** retakes it on the next visit. The tablet has "Capture view".
- Snapshot code may be copied from Evo Tweaks (public repo `restjack/Evo-Tweaks`, same author, its portal snapshots);
  DA must not depend on Evo Tweaks.

### Decided in step 1 (Eli, recommendations taken)

Everything in `docs/jobs/08-plan.md` (pictures 192x128 PNG per server and point, 400 per server / 64 MB / 32 loaded;
a textured quad on the portal; day/night tint and the stale badge yes). The 6-face cubemap costs real FPS and is left
for Eli.

## Not decided yet

1. Image size/format, where on disk (per server, per point), and a cap on disk use.
2. How the image is drawn on the portal (shader vs. textured quad) and its FPS cost.
3. Ideas, yes or no each with the cost: 6-face cubemap so it looks live; day/night tint; "stale" badge.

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
