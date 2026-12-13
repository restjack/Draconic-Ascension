package dev.restjack.draconicascension.deco.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalTile;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * #361: an Animated Decorative Crystal's look, drawn by the real DA block's own look code ({@link DecoLooks}) in the tier
 * colour, turned onto the face it stands on and leaned. The base stays in the chunk's baked model.
 * <ul>
 *   <li>Inside "Animated range" ({@code motion} spin, or an old bob): the real block's motion on the client clock
 *       (offset per block) and the crystal shader, as the real crystals ({@link CrystalCache#far}). With "Batched draws" on the
 *       crystal shader joins the shared draw (#260).</li>
 *   <li>#365: past "Animated range", or with "Animated crystals" off: nothing here; the crystal is listed for
 *       {@link DecoFarDraw}, which draws the Still look's static mesh from GPU buffers, frozen. No vertex is written.</li>
 *   <li>#365: Still crystals are not drawn here at all: their look is in the chunk mesh ({@link DecoStaticModel}) and
 *       they have no block entity (one left from a #361 save is skipped, {@link #shouldRender}).</li>
 * </ul>
 * Culled like the real crystals: its block grown by half a block, never off screen. #480: an Animated crystal is listed
 * for {@link DecoFarDraw} as far as the chunks round it are drawn ({@link RenderLod#wholeBlockView}), not only within the
 * game's 64 blocks, so it never vanishes (a Still one is in the chunk mesh anyway).
 */
public class DecoCrystalRenderer implements BlockEntityRenderer<DecoCrystalTile, DecoCrystalRenderer.State> {
    private final DecoLooks looks = new DecoLooks(false);

    public DecoCrystalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        final DecoLooks.Frame frame = new DecoLooks.Frame();
        Direction facing = Direction.UP;
        boolean tilted;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DecoCrystalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        BlockState state = tile.getBlockState();
        if (!(state.getBlock() instanceof DecoCrystalBlock)) {
            s.frame.clear();
            return;
        }
        s.frame.clear();
        if (!state.getValue(DecoCrystalBlock.MOTION).animated()) return; // Still: the chunk mesh (#365)
        s.facing = state.getValue(DecoCrystalBlock.FACING);
        s.tilted = state.getValue(DecoCrystalBlock.TILTED);
        double distSq = cameraPosition.distanceToSqr(tile.getBlockPos().getCenter());
        float far = CrystalCache.far(distSq);
        if (!CrystalCache.animated(far)) { // #365: past Animated range, the static mesh from GPU buffers; nothing to write here
            DecoFarDraw.add(tile.getBlockPos(), DecoStaticModel.keyOf(state), s.lightCoords, distSq);
            return;
        }
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + ScreenClock.partialTick(partialTicks) + tile.phase * 1000F;
        looks.extract(s.frame, state.getValue(DecoCrystalBlock.STYLE).ordinal(), state.getValue(DecoCrystalBlock.TIER).ordinal(), time, far,
                true, s.lightCoords);
    }

    /** #365: only Animated crystals (a Still one's look is in the chunk mesh), within the block entity range. */
    @Override
    public boolean shouldRender(DecoCrystalTile tile, Vec3 cameraPosition) {
        BlockState state = tile.getBlockState();
        return state.getBlock() instanceof DecoCrystalBlock && state.getValue(DecoCrystalBlock.MOTION).animated()
                && BlockEntityRenderer.super.shouldRender(tile, cameraPosition);
    }

    /** #480: as far as the chunks are drawn; past "Animated range" it only lists the crystal for the far draw. */
    @Override
    public int getViewDistance() {
        return RenderLod.wholeBlockView(net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.frame.style < 0) return;
        pose.pushPose();
        DecoLooks.place(pose, s.facing, s.tilted, s.frame.style);
        looks.submit(s.frame, pose, collector);
        pose.popPose();
    }

    /** The same box as the Field and Ward Crystals: the block grown by half a block (rings reach past the block). */
    @Override
    public AABB getRenderBoundingBox(DecoCrystalTile tile) {
        return new AABB(tile.getBlockPos()).inflate(0.5);
    }
}
