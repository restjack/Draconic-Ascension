package dev.restjack.draconicascension.scythe;

import com.brandon3055.draconicevolution.api.modules.data.ModuleData;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleContext;
import net.minecraft.network.chat.Component;

import java.util.Map;

/** Data of a Looting module: the Looting level it gives a scythe. Only one fits a scythe; combined, the higher counts. */
public record LootingData(int level) implements ModuleData<LootingData> {

    @Override
    public LootingData combine(LootingData other) {
        return new LootingData(Math.max(level, other.level));
    }

    @Override
    public void addInformation(Map<Component, Component> map, ModuleContext context, boolean stack) {
        map.put(Component.translatable("enchantment.minecraft.looting"), Component.translatable("enchantment.level." + level));
    }
}
