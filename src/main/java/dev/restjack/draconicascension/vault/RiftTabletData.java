package dev.restjack.draconicascension.vault;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Vault Tablet pairings (job 19, part 2), by tablet id ({@code rift_tablet_id} on the item), saved with the world
 * ({@code data/draconicascension/rift_tablet.dat}). A lost tablet's pairs stay here: {@code /rift vault tablet} lists a
 * player's tablets and moves one's pairs onto the tablet in their hand. A pair names a channel by id, so recolouring a
 * vault (which moves the vault, never the items) keeps the tablet on the same store.
 */
public final class RiftTabletData extends SavedData {
    static final int VERSION = 1;

    public static final class Pair {
        public final UUID channel;
        public boolean favourite;
        public long lastOpen;
        /** The player's own name for the channel on this tablet or terminal ("" = the channel's own name). */
        public String label = "";

        Pair(UUID channel) {
            this.channel = channel;
        }
    }

    public static final class Tablet {
        public UUID owner;
        public String ownerName = "";
        public int tier;
        public final List<Pair> pairs = new ArrayList<>();

        public Pair pair(UUID channel) {
            for (Pair p : pairs) if (p.channel.equals(channel)) return p;
            return null;
        }
    }

    private static final com.mojang.serialization.Codec<RiftTabletData> CODEC = CompoundTag.CODEC.xmap(RiftTabletData::new, RiftTabletData::save);
    static final SavedDataType<RiftTabletData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rift_tablet"),
            () -> new RiftTabletData(new CompoundTag()), CODEC);

    private final Map<UUID, Tablet> tablets = new LinkedHashMap<>();

    private RiftTabletData(CompoundTag tag) {
        tag.getList("tablets").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag t = l.getCompoundOrEmpty(i);
                UUID id = VaultTile.uuid(t.getStringOr("id", ""));
                if (id == null) continue;
                Tablet tb = new Tablet();
                tb.owner = VaultTile.uuid(t.getStringOr("owner", ""));
                tb.ownerName = t.getStringOr("owner_name", "");
                tb.tier = VaultLogic.tier(t.getIntOr("tier", 0));
                t.getList("pairs").ifPresent(pl -> {
                    for (int j = 0; j < pl.size(); j++) {
                        CompoundTag p = pl.getCompoundOrEmpty(j);
                        UUID ch = VaultTile.uuid(p.getStringOr("channel", ""));
                        if (ch == null || tb.pair(ch) != null) continue;
                        Pair pr = new Pair(ch);
                        pr.favourite = p.getBooleanOr("fav", false);
                        pr.lastOpen = p.getLongOr("last", 0L);
                        pr.label = p.getStringOr("label", "");
                        tb.pairs.add(pr);
                    }
                });
                tablets.put(id, tb);
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
        ListTag l = new ListTag();
        for (Map.Entry<UUID, Tablet> e : tablets.entrySet()) {
            Tablet tb = e.getValue();
            CompoundTag c = new CompoundTag();
            c.putString("id", e.getKey().toString());
            if (tb.owner != null) c.putString("owner", tb.owner.toString());
            c.putString("owner_name", tb.ownerName);
            c.putInt("tier", tb.tier);
            ListTag pl = new ListTag();
            for (Pair p : tb.pairs) {
                CompoundTag pc = new CompoundTag();
                pc.putString("channel", p.channel.toString());
                if (p.favourite) pc.putBoolean("fav", true);
                pc.putLong("last", p.lastOpen);
                if (!p.label.isEmpty()) pc.putString("label", p.label);
                pl.add(pc);
            }
            c.put("pairs", pl);
            l.add(c);
        }
        t.put("tablets", l);
        return t;
    }

    public static RiftTabletData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public Tablet tablet(UUID id) {
        return tablets.computeIfAbsent(id, k -> {
            setDirty();
            return new Tablet();
        });
    }

    /**
     * A player's pins, recent opens and labels on one Vault Terminal (design A, 2026-12-05), kept as a tablet entry with
     * no owner under a key made from the terminal's place and the player, so it needs no format of its own. Its pairs
     * are only the channels the player pinned, labelled or opened there.
     * ponytail: a broken terminal's entries stay (a few bytes each); prune by terminal place if that ever matters.
     */
    public Tablet terminal(String dimension, net.minecraft.core.BlockPos pos, UUID player) {
        return tablet(UUID.nameUUIDFromBytes(("terminal|" + dimension + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ() + "|" + player)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    /** The pair for {@code channel}, added when missing. */
    public Pair pairOrAdd(Tablet tb, UUID channel) {
        Pair p = tb.pair(channel);
        if (p == null) {
            p = new Pair(channel);
            tb.pairs.add(p);
            setDirty();
        }
        return p;
    }

    public Tablet find(UUID id) {
        return id == null ? null : tablets.get(id);
    }

    /** A player's tablets, by id (for the recovery command). */
    public Map<UUID, Tablet> of(UUID owner) {
        Map<UUID, Tablet> out = new LinkedHashMap<>();
        for (Map.Entry<UUID, Tablet> e : tablets.entrySet()) if (owner.equals(e.getValue().owner)) out.put(e.getKey(), e.getValue());
        return out;
    }

    /** Moves {@code from}'s pairs onto {@code to} (a lost tablet onto a new one); the old entry is removed. */
    public void move(UUID from, UUID to) {
        Tablet src = tablets.remove(from);
        if (src == null) return;
        Tablet dst = tablet(to);
        for (Pair p : src.pairs) if (dst.pair(p.channel) == null) dst.pairs.add(p);
        setDirty();
    }

    public void changed() {
        setDirty();
    }
}
