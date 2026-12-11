# Batched crystal draws (#260)

Status: **built** on branch `ui/260-batched-crystals`, against Brandon's Core port.7 (one new method, below). Not seen
in game yet: the build server has no display. The owner's PC runs the FPS bench (`docs/BENCH.md`), which now also
measures the old way in the same run.

## What a crystal costs now (main ac568a05, from the code)

The bench on the owner's PC (RTX 5070): 0.43 ms a frame with no crystals, 9.05 ms with 200 (about 0.043 ms each), and
7.59 ms with the same 200 in the far look. The 200 are 50 each of Rift, Field, Solar and Decorative crystals.

**Animated look** (DA's aurora shader, `client/AuroraShader`), for each Rift, Field, Solar core, Ward, Catalyst and
Fusion Conductor crystal inside "Animated range", every frame:

| What | Per crystal |
|---|---|
| render types | 2 new ones: `ShaderDraw.capture` at extraction (`CachedGeo.frame`), `ShaderDraw.withPose` at submit (`ExtractedModel.submit`) |
| parameter blocks | 2 copies of the 176-byte block in Brandon's Core's weak maps, plus the matrices around them |
| draw calls | 1: a render type the buffer source has not seen ends the batch before it, so each crystal is its own draw |
| per draw | a vertex upload, the dynamic-transform uniforms, a render pass (pipeline, samplers, scissor), and a new GPU uniform buffer made and freed (Brandon's Core's mixin in `RenderType.draw`) |
| vertices | the cached crystal (about 100), sent as they are; the shader places them |
| order | no sorting: the per-crystal types are keys of a hash map, so the crystals draw in a random order each frame |

**Far look** (past "Animated range", or "Animated crystals" off): the crystal in `crystal_far.png`
(`entityTranslucent`). Minecraft keeps one render type per texture, so every far crystal of every kind is already in
**one** draw, sorted by Minecraft (translucent types sort their quads). It has no render type, uniform buffer or CCL run
of its own; `CachedGeo.frame()` hands back the same model each frame, so nothing is allocated. What it still costs is
CPU work per vertex: each of its about 100 vertices is placed by the pose and written element by element.

So the far look's 0.036 ms a crystal is mostly not the crystal. The other parts of each block are written the same way
every frame (`CachedGeo.submit` through Brandon's Core's `ExtractedModel.submit`), and they are far bigger:

| Block | Vertices a frame (besides the crystal) |
|---|---|
| Rift Crystal | two steel rings and the portal rim (32 segments, 4 faces, both windings: 1024 each), the tint fan (128), the starfield (128) |
| Solar Crystal | the shell and four gems (5 x about 100), the posts, two steel rings (1024 each) |
| Field Crystal | one steel ring (24 segments: 768) |
| Decorative | a baked block model; the spinning ones through Minecraft's block model path |

About 350,000 vertices a frame for the bench's 200, each placed through a matrix, its normal turned, and written
into Minecraft's buffer on the CPU, in Minecraft's shared draws per texture (`entitySolid` steel, rim, tint). A
stand-alone timing of Brandon's Core's vertex loop on the build server (the same Minecraft classes, a reused buffer,
358,400 vertices of a steel ring): about 40 ns a vertex, so about 14 ms on the build server's CPU for what the bench
draws; the owner's faster CPU fits the 7.2 ms of the far step. The status glows, Ward / Field lines and the starfield
are a few vertices each.

So the far look needs no batching (it is one draw already). What it costs per crystal is the CPU vertex work of the
whole block, which batching the crystal cannot remove. A one-call vertex write (`addVertex` with all eleven values,
the same bytes) was tried and timed: 37.7 ns against 40.2 ns a vertex, about 6%, so it was left out. The real fix is a
follow-up (below).

## The design

1. **Animated look: one draw for up to 128 crystals** (`client/AuroraBatch`, `client/AuroraBatchLayout`).
   - The first crystal of a frame opens a draw: one render type made by the new Brandon's Core method
     `ShaderDraw.capture(type, entries)`, with the shader's clock taken once. The next crystals join it.
   - What each crystal had in its own parameter block goes in an entry after the shared block: the model matrix (the
     same pose `withPose` wrote), the tier colour, the distance factor, and the y flip of upside-down crystals (Rift).
     96 bytes an entry; 128 entries plus Brandon's Core's 176 bytes is 12,464 bytes, under the 16,384 every OpenGL 3.3
     card allows for a uniform block. A 129th crystal opens a second draw.
   - The vertices are the cached crystal's, untouched; UV0.x carries the entry's index (the shader never read UV0).
   - The GLSL is the same file with a `DA_BATCHED` define: the vertex stage reads its crystal's entry, and hands the
     colour and distance to the fragment stage as flat values. The fragment maths is the same text.
   - Brandon's Core change (port.7): `ShaderDraw.capture(RenderType type, ByteBuffer extra)` uploads `extra` right after
     the shader's block when the type draws. Nothing else in Brandon's Core changed.
2. **Far look:** unchanged; it is one draw already (see above).
3. **Switch:** client config `batchedDraws` in `[crystals]` (default true). False gives the old per-crystal path, so
   the owner can compare in game; the bench measures both in one run (`crystals_200` and `crystals_200_unbatched`).

## Draw calls per frame, N crystals in the animated look (by the code)

| | Before | After |
|---|---|---|
| aurora crystal draws | N | ceil(N / 128): 1 for up to 128, 2 for 200 |
| render types made | 2N | ceil(N / 128) |
| GPU uniform buffers made and freed | N | ceil(N / 128) (12,464 bytes each instead of 176) |
| far-look crystal draws | 1 | 1 (unchanged) |

The steel, rim and tint parts were already in Minecraft's shared draws per texture, before and after.

## What stays the same

- The look: the same GLSL maths, the same colours (the same floats, now per crystal), the same clock (taken once a
  frame instead of once a crystal, from the same render time), the same matrices to the float, the same far switch at
  "Animated range", and the same far look. Both are checked by unit tests where no graphics card is needed
  (`AuroraBatchTest`: entry packing, the GLSL block against the Java offsets, grouping into draws, draw order, and the
  batched vertices against the old ones, float for float).
- The item paths (hand, GUI, ground) still draw one crystal at a time (`CrystalCache.bind`); they are few.
- Everything else of each block, and all of Brandon's Core's existing API.

**Translucency:** the aurora was never sorted before (one hash-map key per crystal, so a random order). Now each draw
writes its crystals farthest first, so a near crystal blends over a far one inside a draw; across two draws (more than
128 crystals) the order is the order the blocks were submitted. The pipeline still writes depth, as before. Within one
crystal nothing changed (its quads keep their cached order). The far look is still sorted by Minecraft as before.

## Picked for the owner

- **Entries per draw:** picked 128 (fits the smallest block size OpenGL allows, 16 KB). Other options: 512 (one draw
  for up to 512, but needs a 48 KB block; all current desktop cards allow 64 KB, the OpenGL minimum is 16 KB); an
  instanced draw (needs a new vertex format and changes to Brandon's Core's draw path).
- **Per-crystal values in a uniform block** rather than vertex attributes: picked the block (the vertices stay the
  cached ones, float for float, and no custom vertex format is needed). Other option: colour and distance in a vertex
  colour (8 bits each: a small colour change) and positions placed on the CPU.
- **Order inside a draw:** picked farthest first (cheap, at most 128). Other option: submit order, as random as before.
- **Far look:** left as it is (already one draw; a leaner vertex write measured only 6%). Other options: the follow-up
  below (steel parts from GPU buffers, a shader of DA's own), or fewer ring vertices (a look change).

## Left after this job

- [ ] The owner's bench run on the PC: `crystals_200` against `crystals_200_unbatched`. By the code, expect at most
      about the 1.5 ms the far step saved (the aurora draws' own cost), not the whole 8.6 ms: most of that is the
      steel parts' vertex work (see the follow-up).
- [ ] An in-game look check with "Batched draws" on and off: same ribbons, colours and far switch; crystals seen
      through other crystals; a Rift crystal's ribbons still drift up.
- [ ] With a shader pack (if one is used): the batched pipeline is a new pipeline like the old one; check it draws.

## Follow-up (suggested issue, needs the owner's call on the look)

The steel rings, Rift rim and tint, Solar shell, gems and posts are rebuilt into Minecraft's buffers on the CPU every
frame, about 3,000 vertices for a Rift Crystal and 2,700 for a Solar Crystal, near or far. Keeping them in GPU buffers
made once, drawn with a matrix per block like the aurora entries here, would remove most of the far step's 7 ms. It
needs DA's own lit-steel shader that matches Minecraft's `entitySolid` light and overlay (a look risk), so it is a
separate job.