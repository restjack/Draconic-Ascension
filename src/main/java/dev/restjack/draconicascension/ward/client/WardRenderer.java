package dev.restjack.draconicascension.ward.client;

import codechicken.lib.math.MathHelper;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Rose crystal + gyroscope rings (shared model) and the lattice dome. */
public class WardRenderer implements BlockEntityRenderer<WardCrystalTile, WardRenderer.State> {
    private final WardModel model = new WardModel(false);

    public WardRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        ExtractedModel geometry;
        float[] dome;
        int domeColour;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WardCrystalTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        float time = TimeKeeper.getClientTick() + partialTicks;
        var player = Minecraft.getInstance().player;
        double dx = player == null ? 0 : player.getX() - (pos.getX() + 0.5), dy = player == null ? 0 : player.getY() - (pos.getY() + 0.5),
                dz = player == null ? 0 : player.getZ() - (pos.getZ() + 0.5);
        float far = (float) MathHelper.clip(((dx * dx + dy * dy + dz * dz) - 5) / 4096, 0, 1);
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, tile.state(), time, far);
        state.geometry = capture.finish();
        state.domeColour = WardModel.domeColour(tile.state(), time / 20F);
        state.dome = state.domeColour == 0 ? null : WardModel.dome(time);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.geometry != null) state.geometry.submit(poseStack, collector);
        float[] d = state.dome;
        if (d == null) return;
        int colour = state.domeColour;
        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
            for (int o = 0; o < d.length; o += 6) line(vc, pose, d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4], d[o + 5], colour);
        });
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        float nx = x2 - x1, ny = y2 - y1, nz = z2 - z1, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5F) return;
        nx /= len;
        ny /= len;
        nz /= len;
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
        vc.addVertex(pose, x2, y2, z2).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
    }

    @Override
    public AABB getRenderBoundingBox(WardCrystalTile tile) {
        return new AABB(tile.getBlockPos()).inflate(0.5);
    }
}
