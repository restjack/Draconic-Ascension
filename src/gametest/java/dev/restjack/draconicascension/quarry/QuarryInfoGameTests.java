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
 * blocked, finished), one per cause and at most once in the repeat time; #535: Alerts Off (a new quarry's default) sends
 * nothing and Problems only no finish; finds never pause the job and go on the Finds list; Keep structures and geodes
 * (on by default) leaves a geode and a dungeon whole, and off mines them; a part 5 save paused at a find carries on; the
 * Quarry Remote's readout (live, a stranger's, the last one seen); the overlay's packet (in range, out of range, through
 * its codec).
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
                new DAGameTests.Test("quarry_alert_problems_only", box, 300, QuarryInfoGameTests::alertProblemsOnly),
                new DAGameTests.Test("quarry_settings_defaults", box, 60, QuarryInfoGameTests::settingsDefaults),
                new DAGameTests.Test("quarry_finds_listed", box, 400, QuarryInfoGameTests::findsListed),
                new DAGameTests.Test("quarry_keep_geode_dungeon", box, 400, QuarryInfoGameTests::keepOn),
                new DAGameTests.Test("quarry_keep_off_mines", box, 400, QuarryInfoGameTests::keepOff),
                new DAGameTests.Test("quarry_old_save_found_resumes", box, 300, QuarryInfoGameTests::oldSaveResumes),
                new DAGameTests.Test("quarry_remote_readout", box, 200, QuarryInfoGameTests::remoteReadout),
                new DAGameTests.Test("quarry_overlay_packet", box, 100, QuarryInfoGameTests::overlayPacket),
                new DAGameTests.Test("quarry_map_marks", box, 200, QuarryInfoGameTests::mapMarks),
                new DAGameTests.Test("quarry_owner_only_offline_and_map", DAGameTests.AIR_5x4x5, 40, QuarryInfoGameTests::ownerOnlyOffline),
                new DAGameTests.Test("quarry_power_status", box, 400, QuarryInfoGameTests::powerStatus));
    }

    /** A quarry with alerts counted and a 2-tick hold (repeat as given). */
    static QuarryTile alerting(GameTestHelper h, Site s, int tier, int repeat) {
        QuarryTile t = build(h, s, tier, true);
        t.alerts = new QuarryInfo.Tracker(2, repeat);
        t.testAlerts = new ArrayList<>();
        ok(h, t.setAlerts(null, QuarryInfo.ALERTS_ALL), "#535: Alerts on (Problems + done); a new quarry has them off");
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

    /** #535 Alerts Off: neither the no-power wait nor the finish sends anything. */
    static void alertMuted(GameTestHelper h) {
        alertRun(h, QuarryInfo.ALERTS_OFF, 0);
    }

    /** #535 Problems only: the no-power wait alerts, the finish does not. */
    static void alertProblemsOnly(GameTestHelper h) {
        alertRun(h, QuarryInfo.ALERTS_PROBLEMS, 1);
    }

    private static void alertRun(GameTestHelper h, int mode, long power) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = alerting(h, s, QuarryMath.DRAKE, 10_000);
        t.testTuning = fast(40);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        ok(h, t.setAlerts(null, mode), "Alerts " + mode);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power"))
                .thenIdle(20)
                .thenExecute(() -> t.energy.modifyEnergyStored(10 * each))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "finishes"))
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertValueEqual(count(t, QuarryInfo.Cause.POWER), power, "the no-power alert");
                    h.assertValueEqual(count(t, QuarryInfo.Cause.FINISHED), 0L, "no finish alert");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ #535: finds, Keep structures and geodes

    /** A new quarry: Alerts off, Beacon off, Keep structures and geodes on; the same after a save and a load. */
    static void settingsDefaults(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        h.assertValueEqual(t.alertMode.get(), QuarryInfo.ALERTS_OFF, "Alerts off");
        h.assertTrue(!t.beacon.get(), "Beacon off");
        h.assertTrue(t.keepFinds.get(), "Keep structures and geodes on");
        t.save.load(t.save.data(false), false);
        h.assertValueEqual(t.alertMode.get(), QuarryInfo.ALERTS_OFF, "Alerts still off after a load");
        h.assertTrue(t.keepFinds.get(), "Keep still on after a load");
        ok(h, t.setAlerts(null, QuarryInfo.ALERTS_PROBLEMS), "Problems only");
        ok(h, t.setInfo(null, QuarryTile.INFO_KEEP, false), "Keep off");
        t.save.load(t.save.data(false), false);
        h.assertValueEqual(t.alertMode.get(), QuarryInfo.ALERTS_PROBLEMS, "Problems only kept");
        h.assertTrue(!t.keepFinds.get(), "Keep off kept");
        h.succeed();
    }

    /**
     * A spawner, a chest, an amethyst block and dirt in F: no pause at any (never stopped); the spawner and the chest
     * are stepped over, the amethyst kept (Keep on), the dirt mined; all three finds on the list in mining order, with
     * where; Alerts on names a find in chat (at most one every few seconds). The list stays after the end, a new job
     * empties it.
     */
    static void findsListed(GameTestHelper h) {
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
        BlockPos spawner = h.absolutePos(s.inF(2, 1, 0)), chest = h.absolutePos(s.inF(5, 1, 0));
        boolean[] paused = new boolean[1];
        h.onEachTick(() -> paused[0] |= t.stateNow() == QuarryMath.State.STOPPED); // #542: the find pause state is gone
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "runs to the end"))
                .thenExecute(() -> {
                    h.assertTrue(!paused[0], "never paused at a find");
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(2, 1, 0));
                    h.assertBlockPresent(Blocks.CHEST, s.inF(5, 1, 0));
                    h.assertBlockPresent(Blocks.AMETHYST_BLOCK, s.inF(8, 1, 0));
                    h.assertValueEqual(t.mined.get(), 1L, "only the dirt mined");
                    List<net.minecraft.nbt.CompoundTag> f = QuarryTile.findList(t.finds.get());
                    h.assertValueEqual(f.size(), 3, "three finds listed");
                    h.assertValueEqual(f.get(0).getStringOr("kind", ""), "spawner", "the spawner first");
                    h.assertValueEqual(f.get(0).getIntOr("x", 0), spawner.getX(), "where");
                    h.assertValueEqual(f.get(1).getStringOr("kind", ""), "chest", "then the chest");
                    h.assertValueEqual(f.get(1).getIntOr("x", 0), chest.getX(), "where");
                    h.assertValueEqual(f.get(2).getStringOr("kind", ""), "geode", "then the geode");
                    h.assertTrue(t.testFinds >= 1, "Alerts on: a find named in chat");
                    h.assertValueEqual(count(t, QuarryInfo.Cause.FINISHED), 1L, "the finish alert");
                    t.save.load(t.save.data(false), false);
                    h.assertValueEqual(QuarryTile.findList(t.finds.get()).size(), 3, "the list over a save");
                    ok(h, t.clear(null), "Cancel job");
                    h.assertTrue(t.finds.get().isEmpty(), "the list cleared");
                })
                .thenSucceed();
    }

    /** A small geode (amethyst, calcite, smooth basalt) and a dungeon (a spawner, cobblestone, mossy cobblestone) in F, and the same blocks far from them. */
    private static void geodeAndDungeon(GameTestHelper h, Site s) {
        floor(h);
        h.setBlock(s.inF(3, 1, 3), Blocks.SPAWNER);
        h.setBlock(s.inF(3, 1, 6), Blocks.COBBLESTONE);
        h.setBlock(s.inF(0, 1, 3), Blocks.MOSSY_COBBLESTONE);
        h.setBlock(s.inF(10, 1, 3), Blocks.AMETHYST_BLOCK);
        h.setBlock(s.inF(10, 1, 5), Blocks.CALCITE);
        h.setBlock(s.inF(10, 1, 6), Blocks.SMOOTH_BASALT);
        h.setBlock(s.inF(12, 1, 13), Blocks.COBBLESTONE); // far from both
        h.setBlock(s.inF(15, 1, 14), Blocks.CALCITE);
    }

    private static QuarryTile keepRun(GameTestHelper h, Site s, boolean keep) {
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        if (!keep) ok(h, t.setInfo(null, QuarryTile.INFO_KEEP, false), "Keep structures and geodes off");
        return t;
    }

    /** Keep on (the default): the geode (amethyst and its shell) and the dungeon's walls stay; the far cobblestone and calcite are mined. */
    static void keepOn(GameTestHelper h) {
        Site s = site(h);
        geodeAndDungeon(h, s);
        QuarryTile t = keepRun(h, s, true);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(3, 1, 3));
                    h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(3, 1, 6));
                    h.assertBlockPresent(Blocks.MOSSY_COBBLESTONE, s.inF(0, 1, 3));
                    h.assertBlockPresent(Blocks.AMETHYST_BLOCK, s.inF(10, 1, 3));
                    h.assertBlockPresent(Blocks.CALCITE, s.inF(10, 1, 5));
                    h.assertBlockPresent(Blocks.SMOOTH_BASALT, s.inF(10, 1, 6));
                    h.assertBlockNotPresent(Blocks.COBBLESTONE, s.inF(12, 1, 13));
                    h.assertBlockNotPresent(Blocks.CALCITE, s.inF(15, 1, 14));
                    h.assertValueEqual(t.mined.get(), 2L, "only the far two mined");
                })
                .thenSucceed();
    }

    /** Keep off: the geode and the dungeon's walls are mined; the spawner stays (always stepped over). */
    static void keepOff(GameTestHelper h) {
        Site s = site(h);
        geodeAndDungeon(h, s);
        QuarryTile t = keepRun(h, s, false);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(3, 1, 3));
                    for (int[] p : new int[][]{{3, 6}, {0, 3}, {10, 3}, {10, 5}, {10, 6}, {12, 13}, {15, 14}})
                        h.assertBlockPresent(Blocks.AIR, s.inF(p[0], 1, p[1]));
                    h.assertValueEqual(t.mined.get(), 7L, "all seven mined");
                    h.assertValueEqual(QuarryTile.findList(t.finds.get()).size(), 2, "the spawner and the geode still listed");
                })
                .thenSucceed();
    }

    /**
     * A part 5 save paused at a find (its "found" and "passed", "muted" on): loaded, the job just carries on to the end;
     * Alerts are Off (it was muted). A part 5 save not muted keeps all its alerts (Problems + done).
     */
    static void oldSaveResumes(GameTestHelper h) {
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
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    net.minecraft.nbt.CompoundTag old = t.save.data(false);
                    old.remove("alerts");
                    old.remove("finds");
                    net.minecraft.nbt.CompoundTag found = new net.minecraft.nbt.CompoundTag();
                    found.putString("kind", "spawner");
                    found.putString("key", "b:0");
                    found.putString("name", "block.minecraft.spawner");
                    old.put("found", found);
                    old.put("passed", new net.minecraft.nbt.ListTag());
                    old.putBoolean("no_finds", true);
                    net.minecraft.nbt.CompoundTag loud = old.copy();
                    t.save.load(loud, false);
                    h.assertValueEqual(t.alertMode.get(), QuarryInfo.ALERTS_ALL, "a part 5 save with alerts on keeps them");
                    old.putBoolean("muted", true);
                    t.save.load(old, false);
                    h.assertValueEqual(t.alertMode.get(), QuarryInfo.ALERTS_OFF, "muted: Off");
                    h.assertTrue(t.keepFinds.get(), "Keep on (Stop at finds off is dropped)");
                    h.assertTrue(t.jobOn.get() && t.running.get(), "the job loaded, running");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "carries on to the end"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.SPAWNER, s.inF(2, 1, 0));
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

    /**
     * #520 option 4: one Drake quarry through None, OK and Low, as the Remote and Jade read it (through the sync tag):
     * empty with nothing coming in: None; half a store, idle: OK and steady; mining on the store alone: Low (the store
     * drains) with how long it lasts; the store emptied while it mines: None (waiting for power). Option 3: the Modules
     * page's total, worked out as the screen does, is the draw the quarry reports.
     */
    static void powerStatus(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(2);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        long half = t.energy.getMaxOPStored() / 2;
        h.startSequence()
                .thenIdle(25) // emptying it counted on the store's tracker: its second goes by
                .thenExecute(() -> {
                    QuarryInfo.Readout r = QuarryInfo.Readout.load(t.screen.readout(true).save());
                    h.assertTrue(r.power().known(), "a Drake quarry tells its store");
                    h.assertValueEqual(r.power().cap(), t.energy.getMaxOPStored(), "the store's size");
                    h.assertValueEqual(r.powerLevel(), QuarryPower.Level.NONE, "empty, nothing coming in: None");
                    QuarryPower.Status st = new QuarryPower.Status(3_100, 1_100, 1_234_567, 2_000_000, true);
                    QuarryInfo.Readout sent = r.withPower(st);
                    h.assertValueEqual(QuarryInfo.Readout.load(sent.save()), sent, "the power through the sync tag");
                    h.assertTrue(!QuarryInfo.Readout.NONE.save().contains("pcap") && !t.screen.readout(false).save().contains("pcap"),
                            "no power sent when not known (or to a stranger)");
                    t.energy.modifyEnergyStored(half);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    QuarryInfo.Readout r = QuarryInfo.Readout.load(t.screen.readout(true).save());
                    h.assertValueEqual(r.powerLevel(), QuarryPower.Level.OK, "idle with half a store: OK");
                    h.assertValueEqual(r.power().stored(), half, "stored");
                    h.assertValueEqual(r.power().lasts(), -1L, "steady while idle");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 4 && t.drawNow() > 0 && t.inputNow() == 0, "mining on the store"))
                .thenExecute(() -> {
                    QuarryInfo.Readout r = QuarryInfo.Readout.load(t.screen.readout(true).save());
                    h.assertValueEqual(r.stateEnum(), QuarryMath.State.RUNNING, "mining");
                    h.assertValueEqual(r.powerLevel(), QuarryPower.Level.LOW, "on the store alone: Low (it drains)");
                    long lasts = r.power().lasts();
                    h.assertTrue(lasts > 0 && lasts == QuarryPower.lastsSeconds(r.power().stored(), r.power().cap(), 0, r.power().use()),
                            "the store lasts " + lasts + " s");
                    // option 3: the Modules page's total (base + modules) is the draw the quarry reports at full speed
                    double speed = QuarryModuleGuide.headSpeed(t.tuning(), QuarryMath.DRAKE, t.effects(), t.activeModules(), t.activeHeads(),
                            t.extraHeadPercent(), 1);
                    int d = QuarryMath.distance(t.chunkX.get() - (t.getBlockPos().getX() >> 4), t.chunkZ.get() - (t.getBlockPos().getZ() >> 4));
                    long[] bt = QuarryModuleGuide.baseAndTotal(QuarryMath.cost(t.tuning(), QuarryMath.DRAKE, d), t.modulePercent(), speed, t.activeHeads());
                    h.assertValueEqual(bt[1], r.opPerTick(), "the Modules page's total is the quarry's draw");
                    t.energy.modifyEnergyStored(-t.energy.getOPStored());
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "out of power"))
                .thenExecute(() -> h.assertValueEqual(t.screen.readout(true).powerLevel(), QuarryPower.Level.NONE, "waiting for power: None"))
                .thenSucceed();
    }

    /**
     * #583: the map list (JourneyMap). A mining quarry is on its owner's list with its job area and the mining kind; a
     * stranger's list does not have it; Show on map off takes it off at once; a broken quarry leaves the board.
     */
    static void mapMarks(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(2);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST); // somewhere for the dirt to go
        laneToF(h, t, s, 1);
        FakePlayer owner = player(h), stranger = player(h);
        String key = QuarryTile.boardKey(h.getLevel().dimension().identifier().toString(), t.getBlockPos());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 2, "mining"))
                .thenExecute(() -> {
                    h.assertTrue(t.showOnMap.get(), "Show on map is on for a new quarry");
                    t.owner.load(ownerTag(owner.getUUID())); // after the start: an owner who is not online would hold it
                    t.toBoard(h.getLevel());
                    QuarryMapMarks.Mark m = QuarryMapNet.answer(owner).marks().stream().filter(x -> x.key().equals(key)).findFirst().orElse(null);
                    h.assertTrue(m != null, "the owner's list has the quarry");
                    h.assertValueEqual(m.kind(), QuarryMapMarks.Kind.MINING, "kind");
                    int[] b = t.plan().bounds();
                    h.assertTrue(m.area() != null && m.area()[0] == Math.min(b[0], b[3]) && m.area()[3] == Math.max(b[2], b[5]), "the job area");
                    h.assertTrue(QuarryMapNet.answer(stranger).marks().stream().noneMatch(x -> x.key().equals(key)), "not on a stranger's list");
                    ok(h, t.setInfo(null, QuarryTile.INFO_MAP, false), "Show on map off");
                    h.assertTrue(QuarryMapNet.answer(owner).marks().stream().noneMatch(x -> x.key().equals(key)), "off the list when switched off");
                    ok(h, t.setInfo(null, QuarryTile.INFO_MAP, true), "Show on map on");
                    h.assertTrue(QuarryMapNet.answer(owner).marks().stream().anyMatch(x -> x.key().equals(key)), "back on the list");
                    h.setBlock(t.getBlockPos().subtract(h.absolutePos(BlockPos.ZERO)), Blocks.AIR);
                    h.assertTrue(QuarryMapNet.answer(owner).marks().stream().noneMatch(x -> x.key().equals(key)), "a broken quarry leaves the list");
                })
                .thenSucceed();
    }

    /**
     * #634: a quarry that is not loaded (only its board reading and its map entry are left), owned by a player with a
     * teammate. At Team the teammate's Remote gets the full reading and the map mark; at Owner only the teammate gets
     * the state alone and no mark, while the owner still gets both; a stranger never gets either.
     */
    static void ownerOnlyOffline(GameTestHelper h) {
        FakePlayer owner = player(h), mate = player(h), stranger = player(h);
        dev.restjack.draconicascension.rift.RiftData d = dev.restjack.draconicascension.rift.RiftData.get(h.getLevel().getServer());
        UUID leader = owner.getUUID();
        d.parties.put(leader, new java.util.HashSet<>(java.util.Set.of(owner.getUUID(), mate.getUUID())));
        d.partyNames.put(leader, "quarry access test party");
        String dim = "draconicascension:access_test_" + UUID.randomUUID().toString().substring(0, 8); // no such level: never live
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        QuarryInfo.Readout full = new QuarryInfo.Readout(QuarryMath.State.RUNNING.ordinal(), 40, 100, 50, 20, 0, 1, 2, true, 0);
        QuarryMapMarks.Mark mark = new QuarryMapMarks.Mark(dim, pos.asLong(), QuarryMath.State.RUNNING.ordinal(), null);
        QuarryRemoteItem.Link link = new QuarryRemoteItem.Link(dim, pos);
        try {
            for (int access : new int[]{QuarryAccess.TEAM, QuarryAccess.OWNER}) {
                QuarryTile.seenForTest(dim, pos, new QuarryTile.Seen(full, System.currentTimeMillis(), owner.getUUID(), access));
                QuarryMapNet.put(new QuarryMapMarks.Entry(mark, owner.getUUID(), true, access));
                boolean team = access == QuarryAccess.TEAM;
                String at = team ? "Team: " : "Owner only: ";
                h.assertTrue(QuarryNet.remoteReadout(owner, link).orElseThrow().full(), at + "the owner gets the full reading");
                h.assertTrue(QuarryNet.remoteReadout(mate, link).orElseThrow().full() == team, at + "the teammate's full reading");
                h.assertTrue(!QuarryNet.remoteReadout(stranger, link).orElseThrow().full(), at + "a stranger gets the state only");
                h.assertValueEqual(QuarryNet.remoteReadout(mate, link).orElseThrow().stateEnum(), QuarryMath.State.RUNNING, at + "the state is always shown");
                h.assertTrue(QuarryMapNet.answer(owner).marks().stream().anyMatch(m -> m.key().equals(mark.key())), at + "on the owner's map");
                h.assertTrue(QuarryMapNet.answer(mate).marks().stream().anyMatch(m -> m.key().equals(mark.key())) == team, at + "on the teammate's map");
                h.assertTrue(QuarryMapNet.answer(stranger).marks().stream().noneMatch(m -> m.key().equals(mark.key())), at + "never on a stranger's map");
            }
        } finally {
            QuarryTile.seenForTest(dim, pos, null);
            QuarryMapNet.remove(mark.key());
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        }
        h.succeed();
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
