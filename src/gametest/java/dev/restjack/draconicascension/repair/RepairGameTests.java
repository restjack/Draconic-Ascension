package dev.restjack.draconicascension.repair;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

/**
 * #421: the Repair Station on the server. A damaged, enchanted diamond pickaxe is repaired to full, paying exactly
 * {@link RepairLogic#fullCost}, with its enchantments and the anvil's repair cost left as they were, and the redstone
 * signal comes on; the worn counter only counts while it is on. Blocklisted items and items that need a higher tier are
 * left alone, and so are items that run on energy (Draconic Ascension's Drake Pickaxe, even with durability forced on
 * it) and items with no durability.
 */
public final class RepairGameTests {
    private RepairGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("repair_station_repairs", DAGameTests.AIR_5x4x5, 200, RepairGameTests::repairs),
                new DAGameTests.Test("repair_station_worn", DAGameTests.AIR_5x4x5, 200, RepairGameTests::worn),
                new DAGameTests.Test("repair_station_blocklist", DAGameTests.AIR_5x4x5, 100, RepairGameTests::blocklist),
                new DAGameTests.Test("repair_station_energy_skip", DAGameTests.AIR_5x4x5, 100, RepairGameTests::energySkip),
                new DAGameTests.Test("repair_station_pipes", DAGameTests.AIR_5x4x5, 60, RepairGameTests::pipes));
    }

    static final BlockPos AT = new BlockPos(2, 1, 2);

    /** A station of {@code tier} with a full store. */
    static RepairStationTile station(GameTestHelper h, int tier) {
        h.setBlock(AT, RepairStations.BLOCK_LIST.get(tier).get().defaultBlockState());
        RepairStationTile t = h.getBlockEntity(AT, RepairStationTile.class);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        return t;
    }

    static ItemStack damaged(ItemStack s, int damage) {
        s.setDamageValue(damage);
        return s;
    }

    static int signal(GameTestHelper h) {
        return h.getLevel().getBestNeighborSignal(h.absolutePos(AT).east());
    }

    /**
     * A diamond pickaxe with Unbreaking III and Efficiency V, 300 damage and an anvil repair cost of 7, in a Chaotic
     * station: repaired to 0, the energy taken is the whole fullCost, enchantments and repair cost unchanged (no Mending),
     * and the block gives a signal of 15 (none while it worked).
     */
    static void repairs(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        var reg = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack pick = damaged(new ItemStack(Items.DIAMOND_PICKAXE), 300);
        pick.enchant(reg.getOrThrow(Enchantments.UNBREAKING), 3);
        pick.enchant(reg.getOrThrow(Enchantments.EFFICIENCY), 5);
        pick.set(DataComponents.REPAIR_COST, 7);
        ItemEnchantments before = pick.get(DataComponents.ENCHANTMENTS);
        int weight = RepairStationTile.weight(pick);
        h.assertValueEqual(weight, 3 * 2 + 5 * 1, "enchantment weight: Unbreaking III (anvil cost 2), Efficiency V (1)");
        long need = RepairLogic.fullCost(RepairConfig.tuning(), 300, pick.getMaxDamage(), weight, 0);
        long start = t.energy.getOPStored();
        h.assertTrue(need < start, "the store holds the whole repair");
        t.items.setStackInSlot(0, pick);
        h.runAfterDelay(2, () -> h.assertValueEqual(signal(h), 0, "no signal while it repairs"));
        h.succeedWhen(() -> {
            ItemStack s = t.items.getStackInSlot(0);
            h.assertValueEqual(s.getDamageValue(), 0, "repaired");
            h.assertValueEqual(t.stateNow(), RepairLogic.State.DONE, "state");
            h.assertValueEqual(start - t.energy.getOPStored(), need, "energy taken = fullCost");
            h.assertValueEqual(s.get(DataComponents.REPAIR_COST), 7, "the anvil's repair cost is left alone");
            h.assertValueEqual(s.get(DataComponents.ENCHANTMENTS), before, "no enchantment added or changed (no Mending)");
            h.assertFalse(s.has(RepairStations.WORN.get()), "the worn counter is off by default: nothing written");
            h.assertTrue(h.getBlockState(AT).getValue(RepairStationBlock.DONE), "done in the block state");
            h.assertValueEqual(signal(h), 15, "redstone signal when done");
        });
    }

    /** With the worn counter on, each finished repair counts once and the next one costs more. */
    static void worn(GameTestHelper h) {
        RepairLogic.Tuning d = RepairConfig.tuning();
        RepairLogic.Tuning on = new RepairLogic.Tuning(d.pointsPerTick(), d.buffer(), d.input(), d.opPerPoint(), d.missingScale(),
                d.enchantScale(), true, d.wornStep(), d.wornMax(), d.rules(), d.otherTier(), d.blocklist());
        RepairLogic.Tuning old = RepairConfig.swapForTest(on);
        RepairStationTile t;
        try {
            t = station(h, RepairLogic.CHAOTIC);
            ItemStack sword = damaged(new ItemStack(Items.IRON_SWORD), 40);
            sword.set(RepairStations.WORN.get(), 2);
            t.items.setStackInSlot(0, sword);
        } catch (RuntimeException e) {
            RepairConfig.restoreForTest(old);
            throw e;
        }
        long start = t.energy.getOPStored();
        long need = RepairLogic.fullCost(on, 40, Items.IRON_SWORD.getDefaultInstance().getMaxDamage(), 0, 2);
        h.assertTrue(need > RepairLogic.fullCost(on, 40, Items.IRON_SWORD.getDefaultInstance().getMaxDamage(), 0, 0), "worn costs more");
        h.runAfterDelay(30, () -> {
            try {
                ItemStack s = t.items.getStackInSlot(0);
                h.assertValueEqual(s.getDamageValue(), 0, "repaired");
                h.assertValueEqual(s.get(RepairStations.WORN.get()), 3, "one more repair counted");
                h.assertValueEqual(start - t.energy.getOPStored(), need, "paid at the worn price");
            } finally {
                RepairConfig.restoreForTest(old);
            }
            h.succeed();
        });
    }

    /**
     * Left alone: a blocklisted diamond pickaxe (BLOCKED) in a Chaotic station, and a netherite sword in a Wyvern one
     * (TOO_HARD). No damage taken off, no energy used, no signal.
     */
    static void blocklist(GameTestHelper h) {
        RepairLogic.Tuning d = RepairConfig.tuning();
        RepairLogic.Tuning blocked = new RepairLogic.Tuning(d.pointsPerTick(), d.buffer(), d.input(), d.opPerPoint(), d.missingScale(),
                d.enchantScale(), d.worn(), d.wornStep(), d.wornMax(), d.rules(), d.otherTier(), List.of("minecraft:diamond_pickaxe"));
        RepairLogic.Tuning old = RepairConfig.swapForTest(blocked);
        RepairStationTile chaotic, wyvern;
        BlockPos second = AT.west(2);
        try {
            chaotic = station(h, RepairLogic.CHAOTIC);
            chaotic.items.setStackInSlot(0, damaged(new ItemStack(Items.DIAMOND_PICKAXE), 200));
            h.setBlock(second, RepairStations.BLOCK_LIST.get(RepairLogic.WYVERN).get().defaultBlockState());
            wyvern = h.getBlockEntity(second, RepairStationTile.class);
            wyvern.energy.modifyEnergyStored(wyvern.energy.getMaxOPStored());
            wyvern.items.setStackInSlot(0, damaged(new ItemStack(Items.NETHERITE_SWORD), 200));
        } catch (RuntimeException e) {
            RepairConfig.restoreForTest(old);
            throw e;
        }
        long e1 = chaotic.energy.getOPStored(), e2 = wyvern.energy.getOPStored();
        h.runAfterDelay(20, () -> {
            try {
                h.assertValueEqual(chaotic.items.getStackInSlot(0).getDamageValue(), 200, "blocklisted: not repaired");
                h.assertValueEqual(chaotic.stateNow(), RepairLogic.State.BLOCKED, "blocklisted state");
                h.assertValueEqual(chaotic.energy.getOPStored(), e1, "blocklisted: no energy used");
                h.assertValueEqual(wyvern.items.getStackInSlot(0).getDamageValue(), 200, "netherite in a Wyvern station: not repaired");
                h.assertValueEqual(wyvern.stateNow(), RepairLogic.State.TOO_HARD, "needs a higher tier");
                h.assertValueEqual(wyvern.energy.getOPStored(), e2, "too hard: no energy used");
                h.assertValueEqual(signal(h), 0, "no signal for a skipped item");
            } finally {
                RepairConfig.restoreForTest(old);
            }
            h.succeed();
        });
    }

    /**
     * Energy-only gear is skipped: DA's Drake Pickaxe (OP and FE item capabilities) with durability forced on it stays
     * damaged (ENERGY); the plain Drake Pickaxe and Draconic's own Wyvern Pickaxe, which have no durability, are skipped
     * too. No energy used.
     */
    static void energySkip(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        var drake = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("draconicascension", "drake_pickaxe"));
        ItemStack forced = new ItemStack(drake);
        forced.set(DataComponents.MAX_DAMAGE, 500);
        forced.set(DataComponents.DAMAGE, 250);
        forced.remove(DataComponents.UNBREAKABLE);
        h.assertTrue(forced.isDamageableItem(), "durability forced on the Drake Pickaxe");
        h.assertTrue(RepairStationTile.runsOnEnergy(forced), "the Drake Pickaxe runs on energy");
        h.assertFalse(RepairStationTile.runsOnEnergy(new ItemStack(Items.DIAMOND_PICKAXE)), "a diamond pickaxe does not");
        t.items.setStackInSlot(0, forced);
        long e = t.energy.getOPStored();
        h.runAfterDelay(10, () -> {
            h.assertValueEqual(t.items.getStackInSlot(0).getDamageValue(), 250, "energy tool: not repaired");
            h.assertValueEqual(t.stateNow(), RepairLogic.State.ENERGY, "energy tool state");
            h.assertValueEqual(t.energy.getOPStored(), e, "no energy used");
            // with no durability: DA's plain Drake Pickaxe and, when Draconic Evolution has it, its Wyvern Pickaxe
            t.items.setStackInSlot(0, new ItemStack(drake));
            var de = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("draconicevolution", "wyvern_pickaxe"));
            h.runAfterDelay(3, () -> {
                h.assertTrue(t.stateNow().skipped(), "plain Drake Pickaxe skipped: " + t.stateNow());
                de.ifPresent(item -> t.items.setStackInSlot(0, new ItemStack(item)));
                h.runAfterDelay(3, () -> {
                    h.assertTrue(t.stateNow().skipped(), "Draconic's Wyvern Pickaxe skipped: " + t.stateNow());
                    h.assertValueEqual(t.energy.getOPStored(), e, "still no energy used");
                    h.succeed();
                });
            });
        });
    }

    /** Pipes: a damaged repairable item goes in, a skipped one does not; a working item can't be taken, a skipped one can. */
    static void pipes(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.WYVERN);
        var in = net.neoforged.neoforge.transfer.item.ItemResource.of(Items.IRON_PICKAXE);
        ItemStack netherite = damaged(new ItemStack(Items.NETHERITE_PICKAXE), 10);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.automation.insert(0, net.neoforged.neoforge.transfer.item.ItemResource.of(netherite), 1, tx), 0,
                    "a Wyvern station refuses netherite from a pipe");
            h.assertValueEqual(t.automation.insert(0, in, 1, tx), 0, "an undamaged pickaxe is refused");
        }
        ItemStack worn = damaged(new ItemStack(Items.IRON_PICKAXE), 100);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.automation.insert(0, net.neoforged.neoforge.transfer.item.ItemResource.of(worn), 1, tx), 1, "a damaged one goes in");
            tx.commit();
        }
        h.runAfterDelay(2, () -> {
            ItemStack now = t.items.getStackInSlot(0);
            h.assertTrue(now.isDamaged(), "still repairing");
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                h.assertValueEqual(t.automation.extract(0, net.neoforged.neoforge.transfer.item.ItemResource.of(now), 1, tx), 0,
                        "a pipe can't take an item it is still repairing");
            }
            t.items.setStackInSlot(0, netherite);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                h.assertValueEqual(t.automation.extract(0, net.neoforged.neoforge.transfer.item.ItemResource.of(netherite), 1, tx), 1,
                        "a pipe takes a skipped item out");
            }
            h.succeed();
        });
    }
}
