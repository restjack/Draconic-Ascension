package dev.restjack.draconicascension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import static dev.restjack.draconicascension.DraconicAscension.LOG;
import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The world side of {@link Migrations} (#145): swaps removed blocks for their new form when a chunk loads, and puts
 * items from a removed slot somewhere safe. Guide: {@code docs/ui/MIGRATIONS.md}.
 */
public final class LoadMigrations {
    private LoadMigrations() {}

    private static final int CHUNKS_PER_TICK = 32;

    /**
     * An old tile that hands its data to the block that replaces it (#107, a {@link Migrations#handovers} line). Called
     * just before the swap; the old tile's removal code still runs after it (a Rift Meter leaves its channel then).
     */
    public interface HandsOver {
        CompoundTag handOver();
    }

    /** The new tile that takes a {@link HandsOver} tile's data, right after the swap (server side, tile in the level). */
    public interface TakesOver {
        void takeOver(CompoundTag data);
    }

    private record Pending(ServerLevel level, int cx, int cz, String key) {}

    // ChunkEvent.Load may fire off the server thread (same as Retrogen), so the queue is concurrent; work happens in the tick.
    private static final ConcurrentLinkedDeque<Pending> QUEUE = new ConcurrentLinkedDeque<>();
    private static final Set<String> QUEUED = ConcurrentHashMap.newKeySet();

    static void register(IEventBus bus) {
        bus.addListener(LoadMigrations::onChunkLoad);
        bus.addListener(LoadMigrations::onTick);
        bus.addListener((ServerStoppedEvent e) -> { QUEUE.clear(); QUEUED.clear(); });
    }

    /** The move for a block whose id is in {@link Migrations#blocks()} (our namespace), else null. */
    public static Migrations.BlockMove moveOf(Block block) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        return id != null && MODID.equals(id.getNamespace()) ? Migrations.block(id.getPath()) : null;
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (Migrations.blocks().isEmpty() || event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)) return;
        int cx = event.getChunk().getPos().x(), cz = event.getChunk().getPos().z();
        String key = level.dimension().identifier() + "|" + cx + "|" + cz;
        if (QUEUED.add(key)) QUEUE.add(new Pending(level, cx, cz, key));
    }

    private static void onTick(ServerTickEvent.Post event) {
        for (int n = 0; n < CHUNKS_PER_TICK && !QUEUE.isEmpty(); n++) {
            Pending p = QUEUE.poll();
            QUEUED.remove(p.key());
            LevelChunk chunk = p.level().getChunkSource().getChunkNow(p.cx(), p.cz());
            if (chunk == null) continue; // unloaded again: the next load queues it again
            int moved = convertChunk(p.level(), chunk, LoadMigrations::moveOf);
            if (moved > 0) LOG.info("[migrations] chunk {}, {} in {}: {} old blocks loaded as their new form", p.cx(), p.cz(), p.level().dimension().identifier(), moved);
        }
    }

    /** Swaps every block in the chunk that {@code lookup} knows; only sections whose palette holds one are scanned. */
    public static int convertChunk(ServerLevel level, LevelChunk chunk, Function<Block, Migrations.BlockMove> lookup) {
        int moved = 0;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(s -> lookup.apply(s.getBlock()) != null)) continue;
            int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
            moved += convert(level, new BlockPos(x0, y0, z0), new BlockPos(x0 + 15, y0 + 15, z0 + 15), lookup);
        }
        return moved;
    }

    /** Swaps every block in the box (corners included) that {@code lookup} knows. Returns how many changed. */
    public static int convert(ServerLevel level, BlockPos min, BlockPos max, Function<Block, Migrations.BlockMove> lookup) {
        int moved = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState old = level.getBlockState(pos);
            Migrations.BlockMove move = lookup.apply(old.getBlock());
            if (move == null) continue;
            BlockPos at = pos.immutable();
            CompoundTag data = level.getBlockEntity(at) instanceof HandsOver h ? h.handOver() : null;
            level.setBlock(at, moved(old, move), Block.UPDATE_ALL);
            if (data != null) {
                BlockEntity now = level.getBlockEntity(at);
                if (now instanceof TakesOver t) t.takeOver(data);
                else LOG.warn("[migrations] {} at {} handed over data, but its new block {} takes none", BuiltInRegistries.BLOCK.getKey(old.getBlock()), at, move.to());
            }
            moved++;
        }
        return moved;
    }

    /**
     * Swaps the one block at {@code pos} now if it is in the table (an old block placed after its chunk loaded, e.g. by
     * a command or a structure: its tile asks for this on load). Returns true if it changed.
     */
    public static boolean convertNow(ServerLevel level, BlockPos pos) {
        return convert(level, pos, pos, LoadMigrations::moveOf) > 0;
    }

    /** The new state for an old one: the move's block, the old state's shared values (facing, ...), then the move's values. */
    public static BlockState moved(BlockState old, Migrations.BlockMove move) {
        Identifier id = move.to().indexOf(':') >= 0 ? Identifier.parse(move.to()) : Identifier.fromNamespaceAndPath(MODID, move.to());
        if (!BuiltInRegistries.BLOCK.containsKey(id)) throw new IllegalStateException("Block move to a missing block: " + id);
        BlockState state = BuiltInRegistries.BLOCK.getValue(id).withPropertiesOf(old);
        for (Map.Entry<String, String> e : move.state().entrySet()) {
            Property<?> prop = state.getBlock().getStateDefinition().getProperty(e.getKey());
            if (prop == null) throw new IllegalStateException(id + " has no state " + e.getKey());
            state = with(state, prop, e.getValue());
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> prop, String value) {
        T v = prop.getValue(value).orElseThrow(() -> new IllegalStateException(prop.getName() + " has no value " + value));
        return state.setValue(prop, v);
    }

    /**
     * Items from a removed slot: each goes into the kept slots through {@code insert} (returns what did not fit), the
     * rest drops on the block. Call it from the tile's read code (server side) when the old slot's data is found.
     */
    public static void moveOrDrop(Level level, BlockPos pos, List<ItemStack> removed, UnaryOperator<ItemStack> insert) {
        for (ItemStack rest : Migrations.rehome(removed, insert, ItemStack::isEmpty)) {
            LOG.info("[migrations] {} x{} from a removed slot dropped at {}", BuiltInRegistries.ITEM.getKey(rest.getItem()), rest.getCount(), pos);
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, rest); // empties rest
        }
    }
}
