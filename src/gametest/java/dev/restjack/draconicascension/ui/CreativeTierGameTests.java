package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.riftcharge.RiftCharge;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Creative versions of the tiered blocks (#181): each one is registered next to its family (the other tiers keep their
 * ids), and each skips its cost: fuel, power or reach limits.
 */
public final class CreativeTierGameTests {
    private CreativeTierGameTests() {}

    /** Every Creative block #181 adds (the Creative Rift Crystal came with #128). */
    static final List<String> IDS = List.of("creative_compact_generator", "creative_compact_energy_core", "creative_solar_crystal", "creative_rift_charger", "creative_mob_grinder");

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("creative_blocks_registered", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::registered),
                new DAGameTests.Test("creative_generator_needs_no_fuel", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::generator),
                new DAGameTests.Test("creative_core_never_empty_or_full", DAGameTests.AIR_5x4x5, 40, CreativeTierGameTests::core),
                new DAGameTests.Test("creative_solar_full_under_a_roof", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::solar),
                new DAGameTests.Test("creative_charger_charges_with_no_power", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::charger),
                new DAGameTests.Test("creative_grinder_needs_no_power", DAGameTests.AIR_5x4x5, 40, CreativeTierGameTests::grinder));
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T place(GameTestHelper h, BlockPos pos, Block block, Class<T> tile) {
        h.setBlock(pos, block);
        return h.getBlockEntity(pos, tile);
    }

    /** Every Creative block and its item exist, and the Chaotic block of each family is still there. */
    static void registered(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        for (String id : IDS) {
            Identifier key = Identifier.fromNamespaceAndPath(MODID, id);
            if (!BuiltInRegistries.BLOCK.containsKey(key)) bad.add(id + " block");
            if (!BuiltInRegistries.ITEM.containsKey(key)) bad.add(id + " item");
            Identifier chaotic = Identifier.fromNamespaceAndPath(MODID, "chaotic_" + id.substring(CreativeTier.PREFIX.length()));
            if (!BuiltInRegistries.BLOCK.containsKey(chaotic)) bad.add(chaotic + " gone");
        }
        h.assertTrue(bad.isEmpty(), "missing: " + bad);
        h.succeed();
    }

    /** The Creative core gives and takes more than it holds and is still half full after the next tick. */
    static void core(GameTestHelper h) {
        CompactCoreTile c = place(h, new BlockPos(2, 1, 2), Gadgets.CREATIVE_CORE.get(), CompactCoreTile.class);
        h.assertTrue(c.creative() && c.tier() == CreativeTier.TIER, "creative, on Chaotic numbers");
        long cap = c.energy.getMaxOPStored();
        h.runAfterDelay(2, () -> {
            h.assertTrue(c.storeExtract(cap) == cap / 2, "gives half its buffer in one go");
            h.assertTrue(c.storeStored() == cap / 2, "and is half full again at once");
            h.assertTrue(c.storeInsert(cap) == cap - cap / 2, "takes half its buffer in one go");
            h.assertTrue(c.storeRoom() == cap - cap / 2, "and has room again at once");
            h.succeed();
        });
    }

    /** Under a roof (no sky) the Creative Solar Crystal still makes its full Chaotic peak. */
    static void solar(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.STONE);
        SolarCrystalTile s = place(h, pos, SolarCrystals.CREATIVE.get(), SolarCrystalTile.class);
        h.assertTrue(s.creative() && s.getTier() == CreativeTier.TIER, "creative, on Chaotic numbers");
        h.succeedWhen(() -> h.assertTrue(s.output.get() == s.tuning().peak()[CreativeTier.TIER], "full peak under a roof, got " + s.output.get()));
    }

    /** An empty Creative charger (no buffer, no channel) charges the DE sword in its charge slot. */
    static void charger(GameTestHelper h) {
        ChargerTile c = place(h, new BlockPos(2, 1, 2), RiftCharge.CREATIVE.get(), ChargerTile.class);
        h.assertTrue(c.creative && c.tier == CreativeTier.TIER, "creative, on Chaotic numbers");
        ItemStack sword = new ItemStack(com.brandon3055.draconicevolution.init.DEContent.SWORD_DRACONIC.get());
        try (var host = com.brandon3055.draconicevolution.api.capability.DECapabilities.getHost(sword)) { // as ChargerGameTests: an energy module
            var e = com.brandon3055.draconicevolution.init.DEModules.DRACONIC_ENERGY.get().createEntity();
            e.setPos(0, 0);
            host.addModule(e, new com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext(sword, null, net.minecraft.world.entity.EquipmentSlot.MAINHAND));
        }
        c.items.setStackInSlot(0, sword);
        h.succeedWhen(() -> {
            var e = com.brandon3055.brandonscore.utils.EnergyUtils.getStorage(c.items.getStackInSlot(0));
            h.assertTrue(e != null && e.getOPStored() > 0, "the sword got OP");
            h.assertTrue(c.opStorage.getOPStored() == 0, "with nothing in the buffer");
        });
    }

    /** With no power source the Creative grinder's buffer is full (it never stops for power). */
    static void grinder(GameTestHelper h) {
        var g = place(h, new BlockPos(2, 1, 2), dev.restjack.draconicascension.grinder.MobGrinders.CREATIVE.get(), dev.restjack.draconicascension.grinder.MobGrinderTile.class);
        h.assertTrue(g.creative() && g.tier() == dev.restjack.draconicascension.grinder.GrinderLogic.CHAOTIC, "creative, on Chaotic numbers");
        h.succeedWhen(() -> h.assertTrue(g.opStorage.getOPStored() > 0 && g.opStorage.getOPStored() == g.opStorage.getMaxOPStored(),
                "buffer full with no power, got " + g.opStorage.getOPStored()));
    }

    /** With no fuel at all the Creative generator's buffer is full and it fills a core on its Out side. */
    static void generator(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        CompactGeneratorTile g = place(h, pos, CompactGenerators.CREATIVE.get(), CompactGeneratorTile.class);
        h.assertTrue(g.creative() && g.tier() == CreativeTier.TIER, "creative, on Chaotic numbers");
        BlockPos abs = h.absolutePos(pos);
        h.getLevel().setBlockAndUpdate(abs.east(), Gadgets.CORES.get(0).get().defaultBlockState());
        CompactCoreTile east = (CompactCoreTile) h.getLevel().getBlockEntity(abs.east());
        g.faces.set((byte) (1 << Direction.EAST.get3DDataValue()));
        h.succeedWhen(() -> {
            h.assertTrue(g.fuelOnHand() == 0, "no fuel in it");
            h.assertTrue(g.opStorage.getOPStored() == g.opStorage.getMaxOPStored(), "buffer full with no fuel, got " + g.opStorage.getOPStored());
            h.assertTrue(east.storeStored() > 0, "the core on its Out side got OP");
        });
    }
}
