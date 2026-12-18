package dev.restjack.draconicascension;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.io.Reader;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #567: the Drake Quarry Controller takes a Drake Pickaxe while drakeGear is on; with drakeGear off a fallback recipe
 * (Diamond Pickaxe and one more Draconium Core) loads instead. Exactly one of the two is loaded, whichever way the
 * server's switch is set; the test reads the switch and changes no config.
 */
public final class QuarryRecipeGameTests {
    private QuarryRecipeGameTests() {}

    static final Identifier MAIN = Identifier.fromNamespaceAndPath(MODID, "crystal_quarry/drake_quarry_controller");
    static final Identifier BACKUP = Identifier.fromNamespaceAndPath(MODID, "crystal_quarry/drake_quarry_controller_without_drake_gear");

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("quarry_controller_recipe_one_of_two", DAGameTests.AIR_5x4x5, 20, QuarryRecipeGameTests::oneOfTwo));
    }

    private static boolean loaded(GameTestHelper h, Identifier id) {
        return h.getLevel().getServer().getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().identifier().equals(id));
    }

    /** The conditions of a recipe file as the server reads them. */
    private static List<ICondition> conditions(GameTestHelper h, Identifier id) {
        Identifier file = Identifier.fromNamespaceAndPath(id.getNamespace(), "recipe/" + id.getPath() + ".json");
        try (Reader in = h.getLevel().getServer().getResourceManager().getResourceOrThrow(file).openAsReader()) {
            var json = JsonParser.parseReader(in).getAsJsonObject().get("neoforge:conditions");
            return ICondition.LIST_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void oneOfTwo(GameTestHelper h) {
        boolean drakeGear = new Config.Condition("drakeGear").test(ICondition.IContext.EMPTY);
        boolean quarry = new Config.Condition("crystalQuarry").test(ICondition.IContext.EMPTY);
        h.assertTrue(quarry, "crystalQuarry is on in the test server");
        h.assertTrue(loaded(h, MAIN) == drakeGear, "Drake Pickaxe recipe loaded only with drakeGear on (drakeGear=" + drakeGear + ")");
        h.assertTrue(loaded(h, BACKUP) == !drakeGear, "fallback loaded only with drakeGear off (drakeGear=" + drakeGear + ")");
        // the other state, without touching the config: the fallback's extra condition is the negation of the main one's
        ICondition main = conditions(h, MAIN).getLast(), backup = conditions(h, BACKUP).getLast();
        h.assertTrue(main.equals(new Config.Condition("drakeGear")), "main recipe's last condition is drakeGear, got " + main);
        h.assertTrue(backup instanceof net.neoforged.neoforge.common.conditions.NotCondition n && n.value().equals(main),
                "fallback's last condition is not(drakeGear), got " + backup);
        h.succeed();
    }
}
