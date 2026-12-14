package dev.restjack.draconicascension.fieldcrystal.client;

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
import dev.restjack.draconicascension.client.FarTint;
import dev.restjack.draconicascension.client.CrystalLook;
import dev.restjack.draconicascension.ui.CreativeLook;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The "Socket" look (restjack's pick, 2026-11-27): a teal half crystal (DA's crystal OBJ and crystal shader, #174) growing out of the
 * socket on top of the slab, with one floating steel ring like the Fusion Conductor's. Tier lives in the block model
 * (strip colour + pips). Drawn in block space (0..1); shared by the block entity renderer and the item renderer.
 */
public final class FieldCrystalModel {
    /** Teal crystal colours per tier, a little brighter each tier. */
    /** Per look: Drake .. Chaotic teal, then the Creative pink (#503, {@link CreativeLook#LOOK}; times 1.4 is {@link CreativeLook#RGB}). */
    private static final float[][] CRYSTAL = {{0F, 0.45F, 0.42F}, {0F, 0.55F, 0.52F}, {0F, 0.62F, 0.58F}, {0.04F, 0.72F, 0.66F}, creative()};

    private static float[] creative() {
        int c = CreativeLook.RGB;
        return new float[]{(c >> 16 & 255) / 255F / 1.4F, (c >> 8 & 255) / 255F / 1.4F, (c & 255) / 255F / 1.4F};
    }

    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    /** Same steel as the Fusion Conductor ring. */
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;

    /** Top of the slab (block model is 5/16 high); the crystal grows from here. */
    private static final double SOCKET_Y = 5 / 16D;
    private static final double CRYSTAL_SCALE = 0.55;
    /** Middle of the crystal, where power arcs start. */
    public static final double CRYSTAL_Y = SOCKET_Y + 0.84 * CRYSTAL_SCALE / 2;

    private final CCModel crystal;
    /** Block renderer path (job 21 R1): crystal and ring built once, turned through the pose each frame. */
    private final CrystalCache cache;
    private CachedGeo ringGeo;

    public FieldCrystalModel(boolean backfaced) {
        CCModel half = new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal_half.obj")).quads().ignoreMtl().parse().get("Crystal");
        crystal = backfaced ? half.backfacedCopy() : half;
        cache = new CrystalCache(crystal);
    }

    /** Crystal placement: grows from the socket, upside-down half crystal, turning at DE's I/O crystal speed. */
    private static Matrix4 crystalMat(float time) {
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, SOCKET_Y - 0.005, 0.5);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-CRYSTAL_SCALE);
        mat.rotate(time / 400F, new Vector3(0, 1, 0)); // DE's I/O crystal speed
        return mat;
    }

    /** Ring placement: bobbing over the crystal, tilted, turning. */
    private static Matrix4f ringMat(float time) {
        float y = (float) (CRYSTAL_Y + 0.03 + Math.sin(time * 0.045) * 0.03);
        return new Matrix4f().translate(0.5F, y, 0.5F).rotateY(time * 0.025F).rotateX(0.3F);
    }

    /** This frame's crystal in its own space (shader parameters set here); place it with {@link #crystalPose}. */
    public CrystalLook crystal(int tier, float distance) {
        float[] c = CRYSTAL[tier];
        return crystal(distance, c[0], c[1], c[2]);
    }

    /** #370: {@link #crystal(int, float)} in another colour (the Decorative Crystal's tier colour); the same far-look rule. */
    public CrystalLook crystal(float distance, float r, float g, float b) {
        return cache.crystal(distance, r, g, b, FALLBACK, FarTint.rgba(r, g, b, 1.4F));
    }

    /** The tier's crystal colour (0xRRGGBB, as the far look draws it), for the core glow (#97). */
    public static int crystalRgb(int tier) {
        float[] c = CRYSTAL[Math.max(0, Math.min(CRYSTAL.length - 1, tier))];
        return dev.restjack.draconicascension.client.StatusGlow.pack(c[0] * 1.4F, c[1] * 1.4F, c[2] * 1.4F);
    }

    /** Scratch for {@link #crystalPose} (render thread only, extraction). */
    private static final double[] POSE_SCRATCH = new double[16];

    /** This frame's crystal placement: {@link #crystalMat}'s floats, with no CCL Matrix4 (#294). */
    public static Matrix4f crystalPose(float time) {
        return dev.restjack.draconicascension.client.SocketCrystalPose.pose(0.5, SOCKET_Y - 0.005, 0.5, CRYSTAL_SCALE, time / 400F, POSE_SCRATCH);
    }

    /** The steel ring in its own space (static); place it with {@link #ringPose}. */
    public ExtractedModel ring() {
        if (ringGeo == null) ringGeo = CachedGeo.capture(b -> ring(b.getBuffer(STEEL), new Matrix4f(), 0.26F, 0.03F, 0.02F));
        return ringGeo.frame();
    }

    public static Matrix4f ringPose(float time) {
        return ringMat(time);
    }

    /**
     * @param time     animation time in ticks (client ticks + partial)
     * @param distance 0 = near (crystal shader), 1 = far (plain texture fallback), like DE's crystal renderer
     */
    public void emit(MultiBufferSource buffers, int tier, float time, float distance) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        Matrix4 mat = crystalMat(time);
        float[] c = CRYSTAL[tier];
        CrystalCache.bind(ccrs, buffers, mat, distance, c[0], c[1], c[2], FALLBACK, FarTint.rgba(c[0], c[1], c[2], 1.4F));
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;

        ring(buffers.getBuffer(STEEL), ringMat(time), 0.26F, 0.03F, 0.02F);
    }

    /** Flat steel band (outer radius r, width w, half height h), 24 segments, all four sides. */
    private static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h) {
        int seg = 24;
        float ri = r - w;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            // top, bottom, outer, inner
            face(vc, m, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    /** One quad, drawn both ways round so winding never hides it. */
    private static final float[][] UV = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
    /** Scratch vectors, reused every face (emit runs on the render thread only). */
    private static final Vector3f N = new Vector3f();
    private static final Vector3f[] V = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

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

    /** Bounds of everything emit() can draw, for the item renderer. */
    public static void extents(Consumer<org.joml.Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 0.85F})
                    out.accept(new Vector3f(x, y, z));
    }
}
