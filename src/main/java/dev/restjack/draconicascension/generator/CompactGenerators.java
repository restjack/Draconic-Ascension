package dev.restjack.draconicascension.generator;

import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.CreativeTier;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Compact Generator registration: four tiers (Drake, Wyvern, Draconic, Chaotic), one block entity, one menu, its own
 * config file and the fluid fuel data map. Only called with Draconic Evolution loaded.
 */
public final class CompactGenerators {
    private CompactGenerators() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Mode, redstone, energy and tank of a broken generator; copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> GEN_DATA = DATA.register("compact_generator_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** A fluid's fuel value: burn ticks per mB (lava 20). data/&lt;ns&gt;/data_maps/fluid/fluid_fuels.json. */
    public record FluidFuel(int burnTicksPerMb) {
        public static final Codec<FluidFuel> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 1_000_000).fieldOf("burn_ticks_per_mb").forGetter(FluidFuel::burnTicksPerMb)).apply(i, FluidFuel::new));
    }

    public static final DataMapType<Fluid, FluidFuel> FLUID_FUELS = DataMapType.builder(
            Identifier.fromNamespaceAndPath(MODID, "fluid_fuels"), Registries.FLUID, FluidFuel.CODEC).synced(FluidFuel.CODEC, false).build();

    public static final List<DeferredHolder<Block, CompactGeneratorBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, GeneratorItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Compact Generator (#181): Chaotic numbers, endless output, no fuel. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, CompactGeneratorBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = GeneratorLogic.TIER_NAMES[t] + "_compact_generator";
            var block = BLOCKS.register(name, id -> new CompactGeneratorBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).noOcclusion().requiresCorrectToolForDrops(), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new GeneratorItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
        String name = CreativeTier.id("compact_generator");
        CREATIVE = BLOCKS.register(name, id -> new CompactGeneratorBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).noOcclusion().requiresCorrectToolForDrops(),
                CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new GeneratorItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompactGeneratorTile>> TILE = TILES.register("compact_generator",
            () -> new BlockEntityType<>(CompactGeneratorTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<GeneratorMenu>> MENU = MENUS.register("compact_generator",
            () -> IMenuTypeExtension.create(GeneratorMenu::new));

    /** The block item: the fusion upgrade (lower tier as catalyst) copies the saved settings onto the result. */
    public static final class GeneratorItem extends ItemBlockBCore implements IFusionDataTransfer {
        GeneratorItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(GEN_DATA.get());
            if (d != null) result.set(GEN_DATA.get(), d);
        }
    }

    public static void register(IEventBus modBus, ModContainer container) {
        // SERVER: lives in config/ (NeoForge 26.1) and NeoForge syncs it to every client on login and reload,
        // so screens, tooltips and Jade show the server's numbers, not each player's own copy.
        modBus.addListener(ModConfigEvent.Loading.class, GeneratorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, GeneratorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, GeneratorConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        modBus.addListener((RegisterDataMapTypesEvent e) -> e.register(FLUID_FUELS));
        modBus.addListener(CompactGenerators::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.automation);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TILE.get(), (t, side) -> t.fluidHandler());
    }
}
