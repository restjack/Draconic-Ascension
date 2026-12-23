package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Quarry registration (#511 part 1): the shared Quarry Casing, the Quarry Crystal, the Quarry Controller in five
 * tiers (Drake to Creative), one block entity, one menu, the dropped controller's data component, and the chunk
 * ticket controller. Numbers in [crystalQuarry] of the server config; recipes behind the {@code crystalQuarry} feature
 * switch (off by default; off also stops placed quarries). Part 5: the Quarry Remote, its link component and the info
 * packets ({@link QuarryNet}).
 */
public final class Quarries {
    private Quarries() {}

    /** The feature switch key. */
    public static final String FEATURE = "crystalQuarry";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** A broken controller's job, settings, held items and stored OP; copied by the loot table, put back on placing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DATA = COMPONENTS.register("quarry_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #511 part 2: a Laser Drill linked to a quarry to mark its box ({@link QuarryMarker}): dimension, controller, first corner. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> MARKER = COMPONENTS.register("quarry_marker",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #511 part 4b: a Rift Output module's link to a Rift Vault channel ({id, name}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> MODULE_LINK = COMPONENTS.register("quarry_module_link",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #511 part 5: a Quarry Remote's link to a quarry ({dim, x, y, z}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> REMOTE_LINK = COMPONENTS.register("quarry_remote",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #511 part 5: the Quarry Remote ({@link QuarryRemoteItem}). */
    public static final DeferredHolder<Item, QuarryRemoteItem> REMOTE = ITEMS.register("quarry_remote",
            id -> new QuarryRemoteItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1).rarity(Rarity.UNCOMMON)));

    /**
     * #511 part 4b: the quarry's own module items, {@code quarry_module_<key>}, one per quarry-only kind
     * ({@link QuarryModules.Kind#own}), in kind order. Rarity by the lowest tier.
     */
    public static final java.util.Map<QuarryModules.Kind, DeferredHolder<Item, QuarryModuleItem>> MODULE_ITEMS = new java.util.EnumMap<>(QuarryModules.Kind.class);

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.EPIC};
        for (QuarryModules.Kind k : QuarryModules.Kind.values()) {
            if (!k.own()) continue;
            MODULE_ITEMS.put(k, ITEMS.register("quarry_module_" + k.key, id -> new QuarryModuleItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[k.minTier]), k)));
        }
    }

    public static final DeferredHolder<Block, QuarryPartBlock> CASING = BLOCKS.register("quarry_casing",
            id -> new QuarryPartBlock(untiered(id, 0), "casing"));
    /** #514: light by its status while formed, none unformed ({@link QuarryCrystalBlock#light}). */
    public static final DeferredHolder<Block, QuarryCrystalBlock> CRYSTAL = BLOCKS.register("quarry_crystal",
            id -> new QuarryCrystalBlock(untiered(id, 0)));
    public static final DeferredHolder<Item, ItemBlockBCore> CASING_ITEM = ITEMS.register("quarry_casing",
            id -> new ItemBlockBCore(CASING.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
    public static final DeferredHolder<Item, ItemBlockBCore> CRYSTAL_ITEM = ITEMS.register("quarry_crystal",
            id -> new ItemBlockBCore(CRYSTAL.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()
                    .rarity(Rarity.UNCOMMON)));

    /** CONTROLLERS.get(tier), 0 Drake to 4 Creative. */
    public static final List<DeferredHolder<Block, QuarryControllerBlock>> CONTROLLERS = new ArrayList<>();
    public static final List<DeferredHolder<Item, ControllerItem>> CONTROLLER_ITEMS = new ArrayList<>();

    /**
     * The controller item. Part 4a: the fusion upgrade (the lower tier as catalyst) copies the job, settings, modules, held
     * items and OP onto the result; modules beyond the new tier's slots go to the held items when it is placed.
     */
    public static final class ControllerItem extends ItemBlockBCore implements com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer {
        ControllerItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, com.brandon3055.draconicevolution.api.crafting.IFusionInventory inv,
                                           net.minecraft.core.HolderLookup.Provider provider) {
            carry(inv.getCatalystStack(), result);
        }
    }

    /** Copies a controller item's saved data onto another; nothing when it has none. */
    public static void carry(ItemStack from, ItemStack to) {
        CustomData d = from.get(DATA.get());
        if (d != null) to.set(DATA.get(), d);
    }

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.EPIC};
        for (int tier = 0; tier < QuarryMath.TIERS; tier++) {
            int t = tier;
            String name = QuarryMath.TIER_NAMES[t] + "_quarry_controller";
            var block = BLOCKS.register(name, id -> new QuarryControllerBlock(tiered(id, t), t));
            CONTROLLERS.add(block);
            CONTROLLER_ITEMS.add(ITEMS.register(name, id -> new ControllerItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
    }

    private static BlockBehaviour.Properties tiered(Identifier id, int tier) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                .sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(tier), BreakTimes.Table.MACHINE.resistance(tier))
                .requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties untiered(Identifier id, int light) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                .sound(SoundType.METAL).strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance())
                .requiresCorrectToolForDrops().lightLevel(s -> light);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuarryTile>> TILE = TILES.register("quarry_controller",
            () -> new BlockEntityType<>(QuarryTile::new, CONTROLLERS.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    /** #562: the parts' empty block entity, so power givers that need one (a DE I/O crystal) push into them. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuarryPartTile>> PART_TILE = TILES.register("quarry_part",
            () -> new BlockEntityType<>(QuarryPartTile::new, CASING.get(), CRYSTAL.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<QuarryMenu>> MENU = MENUS.register("quarry_controller",
            () -> IMenuTypeExtension.create(QuarryMenu::new));

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, QuarryConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, QuarryConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, QuarryConfig::onUnload);
        // #669: the crystal on top of a controller joins the Crystal Weave; the controller holds its state
        dev.restjack.draconicascension.weave.WeaveBuiltIns.register((level, pos) -> level.getBlockState(pos).is(CRYSTAL.get())
                && level.isLoaded(pos.below()) && level.getBlockEntity(pos.below()) instanceof QuarryTile q ? q : null);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Quarries::capabilities);
        modBus.addListener((RegisterTicketControllersEvent e) -> e.register(QuarryTickets.CONTROLLER));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            e.accept(CASING_ITEM.get());
            e.accept(CRYSTAL_ITEM.get());
            CONTROLLER_ITEMS.forEach(item -> e.accept(item.get()));
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            MODULE_ITEMS.forEach((k, m) -> {
                if (!k.retired()) e.accept(m.get()); // #530: the retired ones stay registered for old worlds, not in the tab
            });
            e.accept(REMOTE.get());
        });
        modBus.addListener(QuarryNet::register); // part 5: the info packets
        modBus.addListener(QuarryMapNet::register); // #583: the map list (JourneyMap)
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> QuarryTile.clearBoard());
        QuarryTickets.registerEvents(NeoForge.EVENT_BUS);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energy);
        // power into any casing goes to the controller of the quarry it belongs to (a formed one)
        event.registerBlock(CapabilityOP.OP, (level, pos, state, be, side) -> {
            QuarryTile t = controllerOf(level, pos);
            return t == null ? null : t.energy;
        }, CASING.get());
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> {
            QuarryTile t = controllerOf(level, pos);
            return t == null ? null : t.energy;
        }, CASING.get());
        // #524: and power into the Quarry Crystal goes to the formed controller under it
        event.registerBlock(CapabilityOP.OP, (level, pos, state, be, side) -> {
            QuarryTile t = formedOf(level, pos);
            return t == null ? null : t.energy;
        }, CRYSTAL.get());
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> {
            QuarryTile t = formedOf(level, pos);
            return t == null ? null : t.energy;
        }, CRYSTAL.get());
    }

    /** The formed quarry a casing belongs to: a controller among the eight blocks round it whose ring holds this casing. */
    public static @Nullable QuarryTile controllerOf(Level level, BlockPos casing) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos c = casing.offset(dx, 0, dz);
                if (level.isLoaded(c) && level.getBlockEntity(c) instanceof QuarryTile t && t.isFormed()) return t;
            }
        return null;
    }

    /**
     * #511: the formed quarry a part belongs to: for the Quarry Crystal the formed controller under it, for a Quarry
     * Casing {@link #controllerOf}; null for any other block or an unformed part. Using a part acts as using this one.
     */
    public static @Nullable QuarryTile formedOf(Level level, BlockPos part) {
        var state = level.getBlockState(part);
        if (state.is(CRYSTAL.get()))
            return level.isLoaded(part.below()) && level.getBlockEntity(part.below()) instanceof QuarryTile t && t.isFormed() ? t : null;
        if (state.is(CASING.get())) return controllerOf(level, part);
        return null;
    }

    /** A controller next to a part (round a casing, or under the crystal), formed or not; null when none. */
    public static @Nullable QuarryTile controllerNear(Level level, BlockPos part) {
        if (level.isLoaded(part.below()) && level.getBlockEntity(part.below()) instanceof QuarryTile t) return t;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos c = part.offset(dx, 0, dz);
                if (level.isLoaded(c) && level.getBlockEntity(c) instanceof QuarryTile t) return t;
            }
        return null;
    }
}
