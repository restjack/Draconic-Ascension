package dev.restjack.draconicascension.rift.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.client.RoundTables;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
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
 * Rift Crystal / Void look (#61, option B "Ring"): the crystal and its rings, and a flat portal ring floating
 * above it (vanilla End-portal starfield, a Draconium rim, a tint in the channel colour that turns faster with flow).
 * The beams (crystal to ring, ring to sky, links between crystals) are Draconic's own energy beams: {@link RiftBeamFX}.
 * Culled by its box (crystal + ring); no off-screen rendering. #480: seen to {@link RenderLod#LANDMARK_VIEW} blocks (the
 * game's default is 64). The crystal, rings, rim and tint
 * are built once per tier / colour and placed through the pose each frame (job 21 R1, {@link RiftModel#frame}). The
 * crystal keeps its tier colour; the core glow shows the state (#97, {@link StatusGlow}).
 */
public class RiftRenderer implements BlockEntityRenderer<RiftCrystalTile, RiftRenderer.State> {
    private final RiftModel model = new RiftModel(false);
    /** #261: the starfield fan's sin / cos (24 segments), built once ({@link RoundTables}) instead of every frame. */
    private static final float[] FAN = RoundTables.stepped(24);
    /** #426: the fan in fewer segments for far away ({@link RenderLod#roundSegments}, the #425 rule). */
    private static final float[] FAN_16 = RoundTables.stepped(16), FAN_12 = RoundTables.stepped(12);
    static final int FAN_SEGMENTS = 24;
    private static final org.joml.Matrix4f PORTAL = new org.joml.Matrix4f();

    public RiftRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        RiftModel.Frame parts;
        int colour, crystal, flow, tier, glow;
        boolean online, beam;
        float time;
        /** #426: the starfield fan's segments at this distance. */
        int fan = FAN_SEGMENTS;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RiftCrystalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        s.time = ScreenClock.ticks(TimeKeeper.getClientTick()) + ScreenClock.partialTick(partialTicks);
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
        var player = Minecraft.getInstance().player;
        double d = player == null ? 0 : player.distanceToSqr(pos.getCenter());
        s.crystal = RiftModel.crystalRgb(s.tier, tile.isVoid());
        s.glow = StatusGlow.argb(StatusGlow.rift(tile.online() && tile.channel() != null, tile.status()), s.crystal, s.time / 20F);
        s.fan = cameraPosition == null ? FAN_SEGMENTS : RenderLod.roundSegments(RiftModel.portalR(s.tier) * 0.9F,
                cameraPosition.distanceToSqr(pos.getX() + 0.5, pos.getY() + RiftModel.portalY(s.tier), pos.getZ() + 0.5), FAN_SEGMENTS);
        s.parts = model.frame(s.tier, s.crystal, s.colour, s.online, s.time, RiftModel.far(d), s.flow);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // the portal's starfield (vanilla End-portal type) in the tilted, turning portal plane; the model draws the rim and tint
        float pr = RiftModel.portalR(s.tier) * 0.9F;
        pose.pushPose();
        pose.mulPose(RiftModel.portalMatrix(s.tier, s.time, PORTAL)); // #262: scratch, copied into the pose here
        collector.submitCustomGeometry(pose, RenderTypes.endPortal(), (p, vc) -> {
            float[] t = fan(s.fan);
            for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
                float x0 = pr * t[o], z0 = pr * t[o + 1], x1 = pr * t[o + 2], z1 = pr * t[o + 3];
                vc.addVertex(p, 0, 0, 0);
                vc.addVertex(p, x1, 0, z1);
                vc.addVertex(p, x0, 0, z0);
                vc.addVertex(p, 0, 0, 0);
                vc.addVertex(p, 0, 0, 0);
                vc.addVertex(p, x0, 0, z0);
                vc.addVertex(p, x1, 0, z1);
                vc.addVertex(p, 0, 0, 0);
            }
        });
        pose.popPose();
        if (s.parts != null) s.parts.submit(pose, collector);
        StatusGlowRenderer.submit(pose, collector, camera, 0.5F, (float) RiftModel.centre(s.tier), 0.5F, 0.13F, 0.12F, s.glow);
    }

    /** The fan's table for {@code segments} (12, 16, else 24). */
    static float[] fan(int segments) {
        return segments == 12 ? FAN_12 : segments == 16 ? FAN_16 : FAN;
    }

    /** #480: the crystal and its floating disc are a landmark: seen twice as far as the game's default. */
    @Override
    public int getViewDistance() {
        return RenderLod.LANDMARK_VIEW;
    }

    @Override
    public AABB getRenderBoundingBox(RiftCrystalTile tile) {
        // crystal + portal ring only; the beams are DE effects (CrystalFXRenderer) with their own bounds
        return new AABB(tile.getBlockPos()).inflate(0.1).expandTowards(0, 1.0, 0);
    }
}
