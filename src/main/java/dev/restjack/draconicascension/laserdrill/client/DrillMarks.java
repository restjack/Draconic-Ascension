package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.data.AOEData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;

/**
 * The Crystal Laser Drill's marks in the world (#375 part 5), drawn after the particles:
 * <ul>
 *   <li><b>Outline:</b> while the local player holds a drill and aims at a block within range, the blocks the beam would
 *   work are outlined in the tier colour, soft while only held, bright while drilling: the Area or Ore only square and
 *   its depth as one box, the Tunnel's whole length as one box from the hit face, and in Vein mode each block of the
 *   ore vein under the cross-hair (up to the tier's limit, worked out again only when the aim moves to another block).
 *   The client works it out from the same maths as the server ({@link LaserDrillMath}), so no packet. Nothing is drawn
 *   on a chest or machine the beam would wait on, or on air and fluids. #406: while the dig is locked (sneak while
 *   firing) the box is the server's locked one ({@link DrillBeams}), brighter and paler ({@link LaserDrillLook#lockedOutline}).</li>
 *   <li><b>Chaotic arcs:</b> while a Chaotic drill fires (anyone's), a few small red arcs jump out of the hit face, a new
 *   shape every {@link LaserDrillLook#ARC_TICKS} ticks ({@link LaserDrillLook#arcs}).</li>
 * </ul>
 * Cost: at most one box (12 lines) a frame, or 12 lines per vein block, plus the arcs; the vein search runs only when the
 * aimed block changes.
 */
public final class DrillMarks {
    private DrillMarks() {}

    /** Outline boxes {min x, y, z, max x, y, z} for this frame, the colour, and whether it is drilling. */
    private static final List<int[]> BOXES = new ArrayList<>();
    private static int argb;
    /** The DE host's AOE size, read again every {@link #HOST_GAP} ticks (opening the host reads its data). */
    private static int aoe, setting = -1, hostAge = Integer.MAX_VALUE;
    private static ItemStack hostStack = ItemStack.EMPTY;
    private static final int HOST_GAP = 10;
    /** Vein cache: the block it started at and its blocks. */
    private static BlockPos veinAt;
    private static Block veinBlock;
    private static final List<int[]> VEIN = new ArrayList<>();

    static void tick(ClientLevel level) {
        BOXES.clear();
        Minecraft mc = Minecraft.getInstance();
        DrillBeams.Held me = null;
        for (DrillBeams.Held h : DrillBeams.held()) if (h.player == mc.player) me = h;
        if (me == null || me.hit == null || me.hit.getType() != HitResult.Type.BLOCK) {
            veinAt = null;
            return;
        }
        if (me.lock != null) {
            // #406: locked: the box the server holds, brighter, whatever the cross-hair is on
            BOXES.add(me.lock.box().clone());
            argb = LaserDrillLook.lockedOutline(me.rgb);
            veinAt = null;
            return;
        }
        BlockHitResult hit = me.hit;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof LiquidBlock || (!me.player.isShiftKeyDown() && LaserDrillItem.usable(level, pos))) return;
        ItemStack stack = me.stack;
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        readHost(stack);
        int radius = LaserDrillMath.radius(u, me.tier, LaserDrillBuiltIn.is(stack), aoe, setting);
        argb = LaserDrillLook.outlineAlpha(me.firing) << 24 | me.rgb & 0xFFFFFF;
        Direction face = hit.getDirection();
        int axis = face.getAxis().ordinal();
        boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        LaserDrillMath.P at = new LaserDrillMath.P(pos.getX(), pos.getY(), pos.getZ());
        switch (set.mode()) {
            case LaserDrillMath.VEIN -> {
                if (!state.is(Tags.Blocks.ORES)) {
                    veinAt = null;
                    return;
                }
                if (!pos.equals(veinAt) || !state.is(veinBlock)) vein(level, me, pos, state, at, u);
                BOXES.addAll(VEIN);
            }
            case LaserDrillMath.TUNNEL -> {
                List<LaserDrillMath.P> ends = new ArrayList<>(LaserDrillMath.tunnelLayer(at, axis, positive, radius, 0));
                ends.addAll(LaserDrillMath.tunnelLayer(at, axis, positive, radius, set.length() - 1));
                add(LaserDrillLook.bounds(ends));
            }
            default -> add(LaserDrillLook.bounds(LaserDrillMath.area(at, axis, positive, radius, set.depth())));
        }
    }

    private static void add(int[] box) {
        if (box != null) BOXES.add(box);
    }

    /** Reads the drill's AOE module and the grid's size setting (on a new stack at once, else every few ticks). */
    private static void readHost(ItemStack stack) {
        if (stack == hostStack && ++hostAge < HOST_GAP) return;
        hostStack = stack;
        hostAge = 0;
        aoe = 0;
        setting = -1;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return;
            // #400: an AOE module switched off on the wheel mines 1x1
            if (dev.restjack.draconicascension.laserdrill.LaserModules.deOn(stack, host, ModuleTypes.AOE)) aoe = host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe();
            if (host.hasInt(LaserDrillItem.SIZE_PROP)) setting = host.getInt(LaserDrillItem.SIZE_PROP).getValue();
        } catch (Exception e) {
            aoe = 0;
        }
    }

    /** The vein under the cross-hair: the same search and limit as the server, within range. */
    private static void vein(ClientLevel level, DrillBeams.Held me, BlockPos pos, BlockState state, LaserDrillMath.P at, LaserDrillMath.Tuning u) {
        veinAt = pos;
        veinBlock = state.getBlock();
        VEIN.clear();
        Vec3 eye = me.player.getEyePosition();
        double reach = (me.range + 1.0) * (me.range + 1.0);
        Block block = veinBlock;
        for (LaserDrillMath.P q : LaserDrillMath.vein(at, q -> {
            BlockPos bp = new BlockPos(q.x(), q.y(), q.z());
            return level.getBlockState(bp).is(block) && bp.getCenter().distanceToSqr(eye) <= reach;
        }, LaserDrillMath.veinLimit(u, me.tier)))
            VEIN.add(new int[]{q.x(), q.y(), q.z(), q.x() + 1, q.y() + 1, q.z() + 1});
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        boolean arcs = false;
        for (DrillBeams.Held h : DrillBeams.held()) arcs |= h.firing && h.tier >= LaserDrillMath.CHAOTIC && h.hit != null && h.hit.getType() == HitResult.Type.BLOCK;
        if (BOXES.isEmpty() && !arcs) return;
        PoseStack pose = event.getPoseStack();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(RenderTypes.lines());
        PoseStack.Pose p = pose.last();
        float e = 0.004F; // camera-relative from here on, so far from the world's centre the lines stay sharp
        for (int[] b : BOXES)
            box(vc, p, (float) (b[0] - cam.x) - e, (float) (b[1] - cam.y) - e, (float) (b[2] - cam.z) - e,
                    (float) (b[3] - cam.x) + e, (float) (b[4] - cam.y) + e, (float) (b[5] - cam.z) + e, argb);
        if (arcs) {
            long tick = ScreenClock.ticks(mc.level.getGameTime()) / LaserDrillLook.ARC_TICKS;
            for (DrillBeams.Held h : DrillBeams.held()) {
                if (!h.firing || h.tier < LaserDrillMath.CHAOTIC || h.hit == null || h.hit.getType() != HitResult.Type.BLOCK) continue;
                Vec3 at = h.hit.getLocation().subtract(cam);
                Direction f = h.hit.getDirection();
                float[][] lines = LaserDrillLook.arcs(tick * 31 + h.player.getId(), f.getStepX(), f.getStepY(), f.getStepZ());
                for (int a = 0; a < lines.length; a++) {
                    int c = a == 0 ? 0xFFFFB0B0 : 0xFFFF2A2A; // one white-hot, the rest red
                    float[] l = lines[a];
                    for (int k = 0; k + 5 < l.length; k += 3)
                        LineGeo.line(vc, p, (float) (at.x + l[k]), (float) (at.y + l[k + 1]), (float) (at.z + l[k + 2]),
                                (float) (at.x + l[k + 3]), (float) (at.y + l[k + 4]), (float) (at.z + l[k + 5]), c, 2.5F);
                }
            }
        }
        source.endBatch(RenderTypes.lines());
    }

    private static void box(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        float w = 2.5F;
        for (float y : new float[]{y0, y1})
            for (float z : new float[]{z0, z1}) LineGeo.line(vc, p, x0, y, z, x1, y, z, c, w);
        for (float x : new float[]{x0, x1})
            for (float z : new float[]{z0, z1}) LineGeo.line(vc, p, x, y0, z, x, y1, z, c, w);
        for (float x : new float[]{x0, x1})
            for (float y : new float[]{y0, y1}) LineGeo.line(vc, p, x, y, z0, x, y, z1, c, w);
    }

    static void clear() {
        BOXES.clear();
        VEIN.clear();
        veinAt = null;
        hostStack = ItemStack.EMPTY;
    }
}
