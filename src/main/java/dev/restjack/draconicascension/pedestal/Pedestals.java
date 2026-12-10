package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Portal Pedestal registration (job 05): four tiers, the portal block, block entities, the item's data
 * component, chunk tickets, its own config file. Only called with Draconic Evolution loaded. Screens use the gadget
 * screen packets ({@link dev.restjack.draconicascension.gadget.GadgetNet}).
 */
public final class Pedestals {
    private Pedestals() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** The pedestal's UUID (its points live in PedestalData), stored OP and Rift channel; copied by the loot table and the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DATA = COMPONENTS.register("dislocator_pedestal_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, PedestalBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, PedestalItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Portal Pedestal (#181): Chaotic numbers, free portals. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, PedestalBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = PedestalLogic.TIER_NAMES[t] + "_dislocator_pedestal";
            var block = BLOCKS.register(name, id -> new PedestalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).noOcclusion()
                    .requiresCorrectToolForDrops().lightLevel(s -> 7), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new PedestalItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]).stacksTo(1))));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("dislocator_pedestal");
        CREATIVE = BLOCKS.register(name, id -> new PedestalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).noOcclusion()
                .requiresCorrectToolForDrops().lightLevel(s -> 7), dev.restjack.draconicascension.ui.CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new PedestalItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC).stacksTo(1))));
    }

    /** The portal cell (no item, no drops, can't be broken or pushed). */
    public static final DeferredHolder<Block, PedestalPortalBlock> PORTAL = BLOCKS.register("dislocator_pedestal_portal",
            id -> new PedestalPortalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).noCollision().noLootTable().strength(-1F, 3_600_000F).noOcclusion()
                    .pushReaction(PushReaction.BLOCK).lightLevel(s -> s.getValue(PedestalPortalBlock.OPEN) ? 11 : 7).sound(SoundType.GLASS)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PedestalTile>> TILE = TILES.register("dislocator_pedestal",
            () -> new BlockEntityType<>(PedestalTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PedestalPortalTile>> PORTAL_TILE = TILES.register("dislocator_pedestal_portal",
            () -> new BlockEntityType<>(PedestalPortalTile::new, PORTAL.get()));

    /** Set by the client code: opens the pedestal's full screen (sneak + right-click). No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};
    /** Set by the client code: opens the pedestal's radial wheel (right-click). No-op on a dedicated server. */
    public static Consumer<BlockPos> openWheel = pos -> {};

    /** The block item: the fusion upgrade (lower tier as catalyst) keeps the UUID, so the points and settings come along. */
    public static final class PedestalItem extends ItemBlockBCore implements IFusionDataTransfer {
        PedestalItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(DATA.get());
            if (d != null) result.set(DATA.get(), d);
        }
    }

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfigEvent.Loading.class, PedestalConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, PedestalConfig::onConfig);
        // job 08: point pictures (the client's own settings, and the "arrived at a point" packet)
        modBus.addListener(dev.restjack.draconicascension.picture.PictureNet::register);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(PedestalTickets::register);
        modBus.addListener(Pedestals::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> PedestalTickets.tick());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            PedestalTickets.clear();
            PedestalTravel.clear();
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.automation);
    }
}
