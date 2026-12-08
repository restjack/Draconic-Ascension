package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sends the shared alerts (#123) on the server: the ways and rules are {@link Alerts}. A block calls {@link #send} when
 * one of its {@link Alerts.Edge}s fires, and {@link #test} for a TEST button. The lines read
 * "[Core Monitor] Main core: Below 10% (now 8.5%)": the block's name, what it watches (its own name or position), and
 * what happened, all lang components. Team members come from the same team rule as settings ({@link TeamAccess}:
 * FTB Teams, the scoreboard team or the {@code /rift party}). Server only.
 */
public final class AlertSender {
    private AlertSender() {}

    /** Who gets an alert now: the owner if online, and with Team on every online player of the owner's team. */
    public static List<ServerPlayer> recipients(MinecraftServer server, UUID owner, int bits) {
        Set<ServerPlayer> to = new LinkedHashSet<>();
        if (server == null || owner == null) return List.of();
        ServerPlayer o = server.getPlayerList().getPlayer(owner);
        if (o != null) to.add(o);
        if (Alerts.toTeam(bits)) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (TeamAccess.sameTeam(server, owner, p.getUUID())) to.add(p);
        }
        return new ArrayList<>(to);
    }

    /** One alert through every way that is on in {@code bits}. {@code block}: the block's name; {@code watched}: what it watches. */
    public static void send(MinecraftServer server, UUID owner, int bits, Component block, Component watched, Component what) {
        send(server, owner, bits, block, watched, what, ChatFormatting.RED);
    }

    /**
     * {@link #send}, with "what happened" in {@code colour} instead of red: for the good turn of a watched thing that
     * also alerts (#167: the Rift charging failover's "Back on your primary" is green).
     */
    public static void send(MinecraftServer server, UUID owner, int bits, Component block, Component watched, Component what, ChatFormatting colour) {
        if (!Alerts.any(bits)) return;
        Component chat = Component.translatable(Alerts.CHAT_LINE, block, watched, what.copy().withStyle(colour)).withStyle(ChatFormatting.LIGHT_PURPLE);
        for (ServerPlayer p : recipients(server, owner, bits)) {
            if (Alerts.on(bits, Alerts.Channel.CHAT)) p.sendSystemMessage(chat);
            if (Alerts.on(bits, Alerts.Channel.TOAST)) toast(p, watched.getString(), what.getString());
            if (Alerts.on(bits, Alerts.Channel.SOUND)) UiSounds.alarmTo(p);
        }
    }

    /**
     * A TEST through one way, to {@code player} only, marked [TEST] so nobody takes it for a real one. {@code example}
     * is a made-up "what happened". Team's TEST lists the online team members who would get the alerts.
     */
    public static void test(ServerPlayer player, Alerts.Channel way, UUID owner, Component block, Component watched, Component example) {
        switch (way) {
            case CHAT -> player.sendSystemMessage(Component.translatable(Alerts.TEST_LINE, block, watched,
                    example.copy().withStyle(ChatFormatting.RED)).withStyle(ChatFormatting.LIGHT_PURPLE));
            case TOAST -> toast(player, Component.translatable(Alerts.TEST_TOAST, watched).getString(), example.getString());
            case SOUND -> {
                UiSounds.alarmTo(player);
                player.sendOverlayMessage(Component.translatable(Alerts.TEST_SOUND).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            case TEAM -> {
                List<String> names = new ArrayList<>();
                MinecraftServer server = player.level().getServer();
                for (ServerPlayer p : recipients(server, owner, Alerts.Channel.TEAM.bit)) {
                    if (!p.getUUID().equals(owner)) names.add(p.getGameProfile().name());
                }
                player.sendSystemMessage((names.isEmpty() ? Component.translatable(Alerts.TEST_TEAM_NONE)
                        : Component.translatable(Alerts.TEST_TEAM, String.join(", ", names))).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    /** DE's monitor toast (title, line); it takes plain text, so the lang lines are resolved on the server. */
    private static void toast(ServerPlayer p, String title, String line) {
        com.brandon3055.draconicevolution.network.DraconicNetwork.sendMonitorToast(p, title, line);
    }
}
