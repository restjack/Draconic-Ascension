package dev.restjack.draconicascension.lance;

import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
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

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chaos Lance registration (#374): four items {@code <tier>_chaos_lance} (Drake, Wyvern, Draconic, Chaotic), the
 * {@code lance_op} charge component, OP / FE capabilities (receive only, so Rift charging fills it), the per-player
 * cooldown (never saved) and the shot packet ({@link LanceNet}). Numbers in [chaosLance] of the server config; recipes
 * behind the {@code chaosLance} feature switch, the items are always registered. Only called with Draconic Evolution loaded.
 * <p>#428: and {@link #CREATIVE}, the Creative Chaos Lance: creative tabs only, no recipe, no charge (no energy
 * capabilities, so chargers leave it alone).
 */
public final class ChaosLances {
    private ChaosLances() {}

    /** The feature switch key. */
    public static final String FEATURE = "chaosLance";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** The lance's charge, OP (synced so the bar and tooltip show it on the client). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> OP = COMPONENTS.register("lance_op",
            () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    /** One player's lance times (game times; {@link Long#MIN_VALUE} for never). */
    public static final class State {
        public long lastShot = Long.MIN_VALUE, lastFail = Long.MIN_VALUE;
    }

    /** Per-player cooldown, shared by every lance the player holds. No serializer and no copy handler: never saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> STATE = ATTACHMENTS.register("lance_state",
            () -> AttachmentType.builder(State::new).build());

    /** ITEM_LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Item, ChaosLanceItem>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < LanceMath.TIERS; tier++) {
            int t = tier;
            ITEM_LIST.add(ITEMS.register(LanceMath.TIER_NAMES[t] + "_chaos_lance", id -> new ChaosLanceItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]).stacksTo(1).fireResistant(), t)));
        }
    }

    /**
     * #428: the Creative Chaos Lance: its own numbers ({@link LanceConfig#creative()}, never below the Chaotic lance's),
     * no energy cost and a wait from the config (none by default). Creative tabs only; no recipe makes it.
     */
    public static final DeferredHolder<Item, ChaosLanceItem> CREATIVE = ITEMS.register("creative_chaos_lance", id -> new ChaosLanceItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.EPIC).stacksTo(1).fireResistant(),
            LanceMath.CHAOTIC, true));

    /** The player's state, made on first use. */
    static State of(Entity e) {
        return e.getData(STATE.get());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, LanceConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, LanceConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, LanceConfig::onUnload);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(ChaosLances::capabilities);
        modBus.addListener(LanceNet::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.COMBAT) return;
            ITEM_LIST.forEach(item -> e.accept(item.get()));
            e.accept(CREATIVE.get()); // #428
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (DeferredHolder<Item, ChaosLanceItem> holder : ITEM_LIST) {
            ChaosLanceItem item = holder.get();
            event.registerItem(CapabilityOP.ITEM, (stack, access) -> new LanceEnergy(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new LanceEnergy.Fe(item, access), item);
        }
    }
}
