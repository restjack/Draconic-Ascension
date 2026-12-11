package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.spawner.SpawnerGameTests.*;

/**
 * #313: the Soul Spawner upgrade cards. Speed and Count change the wait and the batch (and the OP a mob); Range widens
 * the spawn area; No Player skips a server's player check (which says "no player in range"); Light lets a monster spawn
 * in the light where the server turned spawn rules on; the cards go through a save, the item and a kit; one of each and
 * only in working slots; a save or item from before #313 has no cards and spawns as before.
 * <p>
 * Each spawning test gives its spawner a spawn budget of its own ({@link SoulSpawnerTile#ownBudget}), so the other
 * spawner tests in the same tick can't change its counts. #353: the counting tests also lift the local and nearby caps
 * ({@link #fixed}), remove their mobs at once instead of killing them (a dead mob blocks a spawn spot for 20 ticks,
 * {@link SpawnerGameTests#removeAll}), and the light test waits until its glowstone is lit
 * ({@link SpawnerGameTests#onLitGlowstone}).
 */
public final class SpawnerUpgradeGameTests {
    private SpawnerUpgradeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("soul_spawner_upgrade_speed_and_count", DAGameTests.AIR_9x5x9, 40, SpawnerUpgradeGameTests::speedAndCount),
                new DAGameTests.Test("soul_spawner_upgrade_range", DAGameTests.AIR_32x4x32, 40, SpawnerUpgradeGameTests::range),
                new DAGameTests.Test("soul_spawner_upgrade_no_player", DAGameTests.AIR_9x5x9, 40, SpawnerUpgradeGameTests::noPlayer),
                new DAGameTests.Test("soul_spawner_upgrade_light", DAGameTests.AIR_9x5x9, 200, SpawnerUpgradeGameTests::light),
                new DAGameTests.Test("soul_spawner_upgrade_slots", DAGameTests.AIR_5x4x5, 40, SpawnerUpgradeGameTests::slots),
                new DAGameTests.Test("soul_spawner_upgrade_saved_item_and_kit", DAGameTests.AIR_5x4x5, 40, SpawnerUpgradeGameTests::savedItemAndKit),
                new DAGameTests.Test("soul_spawner_upgrade_old_saves", DAGameTests.AIR_5x4x5, 40, SpawnerUpgradeGameTests::oldSaves));
    }

    static ItemStack card(SpawnerUpgrades.Kind k) {
        return new ItemStack(SoulSpawners.card(k));
    }

    /**
     * The tier numbers with a fixed wait (no random delay) and a small batch, so a test can count. The local cap and
     * {@code maxMobsNearby} are out of reach (#353): both count mobs past the test's own plot (the cap area is 4 blocks
     * wider, the nearby check 16), so mobs in the tests next to it could cut a batch.
     */
    static SpawnerLogic.Tuning fixed(int delay, int perSpawn, boolean ignoreRules) {
        SpawnerLogic.Tuning u = SpawnerConfig.tuning();
        int[] noCap = {OUT_OF_REACH, OUT_OF_REACH, OUT_OF_REACH};
        return new SpawnerLogic.Tuning(new int[]{delay, delay, delay}, new int[]{delay, delay, delay}, new int[]{perSpawn, perSpawn, perSpawn},
                noCap, u.opPerHealth(), u.buffer(), u.input(), new boolean[]{ignoreRules, ignoreRules, ignoreRules},
                OUT_OF_REACH, u.maxSpawnsPerTick(), u.obeyMobCap(), u.keepSeconds());
    }

    /**
     * Speed: a fixed 40-tick wait becomes 30 (the tick picks it; one tick later 29 are left). Count: a batch of 4 becomes 5
     * (a try can miss a spot, so it tries a few times: never more than 5, and 5 at least once), each mob paying +50% OP.
     */
    static void speedAndCount(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.CHICKEN, 10_000_000);
        t.ownBudget = new SpawnerLogic.TickBudget();
        var level = h.getLevel();
        Object[] cfg = SpawnerConfig.swapForTest(fixed(40, 4, true), SpawnerConfig.blockedMobs());
        try {
            t.tick();
            h.assertValueEqual(t.waitTicks(), 39, "no card: the tier's 40 ticks (one gone)");
            t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.SPEED));
            t.setSoul(soul(EntityType.CHICKEN)); // a fresh wait
            t.tick();
            h.assertValueEqual(t.waitTicks(), 29, "Speed: 75% of 40 = 30 ticks (one gone)");
            h.assertValueEqual(t.effect().perSpawn(), 4, "Speed alone keeps the batch");

            int most = 0;
            for (int i = 0; i < 8; i++) most = Math.max(most, t.trySpawn(level).made());
            h.assertValueEqual(most, 4, "no Count card: at most the tier's 4 a spawn");
            t.upgrades.setStackInSlot(1, card(SpawnerUpgrades.Kind.COUNT));
            h.assertValueEqual(t.effect().perSpawn(), 5, "Count: 125% of 4");
            removeAll(h, Chicken.class);
            most = 0;
            long before = t.opStorage.getOPStored(), paid = 0;
            int made = 0;
            for (int i = 0; i < 8; i++) {
                SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
                h.assertTrue(r.made() <= 5, "past the Count batch: " + r.made());
                most = Math.max(most, r.made());
                made += r.made();
                removeAll(h, Chicken.class); // gone at once: a dead chicken still blocks a spot (#353)
            }
            h.assertValueEqual(most, 5, "Count: 5 a spawn");
            // chickens: 4 health, paid as the 5-point floor; Speed + Count add 25% + 25%, rounded up
            long plain = SpawnerLogic.spawnCost(4F, SpawnerConfig.tuning().opPerHealth()[0]);
            long each = (plain * (100 + SpawnerConfig.upgrades().cost(SpawnerUpgrades.Kind.SPEED) + SpawnerConfig.upgrades().cost(SpawnerUpgrades.Kind.COUNT)) + 99) / 100;
            h.assertValueEqual(t.mobCost.get(), each, "a mob's cost with both cards");
            h.assertValueEqual(before - t.opStorage.getOPStored(), each * made, "OP paid");
        } finally {
            SpawnerConfig.restoreForTest(cfg);
        }
        removeAll(h, Chicken.class);
        h.succeed();
    }

    /** Range: the area is 13 wide; mobs land outside the plain 9x9 area and never outside the wider one. */
    static void range(GameTestHelper h) {
        BlockPos pos = new BlockPos(16, 1, 16);
        for (int x = 8; x <= 24; x++) for (int z = 8; z <= 24; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(EntityType.SHEEP));
        t.opStorage.modifyEnergyStored(2_000_000);
        t.ownBudget = new SpawnerLogic.TickBudget();
        AABB plain = t.spawnArea();
        h.assertValueEqual(plain.getXsize(), 9.0, "plain area width");
        t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.RANGE));
        AABB wide = t.spawnArea();
        h.assertValueEqual(wide.getXsize(), 13.0, "Range card area width");
        h.assertValueEqual(t.capArea().getXsize(), 21.0, "the cap area follows the spawn area");
        var level = h.getLevel();
        boolean outside = false;
        for (int i = 0; i < 12 && !outside; i++) {
            t.trySpawn(level);
            for (Sheep s : level.getEntitiesOfClass(Sheep.class, wide.inflate(8))) {
                h.assertTrue(wide.contains(s.position()), "a sheep outside the Range area: " + s.position());
                if (!plain.contains(s.position())) outside = true;
            }
            removeAll(h, Sheep.class);
        }
        h.assertTrue(outside, "no sheep landed past the plain 9x9 area in 12 spawns");
        h.succeed();
    }

    /**
     * A server that sets a player range (16): with no player near it waits ("no player in range", nothing spent); the No
     * Player card lets it spawn and adds its cost; the Range card doubles the check. Default (0): no check at all.
     */
    static void noPlayer(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.CHICKEN, 1_000_000);
        t.ownBudget = new SpawnerLogic.TickBudget();
        var level = h.getLevel();
        h.assertValueEqual(t.effect().playerRange(), 0, "default: no player needed");
        SpawnerUpgrades.Tuning up = SpawnerConfig.upgrades();
        SpawnerUpgrades.Tuning check = new SpawnerUpgrades.Tuning(up.slots(), new int[]{16, 16, 16}, up.speedDelayPercent(), up.countPercent(),
                up.rangeSpawnArea(), up.rangePlayerPercent(), up.costPercent());
        SpawnerUpgrades.Tuning old = SpawnerConfig.swapUpgradesForTest(check);
        try {
            h.assertTrue(!t.playerNear(level, 16), "a player near the test spot");
            SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
            h.assertValueEqual(r.status(), SpawnerLogic.ST_NO_PLAYER, "no player in range");
            h.assertValueEqual(r.made(), 0, "made with no player");
            h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L, "OP spent with no player");
            t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.RANGE));
            h.assertValueEqual(t.effect().playerRange(), 32, "Range doubles the check");
            t.upgrades.setStackInSlot(1, card(SpawnerUpgrades.Kind.NO_PLAYER));
            h.assertValueEqual(t.effect().playerRange(), 0, "No Player: no check");
            h.assertValueEqual(t.effect().costPercent(), up.cost(SpawnerUpgrades.Kind.RANGE) + up.cost(SpawnerUpgrades.Kind.NO_PLAYER), "both cards cost");
            int made = 0;
            for (int i = 0; i < 5 && made == 0; i++) made = t.trySpawn(level).made();
            h.assertTrue(made > 0, "the No Player card spawns with nobody near");
        } finally {
            SpawnerConfig.swapUpgradesForTest(old);
        }
        h.assertValueEqual(t.effect().costPercent(), up.cost(SpawnerUpgrades.Kind.RANGE), "default config: No Player does nothing and costs nothing");
        h.killAllEntitiesOfClass(Chicken.class);
        h.succeed();
    }

    /** Spawn rules on and a glowstone floor: a zombie soul says "too bright"; with the Light card zombies spawn there. */
    static void light(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.ZOMBIE, 10_000_000);
        t.ownBudget = new SpawnerLogic.TickBudget();
        t.setSoul(ItemStack.EMPTY); // no soul while it waits, so its own tick spawns nothing meanwhile
        var level = h.getLevel();
        onLitGlowstone(h, () -> { // #353: once the light is there
            t.setSoul(soul(EntityType.ZOMBIE));
            Object[] cfg = SpawnerConfig.swapForTest(fixed(40, 4, false), SpawnerConfig.blockedMobs());
            try {
                SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
                h.assertValueEqual(r.status(), SpawnerLogic.ST_LIGHT, "too bright without the card");
                h.assertValueEqual(r.made(), 0, "zombies in the light without the card");
                t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.LIGHT));
                h.assertTrue(t.effect().ignoreRules(), "the Light card ignores the spawn rules");
                int made = 0;
                for (int i = 0; i < 5 && made == 0; i++) made = t.trySpawn(level).made();
                h.assertTrue(made > 0, "the Light card spawns zombies in the light");
            } finally {
                SpawnerConfig.restoreForTest(cfg);
            }
            h.killAllEntitiesOfClass(Zombie.class);
            h.succeed();
        });
    }

    /** Wyvern: 2 working slots; one of each card; a card past the slots stays but does nothing. */
    static void slots(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        h.assertValueEqual(t.upgradeSlots(), SpawnerConfig.upgrades().slots()[0], "Wyvern slots");
        ItemStack speed = card(SpawnerUpgrades.Kind.SPEED);
        h.assertTrue(t.cardFits(0, speed), "a card in slot 1");
        h.assertTrue(!t.cardFits(0, new ItemStack(net.minecraft.world.item.Items.DIRT)), "dirt in a card slot");
        h.assertTrue(!t.cardFits(t.upgradeSlots(), speed), "a card in a slot Wyvern lacks");
        t.upgrades.setStackInSlot(0, speed);
        h.assertTrue(!t.cardFits(1, card(SpawnerUpgrades.Kind.SPEED)), "two Speed cards");
        h.assertTrue(t.cardFits(1, card(SpawnerUpgrades.Kind.COUNT)), "a Count card next to it");
        h.assertValueEqual(t.upgrades.getSlotLimit(0), 1, "one card a slot");
        t.upgrades.setStackInSlot(4, card(SpawnerUpgrades.Kind.RANGE)); // as if the config lowered the slots
        h.assertValueEqual(t.activeCards(), Set.of(SpawnerUpgrades.Kind.SPEED), "the card past the slots does nothing");
        // the menu's card slots use the same rule (zone 1)
        ServerPlayer p = player(h);
        t.owner.placed(p);
        SpawnerMenu menu = new SpawnerMenu(0, p.getInventory(), t);
        h.assertValueEqual(menu.upgrades.size(), SpawnerUpgrades.MAX_SLOTS, "card slots in the menu");
        h.assertTrue(!menu.upgrades.getSlot(1).mayPlace(card(SpawnerUpgrades.Kind.SPEED)), "the menu takes a second Speed card");
        h.assertTrue(menu.upgrades.getSlot(1).mayPlace(card(SpawnerUpgrades.Kind.COUNT)), "the menu refuses a Count card");
        ServerPlayer other = player(h);
        SpawnerMenu theirs = new SpawnerMenu(1, other.getInventory(), t);
        h.assertTrue(!theirs.upgrades.getSlot(1).mayPlace(card(SpawnerUpgrades.Kind.COUNT)), "someone else puts a card in");
        h.assertTrue(!theirs.upgrades.getSlot(0).mayPickup(other), "someone else takes a card out");
        h.succeed();
    }

    /** The cards go through a save and load, the dropped item (not dropped as items: nothing on the ground) and a kit. */
    static void savedItemAndKit(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 0), c = new BlockPos(4, 1, 4);
        ServerPlayer p = player(h);
        h.setBlock(a, block(0));
        SoulSpawnerTile t = tile(h, a);
        t.owner.placed(p);
        t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.SPEED));
        t.upgrades.setStackInSlot(1, card(SpawnerUpgrades.Kind.COUNT));
        Set<SpawnerUpgrades.Kind> both = Set.of(SpawnerUpgrades.Kind.SPEED, SpawnerUpgrades.Kind.COUNT);

        h.setBlock(b, block(0));
        SoulSpawnerTile loaded = tile(h, b);
        loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, t.saveCustomOnly(regs)));
        h.assertValueEqual(loaded.activeCards(), both, "cards after a save and load");

        List<ItemStack> drops = Block.getDrops(h.getBlockState(a), h.getLevel(), h.absolutePos(a), t);
        h.assertValueEqual(drops.size(), 1, "drops: the spawner only (the cards stay on it)");
        ItemStack item = drops.getFirst();
        h.assertTrue(item.get(SoulSpawners.SPAWNER_DATA.get()) != null, "cards are not the default: the item keeps them");
        h.assertValueEqual(SoulSpawnerTile.cardsOnItem(item.get(SoulSpawners.SPAWNER_DATA.get()).copyTag()),
                List.of(SpawnerUpgrades.Kind.SPEED, SpawnerUpgrades.Kind.COUNT), "the item tooltip's cards");
        h.setBlock(c, block(0));
        SoulSpawnerTile placed = tile(h, c);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.activeCards(), both, "cards from the item");
        h.assertTrue(placed.upgrades.getStackInSlot(0).is(SoulSpawners.card(SpawnerUpgrades.Kind.SPEED)), "slot kept");

        h.assertValueEqual(use(h, p, a, kit(1, 1)), InteractionResult.SUCCESS, "Draconic kit");
        SoulSpawnerTile up = tile(h, a);
        h.assertValueEqual(up.tier(), 1, "tier after the kit");
        h.assertValueEqual(up.activeCards(), both, "cards after the kit");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    /**
     * A save and an item from before #313 (no "up"): no cards, the tier's numbers exactly, and a fresh spawner's item
     * still has no data.
     */
    static void oldSaves(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 2), c = new BlockPos(4, 1, 4);
        h.setBlock(a, block(1));
        SoulSpawnerTile t = tile(h, a);
        t.setSoul(soul(EntityType.PIG));
        t.upgrades.setStackInSlot(0, card(SpawnerUpgrades.Kind.SPEED));
        CompoundTag saved = t.saveCustomOnly(regs);
        CompoundTag old = saved.copy();
        old.getCompound("ss").ifPresent(ss -> ss.remove("up"));
        old.getCompound("ss").ifPresent(ss -> ss.remove("up_ids"));
        h.assertTrue(saved.getCompound("ss").map(ss -> ss.contains("up")).orElse(false), "the save holds the cards under ss.up: " + saved);
        h.assertTrue(!old.toString().contains("spawner_speed_card"), "the old save still names a card: " + old);
        h.setBlock(b, block(1));
        SoulSpawnerTile loaded = tile(h, b);
        loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, old));
        h.assertValueEqual(loaded.activeCards(), Set.<SpawnerUpgrades.Kind>of(), "no cards in an old save");
        SpawnerLogic.Tuning u = SpawnerConfig.tuning();
        SpawnerUpgrades.Effect e = loaded.effect();
        h.assertValueEqual(e, new SpawnerUpgrades.Effect(u.minDelay()[1], Math.max(u.minDelay()[1], u.maxDelay()[1]), u.perSpawn()[1],
                SpawnerLogic.SPAWN_RANGE, 0, u.ignoreSpawnRules()[1], 0), "an old save's numbers");
        h.assertValueEqual(loaded.mobId(), t.mobId(), "the soul still loads");

        // an item from before #313: settings with no cards
        CompoundTag item = t.settings();
        item.remove("up");
        item.remove("up_ids");
        ItemStack stack = new ItemStack(block(1));
        stack.set(SoulSpawners.SPAWNER_DATA.get(), net.minecraft.world.item.component.CustomData.of(item));
        h.setBlock(c, block(1));
        SoulSpawnerTile fromItem = tile(h, c);
        fromItem.applyComponentsFromItemStack(stack);
        h.assertValueEqual(fromItem.activeCards(), Set.<SpawnerUpgrades.Kind>of(), "no cards from an old item");
        h.assertValueEqual(fromItem.mobId(), t.mobId(), "the soul from an old item");

        h.setBlock(a, Blocks.AIR);
        h.setBlock(a, block(1));
        ItemStack fresh = Block.getDrops(h.getBlockState(a), h.getLevel(), h.absolutePos(a), tile(h, a)).getFirst();
        h.assertTrue(fresh.get(SoulSpawners.SPAWNER_DATA.get()) == null, "a fresh spawner's item has data");
        h.succeed();
    }
}
