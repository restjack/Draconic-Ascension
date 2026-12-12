package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.SaveSizeGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.UUID;

/** #449 size check for the Portal Tablets file, on a fresh copy (never the test world's own data). */
public final class TabletSaveSize {
    private TabletSaveSize() {}

    private static Tag save(TabletData d) {
        return TabletData.TYPE.codecFactory().create(null).encodeStart(NbtOps.INSTANCE, d).getOrThrow();
    }

    /** A tablet with no points, link or changed setting is not saved: 5000 of them add nothing; one with points does. */
    public static void blank(GameTestHelper h) {
        TabletData d = TabletData.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        int empty = SaveSizeGameTests.raw(save(d));
        for (int i = 0; i < 5000; i++) {
            TabletData.Entry e = d.getOrCreate(UUID.randomUUID());
            e.tier = 2;
            e.lastHolder = UUID.randomUUID();
            e.lastHolderName = "Player";
        }
        int blank = SaveSizeGameTests.record("Portal Tablets", "5000 tablets never given a point (not saved)", save(d));
        h.assertValueEqual(blank, empty, "blank tablets add nothing");
        TabletData.Entry used = d.getOrCreate(UUID.randomUUID());
        used.pets = false;
        h.assertTrue(SaveSizeGameTests.raw(save(d)) > empty, "a tablet with a changed setting is saved");
        h.succeed();
    }
}
