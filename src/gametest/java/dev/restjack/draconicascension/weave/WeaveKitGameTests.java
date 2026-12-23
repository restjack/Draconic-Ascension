package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * #320: the Weave Upgrade Kit raises a Weave Relay, I/O or Tap one tier in place. Each kind keeps its data (links,
 * sides, threads, colours, filters, names, owner, lock; a Tap its facing), nothing drops, the other ends keep their
 * links and the network sees the new tier (more threads, longer reach, more links). Wrong tier, two tiers up, the top
 * tier and a locked crystal of someone else are refused and keep the kit. The kit is used through
 * {@code onItemUseFirst}, as the game calls it before the crystal's own right-click (its screen). The action bar
 * messages and the sound are in-game checks.
 */
public final class WeaveKitGameTests {
    private WeaveKitGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId(), RED = DyeColor.RED.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_kit_io_keeps_everything", DAGameTests.AIR_9x5x9, 40, WeaveKitGameTests::ioKeeps),
                new DAGameTests.Test("weave_kit_relay_keeps_network", DAGameTests.AIR_9x5x9, 100, WeaveKitGameTests::relayKeeps),
                new DAGameTests.Test("weave_kit_tap_keeps_facing", DAGameTests.AIR_9x5x9, 40, WeaveKitGameTests::tapKeeps),
                new DAGameTests.Test("weave_kit_refuses", DAGameTests.AIR_9x5x9, 40, WeaveKitGameTests::refuses));
    }

    static ItemStack kit(int tier, int count) {
        return new ItemStack(Weave.KITS.get(tier).get(), count);
    }

    /** Right-click the crystal at {@code pos} (test-relative) with {@code kit} in the main hand. */
    static InteractionResult use(GameTestHelper h, ServerPlayer p, BlockPos pos, ItemStack kit) {
        p.setItemInHand(InteractionHand.MAIN_HAND, kit);
        BlockPos abs = h.absolutePos(pos);
        UseOnContext ctx = new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        return kit.getItem().onItemUseFirst(kit, ctx);
    }

    private static void act(WeaveTile t, ServerPlayer p, String a, int i, String v) {
        JsonObject m = new JsonObject();
        m.addProperty("a", a);
        if (i >= 0) m.addProperty("i", i);
        if (v != null) m.addProperty("v", v);
        t.action(p, m);
    }

    /**
     * Drake I/O: items In on a chest south (blue, priority 4, a filter), redstone Out west (red, Inverted), a thread to a
     * chest 3 east, a blue colour name, a network name, locked by its owner, linked to a Relay. A chest 9.9 blocks away
     * is past a Drake thread's reach (8) and inside a Wyvern one's (12). After a Wyvern kit: all of it kept, the Relay
     * still linked both ways, the network pass holds the new block entity, the far thread now made; then on to Chaotic.
     */
    static void ioKeeps(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1), relayAt = new BlockPos(1, 1, 6), far = new BlockPos(8, 1, 8);
        h.setBlock(at.south(), Blocks.CHEST);
        h.setBlock(at.east(3), Blocks.CHEST);
        h.setBlock(far, Blocks.CHEST);
        WeaveTile a = WeaveGameTests.place(h, true, 0, at);
        WeaveTile r = WeaveGameTests.place(h, false, 0, relayAt);
        ServerPlayer p = WeaveGameTests.player(h);
        a.test().sidePartForTest(Direction.SOUTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.IN).withPriority(4)
                .withFilterMode(1).withFilter(List.of("minecraft:cobblestone")));
        a.test().sideModeForTest(WeaveSides.REDSTONE, Direction.WEST, WeaveSides.MODE_OUT, RED, RED);
        WeaveGameTests.clickDir(a, p, Direction.WEST.ordinal(), WeaveSides.REDSTONE, WeaveSides.OUT, "inv", true);
        a.test().binderForTest(p, h.absolutePos(at.east(3)), Direction.UP, null);
        a.test().linkForTest(r);
        act(a, p, "cname", BLUE, "Ore");
        act(a, p, "name", -1, "Base");
        act(a, p, "lock", -1, null);
        a.test().binderForTest(p, h.absolutePos(far), Direction.UP, null);
        h.assertTrue(a.threadCount() == 1, "a Drake thread reached 9.9 blocks: " + a.threadCount());

        ItemStack kits = kit(1, 2);
        h.assertValueEqual(use(h, p, at, kits), InteractionResult.SUCCESS, "Wyvern kit on a Drake I/O");
        h.assertTrue(h.getBlockState(at).is(Weave.IOS.get(1).get()), "not a Wyvern I/O: " + h.getBlockState(at));
        WeaveTile b = h.getBlockEntity(at, WeaveTile.class);
        h.assertTrue(b != a && b.tier() == 1 && b.io(), "the new block entity's tier: " + b.tier());
        h.assertValueEqual(kits.getCount(), 1, "kits left");
        WeaveTestAccess.DirState items = b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN);
        h.assertTrue(items.on() && items.colour() == BLUE && items.flow().priority() == 4 && items.flow().filter().equals(List.of("minecraft:cobblestone")),
                "items In south kept: " + items);
        WeaveTestAccess.DirState red = b.test().dirState(WeaveSides.REDSTONE, Direction.WEST, WeaveSides.OUT);
        h.assertTrue(red.on() && red.colour() == RED && red.invert(), "redstone Out west kept: " + red);
        h.assertTrue(b.threadCount() == 1 && b.test().threadTarget(0).equals(h.absolutePos(at.east(3))), "the thread kept");
        h.assertTrue("Ore".equals(b.channelName(BLUE)) && "Base".equals(b.networkName()), "names kept: " + b.networkName());
        h.assertTrue(b.ownerName().equals(p.getGameProfile().name()), "owner kept: " + b.ownerName());
        h.assertTrue(b.screenState(p).get("lock").getAsBoolean(), "lock kept");
        h.assertTrue(b.links().contains(h.absolutePos(relayAt)) && r.links().contains(h.absolutePos(at)), "the link both ways");
        List<WeaveTile> net = WeaveNet.collect(r);
        h.assertTrue(net.size() == 2 && net.contains(b) && !net.contains(a), "the Relay's network holds the new I/O: " + net.size());
        h.assertTrue(b.linkMax() == 4, "Wyvern links: " + b.linkMax());
        h.assertTrue(b.screenState(p).get("rrange").getAsInt() == 12 && b.screenState(p).get("rmax").getAsInt() == 4, "Wyvern thread numbers");

        b.test().binderForTest(p, h.absolutePos(far), Direction.UP, null);
        h.assertTrue(b.threadCount() == 2, "a Wyvern thread reaches 9.9 blocks: " + b.threadCount());

        for (int tier = 2; tier <= 3; tier++) {
            h.assertValueEqual(use(h, p, at, kit(tier, 1)), InteractionResult.SUCCESS, "kit " + tier);
            WeaveTile c = h.getBlockEntity(at, WeaveTile.class);
            h.assertTrue(c.tier() == tier && c.threadCount() == 2 && "Ore".equals(c.channelName(BLUE)), "kept at tier " + tier);
            h.assertTrue(c.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "items In kept at tier " + tier);
        }
        h.assertTrue(h.getBlockState(at).is(Weave.IOS.get(3).get()), "a Chaotic I/O at the end");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    /**
     * A redstone block on I/O A's east side and a lamp on I/O B's west side, both on red, joined through a Drake Relay
     * (2 links, full). Upgrading the Relay twice keeps both links, the lamp stays lit, and the Relay now takes more links.
     */
    static void relayKeeps(GameTestHelper h) {
        BlockPos aAt = new BlockPos(1, 1, 4), rAt = new BlockPos(4, 1, 4), bAt = new BlockPos(7, 1, 4);
        BlockPos source = new BlockPos(2, 1, 4), lamp = new BlockPos(6, 1, 4);
        WeaveTile a = WeaveGameTests.place(h, true, 0, aAt);
        WeaveTile r = WeaveGameTests.place(h, false, 0, rAt);
        WeaveTile b = WeaveGameTests.place(h, true, 0, bAt);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        a.test().sideForTest(Direction.EAST, false, RED);
        b.test().sideForTest(Direction.WEST, true, RED);
        a.test().linkForTest(r);
        r.test().linkForTest(b);
        ServerPlayer p = WeaveGameTests.player(h);
        h.startSequence()
                .thenExecute(() -> h.setBlock(source, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "lamp not lit through the Drake Relay"))
                .thenExecute(() -> {
                    h.assertTrue(r.linkMax() == 2 && r.links().size() == 2, "the Drake Relay is full");
                    h.assertValueEqual(use(h, p, rAt, kit(1, 1)), InteractionResult.SUCCESS, "Wyvern kit on the Relay");
                    h.assertValueEqual(use(h, p, rAt, kit(2, 1)), InteractionResult.SUCCESS, "Draconic kit on the Relay");
                    WeaveTile now = h.getBlockEntity(rAt, WeaveTile.class);
                    h.assertTrue(h.getBlockState(rAt).is(Weave.RELAYS.get(2).get()) && now.tier() == 2 && !now.io(), "a Draconic Relay");
                    h.assertTrue(now.links().size() == 2 && now.linkMax() == 8, "links kept, more room: " + now.links().size() + " / " + now.linkMax());
                    List<WeaveTile> net = WeaveNet.collect(a);
                    h.assertTrue(net.size() == 3 && net.contains(now) && net.contains(b), "the network through the new Relay: " + net.size());
                    h.assertTrue(b.channels()[RED] == 15, "red on B after the upgrade: " + b.channels()[RED]);
                })
                .thenIdle(10)
                .thenExecute(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "the lamp went out after the upgrade"))
                .thenExecute(() -> h.setBlock(source, Blocks.AIR))
                .thenWaitUntil(() -> h.assertFalse(WeaveGameTests.lit(h, lamp), "the network stopped working after the upgrade"))
                .thenExecute(() -> h.assertEntityNotPresent(EntityType.ITEM))
                .thenSucceed();
    }

    /** A Drake Tap facing north on a chest (items In blue), linked to a Relay: a Wyvern kit keeps its facing, side and link. */
    static void tapKeeps(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 5), relayAt = new BlockPos(4, 1, 2);
        h.setBlock(at.north(), Blocks.CHEST);
        WeaveTile t = WeaveTapGameTests.tap(h, 0, at, Direction.NORTH);
        WeaveTile r = WeaveGameTests.place(h, false, 0, relayAt);
        t.test().sidePartForTest(Direction.NORTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.IN));
        t.test().linkForTest(r);
        ServerPlayer p = WeaveGameTests.player(h);
        h.assertValueEqual(use(h, p, at, kit(1, 1)), InteractionResult.SUCCESS, "Wyvern kit on a Drake Tap");
        h.assertTrue(h.getBlockState(at).is(Weave.TAPS.get(1).get()), "not a Wyvern Tap: " + h.getBlockState(at));
        h.assertValueEqual(h.getBlockState(at).getValue(WeaveTapBlock.FACING), Direction.NORTH, "the Tap's facing");
        WeaveTile now = h.getBlockEntity(at, WeaveTile.class);
        h.assertTrue(now.tap() && now.tier() == 1 && now.tapSide() == Direction.NORTH.ordinal(), "a Wyvern Tap facing north");
        WeaveTestAccess.DirState items = now.test().dirState(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.IN);
        h.assertTrue(items.on() && items.colour() == BLUE, "items In kept: " + items);
        h.assertTrue(now.links().contains(h.absolutePos(relayAt)) && r.links().contains(h.absolutePos(at)), "the link both ways");
        h.assertTrue(WeaveNet.collect(r).contains(now), "the Relay's network holds the new Tap");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    /**
     * Refused, the kit kept and the block unchanged: a Draconic kit on a Drake I/O (too low), a Wyvern kit on a Wyvern
     * I/O (already), a Chaotic kit on a Chaotic I/O and on a Creative Relay (top), a Wyvern kit on another player's
     * locked Drake I/O.
     */
    static void refuses(GameTestHelper h) {
        ServerPlayer p = WeaveGameTests.player(h);
        record Case(BlockPos at, int kit, String why) {}
        WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 1));
        WeaveGameTests.place(h, true, 1, new BlockPos(3, 1, 1));
        WeaveGameTests.place(h, true, 3, new BlockPos(5, 1, 1));
        h.setBlock(new BlockPos(7, 1, 1), Weave.CREATIVE_RELAY.get());
        for (Case c : List.of(new Case(new BlockPos(1, 1, 1), 2, "too_low"), new Case(new BlockPos(3, 1, 1), 1, "already"),
                new Case(new BlockPos(5, 1, 1), 3, "top"), new Case(new BlockPos(7, 1, 1), 3, "top"))) {
            var before = h.getBlockState(c.at());
            WeaveTile old = h.getBlockEntity(c.at(), WeaveTile.class);
            var block = (WeaveBlock) before.getBlock();
            h.assertValueEqual(WeaveLogic.kitRefusal(c.kit(), block.tier, block.creative), c.why(), "the refusal at " + c.at());
            ItemStack kits = kit(c.kit(), 1);
            h.assertValueEqual(use(h, p, c.at(), kits), InteractionResult.FAIL, "kit " + c.kit() + " at " + c.at());
            h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up at " + c.at());
            h.assertTrue(h.getBlockState(c.at()) == before && h.getBlockEntity(c.at(), WeaveTile.class) == old, "a refused kit changed " + c.at());
        }

        BlockPos lockedAt = new BlockPos(1, 1, 5);
        WeaveTile locked = WeaveGameTests.place(h, true, 0, lockedAt);
        ServerPlayer owner = WeaveGameTests.player(h);
        act(locked, owner, "name", -1, "Mine");
        act(locked, owner, "lock", -1, null);
        ItemStack kits = kit(1, 1);
        h.assertValueEqual(use(h, p, lockedAt, kits), InteractionResult.FAIL, "a stranger's kit on a locked I/O");
        h.assertValueEqual(kits.getCount(), 1, "the stranger's kit was used up");
        h.assertTrue(h.getBlockState(lockedAt).is(Weave.IOS.get(0).get()) && h.getBlockEntity(lockedAt, WeaveTile.class) == locked, "the locked I/O changed");
        h.assertValueEqual(use(h, owner, lockedAt, kit(1, 1)), InteractionResult.SUCCESS, "the owner's kit");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }
}
