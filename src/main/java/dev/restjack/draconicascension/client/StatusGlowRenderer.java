package dev.restjack.draconicascension.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Draws a crystal's status glow (#97, {@link StatusGlow}): DA's soft halo (the Pedestal's {@code pedestal_halo.png})
 * facing the camera in the crystal's core, pulled a little toward the viewer so the crystal never hides it.
 * Every crystal block renderer uses it; items never glow.
 * <p>
 * The {@code eyes} type blends by alpha in this Minecraft (not additive), so the halo is white with the glow in its alpha
 * (#219). With the glow in the grey of opaque pixels it drew as a dark / tinted round disc over the crystal.
 * {@code HaloTextureTest} keeps it that way.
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
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(camera.orientation);
        pose.translate(0, 0, front); // local +z points back at the camera
        collector.submitCustomGeometry(pose, HALO, (p, vc) -> {
            // both windings: the eyes pipeline culls back faces
            vertex(vc, p, -r, -r, argb, 0, 1);
            vertex(vc, p, r, -r, argb, 1, 1);
            vertex(vc, p, r, r, argb, 1, 0);
            vertex(vc, p, -r, r, argb, 0, 0);
            vertex(vc, p, -r, -r, argb, 0, 1);
            vertex(vc, p, -r, r, argb, 0, 0);
            vertex(vc, p, r, r, argb, 1, 0);
            vertex(vc, p, r, -r, argb, 1, 1);
        });
        pose.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, int argb, float u, float v) {
        vc.addVertex(p, x, y, 0).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 0, 1);
    }
}
