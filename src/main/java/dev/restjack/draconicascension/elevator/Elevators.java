package dev.restjack.draconicascension.elevator;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.CreativeTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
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
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Elevator Crystal registration (#358): four tiers (Drake, Wyvern, Draconic, Chaotic) and a Creative one, one block
 * entity (the energy buffer), the per-player state (never saved) and the jump / sneak packet. Numbers in [elevator] of
 * the server config; recipes behind the {@code elevator} feature switch. Only called with Draconic Evolution loaded.
 */
public final class Elevators {
    private Elevators() {}

    /** The feature switch key. */
    public static final String FEATURE = "elevator";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** One player's elevator times (game times; {@link Long#MIN_VALUE} for never). */
    public static final class State {
        public long lastUse = Long.MIN_VALUE, lastTry = Long.MIN_VALUE, lastFail = Long.MIN_VALUE;
    }

    /** Per-player cooldown and refusal gap. No serializer and no copy handler: never saved, gone on death. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> STATE = ATTACHMENTS.register("elevator_state",
            () -> AttachmentType.builder(State::new).build());

    /** BLOCK_LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Block, ElevatorBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** Creative Elevator Crystal (#181 rules): the Chaotic range, no energy. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, ElevatorBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < ElevatorMath.TIERS; tier++) {
            int t = tier;
            String name = ElevatorMath.TIER_NAMES[t] + "_elevator_crystal";
            var block = BLOCKS.register(name, id -> new ElevatorBlock(props(id, t), t, false));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(), item(id).rarity(rarity[t]))));
        }
        String name = CreativeTier.id("elevator_crystal");
        CREATIVE = BLOCKS.register(name, id -> new ElevatorBlock(props(id, BreakTimes.CREATIVE), CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(CREATIVE.get(), item(id).rarity(Rarity.EPIC))));
    }

    private static BlockBehaviour.Properties props(Identifier id, int breakRow) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(breakRow), BreakTimes.Table.MACHINE.resistance(breakRow))
                .requiresCorrectToolForDrops().lightLevel(s -> 4);
    }

    private static Item.Properties item(Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElevatorTile>> TILE = TILES.register("elevator_crystal",
            () -> new BlockEntityType<>(ElevatorTile::new, Stream.concat(BLOCK_LIST.stream(), Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    /** The player's state, made on first use. */
    static State of(Entity e) {
        return e.getData(STATE.get());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, ElevatorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, ElevatorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, ElevatorConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(Elevators::capabilities);
        modBus.addListener(ElevatorNet::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> { // after the Launch Pads (registered before us)
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energy);
    }
}
