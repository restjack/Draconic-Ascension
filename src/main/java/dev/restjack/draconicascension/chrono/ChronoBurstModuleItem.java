package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * #513: the Chrono Burst Module. The Shield Gauntlet has no module slots, so the module is fitted by using it while a
 * gauntlet is worn (a Curios hands slot or the off hand): it is used up and the gauntlet gets the {@code chrono_burst}
 * component ({@link ChronoBurst#install}). It stays in the gauntlet, and fusion to the next tier keeps it.
 */
public class ChronoBurstModuleItem extends Item {
    /** The Chrono burst key as the player set it (the client fills it in; null on a server). */
    public static java.util.function.Supplier<Component> burstKey = () -> null;

    public ChronoBurstModuleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        String why = ChronoBurst.install(player, stack);
        if (why == null) {
            Feedback.bar(player, Feedback.Kind.DONE, ChronoBurst.MSG + "fitted");
            return InteractionResult.SUCCESS_SERVER;
        }
        Feedback.bar(player, Feedback.Kind.FAIL, ChronoBurst.MSG + why);
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.chrono_burst_module.";
        ChronoLogic.Tuning t = ChronoConfig.tuning();
        ChronoLogic.Burst b = ChronoConfig.burst();
        int mult = ChronoLogic.burstMultiplier(t, b);
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "stats", mult, NumberFormat.seconds(b.ticks()), NumberFormat.seconds(b.cooldown())).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.detail(Component.translatable(k + "fit").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "cost", NumberFormat.full(ChronoLogic.costPerBlock(t.baseCost(), mult))).withStyle(ChatFormatting.GOLD));
        tips.detail(Component.translatable(k + "key", key()).withStyle(ChatFormatting.GOLD));
        tips.into(tip);
    }

    /** The key's name, or "(unbound)" on a server or when it has no key. */
    public static Component key() {
        Component c = burstKey.get();
        return c != null ? c : Component.translatable("tooltip.draconicascension.shield_gauntlet.no_key");
    }
}
