package dev.restjack.draconicascension.repair;

import dev.restjack.draconicascension.DAGameTests;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * #421: the Repair Station on the server. A damaged, enchanted diamond pickaxe is repaired to full, paying exactly
 * {@link RepairLogic#fullCost}, with its enchantments and the anvil's repair cost left as they were, and the redstone
 * signal comes on; the worn counter only counts while it is on. Blocklisted items and items that need a higher tier are
 * left alone, and so are items that run on energy (Draconic Ascension's Drake Pickaxe, even with durability forced on
 * it) and items with no durability.
 * <p>
 * #432: a test that needs other numbers sets them on its own station ({@link RepairStationTile#testTuning}), never in
 * the shared config: tests run side by side, and a swapped config once left the blocklist on for another test's station.
 * <p>
 * #436: finished and refused items go on to the output slot; hoppers feed and empty it; pipe sides and redstone control
 * are kept; an old save loads with every side Both. The comparator reads 15 while a finished item waits (no direct
 * signal any more: it locked the hoppers).
 */
public final class RepairGameTests {
    private RepairGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("repair_station_repairs", DAGameTests.AIR_5x4x5, 200, RepairGameTests::repairs),
                new DAGameTests.Test("repair_station_worn", DAGameTests.AIR_5x4x5, 200, RepairGameTests::worn),
                new DAGameTests.Test("repair_station_blocklist", DAGameTests.AIR_5x4x5, 100, RepairGameTests::blocklist),
                new DAGameTests.Test("repair_station_energy_skip", DAGameTests.AIR_5x4x5, 100, RepairGameTests::energySkip),
                new DAGameTests.Test("repair_station_pipes", DAGameTests.AIR_5x4x5, 60, RepairGameTests::pipes),
                new DAGameTests.Test("repair_station_hoppers", DAGameTests.AIR_5x4x5, 200, RepairGameTests::hoppers),
                new DAGameTests.Test("repair_station_sides", DAGameTests.AIR_5x4x5, 60, RepairGameTests::sides),
                new DAGameTests.Test("repair_station_redstone", DAGameTests.AIR_5x4x5, 100, RepairGameTests::redstone),
                new DAGameTests.Test("repair_station_old_save", DAGameTests.AIR_5x4x5, 20, RepairGameTests::oldSave));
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

    /** What a comparator east of the station reads (#436: comparator only). */
    static int signal(GameTestHelper h) {
        BlockPos abs = h.absolutePos(AT);
        return h.getLevel().getBlockState(abs).getAnalogOutputSignal(h.getLevel(), abs, Direction.EAST);
    }

    static ItemStack in(RepairStationTile t) {
        return t.items.getStackInSlot(RepairStationTile.SLOT_IN);
    }

    static ItemStack out(RepairStationTile t) {
        return t.items.getStackInSlot(RepairStationTile.SLOT_OUT);
    }

    /**
     * A diamond pickaxe with Unbreaking III and Efficiency V, 300 damage and an anvil repair cost of 7, in a Chaotic
     * station: repaired to 0, the energy taken is the whole fullCost, enchantments and repair cost unchanged (no Mending),
     * and the block gives a signal of 15 (none while it worked). #436: the finished pickaxe waits in the output slot.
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
            ItemStack s = out(t);
            h.assertFalse(s.isEmpty(), "the pickaxe went on to the output");
            h.assertTrue(in(t).isEmpty(), "the input is free again");
            h.assertValueEqual(s.getDamageValue(), 0, "repaired");
            h.assertValueEqual(t.outStateNow(), RepairLogic.State.DONE, "why it is in the output");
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
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        t.testTuning = on; // #432: this station only; the config others run on stays as it is
        ItemStack sword = damaged(new ItemStack(Items.IRON_SWORD), 40);
        sword.set(RepairStations.WORN.get(), 2);
        t.items.setStackInSlot(0, sword);
        long start = t.energy.getOPStored();
        long need = RepairLogic.fullCost(on, 40, Items.IRON_SWORD.getDefaultInstance().getMaxDamage(), 0, 2);
        h.assertTrue(need > RepairLogic.fullCost(on, 40, Items.IRON_SWORD.getDefaultInstance().getMaxDamage(), 0, 0), "worn costs more");
        h.runAfterDelay(30, () -> {
            ItemStack s = out(t);
            h.assertValueEqual(s.getDamageValue(), 0, "repaired");
            h.assertValueEqual(s.get(RepairStations.WORN.get()), 3, "one more repair counted");
            h.assertValueEqual(start - t.energy.getOPStored(), need, "paid at the worn price");
            h.succeed();
        });
    }

    /**
     * Left alone: a blocklisted diamond pickaxe (BLOCKED) in a Chaotic station, and a netherite sword in a Wyvern one
     * (TOO_HARD). No damage taken off, no energy used, no signal; #436: both go straight on to the output.
     */
    static void blocklist(GameTestHelper h) {
        RepairLogic.Tuning d = RepairConfig.tuning();
        RepairLogic.Tuning blocked = new RepairLogic.Tuning(d.pointsPerTick(), d.buffer(), d.input(), d.opPerPoint(), d.missingScale(),
                d.enchantScale(), d.worn(), d.wornStep(), d.wornMax(), d.rules(), d.otherTier(), List.of("minecraft:diamond_pickaxe"));
        BlockPos second = AT.west(2);
        // #432: the blocklist is set on these two stations only; the config others run on stays as it is
        RepairStationTile chaotic = station(h, RepairLogic.CHAOTIC);
        chaotic.testTuning = blocked;
        chaotic.items.setStackInSlot(0, damaged(new ItemStack(Items.DIAMOND_PICKAXE), 200));
        h.setBlock(second, RepairStations.BLOCK_LIST.get(RepairLogic.WYVERN).get().defaultBlockState());
        RepairStationTile wyvern = h.getBlockEntity(second, RepairStationTile.class);
        wyvern.testTuning = blocked;
        wyvern.energy.modifyEnergyStored(wyvern.energy.getMaxOPStored());
        wyvern.items.setStackInSlot(0, damaged(new ItemStack(Items.NETHERITE_SWORD), 200));
        long e1 = chaotic.energy.getOPStored(), e2 = wyvern.energy.getOPStored();
        h.runAfterDelay(20, () -> {
            h.assertTrue(in(chaotic).isEmpty() && in(wyvern).isEmpty(), "refused items don't block the input");
            h.assertValueEqual(out(chaotic).getDamageValue(), 200, "blocklisted: not repaired");
            h.assertValueEqual(chaotic.outStateNow(), RepairLogic.State.BLOCKED, "blocklisted state");
            h.assertValueEqual(chaotic.energy.getOPStored(), e1, "blocklisted: no energy used");
            h.assertValueEqual(out(wyvern).getDamageValue(), 200, "netherite in a Wyvern station: not repaired");
            h.assertValueEqual(wyvern.outStateNow(), RepairLogic.State.TOO_HARD, "needs a higher tier");
            h.assertValueEqual(wyvern.energy.getOPStored(), e2, "too hard: no energy used");
            h.assertValueEqual(signal(h), 0, "no signal for a skipped item");
            h.succeed();
        });
    }

    /**
     * Energy-only gear is skipped: DA's Drake Pickaxe (OP and FE item capabilities) with durability forced on it stays
     * damaged (ENERGY); the plain Drake Pickaxe and Draconic's own Wyvern Pickaxe, which have no durability, are skipped
     * too. No energy used. #436: the first goes on to the output; with the output full the next ones wait in the input.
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
            h.assertValueEqual(out(t).getDamageValue(), 250, "energy tool: not repaired, passed on");
            h.assertValueEqual(t.outStateNow(), RepairLogic.State.ENERGY, "energy tool state");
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

    /**
     * Pipes (#436): any item goes into the input, never into the output; an item it is still repairing can't be taken;
     * one it can't repair (netherite in a Wyvern station) goes on to the output and a pipe takes it from there.
     */
    static void pipes(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.WYVERN);
        ItemStack netherite = damaged(new ItemStack(Items.NETHERITE_PICKAXE), 10);
        ItemStack worn = damaged(new ItemStack(Items.IRON_PICKAXE), 100);
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.automation.insert(RepairStationTile.SLOT_OUT, ItemResource.of(worn), 1, tx), 0, "nothing goes into the output");
            h.assertValueEqual(t.automation.insert(ItemResource.of(worn), 1, tx), 1, "a damaged one goes in");
            tx.commit();
        }
        h.assertValueEqual(in(t).getItem(), Items.IRON_PICKAXE, "into the input slot");
        h.runAfterDelay(2, () -> {
            ItemStack now = in(t);
            h.assertTrue(now.isDamaged(), "still repairing");
            try (var tx = Transaction.openRoot()) {
                h.assertValueEqual(t.automation.extract(ItemResource.of(now), 1, tx), 0, "a pipe can't take an item it is still repairing");
            }
            t.items.setStackInSlot(RepairStationTile.SLOT_IN, ItemStack.EMPTY);
            try (var tx = Transaction.openRoot()) {
                h.assertValueEqual(t.automation.insert(ItemResource.of(netherite), 1, tx), 1, "a Wyvern station takes netherite from a pipe now");
                tx.commit();
            }
            h.runAfterDelay(2, () -> {
                h.assertValueEqual(out(t).getItem(), Items.NETHERITE_PICKAXE, "refused: passed on to the output");
                try (var tx = Transaction.openRoot()) {
                    h.assertValueEqual(t.automation.extract(ItemResource.of(out(t)), 1, tx), 1, "a pipe takes it from the output");
                }
                h.succeed();
            });
        });
    }

    /** A hopper over a station and a hopper under it (facing down into a chest-free spot, it just holds what it pulls). */
    static void hopperPair(GameTestHelper h, BlockPos top, BlockPos bottom) {
        h.setBlock(top, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        h.setBlock(bottom, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
    }

    /**
     * #436 done-when: a hopper feeds a Chaotic station a damaged iron pickaxe, a stick (no durability) and a Drake
     * Pickaxe (runs on energy); a hopper under it takes all three out, the pickaxe repaired, the others as they were.
     */
    static void hoppers(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        BlockPos top = AT.above(), bottom = AT.below();
        hopperPair(h, top, bottom);
        HopperBlockEntity feed = h.getBlockEntity(top, HopperBlockEntity.class);
        HopperBlockEntity take = h.getBlockEntity(bottom, HopperBlockEntity.class);
        var drake = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("draconicascension", "drake_pickaxe"));
        feed.setItem(0, damaged(new ItemStack(Items.IRON_PICKAXE), 60));
        feed.setItem(1, new ItemStack(Items.STICK));
        feed.setItem(2, new ItemStack(drake));
        h.succeedWhen(() -> {
            int pick = -1;
            boolean stick = false, energy = false;
            for (int i = 0; i < take.getContainerSize(); i++) {
                ItemStack s = take.getItem(i);
                if (s.is(Items.IRON_PICKAXE)) pick = s.getDamageValue();
                if (s.is(Items.STICK)) stick = true;
                if (s.is(drake)) energy = true;
            }
            h.assertValueEqual(pick, 0, "the repaired pickaxe came out at the bottom");
            h.assertTrue(stick, "the stick (no durability) passed through");
            h.assertTrue(energy, "the Drake Pickaxe (runs on energy) passed through");
            h.assertTrue(feed.isEmpty(), "the feeding hopper is empty");
            h.assertTrue(in(t).isEmpty() && out(t).isEmpty(), "nothing left in the station");
        });
    }

    /**
     * #436 sides: Off takes nothing and gives nothing, In only takes, Out only gives, Both both; an old station (and a new
     * one) starts with every side Both. A hopper over a top side set Off keeps its item.
     */
    static void sides(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        for (Direction d : Direction.values()) h.assertValueEqual(t.side(d.get3DDataValue()), dev.restjack.draconicascension.MachineSides.BOTH, "default Both: " + d);
        t.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE); // nothing moves on by itself while this test looks at the slots
        ItemStack stick = new ItemStack(Items.STICK);
        t.setSide(Direction.NORTH.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OFF);
        t.setSide(Direction.SOUTH.get3DDataValue(), dev.restjack.draconicascension.MachineSides.IN);
        t.setSide(Direction.WEST.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OUT);
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(Direction.NORTH).insert(ItemResource.of(stick), 1, tx), 0, "Off: no input");
            h.assertValueEqual(t.itemsFor(Direction.WEST).insert(ItemResource.of(stick), 1, tx), 0, "Out: no input");
            h.assertValueEqual(t.itemsFor(Direction.SOUTH).insert(ItemResource.of(stick), 1, tx), 1, "In: input");
        }
        t.items.setStackInSlot(RepairStationTile.SLOT_OUT, stick.copy());
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(Direction.NORTH).extract(ItemResource.of(stick), 1, tx), 0, "Off: no output");
            h.assertValueEqual(t.itemsFor(Direction.SOUTH).extract(ItemResource.of(stick), 1, tx), 0, "In: no output");
            h.assertValueEqual(t.itemsFor(Direction.WEST).extract(ItemResource.of(stick), 1, tx), 1, "Out: output");
        }
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(Direction.EAST).extract(ItemResource.of(stick), 1, tx), 1, "Both: output");
        }
        t.items.setStackInSlot(RepairStationTile.SLOT_OUT, ItemStack.EMPTY);
        t.setRSMode(IRSSwitchable.RSMode.ALWAYS_ACTIVE);
        // a hopper over a top side set Off keeps its item
        t.setSide(Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OFF);
        h.setBlock(AT.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity feed = h.getBlockEntity(AT.above(), HopperBlockEntity.class);
        feed.setItem(0, damaged(new ItemStack(Items.IRON_PICKAXE), 60));
        h.runAfterDelay(30, () -> {
            h.assertTrue(feed.getItem(0).is(Items.IRON_PICKAXE), "the hopper over an Off side kept its pickaxe");
            h.assertTrue(in(t).isEmpty() && out(t).isEmpty(), "nothing went in");
            h.succeed();
        });
    }

    /**
     * #436 redstone: "needs a signal" with no signal repairs nothing and moves nothing on (a refused item stays too); a
     * redstone block next to it starts it: the pickaxe is repaired and goes on, then the stick goes on.
     */
    static void redstone(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.CHAOTIC);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        t.items.setStackInSlot(RepairStationTile.SLOT_IN, damaged(new ItemStack(Items.IRON_PICKAXE), 60));
        long e = t.energy.getOPStored();
        h.runAfterDelay(10, () -> {
            h.assertValueEqual(in(t).getDamageValue(), 60, "no signal: not repaired");
            h.assertValueEqual(t.stateNow(), RepairLogic.State.OFF, "stopped by redstone control");
            h.assertValueEqual(t.energy.getOPStored(), e, "no energy used");
            t.items.setStackInSlot(RepairStationTile.SLOT_IN, new ItemStack(Items.STICK));
            h.runAfterDelay(5, () -> {
                h.assertTrue(in(t).is(Items.STICK), "no signal: a refused item is not moved on either");
                h.assertTrue(out(t).isEmpty(), "output empty");
                t.items.setStackInSlot(RepairStationTile.SLOT_IN, damaged(new ItemStack(Items.IRON_PICKAXE), 60));
                h.setBlock(AT.west(), Blocks.REDSTONE_BLOCK);
                h.succeedWhen(() -> {
                    h.assertTrue(out(t).is(Items.IRON_PICKAXE), "with a signal: repaired and moved on");
                    h.assertValueEqual(out(t).getDamageValue(), 0, "repaired");
                });
            });
        });
    }

    /** #436: a station saved before it had sides (no "sides" in its tag) loads with every side Both; sides are saved. */
    static void oldSave(GameTestHelper h) {
        RepairStationTile t = station(h, RepairLogic.WYVERN);
        t.setSide(Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OUT);
        var tag = new net.minecraft.nbt.CompoundTag();
        t.writeExtraNBT(tag);
        h.assertValueEqual(tag.getCompoundOrEmpty("repair").getIntOr("sides", -1), t.sides.get(), "sides saved");
        t.setSide(Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OFF);
        t.readExtraNBT(tag);
        h.assertValueEqual(t.side(Direction.UP.get3DDataValue()), dev.restjack.draconicascension.MachineSides.OUT, "sides loaded");
        tag.getCompoundOrEmpty("repair").remove("sides");
        t.readExtraNBT(tag);
        h.assertValueEqual(t.sides.get(), dev.restjack.draconicascension.MachineSides.ALL_BOTH, "an old station: every side Both");
        h.succeed();
    }
}
