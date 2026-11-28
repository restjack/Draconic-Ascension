package dev.restjack.draconicascension.gadget.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

    /** Per look index: 0 basic, 1 wyvern, 2 draconic, 3 chaotic. Main colour, light, dark. */
    public static final int[] C = {0x28AAFF, 0x9448FF, 0xFF8A20, 0xE21C3A};
    public static final int[] LITE = {0xAAE1FF, 0xD7B6FF, 0xFFD696, 0xFF8C96};
    public static final int[] DARK = {0x001E3C, 0x260C4E, 0x4E1E00, 0x180208};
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

    private static void quad(VertexConsumer vc, PoseStack.Pose p, int argb, int light, float nx, float ny, float nz, float... q) {
        for (int i = 0; i < 4; i++) v(vc, p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2], argb, light, nx, ny, nz);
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

    /** Sphere of radius r at the pose origin (lat-long, 8 x 12). */
    public static void sphere(VertexConsumer vc, PoseStack.Pose p, float r, int argb, int light) {
        int lat = 8, lon = 12;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat - Math.PI / 2, t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
            for (int j = 0; j < lon; j++) {
                double a0 = Math.PI * 2 * j / lon, a1 = Math.PI * 2 * (j + 1) / lon;
                float[][] pts = {pt(t0, a0), pt(t1, a0), pt(t1, a1), pt(t0, a1)};
                for (float[] q : pts) v(vc, p, q[0] * r, q[1] * r, q[2] * r, argb, light, q[0], q[1], q[2]);
            }
        }
    }

    private static float[] pt(double lat, double lon) {
        return new float[]{(float) (Math.cos(lat) * Math.cos(lon)), (float) Math.sin(lat), (float) (Math.cos(lat) * Math.sin(lon))};
    }

    /** Flat band in the XZ plane at the pose origin: outer radius r, width w, half height h, 32 segments, both sides. */
    public static void band(VertexConsumer vc, PoseStack.Pose p, float r, float w, float h, int argb, int light) {
        int seg = 32;
        float ri = r - w;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            quad(vc, p, argb, light, 0, 1, 0, c0 * r, h, s0 * r, c0 * ri, h, s0 * ri, c1 * ri, h, s1 * ri, c1 * r, h, s1 * r);
            quad(vc, p, argb, light, 0, -1, 0, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri);
            quad(vc, p, argb, light, cm, 0, sm, c0 * r, -h, s0 * r, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * r, -h, s1 * r);
            quad(vc, p, argb, light, -cm, 0, -sm, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
        }
    }

    /** The 12 edges of a box, for RenderTypes.lines() / linesTranslucent(). */
    public static void lineBox(VertexConsumer vc, PoseStack.Pose pose, AABB box, int argb, float width) {
        net.minecraft.world.phys.shapes.Shapes.create(box).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float nx = (float) (x2 - x1), ny = (float) (y2 - y1), nz = (float) (z2 - z1), len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-4F) return;
            nx /= len;
            ny /= len;
            nz /= len;
            vc.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
            vc.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
        });
    }
}
