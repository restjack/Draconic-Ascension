package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift charging registration (DA 1.4.0): Rift Charger (Drake, Wyvern, Draconic, Chaotic), the Link Card, the player
 * charging page data, packets, events, server config. One call from DraconicAscension. Only used with Draconic Evolution loaded.
 */
public final class RiftCharge {
    private RiftCharge() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    public static final List<DeferredHolder<Block, ChargerBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** The family part of the block ids ({@code <tier>_rift_charger}, {@code creative_rift_charger}). */
    public static final String FAMILY = "rift_charger";
    /** Creative Rift Charger (#181): Chaotic numbers, charges for free. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, ChargerBlock> CREATIVE;

    static {
        for (int tier = 0; tier < ChargeLogic.TIER_NAMES.length; tier++) {
            int t = tier;
            String name = ChargeLogic.TIER_NAMES[tier] + "_rift_charger";
            var block = BLOCKS.register(name, id -> new ChargerBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                    .strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).requiresCorrectToolForDrops().lightLevel(s -> 9), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ChargerItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id(FAMILY);
        CREATIVE = BLOCKS.register(name, id -> new ChargerBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).requiresCorrectToolForDrops().lightLevel(s -> 9),
                dev.restjack.draconicascension.ui.CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new ChargerItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
    }

    public static final DeferredHolder<Item, LinkCard> LINK_CARD = ITEMS.register("rift_link_card", id -> new LinkCard(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16).rarity(Rarity.UNCOMMON)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargerTile>> TILE = TILES.register("rift_charger",
            () -> new BlockEntityType<>(ChargerTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<MenuType<?>, MenuType<ChargerMenu>> MENU = MENUS.register("rift_charger",
            () -> IMenuTypeExtension.create(ChargerMenu::new));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LinkCard.Data>> CARD = DATA.register("rift_card",
            () -> DataComponentType.<LinkCard.Data>builder().persistent(LinkCard.Data.CODEC).networkSynchronized(LinkCard.Data.STREAM_CODEC).build());
    /** A broken charger's owner settings (like the Ward Crystal's), kept through the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("rift_charger_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ChargeData>> PLAYER_DATA = ATTACHMENTS.register("rift_charging",
            () -> AttachmentType.builder(() -> ChargeData.DEFAULT).serialize(ChargeData.CODEC).copyOnDeath().build());

    /** Charger item: the fusion upgrade (lower tier as catalyst) copies the owner settings onto the higher tier. */
    static final class ChargerItem extends ItemBlockBCore implements IFusionDataTransfer {
        ChargerItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(SETTINGS.get());
            if (d != null) result.set(SETTINGS.get(), d);
        }
    }

    /** Set by the client code: opens the charging page. No-op on a dedicated server. */
    public static Runnable openPage = () -> {};

    public static void register(IEventBus modBus, ModContainer container) {
        // 1.4.0 test builds: both Binding Cards became the one Link Card (their bound data still reads); the aliases come
        // from the rename table (Renames), added below
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(ChargeNet::register);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> ChargerTile.register(e));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(LINK_CARD.get());
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> ChargeService.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ChargeService.clear());
    }
}
