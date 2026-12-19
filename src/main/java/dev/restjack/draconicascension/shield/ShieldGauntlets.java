package dev.restjack.draconicascension.shield;

import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.mojang.serialization.Codec;
import dev.restjack.draconicascension.CreativeCharged;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * Shield Gauntlet registration (#500): four items {@code <tier>_shield_gauntlet} (Drake (#602), Wyvern, Draconic, Chaotic), the
 * {@code shield_op} charge component, the {@code shield_mode} look component (synced; only on the working gauntlet, #501), OP / FE
 * capabilities (receive only, so chargers fill it), the per-player shield state (never saved), the dome packet
 * ({@link ShieldNet}) and the server events ({@link ShieldService}). Numbers in [shieldGauntlet] of the server config;
 * recipes behind the {@code shieldGauntlet} feature switch, the items are always registered (as every DA feature).
 * <p>
 * Curios stays optional: the item tag {@code curios:hands} and the {@code hands} slot for players
 * ({@code data/draconicascension/curios/entities/shield_gauntlet.json}) are plain data files; the server finds a worn
 * gauntlet through Brandon's Core's equipment manager (see {@link ShieldService#worn}). Only called with Draconic
 * Evolution loaded.
 */
public final class ShieldGauntlets {
    private ShieldGauntlets() {}

    /** The feature switch key. */
    public static final String FEATURE = "shieldGauntlet";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** The gauntlet's charge, OP (synced so the bar and tooltip show it on the client). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> OP = COMPONENTS.register("shield_op",
            () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    /**
     * The worn gauntlet's look for its tooltip ({@link ShieldService#look}). Synced, and it has a codec (#501): on 26.1 every
     * client container click hashes the stacks with the saved codec, so a component without one made every click on the
     * gauntlet fail. It is only on the gauntlet that works now: {@link ShieldService#release} takes it off when the
     * gauntlet comes off, is swapped or its wearer logs out (before the player is saved), the rescan takes it off worn
     * gauntlets that don't work, and {@link ShieldGauntletItem#inventoryTick} off gauntlets in the inventory.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MODE = COMPONENTS.register("shield_mode",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** Step 2: the wearer turned reflect on for this gauntlet (sneak + the Shield options key; Draconic and Chaotic). Saved. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> REFLECT = COMPONENTS.register("shield_reflect",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** Step 2: who passes as a friend ({@link ShieldRules.Friends} bits), set with the Shield options key. Saved; unset: the server default. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FRIENDS = COMPONENTS.register("shield_friends",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** #506: the settings screen's choices ({@link ShieldOptions}: on / off, size, pulse on hit, edge damage, look, ground ring). Saved. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ShieldOptions>> OPTIONS = COMPONENTS.register("shield_options",
            () -> DataComponentType.<ShieldOptions>builder().persistent(ShieldOptions.CODEC).networkSynchronized(ShieldOptions.STREAM).build());

    /**
     * #506: the edge's damage type ({@code data/draconicascension/damage_type/shield_edge.json}; in the
     * {@code minecraft:no_knockback} tag, as the shield already pushes the mob out). Death message
     * {@code death.attack.draconicascension.shield_edge}.
     */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> EDGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, "shield_edge"));

    /** Per-player shield state. No serializer and no copy handler: never saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ShieldService.State>> STATE = ATTACHMENTS.register("shield_state",
            () -> AttachmentType.builder(ShieldService.State::new).build());

    /** ITEM_LIST.get(tier), 0 Drake to 3 Chaotic ({@link ShieldMath#DRAKE} .. {@link ShieldMath#CHAOTIC}). */
    public static final List<DeferredHolder<Item, ShieldGauntletItem>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < ShieldMath.TIERS; tier++) {
            int t = tier;
            ITEM_LIST.add(ITEMS.register(ShieldMath.TIER_NAMES[t] + "_shield_gauntlet", id -> new ShieldGauntletItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]).stacksTo(1).fireResistant(), t)));
        }
    }

    /** The player's state, made on first use. */
    public static ShieldService.State of(Entity e) {
        return e.getData(STATE.get());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, ShieldConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, ShieldConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, ShieldConfig::onUnload);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(ShieldGauntlets::capabilities);
        modBus.addListener(ShieldNet::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) // #505: each empty, then full
                ITEM_LIST.forEach(item -> CreativeCharged.stacks(new ItemStack(item.get())).forEach(e::accept));
        });
        ShieldService.registerEvents();
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (DeferredHolder<Item, ShieldGauntletItem> holder : ITEM_LIST) {
            ShieldGauntletItem item = holder.get();
            event.registerItem(CapabilityOP.ITEM, (stack, access) -> new ShieldEnergy(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new ShieldEnergy.Fe(item, access), item);
        }
    }
}
