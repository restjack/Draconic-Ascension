package dev.restjack.draconicascension.celestial.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Celestial Manipulator's crystal pendant (#72, "top loop removed, whole pendant turns"), drawn as a mesh because
 * the pyramid and the hex crystal can't be block-model cuboids. From the bottom up: an inverted square crystal pyramid
 * with a sharp tip, a flat 8x8 metal plate with a tier trim, a hexagonal metal collar with triangle windows the crystal
 * glows through, a hexagonal crystal with a rounded six-sided point, and a thin metal hoop rising from the plate's
 * corners and circling the crystal. It floats over the tier slab (block model) and turns about its upright axis.
 * <p>
 * Built in pendant pixels (16 = a block, tip at 0), scaled by {@link #SCALE}. Art is drawn here from scratch: metal
 * is a tinted vanilla iron block, the crystal DA's own crystal texture, both in the tier colours.
 */
public final class PendantModel {
    private PendantModel() {}

    private static final RenderType METAL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final RenderType GLASS = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    static final int FULL_BRIGHT = 0xF000F0;

    /** Pendant pixels to block pixels. */
    static final float SCALE = 0.75F;
    /** Tip height above the block's base, in block pixels: one pixel over the 5-pixel tier slab. */
    static final float TIP_Y = 6F;
    /** Pendant height in pendant pixels (tip to the crystal's point). */
    static final float HEIGHT = 12.2F;

    /** Colours by tier index (1 Wyvern, 2 Draconic, 3 Chaotic; 0 is unused but filled). ARGB. */
    private static final int[] METAL_RGB = {0xFFB4C4DC, 0xFFA898D8, 0xFFD8A850, 0xFF5A5A64};
    private static final int[] TRIM_RGB = {0xFF7FA8F0, 0xFF9C4DFF, 0xFFFF8A20, 0xFFE02030};
    private static final int[] CRYSTAL_RGB = {0xD8A0C8FF, 0xD8B060FF, 0xD8FF9A33, 0xD8FF3344};
    private static final int[] GLOW_RGB = {0xFFC8E0FF, 0xFFD8A8FF, 0xFFFFC870, 0xFFFF7080};

    /** Face kinds: plain metal, trim metal, crystal, glow window. */
    static final int K_METAL = 0, K_TRIM = 1, K_CRYSTAL = 2, K_GLOW = 3;

    /** One face: 4 corners (a triangle repeats its last), a kind, and texture coordinates from its size. */
    record Face(int kind, float[] xyz, float[] uv, float nx, float ny, float nz) {}

    static final List<Face> FACES = build();

    /**
     * Draws the pendant in block space: the caller's pose is the block's corner. {@code angle} is the turn in degrees,
     * {@code light} the packed light for the metal (the crystal always glows).
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int tier, float angle, int light) {
        int t = Math.max(0, Math.min(3, tier));
        pose.pushPose();
        pose.translate(0.5F, TIP_Y / 16F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        float s = SCALE / 16F;
        pose.scale(s, s, s);
        collector.submitCustomGeometry(pose, METAL, (p, vc) -> emit(p, vc, t, light, false));
        collector.submitCustomGeometry(pose, GLASS, (p, vc) -> emit(p, vc, t, light, true));
        pose.popPose();
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer vc, int tier, int light, boolean glass) {
        for (Face f : FACES) {
            boolean lit = f.kind == K_CRYSTAL || f.kind == K_GLOW;
            if (lit != glass) continue;
            int argb = switch (f.kind) {
                case K_TRIM -> TRIM_RGB[tier];
                case K_CRYSTAL -> CRYSTAL_RGB[tier];
                case K_GLOW -> GLOW_RGB[tier];
                default -> METAL_RGB[tier];
            };
            int l = lit ? FULL_BRIGHT : light;
            for (int i = 0; i < 4; i++) vertex(vc, pose, f, i, argb, l, 1);
            for (int i = 3; i >= 0; i--) vertex(vc, pose, f, i, argb, l, -1); // both sides: no culling surprises
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Face f, int i, int argb, int light, float sign) {
        vc.addVertex(pose, f.xyz[i * 3], f.xyz[i * 3 + 1], f.xyz[i * 3 + 2]).setColor(argb).setUv(f.uv[i * 2], f.uv[i * 2 + 1])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, f.nx * sign, f.ny * sign, f.nz * sign);
    }

    /** The block-space corners the pendant can reach at any turn, for an item's extents. */
    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 1F})
                    out.accept(new Vector3f(x, y, z));
    }

    // ------------------------------------------------------------------ geometry, in pendant pixels

    /** Part sizes. */
    static final float PYR_TOP = 3.5F, PYR_HALF = 3F;
    static final float PLATE_TOP = 4.5F, PLATE_HALF = 4F, TRIM = 0.35F;
    static final float COLLAR_TOP = 6.5F, COLLAR_R = 3F;
    static final float PRISM_TOP = 10F, PRISM_R = 2F, ROUND_Y = 11.1F, ROUND_R = 1.35F;
    static final float HOOP_Y = 9F, HOOP_R = 3.4F, WIRE = 0.18F;

    private static List<Face> build() {
        List<Face> out = new ArrayList<>();
        // Inverted pyramid: tip at 0, square base under the plate.
        float h = PYR_HALF, y = PYR_TOP;
        float[][] base = {{-h, y, -h}, {h, y, -h}, {h, y, h}, {-h, y, h}};
        for (int i = 0; i < 4; i++) tri(out, K_CRYSTAL, new float[]{0, 0, 0}, base[(i + 1) % 4], base[i]);

        // Plate: metal top and bottom; the sides and a thin rim on top are the tier trim.
        box(out, K_METAL, K_TRIM, -PLATE_HALF, PYR_TOP, -PLATE_HALF, PLATE_HALF, PLATE_TOP, PLATE_HALF);
        float r = PLATE_HALF, rt = PLATE_HALF - TRIM, yt = PLATE_TOP + 0.02F;
        quad(out, K_TRIM, new float[]{-r, yt, -r}, new float[]{-r, yt, r}, new float[]{-rt, yt, r}, new float[]{-rt, yt, -r});
        quad(out, K_TRIM, new float[]{rt, yt, -r}, new float[]{rt, yt, r}, new float[]{r, yt, r}, new float[]{r, yt, -r});
        quad(out, K_TRIM, new float[]{-rt, yt, -r}, new float[]{-rt, yt, -rt}, new float[]{rt, yt, -rt}, new float[]{rt, yt, -r});
        quad(out, K_TRIM, new float[]{-rt, yt, rt}, new float[]{-rt, yt, r}, new float[]{rt, yt, r}, new float[]{rt, yt, rt});

        // Hex collar: six metal sides, a metal ring on top, a triangle window in each side (point up and down in turn).
        for (int i = 0; i < 6; i++) {
            float[] a = hex(COLLAR_R, i, PLATE_TOP), b = hex(COLLAR_R, i + 1, PLATE_TOP);
            float[] at = hex(COLLAR_R, i, COLLAR_TOP), bt = hex(COLLAR_R, i + 1, COLLAR_TOP);
            quad(out, K_METAL, a, at, bt, b);
            quad(out, K_METAL, at, hex(PRISM_R, i, COLLAR_TOP), hex(PRISM_R, i + 1, COLLAR_TOP), bt);
            window(out, a, b, i % 2 == 0);
        }

        // Hex crystal and its rounded six-sided point.
        float[] top = {0, HEIGHT, 0};
        for (int i = 0; i < 6; i++) {
            quad(out, K_CRYSTAL, hex(PRISM_R, i, COLLAR_TOP), hex(PRISM_R, i, PRISM_TOP), hex(PRISM_R, i + 1, PRISM_TOP), hex(PRISM_R, i + 1, COLLAR_TOP));
            quad(out, K_CRYSTAL, hex(PRISM_R, i, PRISM_TOP), hex(ROUND_R, i, ROUND_Y), hex(ROUND_R, i + 1, ROUND_Y), hex(PRISM_R, i + 1, PRISM_TOP));
            tri(out, K_CRYSTAL, hex(ROUND_R, i, ROUND_Y), top, hex(ROUND_R, i + 1, ROUND_Y));
        }

        // Hoop: four thin arms from the plate's corners, bowing out and in to a level ring around the crystal.
        float c = PLATE_HALF - TRIM / 2, d = (float) (HOOP_R / Math.sqrt(2));
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2) {
                float[] p0 = {sx * c, PLATE_TOP, sz * c};
                float[] p1 = {sx * (c + 0.2F), 6.8F, sz * (c + 0.2F)};
                float[] p2 = {sx * d, HOOP_Y, sz * d};
                wire(out, p0, p1);
                wire(out, p1, p2);
            }
        int seg = 24;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            wire(out, new float[]{(float) Math.cos(a0) * HOOP_R, HOOP_Y, (float) Math.sin(a0) * HOOP_R},
                    new float[]{(float) Math.cos(a1) * HOOP_R, HOOP_Y, (float) Math.sin(a1) * HOOP_R});
        }
        return List.copyOf(out);
    }

    /** Corner {@code i} of a level hexagon of circumradius {@code r} at height {@code y}. */
    static float[] hex(float r, int i, float y) {
        double a = (i % 6) * Math.PI / 3;
        return new float[]{(float) Math.cos(a) * r, y, (float) Math.sin(a) * r};
    }

    /** A glowing triangle on the collar side from {@code a} to {@code b}, set a hair outside it. */
    private static void window(List<Face> out, float[] a, float[] b, boolean pointUp) {
        float mx = (a[0] + b[0]) / 2, mz = (a[2] + b[2]) / 2;
        float len = (float) Math.sqrt(mx * mx + mz * mz), ox = mx / len * 0.03F, oz = mz / len * 0.03F;
        float lo = PLATE_TOP + 0.45F, hi = COLLAR_TOP - 0.45F, w = 0.32F;
        float[] l = lerp(a, b, 0.5F - w), rr = lerp(a, b, 0.5F + w), m = {mx, 0, mz};
        float[] p1, p2, p3;
        if (pointUp) {
            p1 = new float[]{l[0] + ox, lo, l[2] + oz};
            p2 = new float[]{m[0] + ox, hi, m[2] + oz};
            p3 = new float[]{rr[0] + ox, lo, rr[2] + oz};
        } else {
            p1 = new float[]{l[0] + ox, hi, l[2] + oz};
            p2 = new float[]{rr[0] + ox, hi, rr[2] + oz};
            p3 = new float[]{m[0] + ox, lo, m[2] + oz};
        }
        tri(out, K_GLOW, p1, p2, p3);
    }

    private static float[] lerp(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    /** A thin square metal rod from {@code a} to {@code b}. */
    private static void wire(List<Face> out, float[] a, float[] b) {
        Vector3f dir = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]).normalize();
        Vector3f up = Math.abs(dir.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f u = new Vector3f(dir).cross(up).normalize().mul(WIRE), v = new Vector3f(dir).cross(u).normalize().mul(WIRE);
        Vector3f[] off = {new Vector3f(u).add(v), new Vector3f(u).sub(v), new Vector3f(u).negate().sub(v), new Vector3f(v).sub(u)};
        for (int i = 0; i < 4; i++) {
            Vector3f o0 = off[i], o1 = off[(i + 1) % 4];
            quad(out, K_METAL, add(a, o0), add(b, o0), add(b, o1), add(a, o1));
        }
    }

    private static float[] add(float[] p, Vector3f o) {
        return new float[]{p[0] + o.x, p[1] + o.y, p[2] + o.z};
    }

    /** An axis-aligned box: {@code topBottom} kind on the top and bottom, {@code sides} kind on the four sides. */
    private static void box(List<Face> out, int topBottom, int sides, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(out, topBottom, new float[]{x0, y1, z0}, new float[]{x0, y1, z1}, new float[]{x1, y1, z1}, new float[]{x1, y1, z0});
        quad(out, topBottom, new float[]{x0, y0, z0}, new float[]{x1, y0, z0}, new float[]{x1, y0, z1}, new float[]{x0, y0, z1});
        quad(out, sides, new float[]{x0, y0, z0}, new float[]{x0, y1, z0}, new float[]{x1, y1, z0}, new float[]{x1, y0, z0});
        quad(out, sides, new float[]{x0, y0, z1}, new float[]{x1, y0, z1}, new float[]{x1, y1, z1}, new float[]{x0, y1, z1});
        quad(out, sides, new float[]{x0, y0, z0}, new float[]{x0, y0, z1}, new float[]{x0, y1, z1}, new float[]{x0, y1, z0});
        quad(out, sides, new float[]{x1, y0, z0}, new float[]{x1, y1, z0}, new float[]{x1, y1, z1}, new float[]{x1, y0, z1});
    }

    private static void tri(List<Face> out, int kind, float[] a, float[] b, float[] c) {
        quad(out, kind, a, b, c, c);
    }

    /** A face from four corners; the normal follows the winding, texture size follows the face size (16 = one tile). */
    private static void quad(List<Face> out, int kind, float[] a, float[] b, float[] c, float[] d) {
        Vector3f e1 = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]), e2 = new Vector3f(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
        Vector3f n = new Vector3f(e1).cross(e2);
        if (n.lengthSquared() < 1e-12F) n.set(0, 1, 0);
        n.normalize();
        float hgt = Math.min(1F, e1.length() / 16F), wid = Math.min(1F, new Vector3f(d[0] - a[0], d[1] - a[1], d[2] - a[2]).length() / 16F);
        if (wid == 0) wid = Math.min(1F, new Vector3f(c[0] - b[0], c[1] - b[1], c[2] - b[2]).length() / 16F);
        float[] xyz = {a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
        float[] uv = {0, 0, 0, hgt, wid, hgt, wid, 0};
        out.add(new Face(kind, xyz, uv, n.x, n.y, n.z));
    }
}
