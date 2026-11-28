package dev.restjack.draconicascension;

import net.minecraft.core.BlockPos;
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
 */
public final class Dismantle {
    private Dismantle() {}

    private static final TagKey<Item> WRENCH = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "tools/wrench"));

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
        if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) return;

        BlockEntity be = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, be, player, ItemStack.EMPTY);
        state.getBlock().playerWillDestroy(level, pos, state, player);
        if (!level.removeBlock(pos, false)) return;
        state.getBlock().destroy(level, pos, state);
        for (ItemStack stack : drops) if (!player.getInventory().add(stack)) player.drop(stack, false);
        var sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2F, sound.getPitch() * 0.8F);
    }
}
