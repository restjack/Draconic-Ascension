package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.DraconicAPI;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.config.BooleanProperty;
import com.brandon3055.draconicevolution.api.config.ConfigProperty;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import org.jetbrains.annotations.Nullable;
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
import net.minecraft.world.entity.Entity;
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
import java.util.function.Predicate;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Laser Drill's own modules (#375 part 3), registered through Draconic's module API so they go in the drill's
 * Draconic grid next to Draconic's own. They take the new {@link #CATEGORY}, which only the drill's host lists, so they
 * never fit other gear. Ids follow Draconic's pattern: module {@code <tier>_laser_<name>}, item
 * {@code item_<tier>_laser_<name>}.
 * <ul>
 *   <li>Range (#400: Drake, Wyvern, Draconic, Chaotic): +2 / +4 / +8 / +12 blocks of beam, they add up to the 64-block cap.</li>
 *   <li>Efficiency (#400: Drake, Wyvern, Draconic, Chaotic): -8% / -15% / -30% / -45% energy a block, added up, at most -45%.</li>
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
 *   <li>#416, Drake (every drill): Shears, shear-able blocks drop as if cut with shears ({@link LaserShears}).</li>
 *   <li>#419, Drake (every drill): Muffler, the drill's break sounds, fizzle and beam hum play at
 *       {@code [laserDrill] mufflerPercent} (20%) for everyone near; the holder's own Volume and hum multiply with it
 *       ({@link LaserDrillMath#muffled}). No energy.</li>
 *   <li>#417, Drake (every drill): Liquid Void, lava and water in the dig area are cleared away, after a linked Rift
 *       Tank and Freeze had their turn ({@link LaserDrillWorld}, {@link LaserDrillMath#liquidSteps}).</li>
 *   <li>#437, Wyvern (Wyvern drills and up): Restore, the beam fills holes back to the ground the world first
 *       generated with instead of digging ({@link LaserDrillRestore}); recipe behind its own switch {@code laserRestore}.</li>
 * </ul>
 * #400: every module on a drill (these and Draconic's) can be switched off on the strip while it stays fitted
 * ({@link #isOn}, the drill's {@link LaserDrills#OFF} list); {@link #active} is what the drill really uses, and each active
 * module adds to the energy a block ({@link #load}).
 * <p>
 * #401: the Creative Laser Drill has every kind built in ({@link LaserDrillBuiltIn}), Fortune and Silk Touch too; only one
 * of those two is ever on ({@link LaserDrillMath#silkWorks}, {@link LaserDrillMath#switched}).
 */
public final class LaserModules {
    private LaserModules() {}

    /** The category only the Laser Drill's host takes. */
    public static final ModuleCategory CATEGORY = new ModuleCategory();

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<Module<?>> MODULES = DeferredRegister.create(DEModules.MODULE_KEY, MODID);

    /** The tiered modules' tiers by module tier: 0 Drake (#400: Range and Efficiency only), 1 Wyvern, 2 Draconic, 3 Chaotic. */
    static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};
    private static final TechLevel[] LEVELS = {TechLevel.DRACONIUM, TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    private static final Rarity[] RARITY = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};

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

    /** Efficiency module data (#400: plain percent): percent less energy a block. Several add up (at most 45 count). */
    public record EfficiencyData(int percent) implements ModuleData<EfficiencyData> {
        @Override
        public EfficiencyData combine(EfficiencyData other) {
            return new EfficiencyData(percent + other.percent);
        }

        @Override
        public void addInformation(Map<Component, Component> map, ModuleContext context, boolean stack) {
            int pct = Math.min(LaserDrillMath.MAX_EFFICIENCY, percent);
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
    /** #416. */
    public static final String SHEARS = "laser_shears";
    /** #419. */
    public static final String MUFFLER = "laser_muffler";
    /** #417. */
    public static final String LIQUID_VOID = "laser_liquid_void";
    /** #437. */
    public static final String RESTORE = "laser_restore";

    // Built on first use: ModuleTypeImpl touches Draconic's module registry, which doesn't exist during mod construction
    // (the Scythe's and Soulbound's pattern).
    private static ModuleType<RangeData> rangeType;
    private static ModuleType<EfficiencyData> efficiencyType;
    private static ModuleType<FortuneData> fortuneType;
    private static ModuleType<NoData> silkType, magnetType, smeltType, xpType, linkType;
    private static ModuleType<NoData> lightType, freezeType, fillType, pingType, tankType, filterType, mufflerType;
    private static ModuleType<NoData> shearsType, liquidVoidType, restoreType;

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

    public static synchronized ModuleType<NoData> shearsType() {
        if (shearsType == null) shearsType = new Type<>(SHEARS, 1, Set::of);
        return shearsType;
    }

    public static synchronized ModuleType<NoData> mufflerType() {
        if (mufflerType == null) mufflerType = new Type<>(MUFFLER, 1, Set::of);
        return mufflerType;
    }

    public static synchronized ModuleType<NoData> liquidVoidType() {
        if (liquidVoidType == null) liquidVoidType = new Type<>(LIQUID_VOID, 1, Set::of);
        return liquidVoidType;
    }

    /** #437: one per drill. */
    public static synchronized ModuleType<NoData> restoreType() {
        if (restoreType == null) restoreType = new Type<>(RESTORE, 1, Set::of);
        return restoreType;
    }

    // ------------------------------------------------------------------ registration

    static {
        // #400: Range and Efficiency from Drake (module tier 0); Fortune from Wyvern (Fortune I) as before
        for (int i = 0; i < TIERS.length; i++) {
            int t = i;
            tiered(t, RANGE, () -> new ModuleImpl<>(rangeType(), LEVELS[t], m -> new RangeData(LaserDrillMath.rangeBlocks(t))));
            tiered(t, EFFICIENCY, () -> new ModuleImpl<>(efficiencyType(), LEVELS[t], m -> new EfficiencyData(LaserDrillMath.efficiencyPercent(t))));
            if (t > 0) tiered(t, FORTUNE, () -> new ModuleImpl<>(fortuneType(), LEVELS[t], m -> new FortuneData(t)));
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
        // #416: one tier, every drill
        single("drake", SHEARS, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::shearsType);
        // #419: one tier, every drill, 1x1
        single("drake", MUFFLER, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::mufflerType);
        // #417: one tier, every drill, 1x1
        single("drake", LIQUID_VOID, TechLevel.DRACONIUM, Rarity.COMMON, LaserModules::liquidVoidType);
        // #437: one tier for now (437c adds the tiers), from Wyvern drills up, 1x1
        single("wyvern", RESTORE, TechLevel.WYVERN, Rarity.UNCOMMON, LaserModules::restoreType);
    }

    private static void tiered(int i, String name, Supplier<Module<?>> module) {
        add(TIERS[i] + "_" + name, RARITY[i], module, name);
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
            case SHEARS -> "tooltip.draconicascension.laser_shears";
            case MUFFLER -> "tooltip.draconicascension.laser_muffler";
            case LIQUID_VOID -> "tooltip.draconicascension.laser_liquid_void";
            case RESTORE -> "tooltip.draconicascension.laser_restore";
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
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            // #645: the Rift Link's reach and Rift Vault words from the server's rules (the config reaches every player)
            tips.add((RIFT_LINK.equals(kind) ? LaserLinkLine.tooltip(LaserDrillConfig.extras()).copy() : Component.translatable(tip(kind)))
                    .withStyle(ChatFormatting.GRAY));
            // #529: "or a Crystal Quarry" (and what it does there) only while the crystalQuarry switch is on
            for (String key : LaserModuleFit.tooltipKeys(kind, dev.restjack.draconicascension.quarry.QuarryConfig.featureOn()))
                tips.detail(Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY));
            tips.into(output);
            super.appendHoverText(stack, context, display, output, flag);
        }
    }

    // ------------------------------------------------------------------ what a drill has fitted

    /**
     * The drill's DA modules at a glance.
     *
     * @param rangeBonus blocks of beam the Range modules add
     * @param efficiency percent of Efficiency (#400; at most 45 count)
     * @param fortune    Fortune level (0 none)
     */
    public record Fitted(int rangeBonus, int efficiency, int fortune, boolean silk, boolean magnet, boolean smelt, boolean xp, boolean riftLink,
                         boolean light, boolean freeze, boolean fill, boolean ping, boolean tankLink, boolean filter, boolean shears, boolean muffler,
                         boolean liquidVoid, boolean restore) {
        public static final Fitted NONE = new Fitted(0, 0, 0, false, false, false, false, false, false, false, false, false, false, false, false, false,
                false, false);

        /** #400: this with every kind {@code on} says is off left out (Range and Efficiency count 0). */
        public Fitted only(Predicate<String> on) {
            return new Fitted(on.test(RANGE) ? rangeBonus : 0, on.test(EFFICIENCY) ? efficiency : 0, on.test(FORTUNE) ? fortune : 0,
                    silk && on.test(SILK), magnet && on.test(MAGNET), smelt && on.test(SMELT), xp && on.test(XP), riftLink && on.test(RIFT_LINK),
                    light && on.test(LIGHT), freeze && on.test(FREEZE), fill && on.test(FILL), ping && on.test(PING), tankLink && on.test(TANK_LINK),
                    filter && on.test(FILTER), shears && on.test(SHEARS),
                    muffler && on.test(MUFFLER), liquidVoid && on.test(LIQUID_VOID), restore && on.test(RESTORE));
        }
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
        return new Fitted(r == null ? 0 : r.blocks(), e == null ? 0 : e.percent(), f == null ? 0 : f.level(), has(host, silkType()),
                has(host, magnetType()), has(host, smeltType()), has(host, xpType()), has(host, linkType()),
                has(host, lightType()), has(host, freezeType()), has(host, fillType()), has(host, pingType()), has(host, tankType()),
                has(host, filterType()), has(host, shearsType()), has(host, mufflerType()),
                has(host, liquidVoidType()), has(host, restoreType()));
    }

    private static boolean has(ModuleHost host, ModuleType<?> type) {
        return host.getEntitiesByType(type).findAny().isPresent();
    }

    // ------------------------------------------------------------------ #400: switches and power

    /** Draconic's type names DA reads itself on the drill. */
    public static final String AOE = "aoe", SPEED = "speed", JUNK_FILTER = "junk_filter", ENDER_COLLECTION = "ender_collection",
            ENERGY_LINK = "energy_link", SOULBOUND = "soulbound";

    /** The kinds switched off on the strip's Modules tab (type names); empty on a new drill or one saved before #400. */
    public static Set<String> off(ItemStack stack) {
        List<String> list = stack.get(LaserDrills.OFF.get());
        return list == null ? Set.of() : Set.copyOf(list);
    }

    /**
     * Is module kind {@code type} on for this drill (fitted or not)? Kinds that had a switch before keep it, so the tile
     * and the Modules tab agree: Magnet, Light Placer, Rift Link (the Chest tile), Filter, and Draconic's Energy Link
     * (its own "enabled" setting). The rest are on unless in {@link #off}; kinds DA can't switch are always on.
     */
    public static boolean isOn(ItemStack stack, @Nullable ModuleHost host, String type) {
        if (!LaserDrillMath.switchable(type)) return true;
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        return switch (type) {
            case MAGNET -> set.magnet();
            case LIGHT -> set.light();
            case RIFT_LINK -> set.chest();
            case FILTER -> LaserFilters.filter(stack).on();
            // #401: with Fortune fitted and on too (the Creative drill), Silk Touch reads off
            case SILK -> LaserDrillMath.silkWorks(!off(stack).contains(SILK), host != null && has(host, fortuneType()), !off(stack).contains(FORTUNE));
            case ENERGY_LINK -> {
                BooleanProperty b = host == null ? null : energyLinkSwitch(host);
                yield b == null || b.getValue();
            }
            default -> !off(stack).contains(type);
        };
    }

    /** What the drill really uses: its DA modules less the ones switched off. */
    public static Fitted active(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof LaserDrillItem)) return Fitted.NONE;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            return active(stack, host);
        }
    }

    public static Fitted active(ItemStack stack, @Nullable ModuleHost host) {
        Set<String> off = off(stack);
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        boolean filterOn = LaserFilters.filter(stack).on();
        Fitted f = fitted(host);
        return f.only(t -> switch (t) {
            case MAGNET -> set.magnet();
            case LIGHT -> set.light();
            case RIFT_LINK -> set.chest();
            case FILTER -> filterOn;
            case SILK -> LaserDrillMath.silkWorks(!off.contains(SILK), f.fortune() > 0, !off.contains(FORTUNE)); // #401
            default -> !off.contains(t);
        });
    }

    /** Is a Draconic module kind ({@code aoe}, {@code speed}, ...) fitted and on? */
    public static boolean deOn(ItemStack stack, @Nullable ModuleHost host, ModuleType<?> type) {
        return host != null && has(host, type) && isOn(stack, host, type.getName());
    }

    /**
     * #419: the drill's laser hum level (0 to 100) as everyone near hears it: the holder's own hum setting (0 when muted),
     * times the Muffler's percent when one is fitted and on. The client's hum reads this for every player's drill.
     */
    public static int heardHum(ItemStack drill) {
        return LaserDrillMath.muffled(LaserDrills.settings(drill).humLevel(), active(drill).muffler(), LaserDrillConfig.mufflerPercent());
    }

    /** Draconic's own on / off setting of a fitted Energy Link, or null without one. */
    static @Nullable BooleanProperty energyLinkSwitch(ModuleHost host) {
        for (ModuleEntity<?> e : host.getEntitiesByType(ModuleTypes.ENERGY_LINK).toList()) {
            List<ConfigProperty> props = new ArrayList<>();
            e.getEntityProperties(props);
            for (ConfigProperty p : props) if (p instanceof BooleanProperty b) return b;
        }
        return null;
    }

    /**
     * Switches module kind {@code type} on or off on a drill (server; the strip's copy too). False for a kind DA can't
     * switch or one the drill doesn't have fitted.
     */
    public static boolean setOn(ItemStack stack, String type, boolean on) {
        if (!(stack.getItem() instanceof LaserDrillItem) || !LaserDrillMath.switchable(type)) return false;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null || host.getInstalledTypes().noneMatch(t -> t.getName().equals(type))) return false;
            LaserDrillMath.Settings set = LaserDrills.settings(stack);
            switch (type) {
                case MAGNET -> LaserDrills.setSettings(stack, set.with(LaserDrillMath.K_MAGNET, on ? 1 : 0));
                case LIGHT -> LaserDrills.setSettings(stack, set.with(LaserDrillMath.K_LIGHT, on ? 1 : 0));
                case RIFT_LINK -> LaserDrills.setSettings(stack, set.with(LaserDrillMath.K_CHEST, on ? 1 : 0));
                case FILTER -> LaserFilters.setFilter(stack, LaserFilters.filter(stack).withOn(on));
                case ENERGY_LINK -> {
                    BooleanProperty b = energyLinkSwitch(host);
                    if (b == null) return false;
                    b.setValue(on);
                    host.markDirty();
                }
                default -> {
                    // #401: on the Creative drill (Fortune and Silk Touch both fitted) switching one on switches the other off
                    var next = LaserDrillMath.switched(off(stack), type, on, has(host, fortuneType()) && has(host, silkType()));
                    if (next.isEmpty()) stack.remove(LaserDrills.OFF.get());
                    else stack.set(LaserDrills.OFF.get(), List.copyOf(next));
                }
            }
            return true;
        }
    }

    /** One fitted module kind on the strip's Modules tab. */
    public record Kind(String type, Item item, int count, boolean on, boolean switchable) {}

    /** The drill's fitted module kinds in page order ({@link LaserDrillMath#pageOrder}), with how many and whether on. */
    public static List<Kind> kinds(ItemStack stack) {
        List<Kind> out = new ArrayList<>();
        if (!(stack.getItem() instanceof LaserDrillItem)) return out;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return out;
            Map<String, List<ModuleEntity<?>>> by = new java.util.LinkedHashMap<>();
            for (ModuleEntity<?> e : host.getModuleEntities()) by.computeIfAbsent(e.getModule().getType().getName(), k -> new ArrayList<>()).add(e);
            for (var en : by.entrySet()) {
                ModuleEntity<?> best = en.getValue().stream().max(java.util.Comparator.comparingInt(e -> e.getModule().getModuleTechLevel().index)).orElseThrow();
                out.add(new Kind(en.getKey(), best.getModule().getItem(), en.getValue().size(), isOn(stack, host, en.getKey()), LaserDrillMath.switchable(en.getKey())));
            }
        }
        out.sort(java.util.Comparator.comparingInt((Kind k) -> LaserDrillMath.pageOrder(k.type())).thenComparing(Kind::type));
        return out;
    }

    /**
     * #405: every module the drill's host takes, any tier (the module guide shows the tiers a drill can't take yet too),
     * by kind in Draconic's registry order, each kind's modules lowest tier first. Draconic's "supported modules" icon
     * reads the same registry and host check.
     */
    public static Map<ModuleType<?>, List<Module<?>>> accepted(ModuleHost host) {
        Map<ModuleType<?>, List<Module<?>>> by = new java.util.LinkedHashMap<>();
        for (Module<?> m : com.brandon3055.draconicevolution.api.modules.ModuleRegistry.getRegistry()) {
            try {
                if (host.isModuleSupported(m.createEntity())) by.computeIfAbsent(m.getType(), t -> new ArrayList<>()).add(m);
            } catch (RuntimeException ignored) {
                // a module that can't make an entity here is left out
            }
        }
        by.values().forEach(l -> l.sort(java.util.Comparator.comparingInt(m -> m.getModuleTechLevel().index)));
        return by;
    }

    /**
     * The active modules that cost a share of every block: Range per module tier, Fortune, Silk Touch, Smelt, Magnet,
     * XP, #416 Shears, Rift Link (only while it sends: Chest on and linked; #608 round 2: priced by the drill's tier, the same in
     * every dimension), Filter and Draconic Speed. {@link #load(ItemStack, ModuleHost, Fitted, Entity)} with nobody
     * holding it (a tooltip with no player): a link counts as sending.
     */
    public static LaserDrillMath.Load load(ItemStack stack, @Nullable ModuleHost host, Fitted active) {
        return load(stack, host, active, null);
    }

    /**
     * #642: {@link #load(ItemStack, ModuleHost, Fitted)} for a drill held by {@code holder}: the Rift Link costs nothing
     * while its container is out of the tier's reach from where the holder is (in a dimension the tier can't reach, or
     * past a server's distance limit), since its drops then come to the player. A loaded but full container, or one whose
     * area is not loaded, still counts (finding that out needs the world).
     */
    public static LaserDrillMath.Load load(ItemStack stack, @Nullable ModuleHost host, Fitted active, @Nullable Entity holder) {
        if (host == null) return LaserDrillMath.Load.NONE;
        int[] range = new int[4];
        if (active.rangeBonus() > 0)
            for (ModuleEntity<?> e : host.getEntitiesByType(rangeType()).toList()) range[tierOf(e.getModule().getModuleTechLevel())]++;
        int link = 0;
        LaserDrillLink.Link l = active.riftLink() ? LaserDrillLink.link(stack) : null;
        int tier = stack.getItem() instanceof LaserDrillItem d ? LaserDrillMath.tier(d.tier) : 0;
        if (l != null && linkReaches(l, tier, holder)) link = 1 + tier;
        int speed = deOn(stack, host, ModuleTypes.SPEED) ? (int) host.getEntitiesByType(ModuleTypes.SPEED).count() : 0;
        return new LaserDrillMath.Load(range, active.fortune(), active.silk(), active.smelt() && !active.silk(), active.magnet(), active.xp(), link,
                active.filter(), speed, active.shears());
    }

    /** #642: is the link's container within the tier's reach from where {@code holder} is (no holder: yes)? No world lookup. */
    static boolean linkReaches(LaserDrillLink.Link l, int tier, @Nullable Entity holder) {
        if (holder == null || holder.level() == null) return true;
        boolean same = holder.level().dimension().identifier().toString().equals(l.dimension());
        double d2 = same ? holder.position().distanceToSqr(l.blockPos().getCenter()) : Double.MAX_VALUE;
        return LaserDrillMath.reach(LaserDrillConfig.extras(holder), tier, l.isVault(), same, d2) == LaserDrillMath.Reach.OK;
    }

    /** Module tier 0 Drake to 3 Chaotic of a tech level. */
    static int tierOf(TechLevel level) {
        return switch (level) {
            case WYVERN -> 1;
            case DRACONIC -> 2;
            case CHAOTIC -> 3;
            default -> 0;
        };
    }

    /** #400: OP a block costs this drill now (0 in creative, #401 0 for the Creative drill): base, active modules, Efficiency last. */
    public static long perBlock(ItemStack stack, int tier, boolean creative) {
        return perBlock(stack, tier, creative, null);
    }

    /** #642: {@link #perBlock(ItemStack, int, boolean)} for a drill held by {@code holder} (the Rift Link is free while out of reach). */
    public static long perBlock(ItemStack stack, int tier, boolean creative, @Nullable Entity holder) {
        if (creative || LaserDrillBuiltIn.is(stack)) return 0;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            Fitted a = active(stack, host);
            return LaserDrillMath.perBlock(LaserDrillMath.cost(LaserDrillConfig.tuning(), tier, false),
                    LaserDrillMath.extraPercent(LaserDrillConfig.moduleCosts(), load(stack, host, a, holder)), a.efficiency());
        }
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
        /** #416: the Shears module is on and this block is shear-able, so the loot sees shears ({@link LaserShears}). */
        boolean shear;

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
        else if (stack.getItem() instanceof LaserDrillItem) f = active(stack); // #400: a switched-off module gives nothing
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
