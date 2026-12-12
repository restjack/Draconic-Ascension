package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.InstallResult;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEModules;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.soulbound.Soulbound;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.count;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.energy;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.wall;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.drillWith;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.module;

/**
 * #400: bigger grids, on / off for every module, power for active modules. An old drill (modules up to the old grid's
 * corner) keeps every module at the new size through a save; Energy Link fits beside an AOE at Draconic; Drake Range
 * and Efficiency work; a module switched off does nothing and costs nothing (Range, AOE, Speed), and on it adds its
 * share to every block; Magnet's page switch is the Magnet slice; Energy Link's is Draconic's own setting; Soulbound off
 * lets the drill drop; the switches survive a save.
 */
public final class LaserPowerGameTests {
    private LaserPowerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_grid_old_drill", DAGameTests.AIR_5x4x5, 20, LaserPowerGameTests::oldDrill),
                new DAGameTests.Test("laser_grid_energy_link", DAGameTests.AIR_5x4x5, 20, LaserPowerGameTests::energyLinkFits),
                new DAGameTests.Test("laser_module_drake_range_efficiency", DAGameTests.AIR_32x4x32, 40, LaserPowerGameTests::drakeModules),
                new DAGameTests.Test("laser_switch_range_off", DAGameTests.AIR_32x4x32, 40, LaserPowerGameTests::rangeOff),
                new DAGameTests.Test("laser_switch_aoe_off", DAGameTests.AIR_9x5x9, 40, LaserPowerGameTests::aoeOff),
                new DAGameTests.Test("laser_switch_speed_off", DAGameTests.AIR_9x5x9, 40, LaserPowerGameTests::speedOff),
                new DAGameTests.Test("laser_power_active_cost", DAGameTests.AIR_9x5x9, 40, LaserPowerGameTests::activeCost),
                new DAGameTests.Test("laser_switch_kept", DAGameTests.AIR_5x4x5, 20, LaserPowerGameTests::switchesKept));
    }

    static void installAt(ItemStack stack, Module<?> module, int x, int y) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            ModuleEntity<?> e = module.createEntity();
            e.setPos(x, y);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }

    /** The stack as a world saves and loads it (the item codec, as in a chest or the player's inventory). */
    static ItemStack saveAndLoad(GameTestHelper h, ItemStack stack) {
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag tag = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        return ItemStack.CODEC.parse(ops, tag).getOrThrow();
    }

    /** "x,y type" of every module, sorted. */
    static List<String> layout(ItemStack stack) {
        List<String> out = new ArrayList<>();
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            for (ModuleEntity<?> e : host.getModuleEntities()) out.add(e.getGridX() + "," + e.getGridY() + " " + e.getModule().getType().getName());
        }
        out.sort(String::compareTo);
        return out;
    }

    static int[] size(ItemStack stack) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            return new int[]{host.getGridWidth(), host.getGridHeight()};
        }
    }

    /**
     * Each tier: modules laid out on the old grid (2x2 to 5x5) up to its far corner. Draconic saves only the cells, never
     * the grid size, so the saved drill loads at the new size with every module where it was, and a module in a new
     * cell (the new far corner) is kept too.
     */
    static void oldDrill(GameTestHelper h) {
        int[] old = {2, 3, 4, 5};
        for (int t = 0; t < 4; t++) {
            ItemStack s = drill(t, 0, false);
            int o = old[t];
            installAt(s, DEModules.DRACONIUM_SPEED.get(), 0, 0);
            installAt(s, module("drake_laser_magnet"), o - 1, 0);
            installAt(s, module("drake_laser_xp"), 0, o - 1);
            installAt(s, module("drake_laser_silk"), o - 1, o - 1);
            if (t == 3) installAt(s, DEModules.DRACONIUM_AOE.get(), 1, 1); // the old Chaotic 5x5: AOE in the middle
            List<String> before = layout(s);
            ItemStack loaded = saveAndLoad(h, s);
            h.assertValueEqual(layout(loaded), before, "tier " + t + ": every module where it was");
            int g = LaserDrillMath.GRID[t];
            h.assertValueEqual(size(loaded)[0], g, "tier " + t + ": the new width");
            h.assertValueEqual(size(loaded)[1], g, "tier " + t + ": the new height");
            installAt(loaded, module("drake_laser_light"), g - 1, g - 1);
            h.assertTrue(layout(saveAndLoad(h, loaded)).contains((g - 1) + "," + (g - 1) + " laser_light"), "tier " + t + ": a module in a new cell is kept");
            h.assertTrue(LaserModules.fitted(loaded).magnet() && LaserModules.fitted(loaded).silk(), "tier " + t + ": the old modules still work");
        }
        h.succeed();
    }

    /** Draconic's Energy Link (4x4) is allowed, and fits beside a 3x3 AOE on a Draconic (7x7) and Chaotic (8x8) drill. */
    static void energyLinkFits(GameTestHelper h) {
        for (int t = 2; t <= 3; t++) {
            ItemStack s = drill(t, 0, false);
            Module<?> link = (t == 2 ? DEModules.DRACONIC_ENERGY_LINK : DEModules.CHAOTIC_ENERGY_LINK).get();
            try (ModuleHost host = DECapabilities.getHost(s)) {
                h.assertTrue(host.isModuleSupported(link.createEntity()), "tier " + t + ": the drill takes an Energy Link");
                h.assertValueEqual(ModuleHost.checkAddModule(host, link).resultType, InstallResult.InstallResultType.YES, "tier " + t + ": install check");
                int g = host.getGridWidth();
                h.assertTrue(3 + link.getType().getDefaultWidth() <= g, "tier " + t + ": AOE 3 + Link 4 fit side by side in " + g);
            }
            installAt(s, DEModules.DRACONIUM_AOE.get(), 0, 0);
            installAt(s, link, 3, 3);
            h.assertTrue(layout(saveAndLoad(h, s)).contains("3,3 energy_link"), "tier " + t + ": the Link is kept");
        }
        h.succeed();
    }

    /** Drake Range: a Drake drill reaches 12 + 2 blocks. Drake Efficiency: 8% less a block (552 of 600). */
    static void drakeModules(GameTestHelper h) {
        BlockPos wall = new BlockPos(4, 2, 14); // 13.5 blocks from the eye: past 12, inside 14
        h.setBlock(wall, Blocks.STONE);
        ItemStack plain = drillWith(0);
        FakePlayer p = player(h, plain);
        aim(h, p, wall);
        h.assertValueEqual(LaserDrillItem.drillTick(p, plain).result(), LaserDrillItem.Result.MISS, "12 blocks don't reach");
        ItemStack ranged = drillWith(0, "drake_laser_range");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ranged);
        h.assertValueEqual(LaserDrillItem.drillTick(p, ranged).result(), LaserDrillItem.Result.WORKING, "14 blocks reach");
        h.setBlock(wall, Blocks.AIR);
        ItemStack eff = drillWith(0, "drake_laser_efficiency");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, eff);
        long before = energy(eff);
        mineOne(h, p, eff, Blocks.STONE);
        h.assertValueEqual(before - energy(eff), LaserDrillMath.cost(u(), 0, false) * 92 / 100, "8% less energy");
        h.succeed();
    }

    /** Range switched off: the Wyvern drill reaches only its own 16 blocks again; on, 20. */
    static void rangeOff(GameTestHelper h) {
        BlockPos wall = new BlockPos(4, 2, 21);
        h.setBlock(wall, Blocks.STONE);
        ItemStack stack = drillWith(1, "wyvern_laser_range");
        FakePlayer p = player(h, stack);
        aim(h, p, wall);
        h.assertTrue(LaserModules.setOn(stack, LaserModules.RANGE, false), "Range switched off");
        h.assertTrue(!LaserModules.isOn(stack, null, LaserModules.RANGE), "reads off");
        h.assertValueEqual(LaserModules.active(stack).rangeBonus(), 0, "no bonus while off");
        h.assertValueEqual(LaserModules.fitted(stack).rangeBonus(), 4, "still fitted");
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.MISS, "off: 16 blocks don't reach");
        LaserModules.setOn(stack, LaserModules.RANGE, true);
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.WORKING, "on: 20 blocks reach");
        h.succeed();
    }

    /** AOE switched off: a 3x3 wall loses only the middle block, for one block's energy. */
    static void aoeOff(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        FakePlayer p = player(h, stack);
        wall(h, p, Blocks.STONE);
        h.assertTrue(LaserModules.setOn(stack, LaserModules.AOE, false), "AOE switched off");
        long before = energy(stack);
        int broken = 0;
        for (int i = 0; i < 60; i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertValueEqual(broken, 1, "only the block aimed at");
        h.assertValueEqual(count(h, Blocks.STONE), 8, "the rest of the wall stays");
        h.assertValueEqual(before - energy(stack), LaserDrillMath.cost(u(), 0, false), "one block's energy, nothing for the AOE");
        h.succeed();
    }

    /** Speed switched off: stone takes the tier's own time again, and the Speed module's +10% is not paid. */
    static void speedOff(GameTestHelper h) {
        ItemStack fast = drill(0, LaserDrillMath.capacity(u(), 0), false);
        install(fast, DEModules.CHAOTIC_SPEED.get());
        FakePlayer p = player(h, fast);
        long base = LaserDrillMath.cost(u(), 0, false);
        h.assertValueEqual(LaserModules.perBlock(fast, 0, false, null), LaserDrillMath.perBlock(base, 10, 0), "on: +10% a block");
        int onTicks = ticksToBreak(h, p, fast);
        LaserModules.setOn(fast, LaserModules.SPEED, false);
        h.assertValueEqual(LaserModules.perBlock(fast, 0, false, null), base, "off: the base");
        int offTicks = ticksToBreak(h, p, fast);
        h.assertValueEqual(offTicks, LaserDrillMath.breakTicks(u(), 0, 1.5F, 0), "off: no speed bonus");
        h.assertTrue(onTicks < offTicks, "on was faster (" + onTicks + " < " + offTicks + ")");
        h.succeed();
    }

    static int ticksToBreak(GameTestHelper h, FakePlayer p, ItemStack stack) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, Blocks.STONE);
        aim(h, p, at);
        for (int i = 1; i <= 400; i++) if (LaserDrillItem.drillTick(p, stack).broken() > 0) return i;
        throw new IllegalStateException("never broke");
    }

    /**
     * Active modules add to every block: a Wyvern drill with Fortune I (+10%) and Magnet (+5%) pays 115% of 900, with
     * Wyvern Efficiency (-15%) last: 900 x 1.15 x 0.85 = 880. With both switched off (Magnet on its own slice) only
     * Efficiency is left.
     */
    static void activeCost(GameTestHelper h) {
        ItemStack stack = drillWith(1, "wyvern_laser_fortune", "drake_laser_magnet", "wyvern_laser_efficiency");
        FakePlayer p = player(h, stack);
        long before = energy(stack);
        mineOne(h, p, stack, Blocks.STONE);
        LaserDrillMath.ModuleCosts c = LaserDrillConfig.moduleCosts();
        long base = LaserDrillMath.cost(u(), 1, false);
        h.assertValueEqual(before - energy(stack), LaserDrillMath.perBlock(base, c.fortune()[1] + c.magnet(), 15), "base x 1.15 x 0.85");
        h.assertValueEqual(LaserDrillMath.perBlock(900, 15, 15), 880L, "900 at the defaults: 880");
        LaserModules.setOn(stack, LaserModules.FORTUNE, false);
        LaserModules.setOn(stack, LaserModules.MAGNET, false);
        h.assertTrue(!LaserDrills.settings(stack).magnet(), "Magnet's page switch is the Magnet slice");
        before = energy(stack);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(before - energy(stack), LaserDrillMath.perBlock(base, 0, 15), "only Efficiency: the base less 15%");
        h.succeed();
    }

    /**
     * The switches are kept on the drill through a save; Energy Link's is Draconic's own enabled setting; Soulbound off
     * lets the drill drop; a kind that can't be switched (Energy) or isn't fitted is refused.
     */
    static void switchesKept(GameTestHelper h) {
        ItemStack s = drill(3, 0, true);
        install(s, DEModules.CHAOTIC_ENERGY_LINK.get());
        install(s, DEModules.CHAOTIC_ENERGY.get());
        install(s, Soulbound.MODULE.get());
        install(s, module("chaotic_laser_range"));
        h.assertTrue(Soulbound.isSoulbound(s), "Soulbound on");
        h.assertTrue(LaserModules.setOn(s, LaserModules.ENERGY_LINK, false), "Energy Link off");
        h.assertTrue(LaserModules.setOn(s, LaserModules.SOULBOUND, false), "Soulbound off");
        h.assertTrue(LaserModules.setOn(s, LaserModules.RANGE, false), "Range off");
        h.assertTrue(!LaserModules.setOn(s, "energy_storage", false), "Energy can't be switched");
        h.assertTrue(!LaserModules.setOn(s, LaserModules.SMELT, false), "a kind not fitted is refused");
        ItemStack loaded = saveAndLoad(h, s);
        try (ModuleHost host = DECapabilities.getHost(loaded)) {
            var b = LaserModules.energyLinkSwitch(host);
            h.assertTrue(b != null && !b.getValue(), "Draconic's own Energy Link setting is off");
            h.assertTrue(!LaserModules.isOn(loaded, host, LaserModules.ENERGY_LINK), "reads off");
        }
        h.assertTrue(!Soulbound.isSoulbound(loaded), "Soulbound off: the drill drops");
        h.assertValueEqual(LaserModules.active(loaded).rangeBonus(), 0, "Range still off after the save");
        h.assertValueEqual(LaserModules.off(loaded), java.util.Set.of(LaserModules.RANGE, LaserModules.SOULBOUND), "the off list");
        List<LaserModules.Kind> kinds = LaserModules.kinds(loaded);
        h.assertValueEqual(kinds.getFirst().type(), LaserModules.RANGE, "Laser modules first on the page");
        h.assertTrue(kinds.stream().anyMatch(k -> k.type().equals("energy_storage") && !k.switchable() && k.on()), "Energy shows as always on");
        LaserModules.setOn(loaded, LaserModules.RANGE, true);
        LaserModules.setOn(loaded, LaserModules.SOULBOUND, true);
        h.assertTrue(!loaded.has(LaserDrills.OFF.get()), "all on again: no off list left");
        h.succeed();
    }
}
