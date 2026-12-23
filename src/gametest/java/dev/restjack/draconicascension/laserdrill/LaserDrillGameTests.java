package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEModules;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #375 part 1: the Crystal Laser Drill's mining ({@link LaserDrillItem#drillTick}, what holding use runs every tick)
 * with a fake player on a stone floor. A Drake drill with a Draconium AOE module mines a 3x3 of stone in a wall: nothing
 * breaks before stone's time, then all nine at once for nine blocks of energy, and the cobblestone lands at the
 * player's feet. A cancelled break event (a claim) keeps the block and costs nothing. Looking down, the block under the
 * feet stays (keep floor). With no energy nothing breaks. Obsidian takes its long time. The OP store takes a charge and
 * gives none out.
 */
public final class LaserDrillGameTests {
    private LaserDrillGameTests() {}

    /** Players whose breaks a stand-in claim cancels. */
    private static final Set<UUID> CLAIMED = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> all = new java.util.ArrayList<>(partOne());
        all.addAll(LaserDrillModeGameTests.tests()); // part 2: modes and settings
        all.addAll(LaserModuleGameTests.tests()); // part 3: DA modules and the Rift Link
        all.addAll(LaserWorldGameTests.tests()); // part 3b: world modules, Tank Link, Ore Ping
        all.addAll(LaserFilterGameTests.tests()); // part 4: the Filter module
        all.addAll(LaserPowerGameTests.tests()); // #400: grids, switches, power
        all.addAll(LaserDrillLockGameTests.tests()); // #406: sneak to lock the dig
        all.addAll(LaserCreativeGameTests.tests()); // #401: the Creative Laser Drill
        all.addAll(LaserUndoGameTests.tests()); // #418: undo the last digs
        all.addAll(LaserRestoreGameTests.tests()); // #437: the Restore module
        all.addAll(LaserRestoreAreaGameTests.tests()); // #438: area restore
        all.addAll(LaserRestoreVaultGameTests.tests()); // #476: filler from the linked Rift Vault
        all.addAll(LaserLinkReasonGameTests.tests()); // #608: why drops fell back, a Drake drill and a Rift Vault
        all.addAll(LaserRestoreNetherGameTests.tests()); // #481: peaks, the Nether and the End
        all.addAll(LaserRestorePreviewGameTests.tests()); // #478: Restore's preview
        return all;
    }

    private static List<DAGameTests.Test> partOne() {
        return List.of(
                new DAGameTests.Test("laser_drill_mines_3x3", DAGameTests.AIR_9x5x9, 40, LaserDrillGameTests::mines3x3),
                new DAGameTests.Test("laser_drill_claim_cancel", DAGameTests.AIR_9x5x9, 40, LaserDrillGameTests::claimCancel),
                new DAGameTests.Test("laser_drill_keeps_floor", DAGameTests.AIR_9x5x9, 40, LaserDrillGameTests::keepsFloor),
                new DAGameTests.Test("laser_drill_no_power", DAGameTests.AIR_9x5x9, 40, LaserDrillGameTests::noPower),
                new DAGameTests.Test("laser_drill_obsidian_slow", DAGameTests.AIR_9x5x9, 40, LaserDrillGameTests::obsidianSlow),
                new DAGameTests.Test("laser_drill_charge_only", DAGameTests.AIR_5x4x5, 40, LaserDrillGameTests::chargeOnly),
                new DAGameTests.Test("laser_drill_hud_summary", DAGameTests.AIR_9x5x9, 20, LaserDrillGameTests::hudSummary));
    }

    /**
     * #402: the summary line (size, range, drops) goes out once when the drill comes into the hand, not again the same
     * tick, and what it says follows the settings; no "free in creative" anywhere.
     */
    static void hudSummary(GameTestHelper h) {
        ItemStack s = drill(2, 1_000_000, false);
        FakePlayer p = player(h, s);
        LaserDrills.State st = LaserDrills.of(p);
        LaserDrillItem.hud(h.getLevel(), p, s, 2);
        h.assertValueEqual(st.summaries, 1, "shown when the drill comes into the hand");
        LaserDrillItem.hud(h.getLevel(), p, s, 2);
        h.assertValueEqual(st.summaries, 1, "not again while it stays");
        LaserDrillItem.Summary before = LaserDrillItem.summary(h.getLevel(), s, 2);
        h.assertValueEqual(before.range(), LaserDrillMath.range(u(), 2, 0, 0), "full range");
        h.assertTrue(before.to().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().endsWith("bar.to_feet"), "drops: feet");
        LaserDrillNet.set(s, 2, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL); // #473: Range is retired; a mode change shows
        LaserDrillItem.Summary after = LaserDrillItem.summary(h.getLevel(), s, 2);
        h.assertValueEqual(after.range(), LaserDrillMath.range(u(), 2, 0, 0), "still the full range");
        h.assertTrue(!after.equals(before), "so it is shown again");
        h.succeed();
    }

    static LaserDrillMath.Tuning u() {
        return LaserDrillConfig.tuning();
    }

    /** A drill of {@code tier} holding {@code energy}, with a Draconium AOE module (3x3) when {@code aoe}. */
    static ItemStack drill(int tier, long energy, boolean aoe) {
        ItemStack s = new ItemStack(LaserDrills.ITEM_LIST.get(tier).get());
        if (aoe) install(s, DEModules.DRACONIUM_AOE.get());
        IOPStorage op = EnergyUtils.getStorage(s);
        op.modifyEnergyStored(energy - op.getOPStored());
        return s;
    }

    static void install(ItemStack stack, Module<?> module) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            ModuleEntity<?> e = module.createEntity();
            e.setPos(0, 0);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }

    /** A survival fake player standing at (4, 1, 1) on a stone floor, holding {@code stack}. */
    static FakePlayer player(GameTestHelper h, ItemStack stack) {
        for (int x = 2; x <= 6; x++) for (int z = 0; z <= 3; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-drill-" + id.toString().substring(0, 6)));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos abs = h.absolutePos(new BlockPos(4, 1, 1));
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p;
    }

    /** Turns the player to look at the middle of the block at relative {@code rel}. */
    static void aim(GameTestHelper h, FakePlayer p, BlockPos rel) {
        Vec3 d = Vec3.atCenterOf(h.absolutePos(rel)).subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        p.snapTo(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }

    /** A 3x3 wall of {@code block} at z 4, x 3 to 5, y 1 to 3; the player looks at its middle. */
    static void wall(GameTestHelper h, FakePlayer p, Block block) {
        for (int x = 3; x <= 5; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 4), block);
        aim(h, p, new BlockPos(4, 2, 4));
    }

    static int count(GameTestHelper h, Block block) {
        int n = 0;
        for (int x = 3; x <= 5; x++) for (int y = 1; y <= 3; y++) if (h.getBlockState(new BlockPos(x, y, 4)).is(block)) n++;
        return n;
    }

    static long energy(ItemStack s) {
        return EnergyUtils.getEnergyStored(s);
    }

    /** Stone's time (9 ticks at Drake): nothing before, then all nine at once, nine blocks of energy, drops at the feet. */
    static void mines3x3(GameTestHelper h) {
        long full = LaserDrillMath.capacity(u(), 0), cost = LaserDrillMath.cost(u(), 0, false);
        ItemStack stack = drill(0, full, true);
        FakePlayer p = player(h, stack);
        wall(h, p, Blocks.STONE);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0);
        for (int i = 1; i < ticks; i++) {
            LaserDrillItem.Tick t = LaserDrillItem.drillTick(p, stack);
            h.assertValueEqual(t.result(), LaserDrillItem.Result.WORKING, "working, tick " + i);
            h.assertValueEqual(t.broken(), 0, "nothing broken yet, tick " + i);
        }
        h.assertValueEqual(LaserDrills.of(p).working(), 9, "nine blocks in progress");
        h.assertValueEqual(count(h, Blocks.STONE), 9, "the wall is whole before stone's time");
        LaserDrillItem.Tick last = LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(last.broken(), 9, "all nine break together");
        h.assertValueEqual(count(h, Blocks.STONE), 0, "the wall is gone");
        h.assertValueEqual(energy(stack), full - 9 * cost, "nine blocks of energy");
        int cobble = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(1.5)))
            if (e.getItem().is(Items.COBBLESTONE)) cobble += e.getItem().getCount();
        h.assertValueEqual(cobble, 9, "nine cobblestone at the player's feet");
        h.succeed();
    }

    /** A stand-in claim: every break event of a player in {@link #CLAIMED} is cancelled (#417: shared with the Liquid Void test). */
    static synchronized void listenForClaims() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((BreakBlockEvent e) -> {
            if (e.getPlayer() != null && CLAIMED.contains(e.getPlayer().getUUID())) e.setCanceled(true);
        });
    }

    /** #417: {@code id} is inside the stand-in claim ({@code on}) or not. */
    public static void claimed(UUID id, boolean on) {
        listenForClaims();
        if (on) CLAIMED.add(id);
        else CLAIMED.remove(id);
    }

    /** A claim (any mod) cancels the break event: the block stays and the energy is not spent. */
    static void claimCancel(GameTestHelper h) {
        listenForClaims();
        long full = LaserDrillMath.capacity(u(), 0);
        ItemStack stack = drill(0, full, false);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
        aim(h, p, new BlockPos(4, 2, 4));
        CLAIMED.add(p.getUUID());
        try {
            int refused = 0;
            for (int i = 0; i < LaserDrillMath.breakTicks(u(), 0, 1.5F, 0); i++) refused += LaserDrillItem.drillTick(p, stack).refused();
            h.assertValueEqual(refused, 1, "the break was refused once");
            h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, 4));
            h.assertValueEqual(energy(stack), full, "a refused block costs nothing");
        } finally {
            CLAIMED.remove(p.getUUID());
        }
        h.succeed();
    }

    /** Looking straight down with a 3x3: the eight around go, the block under the feet stays. */
    static void keepsFloor(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        FakePlayer p = player(h, stack);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 90F);
        int broken = 0;
        for (int i = 0; i < LaserDrillMath.breakTicks(u(), 0, 1.5F, 0); i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertValueEqual(broken, 8, "the eight around the feet");
        h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 0, 1));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(3, 0, 0));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(5, 0, 2));
        h.succeed();
    }

    /** With no energy the drill refuses at once and nothing breaks, however long it is held. */
    static void noPower(GameTestHelper h) {
        ItemStack stack = drill(0, 0, true);
        FakePlayer p = player(h, stack);
        wall(h, p, Blocks.STONE);
        for (int i = 0; i < 20; i++)
            h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.NO_POWER, "no power, tick " + i);
        h.assertValueEqual(count(h, Blocks.STONE), 9, "the wall is whole");
        h.assertValueEqual(LaserDrills.of(p).working(), 0, "nothing in progress");
        h.succeed();
    }

    /** Obsidian takes its full time (15 s at Drake by default): still there one tick before, gone on the tick. */
    static void obsidianSlow(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
        aim(h, p, new BlockPos(4, 2, 4));
        int ticks = LaserDrillMath.breakTicks(u(), 0, 50F, 0);
        h.assertTrue(ticks > 100, "obsidian is slow");
        for (int i = 1; i < ticks; i++) LaserDrillItem.drillTick(p, stack);
        h.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(4, 2, 4));
        LaserDrillItem.Tick last = LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(last.broken(), 1, "broken on its tick");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 4));
        h.succeed();
    }

    /** The OP store takes a charge (as a Rift Charger gives it) and gives none out, so it is never a battery. */
    static void chargeOnly(GameTestHelper h) {
        ItemStack stack = drill(1, 0, false);
        IOPStorage op = EnergyUtils.getStorage(stack);
        h.assertValueEqual(op.getMaxOPStored(), LaserDrillMath.capacity(u(), 1), "Wyvern built-in energy");
        h.assertTrue(op.canReceive(), "takes a charge");
        h.assertValueEqual(op.receiveOP(1_000_000, false), Math.min(1_000_000L, LaserDrillMath.receive(u(), 1)), "at the fill rate");
        h.assertTrue(!op.canExtract(), "gives none out");
        h.assertValueEqual(EnergyUtils.getStorage(stack).extractOP(1_000, false), 0L, "nothing drained");
        h.succeed();
    }
}
