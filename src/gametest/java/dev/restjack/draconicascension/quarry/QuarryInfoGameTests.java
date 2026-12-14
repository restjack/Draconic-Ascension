package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.player;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #511 part 5: the Crystal Quarry's info features on the server. Chat alerts for each cause (no power, storage full,
 * blocked, a find, finished), one per cause and at most once in the repeat time, none while muted; stop at finds (a
 * spawner, a chest, a geode) with Continue passing each, and Stop at finds off; the Quarry Remote's readout (live, a
 * stranger's, the last one seen); the overlay's packet (in range, out of range, through its codec).
 * <p>
 * Alerts use a short hold on their own block's tracker ({@link QuarryTile#alerts}) and are counted in
 * {@link QuarryTile#testAlerts} (the owner is no online player here). Numbers for one test go on its own block, never in
 * the shared config (#484).
 */
public final class QuarryInfoGameTests {
    private QuarryInfoGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_alert_no_power", box, 200, QuarryInfoGameTests::alertNoPower),
                new DAGameTests.Test("quarry_alert_full", box, 200, QuarryInfoGameTests::alertFull),
                new DAGameTests.Test("quarry_alert_blocked", box, 200, QuarryInfoGameTests::alertBlocked),
                new DAGameTests.Test("quarry_alert_finished", box, 200, QuarryInfoGameTests::alertFinished),
                new DAGameTests.Test("quarry_alert_rate_limit", box, 300, QuarryInfoGameTests::alertRateLimit),
                new DAGameTests.Test("quarry_alert_muted", box, 300, QuarryInfoGameTests::alertMuted),
                new DAGameTests.Test("quarry_stops_at_finds", box, 400, QuarryInfoGameTests::stopsAtFinds),
                new DAGameTests.Test("quarry_finds_off", box, 300, QuarryInfoGameTests::findsOff),
                new DAGameTests.Test("quarry_remote_readout", box, 200, QuarryInfoGameTests::remoteReadout),
                new DAGameTests.Test("quarry_overlay_packet", box, 100, QuarryInfoGameTests::overlayPacket));
    }

    /** A quarry with alerts counted and a 2-tick hold (repeat as given). */
    static QuarryTile alerting(GameTestHelper h, Site s, int tier, int repeat) {
        QuarryTile t = build(h, s, tier, true);
        t.alerts = new QuarryInfo.Tracker(2, repeat);
        t.testAlerts = new ArrayList<>();
        return t;
    }

    static long count(QuarryTile t, QuarryInfo.Cause c) {
        return t.testAlerts.stream().filter(x -> x == c).count();
    }

    // ------------------------------------------------------------------ alerts, one per cause

    /** Drake with no OP: it waits for power and sends one "no power" alert, not one a tick. */
    static void alertNoPower(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.DRAKE, 10_000);
        t.testTuning = fast(40);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(count(t, QuarryInfo.Cause.POWER), 1L, "one no-power alert"))
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "still waiting");
                    h.assertValueEqual(t.testAlerts.size(), 1, "still one alert while the cause stays");
                })
                .thenSucceed();
    }

    /** The chest full: "storage full" once. */
    static void alertFull(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.CREATIVE, 10_000);
        t.testTuning = fast(200);
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, new ItemStack(Items.STICK, 64));
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(count(t, QuarryInfo.Cause.FULL), 1L, "one storage-full alert"))
                .thenIdle(20)
                .thenExecute(() -> h.assertValueEqual(t.testAlerts, List.of(QuarryInfo.Cause.FULL), "only that alert"))
                .thenSucceed();
    }

    /** The feature switched off under a running job: "blocked" once. */
    static void alertBlocked(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.CREATIVE, 10_000);
        t.testTuning = fast(0.05);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    t.testFeature = false;
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(t, QuarryInfo.Cause.BLOCKED), 1L, "one blocked alert"))
                .thenExecute(() -> h.assertValueEqual(QuarryInfo.Cause.of(QuarryMath.State.PROTECTED), QuarryInfo.Cause.BLOCKED,
                        "a protected area is blocked too"))
                .thenExecute(() -> h.assertValueEqual(QuarryInfo.Cause.of(QuarryMath.State.BORDER), QuarryInfo.Cause.BLOCKED, "and the border"))
                .thenSucceed();
    }

    /** A job runs to its end: one "finished" alert. */
    static void alertFinished(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.CREATIVE, 10_000);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(5)
                .thenExecute(() -> h.assertValueEqual(t.testAlerts, List.of(QuarryInfo.Cause.FINISHED), "one finished alert"))
                .thenSucceed();
    }

    /**
     * Rate limit: no power alerts once; power for one block comes, it mines it and waits again: within the repeat time no
     * second no-power alert, though the cause went and came back.
     */
    static void alertRateLimit(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 6; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.DRAKE, 10_000);
        t.testTuning = fast(40);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(count(t, QuarryInfo.Cause.POWER), 1L, "the first alert"))
                .thenExecute(() -> t.energy.modifyEnergyStored(each))
                .thenWaitUntil(() -> h.assertValueEqual(t.mined.get(), 1L, "one block paid for and mined"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits again"))
                .thenIdle(20)
                .thenExecute(() -> h.assertValueEqual(count(t, QuarryInfo.Cause.POWER), 1L, "no second alert within the repeat time"))
                .thenSucceed();
    }

    /** Muted (the screen's Alerts switch off): neither the no-power wait nor the finish sends anything. */
    static void alertMuted(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.DRAKE, 10_000);
        t.testTuning = fast(40);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        ok(h, t.setInfo(null, QuarryTile.INFO_MUTE, true), "mute");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power"))
                .thenIdle(20)
                .thenExecute(() -> t.energy.modifyEnergyStored(10 * each))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "finishes"))
                .thenIdle(5)
                .thenExecute(() -> h.assertTrue(t.testAlerts.isEmpty(), "muted: no alerts, got " + t.testAlerts))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ stop at finds

    /**
     * A spawner, a chest and an amethyst block in F: it stops at each in mining order (the job kept, nothing mined past
     * it), says what and where, and alerts once each; Continue passes it. The spawner and the chest stay; the amethyst
     * (a geode) is mined; the job finishes.
     */
    static void stopsAtFinds(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(2, 1, 0), Blocks.SPAWNER);
        h.setBlock(s.inF(5, 1, 0), Blocks.CHEST);
        h.setBlock(s.inF(8, 1, 0), Blocks.AMETHYST_BLOCK);
        h.setBlock(s.inF(10, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.CREATIVE, 10_000);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.assertTrue(t.stopFinds.get(), "Stop at finds is on by default");
        BlockPos spawner = h.absolutePos(s.inF(2, 1, 0)), chest = h.absolutePos(s.inF(5, 1, 0)), geode = h.absolutePos(s.inF(8, 1, 0));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FOUND, "stops at the spawner"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.found.get().getStringOr("kind", ""), "spawner", "what it found");
                    h.assertValueEqual(t.found.get().getIntOr("x", 0), spawner.getX(), "where");
                    h.assertValueEqual(QuarryInfo.Cause.of(t.stateNow()), QuarryInfo.Cause.FOUND, "a find is its own alert cause");
                    ok(h, t.continueFind(null), "Continue");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.found.get().getStringOr("kind", ""), "chest", "stops at the chest"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.found.get().getIntOr("x", 0), chest.getX(), "where");
                    ok(h, t.continueFind(null), "Continue");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.found.get().getStringOr("kind", ""), "geode", "stops at the geode"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.found.get().getIntOr("x", 0), geode.getX(), "where");
                    h.assertBlockPresent(Blocks.DIRT, s.inF(10, 1, 0));
                    ok(h, t.continueFind(null), "Continue");
                    h.assertValueEqual(t.continueFind(null), "find_none", "nothing left to continue");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "finishes"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(2, 1, 0));
                    h.assertBlockPresent(Blocks.CHEST, s.inF(5, 1, 0));
                    h.assertBlockNotPresent(Blocks.AMETHYST_BLOCK, s.inF(8, 1, 0));
                    h.assertBlockNotPresent(Blocks.DIRT, s.inF(10, 1, 0));
                    h.assertValueEqual(count(t, QuarryInfo.Cause.FOUND), 3L, "one alert a find");
                })
                .thenSucceed();
    }

    /** Stop at finds off: it steps over the spawner as before; switched off while it waits at one, it carries on. */
    static void findsOff(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(2, 1, 0), Blocks.SPAWNER);
        h.setBlock(s.inF(4, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FOUND, "stops at the spawner"))
                .thenExecute(() -> ok(h, t.setInfo(null, QuarryTile.INFO_FINDS, false), "Stop at finds off"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "carries on to the end"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(2, 1, 0));
                    h.assertTrue(t.found.get().isEmpty(), "nothing found any more");
                    h.assertValueEqual(t.mined.get(), 1L, "the dirt mined");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ remote and overlay

    /** A remote linked to the quarry, held by a player. */
    static FakePlayer remoteHolder(GameTestHelper h, QuarryTile t) {
        FakePlayer p = player(h);
        ItemStack remote = new ItemStack(Quarries.REMOTE.get());
        QuarryRemoteItem.setLink(remote, new QuarryRemoteItem.Link(h.getLevel().dimension().identifier().toString(), t.getBlockPos()));
        p.setItemInHand(InteractionHand.MAIN_HAND, remote);
        return p;
    }

    /**
     * Drake, OP for many blocks, two layers of dirt (512 blocks) in F at 2 blocks a second: the remote's readout says
     * Mining, a job % under 100, the time left from the blocks left, the power a tick (cost x speed / 20) and the chest's
     * fill. A stranger's remote gets the state only. Off the board: the last reading, aged.
     */
    static void remoteReadout(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(2);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        for (int i = 0; i < 9; i++) c.setItem(i, new ItemStack(Items.STICK, 64)); // 9 of 27 slots: 33%
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 2, "mining"))
                .thenExecute(() -> {
                    FakePlayer p = remoteHolder(h, t);
                    QuarryNet.Info info = QuarryNet.answer(p, new QuarryNet.Ask(0, true));
                    h.assertTrue(info != null, "the remote gets an answer");
                    QuarryInfo.Readout r = QuarryInfo.Readout.load(info.data());
                    h.assertTrue(r.full(), "the owner side sees the details");
                    h.assertValueEqual(r.stateEnum(), QuarryMath.State.RUNNING, "state");
                    h.assertTrue(r.percent() >= 0 && r.percent() < 100, "job % " + r.percent());
                    long cost = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
                    h.assertValueEqual(r.opPerTick(), QuarryInfo.opPerTick(cost, 2, 1), "power a tick");
                    long left = 512 - t.mined.get();
                    h.assertTrue(Math.abs(r.secondsLeft() - (left + 1) / 2) <= 2, "time left " + r.secondsLeft() + " for " + left + " blocks");
                    int used = 0;
                    for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) used++;
                    h.assertValueEqual(r.fill(), QuarryInfo.fill(used, c.getContainerSize()), "storage fill (the sticks and the dirt mined)");
                    h.assertTrue(r.fill() >= 33, "at least the 9 stacks of sticks: " + r.fill());
                    h.assertValueEqual(info.pos(), t.getBlockPos().asLong(), "the linked quarry");

                    t.owner.load(ownerTag(UUID.randomUUID()));
                    QuarryInfo.Readout stranger = QuarryInfo.Readout.load(QuarryNet.answer(p, new QuarryNet.Ask(0, true)).data());
                    h.assertTrue(!stranger.full() && stranger.percent() < 0, "a stranger gets the state only");
                    h.assertValueEqual(stranger.stateEnum(), QuarryMath.State.RUNNING, "but the state");

                    t.owner.load(new net.minecraft.nbt.CompoundTag());
                    t.toBoard(h.getLevel());
                    QuarryTile.Seen seen = QuarryTile.seen(h.getLevel().dimension().identifier().toString(), t.getBlockPos());
                    h.assertTrue(seen != null && seen.readout().full(), "the board keeps the last reading");

                    FakePlayer empty = player(h);
                    h.assertTrue(QuarryNet.answer(empty, new QuarryNet.Ask(0, true)) == null, "no remote in hand: no answer");
                })
                .thenSucceed();
    }

    static net.minecraft.nbt.CompoundTag ownerTag(UUID id) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("owner", id.toString());
        tag.putString("owner_name", "someone");
        return tag;
    }

    /**
     * The overlay's ask: answered for a player beside the quarry, not for one far away, not for a block that is no
     * quarry; the answer comes through the packet's codec unchanged.
     */
    static void overlayPacket(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    BlockPos at = t.getBlockPos();
                    FakePlayer near = player(h);
                    near.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 3.5);
                    QuarryNet.Info info = QuarryNet.answer(near, new QuarryNet.Ask(at.asLong(), false));
                    h.assertTrue(info != null, "answered beside the quarry");
                    QuarryInfo.Readout r = QuarryInfo.Readout.load(info.data());
                    h.assertValueEqual(r.stateEnum(), QuarryMath.State.IDLE, "idle");
                    h.assertTrue(!r.job(), "no job");

                    FakePlayer far = player(h);
                    far.setPos(at.getX() + 200, at.getY(), at.getZ());
                    h.assertTrue(QuarryNet.answer(far, new QuarryNet.Ask(at.asLong(), false)) == null, "not answered from far away");
                    h.assertTrue(QuarryNet.answer(near, new QuarryNet.Ask(at.above(2).asLong(), false)) == null, "no quarry there: no answer");

                    RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
                    QuarryNet.Info.CODEC.encode(buf, info);
                    QuarryNet.Info back = QuarryNet.Info.CODEC.decode(buf);
                    h.assertValueEqual(back, info, "through the codec");
                    h.assertValueEqual(QuarryInfo.Readout.load(back.data()), r, "the same readout");
                })
                .thenSucceed();
    }
}
