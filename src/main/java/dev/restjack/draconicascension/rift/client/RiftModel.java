package dev.restjack.draconicascension.rift.client;

import codechicken.lib.colour.Colour;
import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.brandon3055.draconicevolution.client.DEShaders;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.brandon3055.draconicevolution.client.render.tile.RenderTileEnergyCrystal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.rift.RiftLogic;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * The Rift look (#7 "a spinning portal-style core"): Draconic's full energy crystal with its shader in the channel
 * colour, floating above the slab, inside a tall vertical portal ring that turns and a flat ring that counter-spins.
 * Offline: dim grey, slow. Same approach as WardModel (DE's shader + OBJ, steel rings as plain quads).
 */
public final class RiftModel {
    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/models/crystal_no_shader.png"));
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;
    /** Portal rim: Draconium block texture. Portal tint: an emissive translucent layer over the End-portal starfield. */
    private static final RenderType DRACONIUM = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/block/draconium_block.png"));
    private static final RenderType TINT = RenderTypes.entityTranslucentEmissive(Identifier.withDefaultNamespace("textures/block/white_concrete.png"));
    private final CCModel crystal;

    public RiftModel(boolean backfaced) {
        CCModel full = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse().values());
        crystal = backfaced ? full.backfacedCopy() : full;
    }

    /** Crystal centre height in the block, per tier (the gate sits on a taller slab, smaller core). */
    public static double centre(int tier) {
        return tier == RiftLogic.GATE ? 0.72 : 0.62;
    }

    /** Height of the floating portal ring above the block's base (about a block above the crystal); the Gate's is lower. */
    public static float portalY(int tier) {
        return tier == RiftLogic.GATE ? 1.35F : 1.6F;
    }

    /** Portal ring radius: 3/4 block wide, the Gate's 1/2. */
    public static float portalR(int tier) {
        return tier == RiftLogic.GATE ? 0.25F : 0.375F;
    }

    private static double scale(int tier) {
        return tier == RiftLogic.GATE ? 0.18 : tier == RiftLogic.WYVERN ? 0.22 : 0.26;
    }

    /**
     * @param rgb      channel colour (0xRRGGBB)
     * @param online   bright and fast when online
     * @param distance 0 = near (shader), 1 = far (plain texture)
     */
    public void emit(MultiBufferSource buffers, int tier, int rgb, boolean online, float time, float distance, int flow) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        double cy = centre(tier) + (online ? Math.sin(time * 0.05) * 0.02 : 0);
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, cy, 0.5);
        mat.scale(-scale(tier));
        mat.rotate(time / (online ? 120F : 600F), new Vector3(0, 1, 0));
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
        if (!online) {
            r = g = b = 0.14F;
        }
        if (distance < 1) {
            DEShaders.ENERGY_CRYSTAL.setMipmap(distance);
            DEShaders.ENERGY_CRYSTAL.setColour(r * 0.8F, g * 0.8F, b * 0.8F);
            ccrs.bind(RenderTileEnergyCrystal.crystalType, buffers);
        } else {
            ccrs.baseColour = Colour.packRGBA(Math.min(1, r * 1.3F), Math.min(1, g * 1.3F), Math.min(1, b * 1.3F), 1F);
            ccrs.bind(FALLBACK, buffers);
        }
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;

        float s = (float) (scale(tier) / 0.26);
        float spin = online ? time * 0.03F : time * 0.004F;
        VertexConsumer vc = buffers.getBuffer(STEEL);
        // the portal ring: upright, turning about the vertical axis
        ring(vc, new Matrix4f().translate(0.5F, (float) cy, 0.5F).rotateY(spin).rotateX((float) (Math.PI / 2)), 0.30F * s, 0.03F * s, 0.012F);
        // a flat ring counter-spinning around the waist
        ring(vc, new Matrix4f().translate(0.5F, (float) cy - 0.02F, 0.5F).rotateY(-spin * 1.6F).rotateX(0.15F), 0.24F * s, 0.018F * s, 0.009F);
        portal(buffers, tier, rgb, online ? flow : 0, time);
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
        return new Matrix4f().translate(0.5F, portalY(tier), 0.5F).rotateY(time * 0.0105F).rotateX(TILT);
    }

    private static void portal(MultiBufferSource buffers, int tier, int rgb, int flow, float time) {
        float r = portalR(tier);
        Matrix4f m = portalMatrix(tier, time);
        ring(buffers.getBuffer(DRACONIUM), new Matrix4f(m), r, 0.055F * r / 0.375F, 0.03F);
        boolean active = flow > 0;
        int col = active ? rgb & 0xFFFFFF : 0x0A0614;
        int base = active ? 0x40 + flow * 0x12 : 0x88;
        float spin = time * (active ? 0.02F + flow * 0.006F : 0.003F);
        VertexConsumer vc = buffers.getBuffer(TINT);
        int seg = 16;
        float ri = r - 0.05F * r / 0.375F;
        Vector3f up = m.transformDirection(0, 1, 0, new Vector3f()).normalize();
        for (int i = 0; i < seg; i++) {
            double a0 = spin + i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            int argb = Math.min(255, base + (i % 2 == 0 ? 0x24 : -0x18)) << 24 | col;
            float x0 = ri * (float) Math.cos(a0), z0 = ri * (float) Math.sin(a0), x1 = ri * (float) Math.cos(a1), z1 = ri * (float) Math.sin(a1);
            for (float side : new float[]{1, -1}) {
                float yy = 0.004F * side;
                Vector3f c = m.transformPosition(0, yy, 0, new Vector3f()), p0 = m.transformPosition(x0, yy, z0, new Vector3f()),
                        p1 = m.transformPosition(x1, yy, z1, new Vector3f());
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
        int seg = 32;
        float ri = r - w;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            face(vc, m, 0, 1, 0, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
            face(vc, m, 0, -1, 0, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * r, -h, s1 * r, c0 * r, -h, s0 * r);
            face(vc, m, cm, 0, sm, c0 * r, h, s0 * r, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * r, h, s1 * r);
            face(vc, m, -cm, 0, -sm, c1 * ri, h, s1 * ri, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri, c0 * ri, h, s0 * ri);
        }
    }

    private static void face(VertexConsumer vc, Matrix4f m, float nx, float ny, float nz, float... p) {
        Vector3f n = m.transformDirection(nx, ny, nz, new Vector3f()).normalize();
        Vector3f[] v = new Vector3f[4];
        for (int i = 0; i < 4; i++) v[i] = m.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], new Vector3f());
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < 4; i++) steel(vc, v[i], uv[i], n, 1);
        for (int i = 3; i >= 0; i--) steel(vc, v[i], uv[i], n, -1);
    }

    private static void steel(VertexConsumer vc, Vector3f p, float[] uv, Vector3f n, float sign) {
        vc.addVertex(p.x, p.y, p.z).setColor(-1).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(n.x * sign, n.y * sign, n.z * sign);
    }

    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 1.7F})
                    out.accept(new Vector3f(x, y, z));
    }

    static float far(double distSq) {
        return (float) MathHelper.clip((distSq - 5) / 4096, 0, 1);
    }
}
