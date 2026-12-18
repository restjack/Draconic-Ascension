package dev.restjack.draconicascension.nexus;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftConfig;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import dev.restjack.draconicascension.vault.VaultKey;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.List;
import java.util.UUID;

/**
 * Chaotic Rift Nexus (#12): linking two dimensions' channels (power, vault key, tank), the upkeep drain, an upkeep
 * failure (the link pauses, nothing is lost, it comes back when fed) and the feature switch off. Each check sets the
 * switch for its own call only, within one tick, so tests running beside it never see the change. Each test has
 * its own owner, so their links never meet. A second's work is run with {@link NexusTile#secondForTest()}.
 */
public final class NexusGameTests {
    private NexusGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_nexus_links_dimensions", DAGameTests.AIR_5x4x5, 60, NexusGameTests::linksDimensions),
                new DAGameTests.Test("rift_nexus_upkeep_drain", DAGameTests.AIR_5x4x5, 60, NexusGameTests::upkeepDrain),
                new DAGameTests.Test("rift_nexus_upkeep_failure_keeps_all", DAGameTests.AIR_5x4x5, 60, NexusGameTests::upkeepFailure),
                new DAGameTests.Test("rift_nexus_switch_off", DAGameTests.AIR_5x4x5, 60, NexusGameTests::switchOff));
    }

    private static final BlockPos AT = new BlockPos(1, 1, 1);

    static NexusTile place(GameTestHelper h, UUID owner, long op) {
        h.setBlock(AT, Nexus.BLOCK.get());
        NexusTile t = h.getBlockEntity(AT, NexusTile.class);
        t.ownerForTest(owner, "da-test");
        t.opStorage.modifyEnergyStored(op);
        t.linkOn.set(false); // the switch is on by default: the Nexus waits until the test turns its Link on
        return t;
    }

    /** Runs {@code body} with the riftNexus switch on or off (#484: for this call only, never the shared config). */
    static void withSwitch(boolean on, Runnable body) {
        NexusLinks.withSwitchForTest(on, body);
    }

    static long second() {
        return NexusLogic.perSecond(NexusConfig.tuning());
    }

    /** A Drake channel owned by {@code owner}, and whether its Overworld and Nether ends reach each other in the engine's plan. */
    static boolean crosses(UUID owner) {
        RiftChannel ch = new RiftChannel(UUID.randomUUID());
        ch.owner = owner;
        RiftLogic.End over = new RiftLogic.End("minecraft:overworld", 0, 64, 0, RiftLogic.DRAKE, false);
        RiftLogic.End nether = new RiftLogic.End("minecraft:the_nether", 0, 64, 0, RiftLogic.DRAKE, false);
        return RiftLogic.fees(RiftConfig.get(), false, 0, RiftEngine.LINKED.test(ch)).reaches(over, nether);
    }

    /** Power, a Personal vault key and a Draconic tank away from home: crossed while linked, normal again after. */
    static void linksDimensions(GameTestHelper h) {
        UUID owner = UUID.randomUUID(), stranger = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(owner, "da-test-" + owner.toString().substring(0, 8)));
        NexusTile n = place(h, owner, second() * 10);
        BlockPos tankAt = new BlockPos(3, 1, 3);
        h.setBlock(tankAt, Tanks.block(2));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        tank.owner.placed(p);
        tank.keyForTest(DyeColor.LIME.getId(), DyeColor.PURPLE.getId(), DyeColor.CYAN.getId());
        VaultKey mine = new VaultKey(VaultKey.Scope.PERSONAL, owner, 1, 2, 3, 0), theirs = new VaultKey(VaultKey.Scope.PERSONAL, stranger, 1, 2, 3, 0);
        h.startSequence().thenIdle(2).thenExecute(() -> withSwitch(true, () -> {
            var ch = tank.channel();
            h.assertTrue(ch != null, "tank not on a channel");
            ch.home = "minecraft:the_nether";
            h.assertFalse(crosses(owner), "a Drake channel crossed before the link");
            h.assertTrue(tank.away(ch), "tank not away from home before the link");
            n.linkOn.set(true);
            n.secondForTest();
            h.assertTrue(n.linked(), "not linked: " + NexusLogic.stateKey(n.state()));
            h.assertTrue(crosses(owner), "the owner's channel does not cross while linked");
            h.assertFalse(crosses(stranger), "someone else's channel crossed");
            h.assertTrue(NexusLinks.coversKey(h.getLevel().getServer(), mine, owner), "the owner's vault key is not linked");
            h.assertFalse(NexusLinks.coversKey(h.getLevel().getServer(), theirs, owner), "someone else's vault key is linked");
            h.assertFalse(tank.away(ch), "a linked tank still pays away from home");
            n.linkOn.set(false);
            n.secondForTest();
            h.assertTrue(n.state() == NexusLogic.OFF, "Link off did not stop it");
            h.assertFalse(crosses(owner), "crossed with the Link switched off");
            h.assertTrue(tank.away(ch), "tank rule not back");
        })).thenSucceed();
    }

    /** OP is taken once a second while linked: one second's upkeep each time, nothing else. */
    static void upkeepDrain(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        NexusTile n = place(h, owner, second() * 8);
        h.startSequence().thenIdle(2).thenExecute(() -> withSwitch(true, () -> {
            n.linkOn.set(true);
            long start = n.opStorage.getOPStored();
            n.secondForTest();
            h.assertTrue(n.linked(), "not linked");
            h.assertTrue(n.opStorage.getOPStored() == start - second(), "first second took " + (start - n.opStorage.getOPStored()));
            n.secondForTest();
            h.assertTrue(n.opStorage.getOPStored() == start - 2 * second(), "second second took " + (start - n.opStorage.getOPStored()));
        })).thenSucceed();
    }

    /** Short of power: the link pauses, its OP and the tank's fluid stay, and it starts again once fed 5 seconds' worth. */
    static void upkeepFailure(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(owner, "da-test-" + owner.toString().substring(0, 8)));
        NexusTile n = place(h, owner, second() * 6 + 7);
        BlockPos tankAt = new BlockPos(3, 1, 3);
        h.setBlock(tankAt, Tanks.block(3));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        tank.owner.placed(p);
        tank.keyForTest(DyeColor.BROWN.getId(), DyeColor.PINK.getId(), DyeColor.GRAY.getId());
        h.startSequence().thenIdle(2).thenExecute(() -> withSwitch(true, () -> {
            var ch = tank.channel();
            h.assertTrue(ch != null, "tank not on a channel");
            ch.store.fill(FluidResource.of(Fluids.WATER), 4000, false);
            n.linkOn.set(true);
            n.secondForTest(); // 6 s + 7 -> linked, 5 s + 7 left
            h.assertTrue(n.linked(), "not linked at first");
            for (int i = 0; i < 6; i++) n.secondForTest(); // 5 more paid seconds, then one short
            h.assertTrue(n.opStorage.getOPStored() == 7, "left: " + n.opStorage.getOPStored());
            h.assertTrue(n.state() == NexusLogic.NO_POWER, "not paused: " + NexusLogic.stateKey(n.state()));
            h.assertFalse(crosses(owner), "still linked while paused");
            n.secondForTest();
            h.assertTrue(n.opStorage.getOPStored() == 7, "a paused Nexus took OP");
            h.assertTrue(tank.channel() == ch, "the tank left its channel");
            h.assertTrue(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 4000, "fluid lost");
            n.opStorage.modifyEnergyStored(second() * 4);
            n.secondForTest();
            h.assertTrue(n.state() == NexusLogic.NO_POWER, "started again under 5 seconds of upkeep");
            n.opStorage.modifyEnergyStored(second());
            n.secondForTest();
            h.assertTrue(n.linked(), "did not start again when fed");
            h.assertTrue(crosses(owner), "link not back");
        })).thenSucceed();
    }

    /** Switch off: no link, no upkeep; a running link stops at once. */
    static void switchOff(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        NexusTile n = place(h, owner, second() * 10);
        h.startSequence().thenIdle(2).thenExecute(() -> {
            n.linkOn.set(true);
            withSwitch(false, () -> {
                long start = n.opStorage.getOPStored();
                n.secondForTest();
                h.assertTrue(n.state() == NexusLogic.DISABLED, "state with the switch off: " + NexusLogic.stateKey(n.state()));
                h.assertTrue(n.opStorage.getOPStored() == start, "took upkeep while switched off");
                h.assertFalse(crosses(owner), "linked while switched off");
            });
            withSwitch(true, () -> {
                n.secondForTest();
                h.assertTrue(n.linked(), "not linked with the switch on");
                h.assertTrue(crosses(owner), "not crossing with the switch on");
            });
            withSwitch(false, () -> {
                h.assertFalse(crosses(owner), "the switch did not stop the link at once");
                n.secondForTest();
                h.assertTrue(n.state() == NexusLogic.DISABLED, "not disabled");
            });
        }).thenSucceed();
    }
}
