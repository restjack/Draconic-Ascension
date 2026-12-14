package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.celestial.CelestialBlock;
import dev.restjack.draconicascension.celestial.CelestialLogic;
import dev.restjack.draconicascension.celestial.CelestialLook;
import dev.restjack.draconicascension.celestial.CelestialTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Celestial Manipulator top (#72). The block model is only the tier slab; this draws the rest in the look the client
 * config picks: the spinning pendant ({@link PendantModel}, default) or the older ring-and-orb model (its frame and orb
 * as standalone block models, the orb at full light as before). The pendant's spin follows the block's state
 * ({@link CelestialLook#degreesPerTick}), eased so it speeds up and slows down smoothly.
 */
public class CelestialRenderer implements BlockEntityRenderer<CelestialTile, CelestialRenderer.State> {
    /** Classic look parts per tier index (0 unused): the posts, ring and stem, and the orb. */
    @SuppressWarnings("unchecked")
    static final StandaloneModelKey<BlockStateModelPart>[] FRAME = new StandaloneModelKey[4], ORB = new StandaloneModelKey[4];

    static {
        for (int t = CelestialLogic.WYVERN; t <= CelestialLogic.CHAOTIC; t++) {
            String name = CelestialLogic.TIER_NAMES[t];
            FRAME[t] = new StandaloneModelKey<>(debug(name + "_frame"));
            ORB[t] = new StandaloneModelKey<>(debug(name + "_orb"));
        }
    }

    private static ModelDebugName debug(String name) {
        return () -> MODID + ":celestial/" + name;
    }

    static Identifier model(String name) {
        return Identifier.fromNamespaceAndPath(MODID, "block/celestial/" + name);
    }

    /** Loads the classic look's frame and orb models with the others. */
    static void registerModels(ModelEvent.RegisterStandalone e) {
        for (int t = CelestialLogic.WYVERN; t <= CelestialLogic.CHAOTIC; t++) {
            String name = CelestialLogic.TIER_NAMES[t];
            e.register(FRAME[t], SimpleUnbakedStandaloneModel.simpleModelWrapper(model(name + "_frame")));
            e.register(ORB[t], SimpleUnbakedStandaloneModel.simpleModelWrapper(model(name + "_orb")));
        }
    }

    public CelestialRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        int tier;
        /** #503: the pendant's colour look: the tier, or {@link CreativeLook#LOOK} on the Creative one (Chaotic numbers). */
        int colours;
        CelestialLook.Look look = CelestialLook.DEFAULT;
        float angle;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CelestialTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        CelestialBlock block = tile.getBlockState().getBlock() instanceof CelestialBlock b ? b : null;
        s.tier = block != null ? block.tier : CelestialLogic.WYVERN;
        s.colours = block != null ? CreativeLook.look(block.creative, block.tier) : s.tier;
        s.look = LookConfig.celestial();
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks;
        float dt = tile.renderTime < 0 ? 0 : Math.max(0, Math.min(20, time - tile.renderTime));
        tile.renderTime = time;
        float target = CelestialLook.degreesPerTick(tile.active.get(), tile.lockState.get() == CelestialTile.ST_ON,
                tile.speedState.get() == CelestialTile.ST_ON, tile.speed.get());
        tile.renderSpeed = CelestialLook.ease(tile.renderSpeed, target, dt);
        tile.renderAngle = (tile.renderAngle + tile.renderSpeed * dt) % 360F;
        s.angle = tile.renderAngle;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.look == CelestialLook.Look.CLASSIC) submitClassic(pose, collector, s.tier, s.lightCoords);
        else PendantModel.submit(pose, collector, s.colours, s.angle, s.lightCoords);
    }

    /** The older look: frame lit by the world, orb at full light (its block model had light_emission 15). */
    static void submitClassic(PoseStack pose, SubmitNodeCollector collector, int tier, int light) {
        int t = Math.max(CelestialLogic.WYVERN, Math.min(CelestialLogic.CHAOTIC, tier));
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart frame = models.getStandaloneModel(FRAME[t]), orb = models.getStandaloneModel(ORB[t]);
        if (frame != null)
            collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), List.of(frame), new int[0], light, OverlayTexture.NO_OVERLAY, 0);
        if (orb != null)
            collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), List.of(orb), new int[0], PendantModel.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
