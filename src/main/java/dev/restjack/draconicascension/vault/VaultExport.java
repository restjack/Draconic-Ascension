package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.rift.RiftTeams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * #451: moves Rift Vault items into vanilla containers, so nothing is lost when DA is removed. Items go into shulker
 * boxes (named "owner: channel"), the boxes into barrels placed on free air blocks near a spot. Items that can't go in
 * a shulker box (shulker boxes themselves) take a barrel slot of their own. A barrel is placed before anything is taken
 * from the channel, and an item leaves the channel only as it goes into a placed barrel: when no free spot is left the
 * rest stays in the Vault, and the result says how many. Upgrade cards (DA items), slots holding an item whose mod is
 * gone, and channels whose file could not be read are left alone. Server thread only, outside any transaction.
 */
public final class VaultExport {
    private VaultExport() {}

    public static final int BOX_SLOTS = 27, BARREL_SLOTS = 27;
    /** How far from the spot barrels may go (blocks, each way), and how many layers up from it. */
    public static final int REACH = 5, LAYERS = 3;

    /** The channels of one owner: one barrel group, its boxes named with {@link #owner}. */
    public record Group(String owner, List<VaultData.Channel> channels) {}

    /** What an export moved, or (preview) would move. */
    public static final class Result {
        /** Items moved (or to move), barrels placed (or needed), shulker boxes filled. */
        public long moved;
        public int barrels, boxes;
        /** Items left in the Vault because no free spot was left for another barrel. */
        public long left;
        /** Slots holding an item whose mod is gone; channels whose file could not be read; channels in use. */
        public int lockedSlots, unreadable, busy;
        /** Upgrade cards left in the channels' sockets (DA items). */
        public int cards;
        public final List<BlockPos> placed = new ArrayList<>();
        /** Items moved per channel. */
        public final Map<VaultData.Channel, Long> perChannel = new LinkedHashMap<>();
    }

    private record Take(int slot, ItemResource key, int n) {}

    /** One barrel slot: a filled shulker box, or a stack that can't go in one. */
    private record Unit(ItemStack item, List<Take> takes, long count, boolean box) {}

    // ------------------------------------------------------------------ which channels

    /** A player's own channels: Personal keys with their UUID. One group, named after the player. */
    public static List<Group> ownedBy(MinecraftServer s, UUID player, String name) {
        List<VaultData.Channel> list = new ArrayList<>();
        for (VaultData.Channel ch : VaultNetwork.index(s).all())
            if (ch.key.scope() == VaultKey.Scope.PERSONAL && player.equals(ch.key.owner())) list.add(ch);
        return list.isEmpty() ? List.of() : List.of(new Group(name, list));
    }

    /** Team channels of the player's team and Public channels, with items: listed by {@code /da export}, never moved by it. */
    public static List<VaultData.Channel> sharedWith(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        List<VaultData.Channel> list = new ArrayList<>();
        for (VaultData.Channel ch : VaultNetwork.index(s).all()) {
            boolean shared = ch.key.scope() == VaultKey.Scope.PUBLIC
                    || ch.key.scope() == VaultKey.Scope.TEAM && RiftTeams.inTeam(s, p.getUUID(), ch.key.owner());
            if (shared && items(s, ch) > 0) list.add(ch);
        }
        return list;
    }

    /** Every channel that passes {@code filter}, one group per owner (player, team, or Public), Personal first. */
    public static List<Group> byOwner(MinecraftServer s, Predicate<VaultData.Channel> filter) {
        Map<String, List<VaultData.Channel>> groups = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (VaultKey.Scope scope : List.of(VaultKey.Scope.PERSONAL, VaultKey.Scope.TEAM, VaultKey.Scope.PUBLIC))
            for (VaultData.Channel ch : VaultNetwork.index(s).all()) {
                if (ch.key.scope() != scope || !filter.test(ch)) continue;
                String id = scope.id() + "/" + ch.key.owner();
                groups.computeIfAbsent(id, k -> new ArrayList<>()).add(ch);
                names.putIfAbsent(id, ownerLabel(ch));
            }
        List<Group> out = new ArrayList<>();
        for (Map.Entry<String, List<VaultData.Channel>> e : groups.entrySet()) out.add(new Group(names.get(e.getKey()), e.getValue()));
        return out;
    }

    /** The owner as box labels show it: the player's or team's name, "Public", or the start of the owner's id. */
    static String ownerLabel(VaultData.Channel ch) {
        if (ch.key.scope() == VaultKey.Scope.PUBLIC) return "Public";
        if (!ch.ownerName.isEmpty()) return ch.ownerName;
        return String.valueOf(ch.key.owner()).substring(0, 8);
    }

    /** Items in a channel now (its file when loaded, else the index's count). */
    public static long items(MinecraftServer s, VaultData.Channel ch) {
        VaultStorage st = VaultNetwork.storage(s, ch.id);
        return st != null ? st.totalItems() : ch.items;
    }

    /**
     * A box's name: "owner: channel". Plain text and vanilla colour names only, so it still reads right once DA is gone
     * (DA's own lang lines go with it).
     */
    static MutableComponent boxName(String owner, VaultData.Channel ch) {
        MutableComponent c = Component.literal(owner + ": ");
        if (!ch.name.isEmpty()) return c.append(ch.name);
        String tier = VaultLogic.TIER_NAMES[VaultLogic.tier(ch.key.tier())];
        return c.append(tier.substring(0, 1).toUpperCase(Locale.ROOT) + tier.substring(1) + " ").append(VaultNetwork.colours(ch.key));
    }

    // ------------------------------------------------------------------ spots

    /**
     * Free spots for barrels around {@code centre}: rings 1 to {@link #REACH} out, nearest first, each ring from the
     * centre's level up {@link #LAYERS} layers; never the centre column's own blocks or {@code avoid}. Each spot is
     * checked again (air, loaded, in the world) when a barrel goes there.
     */
    public static List<BlockPos> spotsAround(BlockPos centre, Collection<BlockPos> avoid) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> skip = new HashSet<>(avoid);
        for (int r = 1; r <= REACH; r++)
            for (int dy = 0; dy < LAYERS; dy++)
                for (int dx = -r; dx <= r; dx++)
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos p = centre.offset(dx, dy, dz);
                        if (!skip.contains(p)) out.add(p);
                    }
        return out;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.isInsideBuildHeight(p.getY()) && level.isLoaded(p) && level.getBlockState(p).isAir();
    }

    // ------------------------------------------------------------------ plan and move

    /** The barrel slots a channel's readable items fill. Changes nothing. */
    private static List<Unit> plan(VaultStorage st, MutableComponent name) {
        VaultModel<ItemResource> m = st.model();
        List<Unit> loose = new ArrayList<>();
        List<Take> boxed = new ArrayList<>();
        for (int i = 0; i < m.size(); i++) {
            ItemResource key = m.key(i);
            if (key == null || m.isLocked(i)) continue;
            int left = m.count(i), max = Math.max(1, key.getMaxStackSize());
            while (left > 0) {
                int n = Math.min(left, max);
                left -= n;
                ItemStack probe = key.toStack(n);
                if (probe.getItem().canFitInsideContainerItems(probe)) boxed.add(new Take(i, key, n));
                else loose.add(new Unit(probe, List.of(new Take(i, key, n)), n, false));
            }
        }
        List<Unit> out = new ArrayList<>();
        for (int from = 0; from < boxed.size(); from += BOX_SLOTS) {
            List<Take> takes = boxed.subList(from, Math.min(boxed.size(), from + BOX_SLOTS));
            List<ItemStack> stacks = new ArrayList<>();
            long count = 0;
            for (Take t : takes) {
                stacks.add(t.key().toStack(t.n()));
                count += t.n();
            }
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CUSTOM_NAME, name.copy());
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stacks));
            out.add(new Unit(box, List.copyOf(takes), count, true));
        }
        out.addAll(loose);
        return out;
    }

    private static int lockedSlots(VaultStorage st) {
        int n = 0;
        for (int i = 0; i < st.size(); i++) if (st.model().isLocked(i)) n++;
        return n;
    }

    private static int cards(VaultStorage st) {
        int n = 0;
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) if (!st.card(i).isEmpty() || st.cardLocked(i)) n++;
        return n;
    }

    /** What {@link #export} would do with room for every barrel. Changes nothing. */
    public static Result preview(MinecraftServer s, List<Group> groups) {
        Result r = new Result();
        for (Group g : groups) {
            int used = BARREL_SLOTS;
            for (VaultData.Channel ch : g.channels()) {
                VaultStorage st = VaultNetwork.storage(s, ch.id);
                if (st == null) {
                    if (VaultNetwork.broken(ch.id)) r.unreadable++;
                    continue;
                }
                r.lockedSlots += lockedSlots(st);
                r.cards += cards(st);
                long n = 0;
                for (Unit u : plan(st, boxName(g.owner(), ch))) {
                    if (used == BARREL_SLOTS) {
                        r.barrels++;
                        used = 0;
                    }
                    used++;
                    n += u.count();
                    if (u.box()) r.boxes++;
                }
                if (n > 0) r.perChannel.put(ch, n);
                r.moved += n;
            }
        }
        return r;
    }

    /**
     * Moves the groups' items into barrels on {@code spots} (in order; a spot no longer free is passed over). Each group
     * starts a new barrel. Never takes an item it did not put into a placed barrel.
     */
    public static Result export(ServerLevel level, List<Group> groups, List<BlockPos> spots) {
        MinecraftServer s = level.getServer();
        Result r = new Result();
        Iterator<BlockPos> next = spots.iterator();
        boolean full = false;
        for (Group g : groups) {
            BarrelBlockEntity barrel = null;
            int used = 0;
            for (VaultData.Channel ch : g.channels()) {
                VaultStorage st = VaultNetwork.storage(s, ch.id);
                if (st == null) {
                    if (VaultNetwork.broken(ch.id)) r.unreadable++;
                    continue;
                }
                if (!st.mayClick()) {
                    if (st.totalItems() > 0) r.busy++;
                    continue;
                }
                r.lockedSlots += lockedSlots(st);
                r.cards += cards(st);
                VaultModel<ItemResource> m = st.model();
                long moved = 0;
                for (Unit u : plan(st, boxName(g.owner(), ch))) {
                    if (!full && (barrel == null || used == BARREL_SLOTS)) {
                        barrel = place(level, next, r);
                        used = 0;
                        if (barrel == null) full = true;
                    }
                    boolean ok = !full;
                    if (ok) for (Take t : u.takes()) if (m.extract(t.slot(), t.key(), t.n(), true) != t.n()) ok = false;
                    if (!ok) {
                        r.left += u.count();
                        continue;
                    }
                    for (Take t : u.takes()) m.extract(t.slot(), t.key(), t.n(), false);
                    barrel.setItem(used++, u.item());
                    barrel.setChanged();
                    moved += u.count();
                    if (u.box()) r.boxes++;
                }
                if (moved > 0) {
                    st.changed();
                    r.perChannel.put(ch, moved);
                    r.moved += moved;
                }
            }
        }
        return r;
    }

    /** Places an empty barrel on the next free spot; null when none is left. */
    private static BarrelBlockEntity place(ServerLevel level, Iterator<BlockPos> spots, Result r) {
        while (spots.hasNext()) {
            BlockPos p = spots.next();
            if (!free(level, p)) continue;
            level.setBlock(p, Blocks.BARREL.defaultBlockState(), 3);
            if (level.getBlockEntity(p) instanceof BarrelBlockEntity b) {
                r.barrels++;
                r.placed.add(p.immutable());
                return b;
            }
        }
        return null;
    }
}
