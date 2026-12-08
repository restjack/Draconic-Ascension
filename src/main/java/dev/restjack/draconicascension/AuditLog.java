package dev.restjack.draconicascension;

/**
 * Server-log lines for who changed what (#93, #122): one shared switch per block family, in the [auditLog] section of
 * config/draconicascension-common.toml. Rift channels (joins, removals, role and setting changes) are off by default;
 * the Celestial Manipulator is on by default, because its changes reach the whole server. The lines go to the server
 * log only: no screen shows them (the channel log on the Rift Crystal screen was removed in #93).
 * <p>
 * Plain Java apart from the logger, so unit tests can check the defaults and the text.
 */
public final class AuditLog {
    private AuditLog() {}

    /** A family of server-log lines; each has its own switch. */
    public enum Area {
        /** Rift channels: made, joined, left, renamed, visibility, balancing, roles, owner, members switched on / off. */
        RIFT_CHANNELS("riftChannels", false),
        /** Celestial Manipulator: who changed the time, weather, weather lock or time speed, and its settings. */
        CELESTIAL("celestial", true);

        /** The config key in the [auditLog] section. */
        public final String key;
        /** On when the config has no value yet. */
        public final boolean defaultOn;

        Area(String key, boolean defaultOn) {
            this.key = key;
            this.defaultOn = defaultOn;
        }
    }

    /** The config section name. */
    public static final String SECTION = "auditLog";

    private static final boolean[] ON = new boolean[Area.values().length];

    static {
        reset();
    }

    /** Back to the defaults (no config loaded). */
    public static void reset() {
        for (Area a : Area.values()) ON[a.ordinal()] = a.defaultOn;
    }

    /** Sets one switch (the config, on load and reload). */
    public static void set(Area area, boolean on) {
        ON[area.ordinal()] = on;
    }

    public static boolean on(Area area) {
        return ON[area.ordinal()];
    }

    /** Writes one line to the server log when the area's switch is on. {@code format} uses the logger's {} slots. */
    public static void line(Area area, String format, Object... args) {
        if (on(area)) DraconicAscension.LOG.info(format, args);
    }

    /** The Rift channel line: "Rift channel 'Base' (1a2b3c4d): Steve joined a crystal at overworld 1, 64, 2". */
    public static String riftText(String channel, String id, String actor, String what) {
        String shortId = id.length() > 8 ? id.substring(0, 8) : id;
        return "Rift channel '" + channel + "' (" + shortId + "): " + actor + " " + what;
    }

    /** One Rift channel line, when {@link Area#RIFT_CHANNELS} is on. */
    public static void rift(String channel, String id, String actor, String what) {
        if (on(Area.RIFT_CHANNELS)) DraconicAscension.LOG.info("{}", riftText(channel, id, actor, what));
    }
}
