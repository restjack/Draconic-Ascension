package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.BrandonsCore;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift Link (#52): a Draconic chestpiece module (2x2, one per chestpiece) that charges its wearer straight from a Rift
 * channel picked on the charging page, no charger or card needed. Wyvern: within range of the channel's nearest
 * crystal; Draconic: anywhere in a dimension the channel has a crystal in; Chaotic: any dimension. Higher tiers deliver
 * more for a lower overhead. Registered through Draconic's own module registry (no DE changes); textures come from
 * assets/draconicascension/textures/module/ via {@code DraconicAPI.addModuleProvider}.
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
    private static final TechLevel[] LEVELS = {TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    public static final List<DeferredHolder<Item, ModuleItem<?>>> ITEM_LIST = new ArrayList<>();

    static {
        for (int i = 0; i < 3; i++) {
            String name = ChargeLogic.TIER_NAMES[i] + "_rift_link";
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
        // Draconic gives only its own module items the module capability; ours need it to go into the module grid
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> ITEM_LIST.forEach(h -> {
            ModuleItem<?> item = h.get();
            e.registerItem(DECapabilities.Module.ITEM, (stack, context) -> item, item);
        }));
    }

    /** Charger tier index (0 Wyvern .. 2 Chaotic) of the best Rift Link the player wears, or -1. */
    static int tier(ServerPlayer player) {
        int best = tierIn(player.getItemBySlot(EquipmentSlot.CHEST));
        var curios = BrandonsCore.equipmentManager == null ? null : BrandonsCore.equipmentManager.getInventory(player).orElse(null);
        if (curios != null) for (int i = 0; i < curios.getSlots(); i++) best = Math.max(best, tierIn(curios.getStackInSlot(i)));
        return best;
    }

    private static int tierIn(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return -1;
            int best = -1;
            for (Module<?> m : host.getModules().toList()) {
                if (m.getType() != type()) continue;
                best = Math.max(best, Math.max(0, m.getModuleTechLevel().index - 1)); // WYVERN index 1 -> 0
            }
            return best;
        } catch (Exception e) {
            return -1;
        }
    }
}
