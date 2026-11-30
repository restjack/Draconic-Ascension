package dev.restjack.draconicascension.picture.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.gadget.client.PointPicture;
import dev.restjack.draconicascension.pedestal.PedestalPortalBlock;
import dev.restjack.draconicascension.pedestal.PedestalPortalTile;
import dev.restjack.draconicascension.pedestal.PortalFace;
import dev.restjack.draconicascension.picture.PictureConfig;
import dev.restjack.draconicascension.picture.PictureRules;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Job 08: the far side's picture on an open portal. Each cell draws its slice of the picture (cropped from the middle to
 * the portal's shape) on both faces, just in front of Draconic's swirl, inset 1/16 on the portal's outer edges so the
 * glowing rim stays. A plain textured quad pair per cell, full bright, tinted for night: no shader, no per-frame work
 * beyond the two quads. Nothing is drawn while the portal loads, without a picture, or with pictures off.
 */
public class PortalPictureRenderer implements BlockEntityRenderer<PedestalPortalTile, PortalPictureRenderer.State> {
    private static final float NEAR = 0.25F - 0.004F, FAR = 0.75F + 0.004F, INSET = 1F / 16F;
    private static final int FULL_BRIGHT = 0xF000F0;

    public PortalPictureRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        Identifier tex;
        boolean spansX, flipped;
        int col, row, w, h, colour;
        float u0, u1, v0, v1;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PedestalPortalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.tex = null;
        BlockState bs = tile.getBlockState();
        if (!PictureConfig.onPortals() || !bs.hasProperty(PedestalPortalBlock.OPEN) || !bs.getValue(PedestalPortalBlock.OPEN)) return;
        String point = tile.pictureId(), owner = tile.pictureOwner();
        if (point.isEmpty()) return;
        PointPicture.Pic pic = PointPicture.get(owner, point);
        if (pic == null) return;
        s.tex = pic.texture();
        s.spansX = bs.getValue(PedestalPortalBlock.AXIS) == Direction.Axis.Z;
        s.flipped = PortalFace.flipped(tile.pictureLook());
        s.col = tile.pictureCol();
        s.row = tile.pictureRow();
        s.w = Math.max(1, tile.pictureW());
        s.h = Math.max(1, tile.pictureH());
        float[] c = PictureRules.cover(pic.width(), pic.height(), s.w, s.h);
        s.u0 = c[0];
        s.u1 = c[1];
        s.v0 = c[2];
        s.v1 = c[3];
        int g = Math.round(255 * pic.tint());
        s.colour = 0xFF000000 | g << 16 | g << 8 | g;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.tex == null) return;
        // the cell's slice, inset on the portal's outer edges (a = along the world's + axis, b = up)
        boolean lowEdge = s.flipped ? s.col == s.w - 1 : s.col == 0, highEdge = s.flipped ? s.col == 0 : s.col == s.w - 1;
        float a0 = lowEdge ? INSET : 0, a1 = highEdge ? 1 - INSET : 1;
        float b0 = s.row == 0 ? INSET : 0, b1 = s.row == s.h - 1 ? 1 - INSET : 1;
        float ua0 = PictureRules.u(a0, s.col, s.w, s.flipped, s.u0, s.u1), ua1 = PictureRules.u(a1, s.col, s.w, s.flipped, s.u0, s.u1);
        float vb0 = PictureRules.v(b0, s.row, s.h, s.v0, s.v1), vb1 = PictureRules.v(b1, s.row, s.h, s.v0, s.v1);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(s.tex, false), (p, vc) -> {
            for (float d : new float[]{NEAR, FAR}) {
                float n = d < 0.5F ? -1 : 1;
                vertex(vc, p, s, a0, b0, d, ua0, vb0, n);
                vertex(vc, p, s, a1, b0, d, ua1, vb0, n);
                vertex(vc, p, s, a1, b1, d, ua1, vb1, n);
                vertex(vc, p, s, a0, b1, d, ua0, vb1, n);
            }
        });
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, State s, float a, float b, float d, float u, float v, float n) {
        float x = s.spansX ? a : d, z = s.spansX ? d : a;
        vc.addVertex(p, x, b, z).setColor(s.colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(p, s.spansX ? 0 : n, 0, s.spansX ? n : 0);
    }
}
