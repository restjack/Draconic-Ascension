package dev.restjack.draconicascension.gadget.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The magnet's "show area" box (its actual pull box, radius + offset per axis): plain lines through the vanilla line render type (the Field Crystal's area box, which
 * works with Sodium, Embeddium and Iris). Purple for the magnet. The block itself is a normal baked model.
 */
public class MagnetRenderer implements BlockEntityRenderer<MagnetTile, MagnetRenderer.State> {
    public MagnetRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        AABB box;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MagnetTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        int[] b = tile.box();
        state.box = tile.showArea() ? new AABB(b[0], b[1], b[2], b[3] + 1, b[4] + 1, b[5] + 1).deflate(0.01) : null;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        AABB box = state.box;
        if (box == null) return;
        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) ->
                net.minecraft.world.phys.shapes.Shapes.create(box).forAllEdges((x1, y1, z1, x2, y2, z2) ->
                        line(vc, pose, (float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2)));
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2) {
        float nx = x2 - x1, ny = y2 - y1, nz = z2 - z1, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4F) return;
        nx /= len; ny /= len; nz /= len;
        vc.addVertex(pose, x1, y1, z1).setColor(0xFFB060FF).setNormal(pose, nx, ny, nz).setLineWidth(2.5F);
        vc.addVertex(pose, x2, y2, z2).setColor(0xFFB060FF).setNormal(pose, nx, ny, nz).setLineWidth(2.5F);
    }

    @Override
    public AABB getRenderBoundingBox(MagnetTile tile) {
        int r = tile.showArea() ? MagnetTile.maxRange(tile.tier()) + 1 : 1;
        return new AABB(tile.getBlockPos()).inflate(r);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
