package dev.restjack.draconicascension.rift;

import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;

import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * #302: Creative Rift Crystals in Void mode on one Draconic relay (or one Rift channel) share its power. Before, an Unlimited void always
 * looked empty to DE's balance loop, so the first void in the relay's link order took everything every tick.
 */
public final class VoidShareGameTests {
    private VoidShareGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_voids_share_a_relay", DAGameTests.AIR_5x4x5, 100, VoidShareGameTests::fourUnlimited),
                new DAGameTests.Test("rift_voids_share_with_capped_and_crystal", DAGameTests.AIR_5x4x5, 200, VoidShareGameTests::mixed),
                new DAGameTests.Test("rift_channel_voids_take_turns", DAGameTests.AIR_5x4x5, 200, VoidShareGameTests::channelTurns),
                new DAGameTests.Test("rift_lowest_first_voids_share", DAGameTests.AIR_5x4x5, 300, VoidShareGameTests::lowestFirst));
    }

    private static final BlockPos RELAY = new BlockPos(2, 1, 2);
    private static final BlockPos[] CORNERS = {new BlockPos(0, 1, 0), new BlockPos(4, 1, 0), new BlockPos(0, 1, 4), new BlockPos(4, 1, 4)};

    private static TileCrystalBase crystal(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        TileCrystalBase c = h.getBlockEntity(at, TileCrystalBase.class);
        c.onTilePlaced(null, c.getBlockState()); // DE sizes a crystal's buffer when a player places it; setBlock does not
        return c;
    }

    private static RiftCrystalTile voidAt(GameTestHelper h, BlockPos at, long cap) {
        h.setBlock(at, RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get());
        RiftCrystalTile v = h.getBlockEntity(at, RiftCrystalTile.class);
        v.setVoidMode(true);
        v.setVoidCap(cap);
        return v;
    }

    /** Both ends, as the Crystal Binder does. */
    private static void link(TileCrystalBase a, TileCrystalBase b) {
        a.createLink(b);
        b.createLink(a);
    }

    /** Everything a void has eaten: destroyed so far plus what came in since its last tick. */
    private static long ate(RiftCrystalTile v) {
        return v.voidTotal() + v.bufferStored();
    }

    /**
     * A relay holding 12M linked to 4 Unlimited voids: one pass of the relay feeds every void (all in the same tick),
     * each takes an equal 3M, and the 4 together ate exactly the 12M put in.
     */
    static void fourUnlimited(GameTestHelper h) {
        TileCrystalBase relay = crystal(h, RELAY, DEContent.WYVERN_RELAY_CRYSTAL.get());
        List<RiftCrystalTile> voids = new ArrayList<>();
        for (BlockPos p : CORNERS) {
            RiftCrystalTile v = voidAt(h, p, 0);
            link(relay, v);
            voids.add(v);
        }
        final long in = 12_000_000L;
        relay.modifyEnergyStored(in);
        h.assertTrue(relay.getEnergyStored() == in, "relay holds the input, got " + relay.getEnergyStored());
        boolean[] checked = {false};
        h.onEachTick(() -> {
            long[] got = voids.stream().mapToLong(VoidShareGameTests::ate).toArray();
            if (checked[0] || Arrays.stream(got).allMatch(x -> x == 0)) return;
            checked[0] = true;
            for (int i = 0; i < got.length; i++)
                if (got[i] != in / 4) h.fail("tick of the first pass: void " + i + " should take an equal 3M, got " + Arrays.toString(got));
        });
        h.succeedWhen(() -> {
            long total = voids.stream().mapToLong(VoidShareGameTests::ate).sum();
            h.assertTrue(checked[0], "the relay fed the voids");
            h.assertTrue(relay.getEnergyStored() == 0, "relay emptied, holds " + relay.getEnergyStored());
            h.assertTrue(total == in, "the voids ate the input exactly: " + total + " of " + in);
            for (RiftCrystalTile v : voids) h.assertTrue(v.voidTotal() == in / 4, "each void destroyed 3M, got " + v.voidTotal());
        });
    }

    /**
     * A relay linked, in this order, to a void limited to 1M, an Unlimited void, a plain Draconic relay and another
     * Unlimited void. Every void eats in the first pass; the limited one takes its full 1M a tick (DE alone gave it
     * about 1M / 2.1); no power is lost: what the voids ate plus what the two relays hold is always the input.
     */
    static void mixed(GameTestHelper h) {
        TileCrystalBase relay = crystal(h, RELAY, DEContent.WYVERN_RELAY_CRYSTAL.get());
        RiftCrystalTile capped = voidAt(h, CORNERS[0], 1_000_000L);
        RiftCrystalTile u1 = voidAt(h, CORNERS[1], 0);
        TileCrystalBase plain = crystal(h, CORNERS[2], DEContent.BASIC_RELAY_CRYSTAL.get());
        RiftCrystalTile u2 = voidAt(h, CORNERS[3], 0);
        link(relay, capped);
        link(relay, u1);
        link(relay, plain);
        link(relay, u2);
        List<RiftCrystalTile> voids = List.of(capped, u1, u2);
        final long in = 12_000_000L;
        relay.modifyEnergyStored(in);
        boolean[] checked = {false};
        h.onEachTick(() -> {
            long eaten = voids.stream().mapToLong(VoidShareGameTests::ate).sum();
            long held = relay.getEnergyStored() + plain.getEnergyStored();
            if (eaten + held != in) h.fail("power lost or made: ate " + eaten + " + held " + held + " != " + in);
            if (checked[0] || eaten == 0) return;
            checked[0] = true;
            for (RiftCrystalTile v : voids) if (ate(v) <= 0) h.fail("every void eats in the first pass, one got 0");
            if (ate(capped) != 1_000_000L) h.fail("the 1M void takes its full limit, got " + ate(capped));
        });
        h.succeedWhen(() -> {
            h.assertTrue(checked[0], "the relay fed the voids");
            h.assertTrue(capped.voidPeak() == 1_000_000L, "limited void peak is its limit, got " + capped.voidPeak());
            h.assertTrue(u1.voidTotal() > 0 && u2.voidTotal() > 0, "both Unlimited voids ate");
            // DE's own fill balancing leaves the last OP or so in the plain relay (it rounds its last step down to 0)
            h.assertTrue(relay.getEnergyStored() + plain.getEnergyStored() <= 2, "all power eaten in the end");
        });
    }

    /**
     * #302, channel side: a Creative Rift Crystal (Source) and 4 Unlimited voids on one channel, Priority balancing,
     * all priority 0. Each void wants the source's whole rate (1T OP a tick), so before, the void first in the engine's
     * list took everything every tick. Equal priorities now take turns: every void eats, and none is more than one
     * tick's share ahead of another.
     */
    static void channelTurns(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-void-turns"));
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-void-turns", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        h.assertTrue(ch.balance == RiftLogic.BAL_PRIORITY, "a new channel uses Priority balancing");
        h.setBlock(RELAY, RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get());
        RiftCrystalTile source = h.getBlockEntity(RELAY, RiftCrystalTile.class);
        source.riftClaim(p);
        source.setChannel(ch.id, p);
        List<RiftCrystalTile> voids = new ArrayList<>();
        for (BlockPos at : CORNERS) {
            RiftCrystalTile v = voidAt(h, at, 0);
            v.riftClaim(p);
            v.setChannel(ch.id, p);
            voids.add(v);
        }
        long tick = RiftConfig.get().rate(RiftLogic.CREATIVE);
        h.succeedWhen(() -> {
            long[] got = voids.stream().mapToLong(VoidShareGameTests::ate).toArray();
            long min = Arrays.stream(got).min().orElse(0), max = Arrays.stream(got).max().orElse(0);
            h.assertTrue(min > 0, "every void on the channel eats: " + Arrays.toString(got));
            h.assertTrue(max - min <= tick, "they take turns, none more than a tick ahead: " + Arrays.toString(got));
            RiftEngine.INSTANCE.delete(ch, "gametest");
        });
    }

    /**
     * #306: Lowest % first with 2 Unlimited voids and 2 Drake output crystals on one channel, fed by a Creative Rift
     * Crystal. A void's fill was about 0 (its buffer is 2.3E), so the voids went first every tick and took the whole
     * creative rate: the Drake outputs never filled. Now a void takes a share-sized bite first and counts as full: the
     * Drake outputs fill, and both voids still eat.
     */
    static void lowestFirst(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-void-lowest"));
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-void-lowest", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        ch.balance = RiftLogic.BAL_LOWEST;
        h.setBlock(RELAY, RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get());
        RiftCrystalTile source = h.getBlockEntity(RELAY, RiftCrystalTile.class);
        source.riftClaim(p);
        source.setChannel(ch.id, p);
        List<RiftCrystalTile> voids = new ArrayList<>(), outs = new ArrayList<>();
        for (int i = 0; i < CORNERS.length; i++) {
            RiftCrystalTile c;
            if (i % 2 == 0) {
                c = voidAt(h, CORNERS[i], 0);
                voids.add(c);
            } else {
                h.setBlock(CORNERS[i], RiftContent.CRYSTALS.get(RiftLogic.DRAKE).get());
                c = h.getBlockEntity(CORNERS[i], RiftCrystalTile.class);
                c.setMode(RiftLogic.MODE_OUT);
                outs.add(c);
            }
            c.riftClaim(p);
            c.setChannel(ch.id, p);
        }
        h.succeedWhen(() -> {
            double[] fill = outs.stream().mapToDouble(RiftCrystalTile::fill).toArray();
            long[] got = voids.stream().mapToLong(VoidShareGameTests::ate).toArray();
            h.assertTrue(Arrays.stream(fill).allMatch(f -> f >= 0.999), "the Drake outputs fill: " + Arrays.toString(fill));
            h.assertTrue(Arrays.stream(got).allMatch(x -> x > 0), "both voids eat: " + Arrays.toString(got));
            RiftEngine.INSTANCE.delete(ch, "gametest");
        });
    }
}
