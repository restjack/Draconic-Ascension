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
 * {@link CreativeLook}), and a flat steel dial ring over it that turns like a clock hand: faster the higher the
 * multiplier, slow while it is idle. Block space (0..1); shared by the block entity renderer and the item renderer.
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
    private CachedGeo dialGeo, handGeo;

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

    /** The dial: a flat steel ring round the crystal. Static; place it with {@link #dialPose}. */
    ExtractedModel dial() {
        if (dialGeo == null) dialGeo = CachedGeo.capture(b -> ring(b.getBuffer(STEEL), new Matrix4f(), 0.30F, 0.025F, 0.012F));
        return dialGeo.frame();
    }

    /** The hand: a thin bar from the middle to the dial. Static; place it with {@link #handPose}. */
    ExtractedModel hand() {
        if (handGeo == null) handGeo = CachedGeo.capture(b -> bar(b.getBuffer(STEEL), new Matrix4f()));
        return handGeo.frame();
    }

    static Matrix4f dialPose(float time) {
        return new Matrix4f().translate(0.5F, (float) CRYSTAL_Y + 0.02F, 0.5F).rotateX(0.12F);
    }

    /** The hand turns once every {@code 120 / speed} ticks; {@code turns} is its angle in whole turns. */
    static Matrix4f handPose(float turns) {
        return new Matrix4f().translate(0.5F, (float) CRYSTAL_Y + 0.02F, 0.5F).rotateX(0.12F).rotateY((float) (-turns * Math.PI * 2));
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
        ring(vc, dialPose(time), 0.30F, 0.025F, 0.012F);
        bar(vc, handPose(1 / 6F));
    }

    // ------------------------------------------------------------------ steel

    private static final int SEG = 32;

    /** Flat steel band (outer radius r, width w, half height h), all four sides. */
    private static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h) {
        float ri = r - w;
        for (int i = 0; i < SEG; i++) {
            double a0 = i * Math.PI * 2 / SEG, a1 = a0 + Math.PI * 2 / SEG;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            face(vc, m, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    /** The hand: a flat bar along +x from just outside the crystal to the dial, 0.02 wide. */
    private static void bar(VertexConsumer vc, Matrix4f m) {
        float x0 = 0.13F, x1 = 0.28F, w = 0.012F, h = 0.008F;
        face(vc, m, 0, 1, 0, x0, h, -w, x1, h, -w, x1, h, w, x0, h, w);
        face(vc, m, 0, -1, 0, x0, -h, w, x1, -h, w, x1, -h, -w, x0, -h, -w);
        face(vc, m, 0, 0, -1, x0, h, -w, x0, -h, -w, x1, -h, -w, x1, h, -w);
        face(vc, m, 0, 0, 1, x1, h, w, x1, -h, w, x0, -h, w, x0, h, w);
    }

    private static final float[][] UV = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
    private static final Vector3f N = new Vector3f();
    private static final Vector3f[] V = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

    /** One quad, drawn both ways round so winding never hides it (render thread only). */
    private static void face(VertexConsumer vc, Matrix4f m, float nx, float ny, float nz, float... p) {
        Vector3f n = m.transformDirection(nx, ny, nz, N).normalize();
        for (int i = 0; i < 4; i++) m.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], V[i]);
        for (int i = 0; i < 4; i++) steel(vc, V[i], UV[i], n, 1);
        for (int i = 3; i >= 0; i--) steel(vc, V[i], UV[i], n, -1);
    }

    private static void steel(VertexConsumer vc, Vector3f p, float[] uv, Vector3f n, float sign) {
        vc.addVertex(p.x, p.y, p.z).setColor(-1).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 0.85F})
                    out.accept(new Vector3f(x, y, z));
    }
}
