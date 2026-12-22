package dev.restjack.draconicascension.companion;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Companion Charger (#613 part 3): a dark steel block with blue light strips and a heart window. Right-click it with a
 * Crystal Seed to put the seed in; with power it regrows the companion on top of it ({@link CompanionChargerTile}).
 * Right-click with an empty hand: what it is doing; sneak and right-click with an empty hand: take the seed back out.
 * It also heals companions near it and fast on top of it, for power. Part 5: a Dormant Crystal Core or a picked-up
 * companion goes in too, and right-clicking with the next tier's upgrade material regrows it one tier up.
 */
public class CompanionChargerBlock extends EntityBlockBCore {
    public CompanionChargerBlock(Properties properties) {
        super(properties);
        setBlockEntity(() -> Companions.CHARGER_TILE.get(), true);
    }

    @Override
    public InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // a seed, core or picked-up companion goes in; part 5: an upgrade material is added to the one inside
        boolean holder = CompanionChargerTile.kindOf(stack) != null && stack.get(Companions.DATA.get()) != null;
        if (!holder && CompanionUpgrade.materialTier(stack) < 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof CompanionChargerTile t) {
            if (holder) t.insert(player, stack);
            else t.addMaterial(player, stack);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof CompanionChargerTile t) {
            if (player.isSecondaryUseActive()) t.takeOut(player);
            else t.tellStatus(player);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        String k = "tooltip.draconicascension.companion_charger.";
        tip.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "cost", NumberFormat.shortNum(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), 0)),
                NumberFormat.duration(CompanionConfig.regrowSeconds())).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.detail(Component.translatable(k + "heal").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "use").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
