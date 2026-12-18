package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.IDataRetainingTile;
import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.utils.ItemNBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Nameable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.List;

/**
 * Sneak + right-click any of our blocks with a wrench (anything in {@code #c:tools/wrench}) to pick it up at once:
 * the block goes straight into your inventory with the same drops as breaking it (so settings, stored energy and
 * channels travel with it). Claim / protection mods still get their say through the normal break event.
 * <p>
 * Audit L5: unbreakable blocks (destroy speed below 0, such as a pedestal's portal) and blocks out of reach are left
 * alone (the 26.1 name for canInteractWithBlock is isWithinBlockInteractionRange). A Brandon's Core block whose tile keeps data on its item the Brandon's Core way ({@code saveToItem()}, the
 * Fusion Conductor's stored OP) gets the same single stack {@code BlockBCore.playerDestroy} would make, because the
 * loot table (what {@link Block#getDrops} reads) does not copy that data.
 */
public final class Dismantle {
    private Dismantle() {}

    public static final TagKey<Item> WRENCH = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "tools/wrench"));

    static void register() {
        NeoForge.EVENT_BUS.addListener(Dismantle::onRightClick);
    }

    static boolean applies(BlockState state, ItemStack held, boolean sneaking) {
        return sneaking && held.is(WRENCH) && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(DraconicAscension.MODID);
    }

    private static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (!applies(state, event.getItemStack(), event.getEntity().isShiftKeyDown())) return;
        // Both sides: stop the wrench's own use (rotate etc.) and the block's own shift-click.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return;
        if (state.getDestroySpeed(level, pos) < 0 || !player.isWithinBlockInteractionRange(pos, 1)) return;
        if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) return;

        BlockEntity be = level.getBlockEntity(pos);
        List<ItemStack> drops = asWrench(() -> {
            ItemStack kept = retained(state, be);
            List<ItemStack> d = kept != null ? List.of(kept) : Block.getDrops(state, level, pos, be, player, ItemStack.EMPTY);
            state.getBlock().playerWillDestroy(level, pos, state, player);
            if (!level.removeBlock(pos, false)) return null;
            state.getBlock().destroy(level, pos, state);
            return d;
        });
        if (drops == null) return;
        for (ItemStack stack : drops) if (!player.getInventory().add(stack)) player.drop(stack, false);
        var sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2F, sound.getPitch() * 0.8F);
    }

    private static boolean wrenching;

    /**
     * #579: true while a wrench pick-up works out the drops and removes the block, so a block can tell it apart from
     * breaking (the Quarry Controller keeps its modules on the item only then).
     */
    public static boolean wrenching() {
        return wrenching;
    }

    /** #579: runs {@code body} as a wrench pick-up ({@link #wrenching}); also for GameTests. */
    public static <T> T asWrench(java.util.function.Supplier<T> body) {
        boolean was = wrenching;
        wrenching = true;
        try {
            return body.get();
        } finally {
            wrenching = was;
        }
    }

    /** The stack {@code BlockBCore.playerDestroy} makes instead of the loot table's drops, or null when it would not. */
    private static ItemStack retained(BlockState state, BlockEntity be) {
        if (!(state.getBlock() instanceof BlockBCore)) return null;
        ItemStack stack = null;
        if (be instanceof IDataRetainingTile tile && tile.saveToItem()) {
            CompoundTag data = new CompoundTag();
            tile.writeToItemStack(data, true);
            if (!data.isEmpty()) {
                stack = new ItemStack(state.getBlock(), 1);
                ItemNBTHelper.updateCompound(stack, tag -> tag.put(BlockBCore.BC_TILE_DATA_TAG, data));
            }
        }
        if (be instanceof Nameable n && n.hasCustomName()) {
            if (stack == null) stack = new ItemStack(state.getBlock(), 1);
            stack.set(DataComponents.CUSTOM_NAME, n.getName());
        }
        return stack;
    }
}
