package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.SaveSizeGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.Map;
import java.util.UUID;

/** #449 size check for the Rift Charger list, on a fresh copy (never the test world's own data). */
public final class ChargerSaveSize {
    private ChargerSaveSize() {}

    private static Tag save(ChargerRegistry d) {
        return ChargerRegistry.TYPE.codecFactory().create(null).encodeStart(NbtOps.INSTANCE, d).getOrThrow();
    }

    /** One card owner's chargers stop at 256 (1000 placed); a broken charger's entry goes. */
    public static void capped(GameTestHelper h) {
        ChargerRegistry d = ChargerRegistry.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        int empty = SaveSizeGameTests.raw(save(d));
        UUID owner = UUID.randomUUID();
        for (int i = 0; i < 1000; i++) {
            String at = ChargerRegistry.at("minecraft:overworld", i);
            d.put(at, Map.of(owner, new ChargerRegistry.Entry(at, owner, "Player", "Charger " + i, 3, false, true, 0, false)));
        }
        h.assertValueEqual(d.of(owner).size(), 256, "chargers kept for one card owner");
        SaveSizeGameTests.record("Rift Charger list", "256 chargers per card owner (1000 placed)", save(d));
        for (int i = 0; i < 1000; i++) d.remove(ChargerRegistry.at("minecraft:overworld", i));
        h.assertValueEqual(SaveSizeGameTests.raw(save(d)), empty, "broken chargers leave nothing");
        h.succeed();
    }
}
