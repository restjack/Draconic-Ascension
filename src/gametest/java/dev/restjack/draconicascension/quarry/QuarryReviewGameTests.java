package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SoulSpawners;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.player;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #540: fixes from the 2026-12-18 code review of the Crystal Quarry (and the same held-item load in the Mob Grinder and
 * the Soul Spawner). Numbers go on the test's own block, never in the shared config.
 */
public final class QuarryReviewGameTests {
    private QuarryReviewGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_review_ticket_restart", box, 100, QuarryReviewGameTests::ticketRestart),
                new DAGameTests.Test("quarry_review_cap_after_form", box, 100, QuarryReviewGameTests::capAfterForm),
                new DAGameTests.Test("quarry_review_turn_too_wide", box, 100, QuarryReviewGameTests::turnTooWide),
                new DAGameTests.Test("quarry_review_held_book", box, 100, QuarryReviewGameTests::heldBook),
                new DAGameTests.Test("quarry_review_grinder_book", DAGameTests.AIR_5x4x5, 100, QuarryReviewGameTests::grinderBook),
                new DAGameTests.Test("quarry_review_spawner_book", DAGameTests.AIR_5x4x5, 100, QuarryReviewGameTests::spawnerBook),
                new DAGameTests.Test("quarry_review_fill_rate", box, 200, QuarryReviewGameTests::fillRate),
                new DAGameTests.Test("quarry_review_box_far", box, 100, QuarryReviewGameTests::boxFar),
                new DAGameTests.Test("quarry_review_drain_per_job", box, 100, QuarryReviewGameTests::drainPerJob),
                new DAGameTests.Test("quarry_review_queue_full_save", box, 100, QuarryReviewGameTests::queueFullSave),
                new DAGameTests.Test("quarry_review_edit_while_running", box, 100, QuarryReviewGameTests::editWhileRunning),
                new DAGameTests.Test("quarry_review_item_no_ground", box, 300, QuarryReviewGameTests::itemNoGround),
                new DAGameTests.Test("quarry_review_reply_sender", box, 100, QuarryReviewGameTests::replySender),
                new DAGameTests.Test("quarry_review_old_saves", box, 100, QuarryReviewGameTests::oldSaves));
    }

    /**
     * Item 1: after a restart NeoForge puts back the controller's own-chunk ticket; a quarry with nothing to do (idle)
     * must let it go on its first tick (it kept it, as its last sync was "none" already).
     */
    static void ticketRestart(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(1).withLoading(true, false);
        BlockPos at = h.absolutePos(s.controller());
        QuarryTickets.sync(h.getLevel(), at, new long[]{ChunkPos.pack(at)}); // as the ticket callback does on a world load
        h.assertValueEqual(t.heldChunks(), 1, "the restart's ticket");
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.IDLE, "nothing to do");
                    h.assertValueEqual(t.heldChunks(), 0, "the ticket was let go");
                })
                .thenSucceed();
    }

    /** Item 2: a cable that looked at a casing before the quarry formed (nothing there) sees the power store once it forms. */
    static void capAfterForm(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, false);
        BlockPos casing = h.absolutePos(s.backCasing());
        var cache = BlockCapabilityCache.create(CapabilityOP.OP, h.getLevel(), casing, Direction.UP);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.isFormed(), "not formed: no crystal");
                    h.assertTrue(cache.getCapability() == null, "nothing to take power yet");
                    h.setBlock(s.controller().above(), Quarries.CRYSTAL.get());
                })
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> h.assertTrue(cache.getCapability() != null, "the cable's cache sees the casing's power store now"))
                .thenSucceed();
    }

    /** A saved setup tag of a Lane with Turn on (#532's old saves). */
    private static CompoundTag turnLane(int length) {
        CompoundTag c = QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, length, QuarryMath.FLOOR_BEDROCK));
        c.putBoolean("turn", true);
        return c;
    }

    /**
     * Item 3: a Drake's old Turn lane 4 long would be a 32 x 64 Box (over its 32 side): Setup, the queue and the running
     * job keep it as the Lane (the job where it was); a Turn lane 1 long (32 x 16) becomes its Box. Loaded with no level
     * (a world loading), it is loaded again once the level is set.
     */
    static void turnTooWide(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        CompoundTag q = new CompoundTag();
        q.putInt("dir", QuarryMath.NORTH);
        q.putInt("length", 4);
        q.putBoolean("turn", true);
        CompoundTag queue = new CompoundTag();
        ListTag jobs = new ListTag();
        jobs.add(turnLane(4));
        jobs.add(turnLane(1));
        queue.put("jobs", jobs);
        q.put("queue", queue);
        q.putBoolean("job", true);
        q.put("jspec", turnLane(4));
        q.putInt("jdir", QuarryMath.NORTH);
        q.putInt("jwidth", 1);
        q.putInt("jlength", 4);
        q.putInt("index", 2);
        q.putBoolean("running", false);
        t.save.load(q, false);
        h.assertValueEqual(t.setup().mode(), QuarryMath.LANE, "Setup: still a Lane");
        h.assertValueEqual(t.setup().length(), 4, "4 long");
        h.assertValueEqual(t.queued().size(), 2, "both queued jobs kept");
        h.assertValueEqual(t.queued().get(0).mode(), QuarryMath.LANE, "the too wide one: a Lane");
        h.assertValueEqual(t.queued().get(1).mode(), QuarryMath.BOX, "the one that fits: its Box");
        h.assertTrue(t.job() != null && t.job().mode() == QuarryMath.LANE, "the job goes on as the Lane");
        h.assertValueEqual(t.index.get(), 2, "from where it was");
        ok(h, t.clear(null), "Clear");

        QuarryTile fresh = new QuarryTile(t.getBlockPos(), t.getBlockState());
        CompoundTag wrap = new CompoundTag(), one = new CompoundTag();
        one.put("setup", turnLane(1));
        one.putInt("length", 1);
        one.putBoolean("turn", true);
        wrap.put("quarry", one);
        fresh.readExtraNBT(wrap); // no level yet, as in a world loading
        fresh.setLevel(h.getLevel());
        h.assertValueEqual(fresh.setup().mode(), QuarryMath.BOX, "loaded again with the level: the Box");
        h.assertValueEqual(fresh.setup().boxTop() + t.getBlockPos().getY(), h.getLevel().getMaxY(), "from the world's top");
        h.succeed();
    }

    /** An enchanted book (its enchantment comes from a data-pack registry). */
    static ItemStack book(GameTestHelper h) {
        Holder<Enchantment> sharp = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack b = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(sharp, 3);
        b.set(DataComponents.STORED_ENCHANTMENTS, m.toImmutable());
        return b;
    }

    static void assertBook(GameTestHelper h, ItemStack s, String what) {
        h.assertTrue(s.is(Items.ENCHANTED_BOOK), what + ": the book is there (" + s + ")");
        h.assertValueEqual(s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).size(), 1, what + ": with its enchantment");
    }

    /** Item 4: a held enchanted book survives a save and a load as a world loads it (the block entity has no level yet). */
    static void heldBook(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testHold(book(h));
        CompoundTag saved = t.saveCustomOnly(h.getLevel().registryAccess());
        QuarryTile fresh = new QuarryTile(t.getBlockPos(), t.getBlockState());
        fresh.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), saved));
        h.assertValueEqual(fresh.pending().size(), 1, "one held item");
        assertBook(h, fresh.pending().getFirst(), "quarry");
        h.succeed();
    }

    /** Item 4, the same load in the Mob Grinder: an enchanted book in its weapon slot. */
    static void grinderBook(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile t = h.getBlockEntity(at, MobGrinderTile.class);
        t.items.setStackInSlot(MobGrinderTile.WEAPON_SLOT, book(h));
        CompoundTag saved = t.saveCustomOnly(h.getLevel().registryAccess());
        MobGrinderTile fresh = new MobGrinderTile(t.getBlockPos(), t.getBlockState());
        fresh.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), saved));
        fresh.setLevel(h.getLevel());
        assertBook(h, fresh.items.getStackInSlot(MobGrinderTile.WEAPON_SLOT), "grinder");
        h.succeed();
    }

    /** Item 4, the same load in the Soul Spawner: an enchanted book in a card slot. */
    static void spawnerBook(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, SoulSpawners.BLOCK_LIST.get(1).get());
        SoulSpawnerTile t = h.getBlockEntity(at, SoulSpawnerTile.class);
        t.upgrades.setStackInSlot(0, book(h));
        CompoundTag saved = t.saveCustomOnly(h.getLevel().registryAccess());
        SoulSpawnerTile fresh = new SoulSpawnerTile(t.getBlockPos(), t.getBlockState());
        fresh.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), saved));
        fresh.setLevel(h.getLevel());
        assertBook(h, fresh.upgrades.getStackInSlot(0), "spawner");
        h.succeed();
    }

    /**
     * Item 5: the Restore button's cost reads the whole area: a second press for another area (or Fill with choice) within
     * {@link QuarryFill#ESTIMATE_GAP} ticks is told to wait, with no new look; after the gap it looks again.
     */
    static void fillRate(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
                    boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost");
                    boxInF(h, t, s, 0, 1, 0, 7, 2, 7);
                    h.assertValueEqual(t.fillArea(null), "fill.wait", "another area at once: wait");
                    h.assertValueEqual(t.testFillAsks, 1, "one look");
                })
                .thenIdle(QuarryFill.ESTIMATE_GAP)
                .thenExecute(() -> {
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "after the gap: the cost");
                    h.assertValueEqual(t.testFillAsks, 2, "two looks");
                })
                .thenSucceed();
    }

    /** Item 6: a box far from the quarry is refused at Start and when marked; a corner sent at the edge of an int does not throw. */
    static void boxFar(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        int range = QuarryMath.boxRange(t.tuning(), t.tier());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    QuarryMath.Spec b = t.setup().withMode(QuarryMath.BOX);
                    ok(h, t.setup(null, b.withBox(QuarryMath.SIDE_MARKED, 100_000, -2, 4, 16, 3, 16)), "a far box is set");
                    h.assertValueEqual(t.start(null), "box_far", "refused");
                    h.assertTrue(!t.jobOn.get(), "no job");
                    h.assertValueEqual(t.queueAdd(null), "box_far", "not queued either");
                    ok(h, t.setup(null, b.withBox(QuarryMath.SIDE_MARKED, Integer.MAX_VALUE, -2, Integer.MIN_VALUE, 16, 3, 16)), "a corner at the end of an int");
                    h.assertValueEqual(t.start(null), "box_far", "refused, nothing thrown");
                    BlockPos c = h.absolutePos(s.controller());
                    h.assertValueEqual(t.markBox(null, c.offset(range + 10, 0, 0), c.offset(range + 20, 2, 10)), "box_far", "marked far: refused");
                    ok(h, t.markBox(null, c.offset(range, 0, 0), c.offset(range + 4, 2, 4)), "at the range: taken");
                })
                .thenSucceed();
    }

    /**
     * Item 7: Drain only goes with each job: two queued jobs keep their own; with Liquid Void off a Drain only job is
     * refused when the queue gets to it (the next one starts); a refused Restore leaves Setup's Drain only as it was.
     */
    static void drainPerJob(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, true), "Liquid Void on");
                    boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
                    ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, true), "Drain only on");
                    ok(h, t.queueAdd(null), "queued: drain");
                    ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, false), "Drain only off");
                    ok(h, t.queueAdd(null), "queued: dig");
                    h.assertTrue(t.queued().get(0).drain(), "the first keeps Drain only");
                    h.assertTrue(!t.queued().get(1).drain(), "the second digs");
                    ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, false), "Liquid Void off");
                    ok(h, t.startQueued(null), "the queue starts");
                    h.assertTrue(t.job() != null && !t.job().drain(), "the Drain only job was refused; the dig started");
                    h.assertValueEqual(t.queued().size(), 0, "the queue moved on");
                    ok(h, t.stop(null), "Stop");
                    ok(h, t.clear(null), "Clear");
                    ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, true), "Liquid Void on");
                    ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, true), "Drain only on");
                    h.assertValueEqual(t.fillArea(null), "restore_only.module", "Restore refused (no Restore module on)");
                    h.assertTrue(t.drainOnly.get(), "Setup's Drain only stays");
                    ok(h, t.start(null), "Start");
                    h.assertTrue(t.job() != null && t.job().drain(), "the job set up with it has it");
                    h.assertValueEqual(t.setInfo(null, QuarryTile.INFO_DRAIN, false), "job_set", "Setup is locked while the job is set");
                    ok(h, t.stop(null), "Stop");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /** Item 8: with the queue full, a queued job loaded for editing is still saved in its place (Save #n). */
    static void queueFullSave(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
                    for (int i = 0; i < QuarryMath.QUEUE_MAX; i++) ok(h, t.queueAdd(null), "queued " + (i + 1));
                    h.assertValueEqual(t.queueAdd(null), "queue_full", "full");
                    ok(h, t.queueEdit(null, 2), "edit job 3");
                    boxInF(h, t, s, 0, 1, 0, 7, 1, 7);
                    ok(h, t.queueAdd(null), "Save #3 with the queue full");
                    h.assertValueEqual(t.queued().size(), QuarryMath.QUEUE_MAX, "still 6");
                    h.assertValueEqual(t.queued().get(2).bw(), 8, "job 3 changed");
                    h.assertValueEqual(t.queueEdit.get(), -1, "editing ended");
                })
                .thenSucceed();
    }

    /**
     * Items 9 and 10: while a job runs, a queued job loaded for editing may be marked and get Drain only (as Setup may
     * change); a save meanwhile keeps Setup as it was before the edit, so a reload never shows the queued job as Setup.
     */
    static void editWhileRunning(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, true), "Liquid Void on");
                    boxInF(h, t, s, 0, 1, 0, 7, 1, 7);
                    ok(h, t.queueAdd(null), "queued");
                    boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
                    QuarryMath.Spec before = t.setup();
                    ok(h, t.start(null), "Start");
                    ok(h, t.stop(null), "Stop (the job is still set)");
                    BlockPos c = h.absolutePos(s.inF(0, 1, 0));
                    h.assertValueEqual(t.markBox(null, c, c.offset(3, 0, 3)), "job_set", "not while the set job's setup shows");
                    ok(h, t.queueEdit(null, 0), "edit the queued job");
                    ok(h, t.markBox(null, c, c.offset(3, 0, 3)), "Mark while editing it");
                    ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, true), "Drain only while editing it");
                    h.assertValueEqual(t.setup().bw(), 4, "Setup shows the edit");
                    CompoundTag saved = t.save.data(false);
                    QuarryMath.Spec kept = QuarrySpecs.load(saved.getCompoundOrEmpty("setup"));
                    h.assertValueEqual(kept.bw(), before.bw(), "the save keeps Setup as it was before the edit");
                    h.assertTrue(!saved.getBooleanOr("drain_only", false), "and its Drain only");
                    ok(h, t.queueAdd(null), "Save #1");
                    h.assertTrue(t.queued().getFirst().drain() && t.queued().getFirst().bw() == 4, "the queued job got both");
                    h.assertValueEqual(t.setup().bw(), before.bw(), "Setup is the set job's again");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /** Item 14: the dropped controller carries no kept ground (the placed one throws it away; it could be large). */
    static void itemNoGround(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(20);
        h.setBlock(s.backCasing().above(), Blocks.CHEST); // room for the dirt
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 4, "mining"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    h.assertTrue(t.save.data(false).contains("restore"), "the world's save keeps the ground");
                    CompoundTag item = t.save.data(true);
                    h.assertTrue(item.getBooleanOr("job", false), "the item keeps the job");
                    for (String k : new String[]{"restore", "made", "restoring", "rheads", "rpass", "plugs"})
                        h.assertTrue(!item.contains(k), "the item has no " + k);
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /**
     * Item 15: a player who may not use the quarry presses a button: the refusal goes to them only, the status line every
     * open screen shares stays as it was.
     */
    static void replySender(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        FakePlayer owner = player(h), other = player(h);
        h.assertTrue(t.mayEdit(owner), "the first player claims it");
        t.testReplies = new ArrayList<>();
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    int seq = t.statusSeq.get();
                    String[] r = new String[1];
                    t.testAsPacket(other, () -> r[0] = t.stop(other));
                    h.assertTrue("locked".equals(r[0]), "refused: " + r[0]);
                    h.assertTrue(t.testReplies.equals(List.of("locked")), "answered to the sender: " + t.testReplies);
                    h.assertTrue(t.statusSeq.get() == seq, "the shared status line did not change");
                    h.assertTrue("not_running".equals(t.stop(null)), "a refusal with no sender");
                    h.assertTrue(t.statusSeq.get() != seq, "still uses the status line");
                })
                .thenSucceed();
    }

    /**
     * Items 11 and 12: an old Creative save with its built-in Muffler on loads muffled (and the Muffler is switched off,
     * so it counts once); an old save's Rift Output moved to the held items carries its channel.
     */
    static void oldSaves(GameTestHelper h) {
        Site s = site(h);
        QuarryTile c = build(h, s, QuarryMath.CREATIVE, true);
        CompoundTag q = new CompoundTag();
        CompoundTag mods = new CompoundTag();
        ListTag off = new ListTag();
        for (QuarryModules.Kind k : QuarryModules.Kind.values())
            if (k != QuarryModules.Kind.MUFFLER) off.add(net.minecraft.nbt.StringTag.valueOf(k.key));
        mods.put("off", off);
        q.put("mods", mods);
        c.save.load(q, false);
        h.assertValueEqual((int) c.volume.get(), QuarryVolume.MUFFLED, "an old Creative with its Muffler on: muffled");
        h.assertTrue(c.modulesOff().contains(QuarryModules.Kind.MUFFLER), "its Muffler is off now");
        c.volume.set((byte) QuarryVolume.FULL);
        CompoundTag again = c.save.data(false);
        c.save.load(again, false);
        h.assertValueEqual((int) c.volume.get(), QuarryVolume.FULL, "set back to full: it stays full");

        // a Drake save with a linked Rift Output (a Draconic module): it goes to the held items and takes its channel
        BlockPos at = s.controller().offset(0, 2, 0);
        h.setBlock(at, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        QuarryTile d = h.getBlockEntity(at, QuarryTile.class);
        CompoundTag m2 = new CompoundTag(), link = new CompoundTag();
        link.putString("id", "00000000-0000-0000-0000-000000000001");
        link.putString("name", "Ores");
        m2.put("rift", link);
        ListTag items = new ListTag();
        items.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(riftItem(h)).toString()));
        m2.put("items", items);
        CompoundTag q2 = new CompoundTag();
        q2.put("mods", m2);
        d.save.load(q2, false);
        h.assertValueEqual(d.pending().size(), 1, "the Rift Output is held");
        CompoundTag l = QuarryModuleItem.link(d.pending().getFirst());
        h.assertTrue(l != null && "Ores".equals(l.getStringOr("name", "")), "it carries its channel");
        h.assertTrue(d.riftLink() == null, "the quarry no longer has it");
        h.succeed();
    }

    private static net.minecraft.world.item.Item riftItem(GameTestHelper h) {
        for (var e : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            QuarryModules.Fit f = QuarryTile.fitOf(new ItemStack(e));
            if (f != null && f.kind() == QuarryModules.Kind.RIFT_OUTPUT) return e;
        }
        throw new IllegalStateException("no Rift Output item");
    }
}
