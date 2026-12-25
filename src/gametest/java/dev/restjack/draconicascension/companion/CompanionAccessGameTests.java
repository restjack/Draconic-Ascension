package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.charger;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.drop;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.items;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.order;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.pickUp;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.placeAt;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.reload;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.zombie;
import static dev.restjack.draconicascension.companion.CompanionTierGameTests.data;
import static dev.restjack.draconicascension.companion.CompanionTierGameTests.de;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.chest;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.count;
import static dev.restjack.draconicascension.companion.CompanionWorkGameTests.worker;

/**
 * Fixes from the Crystal Companion code audit, part 2: a Farmer or Collector never links or uses a chest a claim keeps
 * from its owner (#619, a stand-in claim cancels the owner's right-click there); only the owner and their team may put a
 * companion in a Companion Charger, add material or take it out (#620); a Collector leaves other players' thrown items
 * and death drops (#621); an old copy sits still, with no work and no fighting (#622). The global config is never
 * changed; the test team is a {@code /rift party} that is removed again.
 */
public final class CompanionAccessGameTests {
    private CompanionAccessGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_chest_protected", DAGameTests.AIR_9x5x9, 400, CompanionAccessGameTests::chestProtected),
                new DAGameTests.Test("companion_chest_ward_later", DAGameTests.AIR_32x4x32, 300, CompanionAccessGameTests::chestWardLater),
                new DAGameTests.Test("companion_charger_team_only", DAGameTests.AIR_5x4x5, 40, CompanionAccessGameTests::chargerTeamOnly),
                new DAGameTests.Test("companion_collector_others_drops", DAGameTests.AIR_9x5x9, 600, CompanionAccessGameTests::collectorOthersDrops),
                new DAGameTests.Test("companion_old_copy_sits_still", DAGameTests.AIR_9x5x9, 300, CompanionAccessGameTests::oldCopySitsStill));
    }

    // ---- a stand-in claim on single blocks ----

    /** Player id to the blocks (packed absolute positions) a stand-in claim keeps from them. */
    private static final Map<UUID, Set<Long>> CLAIMS = new ConcurrentHashMap<>();
    /** #686: player id to the right-click events posted for them (the stand-in claim counts them). */
    private static final Map<UUID, java.util.concurrent.atomic.AtomicInteger> CLICKS = new ConcurrentHashMap<>();
    private static boolean listening;

    /** A stand-in claim mod: a right-click of a player on a block in {@link #CLAIMS} is cancelled. */
    static synchronized void listenForClaims() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            java.util.concurrent.atomic.AtomicInteger n = CLICKS.get(e.getEntity().getUUID());
            if (n != null) n.incrementAndGet();
            Set<Long> at = CLAIMS.get(e.getEntity().getUUID());
            if (at != null && at.contains(e.getPos().asLong())) e.setCanceled(true);
        });
    }

    static void claim(GameTestHelper h, FakePlayer p, BlockPos rel) {
        CLAIMS.computeIfAbsent(p.getUUID(), k -> ConcurrentHashMap.newKeySet()).add(h.absolutePos(rel).asLong());
    }

    /** A /rift party of {@code owner} and {@code mate}: one team. Removed by {@link #disband}. */
    static void party(GameTestHelper h, FakePlayer owner, FakePlayer mate) {
        RiftData d = RiftData.get(h.getLevel().getServer());
        d.parties.put(owner.getUUID(), new HashSet<>(Set.of(owner.getUUID(), mate.getUUID())));
        d.partyNames.put(owner.getUUID(), "test party");
    }

    static void disband(GameTestHelper h, FakePlayer owner) {
        RiftData d = RiftData.get(h.getLevel().getServer());
        d.parties.remove(owner.getUUID());
        d.partyNames.remove(owner.getUUID());
    }

    // ---- #619 ----

    private static final BlockPos NEAR = new BlockPos(3, 0, 3);
    private static final BlockPos CHEST = new BlockPos(4, 1, 4);
    private static final BlockPos OTHER = new BlockPos(6, 1, 3);

    /**
     * A Collector linked to its chest first; a stranger's Creative Ward Crystal is put in the chest's chunk afterwards. The
     * link was there first, so the chest is not protected from it; a chest linked now would be.
     */
    static void chestWardLater(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        // rel (16, 1, 16) always lies in a chunk the 32 x 32 box holds whole: chest, companion and ward all in that chunk
        BlockPos mid = h.absolutePos(new BlockPos(16, 1, 16));
        BlockPos corner = new BlockPos((mid.getX() >> 4) << 4, mid.getY(), (mid.getZ() >> 4) << 4).subtract(zero);
        BlockPos chestAt = corner.offset(8, 0, 8), on = corner.offset(6, -1, 6), ward = corner.offset(3, 0, 12);
        floor(h, 32);
        h.setBlock(chestAt, Blocks.CHEST);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, on, 32);
        order(c, p, new ItemStack(Items.HOPPER));
        h.assertTrue(c.chest() != null && c.chest().pos().equals(h.absolutePos(chestAt)), "linked to the chest, " + c.chest());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
                    net.minecraft.nbt.CompoundTag wt = new net.minecraft.nbt.CompoundTag();
                    wt.putString("wc_owner", UUID.randomUUID().toString());
                    h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).active(), "the ward is on"))
                .thenIdle(25)
                .thenExecute(() -> {
                    try {
                        BlockPos abs = h.absolutePos(chestAt);
                        h.assertFalse(CompanionWork.chestGuarded(h.getLevel(), abs, p.getUUID(), c.ownerName(), c.chestSince()),
                                "linked before the ward: the chest is not protected from it");
                        h.assertTrue(c.work.status(h.getLevel()) != CompanionRules.WorkStatus.CHEST_PROTECTED, "it keeps working (" + c.work.describe() + ")");
                        h.assertTrue(CompanionWork.chestBlocked(h.getLevel(), abs, p.getUUID(), c.ownerName()), "a chest linked now: the ward was first, it is protected");
                        c.chestSinceForTest(h.getLevel().getGameTime()); // as if linked after the ward was painted
                    } catch (RuntimeException e) {
                        c.discard();
                        h.setBlock(ward, Blocks.AIR);
                        throw e;
                    }
                })
                // #686: the once-a-second check (no click event) still sees a ward that was there first
                .thenWaitUntil(() -> h.assertValueEqual(c.work.status(h.getLevel()), CompanionRules.WorkStatus.CHEST_PROTECTED, "a ward there first stops it at its chest"))
                .thenExecute(() -> {
                    c.discard();
                    h.setBlock(ward, Blocks.AIR);
                })
                .thenSucceed();
    }

    /**
     * #619: the nearest chest is claimed, so a hopper links the next one; once that one is claimed too, ordering again
     * is refused and nothing changes. #686: the once-a-second check while it works posts no right-click event (a
     * ward there first still stops it: {@link #chestWardLater}).
     */
    static void chestProtected(GameTestHelper h) {
        listenForClaims();
        floor(h, 9);
        chest(h);
        h.setBlock(OTHER, Blocks.CHEST);
        FakePlayer p = player(h);
        claim(h, p, CHEST);
        CrystalCompanion c = placeAt(h, p, NEAR, 9);
        c.work.testRadius = 4;
        order(c, p, new ItemStack(Items.HOPPER));
        h.assertValueEqual(c.role(), CompanionRules.Role.COLLECTOR, "a Collector");
        h.assertTrue(c.chest() != null && c.chest().pos().equals(h.absolutePos(OTHER)), "the claimed chest is skipped: linked to the next one, " + c.chest());
        h.assertTrue(CompanionWork.chestBlocked(h.getLevel(), h.absolutePos(CHEST), p.getUUID(), c.ownerName()), "the claimed chest is blocked for the owner");
        h.assertFalse(CompanionWork.chestBlocked(h.getLevel(), h.absolutePos(CHEST), UUID.randomUUID(), "someone"), "but not for anyone else");
        claim(h, p, OTHER);
        java.util.concurrent.atomic.AtomicInteger clicks = new java.util.concurrent.atomic.AtomicInteger();
        CLICKS.put(p.getUUID(), clicks);
        h.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    try {
                        // #686: while it works, the once-a-second chest check posts no right-click event
                        h.assertValueEqual(clicks.get(), 0, "right-click events posted while it works");
                        order(c, p, new ItemStack(Items.IRON_HOE));
                        h.assertValueEqual(c.role(), CompanionRules.Role.COLLECTOR, "every chest near is claimed: the hoe is refused");
                        h.assertValueEqual(c.chest().pos(), h.absolutePos(OTHER), "the link is unchanged");
                    } finally {
                        CLAIMS.remove(p.getUUID());
                        CLICKS.remove(p.getUUID());
                        c.discard();
                    }
                })
                .thenSucceed();
    }

    // ---- #620 ----

    private static boolean holds(FakePlayer p, net.minecraft.world.item.Item item) {
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.is(item)) return true;
        return false;
    }

    /** #620: a stranger can't put someone's companion in, add material or take it out; the owner's team can. */
    static void chargerTeamOnly(GameTestHelper h) {
        floor(h, 5);
        FakePlayer owner = player(h), mate = player(h), stranger = player(h);
        party(h, owner, mate);
        try {
            CompanionChargerTile t = charger(h, new BlockPos(2, 1, 2));
            ItemStack item = CompanionLoop.stack(CompanionLoop.ITEM, data(owner, 0, "", CompanionRules.Role.FOLLOW, Optional.empty()));
            t.insert(stranger, item);
            h.assertTrue(t.held() == null && item.getCount() == 1, "a stranger can't put the owner's companion in");
            t.insert(owner, item);
            h.assertTrue(t.held() != null && item.isEmpty(), "the owner can");

            ItemStack core = new ItemStack(de("wyvern_core"), 1);
            h.assertTrue(t.addMaterial(stranger, core), "the click is handled");
            h.assertTrue(t.material().isEmpty() && core.getCount() == 1, "a stranger can't add material");

            t.takeOut(stranger);
            h.assertTrue(t.held() != null, "a stranger can't take it out");
            h.assertFalse(holds(stranger, Companions.ITEM.get()), "the stranger got nothing");

            t.takeOut(mate);
            h.assertTrue(t.held() == null, "the owner's team can take it out");
            h.assertTrue(holds(mate, Companions.ITEM.get()), "the mate holds it");
            ItemStack back = ItemStack.EMPTY;
            for (ItemStack s : mate.getInventory().getNonEquipmentItems()) if (s.is(Companions.ITEM.get())) back = s;
            t.insert(mate, back);
            h.assertTrue(t.held() != null, "and put it back in");
            h.assertTrue(t.addMaterial(mate, core), "the click is handled");
            h.assertFalse(t.material().isEmpty(), "the team can add material");
            t.takeOut(owner);
            h.assertTrue(t.held() == null && holds(owner, Companions.ITEM.get()), "the owner takes it out");
            h.assertTrue(CompanionChargerTile.mayHandle(h.getLevel().getServer(), CompanionData.fresh(), stranger), "a holder with no owner is open to all");
        } finally {
            disband(h, owner);
        }
        h.succeed();
    }

    // ---- #621 ----

    static ItemEntity dropBy(GameTestHelper h, ItemStack stack, Vec3 rel, FakePlayer by) {
        ItemEntity e = drop(h, stack, rel);
        e.getPersistentData().putString(CompanionRules.DROPPED_BY, by.getUUID().toString());
        return e;
    }

    /**
     * #621: an item another player threw or dropped when they died (the tag the toss and death events set) is left
     * where it is; the owner's and their team's own are put away, as are untagged drops.
     */
    static void collectorOthersDrops(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        FakePlayer owner = player(h), mate = player(h), stranger = player(h);
        party(h, owner, mate);
        CrystalCompanion c = worker(h, owner, new ItemStack(Items.HOPPER));
        ItemEntity theirs = dropBy(h, new ItemStack(Items.DIAMOND, 2), new Vec3(7.5, 1.2, 7.5), stranger);
        dropBy(h, new ItemStack(Items.GOLD_INGOT, 3), new Vec3(1.5, 1.2, 7.5), mate);
        dropBy(h, new ItemStack(Items.IRON_INGOT, 4), new Vec3(7.5, 1.2, 1.5), owner);
        drop(h, new ItemStack(Items.COBBLESTONE, 5), new Vec3(6.5, 1.2, 2.5));
        h.assertTrue(stranger.getUUID().equals(CompanionWork.droppedBy(theirs)), "the tag names who dropped it");
        h.assertFalse(CompanionWork.collects(theirs, owner.getUUID()), "another player's drop is not collected");
        h.assertTrue(CompanionWork.collects(theirs, stranger.getUUID()), "by that player's own Collector it is");
        CompanionWork.tagDrop(theirs, owner);
        h.assertTrue(theirs.getPersistentData().getStringOr(CompanionRules.DROPPED_BY, "").equals(stranger.getUUID().toString()),
                "a fake player (a machine) never tags an item");
        h.onEachTick(() -> h.assertTrue(theirs.isAlive() && count(box, Items.DIAMOND) == 0, "the stranger's drop is never taken"));
        h.succeedWhen(() -> {
            h.assertValueEqual(count(box, Items.GOLD_INGOT), 3, "the team's drop is put away (" + c.work.describe() + ")");
            h.assertValueEqual(count(box, Items.IRON_INGOT), 4, "the owner's drop is put away");
            h.assertValueEqual(count(box, Items.COBBLESTONE), 5, "a plain drop is put away");
            disband(h, owner);
            c.discard();
            theirs.discard();
        });
    }

    // ---- #622 ----

    /** #622: an old copy does no work (the item next to its chest stays), never takes a target and does not stroll. */
    static void oldCopySitsStill(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.HOPPER));
        CrystalCompanion restored = reload(h, c); // the backup: a Collector at the same chest
        pickUp(h, c, p); // then the companion moved on
        restored.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        restored.work.testRadius = 4;
        h.getLevel().addFreshEntity(restored);
        Vec3 start = restored.position();
        ItemEntity e = drop(h, new ItemStack(Items.COBBLESTONE, 6), new Vec3(6.5, 1.2, 6.5));
        Zombie z = zombie(h, new BlockPos(1, 1, 6));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(restored.stale(), "the restored creature is an old copy"))
                .thenIdle(160)
                .thenExecute(() -> {
                    try {
                        h.assertTrue(e.isAlive() && count(box, Items.COBBLESTONE) == 0, "an old copy collects nothing (" + restored.work.describe() + ")");
                        h.assertFalse(restored.work.hasJob(), "no job");
                        h.assertValueEqual(restored.work.status(h.getLevel()), CompanionRules.WorkStatus.SITTING, "it shows as sitting");
                        h.assertTrue(restored.position().distanceTo(start) < 1.0, "it sits still: moved " + restored.position().distanceTo(start));
                        restored.setRole(CompanionRules.Role.FIGHTER); // a Fighter would bite the zombie
                        restored.setTarget(z);
                        h.assertTrue(restored.getTarget() == null, "an old copy never takes a target");
                        h.assertFalse(restored.mayTarget(z), "never fights");
                    } finally {
                        restored.discard();
                        e.discard();
                        z.discard();
                    }
                })
                .thenSucceed();
    }
}
