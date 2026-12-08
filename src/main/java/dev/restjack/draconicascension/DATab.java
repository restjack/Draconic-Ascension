package dev.restjack.draconicascension;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Our own creative tab: every Draconic Ascension block and item, in registration order. Built from the item registry
 * when the tab opens, so new content shows up without being listed here. Old ids kept only for old saves
 * ({@link Migrations#hidden}) are left out.
 */
final class DATab {
    private DATab() {}

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DraconicAscension.MODID);

    static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.draconicascension"))
            .icon(DATab::icon)
            .displayItems((params, out) -> BuiltInRegistries.ITEM.forEach(item -> {
                var id = BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals(DraconicAscension.MODID) && !Migrations.hidden(id.getPath())) out.accept(item); // #129: no old ids
            }))
            .build());

    private static ItemStack icon() {
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaotic_rift_crystal");
        var item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? new ItemStack(Items.ENDER_EYE) : new ItemStack(item);
    }

    static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
