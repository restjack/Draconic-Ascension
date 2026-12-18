package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Celestial Manipulator tiers: Wyvern, Draconic, Chaotic (Drake is Draconic Evolution's own block). One block entity,
 * one menu, its own config file, a data component for the item. Only called with Draconic Evolution loaded.
 */
public final class Celestials {
    private Celestials() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** OP and settings of a broken block; copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DATA = COMPONENTS.register("celestial_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, CelestialBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, CelestialItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Celestial Manipulator (#181): Chaotic numbers, no power. Not in BLOCK_LIST. */
    public static final DeferredHolder<Block, CelestialBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = CelestialLogic.WYVERN; tier <= CelestialLogic.CHAOTIC; tier++) {
            int t = tier;
            String name = CelestialLogic.TIER_NAMES[t] + "_celestial_manipulator";
            var block = BLOCKS.register(name, id -> new CelestialBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).noOcclusion().requiresCorrectToolForDrops(), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new CelestialItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("celestial_manipulator");
        CREATIVE = BLOCKS.register(name, id -> new CelestialBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).noOcclusion().requiresCorrectToolForDrops(),
                CelestialLogic.CHAOTIC, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new CelestialItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CelestialTile>> TILE = TILES.register("celestial_manipulator",
            () -> new BlockEntityType<>(CelestialTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<CelestialMenu>> MENU = MENUS.register("celestial_manipulator",
            () -> IMenuTypeExtension.create(CelestialMenu::new));

    /** The block item: the fusion upgrade (lower tier as catalyst) copies the saved settings onto the result. */
    public static final class CelestialItem extends ItemBlockBCore implements IFusionDataTransfer {
        CelestialItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(DATA.get());
            if (d != null) result.set(DATA.get(), d);
        }
    }

    public static void register(IEventBus modBus, ModContainer container) {
        // SERVER: NeoForge syncs it to every client, so tooltips show the server's costs and rules.
        modBus.addListener(ModConfigEvent.Loading.class, CelestialConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, CelestialConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, CelestialConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Celestials::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> resetLeftoverRate(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> resetLeftoverRate(e.getServer()));
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
    }

    /**
     * Server start (after a crash) and stop: if DA left the Overworld clock running at another speed and nobody changed
     * it since, put it back to normal. A Chaotic block that is still loaded and set takes it again on its next tick.
     */
    public static void resetLeftoverRate(MinecraftServer server) {
        try {
            var level = server.overworld();
            if (level == null) return;
            CelestialData d = CelestialData.get(server);
            var clock = CelestialTile.worldClock(level);
            float now = server.clockManager().getRate(clock);
            if (CelestialLogic.resetRate(d.appliedRate, now)) {
                server.clockManager().setRate(clock, 1F);
                DraconicAscension.LOG.info("Celestial Manipulator: day speed {}x set by DA put back to 1x", d.appliedRate);
            }
            d.appliedRate = 1F;
            d.speedHolder = "";
            d.lockHolder = "";
            d.changed();
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.warn("Celestial Manipulator: could not check the day speed: {}", ex.toString());
        }
    }
}
