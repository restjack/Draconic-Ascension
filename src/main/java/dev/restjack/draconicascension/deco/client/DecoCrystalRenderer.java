package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalTile;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * #224: a moving Decorative Crystal (slow spin or bob, opt-in). It draws the crystal's own baked model (the block's
 * still look without the base, whose parts are looked up once per state and kept), turned or lifted along the face it
 * stands on. The base stays in the chunk's baked model. Nothing is made per frame (#262): one scratch rotation, cached
 * part lists, a shared empty tint array. Past "Animated range" or with "Animated crystals" off it stands still, like
 * the other crystals' far look (#223).
 */
public class DecoCrystalRenderer implements BlockEntityRenderer<DecoCrystalTile, DecoCrystalRenderer.State> {
    /** One turn every 12 seconds; the bob goes 0.6 px up and down every 4 seconds. */
    static final float DEGREES_PER_TICK = 360F / 240F, BOB = 0.6F / 16F, BOB_TICKS = 80F;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int[] NO_TINT = new int[0];

    private final Quaternionf turn = new Quaternionf();
    private final Map<BlockState, List<BlockStateModelPart>> parts = new IdentityHashMap<>();
    private BlockStateModelSet partsFrom;
    private final RandomSource random = RandomSource.create(42L);

    public DecoCrystalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        /** The still crystal without its base, or null for none (the crystal stopped: its block entity is on its way out). */
        BlockState look;
        Direction facing = Direction.UP;
        DecoCrystal.Motion motion = DecoCrystal.Motion.STILL;
        boolean translucent;
        float time;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DecoCrystalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        BlockState state = tile.getBlockState();
        if (!(state.getBlock() instanceof DecoCrystalBlock) || state.getValue(DecoCrystalBlock.MOTION) == DecoCrystal.Motion.STILL) {
            s.look = null;
            return;
        }
        s.motion = state.getValue(DecoCrystalBlock.MOTION);
        s.facing = state.getValue(DecoCrystalBlock.FACING);
        s.look = state.setValue(DecoCrystalBlock.MOTION, DecoCrystal.Motion.STILL).setValue(DecoCrystalBlock.BASE, false); // state table lookups
        s.translucent = state.getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.CONDUCTOR;
        boolean moving = CrystalCache.animated(CrystalCache.far(cameraPosition.distanceToSqr(tile.getBlockPos().getCenter())));
        s.time = !moving || tile.getLevel() == null ? 0
                : (ScreenClock.ticks(tile.getLevel().getGameTime()) % 24000) + partialTicks + tile.phase * BOB_TICKS;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.look == null) return;
        List<BlockStateModelPart> look = parts(s.look);
        if (look.isEmpty()) return;
        var n = s.facing.getUnitVec3f();
        pose.pushPose();
        if (s.motion == DecoCrystal.Motion.SPIN) {
            pose.translate(0.5F, 0.5F, 0.5F);
            pose.mulPose(turn.rotationAxis((float) Math.toRadians((s.time * DEGREES_PER_TICK) % 360F), n.x(), n.y(), n.z()));
            pose.translate(-0.5F, -0.5F, -0.5F);
        } else {
            float lift = BOB * (float) Math.sin(s.time * (Math.PI * 2 / BOB_TICKS));
            pose.translate(n.x() * lift, n.y() * lift, n.z() * lift);
        }
        collector.submitBlockModel(pose, s.translucent ? Sheets.translucentBlockSheet() : Sheets.cutoutBlockSheet(), look, NO_TINT,
                FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The baked parts of a still look, looked up once (again after a resource reload). */
    private List<BlockStateModelPart> parts(BlockState look) {
        BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (models != partsFrom) {
            parts.clear();
            partsFrom = models;
        }
        List<BlockStateModelPart> out = parts.get(look);
        if (out == null) {
            List<BlockStateModelPart> list = new ArrayList<>();
            random.setSeed(42L);
            models.get(look).collectParts(random, list);
            out = List.copyOf(list);
            parts.put(look, out);
        }
        return out;
    }
}
