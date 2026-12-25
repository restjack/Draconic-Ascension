package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.count;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.wall;

/**
 * #375 part 2: the Laser Drill's modes and settings with a fake player (same set-up as {@link LaserDrillGameTests}).
 * Area one layer a swing (#473: a saved depth reads as 1); Ore only leaves the stone; Vein stops at the Drake limit; Tunnel digs a line one layer at a
 * time and leaves the block beside it; Floor off breaks the block underfoot; the wheel's settings are checked and kept
 * (Filter refused, Size only with an AOE module; #473 Range refused, the beam at its full reach); the low-energy warning comes once
 * the drill drops below 10%. #403: one break sound per dig (one per block with the config off, none muted); an old
 * drill's single Volume shows in both Break sounds and Laser hum; mute and unmute.
 */
public final class LaserDrillModeGameTests {
    private LaserDrillModeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_drill_area_depth", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::areaDepth),
                new DAGameTests.Test("laser_drill_old_depth_range", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::oldDepthAndRange),
                new DAGameTests.Test("laser_drill_ore_only", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::oreOnly),
                new DAGameTests.Test("laser_drill_vein", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::vein),
                new DAGameTests.Test("laser_drill_tunnel", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::tunnel),
                new DAGameTests.Test("laser_drill_tunnel_left_when_due", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::tunnelLeftWhenDue), // #679
                new DAGameTests.Test("laser_drill_tunnel_unloaded_chunk", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::tunnelUnloaded), // #679
                new DAGameTests.Test("laser_drill_floor_off", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::floorOff),
                new DAGameTests.Test("laser_drill_settings", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::settings),
                new DAGameTests.Test("laser_drill_low_warning", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::lowWarning),
                new DAGameTests.Test("laser_drill_one_break_sound", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::oneBreakSound),
                new DAGameTests.Test("laser_drill_old_volume", DAGameTests.AIR_9x5x9, 40, LaserDrillModeGameTests::oldVolume));
    }

    static void set(ItemStack stack, int key, int value) {
        if (!LaserDrillNet.set(stack, ((LaserDrillItem) stack.getItem()).tier, key, value)) throw new IllegalStateException("refused: " + key);
    }

    static int run(FakePlayer p, ItemStack stack, int ticks) {
        int broken = 0;
        for (int i = 0; i < ticks; i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        return broken;
    }

    /**
     * #473: Area digs one layer a swing, even on a drill saved two deep (the component set as an old save has it): the
     * 3x3 in front goes on stone's tick, the layer behind stays; holding on takes it with the next swing.
     */
    static void areaDepth(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        stack.set(LaserDrills.SETTINGS.get(), new LaserDrillMath.Settings(LaserDrillMath.AREA, 2, 16, 0, true, 100));
        h.assertValueEqual(LaserDrills.settings(stack).depth(), LaserDrillMath.DEPTH, "a saved depth 2 reads as 1");
        FakePlayer p = player(h, stack);
        for (int x = 3; x <= 5; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
        wall(h, p, Blocks.STONE);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0);
        h.assertValueEqual(run(p, stack, ticks), 9, "one layer of nine a swing");
        h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, 5));
        h.assertValueEqual(run(p, stack, 2 * ticks), 9, "holding on: the next layer");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 5));
        h.succeed();
    }

    /**
     * #473: a drill saved before the settings strip, with Depth 3 and Range 8, loads with one layer and the full reach;
     * every other saved setting (mode, length, floor, the sounds, Magnet, Chest, Light, Fill, Tank, mute) is kept.
     */
    static void oldDepthAndRange(GameTestHelper h) {
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putInt("mode", LaserDrillMath.ORE);
        old.putInt("depth", 3);
        old.putInt("length", 40);
        old.putInt("range", 8);
        old.putBoolean("keep_floor", false);
        old.putInt("volume", 30);
        old.putBoolean("magnet", false);
        old.putBoolean("chest", true);
        old.putBoolean("light", false);
        old.putInt("fill", 4);
        old.putInt("tank", LaserDrillMath.TANK_XP);
        old.putInt("hum", 70);
        old.putBoolean("muted", true);
        LaserDrillMath.Settings s = LaserDrills.SETTINGS_CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
        h.assertValueEqual(s, new LaserDrillMath.Settings(LaserDrillMath.ORE, 1, 40, 0, false, 30, false, true, false, 4, LaserDrillMath.TANK_XP, 70, true),
                "depth 1 and full range; the rest kept");
        // saved again, it stays readable by the same codec (the fields are still there)
        var again = LaserDrills.SETTINGS_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, s).getOrThrow();
        h.assertValueEqual(LaserDrills.SETTINGS_CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, again).getOrThrow(), s, "round trip");
        // a drill with that range digs at its full reach
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        stack.set(LaserDrills.SETTINGS.get(), new LaserDrillMath.Settings(LaserDrillMath.AREA, 3, 16, 4, true, 0));
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 8), Blocks.STONE);
        aim(h, p, new BlockPos(4, 2, 8));
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.WORKING, "a saved 4-block range: the full range reaches 7 away");
        h.succeed();
    }

    /** Ore only: in a 3x3 of stone with two iron ores, only the ores go (quietly: volume 0). */
    static void oreOnly(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.ORE);
        set(stack, LaserDrillMath.K_VOLUME, 0);
        FakePlayer p = player(h, stack);
        wall(h, p, Blocks.STONE);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.IRON_ORE);
        h.setBlock(new BlockPos(3, 1, 4), Blocks.IRON_ORE);
        int broken = run(p, stack, LaserDrillMath.breakTicks(u(), 0, 3F, 0));
        h.assertValueEqual(broken, 2, "the two ores");
        h.assertValueEqual(count(h, Blocks.STONE), 7, "the stone stays");
        h.assertValueEqual(count(h, Blocks.IRON_ORE), 0, "no ore left");
        h.succeed();
    }

    /** Vein: aimed at a body of 42 iron ores, a Drake drill takes its 16 at once; aimed at stone, nothing. */
    static void vein(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.VEIN);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 3), Blocks.STONE);
        aim(h, p, new BlockPos(4, 2, 3));
        h.assertValueEqual(run(p, stack, 30), 0, "stone is not a vein");
        h.setBlock(new BlockPos(4, 2, 3), Blocks.AIR);
        int ores = 0;
        for (int x = 1; x <= 7; x++)
            for (int y = 1; y <= 3; y++)
                for (int z = 4; z <= 5; z++) {
                    h.setBlock(new BlockPos(x, y, z), Blocks.IRON_ORE);
                    ores++;
                }
        aim(h, p, new BlockPos(4, 2, 4));
        int limit = LaserDrillMath.veinLimit(u(), 0);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 3F, 0);
        for (int i = 1; i < ticks; i++) LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(LaserDrills.of(p).working(), limit, "the vein's blocks crack together");
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).broken(), limit, "the Drake limit");
        int left = 0;
        for (int x = 1; x <= 7; x++) for (int y = 1; y <= 3; y++) for (int z = 4; z <= 5; z++) if (h.getBlockState(new BlockPos(x, y, z)).is(Blocks.IRON_ORE)) left++;
        h.assertValueEqual(left, ores - limit, "the rest of the body stays");
        h.succeed();
    }

    /** Tunnel 1x1: a line of 7 stone goes one layer at a time as the beam reaches each; the stone beside it stays. */
    static void tunnel(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL);
        set(stack, LaserDrillMath.K_LENGTH, 8); // #473: the Length tile (it was the Depth slice in Tunnel mode)
        h.assertValueEqual(LaserDrills.settings(stack).length(), 8, "length 8");
        FakePlayer p = player(h, stack);
        for (int z = 2; z <= 8; z++) h.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
        h.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 0F); // straight ahead at eye height (y 2)
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0), broken = 0;
        for (int i = 0; i < 7 * ticks; i++) { // exactly: past the line the beam would reach outside the test
            broken += LaserDrillItem.drillTick(p, stack).broken();
            h.assertTrue(LaserDrills.of(p).working() <= 1, "one layer at a time, tick " + i);
        }
        h.assertValueEqual(broken, 7, "the whole line");
        for (int z = 2; z <= 8; z++) h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, z));
        h.assertBlockPresent(Blocks.STONE, new BlockPos(5, 2, 3));
        h.succeed();
    }

    /**
     * #679: Tunnel counts the blocks left only when the bar is due: many drill ticks in one game tick count once, and the
     * number shown is kept (7 stone in the line).
     */
    static void tunnelLeftWhenDue(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL);
        set(stack, LaserDrillMath.K_LENGTH, 8);
        FakePlayer p = player(h, stack);
        for (int z = 2; z <= 8; z++) h.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 0F);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0);
        for (int i = 0; i < ticks - 1; i++) LaserDrillItem.drillTick(p, stack);
        LaserDrills.State s = LaserDrills.of(p);
        h.assertValueEqual(s.leftCounts, 1, "times the blocks left were counted in one game tick");
        h.assertValueEqual(s.left, 7, "blocks left on the bar");
        h.succeed();
    }

    /**
     * #679: a tunnel layer in a chunk that is not loaded is skipped when counting, and asking does not load the chunk;
     * in the test's own (loaded) area the count is as before.
     */
    static void tunnelUnloaded(GameTestHelper h) {
        var level = h.getLevel();
        LaserDrills.State s = new LaserDrills.State();
        BlockPos far = new BlockPos(29_000_000 - 64, 64, 29_000_000 - 64);
        h.assertFalse(level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk is already loaded");
        s.tunnelStart = far;
        s.tunnelFace = net.minecraft.core.Direction.NORTH;
        s.tunnelRadius = 1;
        s.tunnelLength = 16;
        h.assertValueEqual(LaserDrillItem.Aim.tunnelLeft(level, s, 0, (q, b) -> true), 0, "blocks counted in an unloaded chunk");
        h.assertFalse(level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "counting loaded the chunk");

        for (int z = 2; z <= 6; z++) h.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
        s.tunnelStart = h.absolutePos(new BlockPos(4, 2, 2));
        s.tunnelFace = net.minecraft.core.Direction.NORTH;
        s.tunnelRadius = 0;
        s.tunnelLength = 5;
        // a north face: the tunnel goes south (+z), along the line of stone
        h.assertValueEqual(LaserDrillItem.Aim.tunnelLeft(level, s, 0, (q, b) -> b.is(Blocks.STONE)), 5, "the stone in a loaded tunnel");
        h.assertValueEqual(LaserDrillItem.Aim.tunnelLeft(level, s, 2, (q, b) -> b.is(Blocks.STONE)), 3, "from layer 2 on");
        h.succeed();
    }

    /** Floor off: looking straight down with a 3x3, all nine go, the block underfoot too. */
    static void floorOff(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        set(stack, LaserDrillMath.K_FLOOR, 0);
        FakePlayer p = player(h, stack);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 90F);
        h.assertValueEqual(run(p, stack, LaserDrillMath.breakTicks(u(), 0, 1.5F, 0)), 9, "all nine");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 0, 1));
        h.succeed();
    }

    /** The wheel's settings as the server keeps them. */
    static void settings(GameTestHelper h) {
        ItemStack plain = drill(0, LaserDrillMath.capacity(u(), 0), false);
        h.assertTrue(!LaserDrillNet.set(plain, 0, LaserDrillMath.K_FILTER, 1), "no Filter module, no Filter switch");
        h.assertTrue(!LaserDrillNet.set(plain, 0, LaserDrillMath.K_SIZE, 1), "no AOE module, no size");
        h.assertValueEqual(LaserDrills.settings(plain), LaserDrillMath.Settings.DEFAULT, "a new drill has the defaults");

        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        set(stack, LaserDrillMath.K_SIZE, 0);
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            h.assertValueEqual(host.getInt(LaserDrillItem.SIZE_PROP).getValue(), 0, "the grid's Mining AOE follows the wheel");
        }
        // #473: Range is retired: the server refuses it and the beam keeps its full reach
        h.assertTrue(!LaserDrillNet.set(stack, 0, LaserDrillMath.K_RANGE, 4), "a Range change is refused");
        h.assertValueEqual(LaserDrills.settings(stack).range(), 0, "full range");
        set(stack, LaserDrillMath.K_LENGTH, 24);
        h.assertValueEqual(LaserDrills.settings(stack).depth(), LaserDrillMath.DEPTH, "the Length key never sets a depth");
        h.assertValueEqual(LaserDrills.settings(stack).length(), 24, "the tunnel length");
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 8), Blocks.STONE);
        aim(h, p, new BlockPos(4, 2, 8));
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.WORKING, "the full range reaches a wall 7 away");
        h.succeed();
    }

    /** The low-energy warning: not above 10%, then once when a block takes it below. */
    static void lowWarning(GameTestHelper h) {
        long full = LaserDrillMath.capacity(u(), 0), line = full * LaserDrillMath.LOW_PERCENT / 100;
        ItemStack stack = drill(0, line + LaserDrillMath.cost(u(), 0, false) / 2, false);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
        aim(h, p, new BlockPos(4, 2, 4));
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0);
        run(p, stack, ticks - 1);
        h.assertTrue(!LaserDrills.of(p).lowWarned, "above the line: no warning");
        h.assertValueEqual(run(p, stack, 1), 1, "the block breaks");
        h.assertTrue(LaserDrills.of(p).lowWarned, "below the line: warned");
        h.assertTrue(LaserDrills.of(p).lastLow != Long.MIN_VALUE, "the warning line went out");
        h.succeed();
    }

    /**
     * #403: a dig of 9 stone (3x3; #473 one layer a swing) plays one break sound for everyone near (one {@code playSound} with no
     * source player), 9 with the config set to one per block, none when muted; all 9 break each time.
     */
    static void oneBreakSound(GameTestHelper h) {
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0);
        int[] perDig = dig(h, true, false, ticks), perBlock = dig(h, false, false, ticks), muted = dig(h, true, true, ticks);
        h.assertValueEqual(perDig[0], 9, "one sound: all 9 break");
        h.assertValueEqual(perDig[1], 1, "one break sound for the dig");
        h.assertValueEqual(perBlock[0], 9, "per block: all 9 break");
        h.assertValueEqual(perBlock[1], 9, "config off: one sound per block");
        h.assertValueEqual(muted[0], 9, "muted: all 9 break");
        h.assertValueEqual(muted[1], 0, "muted: no break sound");
        h.succeed();
    }

    /** A fresh 3x3 of stone (one layer a swing) dug with the config and mute as given: {blocks broken, break sounds played}. */
    private static int[] dig(GameTestHelper h, boolean onePerDig, boolean mute, int ticks) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        if (mute) set(stack, LaserDrillMath.K_MUTE, 1);
        FakePlayer p = player(h, stack);
        LaserDrills.of(p).testOneBreakSound = onePerDig; // #484: this player's own switch, not the shared config
        for (int x = 3; x <= 5; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
        wall(h, p, Blocks.STONE);
        int broken = 0, sounds = 0;
        for (int i = 0; i < ticks; i++) {
            LaserDrillItem.Tick t = LaserDrillItem.drillTick(p, stack);
            broken += t.broken();
            sounds += t.sounds();
        }
        return new int[]{broken, sounds};
    }

    /**
     * #403: a drill saved before #403 (one "volume", no "hum") loads with that volume in both Break sounds and Laser
     * hum, not muted; mute keeps both levels and a level change unmutes; a saved drill keeps its own hum.
     */
    static void oldVolume(GameTestHelper h) {
        var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, h.getLevel().registryAccess());
        net.minecraft.nbt.CompoundTag tag = (net.minecraft.nbt.CompoundTag) ItemStack.CODEC.encodeStart(ops, drill(0, 0, false)).getOrThrow();
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putInt("mode", LaserDrillMath.TUNNEL);
        old.putInt("volume", 40);
        net.minecraft.nbt.CompoundTag components = tag.getCompoundOrEmpty("components");
        components.put(LaserDrills.SETTINGS.getId().toString(), old);
        tag.put("components", components);
        ItemStack loaded = ItemStack.CODEC.parse(ops, tag).getOrThrow();
        LaserDrillMath.Settings s = LaserDrills.settings(loaded);
        h.assertValueEqual(s.mode(), LaserDrillMath.TUNNEL, "the old mode loads");
        h.assertValueEqual(s.volume(), 40, "the old volume is the break sounds");
        h.assertValueEqual(s.hum(), 40, "and the laser hum");
        h.assertTrue(!s.muted(), "an old drill is not muted");

        set(loaded, LaserDrillMath.K_HUM, 70);
        set(loaded, LaserDrillMath.K_MUTE, 1);
        s = LaserDrills.settings(loaded);
        h.assertTrue(s.muted() && s.breakLevel() == 0 && s.humLevel() == 0, "muted: both silent");
        h.assertValueEqual(s.volume(), 40, "muting keeps the break sounds level");
        set(loaded, LaserDrillMath.K_MUTE, 0);
        h.assertValueEqual(LaserDrills.settings(loaded).humLevel(), 70, "unmuted: the hum is back at its level");
        set(loaded, LaserDrillMath.K_MUTE, 1);
        set(loaded, LaserDrillMath.K_VOLUME, 50);
        h.assertTrue(!LaserDrills.settings(loaded).muted(), "a level change unmutes");

        // saved again, the two levels stay apart
        net.minecraft.nbt.Tag again = ItemStack.CODEC.encodeStart(ops, loaded).getOrThrow();
        LaserDrillMath.Settings back = LaserDrills.settings(ItemStack.CODEC.parse(ops, again).getOrThrow());
        h.assertValueEqual(back.volume(), 50, "break sounds saved");
        h.assertValueEqual(back.hum(), 70, "laser hum saved");
        h.succeed();
    }
}
