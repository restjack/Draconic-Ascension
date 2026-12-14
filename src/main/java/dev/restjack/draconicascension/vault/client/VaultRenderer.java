package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.vault.VaultBlock;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * #480: the body is in the chunk mesh now ({@link VaultStaticModel}): the base always, the lid while shut and still; this
 * draws the lid only while it moves or stands open.
 * <p>
 * A placed Rift Vault (job 19, run 2b): the body, the scope gem, the three inlays (pulsing while someone else has the
 * channel open), the slow lid with the rift swirl under it, and the kit burst. See {@link VaultLook}.
 */
public class VaultRenderer implements BlockEntityRenderer<VaultTile, VaultRenderer.State> {
    public VaultRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        final VaultLook.Look look = new VaultLook.Look();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(VaultTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        VaultLook.Look l = s.look;
        var state = tile.getBlockState();
        l.facing = state.hasProperty(VaultBlock.FACING) ? state.getValue(VaultBlock.FACING) : Direction.SOUTH;
        // run 2g: a double half; vanilla's rule puts a RIGHT half's partner counter-clockwise of the facing (+x in model space)
        var type = state.hasProperty(VaultBlock.TYPE) ? state.getValue(VaultBlock.TYPE) : net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
        l.half = switch (type) {
            case SINGLE -> 0;
            case RIGHT -> 1;
            case LEFT -> 2;
        };
        l.tier = tile.tier();
        l.creative = tile.creative();
        // the clock in long first, wrapped (run 2d, audit finding 11): a float of a big game time steps in whole ticks
        long now = tile.getLevel() == null ? 0 : ScreenClock.ticks(tile.getLevel().getGameTime());
        l.time = VaultLogic.lookTime(now, partialTicks);
        l.placed = true; // #480: the base (and the shut lid) is in the chunk mesh
        l.lid = tile.rendererDrawsLid(partialTicks);
        l.open = VaultLogic.eased(tile.lidOpenness(now, partialTicks));
        l.key(tile.key());
        var player = Minecraft.getInstance().player;
        boolean me = player != null && player.containerMenu instanceof VaultMenu m && m.channelId.equals(tile.channelId());
        l.others = VaultLogic.othersViewing(tile.viewers(), me);
        l.far = cameraPosition != null
                && cameraPosition.distanceToSqr(Vec3.atCenterOf(tile.getBlockPos())) > VaultLook.DETAIL_DISTANCE * VaultLook.DETAIL_DISTANCE;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        VaultLook.draw(s.look, pose, collector, s.lightCoords, s.breakProgress);
    }

    @Override
    public AABB getRenderBoundingBox(VaultTile tile) {
        // the open lid swings up and back past the block
        return new AABB(tile.getBlockPos()).inflate(0.3, 0, 0.3).expandTowards(0, 0.5, 0);
    }
}
