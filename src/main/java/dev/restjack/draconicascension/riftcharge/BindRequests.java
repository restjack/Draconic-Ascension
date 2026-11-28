package dev.restjack.draconicascension.riftcharge;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * "Bind this card to you?" (#42). A blank card used on another player asks them in chat; they click [Accept] or
 * [Decline] (which run /riftcard accept|decline &lt;id&gt;). The card is only bound if the giver still holds that very
 * blank card when the answer comes. Server thread only; requests expire after the configured time.
 */
public final class BindRequests {
    private BindRequests() {}

    private record Request(UUID giver, UUID target, ItemStack card, long until) {}

    private static final Map<Integer, Request> OPEN = new HashMap<>();
    private static int next = 1;

    static void ask(ServerPlayer giver, ServerPlayer target, InteractionHand hand) {
        long now = System.currentTimeMillis();
        OPEN.values().removeIf(r -> r.until < now || (r.giver.equals(giver.getUUID()) && r.target.equals(target.getUUID())));
        int id = next++;
        OPEN.put(id, new Request(giver.getUUID(), target.getUUID(), giver.getItemInHand(hand), now + ChargeConfig.get(ChargeConfig.BIND_TIMEOUT) * 1000L));
        String k = "msg.draconicascension.rift_card.";
        Component accept = Component.translatable(k + "accept").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/riftcard accept " + id))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(k + "accept.info", giver.getGameProfile().name()))));
        Component decline = Component.translatable(k + "decline").withStyle(s -> s.withColor(ChatFormatting.RED).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/riftcard decline " + id))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(k + "decline.info"))));
        target.sendSystemMessage(Component.translatable(k + "ask", giver.getGameProfile().name()).withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(" ").append(accept).append(" ").append(decline));
        giver.sendOverlayMessage(Component.translatable(k + "asked", target.getGameProfile().name()).withStyle(ChatFormatting.AQUA));
    }

    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("riftcard")
                .then(Commands.literal("accept").then(Commands.argument("id", IntegerArgumentType.integer())
                        .executes(c -> answer(c.getSource(), IntegerArgumentType.getInteger(c, "id"), true))))
                .then(Commands.literal("decline").then(Commands.argument("id", IntegerArgumentType.integer())
                        .executes(c -> answer(c.getSource(), IntegerArgumentType.getInteger(c, "id"), false)))));
    }

    private static int answer(CommandSourceStack source, int id, boolean yes) {
        if (!(source.getEntity() instanceof ServerPlayer target)) return 0;
        String k = "msg.draconicascension.rift_card.";
        Request r = OPEN.get(id);
        if (r == null || !r.target.equals(target.getUUID()) || r.until < System.currentTimeMillis()) {
            if (r != null && r.until < System.currentTimeMillis()) OPEN.remove(id);
            target.sendSystemMessage(Component.translatable(k + "expired").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        OPEN.remove(id);
        ServerPlayer giver = source.getServer().getPlayerList().getPlayer(r.giver);
        if (!yes) {
            target.sendSystemMessage(Component.translatable(k + "declined_you").withStyle(ChatFormatting.GRAY));
            if (giver != null) giver.sendSystemMessage(Component.translatable(k + "declined", target.getGameProfile().name()).withStyle(ChatFormatting.RED));
            return 1;
        }
        // the very stack offered, still blank, still in the giver's inventory
        if (giver == null || BindingCard.data(r.card) != null || r.card.isEmpty() || !holds(giver, r.card)) {
            target.sendSystemMessage(Component.translatable(k + "gone").withStyle(ChatFormatting.RED));
            return 0;
        }
        ItemStack one = r.card.split(1);
        BindingCard.bind(one, target);
        if (!giver.getInventory().add(one)) giver.drop(one, false);
        String code = ChargeLogic.codeText(BindingCard.data(one).code());
        target.sendSystemMessage(Component.translatable(k + "bound_you", giver.getGameProfile().name(), code).withStyle(ChatFormatting.LIGHT_PURPLE));
        giver.sendSystemMessage(Component.translatable(k + "bound_other", target.getGameProfile().name(), code).withStyle(ChatFormatting.LIGHT_PURPLE));
        return 1;
    }

    private static boolean holds(ServerPlayer player, ItemStack stack) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i) == stack) return true;
        return false;
    }

    static void clear() {
        OPEN.clear();
    }

    /** Drops expired requests (called once a second). */
    static void expire() {
        long now = System.currentTimeMillis();
        for (Iterator<Request> it = OPEN.values().iterator(); it.hasNext(); ) if (it.next().until < now) it.remove();
    }
}
