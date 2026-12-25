package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.Alerts;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Every Rift Tank channel (#11), saved with the world ({@code data/draconicascension_rift_tank.dat}): per channel key
 * its fluids, liquid XP, home dimension, member tanks, Spill target, alert setting and the last hour's levels. Kept
 * apart from the Vault's index, so a tank and a vault with the same colours are two stores. Versioned (1).
 * <p>
 * A fluid that can't be read (its mod is gone) keeps its saved data, is written back as it was and freezes its slot.
 */
public final class TankChannels extends SavedData {
    public static final int VERSION = 1;

    /** One channel: its fluids and settings. Changes go through {@link #journal} so pipe transactions can roll back. */
    public static final class Channel {
        public final String key;
        public final int tier;
        public final TankStore<FluidResource> store;
        /** Liquid XP in points (#11). */
        public long xp;
        /** Shared power pool in OP: any tank on the channel fills it, every tank pays from it. */
        public long op;
        /** Stable id: what a Vault Tablet pair names (#11, picks 3 and 17). */
        public java.util.UUID id = java.util.UUID.randomUUID();
        /** "minecraft:overworld": the first tank's dimension (#16). */
        public String home = "";
        /** "dimension|x|y|z" of every tank on it. */
        public final Set<String> members = new LinkedHashSet<>();
        /** Spill target colours (#2), or null. */
        public int @Nullable [] spill;
        /** Ward alert (#14). */
        public boolean alertOn, alertAbove = true;
        public int alertPct = 90;
        public final transient Alerts.Edge edge = new Alerts.Edge();
        /** Per slot: fill percent once a minute, oldest first by {@link #histAt} (#17). */
        public byte[][] history = new byte[0][];
        public int histAt;
        TankChannels owner;
        public final Journal journal = new Journal();
        /** Game time a tank on it last held a Remote Range card (the Bucket Card then works anywhere). */
        public transient long rangeSeen = Long.MIN_VALUE / 2;
        /** Game time of the last level sample and alert check (one per channel, whichever tank ticks first). */
        public transient long sampledAt = -1, alertAt = -1;
        /** Who turned the alert on (gets it). */
        public java.util.UUID alertTo;

        Channel(String key, int tier, int slots, long capacity) {
            this.key = key;
            this.tier = tier;
            this.store = new TankStore<>(slots, capacity);
        }

        /** The Vault key this channel's tanks share (its key without the "@dimension" of a one-dimension tier), or null. */
        public @Nullable dev.restjack.draconicascension.vault.VaultKey vaultKey() {
            try {
                int at = key.indexOf('@');
                return dev.restjack.draconicascension.vault.VaultKey.parse(at < 0 ? key : key.substring(0, at));
            } catch (RuntimeException e) {
                return null;
            }
        }

        public void changed() {
            if (owner != null) owner.setDirty();
        }

        /**
         * #449: nothing worth keeping: no tank on it, no fluid, XP or OP, and every setting as new (no lock, Spill,
         * overflow or alert). Such a channel is dropped; the next tank with its key makes it again, the same as new.
         */
        public boolean unused() {
            if (!members.isEmpty() || xp > 0 || op > 0 || spill != null || alertOn) return false;
            for (int i = 0; i < store.size(); i++) {
                TankStore.Slot<FluidResource> sl = store.slot(i);
                if (sl.amount > 0 || sl.raw != null || sl.lock != null || sl.overflow != TankLogic.STOP) return false;
            }
            return true;
        }

        /**
         * Records each slot's fill percent (#17); called once a minute. Marks the data changed only when the saved
         * history really changes (#386, see {@link TankLogic#writeSample}), so idle tanks don't rewrite the file.
         */
        public void sample() {
            int n = store.size();
            boolean resized = history.length != n;
            history = TankLogic.historyRows(history, n);
            int[] pct = new int[n];
            for (int i = 0; i < n; i++) pct[i] = TankLogic.percent(store.slot(i).amount, store.capacity());
            boolean dirty = TankLogic.writeSample(history, histAt, pct);
            histAt = (histAt + 1) % TankLogic.SAMPLES;
            if (resized || dirty) changed();
        }

        /** #675: Sort ({@code TankStore.sort}): the level history rows move with their slots. */
        public int[] sort() {
            int[] to = store.sort();
            history = TankLogic.movedRows(TankLogic.historyRows(history, store.size()), to);
            changed();
            return to;
        }

        /** Pipe transactions: the slots and XP as they were, put back on a rollback. */
        public final class Journal extends SnapshotJournal<Object[]> {
            public void touch(net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
                updateSnapshots(tx);
            }

            @Override
            protected Object[] createSnapshot() {
                return new Object[]{store.snapshot(), xp};
            }

            @Override
            protected void revertToSnapshot(Object[] snap) {
                store.restore((Object[]) snap[0]);
                xp = (Long) snap[1];
            }

            @Override
            protected void onRootCommit(Object[] original) {
                // #386: a transaction that moved nothing leaves the saved data alone
                if (!store.matches((Object[]) original[0]) || xp != (Long) original[1]) changed();
            }
        }
    }

    private final Map<String, Channel> channels = new LinkedHashMap<>();

    public static TankChannels get(MinecraftServer server) {
        HolderLookup.Provider reg = server.registryAccess();
        SavedDataType<TankChannels> type = new SavedDataType<>(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_tank"),
                TankChannels::new, CompoundTag.CODEC.xmap(t -> load(t, reg), d -> d.save(reg)));
        return server.getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(type);
    }

    public @Nullable Channel find(String key) {
        return channels.get(key);
    }

    /** The channel for {@code key}, made when missing; its slots grow to the tier's number and the capacity follows the config. */
    public Channel channel(String key, int tier, TankLogic.Tuning u) {
        Channel c = channels.get(key);
        if (c == null) {
            c = new Channel(key, tier, u.fluids(tier), u.capacity(tier));
            c.owner = this;
            channels.put(key, c);
            setDirty();
        }
        if (c.store.size() < u.fluids(tier)) {
            c.store.grow(u.fluids(tier));
            setDirty();
        }
        if (c.store.capacity() != u.capacity(tier)) {
            c.store.setCapacity(u.capacity(tier));
            setDirty();
        }
        return c;
    }

    public @Nullable Channel byId(java.util.UUID id) {
        for (Channel c : channels.values()) if (c.id.equals(id)) return c;
        return null;
    }

    public Map<String, Channel> all() {
        return channels;
    }

    /** #449: drops {@code c} when it is {@link Channel#unused} (its last tank left). True when it went. */
    public boolean forgetIfUnused(@Nullable Channel c) {
        if (c == null || !c.unused() || channels.get(c.key) != c) return false;
        channels.remove(c.key);
        setDirty();
        return true;
    }

    // ------------------------------------------------------------------ save

    private static CompoundTag slotTag(TankStore.Slot<FluidResource> s, RegistryOps<Tag> ops) {
        CompoundTag t = new CompoundTag();
        if (s.raw instanceof Tag raw) t.put("raw", raw.copy());
        else if (s.fluid != null && s.amount > 0) {
            FluidResource.CODEC.encodeStart(ops, s.fluid).result().ifPresent(f -> t.put("f", f));
            t.putLong("a", s.amount);
        }
        if (s.lock != null) FluidResource.CODEC.encodeStart(ops, s.lock).result().ifPresent(f -> t.put("lock", f));
        if (s.overflow != TankLogic.STOP) t.putInt("of", s.overflow);
        return t;
    }

    private static void readSlot(TankStore.Slot<FluidResource> s, CompoundTag t, RegistryOps<Tag> ops) {
        if (t.contains("raw")) {
            // #675: a slot frozen while its fluid's mod was missing is read again; it stays frozen only while the fluid
            // still does not parse (the inner tag is the slot as it was saved before the freeze)
            if (t.get("raw") instanceof CompoundTag inner && !inner.contains("raw")) readSlot(s, inner, ops);
            else s.raw = t.get("raw").copy();
            return;
        }
        Tag f = t.get("f");
        if (f != null) {
            FluidResource r = FluidResource.CODEC.parse(ops, f).result().orElse(null);
            if (r == null || r.isEmpty()) {
                // the fluid's mod is gone: keep its data, freeze the slot (nothing lost)
                CompoundTag raw = t.copy();
                s.raw = raw;
                return;
            }
            s.fluid = r;
            s.amount = Math.max(0, t.getLongOr("a", 0L));
        }
        Tag l = t.get("lock");
        if (l != null) s.lock = FluidResource.CODEC.parse(ops, l).result().filter(r -> !r.isEmpty()).orElse(null);
        s.overflow = Math.floorMod(t.getIntOr("of", TankLogic.STOP), TankLogic.OVERFLOWS);
    }

    CompoundTag save(HolderLookup.Provider reg) {
        RegistryOps<Tag> ops = reg.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag root = new CompoundTag();
        root.putInt("version", VERSION);
        ListTag list = new ListTag();
        for (Channel c : channels.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("key", c.key);
            t.putInt("tier", c.tier);
            t.putLong("cap", c.store.capacity());
            ListTag slots = new ListTag();
            for (int i = 0; i < c.store.size(); i++) slots.add(slotTag(c.store.slot(i), ops));
            t.put("slots", slots);
            if (c.xp > 0) t.putLong("xp", c.xp);
            if (c.op > 0) t.putLong("op", c.op);
            t.putString("id", c.id.toString());
            t.putString("home", c.home);
            ListTag m = new ListTag();
            for (String s : c.members) m.add(StringTag.valueOf(s));
            t.put("members", m);
            if (c.spill != null) t.putIntArray("spill", c.spill.clone());
            t.putBoolean("alert", c.alertOn);
            t.putBoolean("above", c.alertAbove);
            t.putInt("pct", c.alertPct);
            if (c.alertTo != null) t.putString("alert_to", c.alertTo.toString());
            ListTag h = new ListTag();
            for (byte[] row : c.history) h.add(new net.minecraft.nbt.ByteArrayTag(row.clone()));
            t.put("hist", h);
            t.putInt("hist_at", c.histAt);
            list.add(t);
        }
        root.put("channels", list);
        return root;
    }

    static TankChannels load(CompoundTag root, HolderLookup.Provider reg) {
        RegistryOps<Tag> ops = reg.createSerializationContext(NbtOps.INSTANCE);
        TankChannels d = new TankChannels();
        for (Tag e : root.getList("channels").orElseGet(ListTag::new)) {
            if (!(e instanceof CompoundTag t)) continue;
            String key = t.getStringOr("key", "");
            if (key.isEmpty()) continue;
            ListTag slots = t.getList("slots").orElseGet(ListTag::new);
            Channel c = new Channel(key, TankLogic.tier(t.getIntOr("tier", 0)), slots.size(), Math.max(0, t.getLongOr("cap", 0L)));
            c.owner = d;
            for (int i = 0; i < slots.size(); i++) if (slots.get(i) instanceof CompoundTag st) readSlot(c.store.slot(i), st, ops);
            c.xp = Math.max(0, t.getLongOr("xp", 0L));
            c.op = Math.max(0, t.getLongOr("op", 0L));
            try {
                String id = t.getStringOr("id", "");
                if (!id.isEmpty()) c.id = java.util.UUID.fromString(id);
            } catch (IllegalArgumentException ignored) {
            }
            c.home = t.getStringOr("home", "");
            for (Tag m : t.getList("members").orElseGet(ListTag::new)) m.asString().ifPresent(c.members::add);
            t.getIntArray("spill").filter(a -> a.length == 3).ifPresent(a -> c.spill = a);
            c.alertOn = t.getBooleanOr("alert", false);
            c.alertAbove = t.getBooleanOr("above", true);
            c.alertPct = Math.clamp(t.getIntOr("pct", 90), 0, 100);
            try {
                String to = t.getStringOr("alert_to", "");
                c.alertTo = to.isEmpty() ? null : java.util.UUID.fromString(to);
            } catch (IllegalArgumentException ignored) {
                c.alertTo = null;
            }
            ListTag h = t.getList("hist").orElseGet(ListTag::new);
            c.history = new byte[h.size()][];
            for (int i = 0; i < h.size(); i++) {
                byte[] row = h.get(i) instanceof net.minecraft.nbt.ByteArrayTag b ? b.getAsByteArray() : new byte[0];
                c.history[i] = row.length == TankLogic.SAMPLES ? row : new byte[TankLogic.SAMPLES];
            }
            c.histAt = Math.floorMod(t.getIntOr("hist_at", 0), TankLogic.SAMPLES);
            if (c.unused()) continue; // #449: left behind before unused channels were dropped
            d.channels.put(key, c);
        }
        return d;
    }
}
