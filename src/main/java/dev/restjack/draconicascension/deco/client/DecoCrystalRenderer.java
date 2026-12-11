package dev.restjack.draconicascension.deco.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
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
 * #361: every Decorative Crystal's look, drawn by the real DA block's own look code ({@link DecoLooks}) in the tier
 * colour, turned onto the face it stands on and leaned. The base stays in the chunk's baked model.
 * <ul>
 *   <li>Animated ({@code motion} spin, or an old bob): the real block's motion on the client clock (offset per block),
 *       the aurora inside "Animated range" and the far look past it or with "Animated crystals" off: the real
 *       crystals' rule ({@link CrystalCache#far}). With "Batched draws" on the aurora joins the shared draw (#260).</li>
 *   <li>Still: one frozen frame ({@link DecoCrystalLook#stillTime}) in the far look: no shader, nothing moves.</li>
 * </ul>
 * Culled like the real crystals: its block grown by half a block, the default block entity range, never off screen.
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
        s.facing = state.getValue(DecoCrystalBlock.FACING);
        s.tilted = state.getValue(DecoCrystalBlock.TILTED);
        boolean animated = state.getValue(DecoCrystalBlock.MOTION).animated();
        float time, far;
        if (animated) {
            time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks + tile.phase * 1000F;
            far = CrystalCache.far(cameraPosition.distanceToSqr(tile.getBlockPos().getCenter()));
        } else {
            time = DecoCrystalLook.stillTime(tile.phase);
            far = 1F;
        }
        looks.extract(s.frame, state.getValue(DecoCrystalBlock.STYLE).ordinal(), state.getValue(DecoCrystalBlock.TIER).ordinal(), time, far,
                animated, s.lightCoords);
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
