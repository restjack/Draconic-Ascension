package dev.restjack.draconicascension.compat;

import com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.repair.RepairStations;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #460: the computer controls on real blocks, without CC: Tweaked (the server does not load it; the peripherals only
 * call these block methods). A block no player owns refuses a computer's redstone change and keeps its mode; an owned
 * block takes it; an unknown word changes nothing. Each test uses its own blocks and never touches the config.
 */
public final class ComputerGameTests {
    private ComputerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("computer_redstone_repair_station", DAGameTests.AIR_5x4x5, 20, ComputerGameTests::repairStation),
                new DAGameTests.Test("computer_redstone_machines", DAGameTests.AIR_5x4x5, 20, ComputerGameTests::machines),
                new DAGameTests.Test("computer_redstone_solar_crystal", DAGameTests.AIR_5x4x5, 20, ComputerGameTests::solarCrystal));
    }

    static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-cc-" + id.toString().substring(0, 6)));
    }

    /** No owner: refused, mode kept. Owned: every word sets the matching mode; an unknown word is refused. */
    static void repairStation(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, RepairStations.BLOCK_LIST.getFirst().get());
        RepairStationTile t = h.getBlockEntity(at, RepairStationTile.class);
        h.assertValueEqual(t.getRSMode(), RSMode.ALWAYS_ACTIVE, "a new station runs always");
        h.assertValueEqual(t.computerRedstone("always_off"), ComputerAccess.NO_OWNER, "no owner: refused");
        h.assertValueEqual(t.getRSMode(), RSMode.ALWAYS_ACTIVE, "no owner: the mode is kept");

        t.owner.placed(player(h));
        h.assertTrue(t.computerRedstone("always_off") == null, "owned: set");
        h.assertValueEqual(t.getRSMode(), RSMode.NEVER_ACTIVE, "always_off is Brandon's Core's Never active");
        h.assertFalse(t.running(), "turned off: the station does not run");
        h.assertTrue(t.computerRedstone("with_signal") == null, "owned: set");
        h.assertValueEqual(t.getRSMode(), RSMode.ACTIVE_HIGH, "with_signal");
        h.assertTrue(t.computerRedstone("WITHOUT_SIGNAL") == null, "any case");
        h.assertValueEqual(t.getRSMode(), RSMode.ACTIVE_LOW, "without_signal");
        h.assertTrue(t.computerRedstone("pulse") != null, "an unknown word is refused");
        h.assertValueEqual(t.getRSMode(), RSMode.ACTIVE_LOW, "and changes nothing");
        h.assertValueEqual(ComputerAccess.redstoneName(t.getRSMode().index), "without_signal", "read back as the computer sees it");
        h.succeed();
    }

    /** The Compact Generator and the Mob Grinder: the same owner rule. */
    static void machines(GameTestHelper h) {
        BlockPos g = new BlockPos(1, 1, 2), m = new BlockPos(3, 1, 2);
        h.setBlock(g, CompactGenerators.BLOCK_LIST.getFirst().get());
        h.setBlock(m, MobGrinders.BLOCK_LIST.getFirst().get());
        CompactGeneratorTile gen = h.getBlockEntity(g, CompactGeneratorTile.class);
        MobGrinderTile grinder = h.getBlockEntity(m, MobGrinderTile.class);

        h.assertValueEqual(gen.computerRedstone("always_off"), ComputerAccess.NO_OWNER, "generator, no owner: refused");
        h.assertValueEqual(gen.getRSMode(), RSMode.ALWAYS_ACTIVE, "generator, no owner: kept");
        h.assertValueEqual(grinder.computerRedstone("always_off"), ComputerAccess.NO_OWNER, "grinder, no owner: refused");
        h.assertValueEqual(grinder.getRSMode(), RSMode.ALWAYS_ACTIVE, "grinder, no owner: kept");

        FakePlayer p = player(h);
        gen.owner.placed(p);
        grinder.owner.placed(p);
        h.assertTrue(gen.computerRedstone("always_off") == null, "generator, owned: set");
        h.assertValueEqual(gen.getRSMode(), RSMode.NEVER_ACTIVE, "generator off");
        h.assertTrue(grinder.computerRedstone("with_signal") == null, "grinder, owned: set");
        h.assertValueEqual(grinder.getRSMode(), RSMode.ACTIVE_HIGH, "grinder with signal");
        h.succeed();
    }

    /** The Solar Crystal keeps its mode as the shared code; a crystal placed by no player refuses too. */
    static void solarCrystal(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, SolarCrystals.BLOCK_LIST.getFirst().get());
        SolarCrystalTile t = h.getBlockEntity(at, SolarCrystalTile.class);
        h.assertValueEqual(t.computerRedstone("always_off"), ComputerAccess.NO_OWNER, "no owner: refused");
        h.assertValueEqual((int) t.redstone.get(), 0, "no owner: Always on kept");

        t.owner.set(player(h).getUUID());
        h.assertTrue(t.computerRedstone("always_off") == null, "owned: set");
        h.assertValueEqual((int) t.redstone.get(), 3, "Always off is code 3");
        h.assertValueEqual(ComputerAccess.redstoneName(t.redstone.get()), "always_off", "read back");
        h.succeed();
    }
}
