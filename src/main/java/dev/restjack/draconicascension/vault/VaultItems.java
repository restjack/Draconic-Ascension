package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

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
 */
public final class VaultItems extends SavedData {
    /** 1: items. 2 (run 2b): plus slot memory ({@code memory}) and no-sort slots ({@code no_sort}); a version 1 file has neither and loads as is. */
    static final int VERSION = 2;

    final UUID id;
    final VaultModel<ItemResource> model;
    /** Raw saved entries of locked slots, written back as they were. */
    private final Map<Integer, CompoundTag> raw = new TreeMap<>();
    /** Slot memory entries whose item could not be read, written back unchanged (the slot itself works as unkept). */
    private final Map<Integer, CompoundTag> rawMemory = new TreeMap<>();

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

    private VaultItems(UUID id, Items items, CompoundTag tag, HolderLookup.Provider registries) {
        this.id = id;
        VaultConfig.Tuning u = VaultConfig.tuning();
        int slots = Math.max(0, tag.getIntOr("slots", 0));
        model = new VaultModel<>(items, slots, 1, u.channelBytes(), u.itemBytes());
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.getList("items").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                int slot = e.getIntOr("slot", -1);
                int count = e.getIntOr("count", 0);
                if (slot < 0 || count <= 0) {
                    if (!e.isEmpty()) DraconicAscension.LOG.warn("Rift Vault channel {}: skipped a bad entry {}", id, e);
                    continue;
                }
                if (slot >= model.size()) model.grow(slot + 1);
                if (!model.isEmpty(slot)) {
                    // two entries for one slot (should not happen): the second goes into a new slot at the end
                    DraconicAscension.LOG.warn("Rift Vault channel {}: slot {} saved twice; the second goes to slot {}", id, slot, model.size());
                    slot = model.size();
                    model.grow(slot + 1);
                    e = e.copy();
                    e.putInt("slot", slot);
                }
                ItemResource r = null;
                Tag item = e.get("item");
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
            }
        });
        int version = tag.getIntOr("version", 1);
        if (version > VERSION) DraconicAscension.LOG.warn("Rift Vault channel {} is version {}, newer than this mod's {}; reading what it knows", id, version, VERSION);
        // version 2: slot memory and no-sort slots (settings, not items)
        tag.getList("memory").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                int slot = e.getIntOr("slot", -1);
                if (slot < 0 || slot >= model.size()) continue;
                ItemResource r = null;
                Tag item = e.get("item");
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
        for (int slot : tag.getIntArray("no_sort").orElse(new int[0])) model.setNoSort(slot, true);
    }

    private CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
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
            if (r == null) continue;
            var enc = encode(r, ops);
            if (enc.isEmpty()) {
                // should not happen for an item that is in the game; keep the slot's count and id so an op can see it
                DraconicAscension.LOG.error("Rift Vault channel {}: slot {} ({} x{}) could not be saved", id, i, r, model.count(i));
                continue;
            }
            CompoundTag e = new CompoundTag();
            e.putInt("slot", i);
            e.putInt("count", model.count(i));
            e.put("item", enc.get());
            l.add(e);
        }
        t.put("items", l);
        ListTag mem = new ListTag();
        java.util.List<Integer> noSort = new java.util.ArrayList<>();
        for (int i = 0; i < model.size(); i++) {
            if (model.noSort(i)) noSort.add(i);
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
        return t;
    }

    static Identifier fileId(UUID id) {
        return Identifier.fromNamespaceAndPath(MODID, "rift_vault/" + id);
    }

    static SavedDataType<VaultItems> type(UUID id, Items items, HolderLookup.Provider registries) {
        var codec = CompoundTag.CODEC.xmap(t -> new VaultItems(id, items, t, registries), d -> d.save(registries));
        return new SavedDataType<>(fileId(id), () -> new VaultItems(id, items, new CompoundTag(), registries), codec);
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
        var type = type(id, items, server.registryAccess());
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
