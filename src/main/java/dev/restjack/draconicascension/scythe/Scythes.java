package dev.restjack.draconicascension.scythe;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.DataComponentAccessor;
import com.brandon3055.draconicevolution.api.DraconicAPI;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.items.ModuleItem;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleImpl;
import com.brandon3055.draconicevolution.api.modules.types.ModuleTypeImpl;
import com.brandon3055.draconicevolution.init.DEModules;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.brandon3055.draconicevolution.items.equipment.IModularEnergyItem;
import com.brandon3055.draconicevolution.items.equipment.IModularItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Scythes (job 10): four scythes (Drake, Wyvern, Draconic, Chaotic; {@link ScytheItem}) and four Looting modules
 * that fit scythes only. No change to Draconic: it gives the module host, OP and FE capabilities only to its own items
 * (private helpers in its CapabilityData), so {@link #capabilities} registers the same ones for ours, as the Drake gear
 * and Soulbound module do.
 */
public final class Scythes {
    private Scythes() {}

    /** Module category only scythes take, so the Looting module stays off Draconic's own swords. */
    public static final ModuleCategory SCYTHE_CATEGORY = new ModuleCategory();

    private static final TechLevel[] LEVELS = {TechLevel.DRACONIUM, TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    private static final Rarity[] RARITY = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<Module<?>> MODULES = DeferredRegister.create(DEModules.MODULE_KEY, MODID);

    @SuppressWarnings("unchecked")
    public static final DeferredHolder<Item, ScytheItem>[] SCYTHES = new DeferredHolder[4];
    @SuppressWarnings("unchecked")
    public static final DeferredHolder<Module<?>, Module<?>>[] LOOTING = new DeferredHolder[4];
    @SuppressWarnings("unchecked")
    public static final DeferredHolder<Item, ModuleItem<?>>[] LOOTING_ITEMS = new DeferredHolder[4];

    static {
        for (int t = 0; t < 4; t++) {
            final int tier = t;
            String name = ScytheMath.TIERS[t];
            SCYTHES[t] = ITEMS.register(name + "_scythe", id -> {
                TechProperties p = new TechProperties(LEVELS[tier]);
                p.rarity(RARITY[tier]).stacksTo(1).fireResistant();
                p.setId(ResourceKey.create(Registries.ITEM, id));
                return new ScytheItem(LEVELS[tier], p);
            });
            LOOTING[t] = MODULES.register(name + "_looting",
                    () -> new ModuleImpl<>(lootingType(), LEVELS[tier], m -> new LootingData(ScytheMath.LOOTING[tier])));
            // Draconic finds a module's item as "item_" + the module id
            LOOTING_ITEMS[t] = ITEMS.register("item_" + name + "_looting", id -> new LootingModuleItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(RARITY[tier]), tier));
        }
    }

    // Built on first use: ModuleTypeImpl's default entity touches Draconic's module registry, which doesn't exist during
    // mod construction (the same lazy pattern as Soulbound).
    private static ModuleType<LootingData> lootingType;

    public static synchronized ModuleType<LootingData> lootingType() {
        if (lootingType == null) lootingType = new ModuleTypeImpl<LootingData>("looting", 1, 1, SCYTHE_CATEGORY).setMaxInstallable(1);
        return lootingType;
    }

    public static void register(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, ScytheConfig.SPEC, MODID + "-scythe.toml");
        DraconicAPI.addModuleProvider(MODID);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        ITEMS.register(modBus);
        MODULES.register(modBus);
        modBus.addListener(Scythes::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) for (var s : SCYTHES) e.accept(s.get());
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) for (var m : LOOTING_ITEMS) e.accept(m.get());
        });
        NeoForge.EVENT_BUS.addListener(Scythes::looting);
    }

    // ------------------------------------------------------------------ Looting

    /** The Looting level of the module in this scythe's grid, 0 if none (or not a scythe). */
    public static int moduleLooting(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ScytheItem)) return 0;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return 0;
            LootingData data = host.getModuleData(lootingType());
            return data == null ? 0 : data.level();
        }
    }

    /**
     * Gives a scythe the Looting level of its module wherever the game asks for Looting (loot tables, other mods).
     * A Looting enchantment on the same scythe doesn't stack: the higher level counts.
     */
    private static void looting(GetEnchantmentLevelEvent event) {
        if (!(event.getStack() instanceof ItemStack stack) || !(stack.getItem() instanceof ScytheItem)) return;
        if (!event.isTargetting(Enchantments.LOOTING)) return;
        int level = moduleLooting(stack);
        if (level <= 0) return;
        event.getHolder(Enchantments.LOOTING).ifPresent(h -> event.getEnchantments().upgrade(h, level));
    }

    /** A Looting module item, with what it gives in its tooltip. */
    static final class LootingModuleItem extends ModuleItem<LootingData> {
        private final int tier;

        LootingModuleItem(Properties p, int tier) {
            super(p, LOOTING[tier]::get);
            this.tier = tier;
        }

        /** #131: what it gives, the lowest scythe it fits (its own tier), and the enchantment rule. Draconic adds the level. */
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> output, TooltipFlag flag) {
            output.accept(Component.translatable("tooltip.draconicascension.looting_module",
                    Component.translatable(SCYTHES[tier].get().getDescriptionId())).withStyle(ChatFormatting.GRAY));
            output.accept(Component.translatable("tooltip.draconicascension.looting_module.enchant").withStyle(ChatFormatting.DARK_GRAY));
            super.appendHoverText(stack, context, display, output, flag);
        }
    }

    // ------------------------------------------------------------------ capabilities (copy of Draconic's CapabilityData)

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (var holder : ITEMS.getEntries()) {
            Item item = holder.get();
            if (item instanceof IModularItem) {
                event.registerItem(DECapabilities.Host.ITEM, (stack, v) -> hostCap(stack), item);
                if (item instanceof IModularEnergyItem) {
                    event.registerItem(CapabilityOP.ITEM, (stack, access) -> opCap(stack), item);
                    event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new ItemEnergy(item, access), item);
                }
            }
            if (item instanceof ModuleItem<?> provider) event.registerItem(DECapabilities.Module.ITEM, (stack, ctx) -> provider, item);
        }
    }

    private static ModuleHostImpl hostCap(ItemStack stack) {
        ModuleHostImpl host = ((IModularItem) stack.getItem()).createHostCapForRegistration(stack);
        host.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return host;
    }

    private static ModularOPStorage opCap(ItemStack stack) {
        ModularOPStorage storage = ((IModularEnergyItem) stack.getItem()).createOPCapForRegistration(stack);
        storage.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return storage;
    }

    /** Forge Energy view of the item's OP (Draconic's private ModularItemEnergy, copied). */
    private record ItemEnergy(Item validItem, ItemAccess access) implements EnergyHandler {
        @Override
        public long getAmountAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getOPStored() : 0;
        }

        @Override
        public long getCapacityAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getMaxOPStored() : 0;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return transfer(amount, transaction, true);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return transfer(amount, transaction, false);
        }

        private int transfer(int amount, TransactionContext transaction, boolean insert) {
            TransferPreconditions.checkNonNegative(amount);
            ItemResource current = access.getResource();
            if (amount == 0 || !current.is(validItem)) return 0;
            ItemStack updated = current.toStack();
            ModularOPStorage storage = opCap(updated);
            int moved = (int) (insert ? storage.receiveOP(amount, false) : storage.extractOP(amount, false));
            if (moved <= 0) return 0;
            ItemResource next = ItemResource.of(updated);
            return current.equals(next) ? moved : access.exchange(next, 1, transaction) * moved;
        }
    }
}
