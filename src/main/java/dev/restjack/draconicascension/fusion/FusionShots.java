package dev.restjack.draconicascension.fusion;

import dev.restjack.draconicascension.ui.SidePanel;
import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.draconicevolution.api.crafting.FusionRecipe;
import com.brandon3055.draconicevolution.api.crafting.IFusionRecipe;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.StatusState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}): the Fusion Conductor (one page) mid-craft and with no core. The live view
 * reads the core and injectors through the tile's level, and there is no world, so the crafting shot gives the conductor,
 * core and injectors a stand-in {@link ClientLevel} (allocated without its constructor) that only answers
 * getBlockEntity / registryAccess / dimension / isClientSide. Packets to the server are dropped.
 */
public final class FusionShots {
    private FusionShots() {}

    private static final BlockPos POS = new BlockPos(100, 65, 200), CORE = POS.below();
    private static final Identifier RECIPE = Identifier.fromNamespaceAndPath("draconicevolution", "components/awakened_core");

    public static List<Shot> shots() {
        return List.of(
                new Shot("fusion_conductor_main", () -> screen(true), s -> {}),
                new Shot("fusion_conductor_no_core", () -> screen(false), s -> {}),
                new Shot("fusion_conductor_info", SidePanel.exportOpen("info", () -> screen(true)), s -> {}),
                new Shot("fusion_conductor_settings", SidePanel.exportOpen("settings", () -> screen(true)), s -> {})); // #213
    }

    private static Screen screen(boolean crafting) {
        RecipeHolder<IFusionRecipe> recipe = new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, RECIPE),
                new FusionRecipe(new ItemStack(DEContent.CORE_AWAKENED.get()), Ingredient.of(Items.NETHER_STAR), 16_000_000L, TechLevel.DRACONIC,
                        List.of(new FusionRecipe.FusionIngredient(Ingredient.of(DEContent.INGOT_DRACONIUM_AWAKENED.get()), true),
                                new FusionRecipe.FusionIngredient(Ingredient.of(DEContent.CORE_WYVERN.get()), true))));
        TileFusionConductor tile = new TileFusionConductor(POS, DAContent.FUSION_CONDUCTOR.get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}

            @Override
            public @Nullable RecipeHolder<IFusionRecipe> lockedRecipe() {
                return crafting ? recipe : null; // real lookup needs the server's synced recipe list
            }
        };
        tile.ownerName.set("Player");
        tile.owner.set(UUID.nameUUIDFromBytes("Player".getBytes()));
        tile.crafts.set(37L);
        tile.energyUsed.set(512_400_000L);
        tile.autoCraft.set(true);
        tile.pushOutput.set(false);
        tile.powerInjectors.set(true);
        tile.redstoneMode.set((byte) TileFusionConductor.RS_IGNORE);
        tile.itemHandler.setStackInSlot(TileFusionConductor.CAP_SLOT, new ItemStack(DEContent.CAPACITOR_DRACONIC.get())); // sets the buffer size
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * 0.62));
        if (crafting) {
            tile.recipeLock.set(RECIPE);
            tile.batch.set(4);
            tile.batchLeft.set(2);
            tile.powering.set(true);
            int tier = tile.tier();
            tile.status.set(Component.empty()
                    .append(Component.translatable("fusion_status.draconicevolution.charging", 40.0).withStyle(ChatFormatting.GREEN))
                    .append(Component.literal("\nSpeed " + TileFusionConductor.speed(tier) + "x, energy "
                            + TileFusionConductor.trim(TileFusionConductor.energyFactor(tier)) + "x").withStyle(ChatFormatting.DARK_PURPLE)));
            tile.progress.set(0.4F);
            tile.statusState.set(StatusState.WORKING.id);
            put(tile, 0, DEContent.INGOT_DRACONIUM_AWAKENED.get().getDefaultInstance().copyWithCount(18));
            put(tile, 1, DEContent.CORE_WYVERN.get().getDefaultInstance().copyWithCount(12));
            put(tile, 2, new ItemStack(Items.NETHER_STAR, 3));
            put(tile, 3, DEContent.INGOT_DRACONIUM.get().getDefaultInstance().copyWithCount(40));
            put(tile, TileFusionConductor.OUT_START, DEContent.CORE_AWAKENED.get().getDefaultInstance().copyWithCount(2));
        } else {
            tile.status.set(Component.translatable("screen.draconicascension.fusion_conductor.status.no_core").withStyle(ChatFormatting.RED));
            tile.progress.set(-1F);
            tile.statusState.set(StatusState.STOPPED.id);
            put(tile, 0, DEContent.INGOT_DRACONIUM_AWAKENED.get().getDefaultInstance().copyWithCount(6));
            put(tile, 1, DEContent.CORE_WYVERN.get().getDefaultInstance().copyWithCount(4));
        }
        Inventory inv = ScreenExport.noPlayerInventory();
        FusionConductorMenu menu = new FusionConductorMenu(0, inv, tile);
        if (crafting) world(tile);
        return new FusionConductorGui.Screen(menu, inv, DAContent.FUSION_CONDUCTOR.get().getName());
    }

    private static void put(TileFusionConductor tile, int slot, ItemStack stack) {
        tile.itemHandler.setStackInSlot(slot, stack);
    }

    /**
     * Core under the conductor, mid charge, with eight Draconic injectors: three each side, one stacked pair (split
     * marker), one empty (grey) and one holding an item the conductor did not load (red).
     */
    @SuppressWarnings("unchecked")
    private static void world(TileFusionConductor tile) {
        Map<BlockPos, BlockEntity> tiles = new HashMap<>();
        TileFusionCraftingCore core = new TileFusionCraftingCore(CORE, DEContent.CRAFTING_CORE.get().defaultBlockState());
        ((ManagedBool) ScreenExport.getField(core, TileFusionCraftingCore.class, "crafting")).set(true);
        core.progress.set(0.4F);
        tiles.put(CORE, core);
        List<BlockPos> positions = new ArrayList<>();
        Set<BlockPos> loaded = (Set<BlockPos>) ScreenExport.getField(tile, TileFusionConductor.class, "loaded");
        int[][] at = {{-3, 0, -2}, {-3, 0, 0}, {-3, 1, 0}, {-3, 0, 2}, {3, 0, -2}, {3, 0, 0}, {3, 0, 2}, {3, 1, 0}};
        double[] charge = {0.46, 0.41, 0.38, 0.44, 0.35, 0.40, 0.43, 0};
        for (int i = 0; i < at.length; i++) {
            BlockPos p = CORE.offset(at[i][0], at[i][1], at[i][2]);
            TileFusionCraftingInjector inj = new TileFusionCraftingInjector(p, DEContent.AWAKENED_CRAFTING_INJECTOR.get().defaultBlockState());
            inj.itemHandler.setContentsChangeListener(slot -> {}); // its own listener updates the block, which needs a world
            boolean empty = i == 7;
            if (!empty) inj.itemHandler.setStackInSlot(0, i % 2 == 0 ? new ItemStack(DEContent.INGOT_DRACONIUM_AWAKENED.get()) : new ItemStack(DEContent.CORE_WYVERN.get()));
            inj.singleItem.set(true);
            inj.energyRequired.set(empty ? 0L : 2_000_000L);
            inj.energy.set(Math.round(2_000_000L * charge[i]));
            tiles.put(p, inj);
            positions.add(p);
            if (!empty && i != 6) loaded.add(p); // i == 6: placed by hand (red)
        }
        ScreenExport.setField(core, TileFusionCraftingCore.class, "injectorPositions", positions);
        FakeLevel level = FakeLevel.make(tiles);
        for (BlockEntity be : tiles.values()) ScreenExport.setField(be, BlockEntity.class, "level", level);
        ScreenExport.setField(tile, BlockEntity.class, "level", level);
    }

    /** A ClientLevel shell: no constructor run, so only the overridden lookups below are safe to call. */
    private static final class FakeLevel extends ClientLevel {
        private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        private Map<BlockPos, BlockEntity> tiles;

        @SuppressWarnings("DataFlowIssue")
        private FakeLevel() {
            super(null, null, null, null, 0, 0, null, false, 0L, 0); // never called
        }

        static FakeLevel make(Map<BlockPos, BlockEntity> tiles) {
            try {
                Class<?> u = Class.forName("sun.misc.Unsafe");
                java.lang.reflect.Field f = u.getDeclaredField("theUnsafe");
                f.setAccessible(true);
                FakeLevel level = (FakeLevel) u.getMethod("allocateInstance", Class.class).invoke(f.get(null), FakeLevel.class);
                level.tiles = tiles;
                return level;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("could not allocate a stand-in level", e);
            }
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return tiles.get(pos);
        }

        @Override
        public RegistryAccess registryAccess() {
            return REGISTRIES;
        }

        @Override
        public ResourceKey<Level> dimension() {
            return Level.OVERWORLD;
        }

        @Override
        public boolean isClientSide() {
            return true;
        }
    }
}
