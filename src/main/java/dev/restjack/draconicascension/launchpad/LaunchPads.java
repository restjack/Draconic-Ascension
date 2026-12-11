package dev.restjack.draconicascension.launchpad;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.CreativeTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Launch Pad registration (#357): four tiers (Drake, Wyvern, Draconic, Chaotic) and a Creative pad, one block entity
 * (the energy buffer), the per-entity launch state (never saved) and the fall guard's events. Numbers in [launchPad] of
 * the server config; recipes behind the {@code launchPad} feature switch. Only called with Draconic Evolution loaded.
 */
public final class LaunchPads {
    private LaunchPads() {}

    /** The feature switch key. */
    public static final String FEATURE = "launchPad";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** Per-entity cooldown, "no power" gap and fall guard. No serializer and no copy handler: never saved, gone on death. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LaunchGuard.State>> STATE = ATTACHMENTS.register("launch_pad_state",
            () -> AttachmentType.builder(LaunchGuard.State::new).build());

    /** LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Block, LaunchPadBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** Creative Launch Pad (#181 rules): the Chaotic numbers, no energy. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, LaunchPadBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < LaunchMath.TIERS; tier++) {
            int t = tier;
            String name = LaunchMath.TIER_NAMES[t] + "_launch_pad";
            var block = BLOCKS.register(name, id -> new LaunchPadBlock(props(id, t), t, false));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(), item(id).rarity(rarity[t]))));
        }
        String name = CreativeTier.id("launch_pad");
        CREATIVE = BLOCKS.register(name, id -> new LaunchPadBlock(props(id, BreakTimes.CREATIVE), CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(CREATIVE.get(), item(id).rarity(Rarity.EPIC))));
    }

    private static BlockBehaviour.Properties props(Identifier id, int breakRow) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(breakRow), BreakTimes.Table.MACHINE.resistance(breakRow))
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4);
    }

    private static Item.Properties item(Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchPadTile>> TILE = TILES.register("launch_pad",
            () -> new BlockEntityType<>(LaunchPadTile::new, Stream.concat(BLOCK_LIST.stream(), Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, LaunchConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, LaunchConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, LaunchConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(LaunchPads::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        NeoForge.EVENT_BUS.addListener(LivingFallEvent.class, LaunchGuard::onFall);
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, LaunchGuard::onDamage);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energy);
    }
}
