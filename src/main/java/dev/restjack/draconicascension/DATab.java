package dev.restjack.draconicascension;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Our own creative tabs (#379): Blocks (machines and other working blocks), Deco blocks and Items, each grouped and in
 * tier order ({@link TabOrder}, #137). Which tab shows an item is {@link TabOrder#tabsOf}. Built from the item registry
 * when a tab opens, so new content shows up without being listed here (an item no tab lists is in none, and
 * {@code TabOrderTest} and {@code CreativeTabGameTests} fail). Energy items that are {@link CreativeCharged.Full} also show a full copy (#505). Old ids kept only for old saves
 * ({@link Migrations#hidden}) are left out. The Blocks tab keeps the old single tab's id ({@code main}), so saved
 * references and other mods' lookups still find it.
 */
final class DATab {
    private DATab() {}

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DraconicAscension.MODID);

    /** Blocks: keeps the old tab id and lang key. */
    static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.draconicascension"))
            .icon(() -> icon("chaotic_rift_crystal"))
            .displayItems((params, out) -> fill(TabOrder.Tab.BLOCKS, out))
            .build());

    static final DeferredHolder<CreativeModeTab, CreativeModeTab> DECO_TAB = TABS.register("deco", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.draconicascension.deco"))
            .icon(() -> icon("chiseled_chaotic_stone"))
            .withTabsBefore(TAB.getKey())
            .displayItems((params, out) -> fill(TabOrder.Tab.DECO, out))
            .build());

    static final DeferredHolder<CreativeModeTab, CreativeModeTab> ITEMS_TAB = TABS.register("items", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.draconicascension.items"))
            .icon(() -> icon("chaotic_scythe"))
            .withTabsBefore(DECO_TAB.getKey())
            .displayItems((params, out) -> fill(TabOrder.Tab.ITEMS, out))
            .build());

    /** Every shown DA item of {@code tab}, in {@link TabOrder} order. */
    private static void fill(TabOrder.Tab tab, CreativeModeTab.Output out) {
        Map<String, Item> items = new LinkedHashMap<>(); // registration order, the tie-break inside a family
        BuiltInRegistries.ITEM.forEach(item -> {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals(DraconicAscension.MODID) && !Migrations.hidden(id.getPath()) // #129: no old ids
                    && TabOrder.inTab(tab, id.getPath())) items.put(id.getPath(), item);
        });
        for (String path : TabOrder.sort(List.copyOf(items.keySet())))
            CreativeCharged.stacks(dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn.tabStack(items.get(path))).forEach(out::accept); // #505: and full copies
    }

    private static ItemStack icon(String path) {
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(DraconicAscension.MODID, path);
        var item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? new ItemStack(Items.ENDER_EYE) : new ItemStack(item);
    }

    static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
