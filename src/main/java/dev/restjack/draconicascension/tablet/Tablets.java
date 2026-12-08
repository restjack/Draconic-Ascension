package dev.restjack.draconicascension.tablet;

import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.integration.equipment.EquipmentManager;
import com.mojang.serialization.Codec;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Portal Tablet registration (job 07): four items {@code <tier>_dislocator_tablet}, the {@code tablet_id} (UUID) and
 * {@code tablet_op} (charge) components, OP / FE capabilities (receive only), DE's Curios wrapper for the charm slot (a
 * no-op without Curios), the item screen packets ({@link TabletNet}) and the portal manager's ticks. Called right after
 * the pedestal's registration (Draconic Evolution loaded). The config is the {@code [portalTablet]} section of
 * {@code draconicascension-common.toml}.
 */
public final class Tablets {
    private Tablets() {}

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** The tablet's UUID: its points live in {@link TabletData} under it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> ID = COMPONENTS.register("tablet_id",
            () -> DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
    /** The tablet's charge, OP (synced so the bar shows on the client). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> OP = COMPONENTS.register("tablet_op",
            () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    public static final List<DeferredHolder<Item, TabletItem>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            ITEM_LIST.add(ITEMS.register(PedestalLogic.TIER_NAMES[t] + "_dislocator_tablet", id -> new TabletItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]).stacksTo(1), t)));
        }
    }

    /** Set by the client code: opens the tablet's screen for the stack in hand. No-op on a dedicated server. */
    public static Consumer<ItemStack> openScreen = stack -> {};

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Tablets::capabilities);
        modBus.addListener(TabletNet::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> TabletPortals.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            TabletPortals.clear();
            TabletService.clear();
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) TabletPortals.closeAllOf(sp.getUUID());
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (DeferredHolder<Item, TabletItem> holder : ITEM_LIST) {
            TabletItem item = holder.get();
            event.registerItem(CapabilityOP.ITEM, (stack, access) -> new TabletEnergy(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new TabletEnergy.Fe(item, access), item);
            EquipmentManager.registerCapability(event, item); // DE's Curios wrapper; does nothing without Curios
        }
    }
}
