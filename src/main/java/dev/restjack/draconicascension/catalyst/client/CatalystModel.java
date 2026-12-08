package dev.restjack.draconicascension.catalyst.client;

import codechicken.lib.colour.Colour;
import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.brandon3055.draconicevolution.client.DEShaders;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.brandon3055.draconicevolution.client.render.tile.RenderTileEnergyCrystal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.catalyst.Catalyst;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The "Scanner plinth" look (restjack's pick, 2026-11-27), drawn in block space (0..1) on top of the slab model JSON: a small
 * green energy crystal (DE's crystal OBJ and shader) floating over the socket, and above it a faint line map of a
 * network (nodes, links, outer circle) turning slowly, with a radar sweep. Shared by the block entity renderer and the
 * item renderer.
 */
public final class CatalystModel {
    private static final float[] GREEN = {0.12F, 0.62F, 0.22F};
    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    private static final RenderType FLAT = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath(MODID, "textures/block/field_crystal_white.png"));
    private static final int FULL_BRIGHT = 0xF000F0, LIGHT = 0x5FE080;
    static final float MAP_Y = 0.8F, MAP_R = 0.36F, CRYSTAL_SCALE = 0.2F;
    /** Map nodes (unit circle) and links between them. */
    private static final float[][] NODES = {{-.55F, -.3F}, {.1F, -.6F}, {.6F, -.1F}, {.25F, .5F}, {-.4F, .45F}, {0, 0}};
    private static final int[][] LINKS = {{5, 0}, {5, 1}, {5, 2}, {5, 3}, {5, 4}, {0, 1}, {2, 3}, {3, 4}};

    private final CCModel crystal;
    /** Block renderer path (job 21 R1): crystal, map circle, map links and sweep built once, turned through the pose. */
    private final CrystalCache cache;
    private CachedGeo circle, links, sweep;

    public CatalystModel(boolean backfaced) {
        Map<String, CCModel> map = new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse();
        CCModel combined = CCModel.combine(map.values());
        crystal = backfaced ? combined.backfacedCopy() : combined;
        cache = new CrystalCache(crystal);
    }

    /** Crystal placement: bobbing over the socket, turning. */
    private static Matrix4 crystalMat(float time) {
        double cy = Catalyst.CRYSTAL_Y + Math.sin(time * 0.05) * 0.015;
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, cy, 0.5);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-CRYSTAL_SCALE);
        mat.rotate(time / 100F, new Vector3(0, 1, 0));
        return mat;
    }

    /** This frame's crystal in its own space (shader parameters set here); place it with {@link #crystalPose}. */
    ExtractedModel crystal(float distance) {
        return distance < 1 ? cache.shader(distance, GREEN[0], GREEN[1], GREEN[2])
                : cache.plain(FALLBACK, Colour.packRGBA(GREEN[0] * 1.6F, GREEN[1] * 1.6F, GREEN[2] * 1.6F, 1F));
    }

    /** The crystal's green (0xRRGGBB, as the far look draws it), for the core glow (#97). */
    static int crystalRgb() {
        return dev.restjack.draconicascension.client.StatusGlow.pack(GREEN[0] * 1.6F, GREEN[1] * 1.6F, GREEN[2] * 1.6F);
    }

    static Matrix4f crystalPose(float time) {
        return crystalMat(time).toMatrix4f();
    }

    /** The map's outer circle (static, block space). */
    ExtractedModel circle() {
        if (circle == null) circle = CachedGeo.capture(b -> circle(b.getBuffer(FLAT)));
        return circle.frame();
    }

    /** The map's links at angle 0; place them with {@link #mapPose}. */
    ExtractedModel links() {
        if (links == null) links = CachedGeo.capture(b -> links(b.getBuffer(FLAT), turned(0)));
        return links.frame();
    }

    /** The radar wedge at angle 0; place it with {@link #sweepPose}. */
    ExtractedModel sweep() {
        if (sweep == null) sweep = CachedGeo.capture(b -> sweep(b.getBuffer(FLAT), 0));
        return sweep.frame();
    }

    /** The node squares stay square to the block while the map turns, so they are built each frame (6 small quads). */
    ExtractedModel dots(float time) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        dots(capture.getBuffer(FLAT), turned(time * 0.004F));
        return capture.finish();
    }

    static Matrix4f mapPose(float time) {
        return spin(time * 0.004F);
    }

    static Matrix4f sweepPose(float time) {
        return spin(time * -0.06F);
    }

    /**
     * Turns the map plane by {@code angle} about its centre (x, z = 0.5) the way {@link #map} and {@link #sweep} do:
     * x to x cos - z sin. joml's rotateY(a) takes x to x cos a + z sin a, hence -angle.
     */
    private static Matrix4f spin(float angle) {
        return new Matrix4f().translate(0.5F, 0, 0.5F).rotateY(-angle).translate(-0.5F, 0, -0.5F);
    }

    /**
     * @param time     animation time in ticks
     * @param distance 0 = near (shader), 1 = far (plain texture), like DE's crystal renderer
     */
    public void emit(MultiBufferSource buffers, float time, float distance) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        Matrix4 mat = crystalMat(time);
        if (distance < 1) {
            DEShaders.ENERGY_CRYSTAL.setMipmap(distance);
            DEShaders.ENERGY_CRYSTAL.setColour(GREEN[0], GREEN[1], GREEN[2]);
            ccrs.bind(RenderTileEnergyCrystal.crystalType, buffers);
        } else {
            ccrs.baseColour = Colour.packRGBA(GREEN[0] * 1.6F, GREEN[1] * 1.6F, GREEN[2] * 1.6F, 1F);
            ccrs.bind(FALLBACK, buffers);
        }
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;

        VertexConsumer vc = buffers.getBuffer(FLAT);
        map(vc, time * 0.004F);
        sweep(vc, time * -0.06F);
    }

    /** Thin flat lines: outer circle, links, small node squares. */
    private static void map(VertexConsumer vc, float angle) {
        float[][] p = turned(angle);
        circle(vc);
        links(vc, p);
        dots(vc, p);
    }

    private static final int MAP_LINE = 0x70 << 24 | LIGHT, MAP_DOT = 0xC8 << 24 | LIGHT;

    private static void circle(VertexConsumer vc) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            segment(vc, (float) Math.cos(a0) * MAP_R, (float) Math.sin(a0) * MAP_R, (float) Math.cos(a1) * MAP_R, (float) Math.sin(a1) * MAP_R, 0.006F, MAP_LINE);
        }
    }

    /** Node positions (map-centre relative) turned by {@code angle}. */
    private static float[][] turned(float angle) {
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float[][] p = new float[NODES.length][];
        for (int i = 0; i < NODES.length; i++) {
            float x = NODES[i][0] * MAP_R, z = NODES[i][1] * MAP_R;
            p[i] = new float[]{x * cos - z * sin, x * sin + z * cos};
        }
        return p;
    }

    private static void links(VertexConsumer vc, float[][] p) {
        for (int[] l : LINKS) segment(vc, p[l[0]][0], p[l[0]][1], p[l[1]][0], p[l[1]][1], 0.005F, MAP_LINE);
    }

    private static void dots(VertexConsumer vc, float[][] p) {
        float s = 0.016F;
        for (float[] q : p) flat(vc, q[0] - s, q[1] - s, q[0] + s, q[1] - s, q[0] + s, q[1] + s, q[0] - s, q[1] + s, MAP_DOT, MAP_DOT);
    }

    /** Radar wedge, bright at the leading edge, fading behind it. */
    private static void sweep(VertexConsumer vc, float angle) {
        int steps = 8;
        double span = Math.PI / 5;
        for (int i = 0; i < steps; i++) {
            double a0 = angle + span * i / steps, a1 = angle + span * (i + 1) / steps;
            int c0 = (int) (8 + 40F * i / steps) << 24 | LIGHT, c1 = (int) (8 + 40F * (i + 1) / steps) << 24 | LIGHT;
            float x0 = (float) Math.cos(a0) * MAP_R, z0 = (float) Math.sin(a0) * MAP_R, x1 = (float) Math.cos(a1) * MAP_R, z1 = (float) Math.sin(a1) * MAP_R;
            flatC(vc, 0, 0, c0, x0, z0, c0, x1, z1, c1, 0, 0, c1);
        }
    }

    /** A line of width w from (x0,z0) to (x1,z1) in the map plane. */
    private static void segment(VertexConsumer vc, float x0, float z0, float x1, float z1, float w, int argb) {
        float dx = x1 - x0, dz = z1 - z0, len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-4F) return;
        float px = -dz / len * w, pz = dx / len * w;
        flat(vc, x0 + px, z0 + pz, x1 + px, z1 + pz, x1 - px, z1 - pz, x0 - px, z0 - pz, argb, argb);
    }

    private static void flat(VertexConsumer vc, float x0, float z0, float x1, float z1, float x2, float z2, float x3, float z3, int ca, int cb) {
        flatC(vc, x0, z0, ca, x1, z1, ca, x2, z2, cb, x3, z3, cb);
    }

    /** Horizontal quad at MAP_Y, map-centre relative, both windings. */
    private static void flatC(VertexConsumer vc, float x0, float z0, int c0, float x1, float z1, int c1, float x2, float z2, int c2, float x3, float z3, int c3) {
        float[] x = {x0, x1, x2, x3}, z = {z0, z1, z2, z3};
        int[] c = {c0, c1, c2, c3};
        for (int i = 0; i < 4; i++) vertex(vc, 0.5F + x[i], MAP_Y, 0.5F + z[i], c[i], 1);
        for (int i = 3; i >= 0; i--) vertex(vc, 0.5F + x[i], MAP_Y, 0.5F + z[i], c[i], -1);
    }

    private static void vertex(VertexConsumer vc, float x, float y, float z, int argb, float ny) {
        // plain white texture: any UV gives the same colour
        vc.addVertex(x, y, z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, ny, 0);
    }

    /** Bounds of everything emit() can draw, for the item renderer. */
    public static void extents(Consumer<org.joml.Vector3fc> out) {
        for (float x : new float[]{0.0F, 1.0F})
            for (float z : new float[]{0.0F, 1.0F})
                for (float y : new float[]{0F, 0.85F})
                    out.accept(new Vector3f(x, y, z));
    }
}
