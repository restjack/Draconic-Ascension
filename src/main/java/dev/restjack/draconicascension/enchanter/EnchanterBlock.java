package dev.restjack.draconicascension.enchanter;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Draconic Enchanter tier block (#422): Wyvern, Draconic or Chaotic. DA's own model: a graphite plinth with the tier's
 * stripe and a glowing rune ring on top. The screen does the work; see {@link EnchanterTile}.
 */
public class EnchanterBlock extends EntityBlockBCore {
    public final int tier;

    public EnchanterBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        setMobResistant();
        setExplosionResistant();
        setBlockEntity(() -> Enchanters.TILE.get(), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        EnchanterLogic.Tuning u = EnchanterConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.enchanter.what").withStyle(ChatFormatting.GRAY));
        int bonus = u.bonus()[tier];
        tip.detail((bonus > 0 ? Component.translatable("tooltip.draconicascension.enchanter.cap", bonus)
                : Component.translatable("tooltip.draconicascension.enchanter.cap_vanilla")).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.enchanter.power", NumberFormat.full(u.buffer()[tier]),
                NumberFormat.full(u.input()[tier])).withStyle(ChatFormatting.DARK_GRAY));
        var saved = stack.get(Enchanters.DATA.get());
        if (saved != null) {
            long e = saved.copyTag().getLongOr("e", 0L);
            if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.enchanter.stored", NumberFormat.fullOp(e)).withStyle(ChatFormatting.AQUA));
            int known = EnchanterTile.library(saved.copyTag()).size();
            if (known > 0) tip.add(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("tooltip.draconicascension.enchanter.knows", known), known).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
