package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Server-wide Celestial Manipulator state, saved as data/draconicascension_celestial.dat in the Overworld: which block
 * holds the weather lock and which holds time speed ("dimension|x,y,z" plus the game time it last checked in), the
 * clock rate DA set (so it can be put back after a crash), and the last run start per tier (the cooldown).
 */
public final class CelestialData extends SavedData {
    private static final SavedDataType<CelestialData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "celestial"),
            CelestialData::new, CompoundTag.CODEC.xmap(CelestialData::load, CelestialData::save));

    public String lockHolder = "", speedHolder = "";
    public long lockSeen, speedSeen;
    /** Clock rate DA set on the Overworld clock; 1 = none. */
    public float appliedRate = 1F;
    /** Overworld game time of the last run start per tier (the cooldown; saved, so a restart keeps it). */
    public final long[] lastRun = {Long.MIN_VALUE / 2, Long.MIN_VALUE / 2, Long.MIN_VALUE / 2, Long.MIN_VALUE / 2};

    public CelestialData() {}

    public static CelestialData get(MinecraftServer server) {
        return server.getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        setDirty();
    }

    static CelestialData load(CompoundTag t) {
        CelestialData d = new CelestialData();
        d.lockHolder = t.getStringOr("lock", "");
        d.lockSeen = t.getLongOr("lock_seen", 0L);
        d.speedHolder = t.getStringOr("speed", "");
        d.speedSeen = t.getLongOr("speed_seen", 0L);
        d.appliedRate = t.getFloatOr("rate", 1F);
        long[] runs = t.getLongArray("last_run").orElse(new long[0]);
        CelestialLogic.loadLastRun(d.lastRun, runs);
        return d;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("lock", lockHolder);
        t.putLong("lock_seen", lockSeen);
        t.putString("speed", speedHolder);
        t.putLong("speed_seen", speedSeen);
        t.putFloat("rate", appliedRate);
        t.putLongArray("last_run", lastRun.clone());
        return t;
    }
}
