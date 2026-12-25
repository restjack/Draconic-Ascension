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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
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
 *   <li><b>Keeps</b> (#535, Keep structures and geodes on, the default): the pieces of structures, geodes (amethyst
 *       and their shell) and dungeons' walls ({@link #kept}). Spawners, storage, geodes and structures are listed on
 *       the Jobs tab ({@link #findAt}, {@link #structures}); nothing stops the job (part 5 did, until Continue).</li>
 * </ul>
 */
public final class QuarryWorld {
    private QuarryWorld() {}

    /** Why the quarry waits at a block (the state it shows), or null when it may mine there. */
    public static @Nullable QuarryMath.State waitAt(ServerLevel level, BlockPos pos, @Nullable UUID owner, @Nullable FakePlayer as) {
        return waitAt(level, pos, owner, as, Long.MAX_VALUE);
    }

    /**
     * {@link #waitAt} for work set up at game time {@code from}: a stranger's Ward Crystal stops it only where its chunk
     * was warded first ({@link WardCrystalTile#guardsSince}). {@link Long#MAX_VALUE}: something new, every ward counts.
     */
    public static @Nullable QuarryMath.State waitAt(ServerLevel level, BlockPos pos, @Nullable UUID owner, @Nullable FakePlayer as, long from) {
        if (!level.getWorldBorder().isWithinBounds(pos)) return QuarryMath.State.BORDER;
        if (as != null && level.getServer().isUnderSpawnProtection(level, pos, as)) return QuarryMath.State.PROTECTED;
        if (chunkGuarded(level, pos, owner, from)) return QuarryMath.State.PROTECTED;
        return null;
    }

    /** A claim of another team, or an active Ward Crystal of a stranger, over this block's chunk. */
    public static boolean chunkGuarded(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        return chunkGuarded(level, pos, owner, Long.MAX_VALUE);
    }

    /**
     * {@link #chunkGuarded} for work set up at game time {@code from}: a stranger's Ward Crystal counts only when it
     * warded the chunk first; a claim always counts.
     */
    public static boolean chunkGuarded(ServerLevel level, BlockPos pos, @Nullable UUID owner, long from) {
        if (owner != null && PedestalTravel.blocked(level, pos, owner, true, false)) return true;
        return strangerWard(level, pos, owner, from);
    }

    /**
     * An active Ward Crystal of someone who is not {@code owner}, their team or an ally over this block's chunk, that
     * warded it at or before game time {@code from} (no owner: every ward is a stranger's).
     */
    public static boolean strangerWard(ServerLevel level, BlockPos pos, @Nullable UUID owner, long from) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        for (WardCrystalTile w : WardIndex.at(level, cx, cz)) {
            if (!w.active() || !w.guardsSince(cx, cz, from)) continue;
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
     * #530 (the Safe Edges module, folded in): a block on the top layer of the job's area ({@code box}: world minX, minY,
     * minZ, maxX, maxY, maxZ) with a falling block (sand, gravel) right above it, outside the area, which would fall into
     * the pit once it is gone. Water and lava beside or above the edge are sealed instead ({@link #sealFor}).
     */
    public static boolean underFalling(ServerLevel level, BlockPos pos, int[] box) {
        if (pos.getY() != box[4]) return false;
        BlockPos up = pos.above();
        return level.isLoaded(up) && level.getBlockState(up).getBlock() instanceof FallingBlock;
    }

    /**
     * #516: what seals a block on the area's edge ({@code box} as for {@link #underFalling}) once it is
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

    // ------------------------------------------------------------------ part 5 / #535: finds

    /**
     * #535: a find for the Jobs tab's Finds list: "spawner" (a monster or trial spawner), "geode" (an amethyst block or
     * budding amethyst) or "chest" (any block entity that holds items: chests, barrels, hoppers, furnaces); null
     * otherwise. Spawners and storage are always stepped over ({@link #skipped}); a geode is kept or mined by the Keep
     * structures and geodes switch ({@link #kept}). (Part 5 stopped the job at these until Continue.)
     */
    public static @Nullable String findAt(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.SPAWNER) || state.is(Blocks.TRIAL_SPAWNER)) return "spawner";
        if (state.is(Blocks.BUDDING_AMETHYST) || state.is(Blocks.AMETHYST_BLOCK)) return "geode";
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof net.minecraft.world.Container) return "chest";
        return null;
    }

    /**
     * #571: a structure Keep structures does not keep: a mineshaft (by its type, or a mod's mineshaft by its id) or a
     * fossil (any structure whose id names one; the game's own fossils are features, not structures, and are mined as
     * plain blocks). Real buildings (strongholds, dungeons, ancient cities and the like) stay kept.
     */
    public static boolean minedAnyway(boolean mineshaft, String id) {
        String path = id.substring(id.indexOf(':') + 1).toLowerCase(java.util.Locale.ROOT);
        return mineshaft || path.contains("mineshaft") || path.contains("fossil");
    }

    /** #535: a structure with pieces in a chunk: its id path ("stronghold"), its middle, and its pieces' boxes there. */
    public record Structure(String id, BlockPos at, List<BoundingBox> boxes) {}

    /**
     * #535: the structures with a piece in this chunk, each with the boxes of its pieces that reach into the chunk.
     * Mineshafts are left out: they run under most of the world, so keeping them would leave tunnels hanging in nearly
     * every chunk. #571: fossils too ({@link #minedAnyway}): left alone they float in the empty pit.
     */
    public static List<Structure> structures(ServerLevel level, int cx, int cz) {
        var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        BoundingBox chunk = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
        List<Structure> out = new java.util.ArrayList<>();
        for (StructureStart st : level.structureManager().startsForStructure(new ChunkPos(cx, cz),
                s -> !minedAnyway(s.type() == net.minecraft.world.level.levelgen.structure.StructureType.MINESHAFT, String.valueOf(reg.getKey(s))))) {
            if (!st.isValid()) continue;
            List<BoundingBox> boxes = new java.util.ArrayList<>();
            for (StructurePiece p : st.getPieces()) if (p.getBoundingBox().intersects(chunk)) boxes.add(p.getBoundingBox());
            if (boxes.isEmpty()) continue;
            var id = reg.getKey(st.getStructure());
            BoundingBox b = st.getBoundingBox();
            out.add(new Structure(id == null ? "structure" : id.getPath(), new BlockPos((b.minX() + b.maxX()) / 2, (b.minY() + b.maxY()) / 2,
                    (b.minZ() + b.maxZ()) / 2), boxes));
        }
        return out;
    }

    /** #535: a geode's inside: amethyst blocks, budding amethyst, buds and clusters. */
    public static boolean amethyst(BlockState s) {
        return s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST) || s.is(Blocks.SMALL_AMETHYST_BUD) || s.is(Blocks.MEDIUM_AMETHYST_BUD)
                || s.is(Blocks.LARGE_AMETHYST_BUD) || s.is(Blocks.AMETHYST_CLUSTER);
    }

    /** #535: how far (blocks) a geode's shell (calcite, smooth basalt) may lie from its amethyst. */
    static final int GEODE_REACH = 4;
    /** #535: how far a dungeon's walls may lie from its spawner: sideways, and below and above it. */
    static final int DUNGEON_SIDE = 5, DUNGEON_BELOW = 1, DUNGEON_ABOVE = 4;

    /**
     * #535 Keep structures and geodes: true for a block to leave alone: inside one of the chunk's structure pieces
     * ({@code boxes}, from {@link #structures}), a geode's amethyst, its shell (calcite or smooth basalt) within
     * {@link #GEODE_REACH} of amethyst, or a dungeon's cobblestone or mossy cobblestone around its spawner. The looks
     * around are kept per 4 x 4 x 4 cell in {@code cache} (cleared by the caller now and then), and a look first asks the
     * sections' palettes, so a chunk with no geode or dungeon costs next to nothing.
     */
    public static boolean kept(ServerLevel level, BlockPos pos, BlockState s, List<BoundingBox> boxes, java.util.Map<Long, Byte> cache) {
        for (BoundingBox b : boxes) if (b.isInside(pos)) return true;
        if (amethyst(s)) return true;
        if (s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_BASALT)) return near(level, pos, cache, 0);
        if (s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE)) return near(level, pos, cache, 1);
        return false;
    }

    /** Is there amethyst ({@code what} 0) or a spawner (1) close enough to the cell holding {@code pos}. */
    private static boolean near(ServerLevel level, BlockPos pos, java.util.Map<Long, Byte> cache, int what) {
        int x0 = pos.getX() & ~3, y0 = pos.getY() & ~3, z0 = pos.getZ() & ~3;
        long key = BlockPos.asLong(x0 >> 2, y0 >> 2, z0 >> 2);
        int seen = 1 << (2 * what), yes = 2 << (2 * what);
        byte c = cache.getOrDefault(key, (byte) 0);
        if ((c & seen) != 0) return (c & yes) != 0;
        boolean found = what == 0
                ? anyIn(level, x0 - GEODE_REACH, y0 - GEODE_REACH, z0 - GEODE_REACH, x0 + 3 + GEODE_REACH, y0 + 3 + GEODE_REACH, z0 + 3 + GEODE_REACH, QuarryWorld::amethyst)
                : anyIn(level, x0 - DUNGEON_SIDE, y0 - DUNGEON_ABOVE, z0 - DUNGEON_SIDE, x0 + 3 + DUNGEON_SIDE, y0 + 3 + DUNGEON_BELOW, z0 + 3 + DUNGEON_SIDE,
                        b -> b.is(Blocks.SPAWNER));
        cache.put(key, (byte) (c | seen | (found ? yes : 0)));
        return found;
    }

    /** Any block matching {@code p} in the box (loaded chunks only); sections whose palette has none are passed over. */
    private static boolean anyIn(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, java.util.function.Predicate<BlockState> p) {
        y0 = Math.max(y0, level.getMinY());
        y1 = Math.min(y1, level.getMaxY());
        for (int sx = x0 >> 4; sx <= x1 >> 4; sx++)
            for (int sz = z0 >> 4; sz <= z1 >> 4; sz++) {
                if (!level.hasChunk(sx, sz)) continue;
                LevelChunkSection[] sections = level.getChunk(sx, sz).getSections();
                for (int sy = y0 >> 4; sy <= y1 >> 4; sy++) {
                    int si = level.getSectionIndexFromSectionY(sy);
                    if (si < 0 || si >= sections.length) continue;
                    LevelChunkSection sec = sections[si];
                    if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(p)) continue;
                    int bx = sx << 4, by = sy << 4, bz = sz << 4;
                    for (int y = Math.max(y0, by); y <= Math.min(y1, by + 15); y++)
                        for (int x = Math.max(x0, bx); x <= Math.min(x1, bx + 15); x++)
                            for (int z = Math.max(z0, bz); z <= Math.min(z1, bz + 15); z++)
                                if (p.test(sec.getBlockState(x & 15, y & 15, z & 15))) return true;
                }
            }
        return false;
    }

    private static final UUID NOBODY = UUID.fromString("3d9a8c3e-5b1f-4f61-9a2c-511000000000");
}
