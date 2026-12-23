package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * #547: every Ward Crystal the server has seen, so {@code /da ward list} also finds wards whose chunk is not loaded
 * (a player who has gone). {@link WardIndex} only holds loaded crystals. One small entry per crystal, saved as
 * data/draconicascension_wards.dat in the Overworld: key "dimension|x,y,z", value the owner's name and the tier.
 * A crystal adds itself when it loads or changes ({@link WardCrystalTile}'s reindex) and leaves when it is broken.
 * A crystal from before #547 shows up once its chunk has loaded once.
 */
public final class WardRegistry extends SavedData {
    private static final SavedDataType<WardRegistry> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "wards"),
            WardRegistry::new, CompoundTag.CODEC.xmap(WardRegistry::new, r -> r.tag));

    /** One known crystal. */
    public record Known(String dim, BlockPos pos, String owner, int tier) {}

    private final CompoundTag tag;

    private WardRegistry() {
        this(new CompoundTag());
    }

    private WardRegistry(CompoundTag tag) {
        this.tag = tag.copy();
    }

    public static WardRegistry get(MinecraftServer server) {
        return server.getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(TYPE);
    }

    static String key(String dim, BlockPos p) {
        return dim + "|" + p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** The crystal is here: add or update its entry (marks the file changed only when something differs). */
    static void seen(WardCrystalTile t) {
        if (!(t.getLevel() instanceof ServerLevel sl) || sl.getServer() == null || sl.getServer().overworld() == null) return;
        try {
            get(sl.getServer()).put(sl.dimension().identifier().toString(), t.getBlockPos(), t.accessOwnerName(), t.getTier());
        } catch (RuntimeException e) {
            DraconicAscension.LOG.warn("Ward Crystal list could not note a crystal: {}", e.toString());
        }
    }

    /** The crystal was broken: drop its entry. */
    static void gone(WardCrystalTile t) {
        if (t.getLevel() instanceof ServerLevel sl) gone(sl, t.getBlockPos());
    }

    /** #663: the crystal at this spot is gone however it went (explosion, /setblock, a block breaker). Safe to call twice. */
    static void gone(ServerLevel sl, BlockPos pos) {
        if (sl.getServer() == null || sl.getServer().overworld() == null) return;
        try {
            get(sl.getServer()).remove(sl.dimension().identifier().toString(), pos);
        } catch (RuntimeException e) {
            DraconicAscension.LOG.warn("Ward Crystal list could not drop a crystal: {}", e.toString());
        }
    }

    public void put(String dim, BlockPos pos, String owner, int tier) {
        String k = key(dim, pos);
        CompoundTag e = tag.getCompoundOrEmpty(k);
        String name = owner == null ? "" : owner;
        if (tag.contains(k) && e.getStringOr("o", "").equals(name) && e.getIntOr("t", -1) == tier) return;
        CompoundTag n = new CompoundTag();
        n.putString("o", name);
        n.putInt("t", tier);
        tag.put(k, n);
        setDirty();
    }

    public void remove(String dim, BlockPos pos) {
        if (tag.contains(key(dim, pos))) {
            tag.remove(key(dim, pos));
            setDirty();
        }
    }

    /** Every known crystal; entries that don't parse are skipped. */
    public List<Known> all() {
        List<Known> out = new ArrayList<>();
        for (String k : tag.keySet()) {
            int bar = k.lastIndexOf('|');
            if (bar <= 0) continue;
            String[] xyz = k.substring(bar + 1).split(",");
            if (xyz.length != 3) continue;
            try {
                BlockPos p = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                CompoundTag e = tag.getCompoundOrEmpty(k);
                out.add(new Known(k.substring(0, bar), p, e.getStringOr("o", ""), e.getIntOr("t", 0)));
            } catch (NumberFormatException ignored) {
                // a damaged entry: left out
            }
        }
        return out;
    }
}
