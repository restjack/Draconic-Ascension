package dev.restjack.draconicascension.deco;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Decorative blocks (issue #67), feature switch {@code decorative}: per tier (Drake, Wyvern, Draconic, Chaotic) a
 * building set (polished stone, bricks, tiles, chiseled, their stairs, slabs and walls (#354), a pillar, a capital (#355) and a base
 * (#364), a glyph floor tile (#356), a crystal-capped wall), crystal fences,
 * fence gates, doors (#298) and trapdoors (#349), Crystal Glass (#371, the clear one #378), Rift rune stone, energy trim, crystal lights, Rift lamps and crystal lanterns (each with a redstone
 * mode, {@link LightMode}), a trophy pedestal and a Dragon Bust and Dragon Head (#372), a Decorative Pipe that carries nothing (#373); and one Decorative Crystal (#224, {@link DecoCrystalBlock}). The old inverted lights and lamps (#129) stay registered as hidden
 * blocks of the same class: no creative tab, recipe or JEI entry; placed ones load as the plain block in the other mode
 * ({@code Migrations}) and their items place it.
 * <p>
 * Every model, texture, loot table, recipe, tag and name comes from tools/make_deco_blocks.py; the ids here and there
 * must match ({@code DecoFilesTest}). The owner picked the looks from docs/mockups/deco-*.html (2026-12-06).
 */
public final class Deco {
    private Deco() {}

    public static final String[] TIERS = DecoIds.TIERS;

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** Every decorative block id, in registration order (the creative tab shows them in this order). */
    public static final Map<String, DeferredHolder<Block, ? extends Block>> ALL = new LinkedHashMap<>();
    public static final List<DeferredHolder<Block, TrophyPedestalBlock>> PEDESTALS = new ArrayList<>();
    public static final List<DeferredHolder<Block, CrystalLightBlock>> LIGHTS = new ArrayList<>();
    public static final List<DeferredHolder<Block, RiftLampBlock>> LAMPS = new ArrayList<>();
    public static final List<DeferredHolder<Block, PillarLanternBlock>> LANTERNS = new ArrayList<>();
    /** Hidden since #129 (old saves only): same class as {@link #LIGHTS}, With signal. */
    public static final List<DeferredHolder<Block, CrystalLightBlock>> INVERTED_LIGHTS = new ArrayList<>();
    /** Hidden since #129 (old saves only): same class as {@link #LAMPS}, Without signal. */
    public static final List<DeferredHolder<Block, RiftLampBlock>> INVERTED_LAMPS = new ArrayList<>();
    public static final List<DeferredHolder<Block, EnergyTrimBlock>> TRIMS = new ArrayList<>();
    /** The crystal fence gates, one per tier (#311: stacked ones join). */
    public static final List<DeferredHolder<Block, CrystalGateBlock>> GATES = new ArrayList<>();
    /** The Crystal Doors, one per tier (#298). */
    public static final List<DeferredHolder<Block, CrystalDoorBlock>> DOORS = new ArrayList<>();
    /** #354: the plain stone walls, four per tier (polished, brick, tile, chiseled), tier by tier. */
    public static final List<DeferredHolder<Block, DecoWallBlock>> STONE_WALLS = new ArrayList<>();
    /** #354: the Crystal Fences, one per tier (they join DA walls). */
    public static final List<DeferredHolder<Block, CrystalFenceBlock>> FENCES = new ArrayList<>();
    /** #355: the Stone Pillars, one per tier. */
    public static final List<DeferredHolder<Block, StonePillarBlock>> PILLARS = new ArrayList<>();
    /** #355: the Stone Capitals, one per tier. */
    public static final List<DeferredHolder<Block, StoneCapitalBlock>> CAPITALS = new ArrayList<>();
    /** #364: the Stone Bases, one per tier. */
    public static final List<DeferredHolder<Block, StoneBaseBlock>> BASES = new ArrayList<>();
    /** #356: the Glyph Tiles, one per tier. */
    public static final List<DeferredHolder<Block, GlyphTileBlock>> GLYPHS = new ArrayList<>();
    /** The Crystal Trapdoors, one per tier (#349). */
    public static final List<DeferredHolder<Block, CrystalTrapdoorBlock>> TRAPDOORS = new ArrayList<>();
    /** #371: the Crystal Glass and Tinted Crystal Glass, two per tier, tier by tier; then (#378) the Clear Crystal Glass, one per tier. */
    public static final List<DeferredHolder<Block, CrystalGlassBlock>> GLASS = new ArrayList<>();
    /** #372: the Dragon Bust and Dragon Head, two per tier, tier by tier. */
    public static final List<DeferredHolder<Block, DragonStatueBlock>> STATUES = new ArrayList<>();
    /** #373: the Decorative Pipes, one per tier (they carry nothing). */
    public static final List<DeferredHolder<Block, DecoPipeBlock>> PIPES = new ArrayList<>();

    private static final MapColor[] COLOUR = {MapColor.COLOR_LIGHT_BLUE, MapColor.COLOR_PURPLE, MapColor.COLOR_ORANGE, MapColor.COLOR_RED};

    /** #224: the Decorative Crystal (one block; style and tier are block properties). */
    public static final DeferredHolder<Block, DecoCrystalBlock> CRYSTAL;

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrophyPedestalTile>> PEDESTAL_TILE = TILES.register("trophy_pedestal",
            () -> new BlockEntityType<>(TrophyPedestalTile::new, PEDESTALS.stream().map(DeferredHolder::get).toArray(Block[]::new)));
    /** #224: a Decorative Crystal's (every one since #361, for its renderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DecoCrystalTile>> CRYSTAL_TILE = TILES.register(DecoCrystal.ID,
            () -> new BlockEntityType<>(DecoCrystalTile::new, Deco.CRYSTAL.get()));

    static {
        for (int i = 0; i < TIERS.length; i++) {
            String t = TIERS[i];
            var id = DecoIds.ids(t);
            MapColor colour = COLOUR[i];
            Supplier<BlockBehaviour.Properties> stone = () -> BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE)
                    .strength(2F, 6F).sound(SoundType.DEEPSLATE_BRICKS);
            var polished = block(id.get("polished"), JoiningBlock::new, stone, null); // #71: joins into panels
            var bricks = block(id.get("bricks"), p -> new Block(p), stone, null);
            var tiles = block(id.get("tiles"), p -> new Block(p), stone, null);
            block(id.get("chiseled"), p -> new Block(p), stone, null);
            block(id.get("polished_stairs"), p -> new StairBlock(polished.get().defaultBlockState(), p), stone, null);
            block(id.get("polished_slab"), SlabBlock::new, stone, null);
            block(id.get("brick_stairs"), p -> new StairBlock(bricks.get().defaultBlockState(), p), stone, null);
            block(id.get("brick_slab"), SlabBlock::new, stone, null);
            block(id.get("tile_stairs"), p -> new StairBlock(tiles.get().defaultBlockState(), p), stone, null);
            block(id.get("tile_slab"), SlabBlock::new, stone, null);
            // #354: a plain wall per set, after the slabs so the tab shows each set's stairs, slab and wall together
            for (String k : new String[] {"polished_wall", "brick_wall", "tile_wall", "chiseled_wall"})
                STONE_WALLS.add(block(id.get(k), DecoWallBlock::new, () -> stone.get().forceSolidOn(), null));
            // #355: a pillar (any axis, stacked ones join) and its wide capital, after the walls
            PILLARS.add(block(id.get("pillar"), StonePillarBlock::new, stone, null));
            CAPITALS.add(block(id.get("capital"), StoneCapitalBlock::new, stone, null));
            BASES.add(block(id.get("base"), StoneBaseBlock::new, stone, null)); // #364: the foot, after the capital
            // #356: a floor tile with a carved rune that glows with a signal and works as a pressure plate
            GLYPHS.add(block(id.get("glyph"), GlyphTileBlock::new, () -> stone.get().lightLevel(GlyphTileBlock::lightOf), "glyph"));
            // #354: DA walls and Crystal Fences join each other
            block(id.get("wall"), DecoWallBlock::new, () -> stone.get().forceSolidOn().lightLevel(s -> 7), null);
            FENCES.add(block(id.get("fence"), CrystalFenceBlock::new, () -> stone.get().forceSolidOn().lightLevel(s -> 7), null));
            GATES.add(block(id.get("gate"), p -> new CrystalGateBlock(p, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE),
                    () -> stone.get().forceSolidOn(), null)); // #311: stacked gates join
            DOORS.add(block(id.get("door"), CrystalDoorBlock::new, CrystalOpenings::props, null)); // #298
            TRAPDOORS.add(block(id.get("trapdoor"), CrystalTrapdoorBlock::new,
                    () -> CrystalOpenings.props().isValidSpawn(Blocks::never), null)); // #349: no mob spawns on it, like vanilla's
            for (boolean tinted : new boolean[] {false, true}) // #371: framed glass; joins the very same glass
                GLASS.add(block(id.get(tinted ? "tinted_glass" : "glass"), p -> new CrystalGlassBlock(p, tinted), () -> glass(colour), null));
            GLASS.add(block(id.get("clear_glass"), p -> new CrystalGlassBlock(p, false), () -> glass(colour), null)); // #378: no streaks
            block(id.get("rune"), JoiningBlock::new, () -> stone.get().mapColor(colour).lightLevel(s -> 6), null);
            TRIMS.add(block(id.get("trim"), EnergyTrimBlock::new, () -> BlockBehaviour.Properties.of().mapColor(colour)
                    .strength(0.5F).noCollision().sound(SoundType.METAL).lightLevel(s -> 7).pushReaction(PushReaction.DESTROY), "trim"));
            // #373: an energy-pipe look that carries nothing; joins the same pipe and shows a flange on DA machines
            PIPES.add(block(id.get("pipe"), DecoPipeBlock::new, () -> BlockBehaviour.Properties.of().mapColor(colour)
                    .strength(1.5F, 6F).noOcclusion().sound(SoundType.METAL), "pipe"));
            LIGHTS.add(light(id.get("light"), colour, LightMode.WITHOUT_SIGNAL, "light"));
            // Hidden old inverted blocks (#129): the same classes, in the other mode (POWERED / LIT still mean "gets a signal")
            INVERTED_LIGHTS.add(light(id.get("inv_light"), colour, LightMode.WITH_SIGNAL, "inv_light"));
            LAMPS.add(lamp(id.get("lamp"), colour, LightMode.WITH_SIGNAL, "lamp"));
            INVERTED_LAMPS.add(lamp(id.get("inv_lamp"), colour, LightMode.WITHOUT_SIGNAL, "inv_lamp"));
            LANTERNS.add(block(id.get("lantern"), PillarLanternBlock::new, () -> BlockBehaviour.Properties.of().mapColor(colour)
                    .strength(1.5F).noOcclusion().sound(SoundType.LANTERN).lightLevel(s -> LightMode.light(s, PillarLanternBlock.POWERED, 15))
                    .pushReaction(PushReaction.DESTROY), null));
            PEDESTALS.add(block(id.get("pedestal"), TrophyPedestalBlock::new, () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE).strength(2F, 6F).noOcclusion().sound(SoundType.METAL).lightLevel(s -> 7), "pedestal"));
            for (boolean wall : new boolean[] {false, true}) // #372: carved dragon bust and wall head; they sit on the pedestal
                STATUES.add(block(id.get(wall ? "head" : "bust"), p -> new DragonStatueBlock(p, wall), () -> stone.get().noOcclusion()
                        .pushReaction(PushReaction.DESTROY), "statue"));
        }
        // Rainbow: the crystal light and inverted light again, with a texture whose colour fades through the hues
        var rainbow = DecoIds.rainbowIds();
        LIGHTS.add(light(rainbow.get("light"), MapColor.COLOR_PINK, LightMode.WITHOUT_SIGNAL, "light"));
        INVERTED_LIGHTS.add(light(rainbow.get("inv_light"), MapColor.COLOR_PINK, LightMode.WITH_SIGNAL, "inv_light"));
        // #224: one Decorative Crystal; the picker sets its style, tier and options
        CRYSTAL = block(DecoCrystal.ID, DecoCrystalBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(1F).noOcclusion().sound(SoundType.AMETHYST_CLUSTER).lightLevel(DecoCrystalBlock::lightOf)
                .pushReaction(PushReaction.DESTROY), "deco_crystal");
    }

    /** #371: Crystal Glass, like vanilla glass (no spawns, not solid for redstone, suffocation or view) but a little harder. */
    private static BlockBehaviour.Properties glass(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.HAT)
                .strength(0.6F).sound(SoundType.GLASS).noOcclusion().isValidSpawn(Blocks::never)
                .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    /** A crystal light (light 14 while its mode says lit), placing in {@code mode}. */
    private static DeferredHolder<Block, CrystalLightBlock> light(String name, MapColor colour, LightMode mode, String tooltip) {
        return block(name, p -> new CrystalLightBlock(p, mode), () -> BlockBehaviour.Properties.of().mapColor(colour)
                .strength(1F).noOcclusion().sound(SoundType.AMETHYST_CLUSTER).pushReaction(PushReaction.DESTROY)
                .lightLevel(s -> LightMode.light(s, CrystalLightBlock.POWERED, 14)), tooltip);
    }

    /** A Rift lamp (light 15 while its mode says lit), placing in {@code mode}. */
    private static DeferredHolder<Block, RiftLampBlock> lamp(String name, MapColor colour, LightMode mode, String tooltip) {
        return block(name, p -> new RiftLampBlock(p, mode), () -> BlockBehaviour.Properties.of().mapColor(colour)
                .strength(1.5F).sound(SoundType.METAL).lightLevel(s -> LightMode.light(s, RedstoneLampBlock.LIT, 15)), tooltip);
    }

    @SuppressWarnings("unchecked")
    private static <B extends Block> DeferredHolder<Block, B> block(String name, Function<BlockBehaviour.Properties, B> make,
            Supplier<BlockBehaviour.Properties> props, String tooltip) {
        DeferredHolder<Block, B> holder = BLOCKS.register(name, id -> make.apply(props.get().setId(ResourceKey.create(Registries.BLOCK, id))));
        ITEMS.register(name, id -> {
            Item.Properties props2 = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
            // #298: a door's item places both halves (vanilla's door item: it clears the block above first)
            return holder.get() instanceof DoorBlock ? new DoubleHighBlockItem(holder.get(), props2) : new DecoItem(holder.get(), props2, tooltip);
        });
        ALL.put(name, holder);
        return holder;
    }

    /** The block item, with one grey line for the blocks that do something (light, lamp, trim, pedestal). */
    static final class DecoItem extends BlockItem {
        private final String tooltip;

        DecoItem(Block block, Item.Properties props, String tooltip) {
            super(block, props);
            this.tooltip = tooltip;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            if (tooltip != null) tips.add(Component.translatable("tooltip.draconicascension.deco." + tooltip).withStyle(ChatFormatting.GRAY));
            if (getBlock() instanceof CrystalLightBlock) {
                int shape = LightShapeNet.shapeOf(stack);
                tips.add(Component.translatable("tooltip.draconicascension.deco.shape",
                        Component.literal(LightShapes.label(shape) + ": ").append(Component.translatable(LightShapes.nameKey(shape)))).withStyle(ChatFormatting.AQUA));
            }
            boolean light = getBlock() instanceof CrystalLightBlock;
            if (light || getBlock() instanceof RiftLampBlock || getBlock() instanceof PillarLanternBlock) { // #129: mode, then key hints
                tips.add(LightMode.ofItem(stack).said().withStyle(ChatFormatting.GRAY));
                (light ? LightMode.LIGHT_HINTS : LightMode.CYCLE_HINTS).lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            }
            if (getBlock() instanceof TrophyPedestalBlock) { // #151: a pedestal that carries its item says what and whose
                ItemStack held = TrophyPedestalTile.carriedItem(stack, context.registries());
                if (!held.isEmpty()) tips.add(Component.translatable("tooltip.draconicascension.trophy_pedestal.holds", held.getHoverName()).withStyle(ChatFormatting.AQUA));
                String ownerName = TrophyPedestalTile.carriedOwnerName(stack);
                if (!held.isEmpty() && !ownerName.isEmpty())
                    tips.add(Component.translatable("tooltip.draconicascension.trophy_pedestal.owner", ownerName).withStyle(ChatFormatting.GRAY));
            }
            if (getBlock() instanceof DecoCrystalBlock) { // #224: what it places, then the key hint
                var state = DecoCrystalNet.stateOf(stack);
                tips.add(Component.translatable("tooltip.draconicascension.deco_crystal.style", Component.translatable(
                        state.getValue(DecoCrystalBlock.STYLE).nameKey()), Component.translatable(state.getValue(DecoCrystalBlock.TIER).nameKey()))
                        .withStyle(ChatFormatting.AQUA));
                DecoCrystalBlock.HINTS.lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            }
            if (getBlock() instanceof GlyphTileBlock) // #356: the rune keys
                GlyphTileBlock.HINTS.lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            if (getBlock() instanceof TrophyPedestalBlock) // #127: key hints last
                TrophyPedestalBlock.USE_HINTS.lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            tips.into(out);
        }

        /** #151: a pedestal item that carries an item and is destroyed (lava, fire, cactus) drops that item, not loses it. */
        @Override
        public void onDestroyed(ItemEntity entity) {
            super.onDestroyed(entity);
            if (!(getBlock() instanceof TrophyPedestalBlock)) return;
            ItemStack held = TrophyPedestalTile.carriedItem(entity.getItem(), entity.level().registryAccess());
            if (!held.isEmpty()) ItemUtils.onContainerDestroyed(entity, java.util.stream.Stream.of(held));
        }

        /**
         * Crystal lights: sneak + use (in the air or on a block) opens the shape and mode screen instead of placing. The
         * Decorative Crystal (#224) opens its picker the same way.
         */
        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (getBlock() instanceof DecoCrystalBlock && player.isSecondaryUseActive()) {
                ItemStack held = player.getItemInHand(hand);
                if (level.isClientSide()) DecoCrystalNet.opener.open(hand, null, DecoCrystalNet.stateOf(held));
                return InteractionResult.SUCCESS;
            }
            if (!(getBlock() instanceof CrystalLightBlock) || !player.isSecondaryUseActive()) return super.use(level, player, hand);
            ItemStack held = player.getItemInHand(hand);
            if (level.isClientSide()) LightShapeNet.opener.open(hand, null, LightShapeNet.shapeOf(held), LightMode.ofItem(held));
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Player player = ctx.getPlayer();
            if (!(getBlock() instanceof CrystalLightBlock || getBlock() instanceof DecoCrystalBlock) || player == null
                    || !player.isSecondaryUseActive()) return super.useOn(ctx);
            return use(ctx.getLevel(), player, ctx.getHand());
        }
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        modBus.addListener(LightShapeNet::register);
        modBus.addListener(DecoCrystalNet::register); // #224
        dev.restjack.draconicascension.LoadMigrations.addFix(DecoCrystalUpgrade.FIX); // #361, #365: block entity only for Animated crystals
    }
}
