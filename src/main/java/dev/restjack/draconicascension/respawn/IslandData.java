package dev.restjack.draconicascension.respawn;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/** {@link IslandStore} saved in each dimension's data folder as data/draconicascension_chaos_islands.dat. */
public final class IslandData extends SavedData {
    private static final SavedDataType<IslandData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaos_islands"),
            IslandData::new, CompoundTag.CODEC.xmap(IslandData::load, IslandData::save));

    public final IslandStore store;

    public IslandData() {
        this(new IslandStore());
    }

    private IslandData(IslandStore store) {
        this.store = store;
    }

    public static IslandData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        setDirty();
    }

    private static IslandData load(CompoundTag tag) {
        List<long[]> rows = new ArrayList<>();
        for (Tag t : tag.getListOrEmpty("islands")) if (t instanceof LongArrayTag a) rows.add(a.getAsLongArray());
        return new IslandData(IslandStore.load(rows));
    }

    private static CompoundTag save(IslandData d) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (long[] r : d.store.save()) list.add(new LongArrayTag(r));
        tag.put("islands", list);
        tag.putInt("version", 1);
        return tag;
    }
}
