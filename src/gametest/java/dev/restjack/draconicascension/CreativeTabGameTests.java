package dev.restjack.draconicascension;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BlockItem;

import java.util.ArrayList;
import java.util.List;

/** #379: every registered DA item is in exactly one of the three creative tabs, and the Blocks tab keeps the old id. */
final class CreativeTabGameTests {
    private CreativeTabGameTests() {}

    static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("creative_tabs_every_item_once", DAGameTests.AIR_5x4x5, 20, CreativeTabGameTests::everyItemOnce));
    }

    static void everyItemOnce(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        int shown = 0;
        for (var item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(DraconicAscension.MODID) || Migrations.hidden(id.getPath())) continue;
            shown++;
            var tabs = TabOrder.tabsOf(id.getPath());
            if (tabs.size() != 1) bad.add(id.getPath() + " in " + tabs);
            else if ((item instanceof BlockItem) == (tabs.getFirst() == TabOrder.Tab.ITEMS)) bad.add(id.getPath() + " wrong kind for " + tabs.getFirst());
        }
        helper.assertTrue(shown > 100, "only " + shown + " DA items found");
        helper.assertTrue(bad.isEmpty(), "creative tab problems: " + bad);
        helper.assertTrue(DATab.TAB.getId().getPath().equals("main"), "the Blocks tab must keep the old id main");
        helper.assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.getValue(DATab.DECO_TAB.getId()) != null, "Deco blocks tab not registered");
        helper.assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.getValue(DATab.ITEMS_TAB.getId()) != null, "Items tab not registered");
        helper.succeed();
    }
}
