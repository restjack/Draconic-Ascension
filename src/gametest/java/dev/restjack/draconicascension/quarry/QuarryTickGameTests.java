package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.itemsOnGround;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * The cheaper server tick: the storage next to the casings is looked up through capability caches, and the synced tags
 * are dirty only when they are replaced. These check that both still see every change.
 */
public final class QuarryTickGameTests {
    private QuarryTickGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_storage_cache", box, 400, QuarryTickGameTests::storageCache),
                new DAGameTests.Test("quarry_sync_tag", box, 20, QuarryTickGameTests::syncTag));
    }

    /**
     * Mining into a chest; the chest is emptied and broken: the quarry holds the drops and waits (its cached store is
     * gone, nothing vanishes into it). A chest put down at another place touching a casing, where it found no store
     * before: the held drops go in and it carries on to the end.
     */
    static void storageCache(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        int blocks = 12;
        for (int i = 0; i < blocks; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4);
        BlockPos first = s.backCasing().above(), second = s.controller().offset(0, 0, 2);
        h.setBlock(first, Blocks.CHEST);
        laneToF(h, t, s, 1);
        int[] before = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(countIn(h, first, Items.DIRT) >= 1, "dirt in the first chest"))
                .thenExecute(() -> {
                    h.assertTrue(t.stateNow() != QuarryMath.State.FINISHED, "still mining when the chest goes");
                    Container c = h.getBlockEntity(first, ChestBlockEntity.class);
                    before[0] = countIn(h, first, Items.DIRT);
                    for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, ItemStack.EMPTY);
                    h.setBlock(first, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.OUTPUT_FULL, "no store: it holds the drops and waits"))
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertTrue(t.held.get() >= 1, "the drops are held");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing dropped");
                    h.setBlock(second, Blocks.CHEST);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "a new chest: it carries on to the end"))
                .thenExecute(() -> {
                    h.assertValueEqual(before[0] + countIn(h, second, Items.DIRT), blocks, "every dirt in one of the chests");
                    h.assertValueEqual(t.held.get(), 0, "nothing held");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing dropped");
                })
                .thenSucceed();
    }

    /** {@link QuarrySyncTag}: dirty once at first, after a new tag, and after a load; a set with the same content is not. */
    static void syncTag(GameTestHelper h) {
        QuarrySyncTag tag = new QuarrySyncTag("x", new CompoundTag(), DataFlags.SYNC_TILE);
        h.assertTrue(tag.isDirty(true), "dirty at first (the first sync)");
        h.assertTrue(!tag.isDirty(true), "then clean");
        CompoundTag a = new CompoundTag();
        a.putInt("n", 1);
        h.assertTrue(tag.set(a) == a, "a new value is held");
        h.assertTrue(tag.isDirty(false), "a new value is dirty");
        h.assertTrue(tag.isDirty(true), "still dirty until reset");
        h.assertTrue(!tag.isDirty(true), "clean after the reset");
        h.assertTrue(tag.set(a.copy()) == a, "the same content keeps the tag it holds");
        h.assertTrue(!tag.isDirty(true), "the same content is not sent again");
        CompoundTag saved = new CompoundTag();
        CompoundTag b = new CompoundTag();
        b.putInt("n", 2);
        saved.put("x", b);
        tag.fromNBT(saved);
        h.assertValueEqual(tag.get().getIntOr("n", 0), 2, "loaded");
        h.assertTrue(tag.isDirty(true), "a loaded value is sent");
        h.assertTrue(!tag.isDirty(true), "then clean");
        h.succeed();
    }
}
