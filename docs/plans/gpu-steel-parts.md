# Crystal parts from GPU buffers (#359)

Follow-up of #260 (batched aurora draws) and #365 (static meshes). The bench showed the far look still cost about 7 ms
at 200 crystals, and that cost was CPU vertex work: each frame the still steel parts were written again, vertex by
vertex, through the pose (a Rift Crystal about 3,300 vertices: two steel rings and the rim at about 1,024 each).

Owner's look decision (2026-12-11): an exact match of today's look. Anything that cannot match stays behind a switch
that is off by default, with what differs written down here. Owner's look check (2026-12-18, "They look fine"): "GPU
glass" (#431) and the Compact Energy Core's "GPU shell" (#596) are on by default too; see "Default on" below.

## What it does

- `client/SteelDraw`: the first time a still part (a `CachedGeo` model: a ring, the Rift rim, the Solar posts) is
  drawn in the level, its vertices go into a GPU buffer, in its own space. Each frame the block renderer lists it with
  the pose the old path used (`CachedGeo.submit` calls `SteelDraw.take`). After the solid features (entities, block
  entities; NeoForge's `AfterOpaqueFeatures` stage) every listed part is drawn in one render pass, one draw per part
  with its own uniform block (`DASteel`: the part's matrix, normal matrix and whether its normals are trusted).
- The pipeline is a twin of Minecraft's: `RenderPipelines.ENTITY_SOLID.toBuilder()` with only the vertex shader and
  the vertex format changed. So the same texture and sampler (read from the render type), light map, overlay texture,
  culling, depth test and write, blend, Minecraft's own fragment shader (`core/entity.fsh`), and the light directions,
  fog, projection and model-view uniforms of the solid feature pass.
- The vertex shader (`shaders/core/steel_gpu.vsh`) is Minecraft's `core/entity.vsh` line for line, except that it
  places the vertex (`PartModel * Position`) and turns the normal (`PartNormal`, normalised unless the pose's normals are
  trusted, as `PoseStack.Pose.transformNormal` does) and then rounds the normal to the byte the old path wrote
  (`BufferBuilder`: `(int) (n * 127)`), so the light from the two light directions comes out the same.
- Colour (tier colours, the #370 FarTint channel cap), uv, overlay (`NO_OVERLAY`) and light (the parts carry
  `0xF000F0`, full bright, as before: they never used the block's light) are copied from the cached vertices into the
  buffer, so they are the old values. The fog is worked out from the placed position, as before.
- Not used: in a GUI (icons, screen previews: another collector, or outside the level window), with a shader-pack mod
  (Iris swaps the entity pipelines), or for a model with a shader batch (the aurora: #260 already batches it).
- Meshes are kept per model (identity), freed when not drawn for 600 frames once more than 1,024 are kept.

## Why not #365's buffers as they are

#365 (`deco/client/DecoFarDraw`) bakes block quads in the chunk vertex format and draws them with the terrain
pipelines: one light per crystal and the up shade baked into the vertex colour, the look of a block model. The steel
parts are lit as entities (`entitySolid`: the two light directions on the normal every frame, overlay, light map), and
they turn, so that lighting cannot be baked. The structure is reused (a GPU buffer per mesh, one uniform block per
crystal, one pass with `drawMultipleIndexed`), the lighting is not.

## Exact match, per part

| Part | Switch | Exact? |
|---|---|---|
| Rift rings (2), rim | `gpuSteel` (on) | Yes (same maths; see "float rounding") |
| Solar posts and both gimbal rings | `gpuSteel` (on) | Yes |
| Field ring | `gpuSteel` (on) | Yes |
| Ward rings (2), the Decorative Crystal's rings and posts (Rift, Field, Ward, Solar styles) | `gpuSteel` (on) | Yes |
| Solar shell and gems (see-through, #431) | `gpuSteel` or `gpuGlass` (on) | No: draw order (owner accepted) |
| Rift tint, far-look crystals (the Solar core's too), Catalyst flats (see-through) | `gpuGlass` (on since 2026-12-18) | No: draw order (owner accepted) |
| Compact Energy Core shell (see-through, #596) | `compactCore.gpuShell` and `gpuSteel` (on since 2026-12-18) | No: draw order (owner accepted) |

Float rounding: the card may add the matrix terms in another order than JOML does on the CPU (or fuse them), so a
position can differ in its last bit (about 1e-7 of a block, far under a pixel) and, at an exact rounding edge, a normal
byte by one step (a light change under half a percent on that vertex). The GL driver's reading of a normalised byte
(byte / 127 on GL 4.2 and later drivers) is assumed for the old path; a driver using the older (2c + 1) / 255 rule would
light the old path's normals a hair differently. The shot run below decides: the GPU and CPU shots should compare SAME.
If they do not, set `LookConfig.GPU_STEEL_DEFAULT` to false before merging and look at the diff image.

What differs with "GPU glass" on (why it was off until the owner's look check):

- The old path wrote every see-through quad of the frame into one buffer per render type and sorted the quads back to
  front (`sortOnUpload`), across all crystals. The GPU path sorts whole parts back to front; a part's own quads keep their
  captured order. Where see-through parts overlap (the Solar shell around its far-look core, two crystals behind each
  other, a part's own back and front faces) the blend order can differ.
- The old path drew them in the translucent feature pass, among other see-through entities and block entities; the GPU
  path draws them right after that pass (still before translucent terrain such as water), so over other see-through
  features rather than mixed with them.

## Default on (2026-12-18)

The owner turned on "GPU glass" (`crystals.gpuGlass`, #431) and "GPU shell" (`compactCore.gpuShell`, #596) in a test
client and checked the see-through sorting in game: "They look fine". Both defaults are now true
(`LookConfig.GPU_GLASS_DEFAULT`, `LookConfig.CORE_GPU_SHELL_DEFAULT`). A client config file that already exists keeps
the value it has (NeoForge only writes a default into a new file or a missing key), so a player who had them off keeps
them off. The bench still compares off and on: the `_steel_cpu` steps and `crystals_200_far_glass_cpu` set "GPU glass"
off for their step, and `compact_cores` / `de_generator_sinks` set "GPU shell" off against their `_gpushell` twins.

## Proof

- `SteelMathTest` (unit): the shader's twin (`client/SteelMath`) against the old path's maths: normal bytes against
  `BufferBuilder`'s formula, a turned ring's positions and normals bit for bit, the vertex layout and the uniform block
  (std140, and the shader's block read from the GLSL), and the shader's lines.
- In game (`tools/run_client_bench.py --shots`, docs/BENCH.md): every listed part's vertices written both ways (the old
  way through Minecraft's own `BufferBuilder` with the old pose) and compared byte for byte; the shots with the switch
  on and off, compared pixel by pixel.
- FPS: the bench steps `crystals_200_steel_cpu`, `crystals_200_far_steel_cpu` and `crystals_200_far_glass_cpu` (it was
  `crystals_200_far_glass_gpu` while "GPU glass" was off by default).

## Fix after the first PC run (2026-12-11)

The first shot run crashed at its first GPU frame: `SteelDraw` looked up the parts' textures while its render pass was
open, and a texture's first load writes to the card, which is refused while a pass is open. Now `draw` prepares
everything first (textures and samplers, the uniform blocks, the model view block, the index buffer) and
`recordPass` only binds and draws; textures are also loaded once when a part's mesh is made. `SteelDrawPassTest`
reads `SteelDraw` and fails if the pass calls anything outside its bind-and-draw list.

## Tinted parts (#425)

The Compact Energy Core's inner sphere is solid but takes a new tint and light every frame (dim when empty, its
brightness pulses). It now goes to the card too: one mesh for every core, and the part's uniform block carries the
tint and light (`PartFlags.y` = tinted, `PartFlags.zw` = the light's two shorts, `PartTint` = the colour as byte / 255),
which the shader uses instead of the buffer's colour and light (`CachedGeo.submitTinted`, `SteelDraw.takeTinted`).
The core's rings go to the card while the core is empty or full (their size comes from the fill, so a filling core
keeps the per-frame rings instead of making a mesh every tick). The in-game check compares a tinted part against the
old path with its tint and light. `SteelMathTest` checks the tint's bytes and the shader's choice.

## Celestial pendant (#426)

The Celestial Manipulator's pendant metal and trim use the same tinted parts: two meshes for every tier (the tier
colour is the tint, the block light the part's light), placed with the pendant's pose (move, turn, even scale). The
glass is captured once per tier and drawn as before (on the card only with "GPU glass"). Icons and the Decorative
Crystal's screen previews keep the old path, as for every part. The in-game check covers the pendant like any other
tinted part.

## Solar glass (#431)

Owner decision (2026-12-12): "go on GPU glass for Solar Crystals." After #426 the Solar Crystal was the slowest idle
crystal on the client bench (200 units: 330.1 avg / 212.3 1% low FPS, empty world 2290); what was left was its
see-through shell and corner gems, written and sorted on the CPU every frame (the crystal model is 24 triangles,
96 vertices a part: the shell plus one gem per link, 192 vertices for a Drake crystal up to 480 for a Chaotic one).

- The Solar renderer hands the shell and the gems to `CachedGeo.submit(..., glassOnCard)`, which lists them with
  `SteelDraw.takeGlass`: the GPU glass draw whatever "GPU glass" says. Nothing else uses it: "GPU glass" keeps its
  meaning for every other see-through part (on by default since 2026-12-18), the Solar core included (the far look's plain crystal;
  near, the aurora batch of #260).
- On with "GPU steel" (on by default) or "GPU glass" (`LookConfig.solarGpuGlass`, rule `SteelMath.solarGlassOnCard`).
  With "GPU steel" off the whole Solar Crystal is the old path again, so one switch still compares old and new.
- The shell and gem colours are fixed per tier and lit/dim (one captured model each, full bright), so no tint is needed:
  the meshes are the same cached models the old path wrote, colour and light copied from them.
- The old path where the card cannot run, as for every part: icons and the item (`SolarItemRenderer`, CCL), screen
  previews and exports (another collector), outside the level window, a shader-pack mod.
- What differs, accepted by the owner: the shell and gems now draw after the see-through features, each part sorted as
  a whole (farthest first) with its own faces in captured order. So the shell draws over the core and the status glow
  (before: sorted face by face among them), over other see-through entities and block entities near it, and in another
  order against other crystals' glass behind or in front of it. Translucent terrain (water, stained glass) still draws
  after, as before.
- Check: the bench shot run has `shot_solar_glass_gpu` ("GPU steel" on, Solar glass on the card, "GPU glass" off). Its
  in-game check line ends with `Solar glass (#431) N parts, M vertices, K differ` (position, normal, colour, uv,
  overlay, light against the old path; K should be 0, or only last-bit position differences as for the steel parts:
  see "Float rounding" above and the line's largest). `shot_steel_gpu` and `shot_steel_cpu` keep the Solar glass on
  the old path, so that pair still compares the steel parts alone and should still say SAME.
- Tests: `SolarGpuGlassTest` (the switch rule, only the Solar shell and gems choose glass, the fallbacks), `BenchPlanTest`
  (the new shot step).
