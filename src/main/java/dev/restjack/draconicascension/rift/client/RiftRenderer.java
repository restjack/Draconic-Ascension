package dev.restjack.draconicascension.rift.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Rift Crystal / Gate (#61, option B "Ring"): the crystal, a floating portal ring above it (End-portal starfield tinted
 * in the channel colour while power moves), a thin beam crystal to ring and a wide sky beam out of the ring, brightness
 * following the flow (off when idle); link beams in the channel colour to same-channel members nearby. Only vanilla render
 * types (beacon beam, lines) and DE's own crystal shader, which Iris / Sodium / Embeddium already handle (rule 6).
 */
public class RiftRenderer implements BlockEntityRenderer<RiftCrystalTile, RiftRenderer.State> {
    private final RiftModel model = new RiftModel(false);

    public RiftRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        ExtractedModel geometry;
        int colour, flow, tier;
        boolean online, beam;
        float time;
        List<BlockPos> peers = List.of();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RiftCrystalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        s.time = TimeKeeper.getClientTick() + partialTicks;
        s.colour = tile.colour();
        s.online = tile.online() && tile.channel() != null;
        if (tile.isVoid()) {
            // the void always looks awake: violet when on its own, its channel colour when on one
            s.online = true;
            if (tile.channel() == null) s.colour = 0x5A2A9A;
        }
        s.flow = tile.flowLevel();
        s.tier = tile.tier();
        s.beam = tile.beam();
        s.peers = List.copyOf(tile.peers());
        var player = Minecraft.getInstance().player;
        double d = player == null ? 0 : player.distanceToSqr(pos.getCenter());
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, s.tier, s.colour, s.online, s.time, RiftModel.far(d), s.flow);
        s.geometry = capture.finish();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // the portal's starfield (vanilla End-portal type); the model draws the rim and the colour tint over it
        float py = RiftModel.portalY(s.tier), pr = RiftModel.portalR(s.tier) * 0.9F;
        collector.submitCustomGeometry(pose, RenderTypes.endPortal(), (p, vc) -> {
            int seg = 24;
            for (int i = 0; i < seg; i++) {
                double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
                float x0 = 0.5F + pr * (float) Math.cos(a0), z0 = 0.5F + pr * (float) Math.sin(a0), x1 = 0.5F + pr * (float) Math.cos(a1), z1 = 0.5F + pr * (float) Math.sin(a1);
                vc.addVertex(p, 0.5F, py, 0.5F);
                vc.addVertex(p, x1, py, z1);
                vc.addVertex(p, x0, py, z0);
                vc.addVertex(p, 0.5F, py, 0.5F);
                vc.addVertex(p, 0.5F, py, 0.5F);
                vc.addVertex(p, x0, py, z0);
                vc.addVertex(p, x1, py, z1);
                vc.addVertex(p, 0.5F, py, 0.5F);
            }
        });
        if (s.geometry != null) s.geometry.submit(pose, collector);
        if (!s.online) return;
        if (s.beam && s.flow > 0) {
            int alpha = 70 + s.flow * 23;
            int argb = Math.min(255, alpha) << 24 | (s.colour & 0xFFFFFF);
            float top = (float) RiftModel.centre(s.tier) + 0.2F;
            // thin beam: crystal up into the portal
            pose.pushPose();
            pose.translate(0, top, 0);
            pose.scale(1F, py - top, 1F);
            BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1F, s.time / 20F, 0, 1, argb, 0.02F + s.flow * 0.003F, 0.04F + s.flow * 0.004F);
            pose.popPose();
            // wider sky beam: out of the portal upwards
            pose.pushPose();
            pose.translate(0, py, 0);
            BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1F, s.time / 20F, 0, 320, argb, 0.06F + s.flow * 0.012F, 0.11F + s.flow * 0.014F);
            pose.popPose();
        }
        if (!s.peers.isEmpty()) {
            float cy = (float) RiftModel.centre(s.tier);
            int a = 90 + Math.min(8, s.flow) * 20;
            int argb = Math.min(255, a) << 24 | (s.colour & 0xFFFFFF);
            float pulse = (float) (0.5 + 0.5 * Math.sin(s.time * 0.15));
            collector.submitCustomGeometry(pose, RenderTypes.lines(), (p, vc) -> {
                for (BlockPos o : s.peers) {
                    line(vc, p, 0.5F, cy, 0.5F, o.getX() + 0.5F, o.getY() + cy, o.getZ() + 0.5F, argb, 2F + pulse);
                }
            });
        }
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb, float width) {
        float nx = x2 - x1, ny = y2 - y1, nz = z2 - z1, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5F) return;
        nx /= len;
        ny /= len;
        nz /= len;
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
        vc.addVertex(pose, x2, y2, z2).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(RiftCrystalTile tile) {
        AABB box = new AABB(tile.getBlockPos()).inflate(0.5).expandTowards(0, 1.5, 0);
        if (tile.beam() && tile.online()) box = box.expandTowards(0, 320, 0);
        for (BlockPos o : tile.peers()) box = box.minmax(new AABB(tile.getBlockPos().offset(o)));
        return box;
    }
}
