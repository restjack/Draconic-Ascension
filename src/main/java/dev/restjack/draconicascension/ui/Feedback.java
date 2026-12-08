package dev.restjack.draconicascension.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/**
 * Chat and action-bar lines (#133): one look for every message DA sends a player, the same colours as the command
 * replies of #132 ({@link CommandFeedback} takes its colours from {@link Kind}). The full list of messages is
 * {@code docs/ui/MESSAGES.md}; {@code FeedbackTest} fails when a file outside this package sends a line by itself.
 * <ul>
 *     <li><b>Action bar</b> ({@link #bar}) for short feedback on what the player just did: no prefix, gone in a few
 *     seconds.</li>
 *     <li><b>Chat</b> ({@link #chat}) only for things worth keeping (a code to write down, what came back after a
 *     restore, what happened while you were away): starts with the block's or feature's name in brackets,
 *     "[Rift Charger] ...", like the alerts of {@link AlertSender}.</li>
 *     <li>Alerts (a watched thing turned bad) go through {@link Alerts} / {@link AlertSender}, not here.</li>
 *     <li>Nothing goes to other players unless the player or the server owner switched it on.</li>
 * </ul>
 * Server or client: {@link Player} sends on either side.
 */
public final class Feedback {
    private Feedback() {}

    /** The chat prefix: "[%s] %s" (name, line). */
    public static final String CHAT_LINE = "msg.draconicascension.chat_line";

    /**
     * The chat prefix name of a feature with no block at hand ({@code msg.draconicascension.from.<id>}): "Rift Vault",
     * "Soulbound", "Guide", "Chaos Guardian", "Rift charging", "Link Card". A block uses its own name.
     */
    public static MutableComponent from(String id) {
        return Component.translatable("msg.draconicascension.from." + id);
    }

    /** What a line says, and so its colour. One set for messages and command replies. */
    public enum Kind {
        /** What something is, or a heading: light purple. */
        INFO(ChatFormatting.LIGHT_PURPLE),
        /** A detail line under a heading, or a small switch that changes nothing that matters: grey. */
        ROW(ChatFormatting.GRAY),
        /** A change was made: green. */
        DONE(ChatFormatting.GREEN),
        /** Nothing changed, a warning, or news for another player: gold. */
        NOTICE(ChatFormatting.GOLD),
        /** Refused or failed: red. The text says what to do next. */
        FAIL(ChatFormatting.RED);

        public final ChatFormatting colour;

        Kind(ChatFormatting colour) {
            this.colour = colour;
        }
    }

    /** A line in the kind's colour. */
    public static MutableComponent line(Kind kind, String key, Object... args) {
        return Component.translatable(key, args).withStyle(kind.colour);
    }

    /** A copy of {@code text} in the kind's colour (parts with their own colour keep it). */
    public static MutableComponent line(Kind kind, Component text) {
        return text.copy().withStyle(kind.colour);
    }

    /** "[name] line": the name in light purple, the line as it is. */
    public static MutableComponent chatLine(Component name, Component line) {
        return Component.translatable(CHAT_LINE, name.copy().withStyle(Kind.INFO.colour), line).withStyle(Kind.INFO.colour);
    }

    /** Short feedback on the action bar. */
    public static void bar(Player p, Kind kind, String key, Object... args) {
        bar(p, line(kind, key, args));
    }

    /** Short feedback on the action bar, already coloured (a shared refusal like {@code TeamAccess.blocked}). */
    public static void bar(Player p, Component text) {
        if (p != null) p.sendOverlayMessage(text);
    }

    /** A chat line worth keeping, "[name] text". */
    public static void chat(Player p, Component name, Kind kind, String key, Object... args) {
        chat(p, name, line(kind, key, args));
    }

    /**
     * A chat line to every player on the server, "[name] text". Only for a notice the player switched on (the
     * Celestial Manipulator's chat notice, off by default).
     */
    public static void everyone(net.minecraft.server.MinecraftServer server, Component name, Component text) {
        if (server != null) server.getPlayerList().broadcastSystemMessage(chatLine(name, text), false);
    }

    /** A chat line worth keeping, "[name] text", the text already coloured. */
    public static void chat(Player p, Component name, Component text) {
        if (p != null) p.sendSystemMessage(chatLine(name, text));
    }
}
