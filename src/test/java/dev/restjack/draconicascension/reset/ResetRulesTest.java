package dev.restjack.draconicascension.reset;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #612: what the reset recipe keeps and when a Chrono Burst Module may come back, with no game. */
class ResetRulesTest {
    @Test
    void draconicDataGoes() {
        for (String p : new String[]{"module_entities", "config_properties", "provider_identity", "op_storage"})
            assertFalse(ResetRules.kept("draconicevolution", p), p);
        assertFalse(ResetRules.kept("draconicascension", "laser_drill_settings"));
        assertFalse(ResetRules.kept("draconicascension", "shield_op"));
        assertFalse(ResetRules.kept("brandonscore", "anything"));
        assertFalse(ResetRules.kept("codechickenlib", "anything"));
    }

    @Test
    void vanillaKeepsOnlyWhatThePlayerPaidForOrChose() {
        for (String p : new String[]{"damage", "enchantments", "repair_cost", "custom_name", "trim", "dyed_color", "unbreakable"})
            assertTrue(ResetRules.kept("minecraft", p), p + " stays (no free repair, nothing paid for is lost)");
        for (String p : new String[]{"attribute_modifiers", "tool", "custom_data", "lore", "max_damage"})
            assertFalse(ResetRules.kept("minecraft", p), p + " goes");
    }

    @Test
    void otherModsDataStays() {
        assertTrue(ResetRules.kept("ae2", "stored_energy"));
        assertTrue(ResetRules.kept("somemod", "contents"));
    }

    @Test
    void burstModuleOnlyWhenIdle() {
        assertTrue(ResetRules.burstFree(0, 0));
        assertFalse(ResetRules.burstFree(20, 0), "a burst running");
        assertFalse(ResetRules.burstFree(0, 100), "cooling down");
    }

    @Test
    void recipeFileAndMixinAreWired() throws Exception {
        String recipe = Files.readString(Path.of("src/main/resources/data/draconicascension/recipe/modular_reset.json"));
        assertTrue(recipe.contains("\"draconicascension:modular_reset\""));
        String mixins = Files.readString(Path.of("src/main/resources/draconicascension.mixins.json"));
        assertTrue(mixins.contains("CraftingMenuMixin"));
        String toml = Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(toml.contains("config=\"draconicascension.mixins.json\""));
    }
}
