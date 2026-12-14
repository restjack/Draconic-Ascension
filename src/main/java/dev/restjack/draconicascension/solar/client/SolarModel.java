package dev.restjack.draconicascension.solar.client;

import codechicken.lib.colour.Colour;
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
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.FarTint;
import dev.restjack.draconicascension.client.CrystalLook;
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
 * Solar Crystal look (owner's pick 2026-11-29, mockup "C gimbal" with the "cored shell" crystal): the slab (block model),
 * two steel posts holding a gimbal (a vertical ring turning about the east-west axis and a level ring turning about up),
 * and inside it a translucent tier-coloured shell with DA's crystal shader core (#174, was DE's energy-crystal shader). The crystal tilts toward the sun
 * along its east-west path and stands upright at night. Ring speed follows the output, so the rings stop when there is
 * no sunlight. The core keeps its tier colour at full strength (#97: it used to dim with the output); the state shows as
 * the core glow ({@code StatusGlow}, drawn by the block renderer). Corner gems: one per link the tier has, lit when bound.
 */
public final class SolarModel {
    /** Shell / core colour per look: Drake silver-blue, Wyvern purple, Draconic orange, Chaotic red, Creative pink (#503). */
    static final float[][] TIER = {{0.55F, 0.7F, 0.95F}, {0.55F, 0.15F, 0.95F}, {1.0F, 0.5F, 0.08F}, {0.9F, 0.06F, 0.12F},
            {(CreativeLook.RGB >> 16 & 255) / 255F, (CreativeLook.RGB >> 8 & 255) / 255F, (CreativeLook.RGB & 255) / 255F}};
    /** CCL baseColour is RGBA, not ARGB. */
    static final int GEM_LIT = 0xC48CFFFF, GEM_DIM = 0x4A3560FF;

    private static final RenderType GLASS = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;

    static final float SLAB_TOP = 5 / 16F, CY = 0.64F, POST_X = 0.29F;
    /** crystal.obj is 1.5 tall and 0.43 wide; these scales give a 0.39 shell and a 0.18 core. */
    private static final double SHELL = 0.26, CORE = 0.12, GEM = 0.07;
    static final float[][] CORNERS = {{0.14F, 0.14F}, {0.86F, 0.14F}, {0.86F, 0.86F}, {0.14F, 0.86F}};

    private final CCModel crystal;
    /**
     * Block renderer path (#261): the core, shell and gems from one crystal captured once ({@link CrystalCache}), the posts
     * and the two gimbal rings captured once in their own space; each frame only places them through the pose. Same
     * parts, colours and light as {@link #emit}, which the item still uses.
     */
    private final CrystalCache cache;
    private CachedGeo posts, ringUpright, ringLevel;

    public SolarModel(boolean backfaced) {
        CCModel full = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse().values());
        crystal = backfaced ? full.backfacedCopy() : full;
        cache = new CrystalCache(crystal);
    }

    private static float[] tier(int tier) {
        return TIER[Math.max(0, Math.min(TIER.length - 1, tier))];
    }

    /** The core this frame (crystal shader near, plain far; shader parameters taken here, so call during extraction). Place with {@link #coreMat}. */
    public CrystalLook core(int tier, float distance) {
        float[] c = tier(tier);
        return cache.crystal(distance, c[0], c[1], c[2], GLASS, FarTint.rgba(c[0], c[1], c[2], 1.4F));
    }

    /** The tier-tinted glass shell. Place with {@link #shellMat}. */
    public ExtractedModel shell(int tier) {
        return cache.plain(GLASS, shellRgba(tier(tier)));
    }

    /** A corner gem, lit (bound link) or dim. Place with {@link #gemMat}. */
    public ExtractedModel gem(boolean lit) {
        return cache.plain(GLASS, lit ? GEM_LIT : GEM_DIM);
    }

    /** The two steel posts (still, block space). */
    public ExtractedModel posts() {
        if (posts == null) posts = CachedGeo.capture(b -> posts(b.getBuffer(STEEL), new Matrix4f()));
        return posts.frame();
    }

    /** The upright gimbal ring in its own space. Place with {@link #ringUprightMat}. */
    public ExtractedModel ringUpright() {
        if (ringUpright == null) ringUpright = CachedGeo.capture(b -> ring(b.getBuffer(STEEL), new Matrix4f(), POST_X, 0.022F, 0.01F));
        return ringUpright.frame();
    }

    /** The level gimbal ring in its own space. Place with {@link #ringLevelMat}. */
    public ExtractedModel ringLevel() {
        if (ringLevel == null) ringLevel = CachedGeo.capture(b -> ring(b.getBuffer(STEEL), new Matrix4f(), 0.22F, 0.018F, 0.008F));
        return ringLevel.frame();
    }

    // Scratch for the placement matrices below: render thread only, and each result is used (copied into the pose) at once.
    private static final Matrix4 SCRATCH = new Matrix4();
    private static final Vector3 X_AXIS = new Vector3(1, 0, 0), Y_AXIS = new Vector3(0, 1, 0), Z_AXIS = new Vector3(0, 0, 1);

    public static Matrix4f coreMat(float aim, float time, Matrix4f dest) {
        return CachedGeo.toMatrix4f(crystalMatrix(SCRATCH, aim, CORE, time / 300F), dest);
    }

    public static Matrix4f shellMat(float aim, float time, Matrix4f dest) {
        return CachedGeo.toMatrix4f(crystalMatrix(SCRATCH, aim, SHELL, -time / 900F), dest);
    }

    public static Matrix4f gemMat(int i, float time, Matrix4f dest) {
        return CachedGeo.toMatrix4f(gemMatrix(SCRATCH, i, time), dest);
    }

    public static Matrix4f ringUprightMat(float ring, Matrix4f dest) {
        return dest.identity().translate(0.5F, CY, 0.5F).rotateX(ring * 0.6F).rotateZ((float) (Math.PI / 2));
    }

    public static Matrix4f ringLevelMat(float ring, Matrix4f dest) {
        return dest.identity().translate(0.5F, CY, 0.5F).rotateX(ring * 0.6F).rotateY(ring);
    }

    private static int shellRgba(float[] c) {
        return Colour.packRGBA(Math.min(1, c[0] * 1.3F), Math.min(1, c[1] * 1.3F), Math.min(1, c[2] * 1.3F), 0.38F);
    }

    /**
     * @param tier     look: 0..3, or 4 Creative (#503)
     * @param aim      crystal tilt in degrees, positive = toward the east (morning)
     * @param ring     gimbal angle in radians (accumulated by the caller at a speed that follows frac)
     * @param links    corner gems the tier has; {@code bound} of them lit
     * @param distance 0 = near (crystal shader), 1 = far (plain texture)
     */
    public void emit(MultiBufferSource buffers, int tier, float aim, float ring, int links, int bound, float time, float distance) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        float[] c = TIER[Math.max(0, Math.min(TIER.length - 1, tier))];

        // Core: DA's crystal shader in the tier colour (#174).
        Matrix4 mat = crystalMatrix(aim, CORE, time / 300F);
        CrystalCache.bind(ccrs, buffers, mat, distance, c[0], c[1], c[2], GLASS, FarTint.rgba(c[0], c[1], c[2], 1.4F));
        DEModelEmission.render(crystal, ccrs, mat);

        // Shell: tier-tinted glass around the core, turning slowly the other way.
        ccrs.baseColour = shellRgba(c);
        ccrs.bind(GLASS, buffers);
        DEModelEmission.render(crystal, ccrs, crystalMatrix(aim, SHELL, -time / 900F));

        // Corner gems: one per link the tier has; bound ones lit purple.
        for (int i = 0; i < links && i < 4; i++) {
            Matrix4 g = gemMatrix(new Matrix4(new PoseStack()), i, time);
            ccrs.baseColour = i < bound ? GEM_LIT : GEM_DIM;
            ccrs.bind(GLASS, buffers);
            DEModelEmission.render(crystal, ccrs, g);
        }
        ccrs.baseColour = -1;

        // Gimbal: two posts, a vertical ring turning about east-west, a level ring turning about up.
        VertexConsumer vc = buffers.getBuffer(STEEL);
        Matrix4f id = new Matrix4f();
        posts(vc, id);
        ring(vc, ringUprightMat(ring, new Matrix4f()), POST_X, 0.022F, 0.01F);
        ring(vc, ringLevelMat(ring, new Matrix4f()), 0.22F, 0.018F, 0.008F);
    }

    private static void posts(VertexConsumer vc, Matrix4f id) {
        box(vc, id, 0.5F - POST_X - 0.025F, SLAB_TOP, 0.475F, 0.5F - POST_X + 0.015F, CY, 0.525F);
        box(vc, id, 0.5F + POST_X - 0.015F, SLAB_TOP, 0.475F, 0.5F + POST_X + 0.025F, CY, 0.525F);
    }

    private static Matrix4 crystalMatrix(float aimDeg, double scale, float spin) {
        return crystalMatrix(new Matrix4(new PoseStack()), aimDeg, scale, spin);
    }

    /** Crystal centred in the gimbal, tilted toward the sun about the north-south axis, spinning on its own axis. */
    private static Matrix4 crystalMatrix(Matrix4 mat, float aimDeg, double scale, float spin) {
        mat.setIdentity();
        mat.translate(0.5, CY, 0.5);
        mat.rotate(-aimDeg * MathHelper.torad, Z_AXIS); // morning: top leans east (+x)
        mat.rotate(180 * MathHelper.torad, X_AXIS);
        mat.scale(-scale);
        mat.rotate(spin, Y_AXIS);
        return mat;
    }

    /** Corner gem i: on its corner over the slab, turning. */
    private static Matrix4 gemMatrix(Matrix4 g, int i, float time) {
        g.setIdentity();
        g.translate(CORNERS[i][0], SLAB_TOP + 0.75 * GEM, CORNERS[i][1]);
        g.scale(GEM);
        g.rotate(time / 200F + i, Y_AXIS);
        return g;
    }

    /** Beam ends in block space: from the crystal down to the four cell quadrants. */
    static final float[][] BEAM_TO = {{0.32F, 0.32F}, {0.68F, 0.32F}, {0.68F, 0.68F}, {0.32F, 0.68F}};

    // ------------------------------------------------------------------ steel geometry (same band as the Ward / Field rings)

    private static final int SEG = 32;
    private static final float[] COS = new float[SEG + 1], SIN = new float[SEG + 1], COS_MID = new float[SEG], SIN_MID = new float[SEG];

    static {
        for (int i = 0; i <= SEG; i++) {
            double a = i * Math.PI * 2 / SEG;
            COS[i] = (float) Math.cos(a);
            SIN[i] = (float) Math.sin(a);
            if (i < SEG) {
                double m = a + Math.PI / SEG;
                COS_MID[i] = (float) Math.cos(m);
                SIN_MID[i] = (float) Math.sin(m);
            }
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float h) {
        float ri = r - w;
        for (int i = 0; i < SEG; i++) {
            float c0 = COS[i], s0 = SIN[i], c1 = COS[i + 1], s1 = SIN[i + 1], cm = COS_MID[i], sm = SIN_MID[i];
            face(vc, m, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1) {
        face(vc, m, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        face(vc, m, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(vc, m, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        face(vc, m, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(vc, m, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(vc, m, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    // Scratch for face(): render thread only.
    private static final Vector3f N = new Vector3f();
    private static final Vector3f[] V = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final float[] U = {0, 0, 1, 1}, UV_V = {0, 1, 1, 0};

    private static void face(VertexConsumer vc, Matrix4f m, float nx, float ny, float nz, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        m.transformDirection(nx, ny, nz, N).normalize();
        m.transformPosition(x0, y0, z0, V[0]);
        m.transformPosition(x1, y1, z1, V[1]);
        m.transformPosition(x2, y2, z2, V[2]);
        m.transformPosition(x3, y3, z3, V[3]);
        for (int i = 0; i < 4; i++) steel(vc, V[i], i, N, 1);
        for (int i = 3; i >= 0; i--) steel(vc, V[i], i, N, -1);
    }

    private static void steel(VertexConsumer vc, Vector3f p, int uv, Vector3f n, float sign) {
        vc.addVertex(p.x, p.y, p.z).setColor(-1).setUv(U[uv], UV_V[uv]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 0.92F})
                    out.accept(new Vector3f(x, y, z));
    }
}
