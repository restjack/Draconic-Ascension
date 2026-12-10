package dev.restjack.draconicascension.gadget;

import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.CreativeTier;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.compactcore.CompactCoreBlock;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.riftmagnet.MagnetBlock;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * DA 1.4.0 gadgets: Compact Energy Core (#65; Drake to Chaotic since #116) and Rift Magnet (#54; Drake to Chaotic since #121).
 * Registration, data components, capabilities and the shared screen packets. Only called with Draconic Evolution loaded.
 */
public final class Gadgets {
    private Gadgets() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Energy + faces + redstone of a broken core; copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CORE_DATA = DATA.register("compact_core_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** Settings, XP and energy of a broken magnet (the item buffer drops instead). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> MAGNET_DATA = DATA.register("rift_magnet_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, CompactCoreBlock>> CORES = new ArrayList<>();
    public static final List<DeferredHolder<Block, MagnetBlock>> MAGNETS = new ArrayList<>();
    public static final List<DeferredHolder<Item, GadgetItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Compact Energy Core (#181): Chaotic numbers, endless storage. Not in CORES (index = tier). */
    public static final DeferredHolder<Block, CompactCoreBlock> CREATIVE_CORE;

    static {
        // Compact Energy Cores on the DA tier scale, 0 Drake to 3 Chaotic (#116); CORES.get(tier). The tier lives in the
        // block id only, so the old Wyvern / Draconic / Chaotic ids keep their tier.
        for (int tier = 0; tier < GadgetConfig.CORE_TIERS.length; tier++) {
            int t = tier;
            String core = GadgetConfig.CORE_TIERS[t] + "_compact_energy_core";
            var cb = BLOCKS.register(core, id -> new CompactCoreBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_ORANGE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).requiresCorrectToolForDrops()
                    .lightLevel(s -> 2 + 3 * t), t));
            CORES.add(cb);
            ITEM_LIST.add(ITEMS.register(core, id -> new GadgetItem(cb.get(), props(id), CORE_DATA)));
        }
        String creativeCore = CreativeTier.id("compact_energy_core");
        CREATIVE_CORE = BLOCKS.register(creativeCore, id -> new CompactCoreBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_ORANGE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).requiresCorrectToolForDrops()
                .lightLevel(s -> 2 + 3 * CreativeTier.TIER), CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(creativeCore, id -> new GadgetItem(CREATIVE_CORE.get(), props(id).rarity(net.minecraft.world.item.Rarity.EPIC), CORE_DATA)));
        // Rift Magnets on the DA tier scale, 0 Drake to 3 Chaotic (#121); MAGNETS.get(tier). The tier lives in the block id
        // only, so the old Wyvern / Draconic / Chaotic ids keep their tier.
        for (int tier = 0; tier < GadgetConfig.MAGNET_TIERS.length; tier++) {
            int t = tier;
            String magnet = GadgetConfig.MAGNET_TIERS[t] + "_rift_magnet";
            var mb = BLOCKS.register(magnet, id -> new MagnetBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(s -> 7), t));
            MAGNETS.add(mb);
            ITEM_LIST.add(ITEMS.register(magnet, id -> new GadgetItem(mb.get(), props(id), MAGNET_DATA)));
        }
    }

    private static Item.Properties props(net.minecraft.resources.Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompactCoreTile>> TILE_CORE = TILES.register("compact_energy_core",
            () -> new BlockEntityType<>(CompactCoreTile::new, java.util.stream.Stream.concat(CORES.stream(), java.util.stream.Stream.of(CREATIVE_CORE)).map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MagnetTile>> TILE_MAGNET = TILES.register("rift_magnet",
            () -> new BlockEntityType<>(MagnetTile::new, MAGNETS.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    /** Set by the client code: opens the screen for the gadget at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    /**
     * The block item: the fusion upgrade (lower tier as catalyst) copies the saved settings and energy onto the result.
     * Also the item of other tiered blocks that keep their settings in one item component (#106: Field and Solar
     * Crystals).
     */
    public static final class GadgetItem extends ItemBlockBCore implements IFusionDataTransfer {
        private final Supplier<DataComponentType<CustomData>> data;

        public GadgetItem(Block block, Item.Properties properties, Supplier<DataComponentType<CustomData>> data) {
            super(block, properties);
            this.data = data;
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(data.get());
            if (d != null) result.set(data.get(), d);
        }
    }

    public static void register(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        // Field Crystal box radius limit per tier from the config (fieldCrystal.*MaxRadius)
        dev.restjack.draconicascension.fieldcrystal.FieldLogic.radiusSource = t -> GadgetConfig.get(GadgetConfig.FIELD_RADIUS[t]);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(GadgetNet::register);
        modBus.addListener(Gadgets::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE_CORE.get(), (t, side) -> t.handler(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE_CORE.get(), (t, side) -> t.handler(side));
        event.registerBlockEntity(CapabilityOP.OP, TILE_MAGNET.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE_MAGNET.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE_MAGNET.get(), (t, side) -> t.automation);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TILE_MAGNET.get(), (t, side) -> t.fluid());
    }
}
