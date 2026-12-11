package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.deco.DragonStatueBlock;
import dev.restjack.draconicascension.deco.DragonStatueRules;
import dev.restjack.draconicascension.deco.TrophyPedestalBlock;
import dev.restjack.draconicascension.deco.TrophyPedestalRules;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/**
 * The trophy pedestal's item: floating over the top plate, slowly turning and bobbing; still when spinning is off (#127).
 * #372: a Dragon Bust or Dragon Head sits on the top plate instead ({@link TrophyPedestalRules#seats}), facing the player
 * who put it there while still, turning without bobbing while spinning.
 * #377: while the pedestal gets a signal a seated statue's jaw opens and shuts: every other {@link DragonStatueRules#JAW_TICKS}
 * ticks it is drawn as an item with {@code open=true} (its item model picks the open block model).
 */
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
        boolean seated;
        int face;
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
        s.seated = TrophyPedestalBlock.seatsStatue(tile.item());
        s.face = tile.face();
        s.time = (tile.getLevel() == null ? 0 : ScreenClock.ticks(tile.getLevel().getGameTime()) % 24000) + partialTicks;
        s.itemLight = tile.getLevel() == null ? s.lightCoords : LevelRenderer.getLightCoords(tile.getLevel(), tile.getBlockPos().above());
        ItemStack shown = tile.item();
        if (s.seated && tile.getLevel() != null && tile.getBlockState().getOptionalValue(TrophyPedestalBlock.POWERED).orElse(false)
                && DragonStatueRules.jawOpenAt((long) s.time)) { // #377: the jaw is open now (s.time: ScreenClock ticks)
            shown = shown.copy();
            shown.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(DragonStatueBlock.OPEN, true));
        }
        items.updateForTopItem(s.item, shown, ItemDisplayContext.FIXED, tile.getLevel(), null, (int) tile.getBlockPos().asLong());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.item.isEmpty()) return;
        pose.pushPose();
        if (s.seated) { // #372: on the plate; the item's fixed view is half size, so twice the seat scale
            pose.translate(0.5F, TrophyPedestalRules.PLATE_TOP + TrophyPedestalRules.SEAT_SCALE / 2, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(s.spin ? s.time * 1.5F : TrophyPedestalRules.seatYaw(s.face)));
            float k = TrophyPedestalRules.SEAT_SCALE * 2;
            pose.scale(k, k, k);
            s.item.submit(pose, collector, s.itemLight, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
            return;
        }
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
