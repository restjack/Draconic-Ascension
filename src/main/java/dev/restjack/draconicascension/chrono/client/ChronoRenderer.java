package dev.restjack.draconicascension.chrono.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.chrono.ChronoLogic;
import dev.restjack.draconicascension.chrono.ChronoTile;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.CrystalLook;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Chrono Crystal renderer (#512): the tier-coloured socket crystal (Creative pink, #503), the steel dial and its hand,
 * the cube's outline while Show range is on (#559), and the core glow for the state (#97): steady while it speeds something up, amber while short of power, none
 * otherwise. The hand turns once in {@value #TURN_TICKS} ticks times the multiplier while running, slowly when idle.
 */
public class ChronoRenderer implements BlockEntityRenderer<ChronoTile, ChronoRenderer.State> {
    /** Ticks for one turn of the hand at 1x. */
    static final float TURN_TICKS = 160F;
    private final ChronoModel model = new ChronoModel(false);

    public ChronoRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        CrystalLook crystal;
        ExtractedModel dial, hand;
        Matrix4f crystalMat, dialMat, handMat;
        int glow, look;
        /** #559: the cube's outline while Show range is on, or null. */
        AABB box;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** The glow for a state: steady while running, amber while short of power, none otherwise. */
    static StatusGlow.Glow glow(int state) {
        return switch (state) {
            case ChronoLogic.RUNNING -> StatusGlow.Glow.STEADY;
            case ChronoLogic.NO_POWER -> StatusGlow.Glow.LOW;
            default -> StatusGlow.Glow.NONE;
        };
    }

    @Override
    public void extractRenderState(ChronoTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + ScreenClock.partialTick(partialTicks);
        float far = CrystalCache.far(cameraPosition.distanceToSqr(tile.getBlockPos().getCenter()));
        int look = CreativeLook.look(tile.creative(), tile.tier()); // #503: the Creative pink
        s.crystal = model.crystal(look, far);
        s.crystalMat = ChronoModel.crystalPose(time);
        s.dial = model.dial(look);
        s.dialMat = ChronoModel.dialPose(time);
        float speed = tile.state() == ChronoLogic.RUNNING ? Math.max(1, tile.multiplierNow.get()) : 0.25F;
        float dt = tile.clientHandTime < 0 ? 0 : Math.max(0, Math.min(20, time - tile.clientHandTime));
        tile.clientHandTime = time;
        tile.clientHandTurns = (tile.clientHandTurns + dt * speed / TURN_TICKS) % 1F;
        s.hand = model.hand();
        s.handMat = ChronoModel.handPose(tile.clientHandTurns);
        s.glow = StatusGlow.argb(glow(tile.state()), ChronoModel.glowRgb(look), time / 20F);
        s.look = look;
        s.box = dev.restjack.draconicascension.ui.BoxOutline.shown(tile.showRange.get()) ? dev.restjack.draconicascension.ui.BoxOutline.local(tile.box()) : null;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        CachedGeo.submit(pose, collector, s.crystal, s.crystalMat);
        CachedGeo.submit(pose, collector, s.dial, s.dialMat);
        CachedGeo.submit(pose, collector, s.hand, s.handMat);
        StatusGlowRenderer.submit(pose, collector, camera, 0.5F, (float) ChronoModel.CRYSTAL_Y, 0.5F, 0.14F, 0.1F, s.glow);
        if (s.box != null) dev.restjack.draconicascension.ui.BoxOutline.submit(pose, collector, s.box, s.look);
    }

    @Override
    public AABB getRenderBoundingBox(ChronoTile tile) {
        AABB own = new AABB(tile.getBlockPos()).inflate(0.5);
        return tile.showRange.get() ? own.minmax(dev.restjack.draconicascension.ui.BoxOutline.world(tile.getBlockPos(), tile.box())) : own;
    }
}
