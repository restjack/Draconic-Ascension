package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * #418: the Laser Drill's undo, the game side. {@link LaserDrillItem#drillTick} hands every broken block to
 * {@link #record}; letting go of use ends the dig ({@link #endDig}). The strip's Undo tile sends
 * {@link LaserDrillNet.Undo}, and {@link #request} puts the newest dig back:
 * <ul>
 *   <li>Only the player's own digs (the history is theirs, on the server), with a drill in the hand the packet names,
 *       in the dig's dimension, within {@link LaserUndo#REACH} blocks of its middle, at most once every
 *       {@link LaserUndo#COOLDOWN} ticks.</li>
 *   <li>A spot someone changed since the dig keeps their change ({@link LaserUndo#spotFree}); so does a spot not loaded,
 *       and one a player, mob or armor stand is in ({@link LaserDrillWorld#clear}; its item is given back).</li>
 *   <li>Each block needs its own item ({@link LaserUndo#fromItem}), else its stand-in ({@link LaserUndo#standIn}: stone
 *       takes cobblestone, grass dirt); ores need the ore item. Items come from the inventory first, then the drill's
 *       Restore store (#479: where Keep fill put the dug dirt and stone), then the linked chest or Rift Vault (Rift
 *       Link module on, under the link's usual reach and rules). All the items are taken
 *       before any block is placed; a block that can't go down gives its item back.</li>
 *   <li>Each block goes down as the player placing it ({@link LaserDrillWorld#place}: spawn protection, the place event
 *       that claims and wards cancel). Lowest first.</li>
 *   <li>Creative mode or the Creative drill: no items, and every kept block goes back exactly (crops and doors too).</li>
 *   <li>Never: blocks that held things (never even kept), liquids Liquid Void cleared or Freeze froze (not kept).</li>
 * </ul>
 * What came back and what didn't goes to chat; refusals to the action bar.
 */
public final class LaserDrillUndo {
    private LaserDrillUndo() {}

    private static final String K = "msg.draconicascension.laser_drill.undo.";

    /** Why an undo put nothing back, or DONE. */
    public enum Status { DONE, OFF, NOTHING, NO_DRILL, TOO_SOON, FAR, OTHER_DIMENSION, AREA }

    /**
     * What an undo did: {@code kept} the dig's blocks, {@code restored} put back, {@code missing} no item,
     * {@code noItem} can't be put back from an item, {@code changed} changed since or not loaded, {@code blocked}
     * protected (the place event or spawn protection), {@code holders} blocks that held things.
     */
    public record Result(Status status, int kept, int restored, int missing, int noItem, int changed, int blocked, int holders, boolean truncated,
                         Map<Component, Integer> missingBy, Map<Block, Integer> noItemBy, boolean restore) {
        static Result of(Status s) {
            return new Result(s, 0, 0, 0, 0, 0, 0, 0, false, Map.of(), Map.of(), false);
        }

        /** A dig put back (not #437's restore taken back). */
        public Result(Status status, int kept, int restored, int missing, int noItem, int changed, int blocked, int holders, boolean truncated,
                      Map<Component, Integer> missingBy, Map<Block, Integer> noItemBy) {
            this(status, kept, restored, missing, noItem, changed, blocked, holders, truncated, missingBy, noItemBy, false);
        }
    }

    // ------------------------------------------------------------------ recording

    /** The blocks one drill tick broke, into the player's current dig (blocks that held things are only counted). */
    static void record(ServerLevel level, ServerPlayer p, LaserDrills.State s, List<BlockPos> at, List<BlockState> states) {
        if (at.isEmpty()) return;
        int max = LaserDrillConfig.undoDigs();
        long now = level.getGameTime();
        String dim = level.dimension().identifier().toString();
        for (int i = 0; i < at.size(); i++) {
            BlockState st = states.get(i);
            BlockPos q = at.get(i);
            if (st.hasBlockEntity()) s.undo.holder(now, dim, max);
            else s.undo.record(now, dim, q.getX(), q.getY(), q.getZ(), st, max);
        }
    }

    /** Use let go: the dig is done (the next one is a new entry); the strip hears the new count. */
    static void endDig(ServerPlayer p) {
        LaserDrills.State s = LaserDrills.of(p);
        s.undo.end();
        s.restoreUndo.end(); // #437: one hold of use is one restore too
        sendInfo(p, s);
    }

    /** While a drill is held: old digs go ({@code undoMinutes}), the count follows a lowered {@code undoDigs}. */
    static void tick(ServerPlayer p, LaserDrills.State s, long now) {
        s.undo.trim(LaserDrillConfig.undoDigs());
        s.undo.expire(now, LaserUndo.ttlTicks(LaserDrillConfig.undoMinutes()));
        s.restoreUndo.trim(LaserDrillConfig.undoDigs()); // #437
        s.restoreUndo.expire(now, LaserUndo.ttlTicks(LaserDrillConfig.undoMinutes()));
        expireArea(s, now); // #438
        if (!p.isUsingItem()) sendInfo(p, s); // while firing the dig grows every tick: the count goes when use is let go
    }

    /** #438: the last area job's Undo goes once it is older than {@code undoMinutes} (not while the job runs) or undo is off. */
    static void expireArea(LaserDrills.State s, long now) {
        if (s.areaUndo == null) return;
        if (LaserDrillConfig.undoDigs() <= 0
                || (s.area == null || s.area.id() != s.areaUndoId) && LaserUndo.expired(s.areaUndo.last(), now, LaserUndo.ttlTicks(LaserDrillConfig.undoMinutes())))
            s.areaUndo = null;
    }

    /** #438: is the last area job's Undo newer than the newest dig and restore (the next undo takes it). */
    static boolean areaNewest(LaserDrills.State s) {
        LaserUndo.Entry<?> area = s.areaUndo, dig = s.undo.peek(), back = s.restoreUndo.peek();
        return area != null && area.size() > 0 && (dig == null || area.last() >= dig.last()) && (back == null || area.last() >= back.last());
    }

    /** Tells the player's strip how many digs can be undone, when that changed. */
    static void sendInfo(ServerPlayer p, LaserDrills.State s) {
        // #437: restores count as digs; the newest of either is the one the next undo takes
        int digs = s.undo.size() + s.restoreUndo.size() + (s.areaUndo != null && s.areaUndo.size() > 0 ? 1 : 0); // #438: an area job is one more
        LaserUndo.Entry<BlockState> top = s.undo.peek();
        LaserUndo.Entry<LaserDrillRestore.Placed> back = s.restoreUndo.peek();
        int blocks = areaNewest(s) ? s.areaUndo.size()
                : back != null && (top == null || back.last() >= top.last()) ? back.size() : top == null ? 0 : top.size();
        if (digs == s.undoSentDigs && blocks == s.undoSentBlocks) return;
        if (p instanceof FakePlayer || p.connection == null || !p.connection.hasChannel(LaserDrillNet.UndoInfo.TYPE)) return;
        // #438: a running area job grows every tick: its count goes at most once a second
        long now = p.level().getGameTime();
        if (digs == s.undoSentDigs && s.area != null && s.undoSentAt != Long.MIN_VALUE && now - s.undoSentAt < 20 && now >= s.undoSentAt) return;
        s.undoSentAt = now;
        s.undoSentDigs = digs;
        s.undoSentBlocks = blocks;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new LaserDrillNet.UndoInfo(digs, blocks));
    }

    // ------------------------------------------------------------------ undoing

    /** The server half of {@link LaserDrillNet.Undo}: undoes the newest dig and tells the player how it went. */
    public static Result request(ServerPlayer p, int hand) {
        Result r = undo(p, hand);
        tell(p, r);
        return r;
    }

    /** Undoes the newest dig of {@code p} with the drill in {@code hand} (0 main, 1 off). GameTests call it. */
    public static Result undo(ServerPlayer p, int hand) {
        if (hand < 0 || hand > 1 || !p.isAlive() || p.isSpectator()) return Result.of(Status.NO_DRILL);
        ItemStack stack = p.getItemInHand(hand == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return Result.of(Status.NO_DRILL);
        ServerLevel level = p.level();
        LaserDrills.State s = LaserDrills.of(p);
        int max = LaserDrillConfig.undoDigs();
        if (max <= 0) {
            s.undo.clear();
            s.restoreUndo.clear();
            s.areaUndo = null; // #438
            sendInfo(p, s);
            return Result.of(Status.OFF);
        }
        long now = level.getGameTime();
        if (!LaserUndo.cooled(s.lastUndo, now)) return Result.of(Status.TOO_SOON);
        s.undo.trim(max);
        s.undo.expire(now, LaserUndo.ttlTicks(LaserDrillConfig.undoMinutes()));
        s.undo.end();
        s.restoreUndo.trim(max);
        s.restoreUndo.expire(now, LaserUndo.ttlTicks(LaserDrillConfig.undoMinutes()));
        s.restoreUndo.end();
        expireArea(s, now);
        // #438: the last area job, when it is the newest: it stops, and its blocks go back over the next ticks
        if (areaNewest(s)) {
            LaserUndo.Entry<LaserDrillRestore.Placed> area = s.areaUndo;
            if (!area.dimension.equals(level.dimension().identifier().toString())) return Result.of(Status.OTHER_DIMENSION);
            double[] m = area.middle();
            if (m != null && Math.sqrt(sq(p.getX() - m[0]) + sq(p.getY() - m[1]) + sq(p.getZ() - m[2])) > LaserUndo.REACH + area.halfSpan())
                return Result.of(Status.FAR);
            s.lastUndo = now;
            LaserRestoreArea.startTakeBack(p, s, area);
            sendInfo(p, s);
            return new Result(Status.AREA, area.size(), 0, 0, 0, 0, 0, 0, area.truncated, Map.of(), Map.of(), true);
        }
        LaserUndo.Entry<BlockState> e = s.undo.peek();
        // #437: a restore newer than the newest dig is taken back first
        LaserUndo.Entry<LaserDrillRestore.Placed> back = s.restoreUndo.peek();
        if (back != null && (e == null || back.last() >= e.last())) {
            if (!back.dimension.equals(level.dimension().identifier().toString())) return Result.of(Status.OTHER_DIMENSION);
            double[] m = back.middle();
            if (m != null && !LaserUndo.inReach(p.getX() - m[0], p.getY() - m[1], p.getZ() - m[2])) return Result.of(Status.FAR);
            s.lastUndo = now;
            s.restoreUndo.pop();
            LaserDrillRestore.Back b = LaserDrillRestore.takeBack(level, p, back);
            sendInfo(p, s);
            return new Result(Status.DONE, b.kept(), b.taken(), 0, 0, b.changed(), b.blocked(), 0, false, Map.of(), Map.of(), true);
        }
        if (e == null) {
            sendInfo(p, s);
            return Result.of(Status.NOTHING);
        }
        if (!e.dimension.equals(level.dimension().identifier().toString())) return Result.of(Status.OTHER_DIMENSION);
        double[] mid = e.middle();
        if (mid != null && !LaserUndo.inReach(p.getX() - mid[0], p.getY() - mid[1], p.getZ() - mid[2])) return Result.of(Status.FAR);
        s.lastUndo = now;
        s.undo.pop();
        LaserDrillItem.clear(level, s); // the blocks in progress lose their cracks
        boolean free = p.getAbilities().instabuild || drill.everything;
        Result r = putBack(level, p, stack, drill.tier, e, free);
        sendInfo(p, s);
        return r;
    }

    private static double sq(double v) {
        return v * v;
    }

    /** One spot to fill: where, the state for its own item, the item and how many; the stand-in's item and state. */
    private record Spot(BlockPos pos, BlockState own, @Nullable Item ownItem, int count, @Nullable Item standItem, @Nullable BlockState stand) {}

    /** Puts the dig's blocks back (the items are taken first, all of them, then the blocks placed). */
    static Result putBack(ServerLevel level, ServerPlayer p, ItemStack drill, int tier, LaserUndo.Entry<BlockState> e, boolean free) {
        int changed = 0, noItem = 0, missing = 0, blocked = 0, restored = 0;
        Map<Component, Integer> missingBy = new LinkedHashMap<>();
        Map<Block, Integer> noItemBy = new LinkedHashMap<>();
        List<Spot> spots = new ArrayList<>();
        for (int i : LaserUndo.order(e)) {
            BlockPos pos = new BlockPos(e.x(i), e.y(i), e.z(i));
            BlockState was = e.state(i);
            if (!level.isLoaded(pos) || !free(level.getBlockState(pos))) {
                changed++;
                continue;
            }
            if (free) {
                spots.add(new Spot(pos, was, null, 0, null, null));
                continue;
            }
            Item own = was.getBlock().asItem();
            boolean ownOk = LaserUndo.fromItem(id(was.getBlock()), own == Items.AIR ? null : BuiltInRegistries.ITEM.getKey(own).toString(),
                    own instanceof BlockItem bi && bi.getBlock() == was.getBlock(), twoParts(was));
            String standId = LaserUndo.standIn(id(was.getBlock()), LaserDrillItem.isOre(was));
            Block standBlock = standId == null ? null : BuiltInRegistries.BLOCK.getValue(Identifier.parse(standId));
            Item standItem = standBlock == null ? Items.AIR : standBlock.asItem();
            if (!ownOk && standItem == Items.AIR) {
                noItem++;
                noItemBy.merge(was.getBlock(), 1, Integer::sum);
                continue;
            }
            spots.add(new Spot(pos, ownOk ? plain(was) : null, ownOk ? own : null, ownOk ? count(was) : 0,
                    standItem == Items.AIR ? null : standItem, standItem == Items.AIR ? null : standBlock.defaultBlockState()));
        }

        // the items first: each block's own item, then the stand-in for the ones short of it
        Pool pool = new Pool(p, free ? null : drill, free ? null : link(p, drill, tier));
        List<Spot> placeOwn = new ArrayList<>(), placeStand = new ArrayList<>();
        if (free) placeOwn.addAll(spots);
        else {
            Map<Item, Integer> need = new LinkedHashMap<>();
            for (Spot sp : spots) if (sp.ownItem() != null) need.merge(sp.ownItem(), sp.count(), Integer::sum);
            need.forEach(pool::take);
            List<Spot> short1 = new ArrayList<>();
            for (Spot sp : spots) {
                if (sp.ownItem() != null && pool.use(sp.ownItem(), sp.count())) placeOwn.add(sp);
                else short1.add(sp);
            }
            Map<Item, Integer> needStand = new LinkedHashMap<>();
            for (Spot sp : short1) if (sp.standItem() != null) needStand.merge(sp.standItem(), 1, Integer::sum);
            needStand.forEach(pool::take);
            for (Spot sp : short1) {
                if (sp.standItem() != null && pool.use(sp.standItem(), 1)) placeStand.add(sp);
                else {
                    missing++;
                    Component name = sp.ownItem() == null ? name(sp.standItem())
                            : sp.standItem() == null ? name(sp.ownItem())
                            : Component.translatable(K + "or", name(sp.ownItem()), name(sp.standItem()));
                    missingBy.merge(name, 1, Integer::sum);
                }
            }
        }

        // then the blocks, lowest first (the spots are already in that order)
        List<Spot> all = new ArrayList<>(placeOwn);
        all.addAll(placeStand);
        all.sort(java.util.Comparator.comparingInt(sp -> sp.pos().getY()));
        java.util.Set<Spot> stand = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        stand.addAll(placeStand);
        for (Spot sp : all) {
            boolean viaStand = stand.contains(sp);
            BlockState put = viaStand ? sp.stand() : sp.own();
            if (!LaserDrillWorld.clear(level, sp.pos(), put)) { // a player, mob or armor stand in the spot: left as it is
                changed++;
                if (!free) pool.giveBack(viaStand ? sp.standItem() : sp.ownItem(), viaStand ? 1 : sp.count());
            } else if (LaserDrillWorld.place(level, p, sp.pos(), put)) restored++;
            else {
                blocked++;
                if (!free) pool.giveBack(viaStand ? sp.standItem() : sp.ownItem(), viaStand ? 1 : sp.count());
            }
        }
        pool.refund();
        return new Result(Status.DONE, e.size(), restored, missing, noItem, changed, blocked, e.holders, e.truncated, missingBy, noItemBy);
    }

    /** Is the spot as the drill left it: air, or flowing water or lava that ran in. */
    static boolean free(BlockState now) {
        return LaserUndo.spotFree(now.isAir(), now.getBlock() instanceof LiquidBlock, now.getFluidState().isSource());
    }

    /** The block of two parts (doors, tall plants; beds hold things anyway): never from an item. */
    static boolean twoParts(BlockState s) {
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART);
    }

    /**
     * Items one block takes ({@link LaserUndo#itemsFor}): a double slab two, candles and the like their count, and a
     * block on several faces (resin clump, glow lichen, sculk vein) one item per face, as placing it by hand costs.
     */
    static int count(BlockState s) {
        boolean dbl = s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE;
        int n = 0;
        for (IntegerProperty prop : new IntegerProperty[]{BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS,
                BlockStateProperties.LAYERS, BlockStateProperties.FLOWER_AMOUNT, BlockStateProperties.SEGMENT_AMOUNT})
            if (s.hasProperty(prop)) n = s.getValue(prop);
        if (s.getBlock() instanceof MultifaceBlock) n = MultifaceBlock.availableFaces(s).size();
        return LaserUndo.itemsFor(dbl, n);
    }

    /**
     * The state put back from an item: the state the item places. As it was, but never waterlogged (an item makes no
     * water), and growth (age, stage, hatch) back at the block's start: nether wart from an item is a new plant.
     */
    static BlockState plain(BlockState s) {
        if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, false);
        BlockState start = s.getBlock().defaultBlockState();
        for (Property<?> prop : s.getProperties())
            if (LaserUndo.growth(prop.getName())) s = reset(s, prop, start);
        return s;
    }

    private static <T extends Comparable<T>> BlockState reset(BlockState s, Property<T> prop, BlockState start) {
        return start.hasProperty(prop) ? s.setValue(prop, start.getValue(prop)) : s;
    }

    private static Component name(Item item) {
        return Component.translatable(item.getDescriptionId());
    }

    private static String id(Block b) {
        return BuiltInRegistries.BLOCK.getKey(b).toString();
    }

    /** The linked chest or Rift Vault the undo may take from: a Rift Link module on, a link, in reach and allowed. */
    static @Nullable ResourceHandler<ItemResource> link(ServerPlayer p, ItemStack drill, int tier) {
        LaserDrillLink.Link link = LaserDrillLink.link(drill);
        if (link == null || !LaserModules.active(drill).riftLink()) return null;
        return LaserDrillLink.target(p, tier, link).handler();
    }

    /**
     * The items an undo takes: from the inventory first, then the drill's Restore store (#479), then the link. It
     * remembers where each came from, so what is not used goes back there ({@link #refund}; the inventory, or the feet
     * when it is full).
     */
    static final class Pool {
        private final ServerPlayer p;
        private final @Nullable ItemStack drill;
        private final @Nullable ResourceHandler<ItemResource> link;
        private final Map<Item, List<ItemStack>> fromInventory = new HashMap<>(), fromLink = new HashMap<>();
        private final Map<Item, Integer> have = new HashMap<>(), fromStore = new HashMap<>();

        Pool(ServerPlayer p, @Nullable ItemStack drill, @Nullable ResourceHandler<ItemResource> link) {
            this.p = p;
            this.drill = drill;
            this.link = link;
        }

        /** Takes up to {@code n} of {@code item}; returns how many. */
        int take(Item item, int n) {
            int got = 0;
            for (ItemStack st : p.getInventory().getNonEquipmentItems()) {
                if (got >= n) break;
                if (st.isEmpty() || !st.is(item)) continue;
                int k = Math.min(n - got, st.getCount());
                fromInventory.computeIfAbsent(item, x -> new ArrayList<>()).add(st.copyWithCount(k));
                st.shrink(k);
                got += k;
            }
            if (got > 0) p.getInventory().setChanged();
            if (got < n && drill != null) { // #479: the drill's Restore store
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                LaserRestore.Store st = LaserDrillRestore.store(drill);
                int k = Math.min(n - got, st.count(id));
                if (k > 0) {
                    LaserDrillRestore.setStore(drill, st.minus(id, k));
                    fromStore.merge(item, k, Integer::sum);
                    got += k;
                }
            }
            while (got < n && link != null) {
                ResourceStack<ItemResource> r = ResourceHandlerUtil.extractFirst(link, res -> res.is(item), n - got, null);
                if (r == null || r.amount() <= 0) break;
                fromLink.computeIfAbsent(item, x -> new ArrayList<>()).add(r.resource().toStack(r.amount()));
                got += r.amount();
            }
            if (got > 0) have.merge(item, got, Integer::sum);
            return got;
        }

        /** Uses {@code n} taken {@code item}s for one block; false when there are not that many. */
        boolean use(Item item, int n) {
            int h = have.getOrDefault(item, 0);
            if (h < n) return false;
            have.put(item, h - n);
            return true;
        }

        /** A block that could not go down: its items are unused again. */
        void giveBack(Item item, int n) {
            have.merge(item, n, Integer::sum);
        }

        /** Every unused item back where it came from: the link's first, then the store's (#479), then the inventory's. */
        void refund() {
            for (Map.Entry<Item, Integer> e : have.entrySet()) {
                int left = e.getValue();
                if (left <= 0) continue;
                for (ItemStack st : fromLink.getOrDefault(e.getKey(), List.of())) {
                    if (left <= 0) break;
                    int k = Math.min(left, st.getCount());
                    int in = link == null ? 0 : ResourceHandlerUtil.insertStacking(link, ItemResource.of(st), k, null);
                    if (in < k) p.getInventory().placeItemBackInInventory(st.copyWithCount(k - in));
                    left -= k;
                }
                int stored = Math.min(left, fromStore.getOrDefault(e.getKey(), 0));
                if (stored > 0 && drill != null) {
                    LaserDrillRestore.setStore(drill, LaserDrillRestore.store(drill).plus(BuiltInRegistries.ITEM.getKey(e.getKey()).toString(), stored));
                    left -= stored;
                }
                for (ItemStack st : fromInventory.getOrDefault(e.getKey(), List.of())) {
                    if (left <= 0) break;
                    int k = Math.min(left, st.getCount());
                    p.getInventory().placeItemBackInInventory(st.copyWithCount(k));
                    left -= k;
                }
            }
            have.clear();
        }
    }

    // ------------------------------------------------------------------ telling the player

    /** A refusal on the action bar; what an undo did in chat. */
    static void tell(ServerPlayer p, Result r) {
        switch (r.status()) {
            case TOO_SOON -> {}
            case OFF -> Feedback.bar(p, Feedback.Kind.FAIL, K + "off");
            case NOTHING -> Feedback.bar(p, Feedback.Kind.NOTICE, K + "nothing");
            case NO_DRILL -> Feedback.bar(p, Feedback.Kind.FAIL, K + "no_drill");
            case FAR -> Feedback.bar(p, Feedback.Kind.FAIL, K + "far", LaserUndo.REACH);
            case OTHER_DIMENSION -> Feedback.bar(p, Feedback.Kind.FAIL, K + "other_dimension");
            // #438: an area job's blocks go back over the next ticks; the chat says how it went at the end
            case AREA -> Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.NOTICE, K + (r.truncated() ? "area_partly" : "area"),
                    dev.restjack.draconicascension.ui.NumberFormat.full(r.kept()));
            case DONE -> {
                Component name = Feedback.from("laser_drill");
                if (r.restore()) { // #437: a restore taken back
                    Feedback.chat(p, name, r.restored() > 0 ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, K + "restore_done", r.restored(), r.kept());
                    if (r.blocked() > 0) Feedback.chat(p, name, Feedback.Kind.NOTICE, K + "restore_blocked", r.blocked());
                    if (r.changed() > 0) Feedback.chat(p, name, Feedback.Kind.ROW, K + "restore_changed", r.changed());
                    return;
                }
                if (r.restored() == r.kept() && r.kept() > 0) Feedback.chat(p, name, Feedback.Kind.DONE, K + "done_all", r.restored());
                else Feedback.chat(p, name, r.restored() > 0 ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, K + "done", r.restored(), r.kept());
                if (r.missing() > 0) Feedback.chat(p, name, Feedback.Kind.NOTICE, K + "missing", r.missing(), list(r.missingBy(), c -> c));
                if (r.noItem() > 0) Feedback.chat(p, name, Feedback.Kind.NOTICE, K + "no_item", r.noItem(), list(r.noItemBy(), Block::getName));
                if (r.blocked() > 0) Feedback.chat(p, name, Feedback.Kind.NOTICE, K + "blocked", r.blocked());
                if (r.changed() > 0) Feedback.chat(p, name, Feedback.Kind.ROW, K + "changed", r.changed());
                if (r.holders() > 0) Feedback.chat(p, name, Feedback.Kind.ROW, K + "holders", r.holders());
                if (r.truncated()) Feedback.chat(p, name, Feedback.Kind.ROW, K + "truncated", LaserUndo.MAX_BLOCKS);
            }
        }
    }

    /** "Dirt x3, Diamond Ore x2 and 2 more". */
    private static <T> Component list(Map<T, Integer> counts, java.util.function.Function<T, Component> name) {
        MutableComponent out = Component.empty();
        List<Map.Entry<T, Integer>> top = LaserUndo.top(counts, LaserUndo.LIST_MAX);
        for (int i = 0; i < top.size(); i++) {
            if (i > 0) out.append(Component.literal(", "));
            out.append(Component.translatable(K + "item", name.apply(top.get(i).getKey()), top.get(i).getValue()));
        }
        if (counts.size() > top.size()) out.append(Component.translatable(K + "more", counts.size() - top.size()));
        return out;
    }
}
