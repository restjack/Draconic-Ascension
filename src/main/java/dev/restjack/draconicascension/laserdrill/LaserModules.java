package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.DraconicAPI;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.data.ModuleData;
import com.brandon3055.draconicevolution.api.modules.data.NoData;
import com.brandon3055.draconicevolution.api.modules.items.ModuleItem;
import com.brandon3055.draconicevolution.api.modules.lib.InstallResult;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleContext;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleImpl;
import com.brandon3055.draconicevolution.api.modules.types.ModuleTypeImpl;
import com.brandon3055.draconicevolution.init.DEModules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Laser Drill's own modules (#375 part 3), registered through Draconic's module API so they go in the drill's
 * Draconic grid next to Draconic's own. They take the new {@link #CATEGORY}, which only the drill's host lists, so they
 * never fit other gear. Ids follow Draconic's pattern: module {@code <tier>_laser_<name>}, item
 * {@code item_<tier>_laser_<name>}.
 * <ul>
 *   <li>Range (Wyvern, Draconic, Chaotic): +4 / +8 / +12 blocks of beam, they add up to the 64-block cap.</li>
 *   <li>Efficiency (Wyvern, Draconic, Chaotic): -15% / -30% / -45% energy a block, added up, at most -45%.</li>
 *   <li>Fortune (Wyvern I, Draconic II, Chaotic III) and Silk Touch (Drake): one or the other; given to the loot through
 *       {@code GetEnchantmentLevelEvent}, as the Scythe's Looting.</li>
 *   <li>Magnet (Drake): drops go into the inventory, the rest on the floor.</li>
 *   <li>Smelt (Draconic): drops come out smelted; not with Silk Touch.</li>
 *   <li>XP (Drake): the XP of the mined blocks goes straight to the player.</li>
 *   <li>Rift Link (Drake): drops go to a linked container ({@link LaserDrillLink}).</li>
 *   <li>Part 3b, all Drake (every drill): Light Placer (torches in the dark), Freeze (lava to stone, water to packed
 *       ice), Fill Holes (gaps in tunnel walls), Ore Ping (sneak and use at the air: ores nearby outlined) and Tank Link
 *       (lava, water and XP into a linked Rift Tank, {@link LaserDrillTank}). The world ones are {@link LaserDrillWorld}.</li>
 *   <li>Part 4, Drake (every drill): Filter, boxes of Keep / Void / Chest rules ({@link LaserFilters}); the drill's
 *       tier sets how many boxes.</li>
 * </ul>
 */
public final class LaserModules {
    private LaserModules() {}

    /** The category only the Laser Drill's host takes. */
    public static final ModuleCategory CATEGORY = new ModuleCategory();

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<Module<?>> MODULES = DeferredRegister.create(DEModules.MODULE_KEY, MODID);

    /** The tiered modules' tiers: Wyvern step 1, Draconic step 2, Chaotic step 3. */
    static final String[] STEP_TIERS = {"wyvern", "draconic", "chaotic"};
    private static final TechLevel[] STEP_LEVELS = {TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    private static final Rarity[] STEP_RARITY = {Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};

    /** Every module item, in tab order. */
    public static final List<DeferredHolder<Item, ModuleItem<?>>> ITEM_LIST = new ArrayList<>();

    // ------------------------------------------------------------------ data

    /** Range module data: blocks added to the beam. Several add up. */
    public record RangeData(int blocks) implements ModuleData<RangeData> {
        @Override
        public RangeData combine(RangeData other) {
            return new RangeData(blocks + other.blocks);
        }

        @Override
        public void addInformation(Map<Component, Component> map, ModuleContext context, boolean stack) {
            map.put(Component.translatable("module.draconicascension.laser.range"), Component.translatable("module.draconicascension.laser.range.value", blocks));
        }
    }

    /** Efficiency module data: steps of 15% less energy a block. Several add up (at most 3 count). */
    public record EfficiencyData(int steps) implements ModuleData<EfficiencyData> {
        @Override
        public EfficiencyData combine(EfficiencyData other) {
            return new EfficiencyData(steps + other.steps);
        }

        @Override
        public void addInformation(Map<Component, Component> map, ModuleContext context, boolean stack) {
            int pct = LaserDrillMath.EFFICIENCY_PERCENT * Math.min(LaserDrillMath.MAX_EFFICIENCY, steps);
            map.put(Component.translatable("module.draconicascension.laser.efficiency"), Component.translatable("module.draconicascension.laser.efficiency.value", pct));
        }
    }

    /** Fortune module data: the Fortune level. One fits; combined, the higher counts. */
    public record FortuneData(int level) implements ModuleData<FortuneData> {
        @Override
        public FortuneData combine(FortuneData other) {
            return new FortuneData(Math.max(level, other.level));
        }

        @Override
        public void addInformation(Map<Component, Component> map, ModuleContext context, boolean stack) {
            map.put(Component.translatable("enchantment.minecraft.fortune"), Component.translatable("enchantment.level." + level));
        }
    }

    // ------------------------------------------------------------------ types

    /** A module type of the drill's category that refuses to share a grid with the types {@code clashes} names. */
    static final class Type<T extends ModuleData<T>> extends ModuleTypeImpl<T> {
        private final Supplier<Set<String>> clashes;

        Type(String name, int max, Supplier<Set<String>> clashes) {
            super(name, 1, 1, CATEGORY);
            this.clashes = clashes;
            setMaxInstallable(max);
        }

        @Override
        public InstallResult areModulesCompatible(Module<T> self, Module<?> other) {
            if (clashes.get().contains(other.getType().getName()))
                return new InstallResult(InstallResult.InstallResultType.NO, self, other,
                        Component.translatable("module.draconicascension.laser.clash", other.getType().getDisplayName()));
            return super.areModulesCompatible(self, other);
        }
    }

    public static final String RANGE = "laser_range", EFFICIENCY = "laser_efficiency", FORTUNE = "laser_fortune", SILK = "laser_silk",
            MAGNET = "laser_magnet", SMELT = "laser_smelt", XP = "laser_xp", RIFT_LINK = "laser_rift_link";
    /** Part 3b. */
    public static final String LIGHT = "laser_light", FREEZE = "laser_freeze", FILL = "laser_fill", PING = "laser_ping", TANK_LINK = "laser_tank_link";
    /** Part 4. */
    public static final String FILTER = "laser_filter";

    // Built on first use: ModuleTypeImpl touches Draconic's module registry, which doesn't exist during mod construction
    // (the Scythe's and Soulbound's pattern).
    private static ModuleType<RangeData> rangeType;
    private static ModuleType<EfficiencyData> efficiencyType;
    private static ModuleType<FortuneData> fortuneType;
    private static ModuleType<NoData> silkType, magnetType, smeltType, xpType, linkType;
    private static ModuleType<NoData> lightType, freezeType, fillType, pingType, tankType, filterType;

    public static synchronized ModuleType<RangeData> rangeType() {
        if (rangeType == null) rangeType = new Type<>(RANGE, -1, Set::of);
        return rangeType;
    }

    public static synchronized ModuleType<EfficiencyData> efficiencyType() {
        if (efficiencyType == null) efficiencyType = new Type<>(EFFICIENCY, -1, Set::of);
        return efficiencyType;
    }

    public static synchronized ModuleType<FortuneData> fortuneType() {
        if (fortuneType == null) fortuneType = new Type<>(FORTUNE, 1, () -> Set.of(SILK));
        return fortuneType;
    }

    public static synchronized ModuleType<NoData> silkType() {
        if (silkType == null) silkType = new Type<>(SILK, 1, () -> Set.of(FORTUNE, SMELT));
        return silkType;
    }

    public static synchronized ModuleType<NoData> magnetType() {
        if (magnetType == null) magnetType = new Type<>(MAGNET, 1, Set::of);
        return magnetType;
    }

    public static synchronized ModuleType<NoData> smeltType() {
        if (smeltType == null) smeltType = new Type<>(SMELT, 1, () -> Set.of(SILK));
        return smeltType;
    }

    public static synchronized ModuleType<NoData> xpType() {
        if (xpType == null) xpType = new Type<>(XP, 1, Set::of);
        return xpType;
    }

    public static synchronized ModuleType<NoData> linkType() {
        if (linkType == null) linkType = new Type<>(RIFT_LINK, 1, Set::of);
        return linkType;
    }

    public static synchronized ModuleType<NoData> lightType() {
        if (lightType == null) lightType = new Type<>(LIGHT, 1, Set::of);
        return lightType;
    }

    public static synchronized ModuleType<NoData> freezeType() {
        if (freezeType == null) freezeType = new Type<>(FREEZE, 1, Set::of);
        return freezeType;
    }

    public static synchronized ModuleType<NoData> fillType() {
        if (fillType == null) fillType = new Type<>(FILL, 1, Set::of);
        return fillType;
    }

    public static synchronized ModuleType<NoData> pingType() {
        if (pingType == null) pingType = new Type<>(PING, 1, Set::of);
        return pingType;
    }

    public static synchronized ModuleType<NoData> tankType() {
        if (tankType == null) tankType = new Type<>(TANK_LINK, 1, Set::of);
        return tankType;
    }

    public static synchronized ModuleType<NoData> filterType() {
        if (filterType == null) filterType = new Type<>(FILTER, 1, Set::of);
        return filterType;
    }

    // ------------------------------------------------------------------ registration

    static {
        for (int i = 0; i < STEP_TIERS.length; i++) {
            int step = i + 1;
            tiered(i, RANGE, () -> new ModuleImpl<>(rangeType(), STEP_LEVELS[step - 1], m -> new RangeData(LaserDrillMath.rangeBonus(step))));
            tiered(i, EFFICIENCY, () -> new ModuleImpl<>(efficiencyType(), STEP_LEVELS[step - 1], m -> new EfficiencyData(step)));
            tiered(i, FORTUNE, () -> new ModuleImpl<>(fortuneType(), STEP_LEVELS[step - 1], m -> new FortuneData(step)));
        }
        single("drake", SILK, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::silkType);
        single("drake", MAGNET, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::magnetType);
        single("draconic", SMELT, TechLevel.DRACONIC, Rarity.RARE, LaserModules::smeltType);
        single("drake", XP, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::xpType);
        single("drake", RIFT_LINK, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::linkType);
        // part 3b
        single("drake", LIGHT, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::lightType);
        single("drake", FREEZE, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::freezeType);
        single("drake", FILL, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::fillType);
        single("drake", PING, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::pingType);
        single("drake", TANK_LINK, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::tankType);
        // part 4: one tier; the drill's tier sets its boxes (9 / 15 / 21 / 27)
        single("drake", FILTER, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::filterType);
    }

    private static void tiered(int i, String name, Supplier<Module<?>> module) {
        add(STEP_TIERS[i] + "_" + name, STEP_RARITY[i], module, name);
    }

    private static void single(String tier, String name, TechLevel level, Rarity rarity, Supplier<ModuleType<NoData>> type) {
        add(tier + "_" + name, rarity, () -> new ModuleImpl<>(type.get(), level, m -> new NoData()), name);
    }

    private static void add(String id, Rarity rarity, Supplier<Module<?>> module, String kind) {
        DeferredHolder<Module<?>, Module<?>> holder = MODULES.register(id, module);
        // Draconic finds a module's item as "item_" + the module id
        ITEM_LIST.add(ITEMS.register("item_" + id, rid -> new LaserModuleItem(
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, rid)).rarity(rarity), holder::get, kind)));
    }

    static void register(IEventBus modBus) {
        DraconicAPI.addModuleProvider(MODID);
        ITEMS.register(modBus);
        MODULES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            for (var holder : ITEM_LIST) {
                ModuleItem<?> item = holder.get();
                e.registerItem(DECapabilities.Module.ITEM, (stack, ctx) -> item, item);
            }
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) ITEM_LIST.forEach(m -> e.accept(m.get()));
        });
        NeoForge.EVENT_BUS.addListener(LaserModules::enchantments);
        NeoForge.EVENT_BUS.addListener(LaserModules::blockDrops);
    }

    /** The tooltip line of a module kind (each key written out, so the lang checks see it). */
    static String tip(String kind) {
        return switch (kind) {
            case RANGE -> "tooltip.draconicascension.laser_range";
            case EFFICIENCY -> "tooltip.draconicascension.laser_efficiency";
            case FORTUNE -> "tooltip.draconicascension.laser_fortune";
            case SILK -> "tooltip.draconicascension.laser_silk";
            case MAGNET -> "tooltip.draconicascension.laser_magnet";
            case SMELT -> "tooltip.draconicascension.laser_smelt";
            case XP -> "tooltip.draconicascension.laser_xp";
            case LIGHT -> "tooltip.draconicascension.laser_light";
            case FREEZE -> "tooltip.draconicascension.laser_freeze";
            case FILL -> "tooltip.draconicascension.laser_fill";
            case PING -> "tooltip.draconicascension.laser_ping";
            case TANK_LINK -> "tooltip.draconicascension.laser_tank_link";
            case FILTER -> "tooltip.draconicascension.laser_filter";
            default -> "tooltip.draconicascension.laser_rift_link";
        };
    }

    /** A Laser Drill module item: what it does and which drills it fits in its tooltip; Draconic adds the rest. */
    static final class LaserModuleItem extends ModuleItem<NoData> {
        private final String kind;

        LaserModuleItem(Properties p, Supplier<Module<?>> module, String kind) {
            super(p, module);
            this.kind = kind;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> output, TooltipFlag flag) {
            output.accept(Component.translatable(tip(kind)).withStyle(ChatFormatting.GRAY));
            output.accept(Component.translatable("tooltip.draconicascension.laser_module").withStyle(ChatFormatting.DARK_GRAY));
            super.appendHoverText(stack, context, display, output, flag);
        }
    }

    // ------------------------------------------------------------------ what a drill has fitted

    /**
     * The drill's DA modules at a glance.
     *
     * @param rangeBonus blocks of beam the Range modules add
     * @param efficiency steps of Efficiency (each 15% less energy, at most 3 count)
     * @param fortune    Fortune level (0 none)
     */
    public record Fitted(int rangeBonus, int efficiency, int fortune, boolean silk, boolean magnet, boolean smelt, boolean xp, boolean riftLink,
                         boolean light, boolean freeze, boolean fill, boolean ping, boolean tankLink, boolean filter) {
        public static final Fitted NONE = new Fitted(0, 0, 0, false, false, false, false, false, false, false, false, false, false, false);
    }

    /** What {@code stack} (a drill) has fitted; {@link Fitted#NONE} for anything else. */
    public static Fitted fitted(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof LaserDrillItem)) return Fitted.NONE;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            return fitted(host);
        }
    }

    public static Fitted fitted(ModuleHost host) {
        if (host == null) return Fitted.NONE;
        RangeData r = host.getModuleData(rangeType());
        EfficiencyData e = host.getModuleData(efficiencyType());
        FortuneData f = host.getModuleData(fortuneType());
        return new Fitted(r == null ? 0 : r.blocks(), e == null ? 0 : e.steps(), f == null ? 0 : f.level(), has(host, silkType()),
                has(host, magnetType()), has(host, smeltType()), has(host, xpType()), has(host, linkType()),
                has(host, lightType()), has(host, freezeType()), has(host, fillType()), has(host, pingType()), has(host, tankType()),
                has(host, filterType()));
    }

    private static boolean has(ModuleHost host, ModuleType<?> type) {
        return host.getEntitiesByType(type).findAny().isPresent();
    }

    // ------------------------------------------------------------------ Silk Touch, Fortune and XP while breaking

    /**
     * The block the drill is breaking right now (server thread): the tool the loot sees (the main hand, which may not be
     * the drill when it is held in the off hand), the drill's modules, and the XP the XP module took.
     */
    static final class Breaking {
        final ItemStack tool, drill;
        final Fitted fitted;
        final BlockPos pos;
        int xp;

        Breaking(ItemStack tool, ItemStack drill, Fitted fitted, BlockPos pos) {
            this.tool = tool;
            this.drill = drill;
            this.fitted = fitted;
            this.pos = pos;
        }
    }

    static Breaking breaking;

    /**
     * Gives the drill's Silk Touch or Fortune module to the loot while it breaks a block (the tool the loot sees, the
     * drill itself), and to the drill wherever the game asks. An enchantment on the same tool doesn't stack: the higher
     * level counts.
     */
    private static void enchantments(GetEnchantmentLevelEvent event) {
        if (!(event.getStack() instanceof ItemStack stack)) return;
        Fitted f;
        Breaking b = breaking;
        if (b != null && (stack == b.tool || stack == b.drill)) f = b.fitted;
        else if (stack.getItem() instanceof LaserDrillItem) f = fitted(stack);
        else return;
        if (f.silk() && event.isTargetting(Enchantments.SILK_TOUCH))
            event.getHolder(Enchantments.SILK_TOUCH).ifPresent(h -> event.getEnchantments().upgrade(h, 1));
        if (f.fortune() > 0 && event.isTargetting(Enchantments.FORTUNE))
            event.getHolder(Enchantments.FORTUNE).ifPresent(h -> event.getEnchantments().upgrade(h, f.fortune()));
    }

    /** With an XP module, the XP of the block being broken is taken (no orbs) and handed to the player afterwards. */
    private static void blockDrops(BlockDropsEvent event) {
        Breaking b = breaking;
        if (b == null || !b.fitted.xp() || !event.getPos().equals(b.pos)) return;
        b.xp += event.getDroppedExperience();
        event.setDroppedExperience(0);
    }
}
