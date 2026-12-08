package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.BreakTimes;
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

    /** Index = Rift tier: drake, wyvern, draconic, chaotic, creative. */
    public static final List<DeferredHolder<Block, RiftCrystalBlock>> CRYSTALS = new ArrayList<>();
    /**
     * The old Rift Meter block (the only device left after the rework: Relay, Cell and Alarm were removed). Since #107
     * the Monitor watches channels: this block stays registered, hidden (no item, tab, recipe or JEI entry), only so a
     * placed Meter's tile loads and hands its settings to the Monitor that replaces it ({@code Migrations.handovers}).
     * Its item id is an alias of the Monitor item ({@code DraconicAscension.aliasHandedOver}).
     */
    public static final DeferredHolder<Block, RiftDeviceBlock> METER;
    public static final List<DeferredHolder<Item, ? extends Item>> TAB = new ArrayList<>();
    /**
     * #128: the old Creative Rift Void Crystal item (id kept, hidden: no tab, no JEI, no recipe). It places a Creative
     * Rift Crystal in Void mode. The old block id is an alias of the Creative Rift Crystal ({@code Migrations.merges}).
     */
    public static final DeferredHolder<Item, RiftItems.OldVoidItem> OLD_VOID_ITEM;

    private static String crystalName(int tier) {
        return RiftLogic.TIER_NAMES[tier] + "_rift_crystal";
    }

    static {
        // Break time: the crystal table (#142); creative breaks like Chaotic (survival test worlds)
        for (int tier = 0; tier < 5; tier++) {
            int t = tier;
            String name = crystalName(tier);
            var block = BLOCKS.register(name, id -> new RiftCrystalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 9), t));
            CRYSTALS.add(block);
            TAB.add(ITEMS.register(name, id -> new RiftItems.BlockItem(block.get(), props(id).rarity(t >= RiftLogic.CHAOTIC ? Rarity.EPIC : t >= RiftLogic.DRACONIC ? Rarity.RARE : Rarity.UNCOMMON))));
        }
        // The Creative Rift Void Crystal became the Creative Rift Crystal's Void mode (#128); its old item stays, hidden
        OLD_VOID_ITEM = ITEMS.register("creative_rift_void_crystal", id -> new RiftItems.OldVoidItem(CRYSTALS.get(RiftLogic.CREATIVE).get(), props(id).rarity(Rarity.EPIC)));
        METER = BLOCKS.register("rift_meter", id -> new RiftDeviceBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_PURPLE).strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance()).requiresCorrectToolForDrops().lightLevel(s -> 4)));
        // #107: no "rift_meter" item any more; the id is an alias of the Monitor item (DAContent)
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

    public static final DeferredHolder<Item, RiftItems.Upgrade> UPGRADE = item("rift_dimensional_upgrade", RiftItems.Upgrade::new, 16);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftCrystalTile>> CRYSTAL_TILE = TILES.register("rift_crystal",
            () -> new BlockEntityType<>(RiftCrystalTile::new, CRYSTALS.stream().map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftDeviceTile>> DEVICE_TILE = TILES.register("rift_device",
            () -> new BlockEntityType<>(RiftDeviceTile::new, METER.get()));

    /** A broken crystal's / device's settings and channel (and a cell's energy), like a shulker box's contents (#20, #33). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("rift_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** Set by the client: opens the screen for the Rift block at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    public static void register(ModContainer container, IEventBus modBus) {
        RiftConfig.register(container, modBus);
        // DA 1.4.0 test builds: the Rift Gate became the Basic (now Drake) Rift Crystal; Relay and Alarm became the Meter
        // (its alarm); the Cell became the Compact Energy Core's "Channel storage". Those aliases come from the rename
        // table (dev.restjack.draconicascension.Renames), added below and in Gadgets (the Cell's target lives there).
        // Keystone, Key and Rift Binder were dropped (Public + allow list; Draconic's own Crystal Binder): old stacks load as air
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasMerged(BLOCKS); // #128: creative_rift_void_crystal -> creative_rift_crystal
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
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
        // Audit #4: a Crystal Binder may only bind or link a Rift Crystal the player may edit. Runs before DE's binder
        // handler (it skips cancelled events), on the server only: the server decides, the client shows nothing extra.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, (net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
            if (!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)) return;
            if (!(e.getItemStack().getItem() instanceof com.brandon3055.draconicevolution.api.energy.ICrystalBinder)) return;
            if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof RiftCrystalTile t) || RiftUi.canEdit(t, p)) return;
            e.setCanceled(true);
            Feedback.bar(p, dev.restjack.draconicascension.team.TeamAccess.blocked(t.ownerName())); // issue #14
        });
    }

    /** Cables reach a crystal only through its push / pull faces (#11). Devices have no energy port. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, CRYSTAL_TILE.get(), RiftCrystalTile::cap);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CRYSTAL_TILE.get(), (t, side) -> asHandler(t.cap(side)));
    }

    private static net.neoforged.neoforge.transfer.energy.EnergyHandler asHandler(Object o) {
        return o instanceof net.neoforged.neoforge.transfer.energy.EnergyHandler h ? h : null;
    }

    static TechLevel techOf(int tier) {
        return TechLevel.byIndex(Math.min(3, tier));
    }
}
