package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DraconicAscension;
import com.mojang.datafixers.DataFixer;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import com.mojang.serialization.Dynamic;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * One channel's items (job 19), in its own file {@code data/draconicascension/rift_vault/<uuid>.dat}, loaded on first
 * use. Each slot is saved as {@code ItemResource} plus an int count, never through the ItemStack codec (which caps
 * counts at 99). Encoding uses {@code .result()}, never {@code getOrThrow}, so one bad item can't stop the world from
 * saving. An item that does not load (its mod was removed) keeps its raw NBT, is written back unchanged and its slot is
 * locked: nothing is ever dropped silently.
 * <p>
 * Run 2d (audit findings 7 to 9):
 * <ul>
 * <li>An item that fails to encode on save writes the slot's last good entry (when it was the same item), or else a
 * placeholder with the item's id and count that loads as a locked slot. It is never left out.</li>
 * <li>Each file stores the game's data version; items (and slot memories) from an older version go through the game's
 * item data fixer on load, as a chest's items would.</li>
 * <li>A slot index outside 0 to {@link VaultLogic#MAX_SLOTS} is a bad entry: it is logged and written back unchanged,
 * never used to grow the channel.</li>
 * </ul>
 */
public final class VaultItems extends SavedData {
    /**
     * 1: items. 2 (run 2b): plus slot memory ({@code memory}) and no-sort slots ({@code no_sort}); a version 1 file has
     * neither and loads as is. 3 (run 2d): plus the game's data version ({@code data_version}) and bad entries kept.
     * 4 (run 2g): plus the channel's upgrade cards ({@code cards}: socket and item stack; each card's setup is on the
     * card item). A card that does not load is kept as it was and its socket stays taken.
     */
    static final int VERSION = 4;
    /** The data version of Minecraft 26.1.2, which wrote every file before {@code data_version} was saved. */
    static final int FIRST_DATA_VERSION = 4790;

    final UUID id;
    final VaultModel<ItemResource> model;
    /** Raw saved entries of locked slots, written back as they were. */
    private final Map<Integer, CompoundTag> raw = new TreeMap<>();
    /** Slot memory entries whose item could not be read, written back unchanged (the slot itself works as unkept). */
    private final Map<Integer, CompoundTag> rawMemory = new TreeMap<>();
    /** Entries that could not be placed (a bad slot index or count), written back unchanged so nothing is lost. */
    private final java.util.List<CompoundTag> bad = new java.util.ArrayList<>();
    /** Each slot's last saved entry and the item it was for: written again if that item later fails to encode. */
    private final Map<Integer, LastGood> lastGood = new java.util.HashMap<>();

    private record LastGood(ItemResource item, Tag tag) {}

    /** The channel's upgrade cards by socket (run 2g); EMPTY when the socket is free. */
    final net.minecraft.world.item.ItemStack[] cards = new net.minecraft.world.item.ItemStack[VaultLogic.MAX_CARDS];
    /** Saved cards that could not be loaded, by socket: written back unchanged, the socket stays taken. */
    private final Map<Integer, CompoundTag> rawCards = new TreeMap<>();

    /** What the model needs from an ItemResource: its max stack and its encoded size (cached per kind of item). */
    static final class Items implements VaultModel.Items<ItemResource> {
        private final HolderLookup.Provider registries;
        private final Map<ItemResource, Long> sizes = new ConcurrentHashMap<>();

        Items(HolderLookup.Provider registries) {
            this.registries = registries;
        }

        @Override
        public int maxStack(ItemResource key) {
            return key.isEmpty() ? 64 : key.getMaxStackSize();
        }

        @Override
        public long bytes(ItemResource key) {
            if (key.isEmpty()) return 0;
            Long b = sizes.get(key);
            if (b != null) return b;
            if (sizes.size() > 4096) sizes.clear();
            long size = encode(key, registries.createSerializationContext(NbtOps.INSTANCE)).map(Tag::sizeInBytes).orElse(1 << 20);
            sizes.put(key, size);
            return size;
        }
    }

    static java.util.Optional<Tag> encode(ItemResource r, RegistryOps<Tag> ops) {
        try {
            return ItemResource.CODEC.encodeStart(ops, r).result();
        } catch (RuntimeException e) {
            DraconicAscension.LOG.error("Rift Vault: could not encode {}", r, e);
            return java.util.Optional.empty();
        }
    }

    private VaultItems(UUID id, Items items, CompoundTag tag, HolderLookup.Provider registries, @Nullable DataFixer fixer) {
        this.id = id;
        VaultConfig.Tuning u = VaultConfig.tuning();
        int slots = Math.max(0, Math.min(VaultLogic.MAX_SLOTS, tag.getIntOr("slots", 0)));
        model = new VaultModel<>(items, slots, 1, u.channelBytes(), u.itemBytes());
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        int dataVersion = tag.getIntOr("data_version", FIRST_DATA_VERSION);
        tag.getList("bad").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) if (!l.getCompoundOrEmpty(i).isEmpty()) bad.add(l.getCompoundOrEmpty(i).copy());
        });
        tag.getList("items").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                if (e.isEmpty()) continue;
                int saved = e.getIntOr("slot", -1);
                int count = e.getIntOr("count", 0);
                int slot = count <= 0 ? -1 : model.loadTarget(saved);
                if (slot < 0) {
                    // a bad slot index or count: kept as it is (written back), never used to grow the channel
                    DraconicAscension.LOG.warn("Rift Vault channel {}: kept a bad entry aside (slot {}, count {})", id, saved, count);
                    bad.add(e.copy());
                    continue;
                }
                if (slot != saved) {
                    // two entries for one slot (should not happen): the second went into a new slot at the end
                    DraconicAscension.LOG.warn("Rift Vault channel {}: slot {} saved twice; the second goes to slot {}", id, saved, slot);
                    e = e.copy();
                    e.putInt("slot", slot);
                }
                ItemResource r = null;
                Tag item = fixItem(e.get("item"), dataVersion, fixer);
                if (item != null) {
                    try {
                        r = ItemResource.CODEC.parse(ops, item).result().orElse(null);
                    } catch (RuntimeException ex) {
                        r = null;
                    }
                }
                if (r == null || r.isEmpty()) {
                    DraconicAscension.LOG.warn("Rift Vault channel {}: slot {} holds an item that could not be loaded ({} x{}); it is kept and locked",
                            id, slot, item, count);
                    raw.put(slot, e.copy());
                    model.lock(slot, count, e.sizeInBytes());
                    continue;
                }
                model.set(slot, r, count);
                if (dataVersion >= currentDataVersion()) lastGood.put(slot, new LastGood(r, item.copy()));
            }
        });
        int version = tag.getIntOr("version", 1);
        if (version > VERSION) DraconicAscension.LOG.warn("Rift Vault channel {} is version {}, newer than this mod's {}; reading what it knows", id, version, VERSION);
        // version 2: slot memory and no-sort slots, which run 2f calls pins (settings, not items)
        tag.getList("memory").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                int slot = e.getIntOr("slot", -1);
                if (slot < 0 || slot >= model.size()) continue;
                ItemResource r = null;
                Tag item = fixItem(e.get("item"), dataVersion, fixer);
                if (item != null) {
                    try {
                        r = ItemResource.CODEC.parse(ops, item).result().orElse(null);
                    } catch (RuntimeException ex) {
                        r = null;
                    }
                }
                if (r == null || r.isEmpty() || !model.setMemory(slot, r)) rawMemory.put(slot, e.copy());
            }
        });
        for (int slot : tag.getIntArray("no_sort").orElse(new int[0])) model.setPinned(slot, true); // run 2f: the old no-sort marks are pins (same key)
        java.util.Arrays.fill(cards, net.minecraft.world.item.ItemStack.EMPTY);
        tag.getList("cards").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                int socket = e.getIntOr("socket", -1);
                if (socket < 0 || socket >= VaultLogic.MAX_CARDS || !cards[socket].isEmpty() || rawCards.containsKey(socket)) {
                    DraconicAscension.LOG.warn("Rift Vault channel {}: kept a card entry with a bad socket aside ({})", id, socket);
                    bad.add(e.copy());
                    continue;
                }
                net.minecraft.world.item.ItemStack card = net.minecraft.world.item.ItemStack.EMPTY;
                Tag item = fixItem(e.get("item"), dataVersion, fixer);
                if (item != null) {
                    try {
                        card = net.minecraft.world.item.ItemStack.CODEC.parse(ops, item).result().orElse(net.minecraft.world.item.ItemStack.EMPTY);
                    } catch (RuntimeException ex) {
                        card = net.minecraft.world.item.ItemStack.EMPTY;
                    }
                }
                if (card.isEmpty()) {
                    DraconicAscension.LOG.warn("Rift Vault channel {}: card socket {} holds a card that could not be loaded ({}); it is kept", id, socket, item);
                    rawCards.put(socket, e.copy());
                } else cards[socket] = card;
            }
        });
    }

    /** Whether a socket is taken by a card that could not be loaded (it can't be used, taken out or replaced). */
    boolean cardLocked(int socket) {
        return rawCards.containsKey(socket);
    }

    private CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
        t.putInt("data_version", currentDataVersion());
        t.putString("id", id.toString());
        t.putInt("slots", model.size());
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag l = new ListTag();
        for (int i = 0; i < model.size(); i++) {
            if (model.isLocked(i)) {
                CompoundTag e = raw.get(i);
                if (e != null) l.add(e.copy());
                continue;
            }
            ItemResource r = model.key(i);
            if (r == null) {
                lastGood.remove(i);
                continue;
            }
            CompoundTag e = new CompoundTag();
            e.putInt("slot", i);
            e.putInt("count", model.count(i));
            var enc = encode(r, ops);
            LastGood last = lastGood.get(i);
            if (enc.isPresent()) {
                e.put("item", enc.get());
                lastGood.put(i, new LastGood(r, enc.get()));
            } else if (last != null && last.item().equals(r)) {
                // should not happen for an item that is in the game: the slot's last good entry for this same item
                DraconicAscension.LOG.error("Rift Vault channel {}: slot {} ({} x{}) could not be encoded; its last saved entry is written", id, i, r, model.count(i));
                e.put("item", last.tag().copy());
            } else {
                // no good entry for it: a placeholder with its id and count, which loads as a locked slot an op can see
                DraconicAscension.LOG.error("Rift Vault channel {}: slot {} ({} x{}) could not be saved; written as a placeholder (it loads locked)",
                        id, i, r, model.count(i));
                e.putString("unsaved_item", String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem())));
            }
            l.add(e);
        }
        t.put("items", l);
        if (!bad.isEmpty()) {
            ListTag b = new ListTag();
            for (CompoundTag e : bad) b.add(e.copy());
            t.put("bad", b);
        }
        ListTag mem = new ListTag();
        java.util.List<Integer> noSort = new java.util.ArrayList<>();
        for (int i = 0; i < model.size(); i++) {
            if (model.pinned(i)) noSort.add(i);
            ItemResource m = model.memory(i);
            if (m == null) {
                CompoundTag e = rawMemory.get(i);
                if (e != null) mem.add(e.copy());
                continue;
            }
            var enc = encode(m, ops);
            if (enc.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("slot", i);
            e.put("item", enc.get());
            mem.add(e);
        }
        if (!mem.isEmpty()) t.put("memory", mem);
        if (!noSort.isEmpty()) t.putIntArray("no_sort", noSort.stream().mapToInt(Integer::intValue).toArray());
        ListTag cl = new ListTag();
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
            CompoundTag raw = rawCards.get(i);
            if (raw != null) {
                cl.add(raw.copy());
                continue;
            }
            if (cards[i] == null || cards[i].isEmpty()) continue;
            Tag enc;
            try {
                enc = net.minecraft.world.item.ItemStack.CODEC.encodeStart(ops, cards[i]).result().orElse(null);
            } catch (RuntimeException ex) {
                enc = null;
            }
            CompoundTag e = new CompoundTag();
            e.putInt("socket", i);
            if (enc != null) e.put("item", enc);
            else {
                // never lose a card silently: its id, which loads as a kept (locked) entry an op can see
                DraconicAscension.LOG.error("Rift Vault channel {}: card in socket {} ({}) could not be saved; written as a placeholder", id, i, cards[i]);
                e.putString("unsaved_item", String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(cards[i].getItem())));
            }
            cl.add(e);
        }
        if (!cl.isEmpty()) t.put("cards", cl);
        return t;
    }

    static Identifier fileId(UUID id) {
        return Identifier.fromNamespaceAndPath(MODID, "rift_vault/" + id);
    }

    /**
     * The file's type. It has no vanilla data-fix type (NeoForge allows none, and vanilla's saved-data fixers don't know
     * this layout); the items are fixed one by one on load instead ({@link #fixItem}).
     */
    static SavedDataType<VaultItems> type(UUID id, Items items, HolderLookup.Provider registries, @Nullable DataFixer fixer) {
        var codec = CompoundTag.CODEC.xmap(t -> new VaultItems(id, items, t, registries, fixer), d -> d.save(registries));
        return new SavedDataType<>(fileId(id), () -> new VaultItems(id, items, new CompoundTag(), registries, fixer), codec);
    }

    static int currentDataVersion() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    /**
     * An item saved by an older game version, brought up to date by the game's item fixer (run 2d, audit finding 8). The
     * saved item has no count (ItemResource), so one is lent for the fixer and taken off again. Unchanged when it is
     * current, not a compound, or the fixer fails (then it may load locked, and is kept).
     */
    static @Nullable Tag fixItem(@Nullable Tag item, int from, @Nullable DataFixer fixer) {
        if (fixer == null || !(item instanceof CompoundTag c) || from >= currentDataVersion()) return item;
        try {
            CompoundTag t = c.copy();
            boolean hadCount = t.contains("count");
            if (!hadCount) t.putInt("count", 1);
            Tag fixed = fixer.update(References.ITEM_STACK, new Dynamic<Tag>(NbtOps.INSTANCE, t), from, currentDataVersion()).getValue();
            if (!(fixed instanceof CompoundTag out)) return item;
            if (!hadCount) out.remove("count");
            return out;
        } catch (RuntimeException e) {
            DraconicAscension.LOG.warn("Rift Vault: could not update an item saved by data version {}: {}", from, item, e);
            return item;
        }
    }

    /** The channel file on disk, to tell "new channel" from "file there but unreadable". */
    static Path file(MinecraftServer server, UUID id) {
        return fileId(id).withSuffix(".dat").resolveAgainst(server.getWorldPath(LevelResource.DATA));
    }

    /**
     * The channel's items: loaded, or made empty when it has no file yet. Null when a file is there but could not be
     * read: then nothing is created, so the file is never overwritten with an empty channel.
     */
    static VaultItems load(MinecraftServer server, UUID id, Items items) {
        var storage = server.getDataStorage();
        var type = type(id, items, server.registryAccess(), server.getFixerUpper());
        VaultItems d = storage.get(type);
        if (d != null) return d;
        if (Files.exists(file(server, id))) {
            DraconicAscension.LOG.error("Rift Vault channel {}: its file {} is there but could not be read. The channel is locked and the file is left alone; "
                    + "restore it from a backup and restart.", id, file(server, id));
            return null;
        }
        return storage.computeIfAbsent(type);
    }

    /** A slot's memory was set or cleared by a player: an unreadable old entry for it is dropped. */
    void memoryChanged(int slot) {
        rawMemory.remove(slot);
        setDirty();
    }

    public void changed() {
        setDirty();
    }
}
