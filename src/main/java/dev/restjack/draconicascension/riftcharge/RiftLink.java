package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.data.NoData;
import com.brandon3055.draconicevolution.api.modules.items.ModuleItem;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleImpl;
import com.brandon3055.draconicevolution.api.modules.types.ModuleTypeImpl;
import com.brandon3055.draconicevolution.init.DEModules;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift Link: RETIRED. It was a chestpiece module that charged its wearer from a Rift channel; the Link Card took over.
 * The module and its items stay registered (no recipe, not in the creative tab, tooltip says to take it out) so
 * chestpieces that already hold one still load. It does nothing.
 */
public final class RiftLink {
    private RiftLink() {}

    // Built on first use, not at class load: ModuleTypeImpl needs Draconic's module registry, which only exists after
    // NewRegistryEvent (building it during mod construction crashed the game on start).
    private static ModuleType<NoData> type;

    public static synchronized ModuleType<NoData> type() {
        if (type == null) type = new ModuleTypeImpl<NoData>("rift_link", 2, 2, ModuleCategory.CHESTPIECE).setMaxInstallable(1);
        return type;
    }

    private static final DeferredRegister<Module<?>> MODULES = DeferredRegister.create(DEModules.MODULE_KEY, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    /** The saved ids (not ChargeLogic.TIER_NAMES, which gained Basic). */
    private static final String[] NAMES = {"wyvern", "draconic", "chaotic"};
    private static final TechLevel[] LEVELS = {TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    public static final List<DeferredHolder<Item, ModuleItem<?>>> ITEM_LIST = new ArrayList<>();

    static {
        for (int i = 0; i < NAMES.length; i++) {
            String name = NAMES[i] + "_rift_link";
            int t = i;
            DeferredHolder<Module<?>, Module<?>> module = MODULES.register(name, () -> new ModuleImpl<>(type(), LEVELS[t], m -> new NoData()));
            ITEM_LIST.add(ITEMS.register("item_" + name, id -> new ModuleItem<NoData>(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1), module::get)));
        }
    }

    static void register(IEventBus modBus) {
        com.brandon3055.draconicevolution.api.DraconicAPI.addModuleProvider(MODID);
        MODULES.register(modBus);
        ITEMS.register(modBus);
        // Draconic gives only its own module items the module capability; ours need it to come back out of the grid
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> ITEM_LIST.forEach(h -> {
            ModuleItem<?> item = h.get();
            e.registerItem(DECapabilities.Module.ITEM, (stack, context) -> item, item);
        }));
    }

    public static boolean is(Item item) {
        for (var h : ITEM_LIST) if (h.get() == item) return true;
        return false;
    }
}
