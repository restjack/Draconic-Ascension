package dev.restjack.draconicascension.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Draws a crystal's status glow (#97, {@link StatusGlow}): DA's soft halo (the Pedestal's {@code pedestal_halo.png})
 * facing the camera in the crystal's core, pulled a little toward the viewer so the crystal never hides it.
 * Every crystal block renderer uses it; items never glow.
 * <p>
 * The {@code eyes} type blends by alpha in this Minecraft (not additive), so the halo is white with the glow in its alpha
 * (#219). With the glow in the grey of opaque pixels it drew as a dark / tinted round disc over the crystal.
 * {@code HaloTextureTest} keeps it that way. The halo stays centred on the core from every side (#225, {@link HaloQuad}).
 */
public final class StatusGlowRenderer {
    private StatusGlowRenderer() {}

    private static final RenderType HALO = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/block/pedestal_halo.png"));

    /**
     * Draws the glow (from {@link StatusGlow#argb}; 0 draws nothing) at (x, y, z) in block space: a camera-facing halo of half
     * size {@code r}, moved {@code front} toward the viewer so it shows over the crystal's near face.
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, float x, float y, float z, float r, float front,
                              int argb) {
        if (argb == 0) return;
        halo(pose, collector, camera, HALO, x, y, z, r, front, argb);
    }

    /**
     * A camera-facing halo quad of half size {@code r} in {@code type}, centred on (x, y, z) of {@code pose}'s block space
     * and moved {@code front} toward the eye along the line to it ({@link HaloQuad}, #225). Every status glow and the Portal
     * Pedestal orb halo use it, so they stay centred from every side.
     */
    public static void halo(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, RenderType type, float x, float y, float z,
                            float r, float front, int argb) {
        Vector3f core = pose.last().pose().transformPosition(x, y, z, new Vector3f()); // camera-relative: the eye is at 0
        float[] c = HaloQuad.centre(core.x(), core.y(), core.z(), front);
        Quaternionf q = camera.orientation;
        float[][] v = HaloQuad.corners(c, q.x(), q.y(), q.z(), q.w(), r);
        float[] back = HaloQuad.rotate(0, 0, 1, q.x(), q.y(), q.z(), q.w());
        collector.submitCustomGeometry(new PoseStack(), type, (p, vc) -> {
            // symmetric about the centre; both windings: the eyes pipeline culls back faces
            vertex(vc, v[0], back, argb, 0, 1);
            vertex(vc, v[1], back, argb, 1, 1);
            vertex(vc, v[2], back, argb, 1, 0);
            vertex(vc, v[3], back, argb, 0, 0);
            vertex(vc, v[0], back, argb, 0, 1);
            vertex(vc, v[3], back, argb, 0, 0);
            vertex(vc, v[2], back, argb, 1, 0);
            vertex(vc, v[1], back, argb, 1, 1);
        });
    }

    private static void vertex(VertexConsumer vc, float[] at, float[] n, int argb, float u, float v) {
        vc.addVertex(at[0], at[1], at[2]).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(n[0], n[1], n[2]);
    }
}
