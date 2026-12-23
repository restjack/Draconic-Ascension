package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import org.jetbrains.annotations.Nullable;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;

/**
 * The blocks a Crystal Quarry puts down from the storage touching its casings (#638: moved out of
 * {@link QuarryTile}): a Tunnel's floor and torches after each piece, the Mob Guard's torches and Clean Cut's stone.
 */
final class QuarryPlacing {
    private final QuarryTile tile;

    QuarryPlacing(QuarryTile tile) {
        this.tile = tile;
    }

    /** Stone-like blocks Clean Cut puts back: cobblestone or stone (the {@code c:cobblestones} and {@code c:stones} tags). */
    static boolean cleanCutItem(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof BlockItem && (s.is(Tags.Items.COBBLESTONES) || s.is(Tags.Items.STONES));
    }

    /**
     * Clean Cut: sand or gravel (any falling block) right above a block just mined would fall in; a stone block goes in its
     * place, taken from what the quarry holds (what it just mined) first, then from the storage touching a casing. None:
     * nothing is put back.
     */
    void cleanCut(ServerLevel sl, BlockPos p) {
        if (!(sl.getBlockState(p.above()).getBlock() instanceof FallingBlock)) return;
        BlockState put = null;
        for (int i = tile.pending.size() - 1; i >= 0 && put == null; i--) {
            ItemStack s = tile.pending.get(i);
            if (!cleanCutItem(s)) continue;
            put = ((BlockItem) s.getItem()).getBlock().defaultBlockState();
            s.shrink(1);
            if (s.isEmpty()) tile.pending.remove(i);
        }
        if (put == null) {
            for (var o : tile.outputs()) {
                if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue; // #517: Off is left alone
                ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
                if (h == null) continue;
                ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, r -> cleanCutItem(r.toStack(1)), 1, null);
                if (got == null || got.amount() <= 0 || !(got.resource().getItem() instanceof BlockItem bi)) continue;
                put = bi.getBlock().defaultBlockState();
                break;
            }
        }
        if (put == null) return;
        sl.setBlock(p, put, Block.UPDATE_ALL);
        tile.testCleanCut++;
    }

    /** Mob Guard: torches on the floor every this many blocks (world grid), so no spot on it is dark enough for mobs. */
    public static final int GUARD_EVERY = 8;

    /**
     * Mob Guard after a piece: when an active Ward Crystal of the owner or a friend over the chunk keeps hostile mobs from
     * spawning, it links to that ward and lights nothing; else a torch on the floor every {@link #GUARD_EVERY} blocks,
     * from the storage touching a casing (none there: skipped, and the status says so once a job).
     */
    void mobGuard(ServerLevel sl, Part part) {
        if (QuarryWorld.friendlyWard(sl, part.cx(), part.cz(), tile.owner.get())) {
            tile.testWardLinked++;
            return;
        }
        boolean short_ = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                if (Math.floorMod(x, GUARD_EVERY) != GUARD_EVERY / 2 || Math.floorMod(z, GUARD_EVERY) != GUARD_EVERY / 2) continue;
                pos.set(x, part.bottom(), z);
                if (tile.ownBlock(pos) || !sl.getBlockState(pos).isAir() || !Blocks.TORCH.defaultBlockState().canSurvive(sl, pos)) continue;
                if (take(sl, false) == null) short_ = true;
                else {
                    sl.setBlockAndUpdate(pos.immutable(), Blocks.TORCH.defaultBlockState());
                    tile.testTorches++;
                }
            }
        if (short_ && !tile.skipped.get()) {
            tile.skipped.set(true);
            tile.reply("guard_short");
        }
    }

    /**
     * A piece is done. A Tunnel with floor and lights on: the floor under it is filled where it is open (air, liquid,
     * plants) and a torch goes on the left wall every {@link QuarryMath#LIGHT_EVERY} blocks, from blocks and torches in
     * the storage touching the casings. None there: that part is skipped, {@link QuarryTile#skipped} is set and the status says so
     * once a job.
     */
    void afterPart(ServerLevel sl, Part part) {
        Spec s = tile.job;
        if (s == null || s.mode() != QuarryMath.TUNNEL || !s.lights()) return;
        FakePlayer as = tile.asOwner(sl);
        int d = s.dir(), dx = QuarryMath.dx(d), dz = QuarryMath.dz(d), rx = -dz, rz = dx, wall = -(s.tsize() - 1) / 2;
        int[] o = QuarryMath.tunnelOrigin(s); // #537: along and across count from where the tunnel starts
        int px = tile.getBlockPos().getX() + o[0], pz = tile.getBlockPos().getZ() + o[1];
        boolean short_ = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                pos.set(x, part.bottom() - 1, z);
                if (open(sl, pos) && sl.getWorldBorder().isWithinBounds(pos) && !sl.getServer().isUnderSpawnProtection(sl, pos, as)) {
                    BlockState floorBlock = take(sl, true);
                    if (floorBlock == null) short_ = true;
                    else sl.setBlockAndUpdate(pos.immutable(), floorBlock);
                }
                int along = (x - px) * dx + (z - pz) * dz, across = (x - px) * rx + (z - pz) * rz;
                if (across != wall || !QuarryMath.lightAt(s, along)) continue;
                pos.set(x, part.bottom(), z);
                if (!sl.getBlockState(pos).isAir() || !Blocks.TORCH.defaultBlockState().canSurvive(sl, pos)) continue;
                if (take(sl, false) == null) short_ = true;
                else sl.setBlockAndUpdate(pos.immutable(), Blocks.TORCH.defaultBlockState());
            }
        if (short_ && !tile.skipped.get()) {
            tile.skipped.set(true);
            tile.reply("tunnel_short");
        }
    }

    /** Open for the floor: air, a liquid or a block that may be replaced (grass, snow). */
    private static boolean open(ServerLevel sl, BlockPos pos) {
        BlockState b = sl.getBlockState(pos);
        return b.isAir() || b.getBlock() instanceof LiquidBlock || b.canBeReplaced();
    }

    /** A plain full block for a floor: no block entity, does not fall, a full cube; never a quarry part. */
    static boolean floorItem(ItemResource r) {
        if (!(r.getItem() instanceof BlockItem bi)) return false;
        Block b = bi.getBlock();
        if (b instanceof FallingBlock || b instanceof QuarryControllerBlock || b instanceof QuarryPartBlock) return false;
        BlockState st = b.defaultBlockState();
        return !st.hasBlockEntity() && Block.isShapeFullBlock(st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    /** Takes one floor block ({@code floorBlock}) or one torch from the storage touching the casings; null when there is none. */
    private @Nullable BlockState take(ServerLevel sl, boolean floorBlock) {
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue; // #517: Off is left alone
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, floorBlock ? QuarryPlacing::floorItem : r -> r.is(Items.TORCH), 1, null);
            if (got == null || got.amount() <= 0) continue;
            return floorBlock && got.resource().getItem() instanceof BlockItem bi ? bi.getBlock().defaultBlockState() : Blocks.TORCH.defaultBlockState();
        }
        return null;
    }
}
