package dev.restjack.draconicascension.ward;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rift Magnet vs Ward Crystals and FTB claims (job 22, part C, run 3).
 * <p>
 * Each test stands in a 32 x 32 air box, which always holds one whole chunk ("chunk B") that no other test shares. The
 * magnet sits just outside chunk B ("chunk A"), with one control item next to it in chunk A and items plus an XP orb
 * 4 blocks away inside chunk B. The control item proves the magnet is running; then chunk B is checked.
 * <p>
 * FTB Chunks can't load here (FTB Library is not on Tower), so claims come from {@link WardFtb#claimOverride}, a test
 * hook that is null in play. Each claim this file adds is for its own chunk B only and expires with its test.
 */
public final class WardMagnetGameTests {
    private WardMagnetGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("magnet_foreign_ward_refuses", air, MAX_TICKS, h -> ward(h, false, true)),
                new DAGameTests.Test("magnet_own_ward_pulls", air, MAX_TICKS, h -> ward(h, true, true)),
                new DAGameTests.Test("magnet_unowned_skips_ward", air, MAX_TICKS, h -> ward(h, false, false)),
                new DAGameTests.Test("magnet_foreign_claim_refuses", air, MAX_TICKS, h -> claim(h, false)),
                new DAGameTests.Test("magnet_own_claim_pulls", air, MAX_TICKS, h -> claim(h, true)));
    }

    static final int MAX_TICKS = 300;
    /** Ticks chunk B is watched after the control item went: 4 pulls at the default 5-tick interval. */
    static final int WATCH = 20;

    // ------------------------------------------------------------------ claims for the tests (WardFtb.claimOverride)

    private record TestClaim(Level level, WardFtb.Claim claim, long until) {}

    private static final Map<Long, TestClaim> CLAIMS = new ConcurrentHashMap<>();

    static void addClaim(GameTestHelper h, int cx, int cz, UUID team) {
        ServerLevel level = h.getLevel();
        CLAIMS.put(ChunkPos.pack(cx, cz), new TestClaim(level, new WardFtb.Claim(team, "GameTest team"), level.getGameTime() + MAX_TICKS + 20));
        WardFtb.claimOverride = WardMagnetGameTests::lookup;
    }

    static void removeClaim(int cx, int cz) {
        CLAIMS.remove(ChunkPos.pack(cx, cz));
        if (CLAIMS.isEmpty()) WardFtb.claimOverride = null;
    }

    private static Optional<WardFtb.Claim> lookup(Level level, int cx, int cz) {
        TestClaim c = CLAIMS.get(ChunkPos.pack(cx, cz));
        return c != null && c.level() == level && level.getGameTime() <= c.until() ? Optional.of(c.claim()) : Optional.empty();
    }

    // ------------------------------------------------------------------ layout

    /** Absolute positions for one test: chunk B, the magnet in chunk A, the control item, chunk B's items, the ward. */
    record Layout(int cx, int cz, BlockPos magnet, BlockPos control, BlockPos item, BlockPos orb, BlockPos ward) {}

    static Layout layout(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int y = o.getY() + 1;
        int cx = Math.floorDiv(o.getX() + 15, 16), cz = Math.floorDiv(o.getZ() + 15, 16); // first whole chunk in the box
        int bx = cx * 16, bz = cz * 16;
        // the magnet sits in the column just west of chunk B, or just east when the box starts on a chunk edge
        boolean west = bx - 1 >= o.getX();
        int mx = west ? bx - 1 : bx + 16;
        int ix = west ? bx + 3 : bx + 12; // 4 blocks from the magnet, inside chunk B
        BlockPos magnet = new BlockPos(mx, y, bz + 8);
        Layout l = new Layout(cx, cz, magnet, new BlockPos(mx, y + 1, bz + 11), new BlockPos(ix, y + 1, bz + 8),
                new BlockPos(ix, y + 1, bz + 6), new BlockPos(bx + 8, y, bz + 2));
        h.assertTrue(chunkX(l.item()) == cx && chunkX(l.magnet()) != cx, "layout: item and magnet are not in different chunks");
        return l;
    }

    /**
     * Absolute to relative. Not {@code GameTestHelper.relativePos}: in 26.1 it turns a rotation of NONE into 180 degrees
     * (it inverts with {@code getRotated(CLOCKWISE_180)}), so it lands on the wrong block. These tests never rotate.
     */
    static BlockPos rel(GameTestHelper h, BlockPos abs) {
        h.assertTrue(h.getTestRotation() == net.minecraft.world.level.block.Rotation.NONE, "test is rotated");
        return abs.subtract(h.absolutePos(BlockPos.ZERO));
    }

    static int chunkX(BlockPos p) {
        return p.getX() >> 4;
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    /** Places a block item at an absolute position as {@code player} (so onTilePlaced records the owner). */
    static void place(GameTestHelper h, ServerPlayer player, ItemStack stack, BlockPos abs) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(player, stack, rel(h, abs).below(), Direction.UP);
    }

    static MagnetTile magnet(GameTestHelper h, Layout l, ServerPlayer owner) {
        BlockPos rel = rel(h, l.magnet());
        if (owner != null) place(h, owner, new ItemStack(Gadgets.MAGNETS.get(0).get()), l.magnet());
        else h.setBlock(rel, Gadgets.MAGNETS.get(0).get()); // no placer: an unowned magnet
        MagnetTile m = h.getBlockEntity(rel, MagnetTile.class);
        h.assertTrue(owner == null ? m.owner() == null : owner.getUUID().equals(m.owner()), "magnet owner is wrong: " + m.owner());
        m.energy.modifyEnergyStored(m.energy.getMaxOPStored() - m.energy.getOPStored());
        return m;
    }

    static ItemEntity item(GameTestHelper h, BlockPos abs, int count) {
        ItemEntity e = new ItemEntity(h.getLevel(), abs.getX() + 0.5, abs.getY() + 0.25, abs.getZ() + 0.5, new ItemStack(Items.COBBLESTONE, count), 0, 0, 0);
        e.setNoGravity(true);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    static ExperienceOrb orb(GameTestHelper h, BlockPos abs, int value) {
        ExperienceOrb o = new ExperienceOrb(h.getLevel(), abs.getX() + 0.5, abs.getY() + 0.25, abs.getZ() + 0.5, value);
        o.setNoGravity(true);
        o.setDeltaMovement(0, 0, 0);
        h.getLevel().addFreshEntity(o);
        return o;
    }

    static void gone(GameTestHelper h, Entity e, String what) {
        h.assertTrue(e.isRemoved(), what + " was not pulled yet");
    }

    static void stays(GameTestHelper h, Entity e, String what) {
        h.assertTrue(!e.isRemoved(), what + " was pulled, but the magnet should leave it");
    }

    /**
     * Runs the shared part once {@code ready} holds: spawns the control item (chunk A) and chunk B's item and XP orb,
     * waits for the control item to be pulled, then checks that chunk B is pulled ({@code pulled}) or left alone for
     * {@link #WATCH} ticks. {@code end} runs before success.
     */
    static void run(GameTestHelper h, MagnetTile m, Layout l, boolean pulled, Runnable ready, Runnable end) {
        ItemEntity[] control = new ItemEntity[1], inB = new ItemEntity[1];
        ExperienceOrb[] orbB = new ExperienceOrb[1];
        int[] xpBefore = new int[1];
        var seq = h.startSequence().thenWaitUntil(ready).thenExecute(() -> {
            control[0] = item(h, l.control(), 4);
            inB[0] = item(h, l.item(), 8);
            orbB[0] = orb(h, l.orb(), 7);
            xpBefore[0] = m.xp();
        }).thenWaitUntil(() -> h.assertTrue(control[0].isRemoved(), "control item (chunk A) was not pulled yet; magnet "
                + m.state() + ", " + m.energy.getOPStored() + " OP, " + m.usedSlots() + " slots used"));
        if (pulled) {
            seq = seq.thenWaitUntil(() -> {
                gone(h, inB[0], "item in chunk B");
                gone(h, orbB[0], "XP orb in chunk B");
                h.assertValueEqual(m.xp(), xpBefore[0] + 7, "magnet XP");
            });
        } else {
            seq = seq.thenExecuteFor(WATCH, () -> {
                stays(h, inB[0], "item in chunk B");
                stays(h, orbB[0], "XP orb in chunk B");
            }).thenExecute(() -> h.assertValueEqual(m.xp(), xpBefore[0], "magnet XP"));
        }
        seq.thenExecute(() -> h.assertTrue(m.usedSlots() > 0, "magnet buffer is empty after pulling the control item"))
                .thenExecute(end).thenSucceed();
    }

    // ------------------------------------------------------------------ tests

    /**
     * A powered Ward Crystal in chunk B. {@code ownWard}: the magnet's owner placed it (pulled); else another player did
     * (left alone). {@code ownedMagnet} false: the magnet has no owner, so it skips any warded chunk.
     */
    static void ward(GameTestHelper h, boolean ownWard, boolean ownedMagnet) {
        Layout l = layout(h);
        ServerPlayer magnetOwner = player(h);
        ServerPlayer wardOwner = ownWard ? magnetOwner : player(h);
        place(h, wardOwner, new ItemStack(WardCrystals.ITEM_LIST.get(0).get()), l.ward());
        WardCrystalTile w = h.getBlockEntity(rel(h, l.ward()), WardCrystalTile.class);
        h.assertTrue(wardOwner.getUUID().equals(w.owner()), "ward owner is not the placer");
        Runnable power = () -> w.modifyEnergyStored(w.getMaxEnergyStored() - w.getEnergyStored());
        power.run();
        h.onEachTick(power); // stays paid for the whole test
        MagnetTile m = magnet(h, l, ownedMagnet ? magnetOwner : null);
        // the ward joins WardIndex when its block entity loads (the tick after placing)
        run(h, m, l, ownWard && ownedMagnet, () -> {
            h.assertTrue(w.active(), "ward is not active");
            h.assertTrue(List.of(WardIndex.at(h.getLevel(), l.cx(), l.cz())).contains(w), "ward does not cover chunk B yet");
        }, () -> h.assertTrue(w.active(), "ward stopped during the test"));
    }

    /** Chunk B is claimed by the magnet owner's team ({@code own}: pulled) or by another team (left alone). */
    static void claim(GameTestHelper h, boolean own) {
        Layout l = layout(h);
        ServerPlayer owner = player(h);
        MagnetTile m = magnet(h, l, owner);
        UUID team = own ? WardFtb.teamOf(owner.getUUID()) : UUID.randomUUID();
        addClaim(h, l.cx(), l.cz(), team);
        h.assertTrue(WardFtb.claim(h.getLevel(), l.cx(), l.cz()).isPresent(), "test claim is not seen by WardFtb.claim");
        h.assertTrue(WardFtb.claim(h.getLevel(), l.cx() - 1, l.cz()).isEmpty() || CLAIMS.containsKey(ChunkPos.pack(l.cx() - 1, l.cz())),
                "test claim leaks into the next chunk");
        run(h, m, l, own, () -> {}, () -> removeClaim(l.cx(), l.cz()));
    }
}
