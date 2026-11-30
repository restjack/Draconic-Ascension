# Job 14: Pedestal and portal redesign ("Riftglass")

**Size:** medium-large. **Start from:** `release/1.7.0`. **New branch:** `feat/pedestal-riftglass`.
**Design (read it all first):** `docs/jobs/14-riftglass-design.md` (v3). **New textures:** `docs/jobs/14-assets/`.
**Code:** `pedestal/` (`PedestalLogic`, `PedestalTile`, `PedestalPortalBlock`, `PedestalPortalTile`, `Pedestals`),
`pedestal/client/PedestalRenderer.java`, `picture/client/PortalPictureRenderer.java`, the tablet's portals
(`tablet/TabletPortals.java`, which reuse the same portal cells), and the pedestal and portal blockstates and models.

## Why

Eli's first in-game test of 1.7.0 (2026-11-30, DA Test instance) found that the pedestal's portals look broken:
- Thick, solid black slabs (DE's 8 px portal model with its near-black texture, without DE's swirl particles).
- Not lit, so they vanish at night.
- Only 1 of 5 open portals showed its far-side picture, faintly. The others had no snapshot yet, so nothing covered
  the black.
- They stand on a square ring. The original mockup had a circle of radius 3.

Eli then had four AI design entries made (Gemini, AI Studio, ChatGPT, Fable) and picked Fable's "Riftglass" design,
with two changes he asked for. Its final version (v3) is the design note above.

## Decided (Eli, 2026-11-30)

- **Build Riftglass v3 as written in the design note.** Main points:
  - Portal cells keep an **empty block model**. Everything visible is drawn by a renderer, full bright, never black,
    with the Riftglass swirl surface (`14-assets/portal_swirl.png`) behind the picture.
  - **Circle of radius 3:** the visible pane of every portal stands **along the circle, facing the pedestal, at any
    angle** (Eli's change: the panes must line up with the ring). The walk-through trigger cells stay ordinary grid
    blocks underneath. One lead cell per portal draws the whole pane. The design note gives the spot table, the
    trigger footprint rule and the culling box.
  - **Pedestal in the stepped style** Eli liked from the Gemini entry: small block-model pieces that alternate dark and
    grey so the face shading shows, tier only in the trim, and an **orb on top as the power crystal**. DE's relay beam
    lands on the orb: `CrystalPort` height 1.1 → 1.36. The Dislocator floats between the claws under the orb.
  - Power states (filling / low / not linked), gauge, Rift ring, floor ring and spot markers as in the note.
- **The tablet's portals** use the same cells, so they get the same look. Say in the plan if the angled pane or the
  circle layout does not fit them, and how you would handle that.
- **Surface options:** ship Riftglass only. Ripple and Starfield are mockup alternatives, not config options.
- **Cut order:** if it gets big, follow the design note's "If time is short" list. Its first two items (the look fix
  and the circle) are the must-haves.
- The mockup page itself (`pedestal-fable.html`) has DE textures inlined, so it is **not** in the repo. Eli has it in
  his Nextcloud mockups folder. Everything you need is in the design note.

### Decided in step 1 (Eli 2026-11-30, all recommendations; the 16 clash workarounds approved)

The full approved plan is in `docs/jobs/14-plan.md`. Build exactly that. Answers:
1. A decorative Advanced Dislocator in the cradle, no slot.
2. Fallback when the circle doesn't fit: trim up to 4 px, then 1 cell narrower, then the square ring.
3. Draconic spot 1 sits dead ahead of the front.
4. The picture is flipped on the outer face, so it reads correctly from both sides.
5. Power states:
   - not linked = no crystal link, no Rift channel and no capacitor;
   - low = stored OP below 50,000 (the base opening cost);
   - otherwise filling.
6. The gate is 0.3 half-width, plus the swept old-to-new position test.
7. Don't ship the ripple texture. The swirl shows until the picture arrives.
8. Keep one-portal mode: a 14 px pane in front, facing out.
9. Delete the old per-cell slicing now: `PortalFace`, the slice bytes, `PortalPictureRenderer`.
10. Job 13 is merged into `release/1.7.0` first (65ff3ae). Build on that, and keep job 13's `PedestalShapes` working with
    the new renderer.

## Not decided yet (answer in the step-1 plan)

1. Anything in the design note that clashes with the code as it is on `release/1.7.0`: names, render types that don't
   exist in 26.1.2, the `PedestalRenderer` state, the portal tile sync.
2. Picture slicing on an angled pane spanning several cells (`PictureRules`, `PortalFace.look`): does it still hold?
3. Trigger footprint for angled panes: does it match the note's rule, and are there spots where a player can walk past
   a pane edge without teleporting?
4. Save compatibility: portals that are open when an old world loads, and pedestals placed in 1.7.0. Anything to
   migrate?
5. Unit tests: the circle layout table pinned per tier (the note's table), plus anything else you would add.
6. The files you will add or change, and a size estimate per part.

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read the design note and the code on `release/1.7.0`, then reply to the
hub with the files to change, a one-line answer to each point above, and anything that clashes. Then stop: the hub
takes the open points to Eli and replies. **Step 2** (build) starts only after that reply.

**Queue:** this runs after job 13, per the queue rules in `README.md`. Eli asked for it to go next.

## Done means

- Built on `feat/pedestal-riftglass`, tests pass, report to the hub with the commit.
- An in-game check list for Eli: each tier at night and by day, open / load / picture / close, the angled panes
  lining up with the ring, walking through an angled portal at its edges, low and not-linked power, relay beam on
  the orb, Rift link, and the tablet's portals.
