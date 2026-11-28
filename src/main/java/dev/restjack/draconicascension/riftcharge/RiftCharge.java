package dev.restjack.draconicascension.riftcharge;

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
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift charging registration (DA 1.4.0, design items 41-53): Rift Charger (3 tiers), Binding Cards (Local,
 * Dimensional) + copy recipe, the player charging page data, Rift Link module, packets, events, server config.
 * One call from DraconicAscension. Only used with Draconic Evolution loaded (everything here references DE / BC).
 */
public final class RiftCharge {
    private RiftCharge() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);

    public static final List<DeferredHolder<Block, ChargerBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();

    static {
        float[][] strength = {{5F, 16F}, {8F, 32F}, {12F, 64F}}; // DE's Wyvern / Draconic / Chaotic crystals
        for (int tier = 0; tier < 3; tier++) {
            int t = tier;
            String name = ChargeLogic.TIER_NAMES[tier] + "_rift_charger";
            var block = BLOCKS.register(name, id -> new ChargerBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                    .strength(strength[t][0], strength[t][1]).requiresCorrectToolForDrops().lightLevel(s -> 9), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ChargerItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
    }

    public static final DeferredHolder<Item, BindingCard> LOCAL_CARD = ITEMS.register("rift_binding_card", id -> new BindingCard(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16), ChargeLogic.Kind.LOCAL));
    public static final DeferredHolder<Item, BindingCard> DIMENSIONAL_CARD = ITEMS.register("dimensional_binding_card", id -> new BindingCard(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16).rarity(Rarity.EPIC), ChargeLogic.Kind.DIMENSIONAL));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargerTile>> TILE = TILES.register("rift_charger",
            () -> new BlockEntityType<>(ChargerTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));
    public static final DeferredHolder<MenuType<?>, MenuType<ChargerMenu>> MENU = MENUS.register("rift_charger",
            () -> IMenuTypeExtension.create(ChargerMenu::new));
    /** The Rift Crystal's charge / discharge slots (#53). */
    public static final DeferredHolder<MenuType<?>, MenuType<RiftSlotsMenu>> SLOTS_MENU = MENUS.register("rift_crystal_slots",
            () -> IMenuTypeExtension.create(RiftSlotsMenu::new));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BindingCard.Data>> CARD = DATA.register("rift_card",
            () -> DataComponentType.<BindingCard.Data>builder().persistent(BindingCard.Data.CODEC).networkSynchronized(BindingCard.Data.STREAM_CODEC).build());
    /** A broken charger's owner settings (like the Ward Crystal's), kept through the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("rift_charger_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ChargeData>> PLAYER_DATA = ATTACHMENTS.register("rift_charging",
            () -> AttachmentType.builder(() -> ChargeData.DEFAULT).serialize(ChargeData.CODEC).copyOnDeath().build());

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CardCopyRecipe>> CARD_COPY = SERIALIZERS.register("rift_card_copy",
            () -> CardCopyRecipe.SERIALIZER);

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
        container.registerConfig(ModConfig.Type.SERVER, ChargeConfig.SPEC, MODID + "-rift-charging.toml");
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        ATTACHMENTS.register(modBus);
        SERIALIZERS.register(modBus);
        RiftLink.register(modBus);
        modBus.addListener(ChargeNet::register);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> ChargerTile.register(e));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(LOCAL_CARD.get());
                e.accept(DIMENSIONAL_CARD.get());
                RiftLink.ITEM_LIST.forEach(item -> e.accept(item.get()));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> ChargeService.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ChargeService.clear());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BindRequests.commands(e));
    }
}
