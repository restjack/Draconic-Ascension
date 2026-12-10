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
    static final List<String> IDS = List.of("creative_compact_generator", "creative_compact_energy_core", "creative_solar_crystal", "creative_rift_charger", "creative_mob_grinder", "creative_field_crystal",
            "creative_ward_crystal", "creative_celestial_manipulator", "creative_dislocator_pedestal",
            "creative_rift_vault", "creative_weave_relay", "creative_weave_io", "creative_soul_spawner");

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("creative_blocks_registered", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::registered),
                new DAGameTests.Test("creative_generator_needs_no_fuel", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::generator),
                new DAGameTests.Test("creative_core_never_empty_or_full", DAGameTests.AIR_5x4x5, 40, CreativeTierGameTests::core),
                new DAGameTests.Test("creative_solar_full_under_a_roof", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::solar),
                new DAGameTests.Test("creative_charger_charges_with_no_power", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::charger),
                new DAGameTests.Test("creative_grinder_needs_no_power", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::grinder),
                new DAGameTests.Test("creative_field_crystal_powers_with_no_links", DAGameTests.AIR_5x4x5, 80, CreativeTierGameTests::field),
                new DAGameTests.Test("creative_ward_needs_no_power", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::ward),
                new DAGameTests.Test("creative_celestial_needs_no_power", DAGameTests.AIR_5x4x5, 60, CreativeTierGameTests::celestial),
                new DAGameTests.Test("creative_pedestal_portals_free", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::pedestal),
                new DAGameTests.Test("creative_weave_crystals_flagged", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::weave),
                new DAGameTests.Test("creative_labels_say_creative", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::labels),
                new DAGameTests.Test("creative_celestial_no_cooldown", DAGameTests.AIR_5x4x5, 20, CreativeTierGameTests::celestialCooldown),
                new DAGameTests.Test("creative_rift_full_while_pushing", DAGameTests.AIR_5x4x5, 100, CreativeTierGameTests::rift));
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T place(GameTestHelper h, BlockPos pos, Block block, Class<T> tile) {
        h.setBlock(pos, block);
        return h.getBlockEntity(pos, tile);
    }

    /**
     * #310: runs {@code check} after every tick from 1 to {@code ticks}, then {@code end}, then succeeds. Over more than a
     * second, so a block that pays once a second (or on some ticks only) is seen on the tick it pays.
     */
    private static void everyTick(GameTestHelper h, int ticks, Runnable check, Runnable end) {
        for (int t = 1; t <= ticks; t++) {
            int tick = t;
            h.runAfterDelay(tick, () -> {
                check.run();
                if (tick == ticks) {
                    end.run();
                    h.succeed();
                }
            });
        }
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

    /**
     * With no power source the Creative grinder's buffer is full (it never stops for power). #310: zombies stand in its
     * box, so it strikes and pays; the buffer is checked after every tick, so a strike tick is always seen.
     */
    static void grinder(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        var g = place(h, pos, dev.restjack.draconicascension.grinder.MobGrinders.CREATIVE.get(), dev.restjack.draconicascension.grinder.MobGrinderTile.class);
        h.assertTrue(g.creative() && g.tier() == dev.restjack.draconicascension.grinder.GrinderLogic.CHAOTIC, "creative, on Chaotic numbers");
        BlockPos front = pos.relative(g.facing());
        for (int i = 0; i < 6; i++) h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, front);
        everyTick(h, 30,
                () -> h.assertTrue(g.opStorage.getOPStored() > 0 && g.opStorage.getOPStored() == g.opStorage.getMaxOPStored(),
                        "buffer full with no power, got " + g.opStorage.getOPStored() + " / " + g.opStorage.getMaxOPStored()),
                () -> h.assertTrue(g.kills.get() > 0, "it struck and paid for it (kills: " + g.kills.get() + ")"));
    }

    /**
     * With no relay linked in, the Creative Field Crystal fills a core inside its box. #310: its buffer stays full after
     * every tick while it feeds the core (it found the core on its first scan, within a second).
     */
    static void field(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        var f = place(h, pos, dev.restjack.draconicascension.fieldcrystal.FieldCrystals.CREATIVE.get(), dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile.class);
        h.assertTrue(f.creative() && f.getTier() == CreativeTier.TIER, "creative, on Chaotic numbers");
        CompactCoreTile core = place(h, pos.east(), Gadgets.CORES.get(0).get(), CompactCoreTile.class);
        everyTick(h, 45,
                () -> h.assertTrue(f.getMaxEnergyStored() > 0 && f.getEnergyStored() == f.getMaxEnergyStored(),
                        "buffer full with nothing linked in, got " + f.getEnergyStored() + " / " + f.getMaxEnergyStored()),
                () -> h.assertTrue(core.storeStored() > 0, "the core in its box got OP with nothing linked in"));
    }

    /**
     * With nothing linked in, the Creative Ward Crystal's buffer stays full. #308: checked after every tick for more
     * than a second, so the tick the ward pays its second (any phase: its timer starts from its position) is always seen.
     */
    static void ward(GameTestHelper h) {
        var w = place(h, new BlockPos(2, 1, 2), dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get(), dev.restjack.draconicascension.ward.WardCrystalTile.class);
        h.assertTrue(w.creative() && w.getTier() == CreativeTier.TIER, "creative, on Chaotic numbers");
        for (int t = 1; t <= 25; t++) {
            int tick = t;
            h.runAfterDelay(tick, () -> {
                h.assertTrue(w.getMaxEnergyStored() > 0 && w.getEnergyStored() == w.getMaxEnergyStored(),
                        "buffer full with no power, got " + w.getEnergyStored() + " / " + w.getMaxEnergyStored());
                if (tick == 25) h.succeed();
            });
        }
    }

    /**
     * With no power source the Creative Celestial Manipulator's buffer is full, so every action can run. #310: its weather
     * lock (Clear, the test world's weather) pays every tick, and the buffer is still full after every tick.
     */
    static void celestial(GameTestHelper h) {
        var c = place(h, new BlockPos(2, 1, 2), dev.restjack.draconicascension.celestial.Celestials.CREATIVE.get(), dev.restjack.draconicascension.celestial.CelestialTile.class);
        h.assertTrue(c.creative() && c.tier() == dev.restjack.draconicascension.celestial.CelestialLogic.CHAOTIC, "creative, on Chaotic numbers");
        c.lock.set((byte) dev.restjack.draconicascension.celestial.CelestialLogic.LOCK_CLEAR);
        everyTick(h, 30,
                () -> h.assertTrue(c.opStorage.getOPStored() > 0 && c.opStorage.getOPStored() == c.opStorage.getMaxOPStored(),
                        "buffer full with no power, got " + c.opStorage.getOPStored() + " / " + c.opStorage.getMaxOPStored()),
                () -> {
                    h.assertTrue(c.lockState.get() == dev.restjack.draconicascension.celestial.CelestialTile.ST_ON, "the lock held and paid, state " + c.lockState.get());
                    c.lock.set((byte) dev.restjack.draconicascension.celestial.CelestialLogic.LOCK_OFF); // lets go of the shared lock
                });
    }

    /** A Creative pedestal's portal costs nothing, to the far side of the world or another dimension; a Chaotic one pays. */
    static void pedestal(GameTestHelper h) {
        var c = place(h, new BlockPos(1, 1, 1), dev.restjack.draconicascension.pedestal.Pedestals.CREATIVE.get(), dev.restjack.draconicascension.pedestal.PedestalTile.class);
        var n = place(h, new BlockPos(3, 1, 3), dev.restjack.draconicascension.pedestal.Pedestals.BLOCK_LIST.get(3).get(), dev.restjack.draconicascension.pedestal.PedestalTile.class);
        h.assertTrue(c.creative && c.tier == CreativeTier.TIER, "creative, on Chaotic numbers");
        var far = farPoint();
        h.assertTrue(c.cost(far) == 0, "a Creative portal is free, got " + c.cost(far));
        h.assertTrue(n.cost(far) > 0, "a Chaotic portal there costs power");
        h.succeed();
    }

    private static dev.restjack.draconicascension.pedestal.PedestalPoint farPoint() {
        return new dev.restjack.draconicascension.pedestal.PedestalPoint(java.util.UUID.randomUUID(), "far", 20_000, 80, 20_000, "minecraft:the_nether", 0, 0);
    }

    /** The Creative Weave Relay and I/O come up creative on the Chaotic row (their bigger numbers: WeaveCreativeTest). */
    static void weave(GameTestHelper h) {
        var r = place(h, new BlockPos(1, 1, 1), dev.restjack.draconicascension.weave.Weave.CREATIVE_RELAY.get(), dev.restjack.draconicascension.weave.WeaveTile.class);
        var io = place(h, new BlockPos(3, 1, 3), dev.restjack.draconicascension.weave.Weave.CREATIVE_IO.get(), dev.restjack.draconicascension.weave.WeaveTile.class);
        h.assertTrue(r.creative() && !r.io() && r.tier() == CreativeTier.TIER, "Creative Weave Relay");
        h.assertTrue(io.creative() && io.io() && io.tier() == CreativeTier.TIER, "Creative Weave I/O");
        var plain = place(h, new BlockPos(1, 1, 3), dev.restjack.draconicascension.weave.Weave.RELAYS.get(3).get(), dev.restjack.draconicascension.weave.WeaveTile.class);
        h.assertTrue(!plain.creative(), "a Chaotic relay is not creative");
        h.succeed();
    }

    /** #193: the shared tier name says Creative for a Creative block, and a Creative ward's copied settings say so too. */
    static void labels(GameTestHelper h) {
        net.minecraft.network.chat.Component chaotic = net.minecraft.network.chat.Component.literal("Chaotic");
        h.assertTrue(CreativeTier.tierName(true, chaotic).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals(CreativeTier.NAME_KEY), "a Creative block is named Creative");
        h.assertTrue(CreativeTier.tierName(false, chaotic) == chaotic, "any other block keeps its tier name");
        h.assertTrue(CreativeTier.tierKey("tier.", true, 3).equals("tier.creative") && CreativeTier.tierKey("tier.", false, 3).equals("tier.3"), "screen tier keys");
        h.assertTrue(CreativeTier.blockKey(true, "chaotic", "ward_crystal").equals("block.draconicascension.creative_ward_crystal")
                && CreativeTier.blockKey(false, "drake", "ward_crystal").equals("block.draconicascension.drake_ward_crystal"), "block name keys");
        for (String family : List.of("rift_charger", "ward_crystal"))
            h.assertTrue(BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath(MODID, CreativeTier.blockKey(true, "chaotic", family).substring("block.draconicascension.".length()))),
                    "the Creative name key names a real block: " + family);
        var w = place(h, new BlockPos(1, 1, 1), dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get(), dev.restjack.draconicascension.ward.WardCrystalTile.class);
        var plain = place(h, new BlockPos(3, 1, 3), dev.restjack.draconicascension.ward.WardCrystals.BLOCK_LIST.get(3).get(), dev.restjack.draconicascension.ward.WardCrystalTile.class);
        h.assertTrue(w.settingsTag().getBooleanOr("creative", false), "a Creative ward's settings say Creative");
        h.assertTrue(!plain.settingsTag().contains("creative"), "a Chaotic ward's settings carry no Creative flag");
        h.succeed();
    }

    /** #193: a Chaotic run's saved time never makes the Creative Celestial Manipulator wait. */
    static void celestialCooldown(GameTestHelper h) {
        var c = place(h, new BlockPos(2, 1, 2), dev.restjack.draconicascension.celestial.Celestials.CREATIVE.get(), dev.restjack.draconicascension.celestial.CelestialTile.class);
        var data = dev.restjack.draconicascension.celestial.CelestialData.get(h.getLevel().getServer());
        int t = dev.restjack.draconicascension.celestial.CelestialLogic.CHAOTIC;
        long before = data.lastRun[t];
        data.lastRun[t] = h.getLevel().getServer().overworld().getGameTime(); // as if a Chaotic block just ran
        try {
            h.assertTrue(c.cooldownLeft() == 0, "Creative has no cooldown, got " + c.cooldownLeft());
        } finally {
            data.lastRun[t] = before; // the shared saved time is put back as it was
        }
        h.succeed();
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

    /**
     * #310: a Creative Rift Crystal (Source, In and Out) on a channel pushes into a core on its east side; its buffer is
     * still full after every tick. It comes online on its once-a-second check, so the window is two seconds.
     */
    static void rift(GameTestHelper h) {
        var p = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "da-test-creative-rift"));
        String[] why = new String[1];
        var ch = dev.restjack.draconicascension.rift.RiftEngine.INSTANCE.create(p, "da-test-creative-rift", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        BlockPos pos = new BlockPos(2, 1, 2);
        var r = place(h, pos, dev.restjack.draconicascension.rift.RiftContent.CRYSTALS.get(dev.restjack.draconicascension.rift.RiftLogic.CREATIVE).get(), dev.restjack.draconicascension.rift.RiftCrystalTile.class);
        CompactCoreTile core = place(h, pos.east(), Gadgets.CORES.get(0).get(), CompactCoreTile.class);
        r.riftClaim(p);
        r.setMode(dev.restjack.draconicascension.rift.RiftLogic.MODE_BOTH);
        r.setFace(Direction.EAST.ordinal(), dev.restjack.draconicascension.rift.RiftLogic.FACE_PUSH);
        r.setChannel(ch.id, p);
        everyTick(h, 45,
                () -> {
                    long cap = r.capOP();
                    h.assertTrue(cap > 0 && r.storedOP() == cap, "buffer full while it pushes, got " + r.storedOP() + " / " + cap);
                },
                () -> {
                    h.assertTrue(core.storeStored() > 0, "the core on its Push side got OP");
                    dev.restjack.draconicascension.rift.RiftEngine.INSTANCE.delete(ch, "gametest");
                });
    }
}
