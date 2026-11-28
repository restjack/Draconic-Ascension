package dev.restjack.draconicascension.ward.client;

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
import dev.restjack.draconicascension.ward.WardLogic;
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
 * The Ward Crystal look from the spec mockup (v3): the Field Crystal slab (block model) with DE's half crystal and
 * energy-crystal shader in Rose, two thin crossed steel rings turning like a gyroscope, and a lattice dome (lines) that
 * flickers red on low power and is hidden when the ward is down or off. Numbers copied from the mockup's three.js scene.
 */
public final class WardModel {
    /** Mockup: shader colour Rose (0.7, 0.05, 0.35); low-power flicker red (0.9, 0.08, 0.04); down grey (0.12, 0.12, 0.14). */
    static final float[] ROSE = {0.7F, 0.05F, 0.35F}, LOW = {0.9F, 0.08F, 0.04F}, DOWN = {0.12F, 0.12F, 0.14F};
    static final int DOME_ROSE = 0xFF6FB0, DOME_LOW = 0xFF3020;

    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/models/crystal_no_shader.png"));
    private static final RenderType STEEL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final int FULL_BRIGHT = 0xF000F0;

    static final double SOCKET_Y = 5 / 16D;
    private static final double CRYSTAL_SCALE = 0.55;
    /** Mockup CY: middle of the crystal; the rings bob around CY + 0.03. */
    static final double CRYSTAL_Y = SOCKET_Y + 0.84 * CRYSTAL_SCALE / 2;
    static final float DOME_R = 0.47F;

    private final CCModel crystal;

    public WardModel(boolean backfaced) {
        CCModel half = new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/crystal_half.obj")).quads().ignoreMtl().parse().get("Crystal");
        crystal = backfaced ? half.backfacedCopy() : half;
    }

    /** Crystal colour for this state and time (seconds); low flickers between red and rose like the mockup. */
    static float[] colour(int state, float seconds) {
        if (state == WardLogic.DOWN || state == WardLogic.OFF) return DOWN;
        if (state == WardLogic.LOW && Math.sin(seconds * 14) > 0.2) return LOW;
        return ROSE;
    }

    /**
     * @param time     animation time in ticks (client ticks + partial)
     * @param distance 0 = near (shader), 1 = far (plain texture fallback)
     */
    public void emit(MultiBufferSource buffers, int state, float time, float distance) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        ccrs.baseColour = 0xFFFFFFFF;
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, SOCKET_Y - 0.005, 0.5);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-CRYSTAL_SCALE);
        mat.rotate(time / 400F, new Vector3(0, 1, 0)); // DE's I/O crystal speed (mockup: ticks / 400)
        float[] c = colour(state, time / 20F);
        if (distance < 1) {
            DEShaders.ENERGY_CRYSTAL.setMipmap(distance);
            DEShaders.ENERGY_CRYSTAL.setColour(c[0], c[1], c[2]);
            ccrs.bind(RenderTileEnergyCrystal.crystalType, buffers);
        } else {
            ccrs.baseColour = Colour.packRGBA(c[0] * 1.4F, c[1] * 1.4F, c[2] * 1.4F, 1F);
            ccrs.bind(FALLBACK, buffers);
        }
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;

        // Gyroscope: ring 1 tilted 0.3 rad (spinning in its own plane), ring 2 tumbling on two axes. Mockup radii .26 / .215.
        float y = (float) (CRYSTAL_Y + 0.03 + Math.sin(time * 0.045) * 0.03);
        VertexConsumer vc = buffers.getBuffer(STEEL);
        ring(vc, new Matrix4f().translate(0.5F, y, 0.5F).rotateX(0.3F).rotateY(time * 0.025F), 0.26F, 0.018F, 0.009F);
        ring(vc, new Matrix4f().translate(0.5F, y, 0.5F).rotateX(time * 0.02F).rotateY(time * 0.031F).rotateX((float) (Math.PI / 2)), 0.215F, 0.016F, 0.008F);
    }

    /**
     * Dome line segments (block space), mockup layout: latitude circles at 0, 0.35, 0.7, 1.05 rad (48 segments) and 8
     * meridians (16 segments each), radius 0.47 around the socket, turning slowly backwards.
     */
    static float[] dome(float time) {
        float[] out = new float[(4 * 48 + 8 * 16) * 6];
        int o = 0;
        float spin = -time * 0.004F, cy = (float) SOCKET_Y;
        for (float lat : new float[]{0F, 0.35F, 0.7F, 1.05F}) {
            float rr = (float) (DOME_R * Math.cos(lat)), yy = (float) (DOME_R * Math.sin(lat)) + cy;
            for (int i = 0; i < 48; i++) {
                double a0 = i / 48D * Math.PI * 2 + spin, a1 = (i + 1) / 48D * Math.PI * 2 + spin;
                o = put(out, o, 0.5F + rr * (float) Math.cos(a0), yy, 0.5F + rr * (float) Math.sin(a0), 0.5F + rr * (float) Math.cos(a1), yy, 0.5F + rr * (float) Math.sin(a1));
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = k / 8D * Math.PI * 2 + spin;
            for (int i = 0; i < 16; i++) {
                double l0 = i / 16D * Math.PI / 2, l1 = (i + 1) / 16D * Math.PI / 2;
                o = put(out, o, 0.5F + (float) (DOME_R * Math.cos(l0) * Math.cos(a)), cy + (float) (DOME_R * Math.sin(l0)), 0.5F + (float) (DOME_R * Math.cos(l0) * Math.sin(a)),
                        0.5F + (float) (DOME_R * Math.cos(l1) * Math.cos(a)), cy + (float) (DOME_R * Math.sin(l1)), 0.5F + (float) (DOME_R * Math.cos(l1) * Math.sin(a)));
            }
        }
        return out;
    }

    private static int put(float[] out, int o, float... v) {
        System.arraycopy(v, 0, out, o, 6);
        return o + 6;
    }

    /** Dome colour (ARGB) for this state: rose with the mockup's slow pulse, red flicker when low, 0 = hidden. */
    static int domeColour(int state, float seconds) {
        if (state == WardLogic.DOWN || state == WardLogic.OFF) return 0;
        float flick = state == WardLogic.LOW ? (Math.sin(seconds * 14) > 0.2 ? 1F : 0.3F) : 1F;
        float alpha = (0.22F + 0.12F * (float) Math.sin(seconds * 1.6)) * flick;
        // the mockup draws the dome additively; lines here are alpha-blended, so lift it a little to read the same
        int a = Math.min(255, Math.round(alpha * 1.6F * 255));
        return a << 24 | (state == WardLogic.LOW ? DOME_LOW : DOME_ROSE);
    }

    /** Flat steel band (outer radius r, width w, half height h), 32 segments, all four sides; same as the Field Crystal ring. */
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
                for (float y : new float[]{0F, 0.85F})
                    out.accept(new Vector3f(x, y, z));
    }
}
