package dev.restjack.draconicascension.gadget.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.RoundTables;
import dev.restjack.draconicascension.ui.CreativeLook;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/**
 * Plain geometry for the gadget looks (Orbit Core, Pulse Antenna, Charge Pad): flat-coloured boxes, spheres, bands and
 * line boxes through vanilla entity / line render types (works with Sodium and Iris). Colours from the block mockups.
 */
public final class LookGeo {
    private LookGeo() {}

    /** White texture, tinted per vertex. Glow: emissive translucent. Metal: lit solid. */
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    public static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(WHITE);
    public static final RenderType METAL = RenderTypes.entitySolid(WHITE);
    public static final int FULL_BRIGHT = 0xF000F0;

    /** Per look index: 0 drake, 1 wyvern, 2 draconic, 3 chaotic, 4 creative (#503, {@link CreativeLook#LOOK}). Main colour, light, dark. */
    public static final int[] C = {0x28AAFF, 0x9448FF, 0xFF8A20, 0xE21C3A, CreativeLook.RGB};
    public static final int[] LITE = {0xAAE1FF, 0xD7B6FF, 0xFFD696, 0xFF8C96, CreativeLook.LITE};
    public static final int[] DARK = {0x001E3C, 0x260C4E, 0x4E1E00, 0x180208, CreativeLook.DARK};
    public static final int SILVER = 0xBEBACD, RIFT = 0xFF5FAE;

    public static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    public static int argb(int rgb, float alpha) {
        return Math.clamp((int) (alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int argb, int light, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    /** One quad; the corners as plain arguments (a varargs array was a new array per quad, every frame). */
    private static void quad(VertexConsumer vc, PoseStack.Pose p, int argb, int light, float nx, float ny, float nz, float x0, float y0, float z0,
                             float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        v(vc, p, x0, y0, z0, argb, light, nx, ny, nz);
        v(vc, p, x1, y1, z1, argb, light, nx, ny, nz);
        v(vc, p, x2, y2, z2, argb, light, nx, ny, nz);
        v(vc, p, x3, y3, z3, argb, light, nx, ny, nz);
    }

    /** Axis-aligned box, outward faces. */
    public static void box(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
        quad(vc, p, argb, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(vc, p, argb, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(vc, p, argb, light, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(vc, p, argb, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(vc, p, argb, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(vc, p, argb, light, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    /** #261: the unit sphere and the band's sin / cos, built once ({@link RoundTables}) instead of every frame. */
    private static final float[] SPHERE = RoundTables.sphere(8, 12), BAND = RoundTables.stepped(32);
    /** #425: the band with fewer segments, for far away ({@link dev.restjack.draconicascension.client.RenderLod#roundSegments}). */
    private static final float[] BAND_24 = RoundTables.stepped(24), BAND_16 = RoundTables.stepped(16), BAND_12 = RoundTables.stepped(12);
    /** Segments of the full band. */
    public static final int BAND_SEGMENTS = 32;

    /** Sphere of radius r at the pose origin (lat-long, 8 x 12). */
    public static void sphere(VertexConsumer vc, PoseStack.Pose p, float r, int argb, int light) {
        float[] q = SPHERE;
        for (int k = 0; k < q.length; k += 3) v(vc, p, q[k] * r, q[k + 1] * r, q[k + 2] * r, argb, light, q[k], q[k + 1], q[k + 2]);
    }

    /** Flat band in the XZ plane at the pose origin: outer radius r, width w, half height h, 32 segments, both sides. */
    public static void band(VertexConsumer vc, PoseStack.Pose p, float r, float w, float h, int argb, int light) {
        band(vc, p, r, w, h, argb, light, BAND_SEGMENTS);
    }

    /** #425: the band in {@code segments} segments (12, 16, 24 or 32; anything else draws 32). */
    public static void band(VertexConsumer vc, PoseStack.Pose p, float r, float w, float h, int argb, int light, int segments) {
        float ri = r - w;
        float[] t = switch (segments) {
            case 12 -> BAND_12;
            case 16 -> BAND_16;
            case 24 -> BAND_24;
            default -> BAND;
        };
        for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
            float c0 = t[o], s0 = t[o + 1], c1 = t[o + 2], s1 = t[o + 3], cm = t[o + 4], sm = t[o + 5];
            quad(vc, p, argb, light, 0, 1, 0, c0 * r, h, s0 * r, c0 * ri, h, s0 * ri, c1 * ri, h, s1 * ri, c1 * r, h, s1 * r);
            quad(vc, p, argb, light, 0, -1, 0, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri);
            quad(vc, p, argb, light, cm, 0, sm, c0 * r, -h, s0 * r, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * r, -h, s1 * r);
            quad(vc, p, argb, light, -cm, 0, -sm, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
        }
    }

    /** The 12 edges of a box, for RenderTypes.lines() / linesTranslucent(). */
    public static void lineBox(VertexConsumer vc, PoseStack.Pose pose, AABB box, int argb, float width) {
        net.minecraft.world.phys.shapes.Shapes.create(box).forAllEdges((x1, y1, z1, x2, y2, z2) ->
                dev.restjack.draconicascension.client.LineGeo.line(vc, pose, (float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2, argb, width));
    }
}
