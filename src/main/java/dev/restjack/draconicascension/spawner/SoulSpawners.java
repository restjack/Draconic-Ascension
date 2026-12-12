package dev.restjack.draconicascension.spawner;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Soul Spawner tiers (#16): Wyvern, Draconic and Chaotic spawners above Draconic Evolution's Stabilized Spawner, one
 * block entity, and the Soul Spawner Kits that make them in place (like the Injector Kits). Behind the
 * {@code soulSpawner} feature switch (recipes only; off by default). Only called with Draconic Evolution loaded.
 * <p>
 * The kit ladder: the Wyvern kit takes DE's spawner of any core tier (DE's core comes back, the soul and DE's redstone
 * rule stay); the Draconic kit takes the Wyvern Soul Spawner, the Chaotic kit the Draconic one (soul, OP, redstone mode
 * and owner stay). A Soul Spawner in the inventory goes up by fusion: the lower one as catalyst, the next kit as the
 * ingredient ({@link SpawnerItem}, part 2). The Creative Soul Spawner (#181 pattern) sits next to the tiers, not on the ladder.
 */
public final class SoulSpawners {
    private SoulSpawners() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);

    /** Soul, OP, redstone mode and count of a broken spawner; copied by the loot table (the soul is never lost). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SPAWNER_DATA = DATA.register("soul_spawner_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, SoulSpawnerBlock>> BLOCK_LIST = new ArrayList<>();
    /** Tier items (index = tier), then the Creative one. */
    public static final List<DeferredHolder<Item, SpawnerItem>> ITEM_LIST = new ArrayList<>();
    /** Kits by the tier they make: 0 Wyvern, 1 Draconic, 2 Chaotic. */
    public static final List<DeferredHolder<Item, Kit>> KITS = new ArrayList<>();
    /** Creative Soul Spawner (#16 part 2, #181 pattern): Chaotic numbers, no OP. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, SoulSpawnerBlock> CREATIVE;
    /** #313: the upgrade cards, in {@link SpawnerUpgrades.Kind} order. */
    public static final List<DeferredHolder<Item, SpawnerCardItem>> CARDS = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < SpawnerLogic.TIERS; tier++) {
            int t = tier;
            String name = SpawnerLogic.TIER_NAMES[t] + "_soul_spawner";
            var block = BLOCKS.register(name, id -> new SoulSpawnerBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.WYVERN + t), BreakTimes.Table.MACHINE.resistance(BreakTimes.WYVERN + t))
                    .noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SoulSpawnerBlock.ACTIVE) ? 7 : 0), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new SpawnerItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
            KITS.add(ITEMS.register(name + "_kit", id -> new Kit(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id)).rarity(rarity[t]), t)));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("soul_spawner");
        CREATIVE = BLOCKS.register(name, id -> new SoulSpawnerBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE))
                .noOcclusion().requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(SoulSpawnerBlock.ACTIVE) ? 7 : 0), SpawnerLogic.CHAOTIC, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new SpawnerItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
        for (SpawnerUpgrades.Kind k : SpawnerUpgrades.Kind.values())
            CARDS.add(ITEMS.register(k.itemName(), id -> new SpawnerCardItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16).rarity(Rarity.UNCOMMON), k)));
    }

    /** #313: the card item of {@code kind}. */
    public static SpawnerCardItem card(SpawnerUpgrades.Kind kind) {
        return CARDS.get(kind.ordinal()).get();
    }

    /**
     * The Soul Spawner block item. The fusion upgrade (the lower Soul Spawner as catalyst, the next kit as ingredient)
     * copies its soul, OP, redstone mode and count onto the result, as a kit in place does.
     */
    public static final class SpawnerItem extends ItemBlockBCore implements IFusionDataTransfer {
        SpawnerItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            carry(inv.getCatalystStack(), result);
        }
    }

    /** Copies a Soul Spawner item's saved data (soul, OP, settings) onto another; nothing when it has none. */
    public static void carry(ItemStack from, ItemStack to) {
        CustomData d = from.get(SPAWNER_DATA.get());
        if (d != null) to.set(SPAWNER_DATA.get(), d);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulSpawnerTile>> TILE = TILES.register("soul_spawner",
            () -> new BlockEntityType<>(SoulSpawnerTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE))
                    .map(DeferredHolder::get).toArray(Block[]::new)));

    /** The screen's menu (#227). */
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<SpawnerMenu>> MENU =
            MENUS.register("soul_spawner", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(SpawnerMenu::new));

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfigEvent.Loading.class, SpawnerConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, SpawnerConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, SpawnerConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(SoulSpawners::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                KITS.forEach(k -> e.accept(k.get()));
                CARDS.forEach(c -> e.accept(c.get()));
            }
        });
        NeoForge.EVENT_BUS.addListener(SoulSpawners::despawn);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
    }

    /** Mobs a Soul Spawner made are kept for {@code keepSeconds} (DE's spawner: 30 s), then despawn as usual. */
    private static void despawn(MobDespawnEvent e) {
        long at = e.getEntity().getPersistentData().getLongOr(SoulSpawnerTile.SPAWNED_AT, -1L);
        if (at < 0) return;
        if (SpawnerLogic.kept(at, e.getLevel().getLevel().getGameTime(), SpawnerConfig.tuning().keepSeconds()))
            e.setResult(MobDespawnEvent.Result.DENY);
    }

    // ------------------------------------------------------------------ kits

    /** The kit ladder step of the block at {@code pos}: {@link SpawnerLogic#DE_SPAWNER}, a tier, or -2 for neither. */
    static int stepOf(BlockState state, @Nullable BlockEntity be) {
        if (DeSpawnerRead.isDeSpawner(state.getBlock()) && be != null && DeSpawnerRead.of(be) != null) return SpawnerLogic.DE_SPAWNER;
        if (state.getBlock() instanceof SoulSpawnerBlock b && be instanceof SoulSpawnerTile) return b.tier;
        return -2;
    }

    /** The shown name of a ladder step: DE's Stabilized Spawner, or our tier's block. */
    static Component stepName(int step) {
        if (step < 0) return DEContent.STABILIZED_SPAWNER.get().getName();
        return BLOCK_LIST.get(SpawnerLogic.tier(step)).get().getName();
    }

    /**
     * Soul Spawner Kit: right-click Draconic Evolution's Stabilized Spawner (Wyvern kit) or the Soul Spawner one tier
     * below (Draconic, Chaotic kits) to swap it for the kit's tier in place. The kit is used up.
     */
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
         * onItemUseFirst, not useOn: DE's spawner takes items into itself on right-click (onBlockUse), and the block is
         * asked before Item.useOn. onItemUseFirst runs before the block, after claim mods had their say.
         */
        @Override
        public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            BlockState state = level.getBlockState(pos);
            BlockEntity be = level.getBlockEntity(pos);
            int have = stepOf(state, be);
            if (have < -1) return InteractionResult.PASS;
            Player p = ctx.getPlayer();
            if (p == null || !p.mayBuild()) return InteractionResult.PASS; // adventure mode: a plain item
            String why = SpawnerLogic.refusal(tier, have);
            if (!(p instanceof ServerPlayer player)) return why.isEmpty() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            if (!why.isEmpty()) {
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.soul_spawner_kit." + why, stepName(tier - 1), stepName(tier));
                return InteractionResult.FAIL;
            }
            if (be instanceof SoulSpawnerTile old && !old.owner.edit(player, old::setChanged)) return InteractionResult.FAIL;
            Block next = BLOCK_LIST.get(tier).get();
            if (have == SpawnerLogic.DE_SPAWNER) {
                DeSpawnerRead de = DeSpawnerRead.of(be);
                fromDe(level, pos, de, next, player);
                if (!player.getAbilities().instabuild) give(player, new ItemStack(BuiltInRegistries.ITEM.getValue(
                        Identifier.fromNamespaceAndPath("draconicevolution", SpawnerLogic.deCore(de.tier())))));
            } else {
                upgrade(level, pos, (SoulSpawnerTile) be, next);
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
            Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.soul_spawner_kit.done", stepName(tier));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            tips.add(Component.translatable("tooltip.draconicascension.soul_spawner_kit", stepName(tier - 1), stepName(tier)).withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable(tier == 0 ? "tooltip.draconicascension.soul_spawner_kit.keeps_de"
                    : "tooltip.draconicascension.soul_spawner_kit.keeps").withStyle(ChatFormatting.DARK_GRAY));
            KeyHints.of().rightClick("tooltip.draconicascension.soul_spawner_kit.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            tips.into(tip);
        }
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    /**
     * Swaps DE's spawner at {@code pos} for {@code next}: DE's block entity is removed first (so nothing drops and the
     * new block gets a fresh one), then the soul goes in and the redstone mode is DE's rule (a signal stops it). The
     * kit user owns it. A soul that finds no tile drops (should not happen; never lose it).
     */
    static void fromDe(Level level, BlockPos pos, DeSpawnerRead de, Block next, @Nullable Player placer) {
        level.removeBlockEntity(pos);
        level.setBlock(pos, next.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof SoulSpawnerTile t) {
            if (de.hasSoul()) t.setSoul(de.soul());
            t.setRSMode(IRSSwitchable.RSMode.ACTIVE_LOW);
            if (placer != null) t.owner.placed(placer);
            t.setChanged();
        } else if (de.hasSoul()) {
            Block.popResource(level, pos, de.soul());
        }
    }

    /** Swaps a Soul Spawner for the next tier: soul, OP, redstone mode, count and owner stay. */
    static void upgrade(Level level, BlockPos pos, SoulSpawnerTile old, Block next) {
        CompoundTag settings = old.settings();
        var owner = old.owner;
        level.removeBlockEntity(pos);
        level.setBlock(pos, next.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof SoulSpawnerTile t) {
            t.readSettings(settings);
            t.copyOwner(owner);
            t.setChanged();
        } else if (level instanceof ServerLevel && !old.soul.get().isEmpty()) {
            Block.popResource(level, pos, old.soul.get().copy());
        }
    }
}
