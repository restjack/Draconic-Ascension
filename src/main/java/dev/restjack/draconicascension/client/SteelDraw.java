package dev.restjack.draconicascension.client;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.brandonscore.client.shader.ShaderDraw;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.ScissorState;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.LookConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #359: the crystals' still parts from GPU buffers. A part that never changes shape (a steel ring, the Rift rim, the
 * Solar posts: a {@link CachedGeo} model) used to be written again every frame, vertex by vertex, through the pose
 * ({@code ExtractedModel.submit}): about 3,300 vertices a Rift Crystal. Now its vertices go to a GPU buffer once, in its
 * own space, and each frame the block renderer only lists it with its pose ({@link #take}); after the solid features
 * (entities, block entities) all listed parts are drawn in one render pass, one draw per part with its own matrix.
 * <p>
 * The same look: the part keeps Minecraft's pipeline state (entity solid: its texture, light map, overlay, culling,
 * depth), Minecraft's fragment shader ({@code core/entity.fsh}) and the light, fog and matrix uniforms of the solid
 * feature pass. Only the vertex shader is DA's ({@code core/steel_gpu.vsh}): Minecraft's entity vertex shader with the
 * part's pose applied on the card. The pose is the one the old path used ({@link #place}), and the normal is
 * rounded to the byte the old path wrote, so the light from the two light directions is the same; colour, overlay and
 * light come from the buffer as the old path wrote them. {@code SteelMathTest} holds the maths against the old path.
 * <p>
 * Switches: "GPU steel" ({@link LookConfig#gpuSteel}, on) for the solid parts. "GPU glass" ({@link LookConfig#gpuGlass},
 * off) does the same for the see-through parts (entity translucent and translucent emissive: Rift tint, Solar shell
 * and gems, the far-look crystals, the Catalyst's flat parts), drawn after the see-through features, farthest part
 * first. That one is not the same look in every case: the old path sorted every see-through quad of the frame by
 * distance (across crystals), and drew them among the other see-through features; here a part's quads keep their order
 * and the parts draw after all other see-through features. So it stays off. #431: the Solar Crystal's shell and gems
 * are the exception the owner chose: they come here through {@link #takeGlass} whatever "GPU glass" says
 * ({@link LookConfig#solarGpuGlass}).
 * <p>
 * Only in the level (between the opaque blocks and the solid features, the window in which block entities submit) and
 * only for the level's own collector: a GUI icon or a screen preview keeps the old path. Not with a shader-pack mod
 * (Iris), which replaces the entity pipelines. Render thread only. Design and the exact-match notes:
 * docs/plans/gpu-steel-parts.md.
 */
public final class SteelDraw {
    private SteelDraw() {}

    /** The uniform block with each part's pose ({@code shaders/core/steel_gpu.vsh}). */
    static final String BLOCK = "DASteel";
    static final int UBO_SIZE = SteelMath.UBO_BYTES;
    static final Identifier SHADER = Identifier.fromNamespaceAndPath(MODID, "core/steel_gpu");

    /** Kept meshes past this many are dropped when not drawn for {@link #STALE_FRAMES} frames. */
    static final int CACHE = 1024;
    static final int STALE_FRAMES = 600;

    private static VertexFormat format;
    private static final Map<RenderPipeline, RenderPipeline> PIPELINES = new IdentityHashMap<>();

    /** The vertex format: Minecraft's entity format with the normal as three floats (rounded on the card, as the CPU did). */
    static VertexFormat format() {
        if (format == null) {
            VertexFormatElement normal = VertexFormatElement.register(VertexFormatElement.findNextId(), 0, VertexFormatElement.Type.FLOAT, false, 3);
            format = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR)
                    .add("UV0", VertexFormatElement.UV0).add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2)
                    .add("Normal", normal).build();
        }
        return format;
    }


    /** Minecraft's pipelines a part may use, and DA's twin of each (the same state, DA's vertex shader). */
    private static RenderPipeline twin(RenderPipeline base) {
        if (PIPELINES.isEmpty()) {
            for (RenderPipeline p : List.of(RenderPipelines.ENTITY_SOLID, RenderPipelines.ENTITY_TRANSLUCENT, RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE)) {
                String name = p.getLocation().getPath().replace("pipeline/", "");
                PIPELINES.put(p, p.toBuilder().withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/steel_gpu_" + name))
                        .withVertexShader(SHADER).withVertexFormat(format(), VertexFormat.Mode.QUADS)
                        .withUniform(BLOCK, UniformType.UNIFORM_BUFFER).build());
            }
        }
        return PIPELINES.get(base);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterRenderPipelinesEvent e) -> {
            twin(RenderPipelines.ENTITY_SOLID);
            for (RenderPipeline p : PIPELINES.values()) e.registerPipeline(p);
        });
        NeoForge.EVENT_BUS.addListener(SteelDraw::onAfterOpaqueBlocks);
        NeoForge.EVENT_BUS.addListener(SteelDraw::onAfterOpaqueFeatures);
        NeoForge.EVENT_BUS.addListener(SteelDraw::onAfterTranslucentFeatures);
        NeoForge.EVENT_BUS.addListener(SteelDraw::onAfterLevel);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> endFrame());
    }

    /** {@code PoseStack.Pose.trustedNormals}: private in Minecraft, read once per part (null: could not be read). */
    private static final Field TRUSTED = trustedField();

    private static Field trustedField() {
        try {
            Field f = PoseStack.Pose.class.getDeclaredField("trustedNormals");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** True when the pose's private trusted-normals flag could be read (else the old path is kept). */
    public static boolean ready() {
        return TRUSTED != null;
    }

    /**
     * The part's pose, as the old path made it: {@code pose} with {@code mat} multiplied on (null = none). Writes its
     * matrix and normal matrix into {@code model} and {@code normal}; returns whether its normals are trusted. The pose
     * stack is left as it was.
     */
    public static boolean place(PoseStack pose, Matrix4fc mat, Matrix4f model, Matrix3f normal) {
        pose.pushPose();
        if (mat != null) pose.mulPose(mat);
        PoseStack.Pose p = pose.last();
        model.set(p.pose());
        normal.set(p.normal());
        boolean trusted = trusted(p);
        pose.popPose();
        return trusted;
    }

    static boolean trusted(PoseStack.Pose p) {
        try {
            return TRUSTED.getBoolean(p);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ meshes

    /** One part on the card: per batch its render type, vertex buffer and index count. {@code glass}: see-through. */
    private static final class Mesh {
        final RenderType[] types;
        final GpuBuffer[] buffers;
        final int[] indexCounts;
        final boolean glass;
        long lastFrame;

        Mesh(RenderType[] types, GpuBuffer[] buffers, int[] indexCounts, boolean glass) {
            this.types = types;
            this.buffers = buffers;
            this.indexCounts = indexCounts;
            this.glass = glass;
        }

        void close() {
            for (GpuBuffer b : buffers) if (b != null) b.close();
        }
    }

    private static final Map<ExtractedModel, Mesh> MESHES = new IdentityHashMap<>();

    /** Whether the batches of {@code model} can be drawn from GPU buffers: 1 solid, 2 see-through, 0 not. */
    static int kind(ExtractedModel model) {
        int kind = 0;
        if (model.batches().isEmpty()) return 0;
        for (ExtractedModel.Batch b : model.batches()) {
            RenderType t = b.type();
            if (ShaderDraw.hasParameters(t) || t.mode() != VertexFormat.Mode.QUADS || b.vertices().size() % 4 != 0) return 0;
            RenderPipeline p = t.pipeline();
            int k = p == RenderPipelines.ENTITY_SOLID ? 1
                    : p == RenderPipelines.ENTITY_TRANSLUCENT || p == RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE ? 2 : 0;
            if (k == 0 || kind != 0 && k != kind) return 0;
            kind = k;
        }
        return kind;
    }

    /**
     * The model's mesh, made on first use; null when it cannot go on the card or its switch is off (then nothing is
     * made or kept: a shader model is a new object each frame, so only models that go on the card are kept).
     */
    private static Mesh mesh(ExtractedModel model, boolean steel, boolean see) {
        Mesh m = MESHES.get(model);
        if (m == null) {
            int kind = kind(model);
            if (kind == 0 || kind == 1 && !steel || kind == 2 && !see || setup(model.batches().getFirst().type()) == null) return null;
            MESHES.put(model, m = build(model, kind));
        }
        if (m.glass ? !see : !steel) return null;
        m.lastFrame = frame;
        return m;
    }

    private static Mesh build(ExtractedModel model, int kind) {
        List<ExtractedModel.Batch> batches = model.batches();
        // #359: load each texture now (block entity submit, no render pass open), so the draw never meets a first load
        for (ExtractedModel.Batch b : batches) {
            RenderSetup setup = setup(b.type());
            if (setup != null) setup.getTextures();
        }
        RenderType[] types = new RenderType[batches.size()];
        GpuBuffer[] buffers = new GpuBuffer[batches.size()];
        int[] counts = new int[batches.size()];
        for (int i = 0; i < batches.size(); i++) {
            ExtractedModel.Batch b = batches.get(i);
            types[i] = b.type();
            if (b.vertices().isEmpty()) continue;
            ByteBuffer data = MemoryUtil.memAlloc(b.vertices().size() * SteelMath.VERTEX_BYTES);
            try {
                write(b.vertices(), data);
                data.flip();
                buffers[i] = RenderSystem.getDevice().createBuffer(() -> "Draconic Ascension crystal part", GpuBuffer.USAGE_VERTEX, data);
            } finally {
                MemoryUtil.memFree(data);
            }
            counts[i] = b.vertices().size() / 4 * 6;
        }
        return new Mesh(types, buffers, counts, kind == 2);
    }

    /** The vertices in {@link #format()} ({@link SteelMath#vertex}). */
    static void write(List<ExtractedModel.Vertex> vertices, ByteBuffer out) {
        for (ExtractedModel.Vertex v : vertices)
            SteelMath.vertex(out, v.x(), v.y(), v.z(), v.color(), v.u(), v.v(), v.overlay(), v.light(), v.nx(), v.ny(), v.nz());
    }

    // ------------------------------------------------------------------ this frame's parts

    private static final class Part implements DynamicUniformStorage.DynamicUniform {
        Mesh mesh;
        ExtractedModel source;
        final Matrix4f model = new Matrix4f();
        final Matrix3f normal = new Matrix3f();
        final float[] m = new float[16], n = new float[9];
        boolean trusted;
        /** #425: every vertex drawn in {@link #argb} with {@link #light} ({@link CachedGeo#submitTinted}). */
        boolean tinted;
        int argb, light;
        float distSq;
        /** Only while {@link #check} runs: the pose the old path would have used (a copy). */
        PoseStack.Pose oldPose;

        /** #431: listed through {@link #takeGlass} (the Solar glass); counted on its own in {@link #check}. */
        boolean chosen;

        @Override
        public void write(ByteBuffer buffer) {
            SteelMath.uniform(buffer, model.get(m), normal.get(n), trusted, tinted, argb, light);
        }
    }

    private static Part[] solid = new Part[0], glass = new Part[0];
    private static int solidCount, glassCount;
    /** True between the opaque blocks and the solid features: the window in which block entities submit. */
    private static boolean open;
    private static long frame;
    private static DynamicUniformStorage<Part> uniforms;

    /**
     * Called by {@link CachedGeo#submit} for a model placed by {@code mat} (null = none): lists it for this frame's GPU
     * draw and returns true, or returns false for the old path (switch off, not in the level, a model that cannot go on
     * the card).
     */
    public static boolean take(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat) {
        return take(pose, collector, model, mat, false, 0, 0, false);
    }

    /**
     * #431: as {@link #take(PoseStack, SubmitNodeCollector, ExtractedModel, Matrix4fc)}, for a see-through part whose
     * renderer chose the card (the Solar Crystal's shell and gems, {@link LookConfig#solarGpuGlass}): taken even with
     * "GPU glass" off. Still false outside the level, for another collector (icons, screen previews), with a shader-pack
     * mod, or for a model that cannot go on the card; the caller then writes it as before.
     */
    public static boolean takeGlass(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat) {
        return take(pose, collector, model, mat, false, 0, 0, true);
    }

    /**
     * #425: as {@link #take(PoseStack, SubmitNodeCollector, ExtractedModel, Matrix4fc)}, for a model drawn with every
     * vertex's colour and light replaced ({@link CachedGeo#submitTinted}): the shader takes {@code argb} and {@code light}
     * from the part's uniform block instead of the buffer, so one mesh serves every tint.
     */
    public static boolean takeTinted(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat, int argb, int light) {
        return take(pose, collector, model, mat, true, argb, light, false);
    }

    /**
     * #596 follow-up: {@link #takeTinted} for a see-through model whose renderer chose the card (the Compact Energy Core's
     * shell with "GPU shell" on, {@link LookConfig#coreGpuShell}): taken even with "GPU glass" off, with the tint and light
     * from the part's uniform block, so one mesh serves every core. False where {@link #takeGlass} is.
     */
    public static boolean takeGlassTinted(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat, int argb, int light) {
        return take(pose, collector, model, mat, true, argb, light, true);
    }

    private static boolean take(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat, boolean tinted, int argb, int light,
                                boolean chosen) {
        if (!open || !ready() || shaderPackMod()) return false;
        boolean steel = SteelMath.steelOnCard(LookConfig.gpuSteel(), chosen), see = SteelMath.glassOnCard(LookConfig.gpuGlass(), chosen);
        if (!steel && !see) return false;
        Minecraft mc = Minecraft.getInstance();
        if (collector != mc.gameRenderer.getFeatureRenderDispatcher().getSubmitNodeStorage()) return false;
        Mesh m = mesh(model, steel, see);
        if (m == null) return false;
        Part p = next(m.glass);
        p.chosen = chosen;
        p.mesh = m;
        p.source = model;
        p.tinted = tinted;
        p.argb = argb;
        p.light = light;
        p.trusted = place(pose, mat, p.model, p.normal);
        if (checkPending) {
            pose.pushPose();
            if (mat != null) pose.mulPose(mat);
            p.oldPose = pose.last().copy(); // what ExtractedModel.submit's collector would have copied
            pose.popPose();
        } else p.oldPose = null;
        p.distSq = p.model.m30() * p.model.m30() + p.model.m31() * p.model.m31() + p.model.m32() * p.model.m32();
        return true;
    }

    private static Boolean shaderPackMod;

    /**
     * True with a shader-pack mod loaded (Iris): it swaps Minecraft's entity pipelines for its own, which DA's twin
     * pipelines would not follow, so the parts keep the old path there.
     */
    private static boolean shaderPackMod() {
        if (shaderPackMod == null) {
            net.neoforged.fml.ModList mods = net.neoforged.fml.ModList.get();
            shaderPackMod = mods != null && (mods.isLoaded("iris") || mods.isLoaded("oculus"));
        }
        return shaderPackMod;
    }

    private static Part next(boolean see) {
        if (see) {
            if (glassCount == glass.length) glass = grow(glass);
            return glass[glassCount++];
        }
        if (solidCount == solid.length) solid = grow(solid);
        return solid[solidCount++];
    }

    private static Part[] grow(Part[] a) {
        Part[] b = Arrays.copyOf(a, Math.max(64, a.length * 2));
        for (int i = a.length; i < b.length; i++) b[i] = new Part();
        return b;
    }

    static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks e) {
        solidCount = glassCount = 0;
        open = true;
    }

    static void onAfterOpaqueFeatures(RenderLevelStageEvent.AfterOpaqueFeatures e) {
        open = false;
        if (checkPending) {
            checkPending = false;
            check();
        }
        draw(solid, solidCount, false);
        solidCount = 0;
    }

    static void onAfterTranslucentFeatures(RenderLevelStageEvent.AfterTranslucentFeatures e) {
        draw(glass, glassCount, true);
        glassCount = 0;
    }

    static void onAfterLevel(RenderLevelStageEvent.AfterLevel e) {
        open = false;
        solidCount = glassCount = 0;
    }

    private static void endFrame() {
        frame++;
        if (uniforms != null) uniforms.endFrame();
        if (MESHES.size() <= CACHE) return;
        for (Iterator<Mesh> it = MESHES.values().iterator(); it.hasNext(); ) {
            Mesh m = it.next();
            if (frame - m.lastFrame > STALE_FRAMES) {
                m.close();
                it.remove();
            }
        }
    }

    /**
     * #596: frees the mesh of one model its renderer no longer keeps (a Compact Core ring of an old fill), instead of
     * waiting for the {@link #CACHE} limit. Only for a model not listed this frame (the renderer drops stale ones).
     */
    public static void forget(ExtractedModel model) {
        Mesh m = MESHES.remove(model);
        if (m != null) m.close();
    }

    /** Frees every mesh (new resources: the renderers build new models). */
    public static void clear() {
        for (Mesh m : MESHES.values()) m.close();
        MESHES.clear();
    }

    // ------------------------------------------------------------------ the old-against-new check

    private static boolean checkPending;
    /** The last check's line (null before one ran). */
    public static String lastCheck;

    /**
     * Dev check (the FPS bench's shot mode, docs/BENCH.md): at the next frame, every listed part's vertices are written
     * both ways and compared: the old path through Minecraft's own {@code BufferBuilder} (entity format, the pose the
     * old path used, the same calls as {@code ExtractedModel.submit}), and the new path's maths ({@link SteelMath}, the
     * shader's twin) with the uniforms this draw uploads. The result goes to the log and {@link #lastCheck}.
     */
    public static void requestCheck() {
        checkPending = true;
    }

    private static void check() {
        long parts = 0, vertices = 0, posDiff = 0, normalDiff = 0, restDiff = 0;
        long chosenParts = 0, chosenVertices = 0, chosenDiff = 0; // #431: the Solar glass on its own
        float worst = 0;
        float[] pos = new float[3];
        int[] nb = new int[3];
        VertexFormat entity = com.mojang.blaze3d.vertex.DefaultVertexFormat.ENTITY;
        int size = entity.getVertexSize(), oPos = entity.getOffset(VertexFormatElement.POSITION), oCol = entity.getOffset(VertexFormatElement.COLOR),
                oUv = entity.getOffset(VertexFormatElement.UV0), oOv = entity.getOffset(VertexFormatElement.UV1),
                oLt = entity.getOffset(VertexFormatElement.UV2), oN = entity.getOffset(VertexFormatElement.NORMAL);
        ByteBuffer mine = ByteBuffer.allocate(SteelMath.VERTEX_BYTES).order(java.nio.ByteOrder.nativeOrder());
        for (Part[] list : new Part[][]{Arrays.copyOf(solid, solidCount), Arrays.copyOf(glass, glassCount)}) {
            for (Part p : list) {
                if (p.oldPose == null) continue;
                parts++;
                if (p.chosen) chosenParts++;
                float[] m = p.model.get(new float[16]), n = p.normal.get(new float[9]);
                for (ExtractedModel.Batch b : p.source.batches()) {
                    List<ExtractedModel.Vertex> vs = b.vertices();
                    if (vs.isEmpty()) continue;
                    try (com.mojang.blaze3d.vertex.ByteBufferBuilder bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(vs.size() * size)) {
                        com.mojang.blaze3d.vertex.BufferBuilder bb = new com.mojang.blaze3d.vertex.BufferBuilder(bytes, VertexFormat.Mode.QUADS, entity);
                        for (ExtractedModel.Vertex v : vs)
                            bb.addVertex(p.oldPose, v.x(), v.y(), v.z()).setColor(p.tinted ? p.argb : v.color()).setUv(v.u(), v.v()).setOverlay(v.overlay())
                                    .setLight(p.tinted ? p.light : v.light()).setNormal(p.oldPose, v.nx(), v.ny(), v.nz());
                        try (com.mojang.blaze3d.vertex.MeshData mesh = bb.buildOrThrow()) {
                            ByteBuffer old = mesh.vertexBuffer();
                            for (int i = 0; i < vs.size(); i++) {
                                ExtractedModel.Vertex v = vs.get(i);
                                int at = i * size;
                                vertices++;
                                SteelMath.position(m, v.x(), v.y(), v.z(), pos);
                                boolean pd = false;
                                for (int k = 0; k < 3; k++) {
                                    float o = old.getFloat(at + oPos + k * 4);
                                    if (Float.floatToRawIntBits(o) != Float.floatToRawIntBits(pos[k])) pd = true;
                                    worst = Math.max(worst, Math.abs(o - pos[k]));
                                }
                                if (pd) posDiff++;
                                SteelMath.normal(n, p.trusted, v.nx(), v.ny(), v.nz(), nb);
                                boolean nd = old.get(at + oN) != (byte) nb[0] || old.get(at + oN + 1) != (byte) nb[1] || old.get(at + oN + 2) != (byte) nb[2];
                                if (nd) normalDiff++;
                                mine.clear();
                                // a tinted part's colour and light come from its uniform block, which the shader reads instead
                                SteelMath.vertex(mine, v.x(), v.y(), v.z(), p.tinted ? p.argb : v.color(), v.u(), v.v(), v.overlay(),
                                        p.tinted ? p.light : v.light(), v.nx(), v.ny(), v.nz());
                                boolean rd = false;
                                for (int k = 0; k < 4; k++) rd |= old.get(at + oCol + k) != mine.get(12 + k);
                                for (int k = 0; k < 8; k++) rd |= old.get(at + oUv + k) != mine.get(16 + k);
                                for (int k = 0; k < 4; k++) rd |= old.get(at + oOv + k) != mine.get(24 + k) || old.get(at + oLt + k) != mine.get(28 + k);
                                if (rd) restDiff++;
                                if (p.chosen) {
                                    chosenVertices++;
                                    if (pd || nd || rd) chosenDiff++;
                                }
                            }
                        }
                    }
                }
                p.oldPose = null;
            }
        }
        lastCheck = String.format(java.util.Locale.ROOT, "%d parts, %d vertices: position differs %d (largest %.3g blocks), normal byte differs %d, colour/uv/overlay/light differ %d"
                        + "; Solar glass and core shells (#431, #596) %d parts, %d vertices, %d differ",
                parts, vertices, posDiff, worst, normalDiff, restDiff, chosenParts, chosenVertices, chosenDiff);
        DraconicAscension.LOG.info("GPU steel check (#359): {}", lastCheck);
    }

    // ------------------------------------------------------------------ the draw

    private static final Vector4f WHITE = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f NO_OFFSET = new Vector3f();
    private static final Matrix4f NO_TEXTURE_MATRIX = new Matrix4f();
    private static Field state;
    private static boolean setupFailed;

    /** The render type's private {@code RenderSetup} (its textures and samplers, as {@code RenderType.draw} binds them). */
    static RenderSetup setup(RenderType type) {
        if (setupFailed) return null;
        try {
            if (state == null) {
                Field f = RenderType.class.getDeclaredField("state");
                f.setAccessible(true);
                state = f;
            }
            return (RenderSetup) state.get(type);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            setupFailed = true;
            DraconicAscension.LOG.warn("GPU steel (#359): cannot read a render type's textures; the crystal parts keep the old draw", ex);
            return null;
        }
    }

    /**
     * One run of draws with the same render type, everything it needs already resolved: its pipeline, its textures and
     * samplers (looked up here, so a texture's first load, which writes to the card, happens outside any render pass:
     * the #359 crash on the owner's PC), and its draws.
     */
    private record Run(RenderPipeline pipeline, List<Map.Entry<String, RenderSetup.TextureAndSampler>> textures,
                       List<RenderPass.Draw<GpuBufferSlice[]>> draws) {}

    /**
     * Prepare, then record. Everything that writes to the card (the uniform blocks, the model view block, the index
     * buffer, a texture's first load) is done here, before the pass is opened; {@link #recordPass} only binds and draws.
     * {@code SteelDrawPassTest} checks that split.
     */
    private static void draw(Part[] parts, int count, boolean see) {
        if (count == 0) return;
        if (uniforms == null) uniforms = new DynamicUniformStorage<>("Draconic Ascension crystal parts UBO", UBO_SIZE, 64);
        Part[] list = Arrays.copyOf(parts, count);
        if (see) Arrays.sort(list, (a, b) -> Float.compare(b.distSq, a.distSq)); // farthest first, as see-through draws want
        // the draws in order: solid ones grouped by render type (order does not matter with depth), see-through ones by distance
        List<int[]> draws = new ArrayList<>(); // {part, batch}
        for (int i = 0; i < count; i++)
            for (int b = 0; b < list[i].mesh.buffers.length; b++) if (list[i].mesh.buffers[b] != null) draws.add(new int[]{i, b});
        if (!see) draws.sort((x, y) -> Integer.compare(System.identityHashCode(list[x[0]].mesh.types[x[1]]), System.identityHashCode(list[y[0]].mesh.types[y[1]])));
        int maxIndices = 0;
        for (int[] d : draws) maxIndices = Math.max(maxIndices, list[d[0]].mesh.indexCounts[d[1]]);
        if (maxIndices == 0) return;
        List<Run> runs = new ArrayList<>();
        int at = 0;
        while (at < draws.size()) {
            RenderType type = list[draws.get(at)[0]].mesh.types[draws.get(at)[1]];
            int end = at;
            List<RenderPass.Draw<GpuBufferSlice[]>> run = new ArrayList<>();
            while (end < draws.size() && list[draws.get(end)[0]].mesh.types[draws.get(end)[1]] == type) {
                int[] d = draws.get(end++);
                Mesh m = list[d[0]].mesh;
                int slot = d[0];
                run.add(new RenderPass.Draw<>(0, m.buffers[d[1]], null, null, 0, m.indexCounts[d[1]], 0,
                        (u, binder) -> binder.upload(BLOCK, u[slot]))); // binds this part's slice; nothing is written
            }
            at = end;
            RenderSetup setup = setup(type);
            if (setup == null) continue;
            runs.add(new Run(twin(type.pipeline()), List.copyOf(setup.getTextures().entrySet()), run));
        }
        if (runs.isEmpty()) return;
        GpuBufferSlice[] ubos = uniforms.writeUniforms(list);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(maxIndices);
        // what RenderType.draw sets for an entity type: the model view matrix, a white colour modulator, no offset or texture matrix
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(), WHITE, NO_OFFSET, NO_TEXTURE_MATRIX);
        RenderType first = list[draws.getFirst()[0]].mesh.types[draws.getFirst()[1]];
        RenderTarget target = first.outputTarget().getRenderTarget();
        GpuTextureView colour = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        GpuTextureView depth = target.useDepth
                ? (RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView()) : null;
        ScissorState scissor = RenderSystem.getScissorStateForRenderTypeDraws();
        recordPass(runs, ubos, indexBuffer, indices.type(), transforms, colour, depth, scissor);
    }

    /**
     * The render pass: binds what {@link #draw} prepared and draws. Nothing in here may look up a texture, make, map or
     * write a buffer, or write a uniform: the card refuses any of that while a pass is open. {@code SteelDrawPassTest}
     * reads this method and fails on any call outside its short list.
     */
    private static void recordPass(List<Run> runs, GpuBufferSlice[] ubos, GpuBuffer indexBuffer, VertexFormat.IndexType indexType,
                                   GpuBufferSlice transforms, GpuTextureView colour, GpuTextureView depth, ScissorState scissor) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Draconic Ascension crystal parts",
                colour, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            for (Run r : runs) {
                pass.setPipeline(r.pipeline());
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                for (Map.Entry<String, RenderSetup.TextureAndSampler> t : r.textures())
                    pass.bindTexture(t.getKey(), t.getValue().textureView(), t.getValue().sampler());
                pass.drawMultipleIndexed(r.draws(), indexBuffer, indexType, List.of(BLOCK), ubos);
            }
        }
    }
}
