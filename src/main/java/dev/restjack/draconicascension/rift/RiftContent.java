package dev.restjack.draconicascension.rift;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift registration (DA 1.4.0, rift/core): crystals, devices, items, tiles, components, packets, commands,
 * the chunk-ticket controller and the engine. One call from DraconicAscension: {@link #register}.
 */
public final class RiftContent {
    private RiftContent() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Index = Rift tier: basic, wyvern, draconic, chaotic, creative. */
    public static final List<DeferredHolder<Block, RiftCrystalBlock>> CRYSTALS = new ArrayList<>();
    /** Index = device kind - 1: relay, cell, alarm, meter. */
    public static final List<DeferredHolder<Block, RiftDeviceBlock>> DEVICES = new ArrayList<>();
    public static final List<DeferredHolder<Item, ? extends Item>> TAB = new ArrayList<>();
    public static final DeferredHolder<Block, RiftCrystalBlock> VOID;

    private static String crystalName(int tier) {
        return RiftLogic.TIER_NAMES[tier] + "_rift_crystal";
    }

    static {
        float[][] strength = {{3F, 8F}, {5F, 16F}, {8F, 32F}, {12F, 64F}, {12F, 64F}}; // creative breaks like Chaotic (survival test worlds)
        for (int tier = 0; tier < 5; tier++) {
            int t = tier;
            String name = crystalName(tier);
            var block = BLOCKS.register(name, id -> new RiftCrystalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).strength(strength[t][0], strength[t][1]).noOcclusion().lightLevel(s -> 9), t));
            CRYSTALS.add(block);
            TAB.add(ITEMS.register(name, id -> new RiftItems.BlockItem(block.get(), props(id).rarity(t >= RiftLogic.CHAOTIC ? Rarity.EPIC : t >= RiftLogic.DRACONIC ? Rarity.RARE : Rarity.UNCOMMON))));
        }
        // Rift Void Crystal: creative tier, destroys what it gets (dev / testing trash can); no recipe
        VOID = BLOCKS.register("creative_rift_void_crystal", id -> new RiftCrystalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_BLACK).strength(12F, 64F).noOcclusion().lightLevel(s -> 9), RiftLogic.CREATIVE, true));
        TAB.add(ITEMS.register("creative_rift_void_crystal", id -> new RiftItems.BlockItem(VOID.get(), props(id).rarity(Rarity.EPIC))));
        for (int kind = 1; kind <= 4; kind++) {
            int k = kind;
            String name = "rift_" + RiftLogic.KIND_NAMES[kind];
            var block = BLOCKS.register(name, id -> new RiftDeviceBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).strength(5F, 16F).lightLevel(s -> 4), k));
            DEVICES.add(block);
            TAB.add(ITEMS.register(name, id -> new RiftItems.BlockItem(block.get(), props(id))));
        }
    }

    private static Item.Properties props(net.minecraft.resources.Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
    }

    private static Item.Properties plain(net.minecraft.resources.Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
    }

    private static <T extends Item> DeferredHolder<Item, T> item(String name, Function<Item.Properties, T> f, int stack) {
        DeferredHolder<Item, T> h = ITEMS.register(name, id -> f.apply(plain(id).stacksTo(stack)));
        TAB.add(h);
        return h;
    }

    public static final DeferredHolder<Item, RiftItems.Keystone> KEYSTONE = item("rift_keystone", RiftItems.Keystone::new, 16);
    public static final DeferredHolder<Item, RiftItems.Key> KEY = item("rift_key", RiftItems.Key::new, 1);
    public static final DeferredHolder<Item, RiftItems.Upgrade> UPGRADE = item("rift_dimensional_upgrade", RiftItems.Upgrade::new, 16);
    public static final DeferredHolder<Item, RiftItems.Binder> BINDER = item("rift_binder", RiftItems.Binder::new, 1);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftCrystalTile>> CRYSTAL_TILE = TILES.register("rift_crystal",
            () -> new BlockEntityType<>(RiftCrystalTile::new, java.util.stream.Stream.concat(CRYSTALS.stream(), java.util.stream.Stream.of(VOID)).map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftDeviceTile>> DEVICE_TILE = TILES.register("rift_device",
            () -> new BlockEntityType<>(RiftDeviceTile::new, DEVICES.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    /** A broken crystal's / device's settings and channel (and a cell's energy), like a shulker box's contents (#20, #33). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("rift_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** A Key's channel, name and key code (#31). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> KEY_DATA = DATA.register("rift_key",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** Set by the client: opens the screen for the Rift block at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    public static void register(ModContainer container, IEventBus modBus) {
        RiftConfig.register(container, modBus);
        // DA 1.4.0: the Rift Gate became the Basic Rift Crystal; worlds from the first test builds keep their Gates
        for (var r : List.of(BLOCKS, ITEMS))
            r.addAlias(net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, "rift_gate"), net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, "basic_rift_crystal"));
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(RiftNet::register);
        modBus.addListener(RiftTickets::register);
        modBus.addListener(RiftContent::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) TAB.forEach(i -> e.accept(i.get()));
        });
        RiftEngine.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RiftCommands.register(e.getDispatcher()));
    }

    /** Cables reach a crystal only through its push / pull faces (#11). Devices have no energy port. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, CRYSTAL_TILE.get(), RiftCrystalTile::cap);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CRYSTAL_TILE.get(), (t, side) -> asHandler(t.cap(side)));
        // #53 slots for hoppers / pipes: chargeable items into 0, batteries into 1; full items / empty batteries out
        event.registerBlockEntity(Capabilities.Item.BLOCK, CRYSTAL_TILE.get(),
                (t, side) -> new net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper(t.slots(), side));
    }

    private static net.neoforged.neoforge.transfer.energy.EnergyHandler asHandler(Object o) {
        return o instanceof net.neoforged.neoforge.transfer.energy.EnergyHandler h ? h : null;
    }

    static TechLevel techOf(int tier) {
        return TechLevel.byIndex(Math.min(3, tier));
    }
}
