package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The Laser Drill's world modules (#375 part 3b), run after each tick's breaks:
 * <ul>
 *   <li><b>Tank Link</b> (Tank tile on, a Rift Tank channel linked): lava and water sources in the area, or right next
 *       to a block that just broke, are pulled into the channel ({@link LaserDrillTank}).</li>
 *   <li><b>Freeze</b>: what the tank didn't take turns solid: lava to stone, water to packed ice (plain ice would melt
 *       by the Light Placer's torches). Frozen blocks in the area are mined like any other; the ones beside it seal the
 *       walls. #681: only source blocks freeze; flowing water and lava are cleared without leaving a block.</li>
 *   <li><b>Liquid Void</b> (#417): what the tank and Freeze left of the lava and water inside the dig area is cleared to
 *       air ({@link #voidLiquid}); fluid beside the area is left alone. The order is {@link LaserDrillMath#liquidSteps}.</li>
 *   <li><b>Fill Holes</b> (Tunnel mode): air and fluid in the ring of blocks around the layer being dug (walls, roof,
 *       floor) is filled with the Fill tile's block, taken from the inventory.</li>
 *   <li><b>Light Placer</b> (Light tile on): a torch from the inventory on a just-dug spot where it is dark (light below
 *       {@link LaserDrillMath#LIGHT_BELOW}), at least {@link LaserDrillMath#LIGHT_SPACING} blocks from the last ones, so
 *       about one every 7 blocks along a tunnel. The beam leaves torches alone while the module is in.</li>
 * </ul>
 * Each block put down goes through the place event (claims and other mods can cancel it) and spawn protection. Creative
 * players need no items. #400: each thing done costs a share of the drill's base energy a block ({@code [laserDrill.moduleCost]}),
 * paid in {@link LaserDrillItem#drillTick}.
 */
public final class LaserDrillWorld {
    private LaserDrillWorld() {}

    /** What one tick's world work did, for tests and the notes. */
    public record Done(int pulled, int frozen, int filled, @Nullable BlockPos torch, int voided) {
        public static final Done NONE = new Done(0, 0, 0, null, 0);
    }

    /**
     * After the breaks of one tick: {@code targets} the blocks the mode aims at, {@code broken} the ones that broke,
     * {@code ring} the Fill Holes ring (empty outside Tunnel mode).
     */
    static Done afterTick(ServerLevel level, ServerPlayer p, ItemStack drill, int tier, LaserModules.Fitted f, LaserDrillMath.Settings set,
                          LaserDrills.State s, Collection<BlockPos> targets, List<BlockPos> broken, List<BlockPos> ring, boolean creative) {
        int pulled = 0, frozen = 0, filled = 0, voided = 0;
        LaserDrillTank.TankLink link = LaserDrillTank.link(drill);
        boolean tank = f.tankLink() && set.tank() != LaserDrillMath.TANK_OFF && link != null;
        if (f.freeze() || tank || f.liquidVoid()) {
            Set<BlockPos> fluids = new LinkedHashSet<>(), area = new HashSet<>();
            for (BlockPos q : targets) if (isFluid(level.getBlockState(q))) fluids.add(q.immutable());
            area.addAll(fluids);
            if (f.freeze() || tank) // #417: Liquid Void alone clears only the area, so it never looks beside it
                for (BlockPos b : broken)
                    for (Direction d : Direction.values()) {
                        BlockPos q = b.relative(d);
                        if (isFluid(level.getBlockState(q))) fluids.add(q);
                    }
            LaserDrillTank.Access access = null;
            boolean full = false;
            for (BlockPos q : fluids) {
                BlockState state = level.getBlockState(q);
                // #417: the linked tank first, then Freeze, then Liquid Void (inside the area only); the first that takes it wins
                steps:
                for (LaserDrillMath.LiquidStep step : LaserDrillMath.liquidSteps(tank, f.freeze(), f.liquidVoid(), area.contains(q))) {
                    switch (step) {
                        case TANK -> {
                            if (!LaserDrillTank.pullable(state)) continue;
                            if (access == null) access = LaserDrillTank.access(p, tier, link);
                            if (!access.ok()) continue;
                            LaserDrillTank.Pull got = LaserDrillTank.pull(level, p, access, q, state);
                            if (got == LaserDrillTank.Pull.PULLED) {
                                pulled++;
                                break steps;
                            }
                            if (got == LaserDrillTank.Pull.FULL) full = true;
                        }
                        case FREEZE -> {
                            if (freeze(level, p, q, state)) {
                                frozen++;
                                break steps;
                            }
                        }
                        case VOID -> {
                            if (voidLiquid(level, p, q, state)) {
                                voided++;
                                break steps;
                            }
                        }
                    }
                }
            }
            if (access != null && !access.ok())
                LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, tankNote(access.status()));
            else if (full) LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, tankNote(LaserDrillTank.Status.FULL));
        }
        if (f.fill() && !broken.isEmpty() && !ring.isEmpty()) filled = fill(level, p, s, set.fill(), ring, creative);
        BlockPos torch = null;
        if (f.light() && set.light() && !broken.isEmpty()) torch = placeLight(level, p, s, broken, q -> lightOf(level, q), creative);
        return pulled + frozen + filled + voided == 0 && torch == null ? Done.NONE : new Done(pulled, frozen, filled, torch, voided);
    }

    /** A note key per tank status (each written out, so the lang checks see it). */
    static String tankNote(LaserDrillTank.Status st) {
        return switch (st) {
            case TOO_FAR -> "msg.draconicascension.laser_drill.tank.too_far";
            case OTHER_DIMENSION -> "msg.draconicascension.laser_drill.tank.other_dimension";
            case NOT_ALLOWED -> "msg.draconicascension.laser_drill.tank.not_allowed";
            case GONE -> "msg.draconicascension.laser_drill.tank.gone";
            default -> "msg.draconicascension.laser_drill.tank.full";
        };
    }

    /** A plain fluid block (source or flowing water, lava or a modded fluid). Waterlogged blocks are left alone. */
    static boolean isFluid(BlockState state) {
        return state.getBlock() instanceof LiquidBlock;
    }

    /**
     * Freeze: a lava source to stone, a water source to packed ice; #681: flowing water or lava is cleared to air, as
     * Liquid Void clears it ({@link #voidLiquid}), and leaves no block. Other fluids are left alone.
     */
    static boolean freeze(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        boolean lava = state.getFluidState().is(FluidTags.LAVA);
        switch (LaserDrillMath.freezeAction(isFluid(state), state.getFluidState().isSource(), state.getFluidState().is(FluidTags.WATER), lava)) {
            case NONE -> {
                return false;
            }
            case CLEAR -> {
                return voidLiquid(level, p, pos, state);
            }
            default -> {}
        }
        BlockState to = (lava ? Blocks.STONE : Blocks.PACKED_ICE).defaultBlockState();
        if (!clear(level, pos, to)) return false; // never around a player or mob in the fluid
        return place(level, p, pos, to);
    }

    /** #417: would Liquid Void clear this block: a plain water or lava block, source or flowing ({@link LaserDrillMath#voidable}). */
    static boolean voidable(BlockState state) {
        return LaserDrillMath.voidable(isFluid(state), state.getFluidState().is(FluidTags.WATER), state.getFluidState().is(FluidTags.LAVA));
    }

    /**
     * #417: Liquid Void: clears a water or lava block to air, as the player breaking it would: not in spawn protection, and
     * the block-break event (claims and other mods) may cancel it, as for every block the beam breaks. Nothing drops and
     * nothing is kept. Returns false when it isn't such a block or it may not go.
     */
    static boolean voidLiquid(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        if (!voidable(state) || !level.mayInteract(p, pos)) return false;
        if (CommonHooks.fireBlockBreak(level, p.gameMode.getGameModeForPlayer(), p, pos, state).isCanceled()) return false;
        return level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    /**
     * Fill Holes: puts the Fill tile's block ({@code fill}, 0 off) into every air or fluid block of {@code ring}, one
     * item each from the inventory. Never where the player or anyone else stands ({@link #clear}). Returns the blocks placed.
     */
    static int fill(ServerLevel level, ServerPlayer p, LaserDrills.State s, int fill, List<BlockPos> ring, boolean creative) {
        String id = LaserDrillMath.fillBlock(fill);
        if (id == null) return 0;
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
        if (!(item instanceof BlockItem bi)) return 0;
        BlockState block = bi.getBlock().defaultBlockState();
        AABB body = p.getBoundingBox();
        int n = 0;
        for (BlockPos q : ring) {
            BlockState at = level.getBlockState(q);
            if (!at.isAir() && !isFluid(at)) continue;
            if (body.intersects(new AABB(q)) || !clear(level, q, block)) continue; // never into a player, mob or armor stand
            if (!creative && !has(p, item)) {
                LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, "msg.draconicascension.laser_drill.no_fill", new ItemStack(item).getHoverName());
                break;
            }
            if (!place(level, p, q, block)) continue;
            if (!creative) take(p, item);
            n++;
        }
        return n;
    }

    /** The light at a just-broken block, read from it and its neighbours ({@link LaserDrillMath#lightAt}). */
    static int lightOf(ServerLevel level, BlockPos pos) {
        int[] n = new int[6];
        int i = 0;
        for (Direction d : Direction.values()) n[i++] = level.getRawBrightness(pos.relative(d), 0);
        return LaserDrillMath.lightAt(level.getRawBrightness(pos, 0), n);
    }

    /**
     * Light Placer: one torch on one of {@code spots} (just dug, lowest first, so it lands on the floor) where it is
     * dark by {@code light} and spaced from the last torches. A standing torch on a block below, else one on a wall.
     * Returns where it went, or null.
     */
    static @Nullable BlockPos placeLight(ServerLevel level, ServerPlayer p, LaserDrills.State s, Collection<BlockPos> spots,
                                         ToIntFunction<BlockPos> light, boolean creative) {
        List<BlockPos> order = new ArrayList<>(spots);
        order.sort(Comparator.comparingInt(BlockPos::getY));
        List<LaserDrillMath.P> recent = new ArrayList<>();
        for (BlockPos t : s.torches) recent.add(new LaserDrillMath.P(t.getX(), t.getY(), t.getZ()));
        for (BlockPos q : order) {
            if (!level.getBlockState(q).isAir()) continue;
            if (!LaserDrillMath.spaced(recent, new LaserDrillMath.P(q.getX(), q.getY(), q.getZ()))) continue;
            if (!LaserDrillMath.dark(light.applyAsInt(q))) continue;
            BlockState torch = torchFor(level, q);
            if (torch == null) continue;
            if (!creative && !has(p, Items.TORCH)) {
                LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, "msg.draconicascension.laser_drill.no_torches");
                return null;
            }
            if (!place(level, p, q, torch)) continue;
            if (!creative) take(p, Items.TORCH);
            s.torches.addLast(q.immutable());
            while (s.torches.size() > LaserDrillMath.LIGHT_MEMORY) s.torches.removeFirst();
            return q.immutable();
        }
        return null;
    }

    /** A torch that stays at {@code q}: standing when the block below holds it, else on a wall; null when neither. */
    static @Nullable BlockState torchFor(ServerLevel level, BlockPos q) {
        BlockState standing = Blocks.TORCH.defaultBlockState();
        if (standing.canSurvive(level, q)) return standing;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState wall = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, d);
            if (wall.canSurvive(level, q)) return wall;
        }
        return null;
    }

    /** The torches the Light Placer puts down: the beam leaves them alone while the module is in. */
    static boolean isTorch(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH);
    }

    /**
     * Is {@code pos} free for {@code state}: no player, mob or armor stand inside its collision box, as a block placed by
     * hand needs ({@link LaserDrillRestore} checks the same).
     */
    static boolean clear(ServerLevel level, BlockPos pos, BlockState state) {
        return level.isUnobstructed(state, pos, CollisionContext.empty());
    }

    /**
     * Puts {@code state} at {@code pos} as the player: not in spawn protection, and the place event may cancel it (the
     * block then goes back).
     */
    static boolean place(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        if (!level.mayInteract(p, pos)) return false;
        BlockSnapshot snap = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, 3)) return false;
        if (EventHooks.onBlockPlace(p, snap, Direction.UP)) {
            snap.restore();
            return false;
        }
        return true;
    }

    static boolean has(ServerPlayer p, Item item) {
        for (ItemStack st : p.getInventory().getNonEquipmentItems()) if (st.is(item)) return true;
        return false;
    }

    static void take(ServerPlayer p, Item item) {
        for (ItemStack st : p.getInventory().getNonEquipmentItems()) {
            if (st.is(item)) {
                st.shrink(1);
                p.getInventory().setChanged();
                return;
            }
        }
    }
}
