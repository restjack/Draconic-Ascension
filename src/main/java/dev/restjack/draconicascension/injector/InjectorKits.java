package dev.restjack.draconicascension.injector;

import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.draconicevolution.blocks.machines.CraftingInjector;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Fusion Injector Upgrade Kits (DA 1.6.0): right-click a Draconic Evolution Fusion Crafting Injector to swap it for the
 * next tier in place, keeping its facing, its item and its single-item / stack mode. The kit is used up.
 * <p>
 * One kit per step, named by the tier it makes (Wyvern, Draconic, Chaotic). DE's four injectors are four blocks that
 * share one block entity type, and DE upgrades them one step at a time by fusion, each step gated by the injector tier it
 * needs (Wyvern injectors are made on Drake injectors, and so on). A kit per step keeps that gate and costs what DE's own
 * step costs; a kit per target tier that could jump steps would skip it. So each kit only takes the tier just below it.
 */
public final class InjectorKits {
    private InjectorKits() {}

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);

    /** Kit tier names, index 1..3 = the injector tier it makes (index 0, Drake, has no kit: it is crafted normally). */
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final List<DeferredHolder<Item, Kit>> KITS = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int t = 1; t < TIER_NAMES.length; t++) {
            int tier = t;
            KITS.add(ITEMS.register(TIER_NAMES[t] + "_injector_kit", id -> new Kit(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[tier]), tier)));
        }
    }

    /** DE's injector blocks by tier: Drake (DE id basic_crafting_injector), Wyvern, Draconic (awakened_), Chaotic. */
    private static final List<Supplier<? extends Block>> INJECTORS = List.of(DEContent.BASIC_CRAFTING_INJECTOR,
            DEContent.WYVERN_CRAFTING_INJECTOR, DEContent.AWAKENED_CRAFTING_INJECTOR, DEContent.CHAOTIC_CRAFTING_INJECTOR);

    /** The injector tier of this block (0 Drake .. 3 Chaotic), or -1 if it is not one of DE's injectors. */
    static int tierOf(Block block) {
        for (int i = 0; i < INJECTORS.size(); i++) if (INJECTORS.get(i).get() == block) return i;
        return -1;
    }

    public static void register(IEventBus modBus) {
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) KITS.forEach(k -> e.accept(k.get()));
        });
    }

    /** Why a kit can't be used on this injector (lang key suffix under msg.draconicascension.injector_kit), or "" if it can. */
    static String refusal(int kitTier, int injectorTier, TileFusionCraftingCore core) {
        if (injectorTier >= kitTier) return "already";
        if (injectorTier < kitTier - 1) return "too_low";
        if (core != null && core.isCrafting()) return "crafting";
        return "";
    }

    public static final class Kit extends Item {
        private final int tier;

        public Kit(Properties p, int tier) {
            super(p);
            this.tier = tier;
        }

        public int tier() {
            return tier;
        }

        /**
         * onItemUseFirst, not useOn: DE's injector takes the held item into itself on right-click (useWithoutItem), and
         * the block is asked before Item.useOn. onItemUseFirst runs before the block, after claim mods had their say
         * (they cancel the RightClickBlock event, and then this is not called).
         */
        @Override
        public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            BlockState state = level.getBlockState(pos);
            int have = tierOf(state.getBlock());
            if (have < 0 || !(level.getBlockEntity(pos) instanceof TileFusionCraftingInjector old)) return InteractionResult.PASS;
            // Adventure mode (no building): the kit is a plain item there, like any other item on an injector.
            if (ctx.getPlayer() == null || !ctx.getPlayer().mayBuild()) return InteractionResult.PASS;
            TileFusionCraftingCore core = old.getCore();
            String why = refusal(tier, have, core);
            // The client asks the same question (tiers and the core's crafting flag are synced), so a refused kit
            // doesn't swing; the server still decides, and only it changes the block.
            if (!(ctx.getPlayer() instanceof ServerPlayer player)) return why.isEmpty() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            if (!why.isEmpty()) {
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.injector_kit." + why,
                        tierName(tier - 1), tierName(tier));
                return InteractionResult.FAIL;
            }
            upgrade(level, pos, state, old, INJECTORS.get(tier).get());
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
            Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.injector_kit.done", tierName(tier));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            tips.add(Component.translatable("tooltip.draconicascension.injector_kit", tierName(tier - 1), tierName(tier)).withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable("tooltip.draconicascension.injector_kit.keeps").withStyle(ChatFormatting.DARK_GRAY));
            // #602: Draconic Evolution's own Drake Fusion Crafting Injector is the Drake step (the Wyvern kit takes it)
            if (tier == 1) tips.detail(Component.translatable("tooltip.draconicascension.injector_kit.drake_step").withStyle(ChatFormatting.AQUA));
            KeyHints.of().rightClick("tooltip.draconicascension.injector_kit.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            tips.into(tip);
        }
    }

    static Component tierName(int tier) {
        return Component.translatable("tier.draconicascension.injector." + TIER_NAMES[tier]);
    }

    /**
     * Swaps the injector at {@code pos} for {@code next}. The item is taken out first (so nothing drops), the old block
     * entity is removed first (so the new block gets a fresh one: the tile caches its tier), then the item and the
     * single-item mode go into the new tile, and the core (if any) rescans its injectors.
     */
    static void upgrade(Level level, BlockPos pos, BlockState state, TileFusionCraftingInjector old, Block next) {
        TileFusionCraftingCore core = old.getCore();
        ItemStack contents = old.getInjectorStack().copy();
        boolean single = old.singleItem.get();
        old.setInjectorStack(ItemStack.EMPTY);
        level.removeBlockEntity(pos);
        level.setBlock(pos, next.defaultBlockState().setValue(CraftingInjector.FACING, state.getValue(CraftingInjector.FACING)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof TileFusionCraftingInjector t) {
            t.singleItem.set(single);
            t.setInjectorStack(contents);
        } else if (!contents.isEmpty()) {
            Block.popResource(level, pos, contents); // should not happen; never lose the item
        }
        if (core != null && !core.isRemoved()) core.inventoryChanged(); // drops its cached injector list
    }
}
