package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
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
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift Vault (job 19, part 1): tiered chests that share one inventory over a channel (scope + 3 colours + tier). Four
 * vault tiers, the Vault Colour Key, three Upgrade Kits, the upgrade cards (run 2g), one block entity, one menu, the server config
 * ({@code draconicascension-server.toml}), the confirm packets and {@code /rift vault}. Recipes are behind the
 * {@code riftVault} switch. Only called with Draconic Evolution loaded.
 */
public final class RiftVaults {
    private RiftVaults() {}

    static final DeferredRegister<Block> BLOCK_REG = DeferredRegister.create(Registries.BLOCK, MODID);
    static final DeferredRegister<Item> ITEM_REG = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** A vault's key, channel, sides and filter; copied by the loot table, carried up by fusion and kits. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> VAULT_DATA = DATA.register("rift_vault_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** An upgrade card's setup (run 2g): the Void card's list and mode, the Push / Pull card's options. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CARD_DATA = DATA.register("rift_vault_card",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** The colour of a Vault Colour Key, 0-15 in dye order. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COLOUR = DATA.register("rift_colour",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 15)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** Part 2: a Vault Tablet's id; its pairs live in {@link RiftTabletData} under it. Not the Portal Tablet's {@code tablet_id}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> TABLET_ID = DATA.register("rift_tablet_id",
            () -> DataComponentType.<java.util.UUID>builder().persistent(net.minecraft.core.UUIDUtil.CODEC).networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC).build());

    /** Sounds (run 2b): DA events whose sounds.json entries point at vanilla sounds, so a resource pack can replace them. */
    public static final DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> SOUND_OPEN = sound("block.rift_vault.open"),
            SOUND_WHOOSH = sound("block.rift_vault.whoosh"), SOUND_CLOSE = sound("block.rift_vault.close"), SOUND_CHIME = sound("block.rift_vault.chime"),
            SOUND_HUM = sound("block.rift_vault.hum"), SOUND_REMOTE = sound("block.rift_vault.remote"), SOUND_UPGRADE = sound("block.rift_vault.upgrade"),
            SOUND_UPGRADE_FILL = sound("block.rift_vault.upgrade_fill"), SOUND_COLOUR = sound("block.rift_vault.colour");

    private static DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> sound(String name) {
        return SOUNDS.register(name, id -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id));
    }

    public static final List<DeferredHolder<Block, VaultBlock>> BLOCKS = new ArrayList<>();
    public static final List<DeferredHolder<Item, VaultItem>> ITEMS = new ArrayList<>();
    /** Creative Vault (#181): a Chaotic vault whose channel holds an endless count per slot. Not in BLOCKS (index = tier). */
    public static final DeferredHolder<Block, VaultBlock> CREATIVE;
    /** Index = the tier the kit makes (1 Wyvern, 2 Draconic, 3 Chaotic); index 0 is null. */
    public static final List<DeferredHolder<Item, VaultKitItem>> KITS = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < VaultLogic.TIERS; tier++) {
            int t = tier;
            String name = VaultLogic.TIER_NAMES[t] + "_rift_vault";
            var block = BLOCK_REG.register(name, id -> new VaultBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.vaultResistance()).noOcclusion().requiresCorrectToolForDrops(), t));
            BLOCKS.add(block);
            ITEMS.add(ITEM_REG.register(name, id -> new VaultItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
        String creativeName = dev.restjack.draconicascension.ui.CreativeTier.id("rift_vault");
        CREATIVE = BLOCK_REG.register(creativeName, id -> new VaultBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.vaultResistance()).noOcclusion().requiresCorrectToolForDrops(),
                VaultLogic.CHAOTIC, true));
        ITEMS.add(ITEM_REG.register(creativeName, id -> new VaultItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
        KITS.add(null);
        for (int tier = 1; tier < VaultLogic.TIERS; tier++) {
            int t = tier;
            KITS.add(ITEM_REG.register(VaultLogic.TIER_NAMES[t] + "_rift_vault_kit", id -> new VaultKitItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]), t)));
        }
    }

    /** Upgrade cards (run 2g), in {@link VaultCards#ALL} order. */
    public static final List<DeferredHolder<Item, VaultCardItem>> CARDS = new ArrayList<>();

    static {
        for (VaultCards.Card c : VaultCards.ALL) {
            Rarity r = c.isStack() ? new Rarity[]{Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC}[c.tier()] : Rarity.UNCOMMON;
            CARDS.add(ITEM_REG.register(c.itemName(), id -> new VaultCardItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))
                    .rarity(r).stacksTo(16), c)));
        }
    }

    /** The card item of {@code card}. */
    public static VaultCardItem cardItem(VaultCards.Card card) {
        return CARDS.get(VaultCards.ALL.indexOf(card)).get();
    }

    /** Part 2: the Vault Tablet, Drake to Chaotic (index = tier). */
    public static final List<DeferredHolder<Item, RiftTabletItem>> TABLETS = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < VaultLogic.TIERS; tier++) {
            int t = tier;
            TABLETS.add(ITEM_REG.register(VaultLogic.TIER_NAMES[t] + "_rift_tablet", id -> new RiftTabletItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]).stacksTo(1), t)));
        }
    }

    /** Part 2: the Vault Terminal, a wall panel. */
    public static final DeferredHolder<Block, RiftTerminalBlock> TERMINAL = BLOCK_REG.register("rift_terminal", id -> new RiftTerminalBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                    .strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance()).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Item, ItemBlockBCore> TERMINAL_ITEM = ITEM_REG.register("rift_terminal",
            id -> new ItemBlockBCore(TERMINAL.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftTerminalTile>> TERMINAL_TILE = TILES.register("rift_terminal",
            () -> new BlockEntityType<>(RiftTerminalTile::new, TERMINAL.get()));

    public static final DeferredHolder<Item, ColourKeyItem> COLOUR_KEY = ITEM_REG.register("rift_colour_key",
            id -> new ColourKeyItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VaultTile>> TILE = TILES.register("rift_vault",
            () -> new BlockEntityType<>(VaultTile::new, java.util.stream.Stream.concat(BLOCKS.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<VaultMenu>> MENU = MENUS.register("rift_vault",
            () -> IMenuTypeExtension.create(VaultMenu::new));

    /** The block item: a fusion upgrade (lower tier as catalyst) keeps the key and settings. */
    public static final class VaultItem extends ItemBlockBCore implements IFusionDataTransfer {
        VaultItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(VAULT_DATA.get());
            if (d != null) result.set(VAULT_DATA.get(), d);
        }
    }

    public static Component tierName(int tier) {
        return Component.translatable("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[VaultLogic.tier(tier)]);
    }

    public static void register(IEventBus modBus, ModContainer container) {
        // run 2e: each player's own screen settings (show the channel box)
        modBus.addListener(ModConfigEvent.Loading.class, VaultConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, VaultConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, VaultConfig::onUnload);
        BLOCK_REG.register(modBus);
        ITEM_REG.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(RiftVaults::capabilities);
        modBus.addListener(VaultNet::register);
        modBus.addListener(RiftRemote::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                ITEMS.forEach(item -> e.accept(item.get()));
                e.accept(TERMINAL_ITEM.get());
            }
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) TABLETS.forEach(item -> e.accept(item.get()));
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) CARDS.forEach(item -> e.accept(item.get()));
            // the 16 colour keys (white is the plain item, which our own tab lists already)
            boolean ours = e.getTabKey().identifier().getNamespace().equals(MODID);
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES || ours)
                for (int c = ours ? 1 : 0; c < VaultKey.COLOURS; c++) e.accept(ColourKeyItem.of(c));
        });
        VaultNetwork.register();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> VaultCommands.register(e.getDispatcher()));
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), VaultTile::handler);
        // run 2g: the Push / Pull card's power, from a cable (only while the channel has the card set to Cable)
        event.registerBlockEntity(com.brandon3055.brandonscore.capability.CapabilityOP.OP, TILE.get(), (t, side) -> t.energyPort());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energyPort());
        // part 2: the terminal runs on cable power; the tablet charges like the Portal Tablet (receive only) and fits a charm slot
        event.registerBlockEntity(com.brandon3055.brandonscore.capability.CapabilityOP.OP, TERMINAL_TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TERMINAL_TILE.get(), (t, side) -> t.energy);
        for (DeferredHolder<Item, RiftTabletItem> holder : TABLETS) {
            RiftTabletItem item = holder.get();
            event.registerItem(com.brandon3055.brandonscore.capability.CapabilityOP.ITEM, (stack, access) -> new dev.restjack.draconicascension.tablet.TabletEnergy(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> dev.restjack.draconicascension.tablet.TabletEnergy.fe(item, access), item);
            com.brandon3055.draconicevolution.integration.equipment.EquipmentManager.registerCapability(event, item);
        }
    }
}
