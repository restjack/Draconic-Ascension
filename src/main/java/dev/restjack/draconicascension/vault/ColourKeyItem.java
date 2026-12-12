package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Vault Colour Key (job 19): one item in the 16 dye colours (the colour is a component). Right-click one of the three inlays on a
 * vault's front to set that colour; the vault moves to the matching channel (asking first when items are involved).
 * The key is never used up.
 */
public class ColourKeyItem extends Item {
    public ColourKeyItem(Properties properties) {
        super(properties);
    }

    /** A key of colour {@code c}; white is the plain item (no component), so crafted and creative white keys stack. */
    public static ItemStack of(int c) {
        ItemStack s = new ItemStack(RiftVaults.COLOUR_KEY.get());
        if (c != 0) s.set(RiftVaults.COLOUR.get(), Math.floorMod(c, VaultKey.COLOURS));
        return s;
    }

    public static int colourOf(ItemStack stack) {
        Integer c = stack.get(RiftVaults.COLOUR.get());
        return c == null ? 0 : Math.floorMod(c, VaultKey.COLOURS);
    }

    /** The colour of the key in the player's main hand (else off hand), or -1. */
    public static int heldColour(Player p) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(h);
            if (s.getItem() instanceof ColourKeyItem) return colourOf(s);
        }
        return -1;
    }

    /** onItemUseFirst: the vault's own right-click (open) must not run first. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof VaultTile tile)) return InteractionResult.PASS;
        int inlay = VaultBlock.inlayAt(level.getBlockState(pos), pos, ctx.getClickedFace(), ctx.getClickLocation());
        if (inlay < 0) {
            // the lid's top: say where the inlays are; anywhere else the vault opens as usual
            if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
            if (ctx.getPlayer() instanceof ServerPlayer p) VaultNetwork.tell(p, "use_lid");
            return InteractionResult.SUCCESS;
        }
        if (ctx.getPlayer() instanceof ServerPlayer p) tile.colourFromKey(p, inlay, colourOf(stack));
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.draconicascension.rift_colour_key.coloured", VaultNetwork.colourName(colourOf(stack)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.rift_colour_key").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable("tooltip.draconicascension.rift_colour_key.keeps").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick("tooltip.draconicascension.rift_colour_key.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }
}
