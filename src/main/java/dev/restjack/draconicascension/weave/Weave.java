package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.brandon3055.draconicevolution.init.ItemData;
import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Weave part 1 (#80): Weave Relay and Weave I/O (Drake to Chaotic), the Weave Tap (#185), the redstone card, the Binder hook and the
 * config file, (#320) the Weave Upgrade Kits and (#318) the Weave Design Card. Feature switch {@code crystalWeave} (recipes only).
 */
public final class Weave {
    private Weave() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** A card's settings (on the card item). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CARD_DATA = DATA.register("weave_card",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** The Weave crystal saved on a Crystal Binder (kept apart from Draconic's own saved crystal). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> BINDER = DATA.register("weave_binder",
            () -> DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());
    /** #189: a thread's settings copied onto a Crystal Binder; new threads made with it take them. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> THREAD_CLIP = DATA.register("weave_thread_clip",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** #81: a Weave I/O's or Tap's whole setup (a design, {@link WeaveDesigns#copyDesign}) on a Crystal Binder, for Paste in another crystal's screen. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DESIGN = DATA.register("weave_design",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /**
     * #318: the Crystal Binder's saved designs, a list ({@code l}) of named designs ({@link WeaveDesignCard}). Kept apart
     * from {@link #DESIGN}, so a Binder from before #318 keeps its design and starts with an empty list.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DESIGNS = DATA.register("weave_designs",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #670: a Weave Logic Card's settings ({@link WeaveLogicCardItem}), kept when the card comes out of an I/O. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> LOGIC = DATA.register("weave_logic",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** Index = tier; RELAYS then IOS. */
    public static final List<DeferredHolder<Block, WeaveBlock>> RELAYS = new ArrayList<>(), IOS = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** #181: Creative Weave Relay and Weave I/O (Chaotic with the most links, range and threads). Not in RELAYS / IOS (index = tier). */
    public static final DeferredHolder<Block, WeaveBlock> CREATIVE_RELAY, CREATIVE_IO;

    static {
        for (boolean io : new boolean[]{false, true})
            for (int tier = 0; tier < 4; tier++) {
                int t = tier;
                String name = WeaveLogic.TIER_NAMES[t] + (io ? "_weave_io" : "_weave_relay");
                var block = BLOCKS.register(name, id -> new WeaveBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                        .mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t))
                        .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4), t, io));
                (io ? IOS : RELAYS).add(block);
                ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                        new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
            }
        CREATIVE_RELAY = creative(false);
        CREATIVE_IO = creative(true);
    }

    /** #181: a Creative Weave Relay or Weave I/O, breaking like Chaotic. */
    private static DeferredHolder<Block, WeaveBlock> creative(boolean io) {
        String name = dev.restjack.draconicascension.ui.CreativeTier.id(io ? "weave_io" : "weave_relay");
        var block = BLOCKS.register(name, id -> new WeaveBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(BreakTimes.Table.CRYSTAL.hardness(BreakTimes.CREATIVE), BreakTimes.Table.CRYSTAL.resistance(BreakTimes.CREATIVE))
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4), WeaveLogic.CHAOTIC, io, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(net.minecraft.world.item.Rarity.EPIC))));
        return block;
    }

    /** #185: Weave Taps, the small one-sided I/O on a block's face; index = tier. */
    public static final List<DeferredHolder<Block, WeaveTapBlock>> TAPS = new ArrayList<>();

    static {
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = WeaveLogic.TIER_NAMES[t] + "_weave_tap";
            var block = BLOCKS.register(name, id -> new WeaveTapBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t))
                    .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4), t));
            TAPS.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
    }

    /** #320: Weave Upgrade Kits; index = the tier the kit makes (1 Wyvern, 2 Draconic, 3 Chaotic), index 0 is null. */
    public static final List<DeferredHolder<Item, WeaveKitItem>> KITS = new ArrayList<>();

    static {
        net.minecraft.world.item.Rarity[] rarity = {net.minecraft.world.item.Rarity.COMMON, net.minecraft.world.item.Rarity.UNCOMMON,
                net.minecraft.world.item.Rarity.RARE, net.minecraft.world.item.Rarity.EPIC};
        KITS.add(null);
        for (int tier = 1; tier < 4; tier++) {
            int t = tier;
            KITS.add(ITEMS.register(WeaveLogic.TIER_NAMES[t] + "_weave_kit", id -> new WeaveKitItem(
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]), t)));
        }
    }

    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    /** #320: a Weave Upgrade Kit raised a crystal. */
    public static final DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> SOUND_UPGRADE =
            SOUNDS.register("block.weave.upgrade", net.minecraft.sounds.SoundEvent::createVariableRangeEvent);

    public static final DeferredHolder<Item, WeaveCard> REDSTONE_CARD = ITEMS.register("weave_redstone_card",
            id -> new WeaveCard(WeaveCard.REDSTONE, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));

    /** #69: item and fluid cards (XP rides the fluid card). */
    public static final DeferredHolder<Item, WeaveCard> ITEM_CARD = ITEMS.register("weave_item_card",
            id -> new WeaveCard(WeaveCard.ITEM, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));
    public static final DeferredHolder<Item, WeaveCard> FLUID_CARD = ITEMS.register("weave_fluid_card",
            id -> new WeaveCard(WeaveCard.FLUID, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));

    /** #318: the Weave Design Card, one design to share; written cards carry {@link #DESIGN}. */
    public static final DeferredHolder<Item, WeaveDesignCardItem> DESIGN_CARD = ITEMS.register("weave_design_card",
            id -> new WeaveDesignCardItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16)));

    /** #670: the Weave Logic Card, one item for every gate; switch {@code weaveLogic}. */
    public static final DeferredHolder<Item, WeaveLogicCardItem> LOGIC_CARD = ITEMS.register("weave_logic_card",
            id -> new WeaveLogicCardItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16)));

    private static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    /** #318: copy a written design card onto blank ones in a crafting grid. */
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, net.minecraft.world.item.crafting.RecipeSerializer<WeaveDesignCopyRecipe>> DESIGN_COPY =
            RECIPES.register("weave_design_copy", () -> WeaveDesignCopyRecipe.SERIALIZER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WeaveTile>> TILE = TILES.register("weave_crystal",
            () -> new BlockEntityType<>(WeaveTile::new, java.util.stream.Stream.concat(java.util.stream.Stream.of(RELAYS, IOS, TAPS).flatMap(List::stream), java.util.stream.Stream.of(CREATIVE_RELAY, CREATIVE_IO)).map(h -> (Block) h.get()).toArray(Block[]::new)));

    public static void register(IEventBus modBus, ModContainer container) {
        // #80: the [weave] section is in the server file (ConfigFiles); these keep tuning() up to date
        modBus.addListener(ModConfigEvent.Loading.class, WeaveConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, WeaveConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, WeaveConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        SOUNDS.register(modBus);
        RECIPES.register(modBus); // #318
        modBus.addListener(Weave::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                ITEM_LIST.forEach(item -> e.accept(item.get()));
                KITS.stream().skip(1).forEach(k -> e.accept(k.get())); // #320
                e.accept(DESIGN_CARD.get()); // #318
                e.accept(LOGIC_CARD.get()); // #670
                // #189: the cards stay registered (old ones still load) but are not in the tab: threads replaced them
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Weave::binderClick); // before Draconic's own binder handler
        NeoForge.EVENT_BUS.addListener(Weave::binderAir);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            CLICK_GUARD.forget(e.getEntity().getUUID());
            WeaveStrands.forgetPlayer(e.getEntity().getUUID());
        });
        // #188: the channels on each link, to players holding a Crystal Binder
        modBus.addListener(WeaveStrands::registerPayloads); // and #189: the Binder's scroll on a threaded face
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) WeaveStrands.playerTick(sp);
        });
        NeoForge.EVENT_BUS.addListener(WeaveNet::onNotify);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        if (ModList.get().isLoaded("computercraft")) dev.restjack.draconicascension.compat.DAComputers.registerWeave(event);
    }

    // ------------------------------------------------------------------ Crystal Binder

    /**
     * Sneak-click a Weave crystal: save it on the binder. Then click another Weave crystal to link (or unlink) them, or
     * (#189) any other block's face to make a Weave Thread to it. Sneak-click a face that has a thread from the saved
     * crystal to copy its settings: new threads then take them (one click per furnace). #81: sneak-clicking a Weave I/O or
     * Tap also copies its design (Paste is in the other crystal's Settings window). Sneak-clicking anything else
     * gives the binder back to Draconic (its crystals, energy cores).
     */
    static final BinderClickGuard CLICK_GUARD = new BinderClickGuard();

    static void binderClick(PlayerInteractEvent.RightClickBlock e) {
        ItemStack stack = e.getItemStack();
        if (e.isCanceled() || !(stack.getItem() instanceof ICrystalBinder)) return;
        var level = e.getLevel();
        var be = level.getBlockEntity(e.getPos());
        boolean weave = be instanceof WeaveTile;
        if (e.getEntity().isShiftKeyDown()) {
            if (!weave) {
                GlobalPos saved = stack.get(BINDER.get());
                if (saved != null && saved.dimension() == level.dimension() && level.isLoaded(saved.pos())
                        && level.getBlockEntity(saved.pos()) instanceof WeaveTile src) {
                    var clip = src.threadOps.copyThread(e.getPos(), e.getHitVec().getDirection().ordinal());
                    if (clip != null) { // #189: copy this thread's settings
                        cancel(e);
                        if (e.getEntity() instanceof ServerPlayer sp && CLICK_GUARD.firstClick(sp.getUUID(), e.getPos().asLong(), level.getGameTime())) {
                            stack.set(THREAD_CLIP.get(), CustomData.of(clip));
                            Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.thread.copied", Component.translatable(
                                    "msg.draconicascension.weave.thread.where", level.getBlockState(e.getPos()).getBlock().getName(),
                                    Component.translatable("weave.draconicascension.face." + e.getHitVec().getDirection().ordinal())));
                        }
                        return;
                    }
                }
                stack.remove(BINDER.get());
                stack.remove(THREAD_CLIP.get());
                return;
            }
            stack.set(BINDER.get(), GlobalPos.of(level.dimension(), e.getPos().immutable()));
            stack.remove(ItemData.BINDER_POS);
            cancel(e);
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            // #81: an I/O or Tap also puts its design on the Binder (a held click copies once)
            if (!CLICK_GUARD.firstClick(sp.getUUID(), e.getPos().asLong(), level.getGameTime())) return; // a held click
            var design = ((WeaveTile) be).designs.copyDesign(sp);
            if (design != null) {
                putDesign(stack, design);
                Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.design.saved",
                        design.getIntOr("ns", 0), design.getIntOr("nt", 0));
            } else Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.saved");
            return;
        }
        GlobalPos bound = stack.get(BINDER.get());
        if (bound == null) return;
        cancel(e);
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (bound.dimension() != level.dimension()) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.weave.other_dimension");
            return;
        }
        if (!level.isLoaded(bound.pos()) || !(level.getBlockEntity(bound.pos()) instanceof WeaveTile src)) {
            stack.remove(BINDER.get());
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.weave.saved_gone");
            return;
        }
        // #171: a held right-click repeats every 4 ticks; only the first click of a hold toggles the link
        if (!CLICK_GUARD.firstClick(sp.getUUID(), e.getPos().asLong(), level.getGameTime())) return;
        if (weave) src.toggleLink((WeaveTile) be, sp);
        else if (!src.io() && WeaveBuiltIns.at(level, e.getPos()) instanceof WeaveBuiltIn node) // #669: a block with a built-in crystal joins the Relay
            src.toggleBuiltIn(e.getPos().immutable(), node, sp);
        else { // #189: a thread to the face clicked (with the copied settings when the Binder holds a copy)
            CustomData clip = stack.get(THREAD_CLIP.get());
            src.threadOps.binderThread(sp, e.getPos().immutable(), e.getHitVec().getDirection(), clip == null ? null : clip.copyTag());
        }
    }

    /** Sneak + right-click in the air clears the saved Weave crystal (Draconic clears its own the same way). */
    static void binderAir(PlayerInteractEvent.RightClickItem e) {
        ItemStack stack = e.getItemStack();
        if (e.getEntity().isShiftKeyDown() && stack.getItem() instanceof ICrystalBinder
                && (stack.has(BINDER.get()) || stack.has(THREAD_CLIP.get()) || stack.has(DESIGN.get()))) {
            stack.remove(BINDER.get());
            stack.remove(THREAD_CLIP.get()); // #189: the copied thread too
            stack.remove(DESIGN.get()); // #81: and the design (#318: not the saved designs list, a misclick would lose them all)
            if (e.getEntity() instanceof ServerPlayer sp) Feedback.bar(sp, Feedback.Kind.ROW, "msg.draconicascension.weave.cleared");
        }
    }

    // ------------------------------------------------------------------ designs (#81)

    /** Puts {@code design} on the Binder, keeping its "keep my colours" toggle. */
    static void putDesign(ItemStack binder, net.minecraft.nbt.CompoundTag design) {
        design.putBoolean("keep", keepColours(binder));
        binder.set(DESIGN.get(), CustomData.of(design));
    }

    /** The Binder's "keep my colours" toggle (off without a design). */
    static boolean keepColours(ItemStack binder) {
        CustomData d = binder.get(DESIGN.get());
        return d != null && d.copyTag().getBooleanOr("keep", false);
    }

    /** The design on a Binder, or null. */
    static @org.jetbrains.annotations.Nullable net.minecraft.nbt.CompoundTag design(ItemStack binder) {
        CustomData d = binder.get(DESIGN.get());
        return d == null ? null : d.copyTag();
    }

    /**
     * #318: where Paste (and "keep my colours") takes its design from: a written design card in either hand, else the
     * Binder with a design ({@link #binderOf}). Empty when there is none.
     */
    static ItemStack designSource(net.minecraft.world.entity.player.Player p) {
        if (WeaveDesignCardItem.written(p.getMainHandItem())) return p.getMainHandItem();
        if (WeaveDesignCardItem.written(p.getOffhandItem())) return p.getOffhandItem();
        return binderOf(p, true);
    }

    /** #318: where Copy puts a design: a design card (blank or written) in either hand, else the Binder. Empty when there is none. */
    static ItemStack copyTarget(net.minecraft.world.entity.player.Player p) {
        if (WeaveDesignCardItem.isCard(p.getMainHandItem())) return p.getMainHandItem();
        if (WeaveDesignCardItem.isCard(p.getOffhandItem())) return p.getOffhandItem();
        return binderOf(p, false);
    }

    /** #318: the Binder's saved designs (empty without any). */
    static List<WeaveDesignCardItem.Nbt> designList(ItemStack binder) {
        List<WeaveDesignCardItem.Nbt> l = new ArrayList<>();
        CustomData d = binder.get(DESIGNS.get());
        if (d == null) return l;
        net.minecraft.nbt.ListTag tags = d.copyTag().getList("l").orElse(new net.minecraft.nbt.ListTag());
        for (int i = 0; i < tags.size(); i++) l.add(new WeaveDesignCardItem.Nbt(tags.getCompoundOrEmpty(i)));
        return l;
    }

    /** #318: stores the Binder's saved designs (an empty list removes the component). */
    static void setDesignList(ItemStack binder, List<WeaveDesignCardItem.Nbt> list) {
        if (list.isEmpty()) {
            binder.remove(DESIGNS.get());
            return;
        }
        net.minecraft.nbt.ListTag tags = new net.minecraft.nbt.ListTag();
        for (WeaveDesignCardItem.Nbt e : list) tags.add(e.t());
        net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
        c.put("l", tags);
        binder.set(DESIGNS.get(), CustomData.of(c));
    }

    /**
     * The player's Crystal Binder for the screen's design buttons: one in either hand, else the first in the inventory.
     * With {@code withDesign} only a Binder that holds a design counts. Empty when there is none.
     */
    static ItemStack binderOf(net.minecraft.world.entity.player.Player p, boolean withDesign) {
        java.util.function.Predicate<ItemStack> ok = s -> s.getItem() instanceof ICrystalBinder && (!withDesign || s.has(DESIGN.get()));
        if (ok.test(p.getMainHandItem())) return p.getMainHandItem();
        if (ok.test(p.getOffhandItem())) return p.getOffhandItem();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (ok.test(inv.getItem(i))) return inv.getItem(i);
        return ItemStack.EMPTY;
    }

    private static void cancel(PlayerInteractEvent.RightClickBlock e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.getEntity().swing(e.getHand());
    }
}
