package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A Soul Spawner upgrade card (#313): Speed, Count, Range, No Player or Light ({@link SpawnerUpgrades.Kind}). Goes into
 * the spawner's card slots on its screen, the Rift Vault's card pattern ({@code VaultCardItem}). The tooltip shows the
 * server's numbers.
 */
public class SpawnerCardItem extends Item {
    public final SpawnerUpgrades.Kind kind;

    public SpawnerCardItem(Properties properties, SpawnerUpgrades.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    /** The card an item stack is, or null when it isn't one. */
    public static @Nullable SpawnerUpgrades.Kind kind(ItemStack stack) {
        return stack != null && stack.getItem() instanceof SpawnerCardItem c ? c.kind : null;
    }

    /** The card's short shown name ("Speed"), for the item tooltip, Jade and the screen. */
    public static Component shortName(SpawnerUpgrades.Kind k) {
        return Component.translatable("tooltip.draconicascension.spawner_card.short." + k.id());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.spawner_card.";
        SpawnerUpgrades.Tuning up = SpawnerConfig.upgrades();
        Component what = switch (kind) {
            case SPEED -> Component.translatable(k + "speed", up.speedDelayPercent());
            case COUNT -> Component.translatable(k + "count", up.countPercent());
            case RANGE -> {
                int side = up.rangeSpawnArea() * 2 + 1;
                yield Component.translatable(k + "range", side, SpawnerLogic.SPAWN_DOWN + SpawnerLogic.SPAWN_UP + 1, side);
            }
            case NO_PLAYER -> Component.translatable(k + "no_player");
            case LIGHT -> Component.translatable(k + "light");
        };
        tips.add(what.copy().withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "cost", NumberFormat.full(up.cost(kind))).withStyle(ChatFormatting.DARK_GRAY));
        if (kind == SpawnerUpgrades.Kind.NO_PLAYER || kind == SpawnerUpgrades.Kind.LIGHT)
            tips.detail(Component.translatable(k + kind.id() + ".when").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "where").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
