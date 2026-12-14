package dev.restjack.draconicascension.rift.client;

import codechicken.lib.colour.Colour;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.CrystalLook;
import dev.restjack.draconicascension.rift.RiftLogic;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Rift look (#7 "a spinning portal-style core"): DA's full crystal with DA's crystal shader (#174) in its tier colour,
 * floating above the slab, inside a tall vertical portal ring that turns and a flat ring that counter-spins. Offline:
 * slow. The crystal keeps its tier colour in every state, like the item (#97: it used to take the channel colour, and
 * grey when offline); the channel colour shows on the portal tint and the beams, the state as the core glow
 * ({@code StatusGlow}). Same approach as WardModel (crystal shader + OBJ, steel rings as plain quads).
 */
public final class RiftModel {
    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;
    /**
     * Portal rim: DA's own violet rim panel (#70, tools/make_de_leftover_art.py; was DE's Draconium block texture).
     * Portal tint: an emissive translucent layer over the End-portal starfield.
     */
    private static final RenderType RIM = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(MODID, "textures/block/rift_rim.png"));
    private static final RenderType TINT = RenderTypes.entityTranslucentEmissive(Identifier.withDefaultNamespace("textures/block/white_concrete.png"));
    private final CCModel crystal;
    /** Block renderer path (job 21 R1): crystal, rings, rim and tint built once per tier / colour, placed through the pose. */
    private final CrystalCache cache;
    /** #262: per tier, its two steel rings, rim and tints, so a frame looks them up by int / long keys (no key records). */
    private final Int2ObjectOpenHashMap<TierParts> parts = new Int2ObjectOpenHashMap<>();

    private static final class TierParts {
        CachedGeo ringA, ringB, rim;
        /** Tint fans by (colour << 32 | base). */
        final Long2ObjectOpenHashMap<CachedGeo> tints = new Long2ObjectOpenHashMap<>();
    }

    /** DE's own crystal colours per tier (CrystalFXBeam: drake cyan, wyvern violet, draconic orange, chaotic red), then the shared Creative pink (#503). */
    public static final int[] TIER_COLOUR = {0x00CCFF, 0xCC1AFF, 0xFFB333, 0xFF1F1F, dev.restjack.draconicascension.ui.CreativeLook.RGB};
    /** The Rift Void's own violet. */
    static final int VOID_COLOUR = 0x5A2A9A;

    /** The crystal's colour (0xRRGGBB): the tier's, or the Void's violet; the same for the item and the placed block (#97). */
    public static int crystalRgb(int tier, boolean voidSink) {
        return voidSink ? VOID_COLOUR : TIER_COLOUR[Math.max(0, Math.min(tier, TIER_COLOUR.length - 1))];
    }

    public RiftModel(boolean backfaced) {
        CCModel full = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse().values());
        crystal = backfaced ? full.backfacedCopy() : full;
        cache = new CrystalCache(crystal, true); // crystalMat scales by -s: upside down
    }

    /** Crystal centre height in the block (every tier sits on the same slab). */
    public static double centre(int tier) {
        return 0.62;
    }

    /** Height of the floating portal ring above the block's base, every tier (owner 2026-11-28: lowered by a third from 1.6). */
    public static float portalY(int tier) {
        return 1.07F;
    }

    /** Portal ring radius: 3/4 block wide. */
    public static float portalR(int tier) {
        return 0.375F;
    }

    private static double scale(int tier) {
        return tier <= RiftLogic.WYVERN ? 0.22 : 0.26;
    }

    /**
     * @param crystalRgb crystal colour (0xRRGGBB, {@link #crystalRgb(int, boolean)})
     * @param rgb      channel colour (0xRRGGBB): the portal tint
     * @param online   fast when online
     * @param distance 0 = near (crystal shader), 1 = far (plain texture)
     */
    public void emit(MultiBufferSource buffers, int tier, int crystalRgb, int rgb, boolean online, float time, float distance, int flow) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        double cy = cy(tier, online, time);
        Matrix4 mat = crystalMat(tier, online, time, cy);
        float r = (crystalRgb >> 16 & 255) / 255F, g = (crystalRgb >> 8 & 255) / 255F, b = (crystalRgb & 255) / 255F;
        CrystalCache.bind(ccrs, buffers, mat, distance, r * 0.8F, g * 0.8F, b * 0.8F, FALLBACK,
                Colour.packRGBA(Math.min(1, r * 1.3F), Math.min(1, g * 1.3F), Math.min(1, b * 1.3F), 1F));
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;

        float s = (float) (scale(tier) / 0.26);
        VertexConsumer vc = buffers.getBuffer(STEEL);
        // the portal ring: upright, turning about the vertical axis
        ring(vc, ringAMat(online, time, cy), 0.30F * s, 0.03F * s, 0.012F);
        // a flat ring counter-spinning around the waist
        ring(vc, ringBMat(online, time, cy), 0.24F * s, 0.018F * s, 0.009F);
        portal(buffers, tier, rgb, online ? flow : 0, time);
    }

    private static double cy(int tier, boolean online, float time) {
        return centre(tier) + (online ? Math.sin(time * 0.05) * 0.02 : 0);
    }

    private static Matrix4 crystalMat(int tier, boolean online, float time, double cy) {
        return crystalMat(new Matrix4(new PoseStack()), tier, online, time, cy);
    }

    private static final Vector3 Y_AXIS = new Vector3(0, 1, 0);

    private static Matrix4 crystalMat(Matrix4 mat, int tier, boolean online, float time, double cy) {
        mat.setIdentity();
        mat.translate(0.5, cy, 0.5);
        mat.scale(-scale(tier));
        mat.rotate(time / (online ? 120F : 600F), Y_AXIS);
        return mat;
    }

    private static float spin(boolean online, float time) {
        return online ? time * 0.03F : time * 0.004F;
    }

    private static Matrix4f ringAMat(boolean online, float time, double cy) {
        return ringAMat(online, time, cy, new Matrix4f());
    }

    private static Matrix4f ringAMat(boolean online, float time, double cy, Matrix4f dest) {
        return dest.identity().translate(0.5F, (float) cy, 0.5F).rotateY(spin(online, time)).rotateX((float) (Math.PI / 2));
    }

    private static Matrix4f ringBMat(boolean online, float time, double cy) {
        return ringBMat(online, time, cy, new Matrix4f());
    }

    private static Matrix4f ringBMat(boolean online, float time, double cy, Matrix4f dest) {
        return dest.identity().translate(0.5F, (float) cy - 0.02F, 0.5F).rotateY(-spin(online, time) * 1.6F).rotateX(0.15F);
    }

    /**
     * One frame of the block renderer's cached parts. #262: the placements are worked out at submit time into one scratch
     * matrix (each is copied into the pose at once), the same matrices as before without five new ones a frame.
     */
    public static final class Frame {
        public ExtractedModel ringA, ringB, rim, tint;
        public CrystalLook crystal;
        int tier, fl;
        boolean online;
        float time;
        double cy;

        private static final Matrix4 CCL = new Matrix4();
        private static final Matrix4f MAT = new Matrix4f();

        public void submit(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector) {
            submitCrystal(pose, collector);
            CachedGeo.submit(pose, collector, rim, portalMatrix(tier, time, MAT));
            // the tint fan turns in the portal plane: x to x cos(spin) - z sin(spin), which is joml's rotateY(-spin)
            CachedGeo.submit(pose, collector, tint, portalMatrix(tier, time, MAT).rotateY(-tintSpin(fl, time)));
        }

        /**
         * #361: the crystal and its two steel rings (the first parts {@link #submit} draws, in the same order), shared
         * with the Decorative Crystal's Rift style, which has no portal.
         */
        public void submitCrystal(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector) {
            CachedGeo.submit(pose, collector, crystal, CachedGeo.toMatrix4f(crystalMat(CCL, tier, online, time, cy), MAT));
            CachedGeo.submit(pose, collector, ringA, ringAMat(online, time, cy, MAT));
            CachedGeo.submit(pose, collector, ringB, ringBMat(online, time, cy, MAT));
        }
    }

    /**
     * What {@link #emit} draws, from cached geometry: the same parts and colours, each placed by its matrix instead of
     * being rebuilt (job 21 R1). Call during extraction (the crystal shader's parameters are set and snapshotted here).
     */
    public Frame frame(int tier, int crystalRgb, int rgb, boolean online, float time, float distance, int flow) {
        Frame f = new Frame();
        f.tier = tier;
        f.online = online;
        f.time = time;
        f.cy = cy(tier, online, time);
        float r = (crystalRgb >> 16 & 255) / 255F, g = (crystalRgb >> 8 & 255) / 255F, b = (crystalRgb & 255) / 255F;
        f.crystal = cache.crystal(distance, r * 0.8F, g * 0.8F, b * 0.8F, FALLBACK,
                Colour.packRGBA(Math.min(1, r * 1.3F), Math.min(1, g * 1.3F), Math.min(1, b * 1.3F), 1F));
        TierParts tp = parts.get(tier);
        if (tp == null) parts.put(tier, tp = new TierParts());
        float s = (float) (scale(tier) / 0.26);
        float pr = portalR(tier);
        if (tp.ringA == null) tp.ringA = ring(STEEL, 0.30F * s, 0.03F * s, 0.012F);
        if (tp.ringB == null) tp.ringB = ring(STEEL, 0.24F * s, 0.018F * s, 0.009F);
        if (tp.rim == null) tp.rim = ring(RIM, pr, 0.055F * pr / 0.375F, 0.03F);
        f.ringA = tp.ringA.frame();
        f.ringB = tp.ringB.frame();
        f.rim = tp.rim.frame();
        int fl = online ? flow : 0;
        f.fl = fl;
        boolean active = fl > 0;
        int col = active ? rgb & 0xFFFFFF : 0x0A0614;
        int base = active ? 0x40 + fl * 0x12 : 0x88;
        long key = (long) col << 32 | base & 0xFFFFFFFFL;
        CachedGeo tint = tp.tints.get(key);
        if (tint == null) {
            if (tp.tints.size() > 256) tp.tints.clear(); // channel colours are free; keep the map small
            tp.tints.put(key, tint = CachedGeo.capture(buffers -> tint(buffers.getBuffer(TINT), new Matrix4f(), pr, col, base, 0)));
        }
        f.tint = tint.frame();
        return f;
    }

    private static CachedGeo ring(RenderType type, float r, float w, float h) {
        return CachedGeo.capture(buffers -> ring(buffers.getBuffer(type), new Matrix4f(), r, w, h));
    }

    /**
     * The floating portal (the owner's option B "Ring"): a flat Draconium rim, and over the End-portal starfield (drawn by the
     * renderer, vanilla end-portal type) a tint in the channel colour that turns faster and brighter with flow. Idle: the
     * tint is a dark veil turning slowly, so the starfield looks dim.
     */
    /** Portal tilt (rad) and its slow turn about the vertical, so the swirl keeps facing round to the viewer. */
    static final float TILT = 0.42F;

    /** Block space to the portal's own plane: centre at (0.5, portalY, 0.5), tilted, turning slowly (one turn per ~30 s). */
    public static Matrix4f portalMatrix(int tier, float time) {
        return portalMatrix(tier, time, new Matrix4f());
    }

    /** {@link #portalMatrix(int, float)} written into {@code dest} (#262). */
    public static Matrix4f portalMatrix(int tier, float time, Matrix4f dest) {
        return dest.identity().translate(0.5F, portalY(tier), 0.5F).rotateY(time * 0.0105F).rotateX(TILT);
    }

    private static void portal(MultiBufferSource buffers, int tier, int rgb, int flow, float time) {
        float r = portalR(tier);
        Matrix4f m = portalMatrix(tier, time);
        ring(buffers.getBuffer(RIM), new Matrix4f(m), r, 0.055F * r / 0.375F, 0.03F);
        boolean active = flow > 0;
        int col = active ? rgb & 0xFFFFFF : 0x0A0614;
        int base = active ? 0x40 + flow * 0x12 : 0x88;
        tint(buffers.getBuffer(TINT), m, r, col, base, tintSpin(flow, time));
    }

    private static float tintSpin(int flow, float time) {
        return time * (flow > 0 ? 0.02F + flow * 0.006F : 0.003F);
    }

    // Scratch for portal() / face(): render thread only (block entity extraction, item rendering, the shape export).
    private static final Vector3f UP = new Vector3f(), C = new Vector3f(), P0 = new Vector3f(), P1 = new Vector3f(), N = new Vector3f();
    private static final Vector3f[] V = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final float[] SIDES = {1, -1};
    private static final float[][] UV = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    /** The tint fan over the starfield in the portal plane m, turned by spin, alternate segments a little brighter. */
    private static void tint(VertexConsumer vc, Matrix4f m, float r, int col, int base, float spin) {
        int seg = 16;
        float ri = r - 0.05F * r / 0.375F;
        Vector3f up = m.transformDirection(0, 1, 0, UP).normalize();
        for (int i = 0; i < seg; i++) {
            double a0 = spin + i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            int argb = Math.min(255, base + (i % 2 == 0 ? 0x24 : -0x18)) << 24 | col;
            float x0 = ri * (float) Math.cos(a0), z0 = ri * (float) Math.sin(a0), x1 = ri * (float) Math.cos(a1), z1 = ri * (float) Math.sin(a1);
            for (float side : SIDES) {
                float yy = 0.004F * side;
                Vector3f c = m.transformPosition(0, yy, 0, C), p0 = m.transformPosition(x0, yy, z0, P0),
                        p1 = m.transformPosition(x1, yy, z1, P1);
                tint(vc, c, argb, up, side);
                if (side > 0) {
                    tint(vc, p1, argb, up, side);
                    tint(vc, p0, argb, up, side);
                } else {
                    tint(vc, p0, argb, up, side);
                    tint(vc, p1, argb, up, side);
                }
                tint(vc, c, argb, up, side);
            }
        }
    }

    private static void tint(VertexConsumer vc, Vector3f p, int argb, Vector3f n, float sign) {
        vc.addVertex(p.x, p.y, p.z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    /** Flat steel band (outer radius r, width w, half height h), 32 segments; same as the Ward / Field Crystal ring. */
    private static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h) {
        ring(vc, m, r, w, h, -1);
    }

    /** #375 part 5: the steel the rings are drawn in (the Laser Drill's head rings use it too). */
    public static RenderType steel() {
        return STEEL;
    }

    /**
     * #375 part 5: {@link #ring} tinted {@code argb} (-1 = plain steel), for the Laser Drill's head rings (the Chaotic
     * drill's are black steel).
     */
    public static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h, int argb) {
        int seg = 32;
        float ri = r - w;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            face(vc, m, argb, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, argb, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, argb, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, argb, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    private static void face(VertexConsumer vc, Matrix4f m, int argb, float nx, float ny, float nz, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        Vector3f n = m.transformDirection(nx, ny, nz, N).normalize();
        Vector3f[] v = V;
        m.transformPosition(x0, y0, z0, v[0]);
        m.transformPosition(x1, y1, z1, v[1]);
        m.transformPosition(x2, y2, z2, v[2]);
        m.transformPosition(x3, y3, z3, v[3]);
        for (int i = 0; i < 4; i++) steel(vc, v[i], UV[i], n, 1, argb);
        for (int i = 3; i >= 0; i--) steel(vc, v[i], UV[i], n, -1, argb);
    }

    private static void steel(VertexConsumer vc, Vector3f p, float[] uv, Vector3f n, float sign, int argb) {
        vc.addVertex(p.x, p.y, p.z).setColor(argb).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 1.7F})
                    out.accept(new Vector3f(x, y, z));
    }

    static float far(double distSq) {
        return dev.restjack.draconicascension.client.CrystalCache.far(distSq);
    }
}
