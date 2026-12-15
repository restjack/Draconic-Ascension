package dev.restjack.draconicascension.quarry;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.pedestal.PedestalTravel;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The Crystal Quarry's world rules (#511): where it must wait, what it leaves alone, and the drops of a block.
 * <ul>
 *   <li><b>Waits</b> (never skips): outside the world border; inside spawn protection; in a chunk claimed by another
 *       team (FTB Chunks, the same check as the Portal Pedestal and the Weave threads); in a chunk an active Ward Crystal
 *       of someone who is not the owner, their team or an ally guards; and where another mod cancels the break (the
 *       break event, sent as the owner).</li>
 *   <li><b>Leaves alone</b> (steps over): air, blocks that can't be broken (bedrock, barriers), blocks with a block
 *       entity (chests, spawners, machines: their contents would spill), the quarry's own blocks, and fluids other than
 *       water and lava (a modded oil, say).</li>
 *   <li><b>Liquids</b> (#516, {@link #liquid}): before a layer is mined, the water and lava in it and in the layer above
 *       (inside the area only) are made solid, so nothing pours into the pit: water to packed ice, a lava source to
 *       obsidian, flowing lava to cobblestone; a waterlogged block is drained. Then they are mined as blocks. Lava to
 *       Power and Liquid Void take the liquid instead when fitted ({@link QuarryMath#liquidStep}).</li>
 *   <li><b>Stops at</b> (part 5, Stop at finds on): spawners, storage, geodes and structures ({@link #findAt},
 *       {@link #structureAt}) until the owner presses Continue.</li>
 * </ul>
 */
public final class QuarryWorld {
    private QuarryWorld() {}

    /** Why the quarry waits at a block (the state it shows), or null when it may mine there. */
    public static @Nullable QuarryMath.State waitAt(ServerLevel level, BlockPos pos, @Nullable UUID owner, @Nullable FakePlayer as) {
        if (!level.getWorldBorder().isWithinBounds(pos)) return QuarryMath.State.BORDER;
        if (as != null && level.getServer().isUnderSpawnProtection(level, pos, as)) return QuarryMath.State.PROTECTED;
        if (chunkGuarded(level, pos, owner)) return QuarryMath.State.PROTECTED;
        return null;
    }

    /** A claim of another team, or an active Ward Crystal of a stranger, over this block's chunk. */
    public static boolean chunkGuarded(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        if (owner != null && PedestalTravel.blocked(level, pos, owner, true, false)) return true;
        for (WardCrystalTile w : WardIndex.at(level, pos.getX() >> 4, pos.getZ() >> 4)) {
            if (!w.active()) continue;
            if (owner == null || !TeamAccess.who(level.getServer(), w.owner(), owner).friend()) return true;
        }
        return false;
    }

    /** True when another mod (a claim or protection mod) cancels this break, sent as the owner. */
    public static boolean cancelled(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as) {
        return NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, as)).isCanceled();
    }

    /**
     * True for a block the quarry steps over: air, liquid, unbreakable, or one with a block entity. #516: water and lava
     * are made solid before they get here ({@link #liquid}), so only other fluids, and liquid that may not be touched,
     * are stepped over.
     */
    public static boolean skipped(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return true;
        if (state.getDestroySpeed(level, pos) < 0) return true;
        return state.hasBlockEntity();
    }

    /**
     * #516: the liquid a block holds, by the fluid tags (so a pack's fluid tagged as water or lava counts): a plain water
     * or lava block, a waterlogged block, water in a block that can't be drained (kelp, seagrass, a bubble column),
     * another fluid, or none.
     */
    public static QuarryMath.Liquid liquid(BlockState state) {
        var f = state.getFluidState();
        if (f.isEmpty()) return QuarryMath.Liquid.NONE;
        boolean water = f.is(FluidTags.WATER), lava = f.is(FluidTags.LAVA);
        if (state.getBlock() instanceof LiquidBlock) {
            if (water) return QuarryMath.Liquid.WATER;
            if (lava) return f.isSource() ? QuarryMath.Liquid.LAVA_SOURCE : QuarryMath.Liquid.LAVA_FLOWING;
            return QuarryMath.Liquid.OTHER;
        }
        if (water && state.hasProperty(BlockStateProperties.WATERLOGGED)) return QuarryMath.Liquid.WATERLOGGED;
        return water ? QuarryMath.Liquid.WATER_PLANT : QuarryMath.Liquid.OTHER;
    }

    /** #516: what a liquid becomes when it is made solid ({@link QuarryMath.LiquidStep#solid}); null for the other steps. */
    public static @Nullable BlockState solidOf(QuarryMath.LiquidStep step, BlockState state) {
        return switch (step) {
            case ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case OBSIDIAN -> Blocks.OBSIDIAN.defaultBlockState();
            case COBBLE -> Blocks.COBBLESTONE.defaultBlockState();
            case DRAIN -> state.setValue(BlockStateProperties.WATERLOGGED, false);
            default -> null;
        };
    }

    /** What the block drops when the quarry mines it (as a netherite pickaxe would, no enchantments). */
    public static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as) {
        return Block.getDrops(state, level, pos, null, as, TOOL);
    }

    private static final ItemStack TOOL = new ItemStack(Items.NETHERITE_PICKAXE);

    /** Part 4a: what the block drops when mined with {@code tool} ({@link #tool}). */
    public static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as, ItemStack tool) {
        return Block.getDrops(state, level, pos, null, as, tool);
    }

    /**
     * Part 4a: the tool the loot sees with the quarry's modules: a netherite pickaxe with Silk Touch or Fortune
     * {@code fortune}, or Shears ({@code shear}: the Shears module on and a shear-able block, {@link
     * dev.restjack.draconicascension.laserdrill.LaserShears#shearable}). No module: the plain pickaxe.
     */
    public static ItemStack tool(ServerLevel level, int fortune, boolean silk, boolean shear) {
        if (fortune <= 0 && !silk && !shear) return TOOL;
        ItemStack t = new ItemStack(shear ? Items.SHEARS : Items.NETHERITE_PICKAXE);
        var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (silk) lookup.get(Enchantments.SILK_TOUCH).ifPresent(h -> EnchantmentHelper.updateEnchantments(t, m -> m.upgrade(h, 1)));
        else if (fortune > 0) lookup.get(Enchantments.FORTUNE).ifPresent(h -> EnchantmentHelper.updateEnchantments(t, m -> m.upgrade(h, fortune)));
        return t;
    }

    /** The owner's stand-in for events and spawn protection (a fake player with the owner's id). */
    public static FakePlayer as(ServerLevel level, @Nullable UUID owner, String name) {
        UUID id = owner != null ? owner : NOBODY;
        String n = name == null || name.isBlank() ? "[DA Quarry]" : name;
        return FakePlayerFactory.get(level, new GameProfile(id, n.length() > 16 ? n.substring(0, 16) : n));
    }

    // ------------------------------------------------------------------ part 4b

    /**
     * Ore Scanner: the ores ({@code c:ores}) in a piece from {@code top} down to its bottom. Sections without any ore in
     * their palette are skipped whole, so a piece costs little to look through.
     */
    public static int ores(ServerLevel level, QuarryMath.Part part, int top) {
        LevelChunk c = level.getChunk(part.cx(), part.cz());
        int n = 0;
        int lo = Math.max(part.bottom(), level.getMinY()), hi = Math.min(top, level.getMaxY());
        if (hi < lo) return 0;
        LevelChunkSection[] sections = c.getSections();
        for (int si = level.getSectionIndex(lo); si <= level.getSectionIndex(hi) && si < sections.length; si++) {
            if (si < 0) continue;
            LevelChunkSection sec = sections[si];
            if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(s -> s.is(Tags.Blocks.ORES))) continue;
            int y0 = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(si));
            for (int y = Math.max(lo, y0); y <= Math.min(hi, y0 + 15); y++)
                for (int x = part.x0(); x <= part.x1(); x++)
                    for (int z = part.z0(); z <= part.z1(); z++)
                        if (sec.getBlockState(x & 15, y & 15, z & 15).is(Tags.Blocks.ORES)) n++;
        }
        return n;
    }

    /**
     * Safe Edges: a block on the edge of the job's area ({@code box}: world minX, minY, minZ, maxX, maxY, maxZ) with water,
     * lava or a falling block (sand, gravel) just outside it, which would pour or fall in once it is gone.
     */
    public static boolean holdsBack(ServerLevel level, BlockPos pos, int[] box) {
        int x = pos.getX(), z = pos.getZ();
        if (x != box[0] && x != box[3] && z != box[2] && z != box[5] && pos.getY() != box[4]) return false;
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            n.setWithOffset(pos, d);
            boolean outside = n.getX() < box[0] || n.getX() > box[3] || n.getZ() < box[2] || n.getZ() > box[5] || n.getY() > box[4];
            if (!outside || !level.isLoaded(n)) continue;
            BlockState b = level.getBlockState(n);
            if (!b.getFluidState().isEmpty() || b.getBlock() instanceof FallingBlock) return true;
        }
        return false;
    }

    /**
     * #516, without Safe Edges: what seals a block on the area's edge ({@code box} as for {@link #holdsBack}) once it is
     * mined, when water or lava is just outside it (not below): packed ice for water, obsidian for a lava source,
     * cobblestone for flowing lava; null when no such liquid is outside. Liquid outside the area is never touched.
     */
    public static @Nullable BlockState sealFor(ServerLevel level, BlockPos pos, int[] box) {
        int x = pos.getX(), z = pos.getZ();
        if (x != box[0] && x != box[3] && z != box[2] && z != box[5] && pos.getY() != box[4]) return null;
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            n.setWithOffset(pos, d);
            boolean outside = n.getX() < box[0] || n.getX() > box[3] || n.getZ() < box[2] || n.getZ() > box[5] || n.getY() > box[4];
            if (!outside || !level.isLoaded(n)) continue;
            var f = level.getBlockState(n).getFluidState();
            if (f.isEmpty()) continue;
            if (f.is(FluidTags.WATER)) return Blocks.PACKED_ICE.defaultBlockState();
            if (f.is(FluidTags.LAVA)) return (f.isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState();
        }
        return null;
    }

    /**
     * #519: water or lava beside or above {@code pos} (not below): a plug the quarry made there still holds it back, so it
     * stays; with none it is mined at the end of the job.
     */
    public static boolean fed(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            n.setWithOffset(pos, d);
            if (level.isLoaded(n) && !level.getBlockState(n).getFluidState().isEmpty()) return true;
        }
        return false;
    }

    /** #516: a block a liquid is made into (packed ice, obsidian, cobblestone): on the edge it is kept as the seal. */
    public static boolean sealBlock(BlockState state) {
        return state.is(Blocks.PACKED_ICE) || state.is(Blocks.OBSIDIAN) || state.is(Blocks.COBBLESTONE);
    }

    /**
     * Mob Guard: an active Ward Crystal over this chunk, of the owner or a friend (team, ally), that keeps hostile mobs from
     * spawning naturally.
     */
    public static boolean friendlyWard(ServerLevel level, int cx, int cz, @Nullable UUID owner) {
        if (owner == null) return false;
        for (WardCrystalTile w : WardIndex.at(level, cx, cz)) {
            if (!w.active() || !TeamAccess.who(level.getServer(), w.owner(), owner).friend()) continue;
            if (w.blocksSpawn(EntityType.ZOMBIE, WardLogic.GROUP_HOSTILE, WardLogic.REASON_NATURAL, false)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ part 5: stop at finds

    /**
     * A find the quarry stops at (when Stop at finds is on): "spawner" (a monster or trial spawner), "geode" (an amethyst
     * block or budding amethyst) or "chest" (any block entity that holds items: chests, barrels, hoppers, furnaces); null
     * otherwise. Spawners and storage are stepped over after Continue, as before; a geode is mined.
     */
    public static @Nullable String findAt(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.SPAWNER) || state.is(Blocks.TRIAL_SPAWNER)) return "spawner";
        if (state.is(Blocks.BUDDING_AMETHYST) || state.is(Blocks.AMETHYST_BLOCK)) return "geode";
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof net.minecraft.world.Container) return "chest";
        return null;
    }

    /**
     * A structure with a piece in this chunk (its id path, "village_plains"), or null. Mineshafts are left out: they run
     * under most of the world and would stop a quarry in nearly every chunk.
     */
    public static @Nullable String structureAt(ServerLevel level, int cx, int cz) {
        LevelChunk c = level.getChunk(cx, cz);
        var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (var e : c.getAllReferences().entrySet()) {
            if (e.getValue() == null || e.getValue().isEmpty()) continue;
            net.minecraft.world.level.levelgen.structure.Structure s = e.getKey();
            if (s.type() == net.minecraft.world.level.levelgen.structure.StructureType.MINESHAFT) continue;
            var id = reg.getKey(s);
            return id == null ? "structure" : id.getPath();
        }
        return null;
    }

    private static final UUID NOBODY = UUID.fromString("3d9a8c3e-5b1f-4f61-9a2c-511000000000");
}
