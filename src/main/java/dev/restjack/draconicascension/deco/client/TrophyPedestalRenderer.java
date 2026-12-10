package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.deco.TrophyPedestalTile;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** The trophy pedestal's item: floating over the top plate, slowly turning and bobbing; still when spinning is off (#127). */
public class TrophyPedestalRenderer implements BlockEntityRenderer<TrophyPedestalTile, TrophyPedestalRenderer.State> {
    /** Item centre height above the block's base, in blocks (the top plate ends at 15 px). */
    static final float ITEM_Y = 1.3F;

    private final ItemModelResolver items;

    public TrophyPedestalRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        float time;
        boolean spin;
        int itemLight;
        final ItemStackRenderState item = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TrophyPedestalTile tile, State s, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.spin = tile.spins();
        s.time = (tile.getLevel() == null ? 0 : ScreenClock.ticks(tile.getLevel().getGameTime()) % 24000) + partialTicks;
        s.itemLight = tile.getLevel() == null ? s.lightCoords : LevelRenderer.getLightCoords(tile.getLevel(), tile.getBlockPos().above());
        items.updateForTopItem(s.item, tile.item(), ItemDisplayContext.FIXED, tile.getLevel(), null, (int) tile.getBlockPos().asLong());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.item.isEmpty()) return;
        pose.pushPose();
        if (s.spin) {
            pose.translate(0.5F, ITEM_Y + (float) Math.sin(s.time * 0.06) * 0.03F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(s.time * 1.5F));
        } else {
            pose.translate(0.5F, ITEM_Y, 0.5F); // still: no turn, no bob
        }
        pose.scale(0.6F, 0.6F, 0.6F);
        s.item.submit(pose, collector, s.itemLight, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
