package dev.restjack.draconicascension.riftcharge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Every charger holding someone's card, saved with the world (overworld data), so the charging page (#47) can list
 * chargers whose chunk is unloaded as "Offline". Loaded chargers rewrite their entries when their cards change; a
 * broken charger removes its own. Version field for future changes (rule 25).
 */
public final class ChargerRegistry extends SavedData {
    /**
     * One charger as a card owner sees it. {@code at} = "dimension|packed pos" (the key). {@code creative}: a Creative
     * Rift Charger (#193), so the page names it Creative; saves from before it read as false.
     */
    public record Entry(String at, UUID chargerOwner, String ownerName, String name, int tier, boolean showLocation,
                        boolean primary, int priority, boolean creative) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("at").forGetter(Entry::at),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::chargerOwner),
                Codec.STRING.optionalFieldOf("owner_name", "").forGetter(Entry::ownerName),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name),
                Codec.INT.optionalFieldOf("tier", 0).forGetter(Entry::tier),
                Codec.BOOL.optionalFieldOf("show", false).forGetter(Entry::showLocation),
                Codec.BOOL.optionalFieldOf("primary", true).forGetter(Entry::primary),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(Entry::priority),
                Codec.BOOL.optionalFieldOf("creative", false).forGetter(Entry::creative)).apply(i, Entry::new));
    }

    private static final Codec<ChargerRegistry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("version", 1).forGetter(r -> 1),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC.listOf()).optionalFieldOf("cards", Map.of()).forGetter(r -> r.byCardOwner))
            .apply(i, (v, m) -> new ChargerRegistry(m)));
    static final SavedDataType<ChargerRegistry> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rift_chargers"),
            () -> new ChargerRegistry(Map.of()), CODEC);

    /** Most chargers remembered per card owner (a griefer can't grow the save without limit). */
    private static final int MAX_PER_OWNER = 256;

    private final Map<UUID, List<Entry>> byCardOwner = new HashMap<>();

    private ChargerRegistry(Map<UUID, List<Entry>> saved) {
        saved.forEach((k, v) -> byCardOwner.put(k, new ArrayList<>(v)));
    }

    public static ChargerRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Entry> of(UUID cardOwner) {
        return byCardOwner.getOrDefault(cardOwner, List.of());
    }

    /** Replaces what this charger registered: {@code entries} maps card owner -> that owner's entry here. */
    public void put(String at, Map<UUID, Entry> entries) {
        boolean changed = false;
        for (var it = byCardOwner.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (entries.containsKey(e.getKey())) continue;
            if (e.getValue().removeIf(x -> x.at.equals(at))) changed = true;
            if (e.getValue().isEmpty()) it.remove();
        }
        for (var e : entries.entrySet()) {
            List<Entry> list = byCardOwner.computeIfAbsent(e.getKey(), k -> new ArrayList<>());
            int i = indexOf(list, at);
            if (i >= 0) {
                if (!list.get(i).equals(e.getValue())) {
                    list.set(i, e.getValue());
                    changed = true;
                }
            } else if (list.size() < MAX_PER_OWNER) {
                list.add(e.getValue());
                changed = true;
            }
        }
        if (changed) setDirty();
    }

    public void remove(String at) {
        put(at, Map.of());
    }

    private static int indexOf(List<Entry> list, String at) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).at.equals(at)) return i;
        return -1;
    }

    public static String at(String dimension, long pos) {
        return dimension + "|" + pos;
    }
}
