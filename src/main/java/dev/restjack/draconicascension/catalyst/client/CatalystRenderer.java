package dev.restjack.draconicascension.catalyst.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.catalyst.CatalystTile;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.catalyst.Catalyst;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The Scanner plinth look, plus the world flow overlay when this player switched it on: every crystal link as a line whose
 * width follows its OP/t, a bright dash running the way power flows, a ring around each crystal coloured by its
 * charge (green / yellow / red, grey when its chunk is not loaded), dashed lines from I/O crystals to the core, and
 * outlines on capped (yellow) and unpowered (red) machines.
 * <p>
 * Job 21: the model is built once and turned through the pose, and drawn only within {@link RenderLod#CATALYST_MODEL}
 * blocks (R1); the overlay's fixed lines are submitted straight from the per-snapshot cache, the moving dashes from a
 * small array of their own, and above {@value #LINE_CAP} fixed lines only the nearest are drawn, with a note (R2).
 * <p>
 * The crystal stays green; a steady core glow shows it is linked to a network (#97, {@link StatusGlow}).
 */
public class CatalystRenderer implements BlockEntityRenderer<CatalystTile, CatalystRenderer.State> {
    private static final int GOOD = 0xFF5FD38A, LOW = 0xFFE3B341, BAD = 0xFFE0585A, GREY = 0xFF777777, LINK = 0xFF3FD36A,
            DASH = 0xFFD4FFDC, FACE = 0xFFFF9A40;
    /** R2: most fixed overlay lines drawn; above it, the nearest to the player (picked again after moving 8 blocks). */
    static final int LINE_CAP = 4000;
    private static final double RESELECT_SQ = 8 * 8;
    private final CatalystModel model = new CatalystModel(false);

    public CatalystRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        ExtractedModel circle, links, sweep, dots;
        dev.restjack.draconicascension.client.CrystalLook crystal;
        Matrix4f crystalMat, mapMat, sweepMat;
        /** the overlay's fixed lines (the cache's own arrays, not copied) */
        Lines stat;
        /** this frame's dashes: packed x1,y1,z1,x2,y2,z2 per dash, block-local, and their widths */
        float[] dash;
        float[] dashWidth;
        int glow;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CatalystTile tile, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks;
        var player = Minecraft.getInstance().player;
        double d = player == null ? 0 : player.distanceToSqr(pos.getCenter());
        float far = dev.restjack.draconicascension.client.CrystalCache.far(d);
        if (RenderLod.within(d, RenderLod.CATALYST_MODEL)) {
            state.crystal = model.crystal(far);
            state.crystalMat = CatalystModel.crystalPose(time);
            state.circle = model.circle();
            state.links = model.links();
            state.mapMat = CatalystModel.mapPose(time);
            state.dots = model.dots(time);
            state.sweep = model.sweep();
            state.sweepMat = CatalystModel.sweepPose(time);
            state.glow = StatusGlow.argb(StatusGlow.monitor(!tile.getLinks().isEmpty()), CatalystModel.crystalRgb(), time / 20F);
        } else state.glow = 0;

        state.stat = null;
        state.dash = null;
        JsonObject s = CatalystClient.overlayOn(pos) ? CatalystClient.LATEST.get(pos) : null;
        if (s == null) {
            NOTED.remove(pos);
            return;
        }
        Vec3 eye = player == null ? cameraPosition : player.position();
        overlay(state, s, pos, time, eye.x - pos.getX(), eye.y - pos.getY(), eye.z - pos.getZ());
    }

    /**
     * The overlay's fixed lines, rings, boxes and bounding box, built once per snapshot (the server sends one a second)
     * instead of re-reading the JSON every frame. Only the moving dashes are added per frame.
     */
    private static final class Cached {
        JsonObject s;
        Lines stat;
        final java.util.List<float[][]> dashes = new java.util.ArrayList<>();
        AABB box;
        /** What is drawn: all of stat and dashes, or past {@link #LINE_CAP} the nearest, picked from (sx, sy, sz). */
        Lines shown;
        java.util.List<float[][]> shownDashes;
        double sx, sy, sz;

        boolean capped() {
            return stat.n > LINE_CAP;
        }

        /** Picks the lines to draw for a player at (px, py, pz), block-local. */
        void select(double px, double py, double pz) {
            if (!capped()) {
                shown = stat;
                shownDashes = dashes;
                return;
            }
            double mx = px - sx, my = py - sy, mz = pz - sz;
            if (shown != null && mx * mx + my * my + mz * mz < RESELECT_SQ) return;
            sx = px;
            sy = py;
            sz = pz;
            float[] l = stat.lines;
            double[] d = new double[stat.n];
            for (int i = 0; i < d.length; i++) {
                int o = i * 6;
                d[i] = RenderLod.segmentDistSq(px, py, pz, l[o], l[o + 1], l[o + 2], l[o + 3], l[o + 4], l[o + 5]);
            }
            int[] pick = RenderLod.nearest(d, LINE_CAP);
            double cut = RenderLod.cutoff(d, pick);
            shown = stat.subset(pick);
            shownDashes = new java.util.ArrayList<>();
            for (float[][] dash : dashes) {
                float[] a = dash[0], b = dash[1];
                if (RenderLod.segmentDistSq(px, py, pz, a[0], a[1], a[2], b[0], b[1], b[2]) <= cut) shownDashes.add(dash);
            }
        }
    }

    private static final java.util.Map<BlockPos, Cached> CACHE = new java.util.HashMap<>();

    /** Audit L29: forgotten on logout (positions of another world). */
    public static void clearCache() {
        CACHE.clear();
    }
    /** Catalysts whose "only the nearest lines" note was shown since their overlay went on or got small again. */
    private static final java.util.Set<BlockPos> NOTED = new java.util.HashSet<>();

    private static Cached cached(JsonObject s, BlockPos pos) {
        Cached k = CACHE.get(pos);
        if (k == null || k.s != s) CACHE.put(pos.immutable(), k = build(s, pos));
        return k;
    }

    private static void overlay(State st, JsonObject s, BlockPos pos, float time, double px, double py, double pz) {
        Cached k = cached(s, pos);
        k.select(px, py, pz);
        note(k, pos);
        st.stat = k.shown;
        java.util.List<float[][]> dashes = k.shownDashes;
        if (dashes.isEmpty()) return;
        float[] out = new float[dashes.size() * 6], width = new float[dashes.size()];
        for (int i = 0; i < dashes.size(); i++) {
            // a dash running from sender to receiver; faster for bigger flows
            float[][] d = dashes.get(i);
            float[] from = d[0], to = d[1];
            double share = d[2][0];
            float len = dist(from, to);
            float speed = (float) (0.05 + 0.25 * share);
            float u = len <= 0 ? 0 : (time * speed / len) % 1F, du = Math.min(0.25F, 0.8F / Math.max(1, len));
            put(out, i * 6, from, to, u);
            put(out, i * 6 + 3, from, to, Math.min(1, u + du));
            width[i] = (float) (3 + 6 * share);
        }
        st.dash = out;
        st.dashWidth = width;
    }

    /** The point a + (b - a) * t into out at o (what {@link #lerp} makes, without the array). */
    private static void put(float[] out, int o, float[] a, float[] b, float t) {
        out[o] = a[0] + (b[0] - a[0]) * t;
        out[o + 1] = a[1] + (b[1] - a[1]) * t;
        out[o + 2] = a[2] + (b[2] - a[2]) * t;
    }

    /** R2 status note: once when a big network's overlay starts showing only the nearest lines. */
    private static void note(Cached k, BlockPos pos) {
        if (!k.capped()) {
            NOTED.remove(pos);
            return;
        }
        if (!NOTED.add(pos.immutable())) return;
        var player = Minecraft.getInstance().player;
        Feedback.bar(player, Feedback.Kind.NOTICE, "msg.draconicascension.crystal_catalyst.overlay_capped",
                LINE_CAP, k.stat.n);
    }

    private static Cached build(JsonObject s, BlockPos pos) {
        Cached cache = new Cached();
        cache.s = s;
        Lines out = new Lines();
        JsonArray nodes = CatalystLogic.nodes(s);
        float[][] c = new float[nodes.size()][];
        for (int i = 0; i < nodes.size(); i++) {
            JsonArray p = nodes.get(i).getAsJsonObject().getAsJsonArray("p");
            c[i] = new float[]{p.get(0).getAsInt() - pos.getX() + 0.5F, p.get(1).getAsInt() - pos.getY() + 0.5F, p.get(2).getAsInt() - pos.getZ() + 0.5F};
        }
        long max = 1;
        for (JsonElement e : s.getAsJsonArray("l")) max = Math.max(max, Math.abs(e.getAsJsonArray().get(2).getAsLong()));
        for (JsonElement e : s.getAsJsonArray("l")) {
            JsonArray l = e.getAsJsonArray();
            int a = l.get(0).getAsInt(), b = l.get(1).getAsInt();
            long f = l.get(2).getAsLong();
            boolean unl = CatalystLogic.kind(nodes.get(a).getAsJsonObject()).equals(CatalystLogic.UNLOADED)
                    || CatalystLogic.kind(nodes.get(b).getAsJsonObject()).equals(CatalystLogic.UNLOADED);
            float[] from = f >= 0 ? c[a] : c[b], to = f >= 0 ? c[b] : c[a];
            double share = Math.sqrt(Math.abs(f) / (double) max);
            out.add(from, to, unl ? GREY : f == 0 ? 0x80000000 | (LINK & 0xFFFFFF) : LINK, f == 0 ? 1.5F : (float) (2 + 6 * share));
            if (f != 0 && !unl) cache.dashes.add(new float[][]{from, to, {(float) share}});
        }
        if (s.has("fl")) {
            for (JsonElement e : s.getAsJsonArray("fl")) {
                JsonArray f = e.getAsJsonArray();
                float[] a = c[f.get(0).getAsInt()], b = c[f.get(1).getAsInt()];
                for (int k = 0; k < 8; k += 2) out.add(lerp(a, b, k / 8F), lerp(a, b, (k + 1) / 8F), FACE, 2F);
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject n = nodes.get(i).getAsJsonObject();
            String k = CatalystLogic.kind(n);
            if (k.equals(CatalystLogic.CAT) || k.equals(CatalystLogic.OTHER)) continue;
            int col = k.equals(CatalystLogic.UNLOADED) ? GREY : colourFor(CatalystLogic.fill(n));
            ring(out, c[i], k.equals(CatalystLogic.CORE) ? 2.2F : 0.6F, col);
        }
        for (JsonElement e : CatalystLogic.machines(s)) {
            JsonObject m = e.getAsJsonObject();
            int status = m.get("s").getAsInt();
            int col = status == CatalystLogic.CAPPED ? LOW : status == CatalystLogic.UNPOWERED ? BAD : status == CatalystLogic.OK ? 0x90000000 | (GOOD & 0xFFFFFF) : 0;
            if (col == 0) continue;
            JsonArray p = m.getAsJsonArray("p");
            box(out, p.get(0).getAsInt() - pos.getX(), p.get(1).getAsInt() - pos.getY(), p.get(2).getAsInt() - pos.getZ(), col);
        }
        cache.stat = out;
        AABB box = new AABB(pos).inflate(0.5);
        for (JsonElement e : CatalystLogic.nodes(s)) box = box.minmax(new AABB(at(e.getAsJsonObject().getAsJsonArray("p"))).inflate(2.5));
        for (JsonElement e : CatalystLogic.machines(s)) box = box.minmax(new AABB(at(e.getAsJsonObject().getAsJsonArray("p"))));
        cache.box = box;
        return cache;
    }

    private static int colourFor(double fill) {
        return fill < 0.2 ? BAD : fill < 0.5 ? LOW : GOOD;
    }

    private static void ring(Lines out, float[] c, float r, int col) {
        int n = 20;
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            out.add(new float[]{c[0] + (float) Math.cos(a0) * r, c[1] - 0.45F, c[2] + (float) Math.sin(a0) * r},
                    new float[]{c[0] + (float) Math.cos(a1) * r, c[1] - 0.45F, c[2] + (float) Math.sin(a1) * r}, col, 2.5F);
        }
    }

    private static void box(Lines out, float x, float y, float z, int col) {
        float a = 0.02F, b = 0.98F;
        float[][] v = new float[8][];
        for (int i = 0; i < 8; i++) v[i] = new float[]{x + ((i & 1) == 0 ? a : b), y + ((i & 2) == 0 ? a : b), z + ((i & 4) == 0 ? a : b)};
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) out.add(v[e[0]], v[e[1]], col, 2F);
    }

    private static float dist(float[] a, float[] b) {
        float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float[] lerp(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    /** Growable line list. */
    static final class Lines {
        float[] lines = new float[6 * 64];
        int[] colour = new int[64];
        float[] width = new float[64];
        int n;

        void add(float[] a, float[] b, int col, float w) {
            if (n == colour.length) {
                lines = java.util.Arrays.copyOf(lines, lines.length * 2);
                colour = java.util.Arrays.copyOf(colour, colour.length * 2);
                width = java.util.Arrays.copyOf(width, width.length * 2);
            }
            System.arraycopy(a, 0, lines, n * 6, 3);
            System.arraycopy(b, 0, lines, n * 6 + 3, 3);
            colour[n] = col;
            width[n] = w;
            n++;
        }

        /** Just the lines at {@code idx} (ascending), in exact-size arrays. */
        Lines subset(int[] idx) {
            Lines out = new Lines();
            out.lines = new float[idx.length * 6];
            out.colour = new int[idx.length];
            out.width = new float[idx.length];
            for (int i = 0; i < idx.length; i++) {
                System.arraycopy(lines, idx[i] * 6, out.lines, i * 6, 6);
                out.colour[i] = colour[idx[i]];
                out.width[i] = width[idx[i]];
            }
            out.n = idx.length;
            return out;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        CachedGeo.submit(poseStack, collector, state.crystal, state.crystalMat);
        CachedGeo.submit(poseStack, collector, state.circle, null);
        CachedGeo.submit(poseStack, collector, state.links, state.mapMat);
        CachedGeo.submit(poseStack, collector, state.dots, null);
        CachedGeo.submit(poseStack, collector, state.sweep, state.sweepMat);
        StatusGlowRenderer.submit(poseStack, collector, camera, 0.5F, (float) Catalyst.CRYSTAL_Y, 0.5F, 0.1F, 0.07F, state.glow);
        Lines stat = state.stat;
        if (stat != null && stat.n > 0) {
            float[] l = stat.lines;
            int[] col = stat.colour;
            float[] w = stat.width;
            int count = stat.n;
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                for (int i = 0; i < count; i++) {
                    int o = i * 6;
                    line(vc, pose, l[o], l[o + 1], l[o + 2], l[o + 3], l[o + 4], l[o + 5], col[i], w[i]);
                }
            });
        }
        float[] d = state.dash;
        if (d != null) {
            float[] w = state.dashWidth;
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                for (int i = 0; i < w.length; i++) {
                    int o = i * 6;
                    line(vc, pose, d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4], d[o + 5], DASH, w[i]);
                }
            });
        }
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb, float width) {
        dev.restjack.draconicascension.client.LineGeo.line(vc, pose, x1, y1, z1, x2, y2, z2, argb, width);
    }

    @Override
    public int getViewDistance() {
        return 160; // the overlay can span a whole base
    }

    /**
     * #223: past {@link RenderLod#CATALYST_MODEL} only the overlay draws, so without it the catalyst is skipped there
     * (it ran its state every frame out to 160 blocks to draw nothing). The model's own gate uses the player's
     * distance; the margin covers a third-person camera behind the player.
     */
    @Override
    public boolean shouldRender(CatalystTile tile, Vec3 camera) {
        BlockPos p = tile.getBlockPos();
        if (CatalystClient.overlayOn(p)) return BlockEntityRenderer.super.shouldRender(tile, camera);
        NOTED.remove(p); // as the overlay-off frame did
        return Vec3.atCenterOf(p).closerThan(camera, RenderLod.CATALYST_MODEL + 8);
    }

    @Override
    public AABB getRenderBoundingBox(CatalystTile tile) {
        BlockPos p = tile.getBlockPos();
        AABB box = new AABB(p).inflate(0.5);
        JsonObject s = CatalystClient.overlayOn(p) ? CatalystClient.LATEST.get(p) : null;
        return s == null ? box : cached(s, p).box;
    }

    private static BlockPos at(JsonArray p) {
        return new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
    }
}
