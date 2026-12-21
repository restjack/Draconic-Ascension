package dev.restjack.draconicascension.drakegear;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.api.DataComponentAccessor;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.ConfigProperty;
import com.brandon3055.draconicevolution.api.config.DecimalProperty;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.data.JumpData;
import com.brandon3055.draconicevolution.api.modules.data.SpeedData;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.ModuleCfg;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.brandon3055.draconicevolution.integration.equipment.EquipmentManager;
import com.brandon3055.draconicevolution.integration.equipment.IDEEquipment;
import com.brandon3055.draconicevolution.items.equipment.DEArmorMaterials;
import com.brandon3055.draconicevolution.items.equipment.IModularEnergyItem;
import com.brandon3055.draconicevolution.items.equipment.IModularItem;
import com.brandon3055.draconicevolution.items.equipment.ModularBow;
import com.brandon3055.draconicevolution.items.equipment.ModularChestpiece;
import com.brandon3055.draconicevolution.items.equipment.ModularPickaxe;
import com.brandon3055.draconicevolution.items.equipment.ModularSword;
import dev.restjack.draconicascension.LookConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Drake gear (job 04): a Drake tier of Draconic Evolution's modular pickaxe, sword, bow and chestpiece, below Wyvern.
 * Made by fusion from the Netherite piece (or a vanilla bow) and a Draconium Core; it keeps the piece's enchantments
 * (Draconic's fusion data transfer) and has a 2x2 module grid that takes Draconium-tier modules only. Fused on to
 * Wyvern it keeps enchantments, modules and OP the same way.
 * <p>
 * The items are Draconic's own modular classes at {@link TechLevel#DRACONIUM} (Draconic's name for the Drake tier) with a
 * fixed 2x2 grid (Draconic's grid config has no Draconium entry and falls back to 1x1) and our own stats and built-in OP
 * ({@link DrakeConfig}). No change to Draconic: it gives the module host, OP and FE capabilities only to its own items,
 * so {@link #capabilities} registers the same ones for ours, through the same public hooks.
 */
public final class DrakeGear {
    private DrakeGear() {}

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);

    public static final DeferredHolder<Item, Pickaxe> PICKAXE = ITEMS.register("drake_pickaxe", id -> new Pickaxe(props(new TechProperties(TechLevel.DRACONIUM), id)));
    public static final DeferredHolder<Item, Sword> SWORD = ITEMS.register("drake_sword", id -> new Sword(props(new TechProperties(TechLevel.DRACONIUM), id)));
    public static final DeferredHolder<Item, Bow> BOW = ITEMS.register("drake_bow", id -> new Bow(props(new TechProperties(TechLevel.DRACONIUM), id)));
    public static final DeferredHolder<Item, Chestpiece> CHESTPIECE = ITEMS.register("drake_chestpiece", id -> new Chestpiece(props(new ChestProperties(), id)));

    /** Like Draconic's tool properties (one per stack, can't burn), Drake's rarity, and the registry id MC26 needs first. */
    private static <T extends TechProperties> T props(T p, Identifier id) {
        p.rarity(Rarity.COMMON).stacksTo(1).fireResistant();
        p.setId(ResourceKey.create(Registries.ITEM, id));
        return p;
    }

    public static void register(IEventBus modBus, ModContainer container) {
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        ITEMS.register(modBus);
        modBus.addListener(DrakeGear::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PICKAXE.get());
            if (e.getTabKey() == CreativeModeTabs.COMBAT) {
                e.accept(SWORD.get());
                e.accept(BOW.get());
                e.accept(CHESTPIECE.get());
            }
        });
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
            if (item instanceof IDEEquipment) EquipmentManager.registerCapability(event, item); // the chestpiece in a Curios slot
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

    // ------------------------------------------------------------------ items

    private static ModuleHostImpl grid(String provider) {
        return new dev.restjack.draconicascension.LazyModuleHost(TechLevel.DRACONIUM, DrakeStats.GRID, DrakeStats.GRID, provider, ModuleCfg.removeInvalidModules); // #607
    }

    private static ModularOPStorage toolEnergy(Supplier<ModuleHost> host) {
        return new ModularOPStorage(host, DrakeConfig.get(DrakeConfig.TOOL_CAPACITY), DrakeConfig.get(DrakeConfig.TOOL_RECEIVE));
    }

    private static void drakeLine(Consumer<Component> out) {
        out.accept(Component.translatable("tooltip.draconicascension.drake_gear").withStyle(ChatFormatting.DARK_AQUA));
    }

    public static final class Pickaxe extends ModularPickaxe {
        Pickaxe(TechProperties p) {
            super(new DrakeTier.Pickaxe(), p);
        }

        @Override
        public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
            return grid("pickaxe");
        }

        @Override
        public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
            return toolEnergy(host);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            drakeLine(out);
            super.appendHoverText(stack, ctx, display, out, flag);
        }
    }

    public static final class Sword extends ModularSword {
        Sword(TechProperties p) {
            super(new DrakeTier.Sword(), p);
        }

        /** #508: a charge does not reset mining (Draconic's reequip rule already keeps it still in the hand). */
        @Override
        public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
            return dev.restjack.draconicascension.SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), false);
        }

        @Override
        public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
            return grid("sword");
        }

        @Override
        public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
            return toolEnergy(host);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            drakeLine(out);
            super.appendHoverText(stack, ctx, display, out, flag);
        }
    }

    /** Draconic's bow as it is: 20-tick draw, vanilla arrow damage, about 6k OP a shot. */
    public static final class Bow extends ModularBow {
        Bow(TechProperties p) {
            super(p);
        }

        /** #508: a charge does not reset mining (Draconic's reequip rule already keeps it still in the hand). */
        @Override
        public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
            return dev.restjack.draconicascension.SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), false);
        }

        @Override
        public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
            ModuleHostImpl host = grid("bow");
            host.addCategories(ModuleCategory.RANGED_WEAPON);
            return host;
        }

        @Override
        public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
            return toolEnergy(host);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            drakeLine(out);
            super.appendHoverText(stack, ctx, display, out, flag);
        }
    }

    /**
     * Draconic's chestpiece (diamond-level 8 armour, 2 toughness) with our armour numbers. Its properties drop the
     * attribute component the armour setup writes ({@link ChestProperties}), because NeoForge only asks
     * {@link #getDefaultAttributeModifiers} when that component is empty; then the numbers come live from the config.
     */
    public static final class Chestpiece extends ModularChestpiece {
        /** #508: a charge does not reset mining (Draconic's reequip rule already keeps it still in the hand). */
        @Override
        public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
            return dev.restjack.draconicascension.SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), false);
        }

        /** The numbers the modifiers were built from, and the modifiers. One object, so the client and the server thread
         *  of a single-player game (both call this) never see one thread's numbers with the other's modifiers. */
        private record Built(int armor, double toughness, double knockback, ItemAttributeModifiers modifiers) {}

        private volatile Built built;

        Chestpiece(TechProperties p) {
            super(p);
        }

        /** #606: Draconic's Curios rule, but the chestpiece no longer counts itself, so a join keeps it in its slot. */
        @Override
        public boolean canEquip(ItemStack stack, LivingEntity entity, String slotID) {
            boolean other = !EquipmentManager.findItem(BodyCurioRule.<ItemStack>otherThan(stack, e -> e.getItem() instanceof ModularChestpiece), entity).isEmpty();
            return BodyCurioRule.canWear(slotID, other, entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ModularChestpiece);
        }

        @Override
        public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
            int armor = DrakeConfig.get(DrakeConfig.CHESTPIECE_ARMOR);
            double tough = DrakeConfig.get(DrakeConfig.CHESTPIECE_TOUGHNESS), kb = DrakeConfig.get(DrakeConfig.CHESTPIECE_KNOCKBACK);
            Built b = built;
            if (b == null || armor != b.armor() || tough != b.toughness() || kb != b.knockback()) {
                ArmorMaterial de = DEArmorMaterials.MODULAR_CHESTPIECE;
                Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
                defense.put(ArmorType.CHESTPLATE, armor);
                b = new Built(armor, tough, kb, new ArmorMaterial(de.durability(), defense, de.enchantmentValue(), de.equipSound(), (float) tough,
                        (float) kb, de.repairIngredient(), de.assetId()).createAttributes(ArmorType.CHESTPLATE));
                built = b;
            }
            return b.modifiers();
        }

        /** Draconic's chestpiece host (speed and jump settings) on a 2x2 Draconium grid. */
        @Override
        public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
            ModuleHostImpl host = grid("chestpiece");
            host.addCategories(ModuleCategory.CHESTPIECE);
            host.addPropertyBuilder(props -> {
                SpeedData speed = host.getModuleData(ModuleTypes.SPEED);
                if (speed != null) {
                    double maxSpeed = speed.speedMultiplier();
                    if (DEConfig.armorSpeedLimit != -1) maxSpeed = Math.min(maxSpeed, DEConfig.armorSpeedLimit);
                    props.add(new DecimalProperty("walk_speed", 0).min(0).max(maxSpeed).setFormatter(ConfigProperty.DecimalFormatter.PLUS_PERCENT_0));
                    props.add(new DecimalProperty("run_speed", maxSpeed).min(0).max(maxSpeed).setFormatter(ConfigProperty.DecimalFormatter.PLUS_PERCENT_0));
                }
                JumpData jump = host.getModuleData(ModuleTypes.JUMP_BOOST);
                if (jump != null) {
                    double jumpSetting = jump.multiplier();
                    props.add(new DecimalProperty("jump_boost_run", jumpSetting).min(0).max(jumpSetting).setFormatter(ConfigProperty.DecimalFormatter.PLUS_PERCENT_0));
                    props.add(new DecimalProperty("jump_boost", jumpSetting).min(0).max(jumpSetting).setFormatter(ConfigProperty.DecimalFormatter.PLUS_PERCENT_0));
                }
            });
            return host;
        }

        @Override
        public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
            return new ModularOPStorage(host, DrakeConfig.get(DrakeConfig.CHESTPIECE_CAPACITY), DrakeConfig.get(DrakeConfig.CHESTPIECE_RECEIVE));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            drakeLine(out);
            super.appendHoverText(stack, ctx, display, out, flag);
        }

        /**
         * #180: in DA's own look (client option "Drake gear look", {@link DrakeLook#OWN}) Brandon's Core's layer must
         * not draw Draconic's chestpiece model; DA's own layer ({@code drakegear/client/DrakeWornLayer}) draws DA's.
         * Only asked on the client (a server never loads the client option and never draws).
         */
        @Override
        public boolean shouldRenderInSlot(LivingEntity entity, ItemStack stack, @Nullable EquipmentSlot slot) {
            return LookConfig.drakeLook() == DrakeLook.DRACONIC && wornVisible(entity, stack, slot);
        }

        /** Draconic's own rule for whether the worn chestpiece shows (a Curios slot's render toggle); used by both looks. */
        public boolean wornVisible(LivingEntity entity, ItemStack stack, @Nullable EquipmentSlot slot) {
            return super.shouldRenderInSlot(entity, stack, slot);
        }
    }

    /** Draconium tech properties whose armour setup leaves the attribute component empty (see {@link Chestpiece}). */
    static final class ChestProperties extends TechProperties {
        ChestProperties() {
            super(TechLevel.DRACONIUM);
        }

        @Override
        public Item.Properties humanoidArmor(ArmorMaterial material, ArmorType type) {
            super.humanoidArmor(material, type);
            return attributes(ItemAttributeModifiers.EMPTY);
        }
    }
}
