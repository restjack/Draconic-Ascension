package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.data.AOEData;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.energy;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;

/**
 * #401: the Creative Laser Drill. Every module kind is built in and reports as fitted and switchable; it uses no energy
 * (a drill with none mines); no recipe makes it; Fortune and Silk Touch are never on together; its grid can't change.
 */
public final class LaserCreativeGameTests {
    private LaserCreativeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_creative_every_module", DAGameTests.AIR_5x4x5, 20, LaserCreativeGameTests::everyModule),
                new DAGameTests.Test("laser_creative_no_energy", DAGameTests.AIR_9x5x9, 40, LaserCreativeGameTests::noEnergy),
                new DAGameTests.Test("laser_creative_no_recipe", DAGameTests.AIR_5x4x5, 20, LaserCreativeGameTests::noRecipe),
                new DAGameTests.Test("laser_creative_fortune_or_silk", DAGameTests.AIR_5x4x5, 20, LaserCreativeGameTests::fortuneOrSilk),
                new DAGameTests.Test("laser_creative_grid_fixed", DAGameTests.AIR_5x4x5, 20, LaserCreativeGameTests::gridFixed));
    }

    /** Every Laser kind and Draconic's four mining kinds. */
    static final Set<String> ALL = Set.of(LaserModules.RANGE, LaserModules.EFFICIENCY, LaserModules.FORTUNE, LaserModules.SILK, LaserModules.MAGNET,
            LaserModules.SMELT, LaserModules.XP, LaserModules.RIFT_LINK, LaserModules.LIGHT, LaserModules.FREEZE, LaserModules.FILL,
            LaserModules.PING, LaserModules.TANK_LINK, LaserModules.FILTER,
            LaserModules.AOE, LaserModules.SPEED, LaserModules.JUNK_FILTER, LaserModules.ENDER_COLLECTION);

    /** Every kind is in, at its best, on the module page and switchable; each switches off and on again. */
    static void everyModule(GameTestHelper h) {
        ItemStack plain = new ItemStack(LaserDrills.CREATIVE.get());
        h.assertTrue(LaserDrillBuiltIn.fill(plain), "a Creative drill without its modules (/give) gets them");
        h.assertTrue(!LaserDrillBuiltIn.fill(plain), "only once");
        h.assertTrue(!LaserDrillBuiltIn.fill(LaserDrillGameTests.drill(3, 0, false)), "never a Chaotic drill");
        ItemStack s = LaserDrillBuiltIn.stack();
        List<LaserModules.Kind> kinds = LaserModules.kinds(s);
        TreeSet<String> types = new TreeSet<>();
        for (LaserModules.Kind k : kinds) {
            types.add(k.type());
            h.assertTrue(k.switchable(), k.type() + " can be switched");
        }
        h.assertValueEqual(types, new TreeSet<>(ALL), "every kind on the module page");
        LaserModules.Fitted f = LaserModules.fitted(s);
        h.assertTrue(f.silk() && f.magnet() && f.smelt() && f.xp() && f.riftLink() && f.light() && f.freeze() && f.fill() && f.ping()
                && f.tankLink() && f.filter(), "every Laser kind fitted");
        h.assertValueEqual(f.fortune(), LaserDrillMath.MAX_FORTUNE, "Fortune III");
        h.assertValueEqual(f.efficiency(), LaserDrillMath.efficiencyPercent(LaserDrillMath.CHAOTIC), "Chaotic Efficiency");
        h.assertValueEqual(LaserDrillMath.range(u(), LaserDrillMath.CHAOTIC, 0, f.rangeBonus()), LaserDrillMath.MAX_RANGE, "64 blocks");
        try (ModuleHost host = DECapabilities.getHost(s)) {
            h.assertValueEqual(host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe() >= LaserDrillMath.maxRadius(u(), LaserDrillMath.CHAOTIC), true, "the widest area");
            h.assertValueEqual((int) host.getEntitiesByType(ModuleTypes.SPEED).count(), LaserDrillMath.CREATIVE_SPEED_MODULES, "full speed");
            for (String de : List.of(LaserModules.AOE, LaserModules.SPEED, LaserModules.JUNK_FILTER, LaserModules.ENDER_COLLECTION))
                h.assertTrue(host.getInstalledTypes().anyMatch(t -> t.getName().equals(de)), de + " fitted");
        }
        for (String k : ALL) {
            h.assertTrue(LaserModules.setOn(s, k, false), k + " switches off");
            h.assertTrue(!isOn(s, k), k + " reads off");
            h.assertTrue(LaserModules.setOn(s, k, true), k + " switches on");
            h.assertTrue(isOn(s, k), k + " reads on");
        }
        h.succeed();
    }

    private static boolean isOn(ItemStack s, String kind) {
        try (ModuleHost host = DECapabilities.getHost(s)) {
            return LaserModules.isOn(s, host, kind);
        }
    }

    /** A Creative drill with no energy at all mines in survival, stays at 0 and costs nothing a block. */
    static void noEnergy(GameTestHelper h) {
        ItemStack s = LaserDrillBuiltIn.stack();
        IOPStorage op = EnergyUtils.getStorage(s);
        op.modifyEnergyStored(-op.getOPStored());
        h.assertValueEqual(energy(s), 0L, "empty");
        LaserModules.setOn(s, LaserModules.AOE, false); // one block at a time, so each dig is the one test block
        FakePlayer p = player(h, s);
        mineOne(h, p, s, Blocks.STONE);
        mineOne(h, p, s, Blocks.DIAMOND_ORE);
        h.assertValueEqual(energy(s), 0L, "still empty: nothing was used");
        h.assertValueEqual(LaserModules.perBlock(s, LaserDrillMath.CHAOTIC, false, null), 0L, "0 a block, in survival too");
        h.assertTrue(!s.getItem().isBarVisible(s), "no energy bar");
        h.succeed();
    }

    /** No recipe on the server makes it (each recipe written out by its own codec; its id too). */
    static void noRecipe(GameTestHelper h) {
        String id = "draconicascension:creative_laser_drill";
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<String> makers = new ArrayList<>();
        int read = 0;
        for (RecipeHolder<?> holder : h.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (holder.id().identifier().toString().contains("creative_laser_drill")) makers.add(holder.id().identifier().toString());
            JsonElement json;
            try {
                json = Recipe.CODEC.encodeStart(ops, holder.value()).result().orElse(null);
            } catch (RuntimeException e) {
                json = null; // a codec that can't write this recipe: its id was checked
            }
            if (json == null) continue;
            read++;
            if (json.toString().contains(id)) makers.add(holder.id().identifier().toString());
        }
        h.assertTrue(read > 0, "recipes were read");
        h.assertTrue(makers.isEmpty(), "recipes naming the Creative drill: " + makers);
        h.succeed();
    }

    /** Fortune on at first; Silk Touch on turns Fortune off and back; the loot gets only the one that is on. */
    static void fortuneOrSilk(GameTestHelper h) {
        ItemStack s = LaserDrillBuiltIn.stack();
        LaserModules.Fitted a = LaserModules.active(s);
        h.assertTrue(a.fortune() == 3 && !a.silk(), "a new drill: Fortune III, Silk Touch off");
        h.assertTrue(isOn(s, LaserModules.FORTUNE) && !isOn(s, LaserModules.SILK), "the page agrees");
        h.assertTrue(LaserModules.setOn(s, LaserModules.SILK, true), "Silk Touch on");
        a = LaserModules.active(s);
        h.assertTrue(a.silk() && a.fortune() == 0, "Silk Touch on: Fortune off");
        h.assertTrue(!isOn(s, LaserModules.FORTUNE) && isOn(s, LaserModules.SILK), "the page agrees");
        h.assertTrue(LaserModules.setOn(s, LaserModules.FORTUNE, true), "Fortune on again");
        a = LaserModules.active(s);
        h.assertTrue(a.fortune() == 3 && !a.silk(), "Fortune on: Silk Touch off");
        LaserModules.setOn(s, LaserModules.FORTUNE, false);
        a = LaserModules.active(s);
        h.assertTrue(a.fortune() == 0 && !a.silk(), "both may be off");
        h.succeed();
    }

    /** Nothing can be put in or taken out of its grid. */
    static void gridFixed(GameTestHelper h) {
        ItemStack s = LaserDrillBuiltIn.stack();
        try (ModuleHost host = DECapabilities.getHost(s)) {
            ModuleEntity<?> any = host.getModuleEntities().getFirst();
            List<net.minecraft.network.chat.Component> why = new ArrayList<>();
            h.assertTrue(!host.checkRemoveModule(any, why) && !why.isEmpty(), "a built-in module can't come out, and says why");
            h.assertTrue(!host.isModuleSupported(com.brandon3055.draconicevolution.init.DEModules.CHAOTIC_ENERGY.get().createEntity()), "nothing goes in");
            h.assertValueEqual(host.getGridWidth(), LaserDrillMath.CREATIVE_GRID, "its grid");
        }
        h.succeed();
    }
}
