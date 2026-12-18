package dev.restjack.draconicascension.chrono.client;

import codechicken.lib.math.MathHelper;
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
import dev.restjack.draconicascension.client.FarTint;
import dev.restjack.draconicascension.client.SocketCrystalPose;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.TierColours;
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
 * The Chrono Crystal look (#512), from DA's shared crystal parts: the Field Crystal slab (block model, with the Chrono
 * clock face), DA's half crystal OBJ and crystal shader in the house tier colour ({@link TierColours}; Creative pink,
 * {@link CreativeLook}), and a flat dial ring round its foot with a steel hand that turns like a clock hand: faster the
 * higher the multiplier, slow while it is idle. #560: the ring is the tier colour (a darker metal of it) and lies round
 * the crystal's foot, wide of it, so it never cuts through the crystal. Block space (0..1); shared by the block entity
 * renderer and the item renderer.
 */
public final class ChronoModel {
    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;

    static final double SOCKET_Y = 5 / 16D;
    private static final double CRYSTAL_SCALE = 0.55;
    /** The middle of the crystal: the core glow and the dial ring. */
    static final double CRYSTAL_Y = SOCKET_Y + 0.84 * CRYSTAL_SCALE / 2;

    private final CCModel crystal;
    private final CrystalCache cache;
    /** #560: one dial per look (0 Drake .. 3 Chaotic, 4 Creative): the ring takes the look's colour. */
    private final CachedGeo[] dialGeo = new CachedGeo[CreativeLook.LOOK + 1];
    private CachedGeo handGeo;
    /** #560: the dial ring: outer radius, width, half height; and its height over the slab top. */
    static final float RING_R = 0.36F, RING_W = 0.03F, RING_H = 0.012F, DIAL_LIFT = 0.03F;

    public ChronoModel(boolean backfaced) {
        CCModel half = new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal_half.obj")).quads().ignoreMtl().parse().get("Crystal");
        crystal = backfaced ? half.backfacedCopy() : half;
        cache = new CrystalCache(crystal);
    }

    /** The crystal colour of a look (0 Drake .. 3 Chaotic, 4 Creative), as the crystal shader takes it (0..1). */
    static float[] colour(int look) {
        int c = look == CreativeLook.LOOK ? CreativeLook.RGB : TierColours.rgb(look);
        return new float[]{(c >> 16 & 255) / 255F / 1.4F, (c >> 8 & 255) / 255F / 1.4F, (c & 255) / 255F / 1.4F};
    }

    /** The look's colour as drawn far away, for the core glow (#97). */
    static int glowRgb(int look) {
        float[] c = colour(look);
        return StatusGlow.pack(c[0] * 1.4F, c[1] * 1.4F, c[2] * 1.4F);
    }

    /** This frame's crystal in its own space; place it with {@link #crystalPose}. */
    CrystalLook crystal(int look, float distance) {
        float[] c = colour(look);
        return cache.crystal(distance, c[0], c[1], c[2], FALLBACK, FarTint.rgba(c[0], c[1], c[2], 1.4F));
    }

    private static final double[] POSE_SCRATCH = new double[16];

    static Matrix4f crystalPose(float time) {
        return SocketCrystalPose.pose(0.5, SOCKET_Y - 0.005, 0.5, CRYSTAL_SCALE, time / 400F, POSE_SCRATCH);
    }

    /** #560: the ring's colour for a look: the tier colour, a little darker, like a tinted metal. */
    static int ringArgb(int look) {
        int c = look == CreativeLook.LOOK ? CreativeLook.RGB : TierColours.rgb(look);
        int r = (c >> 16 & 255) * 3 / 4, g = (c >> 8 & 255) * 3 / 4, b = (c & 255) * 3 / 4;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** The dial: a flat ring in the look's colour round the crystal's foot. Static; place it with {@link #dialPose}. */
    ExtractedModel dial(int look) {
        int l = Math.clamp(look, 0, CreativeLook.LOOK);
        if (dialGeo[l] == null) dialGeo[l] = CachedGeo.capture(b -> ring(b.getBuffer(STEEL), new Matrix4f(), RING_R, RING_W, RING_H, ringArgb(l)));
        return dialGeo[l].frame();
    }

    /** The hand: a thin bar from the middle to the dial. Static; place it with {@link #handPose}. */
    ExtractedModel hand() {
        if (handGeo == null) handGeo = CachedGeo.capture(b -> bar(b.getBuffer(STEEL), new Matrix4f()));
        return handGeo.frame();
    }

    /** #560: flat, just over the slab top, round the crystal's foot (was tilted through the crystal's middle). */
    static Matrix4f dialPose(float time) {
        return new Matrix4f().translate(0.5F, (float) SOCKET_Y + DIAL_LIFT, 0.5F);
    }

    /** The hand turns once every {@code 120 / speed} ticks; {@code turns} is its angle in whole turns. */
    static Matrix4f handPose(float turns) {
        return new Matrix4f().translate(0.5F, (float) SOCKET_Y + DIAL_LIFT, 0.5F).rotateY((float) (-turns * Math.PI * 2));
    }

    /** Item look: the idle crystal and dial with the hand at ten past (no glow, #97). */
    public void emit(MultiBufferSource buffers, int look, float time) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, SOCKET_Y - 0.005, 0.5);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-CRYSTAL_SCALE);
        mat.rotate(time / 400F, new Vector3(0, 1, 0));
        float[] c = colour(look);
        CrystalCache.bind(ccrs, buffers, mat, 0, c[0], c[1], c[2], FALLBACK, FarTint.rgba(c[0], c[1], c[2], 1.4F));
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;
        VertexConsumer vc = buffers.getBuffer(STEEL);
        ring(vc, dialPose(time), RING_R, RING_W, RING_H, ringArgb(look));
        bar(vc, handPose(1 / 6F));
    }

    // ------------------------------------------------------------------ steel

    private static final int SEG = 32;

    /** Flat metal band (outer radius r, width w, half height h) tinted {@code argb}, all four sides. */
    private static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h, int argb) {
        float ri = r - w;
        for (int i = 0; i < SEG; i++) {
            double a0 = i * Math.PI * 2 / SEG, a1 = a0 + Math.PI * 2 / SEG;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            face(vc, m, argb, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, argb, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, argb, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, argb, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    /** The hand: a flat steel bar along +x from wide of the crystal's foot (#560) to the dial, 0.024 wide. */
    private static void bar(VertexConsumer vc, Matrix4f m) {
        float x0 = HAND_FROM, x1 = RING_R - RING_W + 0.005F, w = 0.012F, h = 0.008F;
        face(vc, m, -1, 0, 1, 0, x0, h, -w, x1, h, -w, x1, h, w, x0, h, w);
        face(vc, m, -1, 0, -1, 0, x0, -h, w, x1, -h, w, x1, -h, -w, x0, -h, -w);
        face(vc, m, -1, 0, 0, -1, x0, h, -w, x0, -h, -w, x1, -h, -w, x1, h, -w);
        face(vc, m, -1, 0, 0, 1, x1, h, w, x1, -h, w, x0, -h, w, x0, h, w);
    }

    /** #560: where the hand starts: past the crystal's widest part (0.25 x its scale) with a gap. */
    static final float HAND_FROM = (float) (0.25 * CRYSTAL_SCALE) + 0.04F;

    private static final float[][] UV = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
    private static final Vector3f N = new Vector3f();
    private static final Vector3f[] V = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

    /** One quad, drawn both ways round so winding never hides it (render thread only). */
    private static void face(VertexConsumer vc, Matrix4f m, int argb, float nx, float ny, float nz, float... p) {
        Vector3f n = m.transformDirection(nx, ny, nz, N).normalize();
        for (int i = 0; i < 4; i++) m.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], V[i]);
        for (int i = 0; i < 4; i++) steel(vc, V[i], UV[i], n, 1, argb);
        for (int i = 3; i >= 0; i--) steel(vc, V[i], UV[i], n, -1, argb);
    }

    private static void steel(VertexConsumer vc, Vector3f p, float[] uv, Vector3f n, float sign, int argb) {
        vc.addVertex(p.x, p.y, p.z).setColor(argb).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 0.85F})
                    out.accept(new Vector3f(x, y, z));
    }
}
