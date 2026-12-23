package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * #670: the Weave Logic Card, one item for every gate ({@link WeaveGates.Gate}). Its settings ride on the item in the
 * {@link Weave#LOGIC} component, so a card taken out of a Weave I/O keeps them. Right-click a Weave I/O to put it in a
 * logic slot (the settings are then changed in the I/O's Logic view); right-click the air to pick its gate (sneak: the
 * one before). A card with no component is an AND gate on Red and Blue to Green.
 */
public class WeaveLogicCardItem extends Item {
    public WeaveLogicCardItem(Properties properties) {
        super(properties);
    }

    public static WeaveGates.Settings settings(ItemStack stack) {
        CustomData d = stack.get(Weave.LOGIC.get());
        return d == null ? WeaveGates.Settings.DEFAULT : WeaveLogicCards.load(d.copyTag());
    }

    public static void setSettings(ItemStack stack, WeaveGates.Settings s) {
        if (s.equals(WeaveGates.Settings.DEFAULT)) stack.remove(Weave.LOGIC.get());
        else stack.set(Weave.LOGIC.get(), CustomData.of(WeaveLogicCards.save(s, new CompoundTag())));
    }

    /** Right-click the air: the next gate (sneak: the one before); the colours stay. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        WeaveGates.Settings s = settings(stack);
        WeaveGates.Gate[] all = WeaveGates.Gate.values();
        WeaveGates.Gate g = all[Math.floorMod(s.gate().ordinal() + (player.isShiftKeyDown() ? -1 : 1), all.length)];
        if (stack.getCount() > 1) { // one card of a stack changes; the rest stay as they were
            ItemStack one = stack.split(1);
            setSettings(one, s.withGate(g));
            if (!sp.getInventory().add(one)) sp.drop(one, false);
        } else setSettings(stack, s.withGate(g));
        Feedback.bar(sp, Feedback.Kind.ROW, "msg.draconicascension.weave.logic.gate", gateName(g));
        return InteractionResult.SUCCESS;
    }

    public static Component gateName(WeaveGates.Gate g) {
        return Component.translatable("weave.draconicascension.logic." + g.id());
    }

    /** "AND: Red and Blue to Green", the card's settings in one line (the tooltip, Jade and the screen). */
    public static Component describe(WeaveGates.Settings s) {
        String k = "weave.draconicascension.logic.line." + s.gate().id();
        Component a = WeaveCard.colourName(s.a()), out = WeaveCard.colourName(s.out());
        Component b = s.b() < 0 ? Component.translatable("weave.draconicascension.logic.none") : WeaveCard.colourName(s.b());
        return switch (s.gate()) {
            case NOT -> Component.translatable(k, a, out);
            case TIMER -> Component.translatable(s.b() < 0 ? k : k + ".enable", dev.restjack.draconicascension.ui.NumberFormat.seconds(s.n()), out, b);
            case COUNTER -> Component.translatable(s.b() < 0 ? k : k + ".reset", a, s.n(), out, b);
            case COMPARE -> Component.translatable(k, a, WeaveGates.OP_SIGNS[s.op()], s.b() < 0 ? Component.literal(String.valueOf(s.n())) : b, out);
            case LATCH -> Component.translatable(s.b() < 0 ? k : k + ".reset", a, out, b);
            default -> Component.translatable(k, a, b, out);
        };
    }

    @Override
    public Component getName(ItemStack stack) {
        CustomData d = stack.get(Weave.LOGIC.get());
        if (d == null) return super.getName(stack);
        return Component.translatable("item.draconicascension.weave_logic_card.named", gateName(settings(stack).gate()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        WeaveGates.Settings s = settings(stack);
        tips.add(Component.translatable("tooltip.draconicascension.weave_logic_card").withStyle(ChatFormatting.GRAY));
        tips.add(describe(s).copy().withStyle(ChatFormatting.AQUA));
        tips.detail(Component.translatable("tooltip.draconicascension.weave_logic_card." + s.gate().id()).withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick("tooltip.draconicascension.weave_logic_card.use").sneakRightClick("tooltip.draconicascension.weave_logic_card.use.back")
                .lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }
}
