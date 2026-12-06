package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Rift Vault index (job 19): every channel's key, name, tier, slots, members and item counts, but no items. Saved
 * with the world ({@code data/draconicascension/rift_vault.dat}); each channel's items (and, from run 2g, its upgrade
 * cards) are in their own file ({@link VaultItems}), loaded on first use. Versioned.
 * <p>
 * Version 2 (run 2g): each tier is its own channel, so the key carries the tier. A version 1 channel's key takes its
 * saved tier (the highest tier ever placed on it); its lower-tier vaults then join their own tier's channel (empty)
 * when they load. Each such channel is marked for the free stack card check ({@link Channel#freeCardCheck}), done when
 * its items file is first loaded. Also new: {@code doubled} (a double vault was placed on it: twice the slots, for good)
 * and a short card summary for lists.
 */
public final class VaultData extends SavedData {
    /** One channel, as the index knows it. */
    public static final class Channel {
        public final UUID id;
        public VaultKey key;
        /** A label for screens, Jade and the tablet. Not part of the key. */
        public String name = "";
        /** The key's tier (run 2g; before, the highest tier ever placed on it), and the slots it has (only grows). */
        public int tier, slots;
        /** A double vault was placed on it (run 2g): twice the tier's slots, kept after a half is broken. */
        public boolean doubled;
        /** Run 2g migration: give a free stack card if a slot is over one stack, when the items file is first loaded. */
        public boolean freeCardCheck;
        /** Card summary for lists while the items file isn't loaded: stacks per slot, and a bit per card kind. */
        public int cardMultiplier = 1, cardMask;
        public long created;
        /** Placed vaults: "dimension|x|y|z". */
        public final Set<String> members = new LinkedHashSet<>();
        /** The key owner's or team's name when the channel was made or last re-keyed (for lists of offline owners). */
        public String ownerName = "";
        /** Counts from the last change, for lists (the items file is the truth). */
        public long items;
        public int used;

        Channel(UUID id, VaultKey key) {
            this.id = id;
            this.key = key;
        }

        public boolean orphan() {
            return members.isEmpty() && items > 0;
        }

        public String shortId() {
            return id.toString().substring(0, 8);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id.toString());
            t.putString("key", key.asString());
            t.putString("name", name);
            t.putInt("tier", tier);
            t.putInt("slots", slots);
            if (doubled) t.putBoolean("doubled", true);
            if (freeCardCheck) t.putBoolean("free_card_check", true);
            t.putInt("card_mult", cardMultiplier);
            t.putInt("card_mask", cardMask);
            t.putLong("created", created);
            t.putString("owner_name", ownerName);
            t.putLong("items", items);
            t.putInt("used", used);
            ListTag m = new ListTag();
            for (String s : members) m.add(StringTag.valueOf(s));
            t.put("members", m);
            return t;
        }

        static Channel load(CompoundTag t, int version) {
            UUID id;
            try {
                id = UUID.fromString(t.getStringOr("id", ""));
            } catch (IllegalArgumentException e) {
                return null;
            }
            int savedTier = VaultLogic.tier(t.getIntOr("tier", 0));
            // version 1 keys have no tier: the channel's saved tier (its highest vault) becomes its key's tier
            VaultKey key = VaultMigration.key(t.getStringOr("key", ""), savedTier);
            if (key == null) {
                DraconicAscension.LOG.error("Rift Vault channel {} has an unreadable key '{}'; it is kept as an orphan for /rift vault move", id, t.getStringOr("key", ""));
                // a key nobody can reach, so the items stay safe until an op re-keys it
                key = new VaultKey(VaultKey.Scope.PERSONAL, id, 0, 0, 0, savedTier);
            }
            Channel c = new Channel(id, key);
            c.name = t.getStringOr("name", "");
            c.tier = key.tier();
            c.doubled = t.getBooleanOr("doubled", false);
            c.freeCardCheck = VaultMigration.freeCardCheck(version, t.getBooleanOr("free_card_check", false));
            c.cardMultiplier = Math.max(1, t.getIntOr("card_mult", 1));
            c.cardMask = t.getIntOr("card_mask", 0);
            c.slots = Math.max(0, t.getIntOr("slots", 0));
            c.created = t.getLongOr("created", 0L);
            c.ownerName = t.getStringOr("owner_name", "");
            c.items = Math.max(0, t.getLongOr("items", 0L));
            c.used = Math.max(0, t.getIntOr("used", 0));
            t.getList("members").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    String s = l.getStringOr(i, "");
                    if (!s.isEmpty()) c.members.add(s);
                }
            });
            return c;
        }
    }

    static final int VERSION = VaultMigration.INDEX_VERSION;
    private static final com.mojang.serialization.Codec<VaultData> CODEC = CompoundTag.CODEC.xmap(VaultData::new, VaultData::save);
    static final SavedDataType<VaultData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rift_vault"),
            () -> new VaultData(new CompoundTag()), CODEC);

    private final Map<UUID, Channel> channels = new LinkedHashMap<>();
    private final Map<VaultKey, UUID> byKey = new HashMap<>();

    private VaultData(CompoundTag tag) {
        int version = tag.getIntOr("version", VERSION);
        if (version > VERSION) DraconicAscension.LOG.warn("Rift Vault index is version {}, newer than this mod's {}; reading what it knows", version, VERSION);
        if (version < 2 && tag.contains("channels"))
            DraconicAscension.LOG.info("Rift Vault index version {}: each channel now keeps its tier in its key (run 2g)", version);
        tag.getList("channels").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                Channel c = Channel.load(l.getCompoundOrEmpty(i), version);
                if (c == null || channels.containsKey(c.id)) continue;
                if (byKey.containsKey(c.key)) {
                    // two channels claim one key (should not happen): the second keeps its items behind a key nobody reaches
                    DraconicAscension.LOG.error("Rift Vault channels {} and {} share key {}; {} is kept as an orphan", byKey.get(c.key), c.id, c.key, c.id);
                    c.key = new VaultKey(VaultKey.Scope.PERSONAL, c.id, 0, 0, 0, c.tier);
                }
                channels.put(c.id, c);
                byKey.put(c.key, c.id);
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
        ListTag l = new ListTag();
        for (Channel c : channels.values()) l.add(c.save());
        t.put("channels", l);
        return t;
    }

    /**
     * The index. When its file is there but can't be read, a copy is kept next to it ({@code rift_vault.dat.unreadable-<time>})
     * before a new, empty index is made, so an op can restore it; the channels' own item files are never touched.
     */
    static VaultData get(MinecraftServer server) {
        var storage = server.getDataStorage();
        VaultData d = storage.get(TYPE);
        if (d != null) return d;
        java.nio.file.Path file = TYPE.id().withSuffix(".dat").resolveAgainst(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATA));
        if (java.nio.file.Files.exists(file)) {
            java.nio.file.Path copy = file.resolveSibling(file.getFileName() + ".unreadable-" + System.currentTimeMillis());
            try {
                java.nio.file.Files.copy(file, copy);
                DraconicAscension.LOG.error("Rift Vault index {} could not be read; kept a copy as {} and started a new index. The channels' item files are untouched.",
                        file, copy);
            } catch (java.io.IOException e) {
                DraconicAscension.LOG.error("Rift Vault index {} could not be read, nor copied", file, e);
            }
        }
        return storage.computeIfAbsent(TYPE);
    }

    public Channel channel(UUID id) {
        return id == null ? null : channels.get(id);
    }

    public Channel byKey(VaultKey key) {
        UUID id = key == null ? null : byKey.get(key);
        return id == null ? null : channels.get(id);
    }

    public List<Channel> all() {
        return new ArrayList<>(channels.values());
    }

    Channel create(VaultKey key, int slots, String ownerName, long now) {
        Channel c = new Channel(UUID.randomUUID(), key);
        c.tier = key.tier();
        c.slots = slots;
        c.ownerName = ownerName == null ? "" : ownerName;
        c.created = now;
        channels.put(c.id, c);
        byKey.put(key, c.id);
        setDirty();
        return c;
    }

    /** Gives a channel a new key; refused (false) when another channel has it. */
    boolean rekey(Channel c, VaultKey key) {
        UUID other = byKey.get(key);
        if (other != null && !other.equals(c.id)) return false;
        byKey.remove(c.key);
        c.key = key;
        c.tier = key.tier();
        byKey.put(key, c.id);
        setDirty();
        return true;
    }

    void remove(Channel c) {
        channels.remove(c.id);
        byKey.remove(c.key, c.id);
        setDirty();
    }

    public void changed() {
        setDirty();
    }
}
