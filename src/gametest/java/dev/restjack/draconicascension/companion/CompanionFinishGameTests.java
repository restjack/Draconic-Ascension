package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.place;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionGameTests.use;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.drop;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.order;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.pickUp;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.placeAt;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.reload;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.chest;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.count;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.worker;

/**
 * #613 part 6: the whistle brings a companion back (a sitting one stays); {@code /da companion clear} refuses while
 * the newest holder is there and works once it is lost, without ever making two; {@code adopt} makes a restored old
 * copy the real companion; the Collector's XP orbs are never taken back; cocoa is harvested and planted again; a
 * melon's and a pumpkin's fruit is taken and the stem kept; a dye's colour stays through a pick-up; the advancement
 * triggers fire for the owner. The global config is never changed (the feature switch stays off, so the
 * advancements themselves do not load here: the triggers are recorded instead).
 */
public final class CompanionFinishGameTests {
    private CompanionFinishGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_whistle_calls", DAGameTests.AIR_32x4x32, 100, CompanionFinishGameTests::whistle),
                new DAGameTests.Test("companion_clear_command", DAGameTests.AIR_5x4x5, 40, CompanionFinishGameTests::clear),
                new DAGameTests.Test("companion_adopt_command", DAGameTests.AIR_5x4x5, 100, CompanionFinishGameTests::adopt),
                new DAGameTests.Test("companion_collector_xp_orbs", DAGameTests.AIR_9x5x9, 300, CompanionFinishGameTests::xpOrbs),
                new DAGameTests.Test("companion_farmer_cocoa", DAGameTests.AIR_9x5x9, 600, CompanionFinishGameTests::cocoa),
                new DAGameTests.Test("companion_farmer_stem_fruit", DAGameTests.AIR_9x5x9, 800, CompanionFinishGameTests::stemFruit),
                new DAGameTests.Test("companion_dye_kept", DAGameTests.AIR_5x4x5, 40, CompanionFinishGameTests::dye),
                new DAGameTests.Test("companion_advancement_triggers", DAGameTests.AIR_5x4x5, 40, CompanionFinishGameTests::advancements));
    }

    /** The recorded advancement fires (set once for every test; never cleared, the tests run side by side). */
    static synchronized Set<String> fired() {
        if (CompanionAdvancements.testFired == null) CompanionAdvancements.testFired = ConcurrentHashMap.newKeySet();
        return CompanionAdvancements.testFired;
    }

    // ---- the command, run as an op with a recording source ----

    static final class Said implements CommandSource {
        final List<Component> lines = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            lines.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        static String key(Component c) {
            if (c.getContents() instanceof TranslatableContents t) return t.getKey();
            for (Component s : c.getSiblings()) {
                String k = key(s);
                if (k != null) return k;
            }
            return null;
        }

        List<String> keys() {
            List<String> out = new ArrayList<>();
            for (Component c : lines) out.add(key(c));
            return out;
        }
    }

    static Said run(GameTestHelper h, String command) {
        var server = h.getLevel().getServer();
        Said r = new Said();
        CommandSourceStack src = server.createCommandSourceStack().withSource(r);
        server.getCommands().performPrefixedCommand(src, command);
        return r;
    }

    private static final String K = "command.draconicascension.companion.";

    // ---- the whistle ----

    /** A following companion far away jumps to its owner; a sitting one stays; the counts say so. */
    static void whistle(GameTestHelper h) {
        floor(h, 24);
        FakePlayer p = player(h);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(20, 1, 20)));
        CrystalCompanion far = placeAt(h, p, new BlockPos(2, 0, 2), 24);
        CrystalCompanion sits = placeAt(h, p, new BlockPos(2, 0, 6), 24);
        order(sits, p, ItemStack.EMPTY); // an empty-hand click: sit
        h.assertTrue(sits.isOrderedToSit(), "the second one sits");
        p.snapTo(at.x, at.y, at.z, 0, 0); // the owner walks away
        h.assertTrue(far.distanceTo(p) > 20, "far away first");
        CompanionWhistleItem.Calls c = CompanionWhistleItem.call(h.getLevel().getServer(), p);
        h.assertValueEqual(c, new CompanionWhistleItem.Calls(1, 1, 0, 0, 0), "one called, one stays");
        h.assertTrue(far.distanceTo(p) <= 5, "the follower is next to its owner: " + far.distanceTo(p));
        h.assertTrue(sits.distanceTo(p) > 15, "the sitting one stayed");
        // the item itself: used, it rests a moment
        ItemStack whistle = new ItemStack(Companions.WHISTLE.get());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, whistle);
        whistle.getItem().use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(p.getCooldowns().isOnCooldown(whistle), "it rests after a call");
        far.discard();
        sits.discard();
        h.succeed();
    }

    // ---- /da companion clear ----

    /**
     * Clear is refused while the newest item lies in a loaded chunk; once it is gone it works, an old copy of the
     * companion works again, and the lost newest item would be refused from then on (never two).
     */
    static void clear(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        UUID id = c.companionId();
        CompanionData before = c.toData(0F); // an old copy: the companion as it was out (a backup's item)
        ItemStack newest = pickUp(h, c, p);
        ItemEntity lying = drop(h, newest.copy(), new Vec3(2.5, 1.2, 2.5));
        h.assertValueEqual(run(h, "da companion clear " + id).keys(), List.of(K + "holder_exists"), "refused while its item lies there");
        h.assertTrue(CompanionIds.get(h.getLevel().getServer()).entry(id).state() == CompanionIdRules.State.ITEM, "the list is untouched");
        lying.discard(); // lost
        h.assertValueEqual(run(h, "da companion clear " + id).keys(), List.of(K + "cleared"), "cleared once it is lost");
        h.assertValueEqual(CompanionIds.get(h.getLevel().getServer()).entry(id).state(), CompanionIdRules.State.CLEARED, "cleared on the list");
        h.assertValueEqual(run(h, "da companion clear " + id).keys(), List.of(K + "already_cleared"), "twice: already cleared");
        h.assertValueEqual(run(h, "da companion clear " + UUID.randomUUID()).keys(), List.of(K + "not_listed"), "an unknown id");
        // the old copy takes over
        ItemStack old = CompanionLoop.stack(CompanionLoop.ITEM, before);
        h.assertTrue(CompanionItem.listRefusal(h.getLevel().getServer(), before) == null, "the old copy is accepted now");
        h.assertTrue(use(h, p, old, new BlockPos(2, 0, 2)).consumesAction(), "the old copy is let out");
        CrystalCompanion back = CompanionGameTests.companions(h, 5).stream().filter(x -> x.isAlive() && id.equals(x.companionId())).findFirst().orElseThrow();
        // the lost newest item turns up: refused, out and after the next move
        h.assertTrue(CompanionItem.listRefusal(h.getLevel().getServer(), newest.get(Companions.DATA.get())) != null, "the lost item is refused while it is out");
        pickUp(h, back, p);
        h.assertValueEqual(CompanionItem.listRefusal(h.getLevel().getServer(), newest.get(Companions.DATA.get())).getString(),
                Component.translatable("msg.draconicascension.crystal_companion.old_copy").getString(), "and an old copy after that");
        h.succeed();
    }

    // ---- /da companion adopt ----

    /**
     * A creature restored from an old backup is an old copy (its companion moved on); adopt is refused while its newer
     * item lies there, works once that is gone, and the creature can be picked up again.
     */
    static void adopt(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        UUID id = c.companionId();
        CrystalCompanion restored = reload(h, c); // the backup: the creature as saved now
        ItemStack newer = pickUp(h, c, p); // then the companion moved on (picked up)
        restored.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))));
        h.getLevel().addFreshEntity(restored);
        ItemEntity lying = drop(h, newer.copy(), new Vec3(1.5, 1.2, 1.5));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(restored.stale(), "the restored creature is an old copy"))
                .thenExecute(() -> {
                    h.assertValueEqual(run(h, "da companion adopt " + id).keys(), List.of(K + "adopt_holder_exists"), "refused while the newer item lies there");
                    h.assertTrue(restored.stale(), "still an old copy");
                    lying.discard();
                    h.assertValueEqual(run(h, "da companion adopt " + id).keys(), List.of(K + "adopted"), "adopted");
                    h.assertFalse(restored.stale(), "the real companion again");
                    h.assertValueEqual(CompanionIds.get(h.getLevel().getServer()).entry(id).state(), CompanionIdRules.State.ALIVE, "out on the list");
                    h.assertTrue(CompanionItem.listRefusal(h.getLevel().getServer(), newer.get(Companions.DATA.get())) != null, "the newer item is refused now");
                    h.assertValueEqual(run(h, "da companion adopt " + id).keys(), List.of(K + "adopt_not_needed"), "twice: nothing to adopt");
                    ItemStack item = pickUp(h, restored, p);
                    h.assertValueEqual(item.get(Companions.DATA.get()).id(), id, "it can be picked up again");
                })
                .thenSucceed();
    }

    // ---- the Collector's XP ----

    /**
     * XP a companion gives comes as flagged orbs: a Collector at work next to them never takes them, while it takes a
     * mob's orb. A picked-up Collector's XP comes out as flagged orbs too.
     */
    static void xpOrbs(GameTestHelper h) {
        floor(h, 9);
        chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.HOPPER));
        ServerLevel level = h.getLevel();
        List<ExperienceOrb> given = CompanionWork.giveOrbs(level, h.absoluteVec(new Vec3(6.5, 1.2, 6.5)), 20); // orbs of 17 and 3: never the mob orb's 7, so never merged with it
        h.assertTrue(!given.isEmpty() && given.stream().allMatch(o -> !CompanionWork.takesOrb(o)), "flagged");
        Vec3 o = h.absoluteVec(new Vec3(2.5, 1.2, 6.5));
        ExperienceOrb mob = new ExperienceOrb(level, o.x, o.y, o.z, 7);
        mob.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(mob);
        boolean[] over = {false}; // set once the check below has run, so the clean-up is not taken for a take-back
        h.onEachTick(() -> {
            if (!over[0]) h.assertTrue(given.stream().allMatch(ExperienceOrb::isAlive), "a given orb was taken back (" + c.work.describe() + ")");
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(given.stream().allMatch(ExperienceOrb::isAlive), "the given orbs are all still there");
            over[0] = true;
            h.assertFalse(mob.isAlive(), "the mob's orb was taken");
            h.assertValueEqual(c.storedXp(), 7, "only the mob's XP is held");
            c.pickUp(p);
            List<ExperienceOrb> out = level.getEntitiesOfClass(ExperienceOrb.class, new AABB(p.blockPosition()).inflate(1.5), x -> x.isAlive() && !given.contains(x));
            h.assertTrue(!out.isEmpty() && out.stream().allMatch(x -> !CompanionWork.takesOrb(x)), "picked up: its XP at the owner, flagged");
            h.assertValueEqual(out.stream().mapToInt(dev.restjack.draconicascension.DAGameTests::orbXp).sum(), 7, "all of it");
            given.forEach(ExperienceOrb::discard);
            out.forEach(ExperienceOrb::discard);
            h.succeed();
        });
    }

    // ---- cocoa, melons and pumpkins ----

    /** Ripe cocoa on a jungle log goes into the chest and is planted again on the same log from the chest's beans. */
    static void cocoa(GameTestHelper h) {
        Set<String> fired = fired();
        floor(h, 9);
        Container box = chest(h);
        box.setItem(0, new ItemStack(Items.COCOA_BEANS, 3));
        BlockPos log = new BlockPos(7, 1, 4), pod = new BlockPos(6, 1, 4);
        h.setBlock(log, Blocks.JUNGLE_LOG);
        h.setBlock(pod, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.EAST).setValue(CocoaBlock.AGE, 2));
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        h.succeedWhen(() -> {
            BlockState s = h.getBlockState(pod);
            h.assertTrue(s.is(Blocks.COCOA) && s.getValue(CocoaBlock.AGE) == 0, "planted again: " + s + " (" + c.work.describe() + ")");
            h.assertValueEqual(s.getValue(CocoaBlock.FACING), Direction.EAST, "on the same log");
            h.assertTrue(count(box, Items.COCOA_BEANS) >= 4, "the harvest is in the chest, one bean planted: " + count(box, Items.COCOA_BEANS));
            h.assertBlockPresent(Blocks.JUNGLE_LOG, log);
            h.assertTrue(fired.contains(p.getUUID() + " " + CompanionAdvancements.HARVEST), "the harvest milestone fired for the owner");
            c.discard();
        });
    }

    /**
     * A melon and a pumpkin grown by their stems: the fruit goes into the chest and the stems stay; a pumpkin no stem
     * faces (placed by a player) is left alone.
     */
    static void stemFruit(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        BlockPos melon = new BlockPos(6, 1, 2), melonStem = new BlockPos(7, 1, 2);
        BlockPos pumpkin = new BlockPos(6, 1, 6), pumpkinStem = new BlockPos(7, 1, 6);
        BlockPos placed = new BlockPos(2, 1, 6);
        h.setBlock(melonStem.below(), Blocks.FARMLAND);
        h.setBlock(pumpkinStem.below(), Blocks.FARMLAND);
        h.setBlock(melon, Blocks.MELON);
        h.setBlock(pumpkin, Blocks.PUMPKIN);
        h.setBlock(melonStem, Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST));
        h.setBlock(pumpkinStem, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST));
        h.setBlock(placed, Blocks.PUMPKIN);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        h.onEachTick(() -> {
            h.assertTrue(h.getBlockState(melonStem).is(Blocks.ATTACHED_MELON_STEM) || h.getBlockState(melonStem).is(Blocks.MELON_STEM), "the melon stem is kept");
            h.assertTrue(h.getBlockState(pumpkinStem).is(Blocks.ATTACHED_PUMPKIN_STEM) || h.getBlockState(pumpkinStem).is(Blocks.PUMPKIN_STEM), "the pumpkin stem is kept");
            h.assertBlockPresent(Blocks.PUMPKIN, placed);
        });
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(Blocks.MELON, melon);
            h.assertBlockNotPresent(Blocks.PUMPKIN, pumpkin);
            h.assertTrue(count(box, Items.MELON_SLICE) >= 3, "melon slices in the chest (" + c.work.describe() + ")");
            h.assertTrue(count(box, Items.PUMPKIN) >= 1, "the pumpkin in the chest");
            h.assertBlockPresent(Blocks.FARMLAND, melonStem.below());
            h.assertBlockPresent(Blocks.PUMPKIN, placed);
            c.discard();
        });
    }

    // ---- dyes ----

    /** A dye colours its crystals (one dye used), the colour stays through a pick-up and back out, and a sneak washes it off. */
    static void dye(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        ItemStack red = new ItemStack(Items.RED_DYE, 2);
        order(c, p, red);
        h.assertValueEqual(c.dye(), DyeColor.RED.getId(), "dyed red");
        h.assertValueEqual(red.getCount(), 1, "one dye used");
        order(c, p, red);
        h.assertValueEqual(red.getCount(), 1, "the same colour again uses none");
        FakePlayer stranger = player(h);
        order(c, stranger, new ItemStack(Items.BLUE_DYE));
        h.assertValueEqual(c.dye(), DyeColor.RED.getId(), "a stranger can't dye it");
        ItemStack item = pickUp(h, c, p);
        h.assertValueEqual(item.get(Companions.DATA.get()).dye(), DyeColor.RED.getId(), "the item keeps the colour");
        CrystalCompanion back = CompanionRoleGameTests.placeItem(h, p, item, new BlockPos(2, 0, 2), 5);
        h.assertValueEqual(back.dye(), DyeColor.RED.getId(), "red again when let out");
        h.assertValueEqual(reload(h, back).dye(), DyeColor.RED.getId(), "and after a save");
        p.setShiftKeyDown(true);
        order(back, p, new ItemStack(Items.BLUE_DYE));
        p.setShiftKeyDown(false);
        h.assertValueEqual(back.dye(), CompanionData.NO_DYE, "a sneak with a dye washes it off");
        for (CrystalCompanion x : CompanionGameTests.companions(h, 5)) x.discard();
        h.succeed();
    }

    // ---- advancements ----

    /**
     * Letting a companion out fires the first milestone (and the tier ones for an upgraded companion), and a last stand
     * its own, for the owner. The advancement files are checked by the advancement tests (they don't load with the
     * switch off).
     */
    static void advancements(GameTestHelper h) {
        Set<String> fired = fired();
        floor(h, 5);
        FakePlayer p = player(h);
        CompanionData chaos = CompanionTierGameTests.data(p, 3, "", CompanionRules.Role.FOLLOW, java.util.Optional.empty());
        h.assertTrue(use(h, p, CompanionLoop.stack(CompanionLoop.ITEM, chaos), new BlockPos(2, 0, 2)).consumesAction(), "a Chaos companion let out");
        String me = p.getUUID() + " ";
        for (String k : List.of(CompanionAdvancements.PLACED, "tier_wyvern", "tier_draconic", "tier_chaos"))
            h.assertTrue(fired.contains(me + k), "fired: " + k);
        h.assertFalse(fired.contains(me + CompanionAdvancements.LAST_STAND), "no last stand yet");
        CrystalCompanion c = CompanionGameTests.companions(h, 5).stream().filter(x -> x.isAlive() && x.companionId().equals(chaos.id())).findFirst().orElseThrow();
        c.setHealth(c.getMaxHealth());
        c.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1000F);
        h.assertTrue(c.isAlive(), "the last stand saved it");
        h.assertTrue(fired.contains(me + CompanionAdvancements.LAST_STAND), "the last stand milestone fired");
        c.discard();
        h.succeed();
    }
}
