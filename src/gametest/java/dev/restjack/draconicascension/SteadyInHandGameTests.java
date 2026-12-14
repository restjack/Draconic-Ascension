package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

/**
 * #508: every DA item that holds energy (or implements {@link SteadyInHand}) keeps still in the hand when only its data
 * changes: a charge, a mode, a counter. A slot change or a different item still plays the re-equip animation.
 */
final class SteadyInHandGameTests {
    private SteadyInHandGameTests() {}

    static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("steady_in_hand_every_energy_item", DAGameTests.AIR_5x4x5, 20, SteadyInHandGameTests::everyEnergyItem));
    }

    static void everyEnergyItem(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        int checked = 0;
        ItemStack other = new ItemStack(Items.STONE);
        for (var item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(DraconicAscension.MODID)) continue;
            ItemStack before = new ItemStack(item);
            var energy = EnergyUtils.getStorage(before);
            if (energy == null && !(item instanceof SteadyInHand)) continue;
            checked++;
            ItemStack after = before.copy();
            var afterEnergy = EnergyUtils.getStorage(after);
            if (afterEnergy != null) afterEnergy.receiveOP(1_000_000L, false); // a charge, as the Rift network gives
            CompoundTag tag = new CompoundTag();
            tag.putInt("steady_in_hand_probe", 1); // and some other data change, for items that hold no charge yet
            after.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            String name = id.getPath();
            if (item.shouldCauseReequipAnimation(before, after, false)) bad.add(name + " bobs on a data change");
            if (item.shouldCauseBlockBreakReset(before, after)) bad.add(name + " resets mining on a data change");
            if (!item.shouldCauseReequipAnimation(before, after, true)) bad.add(name + " ignores a slot change");
            if (!item.shouldCauseReequipAnimation(before, other, false)) bad.add(name + " ignores a different item");
        }
        helper.assertTrue(checked >= 10, "only " + checked + " DA energy items found");
        helper.assertTrue(bad.isEmpty(), "hand animation problems: " + bad);
        helper.succeed();
    }
}
