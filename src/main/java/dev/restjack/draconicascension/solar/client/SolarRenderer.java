package dev.restjack.draconicascension.solar.client;

import codechicken.lib.math.MathHelper;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarLogic;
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

/**
 * Gimbal, cored crystal, corner gems (model) and the light beams from the crystal into the cells (lines), plus the core
 * glow that shows the state (#97, {@link StatusGlow}).
 */
public class SolarRenderer implements BlockEntityRenderer<SolarCrystalTile, SolarRenderer.State> {
    /** Most tilt toward the sun at dawn and dusk, degrees. */
    static final float MAX_AIM = 70F;
    /** Gimbal speed at full output, radians per tick. */
    static final float RING_SPEED = 0.05F;

    private final SolarModel model = new SolarModel(false);

    public SolarRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        ExtractedModel geometry;
        float beamAlpha;
        int beamRgb, glow;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Tilt for this world time: toward the sun by day while it makes power from it, upright otherwise. */
    static float targetAim(long clock, int status) {
        if (status != SolarLogic.RUN || !SolarLogic.isDay(clock)) return 0;
        return (float) ((0.5 - SolarLogic.phase(clock)) * 2 * MAX_AIM);
    }

    @Override
    public void extractRenderState(SolarCrystalTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        float time = TimeKeeper.getClientTick() + partialTicks;
        float dt = tile.renderTime < 0 ? 0 : Math.max(0, Math.min(20, time - tile.renderTime));
        tile.renderTime = time;
        float frac = tile.frac();
        long clock = tile.getLevel() == null ? 6000 : tile.getLevel().getOverworldClockTime();
        float target = targetAim(clock, tile.status.get());
        tile.renderAim += (target - tile.renderAim) * Math.min(1, dt * 0.05F);
        tile.renderRing += dt * RING_SPEED * frac; // no sun, no spin

        var player = Minecraft.getInstance().player;
        double dx = player == null ? 0 : player.getX() - (pos.getX() + 0.5), dy = player == null ? 0 : player.getY() - (pos.getY() + 0.5),
                dz = player == null ? 0 : player.getZ() - (pos.getZ() + 0.5);
        float far = (float) MathHelper.clip(((dx * dx + dy * dy + dz * dz) - 5) / 4096, 0, 1);
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, tile.getTier(), tile.renderAim, tile.renderRing, tile.maxLinks(), tile.getLinks().size(), time, far);
        state.geometry = capture.finish();
        float[] c = SolarModel.TIER[Math.max(0, Math.min(3, tile.getTier()))];
        state.beamRgb = (Math.round(255 * Math.min(1, c[0] * 0.5F + 0.5F)) << 16) | (Math.round(255 * Math.min(1, c[1] * 0.5F + 0.5F)) << 8)
                | Math.round(255 * Math.min(1, c[2] * 0.5F + 0.5F));
        state.glow = StatusGlow.argb(StatusGlow.solar(tile.status.get()), StatusGlow.pack(c[0], c[1], c[2]), time / 20F);
        state.beamAlpha = tile.beams.get() ? frac * (0.55F + 0.25F * (float) Math.sin(time * 0.15)) : 0;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.geometry != null) state.geometry.submit(poseStack, collector);
        StatusGlowRenderer.submit(poseStack, collector, camera, 0.5F, SolarModel.CY, 0.5F, 0.13F, 0.11F, state.glow);
        if (state.beamAlpha <= 0.02F) return;
        int argb = Math.round(255 * Math.min(1, state.beamAlpha)) << 24 | state.beamRgb;
        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
            for (float[] to : SolarModel.BEAM_TO)
                line(vc, pose, 0.5F, SolarModel.CY - 0.12F, 0.5F, to[0], SolarModel.SLAB_TOP + 0.005F, to[1], argb);
        });
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        float nx = x2 - x1, ny = y2 - y1, nz = z2 - z1, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5F) return;
        nx /= len;
        ny /= len;
        nz /= len;
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(2F);
        vc.addVertex(pose, x2, y2, z2).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(2F);
    }

    @Override
    public AABB getRenderBoundingBox(SolarCrystalTile tile) {
        return new AABB(tile.getBlockPos()).inflate(0.25);
    }
}
