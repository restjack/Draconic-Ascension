package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.place;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionGameTests.use;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.charger;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.items;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.pickUp;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.reload;

/**
 * Fixes from the Crystal Companion code audit: an old copy out in the world does not count as the companion being out
 * or towards its owner's limit (#615), and the loaded companions come from the short list (#623); an old copy that dies
 * drops its pouch and XP, but no core (#616); the recipe viewer's example companion can't be let out, go in a charger
 * or be upgraded (#629). #626: an old copy whose first tick has not run is still refused a pick-up and leaves no core,
 * a clone with the same id and number is an old copy, and "last seen" is written at a save. The global config is never
 * changed.
 */
public final class CompanionAuditGameTests {
    private CompanionAuditGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_old_copy_not_out", DAGameTests.AIR_5x4x5, 100, CompanionAuditGameTests::oldCopyNotOut),
                new DAGameTests.Test("companion_old_copy_drops", DAGameTests.AIR_5x4x5, 100, CompanionAuditGameTests::oldCopyDrops),
                new DAGameTests.Test("companion_example_refused", DAGameTests.AIR_5x4x5, 40, CompanionAuditGameTests::exampleRefused),
                new DAGameTests.Test("companion_old_copy_before_tick", DAGameTests.AIR_5x4x5, 40, CompanionAuditGameTests::oldCopyBeforeTick),
                new DAGameTests.Test("companion_twin_refused", DAGameTests.AIR_5x4x5, 100, CompanionAuditGameTests::twinRefused),
                new DAGameTests.Test("companion_seen_on_save", DAGameTests.AIR_5x4x5, 40, CompanionAuditGameTests::seenOnSave));
    }

    /** A restored creature whose companion moved on to an item: it is out in the world, but only as an old copy. */
    private static CrystalCompanion oldCopy(GameTestHelper h, FakePlayer p, ItemStack[] newer) {
        CrystalCompanion c = place(h, p);
        CrystalCompanion restored = reload(h, c); // the backup: the creature as saved now
        newer[0] = pickUp(h, c, p); // then the companion moved on (picked up)
        restored.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        h.getLevel().addFreshEntity(restored);
        return restored;
    }

    /**
     * #615, #623: an old copy is in the loaded list, but it is not "out": the companion's newer item may be let out and
     * the old copy does not count towards its owner's limit. Once let out, the real one counts.
     */
    static void oldCopyNotOut(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        MinecraftServer server = h.getLevel().getServer();
        ItemStack[] newer = new ItemStack[1];
        CrystalCompanion restored = oldCopy(h, p, newer);
        UUID id = restored.companionId();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(restored.stale(), "the restored creature is an old copy"))
                .thenExecute(() -> {
                    h.assertTrue(Companions.loaded(server).contains(restored), "the old copy is on the loaded list");
                    h.assertFalse(Companions.alive(server, id), "an old copy is not the companion out");
                    h.assertValueEqual(Companions.ownedBy(server, p.getUUID()), 0, "an old copy does not count towards the limit");
                    h.assertTrue(CompanionItem.listRefusal(server, newer[0].get(Companions.DATA.get())) == null, "the newer item is allowed");
                    h.assertTrue(use(h, p, newer[0], new BlockPos(1, 0, 1)).consumesAction(), "and let out");
                    h.assertTrue(Companions.alive(server, id), "now the companion is out");
                    h.assertValueEqual(Companions.ownedBy(server, p.getUUID()), 1, "the real one counts");
                    h.assertValueEqual(Companions.owned(server, p.getUUID()).size(), 1, "the whistle finds only the real one");
                    for (CrystalCompanion c : companions(h, 5)) c.discard();
                    h.assertFalse(Companions.loaded(server).contains(restored), "a removed creature leaves the list");
                    h.assertFalse(Companions.alive(server, id), "nothing out after they are gone");
                })
                .thenSucceed();
    }

    /** #616: an old copy that dies drops its pouch's items and its XP where it fell; it leaves no core. */
    static void oldCopyDrops(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        ServerLevel level = h.getLevel();
        ItemStack[] newer = new ItemStack[1];
        CrystalCompanion restored = oldCopy(h, p, newer);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(restored.stale(), "the restored creature is an old copy"))
                .thenExecute(() -> {
                    restored.setTier(1); // Wyvern: a pouch
                    h.assertTrue(restored.toPouch(new ItemStack(Items.DIAMOND, 3)).isEmpty(), "three diamonds in its pouch");
                    restored.setStoredXp(50);
                    restored.kill(level);
                    h.assertFalse(restored.isAlive(), "it died");
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(items(h, 5, Items.DIAMOND).stream().mapToInt(e -> e.getItem().getCount()).sum(), 3, "the pouch's diamonds dropped");
                    AABB box = new AABB(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)), Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(5, 6, 5)))).inflate(1);
                    int xp = level.getEntitiesOfClass(ExperienceOrb.class, box).stream().mapToInt(dev.restjack.draconicascension.DAGameTests::orbXp).sum();
                    h.assertTrue(xp >= 50, "its XP dropped: " + xp);
                })
                .thenExecute(() -> {
                    h.assertValueEqual(items(h, 5, Companions.CORE.get()).size(), 0, "no core from an old copy");
                    items(h, 5, Items.DIAMOND).forEach(ItemEntity::discard);
                    AABB box = new AABB(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)), Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(5, 6, 5)))).inflate(1);
                    level.getEntitiesOfClass(ExperienceOrb.class, box).forEach(ExperienceOrb::discard);
                })
                .thenSucceed();
    }

    /** #629: the recipe viewer's example companion is refused by placing, a charger and the crafting upgrade. */
    static void exampleRefused(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        ItemStack example = CompanionItem.example(1);
        h.assertTrue(CompanionItem.isExample(example), "the example is marked");
        h.assertFalse(use(h, p, example, new BlockPos(2, 0, 2)).consumesAction(), "the example can't be let out");
        h.assertValueEqual(example.getCount(), 1, "and stays");
        h.assertValueEqual(companions(h, 5).size(), 0, "no companion out");

        CompanionChargerTile t = charger(h, new BlockPos(0, 1, 0));
        t.insert(p, example);
        h.assertTrue(t.held() == null, "the charger refuses it");
        h.assertValueEqual(example.getCount(), 1, "it stays in the hand");

        CompanionUpgradeRecipe recipe = new CompanionUpgradeRecipe(2, List.of(Ingredient.of(Items.STICK)));
        h.assertTrue(recipe.companion(CraftingInput.of(2, 1, List.of(example, new ItemStack(Items.STICK)))).isEmpty(), "no upgrade from the example");
        ItemStack real = new ItemStack(Companions.ITEM.get());
        real.set(Companions.DATA.get(), example.get(Companions.DATA.get()));
        h.assertFalse(CompanionItem.isExample(real), "the same data without the mark is a real companion");
        h.assertFalse(recipe.companion(CraftingInput.of(2, 1, List.of(real, new ItemStack(Items.STICK)))).isEmpty(), "which the recipe takes");
        h.succeed();
    }

    /**
     * #626: an old copy restored with no AI is used on the tick it is added, before its first tick: the pick-up is
     * refused (the list is checked again), it leaves no core when it dies, and the newer item stays the companion.
     */
    static void oldCopyBeforeTick(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        MinecraftServer server = h.getLevel().getServer();
        CrystalCompanion c = place(h, p);
        CrystalCompanion restored = reload(h, c);
        ItemStack newer = pickUp(h, c, p);
        UUID id = restored.companionId();
        restored.setNoAi(true);
        restored.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        h.getLevel().addFreshEntity(restored);
        h.assertFalse(restored.stale(), "its first tick has not run");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        restored.mobInteract(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertFalse(restored.isRemoved(), "the old copy is not picked up");
        h.assertTrue(restored.stale(), "it is known as an old copy now");
        for (ItemStack s : p.getInventory().getNonEquipmentItems())
            h.assertFalse(s.is(Companions.ITEM.get()), "no second item");
        CompanionIdRules.Entry e = CompanionIds.get(server).entry(id);
        h.assertTrue(e.state() == CompanionIdRules.State.ITEM && e.gen() == newer.get(Companions.DATA.get()).gen(), "the list still points to the newer item");
        restored.kill(h.getLevel());
        h.assertValueEqual(items(h, 5, Companions.CORE.get()).size(), 0, "no core from the old copy");
        h.assertTrue(CompanionItem.listRefusal(server, newer.get(Companions.DATA.get())) == null, "the newer item may be let out");
        h.succeed();
    }

    /**
     * #626: a clone of a companion out (same id and number: a creative pick-block with data, {@code /summon}) is an old
     * copy once it joins: it can't be picked up, does not count, and the first one stays the companion.
     */
    static void twinRefused(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        MinecraftServer server = h.getLevel().getServer();
        CrystalCompanion c = place(h, p);
        CrystalCompanion twin = reload(h, c);
        h.assertValueEqual(twin.gen(), c.gen(), "the same number");
        twin.setUUID(UUID.randomUUID()); // a clone is a new entity (only its companion id and number are the same)
        twin.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        h.assertTrue(h.getLevel().addFreshEntity(twin), "the clone is out");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(twin.stale(), "the clone is an old copy"))
                .thenExecute(() -> {
                    h.assertFalse(c.stale(), "the first one stays the companion");
                    h.assertValueEqual(Companions.ownedBy(server, p.getUUID()), 1, "only one counts");
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    p.setShiftKeyDown(true);
                    twin.mobInteract(p, InteractionHand.MAIN_HAND);
                    p.setShiftKeyDown(false);
                    h.assertFalse(twin.isRemoved(), "the clone can't be picked up");
                    ItemStack item = pickUp(h, c, p);
                    h.assertTrue(item.get(Companions.DATA.get()).id().equals(c.companionId()), "the real one can");
                    twin.discard();
                })
                .thenSucceed();
    }

    /** #626: a level save writes where each companion is (not an old copy) to the world's list; old saves still read. */
    static void seenOnSave(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        CrystalCompanion c = place(h, p);
        CompanionIds ids = CompanionIds.get(server);
        BlockPos to = h.absolutePos(new BlockPos(3, 1, 3));
        c.snapTo(Vec3.atBottomCenterOf(to));
        h.assertFalse(GlobalPos.of(level.dimension(), to).equals(ids.seenAt(c.companionId())), "not written by a move");
        Companions.noteSeen(server, level);
        h.assertValueEqual(ids.seenAt(c.companionId()), GlobalPos.of(level.dimension(), to), "written at the save");
        // the old "dimension|packed pos" string from saves before #625
        h.assertValueEqual(CompanionIds.legacySeen("minecraft:overworld|" + to.asLong()), GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, to), "an old save's place reads");
        h.assertTrue(CompanionIds.legacySeen("") == null && CompanionIds.legacySeen("minecraft:overworld|x") == null, "a bad one reads as none");
        c.discard();
        h.succeed();
    }
}
