package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** H1: only DA's own recipes may take Chaos Seeds or make Chaos Essence. */
class ChaosRecipeFilterTest {
    private static JsonElement json(String s) {
        return JsonParser.parseString(s.replace('\'', '"'));
    }

    @Test
    void mysticalAutomationFarmerRecipeIsRemoved() {
        JsonElement farmer = json("{'type':'mysticalautomation:farmer','input':{'item':'mysticalagriculture:chaos_seeds'},"
                + "'soil':{'tag':'mysticalagriculture:crux'},'output':{'id':'mysticalagriculture:chaos_essence','count':1},"
                + "'secondary_output':{'id':'mysticalagriculture:fertilized_essence'}}");
        assertTrue(ChaosRecipeFilter.shouldRemove("mysticalautomation:farmer/chaos", "mysticalautomation:farmer", farmer));
        // Seeds alone (output under an unknown key) are enough.
        JsonElement odd = json("{'seed':['mysticalagriculture:chaos_seeds'],'product':{'id':'mysticalagriculture:chaos_essence'}}");
        assertTrue(ChaosRecipeFilter.shouldRemove("mysticalautomation:farmer/dynamic_chaos", "mysticalautomation:farmer", odd));
    }

    @Test
    void foreignAgriTechCropIsRemoved() {
        JsonElement crop = json("{'type':'agritechevolved:crop','seed':'mysticalagriculture:chaos_seeds',"
                + "'soils':['mysticalagriculture:insanium_farmland'],"
                + "'drops':[{'item':'mysticalagriculture:chaos_essence','min':1,'max':2,'chance':1.0}]}");
        assertTrue(ChaosRecipeFilter.shouldRemove("agritechevolved:crops/mysticalagriculture/chaos", "agritechevolved:crop", crop));
    }

    @Test
    void essenceAsAnOutputAloneIsRemoved() {
        JsonElement r = json("{'type':'somemod:press','ingredient':'minecraft:dirt','results':[{'id':'mysticalagriculture:chaos_essence'}]}");
        assertTrue(ChaosRecipeFilter.shouldRemove("somemod:press/chaos", "somemod:press", r));
    }

    @Test
    void ourPlanterRecipeIsKept() {
        JsonElement planter = json("{'type':'agritechevolved:crop','seed':'mysticalagriculture:chaos_seeds',"
                + "'soils':['draconicascension:chaos_crux'],"
                + "'drops':[{'item':'mysticalagriculture:chaos_essence','min':9,'max':9,'chance':1.0}]}");
        assertFalse(ChaosRecipeFilter.shouldRemove("draconicascension:chaos_crop/planter_chaos_seeds", "agritechevolved:crop", planter));
    }

    @Test
    void foreignRecipeUsingEssenceAsInputIsKept() {
        JsonElement r = json("{'type':'minecraft:crafting_shapeless','category':'misc',"
                + "'ingredients':['mysticalagriculture:chaos_essence','minecraft:stick'],"
                + "'result':{'id':'somemod:chaos_rod','count':1}}");
        assertFalse(ChaosRecipeFilter.shouldRemove("somemod:chaos_rod", "minecraft:crafting", r));
        JsonElement other = json("{'type':'mysticalautomation:farmer','input':{'item':'mysticalagriculture:iron_seeds'},"
                + "'output':{'id':'mysticalagriculture:iron_essence'}}");
        assertFalse(ChaosRecipeFilter.shouldRemove("mysticalautomation:farmer/iron", "mysticalautomation:farmer", other));
    }

    @Test
    void unreadableRecipesAreJudgedByTypeAndId() {
        assertTrue(ChaosRecipeFilter.shouldRemove("mysticalautomation:farmer/chaos", "mysticalautomation:farmer", null));
        assertFalse(ChaosRecipeFilter.shouldRemove("mysticalautomation:farmer/iron", "mysticalautomation:farmer", null));
        assertFalse(ChaosRecipeFilter.shouldRemove("somemod:chaos_thing", "somemod:press", null));
        assertFalse(ChaosRecipeFilter.shouldRemove("draconicascension:chaos_crop/x", "mysticalautomation:farmer", null));
    }
}
