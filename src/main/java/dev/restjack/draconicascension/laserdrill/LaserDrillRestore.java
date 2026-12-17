package dev.restjack.draconicascension.laserdrill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.ui.Feedback;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #437 part 1 (437a): the Restore module, the game side. While the module is fitted and switched on, holding use with
 * the drill fills instead of digging ({@link LaserDrillItem#drillTick} hands the tick here): per column of the drill's
 * grid around the aimed spot, lowest first, every spot that is air now and solid in the seed ({@link SeedTerrain}) gets
 * its block back, as the player placing it.
 * <ul>
 *   <li>The rule is {@link LaserRestore#fills}: never replaces anything, never builds where the seed had air or water,
 *       never on a fluid or a block entity, never where an entity stands.</li>
 *   <li>The seed check ({@link SeedTerrain.Source#verdict}) must say the ground around matches; otherwise, or while the
 *       copies are being made, nothing is filled and the action bar says why.</li>
 *   <li>Guarded ({@link #guarded}): inside a structure's pieces (a village's terrain shaping too), beside a geode shell
 *       ({@link #STOP}); claims, wards and spawn protection through {@link LaserDrillWorld#place}.</li>
 *   <li>Material ({@link LaserRestore.Settings}): Dirt and stone, or Original; ores come back as their stone.</li>
 *   <li>Nothing is free: one item a block from the inventory ({@link Filler}), and energy a block
 *       ({@code [laserDrill.moduleCost] restore}). Creative mode and the Creative drill need neither.</li>
 *   <li>Each hold of use is one entry of the drill's Undo ({@link #takeBack}): the blocks it put down go again, unless
 *       changed since, and their items come back.</li>
 * </ul>
 * 437b (part 2): the hole highlight ({@link #holes}, {@link #highlight}) runs the same checks without placing; the
 * drill's settings add topsoil only, plants back ({@link #plant}) and flowing water; {@link #STOP} also keeps lava and
 * obsidian's neighbours (a dug-out lava lake the seed copy can't know about).
 * 437c (part 3): Mine ores ({@link Miner}: an ore in the grid whose spot the seed had solid is mined, as the drill digs,
 * and its spot filled in the same step; Undo takes the fill back and leaves the ore mined); the drill's own filler store
 * ({@link #stored}, {@link #collect}); the tier table ({@link #effective}, {@link LaserRestore#radius}) and Original's
 * higher energy ({@link LaserRestore#blockCost}). #438's area job calls {@link #fill} with its own columns, budget and power.
 */
public final class LaserDrillRestore {
    private LaserDrillRestore() {}

    private static final String K = "msg.draconicascension.laser_drill.restore.";

    /**
     * Blocks whose neighbours are never filled: geode shells, whose hollow the seed copy can't know about; 437b lava and
     * obsidian, a lava lake's (lakes are features, not in the copy, so a lake's stone bed would be filled). Packs add.
     */
    public static final TagKey<Block> STOP = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_restore_stop"));

    /** Saved by name, each field optional with its default (a 437a drill reads with every 437b option off). */
    static final Codec<LaserRestore.Settings> SETTINGS_CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.INT.optionalFieldOf("material", LaserRestore.DIRT_STONE).forGetter(LaserRestore.Settings::material),
            Codec.BOOL.optionalFieldOf("topsoil", false).forGetter(LaserRestore.Settings::topsoil),
            Codec.INT.optionalFieldOf("layers", LaserRestore.TOPSOIL_LAYERS).forGetter(LaserRestore.Settings::layers),
            Codec.BOOL.optionalFieldOf("plants", false).forGetter(LaserRestore.Settings::plants),
            Codec.BOOL.optionalFieldOf("trees", false).forGetter(LaserRestore.Settings::trees),
            Codec.BOOL.optionalFieldOf("flowing", false).forGetter(LaserRestore.Settings::flowing),
            Codec.BOOL.optionalFieldOf("mine", false).forGetter(LaserRestore.Settings::mine),
            Codec.BOOL.optionalFieldOf("area", false).forGetter(LaserRestore.Settings::area), // #438
            Codec.BOOL.optionalFieldOf("keep", false).forGetter(LaserRestore.Settings::keep) // #479: Keep fill
    ).apply(b, (m, t, l, pl, tr, f, mi, ar, k) -> new LaserRestore.Settings(m, t, l, pl, tr, f, mi, ar, k).clamped()));
    /** On the wire as {@link LaserRestore.Settings#pack}. */
    static final StreamCodec<RegistryFriendlyByteBuf, LaserRestore.Settings> SETTINGS_STREAM = ByteBufCodecs.VAR_INT.map(
            LaserRestore.Settings::unpack, LaserRestore.Settings::pack).cast();

    /** #438: an area corner, saved as x, y, z. */
    private static final Codec<LaserRestore.Corner> CORNER_CODEC = BlockPos.CODEC.xmap(p -> new LaserRestore.Corner(p.getX(), p.getY(), p.getZ()),
            c -> new BlockPos(c.x(), c.y(), c.z()));
    /** #438: the drill's area restore ({@code laser_drill_restore_area}), saved by name; a field it doesn't know is dropped. */
    static final Codec<LaserRestore.Area> AREA_CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.STRING.fieldOf("dimension").forGetter(LaserRestore.Area::dim),
            CORNER_CODEC.fieldOf("a").forGetter(LaserRestore.Area::a),
            CORNER_CODEC.optionalFieldOf("b").forGetter(a -> java.util.Optional.ofNullable(a.b())),
            Codec.LONG.optionalFieldOf("id", 0L).forGetter(LaserRestore.Area::id),
            Codec.INT.optionalFieldOf("done", 0).forGetter(LaserRestore.Area::done),
            Codec.LONG.listOf().optionalFieldOf("todo", List.of()).forGetter(LaserRestore.Area::todo),
            Codec.INT.optionalFieldOf("column", 0).forGetter(LaserRestore.Area::col),
            Codec.INT.optionalFieldOf("placed", 0).forGetter(LaserRestore.Area::placed),
            Codec.INT.optionalFieldOf("skipped", 0).forGetter(LaserRestore.Area::skipped),
            Codec.INT.optionalFieldOf("status", 0).forGetter(LaserRestore.Area::status),
            Codec.STRING.optionalFieldOf("missing", "").forGetter(LaserRestore.Area::missing)
    ).apply(b, (dim, a, bb, id, done, todo, col, placed, skipped, status, missing) ->
            new LaserRestore.Area(dim, a, bb.orElse(null), id, done, todo, col, placed, skipped, status, missing)));
    /** On the wire as its saved form (small: corners, numbers and at most a few hundred chunk keys). */
    static final StreamCodec<io.netty.buffer.ByteBuf, LaserRestore.Area> AREA_STREAM = ByteBufCodecs.fromCodec(AREA_CODEC);

    /** #438: the drill's area restore: a first corner, or the job that runs; null when none. */
    public static LaserRestore.@Nullable Area area(ItemStack drill) {
        return drill.get(LaserDrills.RESTORE_AREA.get());
    }

    /** The drill's Restore settings (the defaults on a new drill). */
    public static LaserRestore.Settings settings(ItemStack drill) {
        return drill.getOrDefault(LaserDrills.RESTORE.get(), LaserRestore.Settings.DEFAULT).clamped();
    }

    public static void setSettings(ItemStack drill, LaserRestore.Settings s) {
        drill.set(LaserDrills.RESTORE.get(), s.clamped());
    }

    /** 437c: the settings the drill works with, its tier's table applied ({@link LaserRestore#gate}). */
    public static LaserRestore.Settings effective(ItemStack drill) {
        if (!(drill.getItem() instanceof LaserDrillItem d)) return settings(drill);
        return LaserRestore.gate(settings(drill), d.tier, d.everything);
    }

    // ------------------------------------------------------------------ 437c: the filler store

    /** The drill's Restore store as saved ({@code laser_drill_restore_store}); fields of an old save it doesn't know are dropped. */
    static final Codec<LaserRestore.Store> STORE_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(LaserRestore.Store::new,
            LaserRestore.Store::counts);
    static final StreamCodec<RegistryFriendlyByteBuf, LaserRestore.Store> STORE_STREAM = ByteBufCodecs.<RegistryFriendlyByteBuf, String, Integer,
            Map<String, Integer>>map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT, LaserRestore.STORE_ITEMS.size()).map(LaserRestore.Store::new, st -> new HashMap<>(st.counts()));

    /** The drill's Restore store (empty on a new drill). */
    public static LaserRestore.Store store(ItemStack drill) {
        return drill.getOrDefault(LaserDrills.RESTORE_STORE.get(), LaserRestore.Store.EMPTY);
    }

    public static void setStore(ItemStack drill, LaserRestore.Store st) {
        if (st.total() == 0) drill.remove(LaserDrills.RESTORE_STORE.get());
        else drill.set(LaserDrills.RESTORE_STORE.get(), st);
    }

    /**
     * #479: does the drill keep the fill it digs: a Restore module is fitted (on or off; the beam only digs while it is
     * off, or for Mine ores) and Keep fill is on. Off by default, so a drill digs as before unless the player asks.
     */
    public static boolean keepsFill(ItemStack drill) {
        return LaserModules.fitted(drill).restore() && effective(drill).keep();
    }

    /**
     * 437c: moves the dirt and stone among {@code drops} into the drill's store, up to {@code cap} blocks in all (the
     * stacks shrink; the rest goes where drops go). Returns how many went in. #479: the surface blocks too
     * ({@link LaserRestore#STORE_ITEMS}); the caller asks {@link #keepsFill} first.
     */
    public static int collect(ItemStack drill, List<ItemStack> drops, int cap) {
        LaserRestore.Store st = store(drill);
        int in = 0;
        for (ItemStack d : drops) {
            if (d.isEmpty() || !d.isComponentsPatchEmpty()) continue; // plain blocks only (no renamed or tagged stacks)
            String id = BuiltInRegistries.ITEM.getKey(d.getItem()).toString();
            if (!LaserRestore.storable(id)) continue;
            int n = Math.min(d.getCount(), st.room(cap));
            if (n <= 0) break;
            st = st.plus(id, n);
            d.shrink(n);
            in += n;
        }
        if (in > 0) setStore(drill, st);
        return in;
    }

    /**
     * 437c: the drill's store first, then {@code then} (the inventory): each item asked for, best first, is taken from
     * the store if it has one, else from {@code then}. An item given back goes back where it came from.
     */
    public static Filler stored(ItemStack drill, Filler then) {
        return new Filler() {
            private boolean fromStore;

            @Override
            public @Nullable Item take(List<Item> items) {
                LaserRestore.Store st = store(drill);
                for (Item item : items) {
                    LaserRestore.Store less = st.minusOne(BuiltInRegistries.ITEM.getKey(item).toString());
                    if (less != null) {
                        setStore(drill, less);
                        fromStore = true;
                        return item;
                    }
                }
                fromStore = false;
                return then.take(items);
            }

            @Override
            public void giveBack(Item item) {
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                if (fromStore && LaserRestore.storable(id)) setStore(drill, store(drill).plus(id, 1));
                else then.giveBack(item);
            }

            @Override
            public @Nullable String lastVault() {
                return fromStore ? null : then.lastVault();
            }

            @Override
            public LaserDrillLink.@Nullable Status vaultStatus() {
                return then.vaultStatus();
            }
        };
    }

    // ------------------------------------------------------------------ #476: filler from the linked Rift Vault

    /**
     * #476: where Restore takes its blocks, in order: the drill's store, the inventory, then the linked Rift Vault
     * ({@link #linked}). The Vault comes last: the player's own blocks go first, and the Vault (maybe a team's) only
     * makes up what they lack, as the dig Undo takes from the inventory before the link.
     */
    static Filler supply(ServerPlayer p, ItemStack drill, int tier) {
        return stored(drill, linked(p, drill, tier, inventory(p)));
    }

    /**
     * #476: {@code before} (the inventory) first, then the drill's linked Rift Vault when Restore may use it
     * ({@link LaserDrillLink#restoreVault}: Rift Link on, Chest on; then the drops' reach and the channel's scope). Only
     * plain items come out of the Vault. An item given back goes back where it came from. No Vault link: {@code before}.
     */
    static Filler linked(ServerPlayer p, ItemStack drill, int tier, Filler before) {
        LaserDrillLink.Link link = LaserDrillLink.restoreVault(drill);
        return link == null ? before : new Vaulted(p, tier, link, before);
    }

    /** #476: the inventory, then the linked Vault; the Vault is looked up once, the first time the inventory lacks an item. */
    static final class Vaulted implements Filler {
        private final ServerPlayer p;
        private final int tier;
        private final LaserDrillLink.Link link;
        private final Filler before;
        private @Nullable ResourceHandler<ItemResource> vault;
        private LaserDrillLink.@Nullable Status status;
        private boolean fromVault;

        Vaulted(ServerPlayer p, int tier, LaserDrillLink.Link link, Filler before) {
            this.p = p;
            this.tier = tier;
            this.link = link;
            this.before = before;
        }

        @Override
        public @Nullable Item take(List<Item> items) {
            fromVault = false;
            Item got = before.take(items);
            if (got != null) return got;
            if (status == null) {
                LaserDrillLink.Target t = LaserDrillLink.target(p, tier, link);
                vault = t.handler();
                status = t.status();
            }
            if (vault == null) return null;
            for (Item item : items) {
                try (Transaction tx = Transaction.openRoot()) {
                    if (vault.extract(ItemResource.of(new ItemStack(item)), 1, tx) == 1) {
                        tx.commit();
                        fromVault = true;
                        return item;
                    }
                }
            }
            return null;
        }

        @Override
        public void giveBack(Item item) {
            if (fromVault && vault != null && ResourceHandlerUtil.insertStacking(vault, ItemResource.of(new ItemStack(item)), 1, null) == 1) return;
            before.giveBack(item);
        }

        @Override
        public @Nullable String lastVault() {
            return fromVault ? link.vault() : null;
        }

        @Override
        public LaserDrillLink.@Nullable Status vaultStatus() {
            return status;
        }
    }

    /**
     * #478: what the fill's supply ({@link #supply}) holds of {@code items}, without taking anything: the drill's store,
     * the inventory (any stack of the item, as {@link #inventory} takes), and the linked Rift Vault when Restore may use
     * it now ({@link LaserDrillLink#restoreVault}, then reach and access as {@link Vaulted}; plain items only). Null for
     * free (Creative mode, the Creative drill). Only the few items the spots can use are counted.
     */
    static RestorePlan.@Nullable Supply supplyOf(ServerPlayer p, ItemStack drill, LaserDrillItem item, java.util.Set<String> items) {
        if (p.getAbilities().instabuild || item.everything) return null;
        LaserRestore.Store st = store(drill);
        Map<String, Integer> store = new HashMap<>(), inv = new HashMap<>();
        Map<Item, String> wanted = new HashMap<>();
        for (String id : items) {
            if (st.count(id) > 0) store.put(id, st.count(id));
            Identifier rl = Identifier.tryParse(id);
            if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) wanted.put(BuiltInRegistries.ITEM.getValue(rl), id);
        }
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            String id = s.isEmpty() ? null : wanted.get(s.getItem());
            if (id != null) inv.merge(id, s.getCount(), Integer::sum);
        }
        Map<String, Integer> vault = null;
        LaserDrillLink.Link link = LaserDrillLink.restoreVault(drill);
        if (link != null && !wanted.isEmpty()) {
            ResourceHandler<ItemResource> h = LaserDrillLink.target(p, item.tier, link).handler();
            if (h != null) {
                vault = new HashMap<>();
                for (int i = 0; i < h.size(); i++) {
                    ItemResource r = h.getResource(i);
                    if (r.isEmpty() || !r.isComponentsPatchEmpty()) continue;
                    String id = wanted.get(r.getItem());
                    if (id != null) vault.merge(id, (int) Math.min(Integer.MAX_VALUE, h.getAmountAsLong(i)), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
                }
            }
        }
        return new RestorePlan.Supply(store, inv, vault);
    }

    /** #478: the plan of a dry fill: {@code spots} against what the player has now ({@link #supplyOf}). */
    static RestorePlan.Result plan(ServerPlayer p, ItemStack drill, LaserDrillItem item, RestorePlan.Spots spots) {
        if (spots.total() == 0) return RestorePlan.Result.EMPTY;
        return RestorePlan.plan(spots, supplyOf(p, drill, item, spots.items()));
    }

    // ------------------------------------------------------------------ #467: take the store out

    /** #467: how a Take out went: refused (no drill in that hand), the store empty, all out, part out, nothing fit. */
    public enum TakeOut { REFUSED, EMPTY, ALL, PART, FULL }

    /** #467: blocks moved to the inventory and blocks still in the store. */
    public record Took(int moved, int kept) {}

    /**
     * #467: moves the drill's store into {@code slots} (the inventory's main slots): onto plain stacks of the same item
     * first, then into empty slots. What doesn't fit stays in the store, so nothing is lost or made twice.
     */
    public static Took takeOut(ItemStack drill, List<ItemStack> slots) {
        LaserRestore.Store st = store(drill);
        Map<String, Integer> left = new java.util.LinkedHashMap<>(st.counts());
        int moved = 0;
        for (var e : st.counts().entrySet()) {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()));
            int put = put(slots, item, e.getValue());
            left.put(e.getKey(), e.getValue() - put);
            moved += put;
        }
        LaserRestore.Store rest = new LaserRestore.Store(left);
        if (moved > 0) setStore(drill, rest);
        return new Took(moved, rest.total());
    }

    /** Puts up to {@code n} {@code item} into {@code slots}; returns how many went in. */
    private static int put(List<ItemStack> slots, Item item, int n) {
        int put = 0;
        for (ItemStack s : slots) {
            if (put >= n) return put;
            if (s.is(item) && s.isComponentsPatchEmpty() && s.getCount() < s.getMaxStackSize()) {
                int k = Math.min(n - put, s.getMaxStackSize() - s.getCount());
                s.grow(k);
                put += k;
            }
        }
        int max = new ItemStack(item).getMaxStackSize();
        for (int i = 0; i < slots.size() && put < n; i++) {
            if (!slots.get(i).isEmpty()) continue;
            int k = Math.min(n - put, max);
            slots.set(i, new ItemStack(item, k));
            put += k;
        }
        return put;
    }

    /**
     * #467, the server half of {@link LaserDrillNet.TakeOut}: the store of the drill in {@code hand} (0 main, 1 off)
     * into the player's inventory; the rest stays in the store. Allowed while an area job runs: the job then takes
     * its blocks from the inventory. Says in chat how it went.
     */
    public static TakeOut takeOut(ServerPlayer p, int hand) {
        if (hand < 0 || hand > 1) return TakeOut.REFUSED;
        ItemStack stack = p.getItemInHand(hand == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND);
        if (!(stack.getItem() instanceof LaserDrillItem)) return TakeOut.REFUSED;
        if (store(stack).total() == 0) {
            Feedback.bar(p, Feedback.Kind.NOTICE, K + "take_out.empty");
            return TakeOut.EMPTY;
        }
        Took t = takeOut(stack, p.getInventory().getNonEquipmentItems());
        p.getInventory().setChanged();
        var name = Feedback.from("laser_drill");
        if (t.moved() == 0) {
            Feedback.chat(p, name, Feedback.Kind.FAIL, K + "take_out.full", dev.restjack.draconicascension.ui.NumberFormat.full(t.kept()));
            return TakeOut.FULL;
        }
        if (t.kept() > 0) {
            Feedback.chat(p, name, Feedback.Kind.NOTICE, K + "take_out.part", dev.restjack.draconicascension.ui.NumberFormat.full(t.moved()),
                    dev.restjack.draconicascension.ui.NumberFormat.full(t.kept()));
            return TakeOut.PART;
        }
        Feedback.chat(p, name, Feedback.Kind.DONE, K + "take_out.all", dev.restjack.draconicascension.ui.NumberFormat.full(t.moved()));
        return TakeOut.ALL;
    }

    /**
     * One block put down, for the undo: what went down, the item it took (null: none, in creative) and #476 the Rift
     * Vault channel the item came from (null: the store or the inventory; Undo gives those to the inventory).
     */
    public record Placed(BlockState state, @Nullable Item item, @Nullable String vault) {
        public Placed(BlockState state, @Nullable Item item) {
            this(state, item, null);
        }

        /** #476: how many of {@code put} took their item from a Rift Vault. */
        static int fromVault(List<Placed> put) {
            int n = 0;
            for (Placed q : put) if (q.vault() != null) n++;
            return n;
        }
    }

    /**
     * What one tick did: blocks {@code placed}; spots skipped for want of an item ({@code missing}, the first such
     * item {@code missingItem}); spots whose chunk is {@code waiting} for its copy, does not match the seed
     * ({@code mismatch}) or is not sure ({@code unsure}); {@code guarded} and {@code blocked} (claims) spots;
     * {@code noPower}: it stopped for energy; {@code unsupported}: the seed can't be asked in this world.
     */
    public record Done(int placed, int missing, @Nullable Item missingItem, int waiting, int mismatch, int unsure, int guarded, int blocked,
                       boolean noPower, boolean unsupported, int plants, int mined) {
        public static final Done NONE = new Done(0, 0, null, 0, 0, 0, 0, 0, false, false, 0, 0);

        /** 437a's: no plants. */
        public Done(int placed, int missing, @Nullable Item missingItem, int waiting, int mismatch, int unsure, int guarded, int blocked,
                    boolean noPower, boolean unsupported) {
            this(placed, missing, missingItem, waiting, mismatch, unsure, guarded, blocked, noPower, unsupported, 0, 0);
        }
    }

    /** Where the items come from: 437c the Restore store, then the inventory; #476 then the linked Rift Vault. */
    public interface Filler {
        /** Takes one of the first of {@code items} there is; null when there is none of any. */
        @Nullable Item take(List<Item> items);

        /** An item taken for a block that could not go down. */
        void giveBack(Item item);

        /**
         * #527 (the Crystal Quarry): the block {@code item} goes down as when it is none of the spot's own ways (the
         * filler gave another item in its place); {@code wanted} is the spot's first way's block. Null: that block.
         */
        default @Nullable BlockState standIn(Item item, BlockState wanted) {
            return null;
        }

        /** #476: the Rift Vault channel the last item taken came from; null: not a Vault. */
        default @Nullable String lastVault() {
            return null;
        }

        /** #476: how the linked Vault answered when it was asked (SENT: usable); null: no Vault link, or not asked. */
        default LaserDrillLink.@Nullable Status vaultStatus() {
            return null;
        }
    }

    /** Creative: every item there, none taken. */
    static final Filler FREE = new Filler() {
        @Override
        public @Nullable Item take(List<Item> items) {
            return items.isEmpty() ? Items.AIR : items.getFirst();
        }

        @Override
        public void giveBack(Item item) {}
    };

    /** The player's inventory (not armour or the off-hand's equipment slots). */
    static Filler inventory(ServerPlayer p) {
        return new Filler() {
            @Override
            public @Nullable Item take(List<Item> items) {
                for (Item item : items)
                    for (ItemStack st : p.getInventory().getNonEquipmentItems())
                        if (!st.isEmpty() && st.is(item)) {
                            st.shrink(1);
                            p.getInventory().setChanged();
                            return item;
                        }
                return null;
            }

            @Override
            public void giveBack(Item item) {
                p.getInventory().placeItemBackInInventory(new ItemStack(item));
            }
        };
    }

    /** The energy a block: can it be paid now, and pay it (after the block went down). */
    public interface Power {
        boolean can();

        void pay();
    }

    /**
     * 437c, Mine ores: breaks an ore as the drill digs (the player breaking it: claims, the break event; its drops go
     * where the drill's drops go) and pays the dig's energy. {@link #can}: is there energy for one more.
     */
    public interface Miner {
        boolean can();

        /** Breaks the ore at {@code pos}; false when it may not (claims, not mineable): it stays. */
        boolean mine(BlockPos pos, BlockState state);
    }

    static final Power NO_COST = new Power() {
        @Override
        public boolean can() {
            return true;
        }

        @Override
        public void pay() {}
    };

    /** Where the copies come from for this player: a GameTest's, else the level's own. */
    static SeedTerrain.Source source(ServerLevel level, LaserDrills.State s) {
        return s.restoreSource != null ? s.restoreSource : SeedTerrain.of(level);
    }

    // ------------------------------------------------------------------ one tick

    /**
     * One tick of restoring at the aim (drillTick's hand-off): the columns of the grid ({@code radius}) around the spot
     * in front of the hit face, from a little under it to {@link LaserRestore#UP} over it, within the beam's
     * {@code range}; at most {@link LaserRestore#perTick} blocks; {@code each} energy a block from the drill.
     */
    static Done tick(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrillItem drill, LaserDrills.State s, BlockHitResult hit, int radius,
                     int range, boolean free, long eachBlock, @Nullable Miner miner) {
        SeedTerrain.Source src = source(level, s);
        if (!src.supported()) {
            Done d = new Done(0, 0, null, 0, 0, 0, 0, 0, false, true);
            tell(level, p, s, d, 0, null);
            return s.lastRestore = d;
        }
        LaserRestore.Settings set = effective(stack); // 437c: the tier table
        radius = LaserRestore.radius(radius, drill.tier, drill.everything);
        BlockPos c = centre(hit, set);
        int[] win = LaserRestore.window(c.getY(), radius, level.getMinY(), level.getMaxY());
        // 437c: the drill's store first, then the inventory; #476 then the linked Vault. Original costs more energy
        Filler filler = free ? FREE : supply(p, stack, drill.tier);
        long each = LaserRestore.blockCost(eachBlock, set.material(), LaserDrillConfig.restoreOriginalPercent());
        Power power = free || each <= 0 ? NO_COST : new Power() {
            @Override
            public boolean can() {
                return drill.getEnergyStored(stack) >= each;
            }

            @Override
            public void pay() {
                drill.extractEnergy(p, stack, each);
            }
        };
        List<BlockPos> at = new ArrayList<>();
        List<Placed> put = new ArrayList<>();
        Done d = run(level, p, s, src, LaserRestore.columns(c.getX(), c.getZ(), radius), win[0], win[1], set, filler, power,
                LaserRestore.perTick(radius), p.getEyePosition(), range + 1.0, at, put, null, set.mine() ? miner : null, null);
        record(level, s, at, put);
        tell(level, p, s, d, Placed.fromVault(put), filler.vaultStatus());
        return s.lastRestore = d;
    }

    /**
     * Fills what the rule allows among {@code columns} (block x, z) from {@code yLow} to {@code yHigh}, lowest first,
     * at most {@code budget} blocks; spots farther than {@code reach} from {@code eye} are left (no eye: no limit).
     * Each placed block goes into {@code at} and {@code put}. GameTests call it with their own source. Only the
     * material; every 437b option off.
     */
    public static Done fill(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow, int yHigh,
                            int material, Filler filler, Power power, int budget, @Nullable Vec3 eye, double reach, List<BlockPos> at, List<Placed> put) {
        return fill(level, p, s, src, columns, yLow, yHigh, new LaserRestore.Settings(material), filler, power, budget, eye, reach, at, put);
    }

    /**
     * 437c: the spot a restore's grid is around: in front of the hit face (the hole), or with Mine ores on the aimed
     * block itself (the ores are in the ground the beam hits).
     */
    static BlockPos centre(BlockHitResult hit, LaserRestore.Settings set) {
        return set.mine() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
    }

    /** As above, with the drill's Restore settings (437b: topsoil only, plants back, flowing water). */
    public static Done fill(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow, int yHigh,
                            LaserRestore.Settings set, Filler filler, Power power, int budget, @Nullable Vec3 eye, double reach, List<BlockPos> at,
                            List<Placed> put) {
        return run(level, p, s, src, columns, yLow, yHigh, set.clamped(), filler, power, budget, eye, reach, at, put, null, null, null);
    }

    /** 437c: as above, with Mine ores: {@code miner} breaks each ore (where {@code set.mine()}) before its spot is filled. */
    public static Done fill(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow, int yHigh,
                            LaserRestore.Settings set, Filler filler, Power power, int budget, @Nullable Vec3 eye, double reach, List<BlockPos> at,
                            List<Placed> put, @Nullable Miner miner) {
        LaserRestore.Settings c = set.clamped();
        return run(level, p, s, src, columns, yLow, yHigh, c, filler, power, budget, eye, reach, at, put, null, c.mine() ? miner : null, null);
    }

    /**
     * 437b, the hole highlight: the spots a fill would put a block in now among {@code columns} (the same rules and
     * guards, the seed check included), at most {@code max}, without placing, paying or taking anything. Items and
     * energy are not asked: a spot shows while the player has none.
     */
    public static List<BlockPos> holes(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow,
                                       int yHigh, LaserRestore.Settings set, int max, @Nullable Vec3 eye, double reach) {
        List<BlockPos> out = new ArrayList<>();
        run(level, p, s, src, columns, yLow, yHigh, set.clamped(), FREE, NO_COST, max, eye, reach, new ArrayList<>(), new ArrayList<>(), out, null, null);
        return out;
    }

    /** #478: a dry fill: the spots to show, every spot's kind, and what the run met (waiting copies, not sure...). */
    public record Preview(List<BlockPos> shown, RestorePlan.Spots spots, Done done) {}

    /**
     * #478: what a fill would do among {@code columns}, without placing, paying or taking anything: the spots to show
     * (at most {@code max}, as {@link #holes}) and every spot's kind, the whole grid ({@link RestorePlan.Spots}: the ways
     * to fill it, from the same {@link #options} the fill takes them from). The same rules and guards as the fill, the
     * seed check included; items and energy are not asked here ({@link #plan} counts the items).
     */
    public static Preview preview(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow,
                                  int yHigh, LaserRestore.Settings set, int max, @Nullable Vec3 eye, double reach) {
        List<BlockPos> out = new ArrayList<>();
        RestorePlan.Spots spots = new RestorePlan.Spots();
        Done d = dry(level, p, s, src, columns, yLow, yHigh, set.clamped(), max, eye, reach, out, spots);
        return new Preview(out, spots, d);
    }

    /** #489: {@link #preview}'s dry run into {@code shown} and {@code spots} (a grid count adds to them layer by layer). */
    private static Done dry(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow, int yHigh,
                            LaserRestore.Settings set, int max, @Nullable Vec3 eye, double reach, List<BlockPos> shown, RestorePlan.Spots spots) {
        return run(level, p, s, src, columns, yLow, yHigh, set, FREE, NO_COST, max, eye, reach, new ArrayList<>(), new ArrayList<>(), shown, null, spots);
    }

    /** #478: a spot's ways to fill it as item and block ids, best first (the order the fill takes the items in). */
    static RestorePlan.Spot spot(List<Option> options) {
        List<String> items = new ArrayList<>(options.size()), blocks = new ArrayList<>(options.size());
        for (Option o : options) {
            items.add(BuiltInRegistries.ITEM.getKey(o.item()).toString());
            blocks.add(BuiltInRegistries.BLOCK.getKey(o.state().getBlock()).toString());
        }
        return new RestorePlan.Spot(items, blocks);
    }

    /** What a spot holds now, for {@link LaserRestore#fills}: air, flowing fluid (no source), another fluid, a block. */
    static LaserRestore.Now now(BlockState now) {
        if (now.isAir()) return LaserRestore.Now.AIR;
        if (now.getFluidState().isEmpty()) return LaserRestore.Now.BLOCK;
        return now.getBlock() instanceof LiquidBlock && !now.getFluidState().isSource() ? LaserRestore.Now.FLOWING : LaserRestore.Now.FLUID;
    }

    /**
     * The fill, or with {@code dry} the highlight: every spot that would get a block goes into {@code dry}, nothing is
     * placed. 437c: with {@code set.mine()} an ore (now) whose spot passes every check is a spot too: {@code miner}
     * breaks it, then it is filled (the highlight lists it); without a miner ores are left.
     */
    private static Done run(ServerLevel level, ServerPlayer p, LaserDrills.State s, SeedTerrain.Source src, List<int[]> columns, int yLow, int yHigh,
                            LaserRestore.Settings set, Filler filler, Power power, int budget, @Nullable Vec3 eye, double reach, List<BlockPos> at,
                            List<Placed> put, @Nullable List<BlockPos> dry, @Nullable Miner miner, RestorePlan.@Nullable Spots plan) {
        int placed = 0, missing = 0, waiting = 0, mismatch = 0, unsure = 0, guarded = 0, blocked = 0, plants = 0, mined = 0;
        boolean mining = set.mine() && (miner != null || dry != null);
        Item missingItem = null;
        boolean noPower = false;
        s.restoreGuards.clear();
        s.restoreStop.clear();
        // #489: each chunk's copy and verdict asked once a run (no boxed key a spot)
        Long2ObjectOpenHashMap<ChunkSeed> chunks = new Long2ObjectOpenHashMap<>();
        // #489: a dry run counts its spots by kind here (the same Spot object for the same seed block and rule), then
        // adds them to the plan once, in the order first met
        List<RestorePlan.Spot> kinds = plan == null ? null : new ArrayList<>();
        it.unimi.dsi.fastutil.ints.IntArrayList kindCounts = plan == null ? null : new it.unimi.dsi.fastutil.ints.IntArrayList();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        AABB body = p.getBoundingBox();
        double reach2 = reach * reach;
        spots:
        for (int y = yLow; y <= yHigh; y++) {
            for (int[] col : columns) {
                q.set(col[0], y, col[1]);
                if (eye != null) { // #489: the distance to the spot's centre, without a Vec3 a spot
                    double dx = col[0] + 0.5 - eye.x, dy = y + 0.5 - eye.y, dz = col[1] + 0.5 - eye.z;
                    if (dx * dx + dy * dy + dz * dz > reach2) continue;
                }
                if (!level.isLoaded(q)) continue;
                BlockState nowState = level.getBlockState(q);
                LaserRestore.Now nowKind = now(nowState);
                // 437c: Mine ores: an ore counts as a spot to fill once it is mined
                boolean ore = mining && nowKind == LaserRestore.Now.BLOCK && seedOre(nowState);
                // the core rule's first half: empty now (cheapest first); 437b: or flowing water with the option on
                if (nowKind != LaserRestore.Now.AIR && !(set.flowing() && nowKind == LaserRestore.Now.FLOWING) && !ore) continue;
                int cx = col[0] >> 4, cz = col[1] >> 4;
                long ck = ChunkPos.pack(cx, cz);
                ChunkSeed cs = chunks.get(ck);
                if (cs == null) {
                    SeedTerrain.Copy c0 = src.copy(cx, cz);
                    boolean failed = c0 == null && src.failed(cx, cz);
                    cs = new ChunkSeed(c0, failed, c0 == null ? null : src.verdict(level, cx, cz));
                    chunks.put(ck, cs);
                }
                SeedTerrain.Copy copy = cs.copy();
                if (cs.failed()) {
                    unsure++;
                    continue;
                }
                LaserRestore.Verdict v = cs.verdict();
                if (copy == null || v == null) {
                    waiting++; // the copies are being made: asked again next tick
                    continue;
                }
                if (v == LaserRestore.Verdict.MISMATCH) {
                    mismatch++;
                    continue;
                }
                if (v != LaserRestore.Verdict.OK) {
                    unsure++;
                    continue;
                }
                BlockState seed = copy.at(col[0], y, col[1]);
                LaserRestore.Seed kind = seed.isAir() || !seed.getFluidState().isEmpty() ? LaserRestore.Seed.OPEN : LaserRestore.Seed.SOLID;
                if (!LaserRestore.fills(ore ? LaserRestore.Now.AIR : nowKind, kind, false, set.flowing())) continue;
                SeedInfo info = SeedInfo.of(seed.getBlock()); // #489: the id's rules worked out once a block
                if (info.neverBack()) continue; // #481: bedrock (the Nether's roof) is never put back
                // #481: under a roof (the Nether) the depth counts from the top of the spot's own solid run, not the roof
                int depth = copy.ceiling() ? LaserRestore.depthUnder(yy -> solid(copy.at(col[0], yy, col[1])), y, LaserRestore.DEPTH_CAP)
                        : copy.top(col[0], col[1]) - y;
                if (!LaserRestore.inTopsoil(set.topsoil(), set.layers(), depth)) continue; // 437b: topsoil only
                if (guarded(level, s, q) || dry == null && body.intersects(new AABB(q))) {
                    guarded++;
                    continue;
                }
                BlockPos pos = q.immutable();
                // #477: the biome's surface (sand, red sand, snow...) in Dirt and stone; a superflat world (#472) keeps the old rule
                boolean biomeSurface = !(copy instanceof FlatTerrain.Copy);
                boolean seedSurface = biomeSurface && info.surface();
                // #481: bare stone (a peak, stone under gravel or snow) comes back as stone, not grass and dirt
                boolean bareStone = biomeSurface && info.stoneKind() && !SeedInfo.of(copy.at(col[0], y + depth, col[1]).getBlock()).soil();
                LaserRestore.Put what = LaserRestore.put(set.material(), seed.is(Blocks.GRASS_BLOCK), seedSurface, bareStone, seedOre(seed), depth);
                Ways ways = ways(what, seed); // #489: worked out once a seed block and rule
                List<Option> options = ways.options();
                if (options.isEmpty()) {
                    missing++;
                    continue;
                }
                if (dry != null) {
                    // #478: with a plan the whole grid is counted, and only the first budget spots are shown
                    if (dry.size() < budget) dry.add(pos);
                    if (plan != null) {
                        int i = 0;
                        while (i < kinds.size() && kinds.get(i) != ways.spot()) i++;
                        if (i == kinds.size()) {
                            kinds.add(ways.spot());
                            kindCounts.add(1);
                        } else kindCounts.set(i, kindCounts.getInt(i) + 1);
                    } else if (dry.size() >= budget) break spots;
                    continue;
                }
                if (!power.can() || ore && !miner.can()) {
                    noPower = true;
                    break spots;
                }
                Item item = filler.take(items(options));
                if (item == null) {
                    missing++; // 437c: an ore is mined only when its spot can be filled
                    if (missingItem == null) missingItem = options.getFirst().item();
                    continue;
                }
                if (ore) { // 437c: mine it, then fill the spot it leaves
                    if (!miner.mine(pos, nowState) || !level.getBlockState(pos).isAir()) {
                        filler.giveBack(item);
                        blocked++;
                        continue;
                    }
                    mined++;
                }
                BlockState state = stateFor(options, item, filler);
                if (state.getBlock() instanceof FallingBlock && fallsFrom(level, pos)
                        || !level.isUnobstructed(state, pos, CollisionContext.empty())) {
                    filler.giveBack(item);
                    guarded++;
                    continue;
                }
                if (!LaserDrillWorld.place(level, p, pos, state)) {
                    filler.giveBack(item);
                    blocked++;
                    continue;
                }
                power.pay();
                placed++;
                if (state.is(STOP)) s.restoreStop.clear(); // #489: a stop block put down (Original): its section asked again
                at.add(pos);
                put.add(new Placed(state, filler == FREE ? null : item, filler == FREE ? null : filler.lastVault()));
                // 437b: plants back on a restored grass top, where the seed has open ground over it (with its grass, so
                // the budget may go one over: the spot is not empty next tick)
                // #477: in a snowy biome a restored grass top gets a snow layer (energy only), and no plant
                boolean snowy = biomeSurface && depth == 0 && state.is(Blocks.GRASS_BLOCK)
                        && LaserRestore.snowCap(set.material(), true, coldEnough(level, copy, pos.above()));
                if (snowy && power.can()) {
                    Placed snow = snow(level, p, s, pos.above(), copy);
                    if (snow != null) {
                        power.pay();
                        placed++;
                        at.add(pos.above());
                        put.add(snow);
                    }
                } else if (!snowy && set.plants() && depth == 0 && state.is(Blocks.GRASS_BLOCK) && power.can()) {
                    Placed plant = plant(level, p, s, pos.above(), copy, set, filler);
                    if (plant != null) {
                        power.pay();
                        placed++;
                        plants++;
                        at.add(pos.above());
                        put.add(plant);
                    }
                }
                if (placed >= budget) break spots;
            }
        }
        if (plan != null) for (int i = 0; i < kinds.size(); i++) plan.add(kinds.get(i), kindCounts.getInt(i));
        return new Done(placed, missing, missingItem, waiting, mismatch, unsure, guarded, blocked, noPower, false, plants, mined);
    }

    /** #489: a chunk's seed copy, whether making it failed, and its verdict, asked once a run. */
    private record ChunkSeed(SeedTerrain.@Nullable Copy copy, boolean failed, LaserRestore.@Nullable Verdict verdict) {}

    /**
     * #489: what the fill's rules need of a seed block's id, worked out once a block instead of building its id string
     * at every spot: never put back (bedrock), a biome surface block, one of the plain stones, a soil, a raw ore block.
     */
    record SeedInfo(boolean neverBack, boolean surface, boolean stoneKind, boolean soil, boolean rawBlock) {
        private static final Map<Block, SeedInfo> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

        static SeedInfo of(Block b) {
            SeedInfo i = CACHE.get(b);
            if (i != null) return i;
            Identifier key = BuiltInRegistries.BLOCK.getKey(b);
            String id = key.toString(), path = key.getPath();
            i = new SeedInfo(LaserRestore.neverBack(id), LaserRestore.surface(id), LaserRestore.stoneKind(id), LaserRestore.soil(id),
                    path.startsWith("raw_") && path.endsWith("_block"));
            CACHE.put(b, i);
            return i;
        }
    }

    /** #489: a spot's ways to fill it ({@link #options}) and their {@link RestorePlan.Spot} (null when there is none). */
    record Ways(List<Option> options, RestorePlan.@Nullable Spot spot) {}

    /** #489: {@link #options} and {@link #spot} by seed block state and rule, worked out once each. */
    private static final Map<BlockState, Ways[]> WAYS = new java.util.concurrent.ConcurrentHashMap<>();

    static Ways ways(LaserRestore.Put what, BlockState seed) {
        Ways[] byPut = WAYS.get(seed);
        if (byPut == null) {
            if (WAYS.size() > 4096) WAYS.clear(); // a bound, never reached by plain terrain
            byPut = new Ways[LaserRestore.Put.values().length];
            WAYS.put(seed, byPut);
        }
        Ways w = byPut[what.ordinal()];
        if (w == null) {
            List<Option> options = List.copyOf(options(what, seed));
            w = new Ways(options, options.isEmpty() ? null : spot(options));
            byPut[what.ordinal()] = w;
        }
        return w;
    }

    // ------------------------------------------------------------------ 437b: the hole highlight

    /** How often (ticks) the highlight is worked out again while the drill is held, and the most spots it sends. */
    public static final int HOLE_TICKS = 10, HOLE_MAX = 1024;

    /**
     * One held tick of the hole highlight: every {@link #HOLE_TICKS} ticks the spots the drill would fill where the
     * player aims ({@link LaserDrillItem#restoreHoles}) go to the player's client, which draws them faintly
     * ({@code RestoreHoleMarks}); an empty list once, when there are none any more. Real players only.
     * <p>
     * #478: the same dry fill counts every spot of the grid, and the plan ({@link #plan}: blocks by kind, what the
     * player has) goes along ({@link LaserDrillNet.Plan}) for the strip's Restore tab. In Area mode the marked box is
     * counted instead, a few columns a tick ({@link #areaCount}). Nothing of this runs while Restore is off.
     * <p>
     * #486: in Area mode a use marks box corners, not the hand grid, so the grid's dry run is not done and no hole is
     * sent (one empty list clears what was shown); the box outline ({@code RestoreAreaMarks}) is the only mark there.
     * <p>
     * #489: the grid's dry run is a count spread over a few ticks ({@link #stepGrid}), started when the aim's grid
     * changes or {@link #HOLE_TICKS} after the last one; its holes and plan go out when it is done.
     */
    static void highlight(ServerLevel level, ServerPlayer p, ItemStack stack, int tier, LaserDrills.State s) {
        if (p instanceof FakePlayer || p.connection == null || !p.connection.hasChannel(LaserDrillNet.Holes.TYPE)) return;
        highlight(level, p, stack, tier, s, p.connection.hasChannel(LaserDrillNet.Plan.TYPE), q -> PacketDistributor.sendToPlayer(p, q));
    }

    /**
     * #486: the work of {@link #highlight}, with the packets handed to {@code send} ({@code plans}: the client takes
     * {@link LaserDrillNet.Plan}). GameTests call it with a fake player to see what would be sent, and to time it.
     */
    static void highlight(ServerLevel level, ServerPlayer p, ItemStack stack, int tier, LaserDrills.State s, boolean plans,
                          java.util.function.Consumer<net.minecraft.network.protocol.common.custom.CustomPacketPayload> send) {
        long now = level.getGameTime();
        if (plans && s.areaCount != null) stepAreaCount(level, p, stack, s, s.areaCount, now); // #478: a share of the box a tick
        boolean area = LaserRestoreArea.on(stack);
        if (!area) stepGrid(level, p, stack, tier, s, plans, send, now); // #489: the hand grid, a share a tick
        else s.gridCount = null;
        if (s.holesAt != Long.MIN_VALUE && now - s.holesAt < HOLE_TICKS && now >= s.holesAt) return;
        s.holesAt = now;
        if (area) { // #486: no hand grid in Area mode: what was shown clears once
            s.gridAim = null;
            sendGrid(p, stack, s, plans, send, List.of(), null);
        }
        if (!plans || !(stack.getItem() instanceof LaserDrillItem item)) return;
        // #478: the area box's count
        s.areaCount = areaCount(level, p, stack, item, s, now);
        if (s.areaCount != null) {
            RestorePlan.AreaCount c = s.areaCount;
            send.accept(new LaserDrillNet.Plan(true, c.percent(), plan(p, stack, item, c.spots)));
            s.areaPlanSent = true;
        } else if (s.areaPlanSent) {
            send.accept(new LaserDrillNet.Plan(true, 100, RestorePlan.Result.EMPTY));
            s.areaPlanSent = false;
        }
    }

    /** #489: the grid a held drill's Restore preview counts: where, how big, how high, with which settings, from where. */
    public record GridAim(BlockPos centre, int radius, int yLow, int yHigh, LaserRestore.Settings set, Vec3 eye, double reach) {
        /** The grid's columns, nearest the centre first (as the fill takes them). */
        public List<int[]> columns() {
            return LaserRestore.columns(centre.getX(), centre.getZ(), radius);
        }

        /** The same grid: centre, size, heights, settings and reach, and the eye in the same block. */
        public boolean same(@Nullable GridAim o) {
            return o != null && centre.equals(o.centre) && radius == o.radius && yLow == o.yLow && yHigh == o.yHigh && set.equals(o.set)
                    && reach == o.reach && BlockPos.containing(eye).equals(BlockPos.containing(o.eye));
        }
    }

    /**
     * #489: the hand grid's dry run, worked a few layers a tick ({@link #GRID_SPOTS_PER_TICK}) from the lowest up, as
     * the fill takes them: the spots to show (at most {@link #HOLE_MAX}) and every spot's kind, as {@link #preview}.
     */
    public static final class GridCount {
        public final GridAim aim;
        final List<int[]> columns;
        /** The game time it started, and the next layer to look at. */
        public final long started;
        int y;
        final List<BlockPos> shown = new ArrayList<>();
        public final RestorePlan.Spots spots = new RestorePlan.Spots();

        GridCount(GridAim aim, long started) {
            this.aim = aim;
            this.columns = aim.columns();
            this.started = started;
            this.y = aim.yLow();
        }

        public boolean done() {
            return y > aim.yHigh();
        }

        /** Layers a tick: as many as fit {@link #GRID_SPOTS_PER_TICK} spots, at least one. */
        int layers() {
            return Math.max(1, GRID_SPOTS_PER_TICK / Math.max(1, columns.size()));
        }
    }

    /**
     * #489: spots the hand grid's count looks at a tick, at most (whole layers, at least one). A 15x15 grid 36 high
     * then takes a few ticks; a small grid is done in the tick it starts.
     */
    public static final int GRID_SPOTS_PER_TICK = RestorePlan.SPOTS_PER_TICK;

    /**
     * #489: one held tick of the hand grid's preview. A count starts when the aim's grid changed (centre, size, heights,
     * settings, the eye's block) or {@link #HOLE_TICKS} after the last one started (blocks may have changed meanwhile),
     * and takes a share of the grid a tick; when it is done its holes and plan go to the client. While a grid is shown
     * the aim is looked at every tick, so a moved aim is counted at once; with nothing shown (Restore off, the aim at
     * the sky) only every {@link #HOLE_TICKS} ticks, so Restore off costs next to nothing.
     */
    static void stepGrid(ServerLevel level, ServerPlayer p, ItemStack stack, int tier, LaserDrills.State s, boolean plans,
                         java.util.function.Consumer<net.minecraft.network.protocol.common.custom.CustomPacketPayload> send, long now) {
        GridCount g = s.gridCount;
        if (g == null) {
            boolean due = s.gridAt == Long.MIN_VALUE || now - s.gridAt >= HOLE_TICKS || now < s.gridAt;
            if (!due && s.gridAim == null) return;
            GridAim aim = LaserDrillItem.restoreAim(level, p, stack, tier);
            if (aim == null) { // Restore off, or the aim at nothing: what was shown clears once
                if (due) s.gridAt = now;
                s.gridAim = null;
                sendGrid(p, stack, s, plans, send, List.of(), null);
                return;
            }
            if (!due && aim.same(s.gridAim)) return;
            g = s.gridCount = new GridCount(aim, now);
        }
        int to = Math.min(g.aim.yHigh(), g.y + g.layers() - 1);
        dry(level, p, s, source(level, s), g.columns, g.y, to, g.aim.set().clamped(), HOLE_MAX, g.aim.eye(), g.aim.reach(), g.shown, g.spots);
        g.y = to + 1;
        if (!g.done()) return;
        s.gridCount = null;
        s.gridAim = g.aim;
        s.gridAt = g.started;
        sendGrid(p, stack, s, plans, send, g.shown, g.spots);
    }

    /** #489: a finished grid count's holes and plan to the client; an empty list or plan only once, to clear what was shown. */
    private static void sendGrid(ServerPlayer p, ItemStack stack, LaserDrills.State s, boolean plans,
                                 java.util.function.Consumer<net.minecraft.network.protocol.common.custom.CustomPacketPayload> send, List<BlockPos> holes,
                                 RestorePlan.@Nullable Spots spots) {
        if (!holes.isEmpty() || s.holesSent != 0) {
            s.holesSent = holes.size();
            List<Long> out = new ArrayList<>(holes.size());
            for (BlockPos q : holes) out.add(q.asLong());
            send.accept(new LaserDrillNet.Holes(out));
        }
        if (!plans || !(stack.getItem() instanceof LaserDrillItem item)) return;
        RestorePlan.Result r = spots == null ? RestorePlan.Result.EMPTY : plan(p, stack, item, spots);
        if (r.total() > 0 || s.planSent != null && s.planSent.total() > 0) send.accept(new LaserDrillNet.Plan(false, 100, r));
        s.planSent = r;
    }

    // ------------------------------------------------------------------ #478: the area box's count

    /**
     * #478: the box Area mode would restore now: the running job's box, or the first corner to the block the player
     * aims at (as a corner click would mark it, when it fits {@code restoreAreaMaxSide}); null when there is none (Area
     * off, no first corner, the aim hits nothing, too wide, another dimension).
     */
    static LaserRestore.@Nullable Area areaBox(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrillItem item, LaserDrills.State s) {
        if (!LaserRestoreArea.on(stack)) return null;
        LaserRestore.Area a = area(stack);
        String dim = level.dimension().identifier().toString();
        if (a == null || !a.dim().equals(dim)) return null;
        if (a.running()) return a;
        int range = LaserDrillMath.range(LaserDrillConfig.tuning(), item.tier, LaserDrills.settings(stack).range(), LaserModules.active(stack).rangeBonus());
        Vec3 from = p.getEyePosition();
        BlockHitResult hit = LaserDrillAim.clip(level, p, from, from.add(p.getLookAngle().scale(range)), false);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return null;
        BlockPos q = hit.getBlockPos();
        LaserRestore.Corner c = new LaserRestore.Corner(q.getX(), q.getY(), q.getZ());
        if (!LaserRestore.fits(a.a(), c, LaserRestoreArea.limits(s).maxSide())) return null;
        return new LaserRestore.Area(dim, a.a(), c, 0, 0, List.of(), 0, 0, 0, 0, "");
    }

    /**
     * #478: the area count to keep: the one going on while its box is the same; a new one for a new box (the aim moved),
     * and for a running job again {@link RestorePlan#AREA_RECOUNT} ticks after the last count was done (the job fills the
     * box meanwhile); null when there is no box.
     */
    static RestorePlan.@Nullable AreaCount areaCount(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrillItem item, LaserDrills.State s, long now) {
        LaserRestore.Area box = areaBox(level, p, stack, item, s);
        if (box == null) return null;
        RestorePlan.AreaCount c = s.areaCount;
        if (c == null || !c.sameBox(box)) return new RestorePlan.AreaCount(box);
        if (c.done() && box.running() && (now - c.doneAt >= RestorePlan.AREA_RECOUNT || now < c.doneAt)) return new RestorePlan.AreaCount(box);
        return c;
    }

    /**
     * #478: one tick of the area count: a share of the first chunk's columns (at most {@link RestorePlan#areaColumns})
     * run dry, as the job runs them ({@link #preview}: the same rules, guards and seed check), off any reach. Only
     * loaded chunks: one that is not loaded is skipped (never loaded here), and the count is a low estimate. A chunk
     * whose seed copy is still being made is tried again next tick (the copies are made off the server thread).
     */
    static void stepAreaCount(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrills.State s, RestorePlan.AreaCount c, long now) {
        if (c.done()) return;
        SeedTerrain.Source src = source(level, s);
        if (!src.supported()) {
            c.skipped += c.todo.size();
            c.todo.clear();
            c.doneAt = now;
            return;
        }
        long k = c.todo.getFirst();
        if (!LaserRestoreArea.loaded(level, s, k)) {
            nextChunk(c, now, true);
            return;
        }
        if (c.todo.size() > 1 && LaserRestoreArea.loaded(level, s, c.todo.get(1)))
            src.copy(LaserRestore.chunkX(c.todo.get(1)), LaserRestore.chunkZ(c.todo.get(1))); // asked early, as the job does
        int yLow = Math.max(level.getMinY(), c.box.minY()), yHigh = Math.min(level.getMaxY(), c.box.maxY());
        List<int[]> cols = LaserRestore.chunkColumns(k, c.box, c.col, RestorePlan.areaColumns(yHigh - yLow + 1));
        Preview v = preview(level, p, s, src, cols, yLow, yHigh, effective(stack), 0, null, 0);
        if (v.done().waiting() > 0) { // the copy is being made: these columns again next tick
            if (++c.waits > RestorePlan.AREA_WAITS) nextChunk(c, now, true);
            return;
        }
        c.spots.addAll(v.spots());
        c.col += cols.size();
        if (c.col >= LaserRestore.chunkColumns(k, c.box)) nextChunk(c, now, false);
    }

    private static void nextChunk(RestorePlan.AreaCount c, long now, boolean skip) {
        c.todo.removeFirst();
        c.col = 0;
        c.waits = 0;
        if (skip) c.skipped++;
        if (c.done()) c.doneAt = now;
    }

    // ------------------------------------------------------------------ 437b: plants back

    /**
     * Plants one plant on the restored grass under {@code at}, as the player (claims and spawn protection say no as for
     * a block): what {@link LaserRestore#plant} picks for the column, only where the spot is air now and open in the
     * seed and not guarded. Short grass and flowers take no item (energy only, like a block); a sapling takes one from
     * the inventory, else short grass goes there (and where the biome has no flower). Null when nothing went down.
     */
    static @Nullable Placed plant(ServerLevel level, ServerPlayer p, LaserDrills.State s, BlockPos at, SeedTerrain.Copy copy, LaserRestore.Settings set,
                                  Filler filler) {
        if (!level.getBlockState(at).isAir()) return null;
        BlockState seedAbove = copy.at(at.getX(), at.getY(), at.getZ());
        if (!seedAbove.isAir() || guarded(level, s, at)) return null;
        Holder<Biome> biome = level.getBiome(at);
        String path = biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        String saplingId = LaserRestore.sapling(path);
        LaserRestore.Plant what = LaserRestore.plant(set.plants(), set.trees(), saplingId != null, at.getX(), at.getZ());
        if (what == LaserRestore.Plant.NONE) return null;
        BlockState state = Blocks.SHORT_GRASS.defaultBlockState();
        Item item = null;
        String vault = null;
        if (what == LaserRestore.Plant.FLOWER) {
            BlockState flower = flower(level, biome, at);
            if (flower != null && flower.canSurvive(level, at)) state = flower; // else short grass
        } else if (what == LaserRestore.Plant.TREE && saplingId != null) {
            Block sapling = block(saplingId);
            Item taken = filler.take(List.of(sapling.asItem()));
            if (taken != null) {
                state = sapling.defaultBlockState();
                item = filler == FREE ? null : taken;
                vault = item == null ? null : filler.lastVault(); // #476
            }
        }
        if (!state.canSurvive(level, at) || !LaserDrillWorld.place(level, p, at, state)) {
            if (item != null) filler.giveBack(item);
            return null;
        }
        return new Placed(state, item, vault);
    }

    /** #477: is the seed's biome (else the level's) at {@code at} cold enough to snow there. */
    static boolean coldEnough(ServerLevel level, SeedTerrain.Copy copy, BlockPos at) {
        Holder<Biome> biome = copy.biome(at.getX(), at.getY(), at.getZ());
        if (biome == null) biome = level.getBiome(at);
        return biome.value().coldEnoughToSnow(at, level.getSeaLevel());
    }

    /**
     * #477: a snow layer on the restored grass under {@code at} (no item, as short grass), where the spot is air now,
     * open in the seed and not guarded; as the player (claims say no as for a block). Null when nothing went down.
     */
    static @Nullable Placed snow(ServerLevel level, ServerPlayer p, LaserDrills.State s, BlockPos at, SeedTerrain.Copy copy) {
        if (!level.getBlockState(at).isAir()) return null;
        if (!copy.at(at.getX(), at.getY(), at.getZ()).isAir() || guarded(level, s, at)) return null;
        BlockState state = Blocks.SNOW.defaultBlockState();
        if (!state.canSurvive(level, at) || !LaserDrillWorld.place(level, p, at, state)) return null;
        return new Placed(state, null);
    }

    /**
     * A flower of the biome, as bone meal on grass would grow there: one of the biome's bone meal features that puts a
     * single block, picked the same way each time for the spot; a two-block-tall flower is left out. Null when none.
     */
    static @Nullable BlockState flower(ServerLevel level, Holder<Biome> biome, BlockPos at) {
        List<ConfiguredFeature<?, ?>> features = biome.value().getGenerationSettings().getBoneMealFeatures();
        if (features.isEmpty()) return null;
        RandomSource random = RandomSource.create(LaserRestore.hash(at.getX(), at.getZ()));
        ConfiguredFeature<?, ?> f = features.get(random.nextInt(features.size()));
        if (!(f.config() instanceof SimpleBlockConfiguration c)) return null;
        BlockState state = c.toPlace().getState(level, random, at);
        if (state.isAir() || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return null;
        return state;
    }

    /** #481: solid in the seed copy: neither air nor a fluid (as the copy's top). */
    private static boolean solid(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty();
    }

    /** Would a sand or gravel block at {@code pos} fall: air or a fluid under it. */
    private static boolean fallsFrom(ServerLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.isAir() || !below.getFluidState().isEmpty();
    }

    /** An ore in the seed copy: an ore (the {@code c:ores} tag) or an ore vein's raw block. */
    static boolean seedOre(BlockState seed) {
        return LaserDrillItem.isOre(seed) || SeedInfo.of(seed.getBlock()).rawBlock();
    }

    /** One way to fill a spot: this item puts down this block. */
    record Option(Item item, BlockState state) {}

    private static List<Item> items(List<Option> options) {
        List<Item> out = new ArrayList<>(options.size());
        for (Option o : options) out.add(o.item());
        return out;
    }

    /** The block {@code item} puts down; #527: an item that is none of the ways goes down as the filler's stand-in, if it names one. */
    private static BlockState stateFor(List<Option> options, Item item, Filler filler) {
        for (Option o : options) if (o.item() == item) return o.state();
        BlockState in = filler.standIn(item, options.getFirst().state());
        return in != null ? in : options.getFirst().state();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
    }

    /**
     * The ways to fill a spot, best first. Dirt and stone: grass from dirt (or a grass block), dirt from dirt, stone from
     * stone or cobblestone; #477: the biome's surface block from its item ({@link LaserRestore#surfaceWays}). Original: the seed's own block from its item; grass, stone and deepslate also from dirt,
     * cobblestone and cobbled deepslate; other blocks with a plain drop ({@link LaserUndo#standIn}) as that block. An ore's
     * spot gets its stone. Empty when no item makes it.
     */
    static List<Option> options(LaserRestore.Put what, BlockState seed) {
        List<Option> out = new ArrayList<>(2);
        switch (what) {
            case GRASS -> {
                out.add(new Option(Items.DIRT, Blocks.GRASS_BLOCK.defaultBlockState()));
                out.add(new Option(Items.GRASS_BLOCK, Blocks.GRASS_BLOCK.defaultBlockState()));
            }
            case DIRT -> out.add(new Option(Items.DIRT, Blocks.DIRT.defaultBlockState()));
            case STONE -> {
                out.add(new Option(Items.STONE, Blocks.STONE.defaultBlockState()));
                out.add(new Option(Items.COBBLESTONE, Blocks.STONE.defaultBlockState()));
            }
            case ORE_STONE -> {
                Block stone = block(LaserRestore.oreStone(BuiltInRegistries.BLOCK.getKey(seed.getBlock()).getPath()));
                own(out, stone.defaultBlockState());
            }
            case ORIGINAL -> own(out, seed);
            case SURFACE -> { // #477: the seed's surface block from its item (or the ways LaserRestore lists)
                for (LaserRestore.Way w : LaserRestore.surfaceWays(BuiltInRegistries.BLOCK.getKey(seed.getBlock()).toString())) {
                    Block b = block(w.block());
                    Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(w.item()));
                    if (item == Items.AIR || b == Blocks.AIR) continue;
                    out.add(new Option(item, b == seed.getBlock() ? seed : b.defaultBlockState()));
                }
            }
        }
        return out;
    }

    /** The seed's own block from its item, then its stand-in (grass, stone and deepslate stay themselves). */
    private static void own(List<Option> out, BlockState seed) {
        Block b = seed.getBlock();
        String id = BuiltInRegistries.BLOCK.getKey(b).toString();
        if (b.asItem() instanceof BlockItem bi && bi.getBlock() == b) out.add(new Option(bi, seed));
        String stand = LaserUndo.standIn(id, false);
        if (stand == null) return;
        Block sb = block(stand);
        if (sb.asItem() == Items.AIR) return;
        boolean keep = b == Blocks.GRASS_BLOCK || b == Blocks.STONE || b == Blocks.DEEPSLATE;
        out.add(new Option(sb.asItem(), keep ? seed : sb.defaultBlockState()));
    }

    /**
     * Is a spot guarded: inside a structure's piece (by 12 blocks for one that shapes the ground, a village; 1 for the
     * rest, a mineshaft's corridor), or a chunk whose structure start is not loaded (not sure), or beside a block in
     * {@link #STOP}. Structure boxes are read once a tick per chunk from the loaded chunks only; nothing is loaded.
     */
    static boolean guarded(ServerLevel level, LaserDrills.State s, BlockPos pos) {
        long ck = ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
        List<BoundingBox> boxes = s.restoreGuards.computeIfAbsent(ck, k -> boxes(level, pos.getX() >> 4, pos.getZ() >> 4));
        if (boxes == null) return true;
        for (BoundingBox b : boxes) if (b.isInside(pos)) return true;
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos(); // #489: no new BlockPos a side
        for (Direction d : DIRECTIONS) {
            n.setWithOffset(pos, d);
            if (stopMaybe(level, s, n) && level.getBlockState(n).is(STOP)) return true;
        }
        return false;
    }

    /**
     * #489: may the 16x16x16 section holding {@code pos} have a {@link #STOP} block: its palette is asked once a run
     * (a section with none needs no side looked at). True where it can't be told cheaply (chunk not loaded, outside the
     * world's height), so the block itself is looked at as before.
     */
    private static boolean stopMaybe(ServerLevel level, LaserDrills.State s, BlockPos pos) {
        long key = net.minecraft.core.SectionPos.asLong(pos);
        it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap m = s.restoreStop;
        if (m.containsKey(key)) return m.get(key);
        boolean maybe = true;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null && !level.isOutsideBuildHeight(pos.getY())) {
            int i = chunk.getSectionIndex(pos.getY());
            if (i >= 0 && i < chunk.getSections().length) maybe = chunk.getSections()[i].maybeHas(st -> st.is(STOP));
        }
        m.put(key, maybe);
        return maybe;
    }

    private static final Direction[] DIRECTIONS = Direction.values();

    /** The structure pieces reaching into a loaded chunk, grown by their shaping; null when a start is not loaded. */
    private static @Nullable List<BoundingBox> boxes(ServerLevel level, int cx, int cz) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null) return null;
        List<BoundingBox> out = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> e : chunk.getAllReferences().entrySet()) {
            Structure structure = e.getKey();
            int grow = structure.terrainAdaptation() != TerrainAdjustment.NONE ? Beardifier.BEARD_KERNEL_RADIUS : 1;
            for (LongIterator it = e.getValue().iterator(); it.hasNext(); ) {
                long ref = it.nextLong();
                LevelChunk startChunk = level.getChunkSource().getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
                if (startChunk == null) return null;
                StructureStart start = startChunk.getStartForStructure(structure);
                if (start == null || !start.isValid()) continue;
                for (StructurePiece piece : start.getPieces()) out.add(piece.getBoundingBox().inflatedBy(grow));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the undo

    /** The blocks one tick put down, into the player's current restore (one hold of use is one entry). */
    static void record(ServerLevel level, LaserDrills.State s, List<BlockPos> at, List<Placed> put) {
        if (at.isEmpty()) return;
        int max = LaserDrillConfig.undoDigs();
        long now = level.getGameTime();
        String dim = level.dimension().identifier().toString();
        for (int i = 0; i < at.size(); i++) {
            BlockPos q = at.get(i);
            s.restoreUndo.record(now, dim, q.getX(), q.getY(), q.getZ(), put.get(i), max);
        }
    }

    /** What taking a restore back did: blocks {@code taken}, {@code changed} since (left), {@code blocked} (claims). */
    public record Back(int kept, int taken, int changed, int blocked) {}

    /**
     * Takes a restore back: each block it put down that is still that block goes (highest first, so nothing is left
     * hanging), as the player breaking it (spawn protection and the break event), with no drops; its item goes back to
     * the inventory (or the feet), #476 or to the Rift Vault it came from. A spot someone changed since keeps their change.
     */
    static Back takeBack(ServerLevel level, ServerPlayer p, LaserUndo.Entry<Placed> e) {
        int taken = 0, changed = 0, blocked = 0;
        List<Integer> order = new ArrayList<>(LaserUndo.order(e));
        java.util.Collections.reverse(order);
        for (int i : order) {
            switch (takeBackOne(level, p, e, i)) {
                case 0 -> taken++;
                case 1 -> changed++;
                default -> blocked++;
            }
        }
        return new Back(e.size(), taken, changed, blocked);
    }

    /**
     * Takes back block {@code i} of a restore (#438's area Undo calls it a share a tick): 0 taken (its item given back),
     * 1 changed since or not loaded (left), 2 protected (left).
     */
    static int takeBackOne(ServerLevel level, ServerPlayer p, LaserUndo.Entry<Placed> e, int i) {
        BlockPos pos = new BlockPos(e.x(i), e.y(i), e.z(i));
        Placed was = e.state(i);
        BlockState now = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (now == null || now != was.state()) return 1;
        if (!level.mayInteract(p, pos) || CommonHooks.fireBlockBreak(level, p.gameMode.getGameModeForPlayer(), p, pos, now).isCanceled()
                || !level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) return 2;
        if (was.item() != null && was.item() != Items.AIR) giveBack(p, was);
        return 0;
    }

    /**
     * #476: a taken-back block's item goes back where it came from: the Rift Vault channel it was taken from, while the
     * player may still use it and it has room; else (and for the store's and the inventory's) the inventory, or the feet.
     */
    static void giveBack(ServerPlayer p, Placed was) {
        ItemStack it = new ItemStack(was.item());
        if (was.vault() != null) {
            var st = LaserDrillLink.vaultBack(p, was.vault());
            if (st != null && ResourceHandlerUtil.insertStacking(st, ItemResource.of(it), 1, null) == 1) return;
        }
        p.getInventory().placeItemBackInInventory(it);
    }

    // ------------------------------------------------------------------ telling the player

    /**
     * What the tick did, on the action bar at most once a second: why nothing went down, else how many did; #476 with
     * how many came from the linked Vault ({@code fromVault}), and when an item is missing, whether the Vault was asked
     * ({@code vault}: SENT it was empty of it; another status it could not be used; null no Vault link).
     */
    static void tell(ServerLevel level, ServerPlayer p, LaserDrills.State s, Done d, int fromVault, LaserDrillLink.@Nullable Status vault) {
        if (d.unsupported()) LaserDrillItem.note(level, p, s, Feedback.Kind.FAIL, K + "unsupported");
        else if (d.noPower()) LaserDrillItem.note(level, p, s, Feedback.Kind.FAIL, K + "no_power");
        else if (d.mined() > 0 && fromVault > 0)
            LaserDrillItem.note(level, p, s, Feedback.Kind.DONE, K + "placed_mined_vault", d.placed(), d.mined(), fromVault);
        else if (d.mined() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.DONE, K + "placed_mined", d.placed(), d.mined());
        else if (d.placed() > 0 && fromVault > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.DONE, K + "placed_vault", d.placed(), fromVault);
        else if (d.placed() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.DONE, K + "placed", d.placed());
        else if (d.mismatch() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.FAIL, K + "mismatch");
        else if (d.unsure() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, K + "unsure");
        else if (d.waiting() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, K + "waiting");
        else if (d.missing() > 0 && d.missingItem() != null)
            LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, K + missingKey(vault), new ItemStack(d.missingItem()).getHoverName());
        else if (d.missing() > 0) LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, K + "no_item");
        else LaserDrillItem.note(level, p, s, Feedback.Kind.NOTICE, K + "nothing");
    }

    /** #476: the "no item" line: the store and inventory; or also the Vault (it had none); or the Vault could not be used. */
    static String missingKey(LaserDrillLink.@Nullable Status vault) {
        if (vault == null) return "missing";
        return vault == LaserDrillLink.Status.SENT ? "missing_vault" : "missing_vault_refused";
    }
}
