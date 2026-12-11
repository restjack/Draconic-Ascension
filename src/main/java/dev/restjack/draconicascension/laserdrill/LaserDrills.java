package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.DataComponentAccessor;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.TechProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Laser Drill registration (#375): four items {@code <tier>_laser_drill} (Drake, Wyvern, Draconic, Chaotic),
 * the module host / OP / FE capabilities (Draconic gives them only to its own items, so they are registered here the
 * way the Scythe and Drake gear do), the per-player mining state (never saved) and the immune tag. Numbers in
 * [laserDrill] of the server config; recipes behind the {@code laserDrill} feature switch, the items are always
 * registered. Only called with Draconic Evolution loaded.
 */
public final class LaserDrills {
    private LaserDrills() {}

    /** The feature switch key. */
    public static final String FEATURE = "laserDrill";

    /** Blocks the drill never mines, besides unbreakable ones (empty by default; packs add to it). */
    public static final TagKey<Block> IMMUNE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_drill_immune"));

    private static final TechLevel[] LEVELS = {TechLevel.DRACONIUM, TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    private static final Rarity[] RARITY = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** ITEM_LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Item, LaserDrillItem>> ITEM_LIST = new ArrayList<>();

    static {
        for (int tier = 0; tier < LaserDrillMath.TIERS; tier++) {
            int t = tier;
            ITEM_LIST.add(ITEMS.register(LaserDrillMath.TIER_NAMES[t] + "_laser_drill", id -> {
                TechProperties p = new TechProperties(LEVELS[t]);
                p.rarity(RARITY[t]).stacksTo(1).fireResistant();
                p.setId(ResourceKey.create(Registries.ITEM, id));
                return new LaserDrillItem(LEVELS[t], p, t);
            }));
        }
    }

    /** One block the beam is working on. */
    static final class Work {
        final int id;
        double done;
        int needed;
        int stage = -1;

        Work(int id) {
            this.id = id;
        }
    }

    /** One player's drilling: the blocks in progress, their crack ids and the last refusal time. */
    public static final class State {
        final Map<BlockPos, Work> blocks = new HashMap<>();
        int nextId;
        long lastFail = Long.MIN_VALUE;

        /** Blocks in progress (for tests). */
        public int working() {
            return blocks.size();
        }
    }

    /** Per-player state. No serializer and no copy handler: never saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> STATE = ATTACHMENTS.register("laser_drill_state",
            () -> AttachmentType.builder(State::new).build());

    public static State of(Entity e) {
        return e.getData(STATE.get());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, LaserDrillConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, LaserDrillConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, LaserDrillConfig::onUnload);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(LaserDrills::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    // ------------------------------------------------------------------ capabilities (copy of Draconic's CapabilityData)

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (DeferredHolder<Item, LaserDrillItem> holder : ITEM_LIST) {
            LaserDrillItem item = holder.get();
            event.registerItem(DECapabilities.Host.ITEM, (stack, v) -> hostCap(stack), item);
            event.registerItem(CapabilityOP.ITEM, (stack, access) -> opCap(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new ItemEnergy(item, access), item);
        }
    }

    private static ModuleHostImpl hostCap(ItemStack stack) {
        ModuleHostImpl host = ((LaserDrillItem) stack.getItem()).createHostCapForRegistration(stack);
        host.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return host;
    }

    static ModularOPStorage opCap(ItemStack stack) {
        ModularOPStorage storage = ((LaserDrillItem) stack.getItem()).createOPCapForRegistration(stack);
        storage.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return storage;
    }

    /** Forge Energy view of the drill's OP (Draconic's private ModularItemEnergy, copied). Receive only, as the OP store. */
    private record ItemEnergy(Item validItem, ItemAccess access) implements EnergyHandler {
        @Override
        public long getAmountAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getOPStored() : 0;
        }

        @Override
        public long getCapacityAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getMaxOPStored() : 0;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            ItemResource current = access.getResource();
            if (amount == 0 || !current.is(validItem)) return 0;
            ItemStack updated = current.toStack();
            int moved = (int) opCap(updated).receiveOP(amount, false);
            if (moved <= 0) return 0;
            ItemResource next = ItemResource.of(updated);
            return current.equals(next) ? moved : access.exchange(next, 1, transaction) * moved;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }
    }
}
