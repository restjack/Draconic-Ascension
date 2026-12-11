package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * #365: Animated Decorative Crystals past "Animated range" (or with "Animated crystals" off) show the Still look's
 * static mesh ({@link DecoStaticMeshes}), frozen, with no vertex written a frame. Each crystal's mesh (per style, tier,
 * facing, tilt and light) is put in GPU buffers once, in the chunk vertex format, and kept ({@link #CACHE} meshes); each
 * frame the block renderer only lists the crystal ({@link #add}), and here all listed crystals are drawn as chunk
 * sections are: the same terrain pipelines, block atlas and light map, one uniform block per crystal (its block as the
 * section origin), all crystals of a layer in one render pass ({@code drawMultipleIndexed}). Solid and cutout parts after
 * the opaque chunk layers, translucent parts after the translucent ones, farthest first.
 * <p>
 * The block renderer draws nothing for a listed crystal, and lists no crystal it draws, so the two looks never overlap.
 * Render thread only.
 */
public final class DecoFarDraw {
    private DecoFarDraw() {}

    /** GPU meshes kept (each is one crystal's look at one light: a few hundred kilobytes at most). */
    static final int CACHE = 96;
    private static final int MAX = 8192;

    private static long[] pos = new long[64];
    private static int[] keys = new int[64], lights = new int[64];
    private static double[] dist = new double[64];
    private static int n;

    /** One crystal's look at one light: a vertex buffer and index count per chunk layer (null: none in that layer). */
    private record Mesh(GpuBuffer[] buffers, int[] indexCounts) {
        void close() {
            for (GpuBuffer b : buffers) if (b != null) b.close();
        }
    }

    /** Kept meshes, least recently drawn first; trimmed to {@link #CACHE} at the end of a frame (never while one draws). */
    private static final LinkedHashMap<Long, Mesh> MESHES = new LinkedHashMap<>(CACHE, 0.75F, true);
    private static ClientLevel meshLevel;

    /** This frame: draw the static mesh {@code key} at {@code at} with packed light {@code light}, {@code distSq} from the camera. */
    static void add(BlockPos at, int key, int light, double distSq) {
        if (n == MAX) return;
        if (n == pos.length) {
            int size = n * 2;
            pos = Arrays.copyOf(pos, size);
            keys = Arrays.copyOf(keys, size);
            lights = Arrays.copyOf(lights, size);
            dist = Arrays.copyOf(dist, size);
        }
        pos[n] = at.asLong();
        keys[n] = key;
        lights[n] = light;
        dist[n] = distSq;
        n++;
    }

    /** Frees every GPU mesh (new models or atlas) and drops this frame's list. */
    static void clear() {
        freeMeshes();
        n = 0;
    }

    private static void freeMeshes() {
        for (Mesh m : MESHES.values()) m.close();
        MESHES.clear();
    }

    /** Closes the least recently drawn meshes past {@link #CACHE}. */
    private static void trim() {
        var it = MESHES.entrySet().iterator();
        while (MESHES.size() > CACHE && it.hasNext()) {
            it.next().getValue().close();
            it.remove();
        }
    }

    static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks e) {
        draw(e.getModelViewMatrix(), ChunkSectionLayerGroup.OPAQUE);
    }

    static void onAfterTranslucentBlocks(RenderLevelStageEvent.AfterTranslucentBlocks e) {
        draw(e.getModelViewMatrix(), ChunkSectionLayerGroup.TRANSLUCENT);
        n = 0;
        trim();
    }

    /** The list is this frame's only: dropped at the end of the level even if a stage did not run. */
    static void onAfterLevel(RenderLevelStageEvent.AfterLevel e) {
        n = 0;
    }

    private static void draw(Matrix4fc modelView, ChunkSectionLayerGroup group) {
        if (n == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != meshLevel) { // another level: its light may differ (the up shade), so its meshes are made again
            freeMeshes();
            meshLevel = mc.level;
        }
        // farthest first, so translucent parts of a near crystal blend over a far one
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Double.compare(dist[b], dist[a]));

        GpuTextureView atlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        int w = atlas.getWidth(0), h = atlas.getHeight(0);
        Mesh[] meshes = new Mesh[n];
        DynamicUniforms.ChunkSectionInfo[] infos = new DynamicUniforms.ChunkSectionInfo[n];
        int maxIndices = 0;
        for (int i = 0; i < n; i++) {
            meshes[i] = mesh(keys[i], lights[i], mc.level);
            infos[i] = new DynamicUniforms.ChunkSectionInfo(modelView, BlockPos.getX(pos[i]), BlockPos.getY(pos[i]), BlockPos.getZ(pos[i]), 1F, w, h);
            for (ChunkSectionLayer layer : group.layers()) maxIndices = Math.max(maxIndices, meshes[i].indexCounts()[layer.ordinal()]);
        }
        if (maxIndices == 0) return;
        GpuBufferSlice[] ubos = RenderSystem.getDynamicUniforms().writeChunkSections(infos);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(maxIndices);
        RenderTarget target = group.outputTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Draconic Ascension static deco crystals",
                target.getColorTextureView(), OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler0", atlas, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true));
            pass.bindTexture("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            for (ChunkSectionLayer layer : group.layers()) {
                List<RenderPass.Draw<GpuBufferSlice[]>> draws = new ArrayList<>(n);
                for (int i : order) {
                    Mesh m = meshes[i];
                    int l = layer.ordinal();
                    if (m.buffers()[l] == null) continue;
                    int slot = i;
                    draws.add(new RenderPass.Draw<>(0, m.buffers()[l], null, null, 0, m.indexCounts()[l], 0,
                            (sections, uploader) -> uploader.upload("ChunkSection", sections[slot])));
                }
                if (draws.isEmpty()) continue;
                pass.setPipeline(layer.pipeline());
                pass.drawMultipleIndexed(draws, indexBuffer, indices.type(), List.of("ChunkSection"), ubos);
            }
        }
    }

    private static Mesh mesh(int key, int light, ClientLevel level) {
        long k = (long) key << 32 | light & 0xFFFFFFFFL;
        Mesh m = MESHES.get(k);
        if (m == null) MESHES.put(k, m = build(DecoStaticMeshes.quads(key), light, ARGB.gray(level.cardinalLighting().up())));
        return m;
    }

    /** The quads in the chunk vertex format per layer, lit as a chunk lights a flat-lit block: one light, the up shade. */
    private static Mesh build(List<BakedQuad> quads, int light, int shade) {
        ChunkSectionLayer[] layers = ChunkSectionLayer.values();
        GpuBuffer[] buffers = new GpuBuffer[layers.length];
        int[] counts = new int[layers.length];
        QuadInstance instance = new QuadInstance();
        for (int v = 0; v < 4; v++) {
            instance.setColor(v, shade);
            instance.setLightCoords(v, light);
        }
        for (ChunkSectionLayer layer : layers) {
            int quadsIn = 0;
            for (BakedQuad q : quads) if (q.materialInfo().layer() == layer) quadsIn++;
            if (quadsIn == 0) continue;
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(quadsIn * 4 * layer.vertexFormat().getVertexSize())) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, layer.vertexFormat());
                for (BakedQuad q : quads) if (q.materialInfo().layer() == layer) builder.putBlockBakedQuad(0F, 0F, 0F, q, instance);
                try (MeshData mesh = builder.build()) {
                    if (mesh == null) continue;
                    buffers[layer.ordinal()] = RenderSystem.getDevice().createBuffer(() -> "Draconic Ascension static deco crystal", GpuBuffer.USAGE_VERTEX,
                            mesh.vertexBuffer());
                    counts[layer.ordinal()] = mesh.drawState().indexCount();
                }
            }
        }
        return new Mesh(buffers, counts);
    }
}
