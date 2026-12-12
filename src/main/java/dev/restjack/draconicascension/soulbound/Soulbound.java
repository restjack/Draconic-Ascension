package dev.restjack.draconicascension.soulbound;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.ui.NumberFormat;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.data.NoData;
import com.brandon3055.draconicevolution.api.modules.items.ModuleItem;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleImpl;
import com.brandon3055.draconicevolution.api.modules.types.ModuleTypeImpl;
import com.brandon3055.draconicevolution.init.DEModules;
import com.brandon3055.draconicevolution.integration.equipment.EquipmentManager;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Soulbound module (DA 1.6.0): a Draconic Evolution module (Wyvern tier, so it fits Wyvern, Draconic and Chaotic gear,
 * any module grid). The piece it is installed in stays with its player on death: it is taken out of the inventory before
 * anything drops, kept on the player (an attachment copied to the respawned player) and put back in the same slot on
 * respawn. Each time it does that it costs the piece OP (config); a piece that can't pay drops as usual.
 * <p>
 * Order on death (all LivingDeathEvent listeners): Draconic's Undying module cancels death at HIGHEST; this takes
 * soulbound pieces at LOW, so only a death that really happens costs OP; graveless captures the rest of the inventory
 * (and Curios) into its grave at LOWEST, so the soulbound pieces are already gone and never land in a grave or on the
 * ground. If anything still cancels the death after us, the LOWEST listener (receiving cancelled events) gives the
 * pieces straight back and refunds the OP.
 * <p>
 * Issue #7: NeoForge fake players (machines, turtles) are skipped: they never respawn, so a piece kept for one would be
 * lost; their soulbound gear drops as before. GameTests opt their own fake players in with
 * {@link #allowFakePlayerForTests}. {@code /kill} is an ordinary death (kept, paid). With keepInventory on nothing is
 * taken. Leaving the End through the exit portal is not a death: nothing is taken, and the respawn handler only puts back
 * pieces a real death kept.
 */
public final class Soulbound {
    private Soulbound() {}

    // ------------------------------------------------------------------ config: [soulbound] in draconicascension-server.toml (#134)
    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER
            .comment("Soulbound module: a Draconic piece with it stays with you on death, paid in OP from the piece.", ConfigFiles.LIVE)
            .push("soulbound");
    public static final ModConfigSpec.BooleanValue ENABLED = B.comment("Master switch: when false, soulbound pieces drop like anything else.")
            .define("enabled", true);
    public static final ModConfigSpec.LongValue OP_PER_TRIGGER = B
            .comment("OP taken from the piece itself each time the module keeps it on death.")
            .defineInRange("opPerTrigger", 4_000_000L, 0L, Long.MAX_VALUE);
    public static final ModConfigSpec.BooleanValue KEEP_WITHOUT_POWER = B
            .comment("Keep the piece even when it holds less OP than opPerTrigger (it is then drained to 0). False: it drops.")
            .define("keepWithoutPower", false);

    static {
        B.pop();
    }

    // ------------------------------------------------------------------ module + item
    // Built on first use: ModuleTypeImpl reads Draconic's module registry, which doesn't exist during mod construction
    // (the same lazy pattern the 1.4.0 Rift Link module needed).
    private static ModuleType<NoData> type;

    public static synchronized ModuleType<NoData> type() {
        if (type == null) type = new ModuleTypeImpl<NoData>("soulbound", 1, 1, ModuleCategory.ALL).setMaxInstallable(1);
        return type;
    }

    private static final DeferredRegister<Module<?>> MODULES = DeferredRegister.create(DEModules.MODULE_KEY, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** Wyvern tier: installs in Wyvern, Draconic and Chaotic gear (a module fits a host of its tier or higher). */
    public static final DeferredHolder<Module<?>, Module<?>> MODULE = MODULES.register("wyvern_soulbound",
            () -> new ModuleImpl<>(type(), TechLevel.WYVERN, m -> new NoData()));
    /** Draconic finds a module's item as "item_" + the module id. */
    public static final DeferredHolder<Item, ModuleItem<?>> ITEM = ITEMS.register("item_wyvern_soulbound",
            id -> new SoulboundModuleItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.RARE)));

    /** One kept piece: the inventory slot it came from (-1 = a Curios / equipment slot) and the stack. */
    public record Kept(int slot, ItemStack stack) {
        public static final Codec<Kept> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Kept::slot),
                ItemStack.CODEC.fieldOf("stack").forGetter(Kept::stack)).apply(i, Kept::new));

        /**
         * Audit L25: the saved list, read one entry at a time. An entry that no longer decodes (an item from a removed
         * mod) is skipped with a warning instead of losing every kept piece.
         */
        public static final Codec<List<Kept>> LENIENT_LIST = new Codec<>() {
            @Override
            public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<List<Kept>, T>> decode(com.mojang.serialization.DynamicOps<T> ops, T input) {
                return ops.getList(input).map(entries -> {
                    List<Kept> out = new ArrayList<>();
                    entries.accept(e -> CODEC.parse(ops, e)
                            .resultOrPartial(err -> dev.restjack.draconicascension.DraconicAscension.LOG.warn("Soulbound: skipped a kept piece that can't be read: {}", err))
                            .ifPresent(out::add));
                    return com.mojang.datafixers.util.Pair.of(List.copyOf(out), input);
                });
            }

            @Override
            public <T> com.mojang.serialization.DataResult<T> encode(List<Kept> list, com.mojang.serialization.DynamicOps<T> ops, T prefix) {
                return CODEC.listOf().encode(list, ops, prefix);
            }
        };
    }

    /**
     * Pieces waiting for the respawn. Saved with the player (a logout while dead keeps them) and copied on death.
     * NeoForge 26.1's {@code serialize} takes a MapCodec (or an IAttachmentSerializer), not a plain Codec, so the list is
     * stored under the field "kept".
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Kept>>> KEPT = ATTACHMENTS.register("soulbound_kept",
            () -> AttachmentType.<List<Kept>>builder(() -> List.of())
                    .serialize(Kept.LENIENT_LIST.fieldOf("kept")).copyOnDeath().build());

    public static void register(IEventBus modBus, ModContainer container) {
        com.brandon3055.draconicevolution.api.DraconicAPI.addModuleProvider(MODID);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        MODULES.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        // Draconic gives only its own module items the module capability; ours needs it to go into (and out of) a grid
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) ->
                e.registerItem(DECapabilities.Module.ITEM, (stack, ctx) -> ITEM.get(), ITEM.get()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(ITEM.get());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Soulbound::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, Soulbound::afterDeath);
        NeoForge.EVENT_BUS.addListener(Soulbound::onRespawn);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> checkCancelled(e.getServer()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class, e -> {
            PAID.clear();
            WATCH.clear();
        });
    }

    /**
     * True if this stack is module gear with a Soulbound module installed. #400: a Laser Drill whose Soulbound module is
     * switched off on its wheel drops like any item.
     */
    public static boolean isSoulbound(ItemStack stack) {
        if (stack.isEmpty()) return false;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null || host.getInstalledTypes().noneMatch(t -> t == type())) return false;
            return !(stack.getItem() instanceof dev.restjack.draconicascension.laserdrill.LaserDrillItem)
                    || dev.restjack.draconicascension.laserdrill.LaserModules.isOn(stack, host, dev.restjack.draconicascension.laserdrill.LaserModules.SOULBOUND);
        }
    }

    /** OP taken from the pieces of the death in progress, so a cancelled death can refund it. Server thread only. */
    private static final java.util.Map<java.util.UUID, long[]> PAID = new java.util.HashMap<>();

    /** Fake players GameTests let through. Empty in play. */
    private static final java.util.Set<java.util.UUID> TEST_FAKES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** GameTests only: lets this fake player's deaths keep soulbound pieces like a real player's. */
    public static void allowFakePlayerForTests(java.util.UUID id) {
        TEST_FAKES.add(id);
    }

    /** Fake players (other mods' machines) never respawn, so Soulbound leaves their gear to drop. */
    static boolean skipped(ServerPlayer player) {
        return player instanceof net.neoforged.neoforge.common.util.FakePlayer && !TEST_FAKES.contains(player.getUUID());
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !ENABLED.get() || skipped(player)) return;
        if (Boolean.TRUE.equals(player.level().getGameRules().get(GameRules.KEEP_INVENTORY))) return; // vanilla keeps it all
        List<Kept> kept = new ArrayList<>(player.getData(KEPT));
        List<Long> paid = new ArrayList<>();
        int failed = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!isSoulbound(s)) continue;
            long cost = pay(s);
            if (cost < 0) { failed++; continue; }
            kept.add(new Kept(i, s.copy()));
            paid.add(cost);
            inv.setItem(i, ItemStack.EMPTY);
        }
        // Curios (through Draconic's equipment layer): put back into the main inventory on respawn
        IItemHandlerModifiable eq = EquipmentManager.getEquipmentInventory(player).orElse(null);
        if (eq != null) for (int i = 0; i < eq.getSlots(); i++) {
            ItemStack s = eq.getStackInSlot(i);
            if (!isSoulbound(s)) continue;
            long cost = pay(s);
            if (cost < 0) { failed++; continue; }
            kept.add(new Kept(-1, s.copy()));
            paid.add(cost);
            eq.setStackInSlot(i, ItemStack.EMPTY);
        }
        if (paid.isEmpty() && failed == 0) return;
        player.setData(KEPT, List.copyOf(kept));
        PAID.put(player.getUUID(), paid.stream().mapToLong(Long::longValue).toArray());
        if (failed > 0) Feedback.chat(player, Feedback.from("soulbound"), Feedback.Kind.FAIL, dev.restjack.draconicascension.ui.Plural.key("msg.draconicascension.soulbound.no_power", failed), failed,
                OP_PER_TRIGGER.get());
    }

    /**
     * Takes the OP for one trigger from the piece. Returns what it took (0 or more), or -1 if the piece can't pay and
     * must drop (keepWithoutPower off).
     */
    private static long pay(ItemStack stack) {
        long cost = OP_PER_TRIGGER.get();
        if (cost <= 0) return 0;
        IOPStorage storage = EnergyUtils.getStorage(stack);
        long have = storage == null ? 0 : storage.getOPStored();
        if (have < cost && !KEEP_WITHOUT_POWER.get()) return -1;
        long take = Math.min(have, cost);
        if (storage != null && take > 0) storage.modifyEnergyStored(-take);
        return take;
    }

    /** LOWEST, cancelled events too: if the death was cancelled after we took the pieces, give them back now. */
    private static void afterDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long[] paid = PAID.remove(player.getUUID());
        if (paid == null) return;
        if (!event.isCanceled()) {
            WATCH.put(player.getUUID(), new Watch(player, paid)); // L25: something may still cancel it later (another LOWEST, a mixin)
            return;
        }
        giveBack(player, paid);
    }

    /** Deaths we paid for that were not cancelled when our LOWEST listener ran: checked once at the end of the tick. */
    private static final java.util.Map<java.util.UUID, Watch> WATCH = new java.util.HashMap<>();

    /**
     * The player entity itself, not a lookup by UUID: a player who is not in the player list (a fake player) is checked
     * too, and a real death's entity stays dead (the respawn makes a new one).
     */
    private record Watch(ServerPlayer player, long[] paid) {}

    /**
     * Audit L25: a player who is still alive at the end of the tick did not die after all (the death was cancelled after
     * our LOWEST listener): give the pieces back now instead of at a respawn that never comes. A real death leaves the
     * player dead until the respawn packet, which is handled at the start of a later tick.
     */
    private static void checkCancelled(net.minecraft.server.MinecraftServer server) {
        if (WATCH.isEmpty()) return;
        for (var e : List.copyOf(WATCH.entrySet())) {
            WATCH.remove(e.getKey());
            ServerPlayer player = e.getValue().player();
            if (player.isRemoved() || !player.isAlive() || player.isDeadOrDying() || player.getData(KEPT).isEmpty()) continue;
            dev.restjack.draconicascension.DraconicAscension.LOG.info("Soulbound: {}'s death was cancelled late, kept pieces returned", player.getGameProfile().name());
            giveBack(player, e.getValue().paid());
        }
    }

    /** The pieces this death took (the last paid.length entries) go back now, with their OP. */
    private static void giveBack(ServerPlayer player, long[] paid) {
        List<Kept> kept = player.getData(KEPT);
        // the pieces taken by this death are the last paid.length entries; earlier ones (if any) wait for a respawn
        int off = kept.size() - paid.length, first = Math.max(0, off);
        for (int k = first; k < kept.size(); k++) {
            ItemStack s = kept.get(k).stack().copy();
            IOPStorage storage = EnergyUtils.getStorage(s);
            if (storage != null && paid[k - off] > 0) storage.modifyEnergyStored(paid[k - off]);
            putBack(player, new Kept(kept.get(k).slot(), s));
        }
        player.setData(KEPT, List.copyOf(kept.subList(0, first)));
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<Kept> kept = player.getData(KEPT);
        if (kept.isEmpty()) return;
        player.setData(KEPT, List.of());
        for (Kept k : kept) putBack(player, k);
        Feedback.chat(player, Feedback.from("soulbound"), Feedback.Kind.DONE, dev.restjack.draconicascension.ui.Plural.key("msg.draconicascension.soulbound.kept", kept.size()), kept.size());
    }

    /** Into its old slot if that is free, else anywhere in the inventory, else at the player's feet. Never lost. */
    private static void putBack(ServerPlayer player, Kept k) {
        Inventory inv = player.getInventory();
        ItemStack s = k.stack();
        if (k.slot() >= 0 && k.slot() < inv.getContainerSize() && inv.getItem(k.slot()).isEmpty()) {
            inv.setItem(k.slot(), s);
            return;
        }
        if (!inv.add(s)) player.drop(s, false);
    }

    /** The module item, with what the module does and costs in its tooltip. */
    static final class SoulboundModuleItem extends ModuleItem<NoData> {
        SoulboundModuleItem(Properties p) {
            super(p, MODULE::get);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> output, TooltipFlag flag) {
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            tips.add(Component.translatable("tooltip.draconicascension.soulbound").withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable("tooltip.draconicascension.soulbound.cost", costText()).withStyle(ChatFormatting.DARK_GRAY));
            tips.into(output);
            super.appendHoverText(stack, context, display, output, flag);
        }

        /** The client has no server config: show the default unless this is single player (then it is loaded). */
        private static String costText() {
            long c = ConfigFiles.SERVER.isLoaded() ? OP_PER_TRIGGER.get() : OP_PER_TRIGGER.getDefault();
            return NumberFormat.full(c);
        }
    }
}
