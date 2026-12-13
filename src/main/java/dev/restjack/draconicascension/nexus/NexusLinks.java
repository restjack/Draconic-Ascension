package dev.restjack.draconicascension.nexus;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.vault.VaultKey;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The working Chaotic Rift Nexus links (#12): one entry per linked Nexus (its place "dim|pos", owner, owner's team),
 * put in by the Nexus once a second while it pays its upkeep and taken out when it pauses, breaks or unloads; emptied
 * when the server stops. Never saved: a Nexus decides again within a second of loading. The Rift engine, the vault
 * remote and tanks ask {@link #covers} once per channel; the list holds a handful of entries, so that is cheap. Server
 * thread only.
 */
public final class NexusLinks {
    private NexusLinks() {}

    /** The feature switch's key. */
    public static final String FEATURE = "riftNexus";

    private record Link(UUID owner, @Nullable UUID team) {}

    private static final Map<String, Link> LINKS = new LinkedHashMap<>();

    /**
     * #484: GameTests only, null in play: the switch for the length of {@link #withSwitchForTest}, instead of changing
     * the shared config (a config save in another test reloads the file mid-test, #483).
     */
    private static Boolean testSwitch;

    /**
     * GameTests (#484): runs {@code body} on the server thread with the switch {@code on} or off, then lets the config
     * decide again. All of it happens inside one call, so no other test runs while it is set, and the config reload
     * never touches it.
     */
    public static void withSwitchForTest(boolean on, Runnable body) {
        Boolean before = testSwitch;
        testSwitch = on;
        try {
            body.run();
        } finally {
            testSwitch = before;
        }
    }

    /** The {@code riftNexus} switch (off while the common config is not loaded). */
    public static boolean enabled() {
        Boolean t = testSwitch;
        if (t != null) return t;
        var v = Config.featureValue(FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    static void put(String place, UUID owner, @Nullable UUID team) {
        LINKS.put(place, new Link(owner, team));
    }

    static void remove(String place) {
        LINKS.remove(place);
    }

    public static void clear() {
        LINKS.clear();
    }

    /** Working links now (tests, /da). */
    public static int size() {
        return LINKS.size();
    }

    /** Is another Nexus of {@code owner} (not the one at {@code place}) working? Then this one stands by. */
    static boolean otherWorking(String place, UUID owner) {
        for (var e : LINKS.entrySet()) if (!e.getKey().equals(place) && e.getValue().owner().equals(owner)) return true;
        return false;
    }

    /** Is a network owned by {@code owner} (or by team {@code team}) linked across dimensions now? */
    public static boolean covers(@Nullable UUID owner, @Nullable UUID team) {
        if (LINKS.isEmpty() || owner == null && team == null || !enabled()) return false;
        for (Link l : LINKS.values()) if (NexusLogic.covers(l.owner(), l.team(), owner, team)) return true;
        return false;
    }

    /**
     * A vault or tank channel's key: a Personal key by its owner, a Team key by its team, a Public key by {@code user}
     * (the player opening it, or a tank's owner) and that player's team.
     */
    public static boolean coversKey(@Nullable MinecraftServer server, @Nullable VaultKey key, @Nullable UUID user) {
        if (key == null || LINKS.isEmpty()) return false;
        return switch (key.scope()) {
            case PERSONAL -> covers(key.owner(), null);
            case TEAM -> covers(null, key.owner());
            case PUBLIC -> {
                if (user == null) yield false;
                RiftTeams.Team t = server == null ? null : RiftTeams.of(server, user);
                yield covers(user, t == null ? null : t.id());
            }
        };
    }
}
