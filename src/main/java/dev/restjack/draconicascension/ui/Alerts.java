package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Alerts (#123): the shared alert model of the Monitor family, built from the Core Monitor's. Next users: the Monitor
 * merge (#107), the Rift Meter's chat alerts (#96) and the Crystal Network Monitor (#113).
 * <ul>
 *     <li><b>Ways</b> ({@link Channel}): Chat message, Toast, Sound, and Team (the owner's team gets them too). Saved
 *     as one int of bits, the Core Monitor's bits before #123 (chat 1, toast 2, sound 4, team 8), so old saves keep
 *     their switches. {@link #DEFAULT} is chat + toast; a new block starts with none ({@link #NEW_BLOCK}, #111).</li>
 *     <li><b>Who</b>: the owner (when online) always; with Team on, every online player of the owner's team too
 *     ({@link #toTeam}).</li>
 *     <li><b>When</b>: each watched condition is an {@link Edge}: it alerts once when it turns bad, not again while it
 *     stays bad, and not on the first check after a load (so a chunk load or restart never rings).</li>
 *     <li><b>TEST</b>: every way has a TEST button that sends a sample, marked [TEST], to the clicking player only.
 *     Team's TEST says who would get the alerts.</li>
 * </ul>
 * Plain Java (no Minecraft classes), so blocks, the server and unit tests use it. The server side that sends them is
 * {@link AlertSender}; the words are the {@code ui.draconicascension.alerts.*} lang keys.
 */
public final class Alerts {
    private Alerts() {}

    /** One way an alert reaches a player, with its saved bit. */
    public enum Channel {
        CHAT(1, "chat", "ui.draconicascension.alerts.chat", "ui.draconicascension.alerts.chat.info"),
        TOAST(2, "toast", "ui.draconicascension.alerts.toast", "ui.draconicascension.alerts.toast.info"),
        SOUND(4, "sound", "ui.draconicascension.alerts.sound", "ui.draconicascension.alerts.sound.info"),
        TEAM(8, "team", "ui.draconicascension.alerts.team", "ui.draconicascension.alerts.team.info");

        /** The saved bit. */
        public final int bit;
        /** Short id. */
        public final String id;
        private final String key, info;

        Channel(int bit, String id, String key, String info) {
            this.bit = bit;
            this.id = id;
            this.key = key;
            this.info = info;
        }

        /** The way's name: "Chat message", "Toast", "Sound", "Also to my team". */
        public String key() {
            return key;
        }

        /** Its grey info line. */
        public String info() {
            return info;
        }

        /** True for the ways that show something (chat, toast, sound); false for Team, which only adds people. */
        public boolean shows() {
            return this != TEAM;
        }
    }

    /** Every bit a save may hold. */
    public static final int ALL = 15;
    /** Chat + toast: the ways of an alert that is on (the Ward's low-power warning, charger failover). */
    public static final int DEFAULT = 3;
    /** A new block's switches: every way off, the owner turns on what they want (#111). */
    public static final int NEW_BLOCK = 0;

    /** "Alerts": the page and tooltip title. */
    public static final String TITLE = "ui.draconicascension.alerts";
    /** "Test": the TEST button. */
    public static final String TEST = "ui.draconicascension.alerts.test";
    /** "Sends a sample to you only, marked [TEST]": the TEST button's info line. */
    public static final String TEST_INFO = "ui.draconicascension.alerts.test.info";
    /** "[%s] %s: %s": chat line (block name, what it watches, what happened). */
    public static final String CHAT_LINE = "ui.draconicascension.alerts.chat_line";
    /** "[%s] [TEST] %s: %s": the TEST chat line. */
    public static final String TEST_LINE = "ui.draconicascension.alerts.test_line";
    /** "[TEST] %s": the TEST toast title. */
    public static final String TEST_TOAST = "ui.draconicascension.alerts.test_toast";
    /** "[TEST] Alert sound": the action bar under the TEST sound. */
    public static final String TEST_SOUND = "ui.draconicascension.alerts.test_sound";
    /** "Your team gets the alerts too: %s": Team's TEST, with the online names. */
    public static final String TEST_TEAM = "ui.draconicascension.alerts.test_team";
    /** "Your team gets the alerts too: nobody of it is online now": Team's TEST, nobody online. */
    public static final String TEST_TEAM_NONE = "ui.draconicascension.alerts.test_team_none";
    /** Team's TEST info line: "Lists who of your team would get them now". */
    public static final String TEST_TEAM_INFO = "ui.draconicascension.alerts.test_team_info";
    /** Status lines after a click: "%s: on", "%s: off", "%s: test sent". */
    public static final String MSG_ON = "ui.draconicascension.alerts.msg.on", MSG_OFF = "ui.draconicascension.alerts.msg.off",
            MSG_TESTED = "ui.draconicascension.alerts.msg.tested";

    /** A saved int, made safe: unknown bits dropped. */
    public static int load(int saved) {
        return saved & ALL;
    }

    public static boolean on(int bits, Channel c) {
        return (bits & c.bit) != 0;
    }

    /** {@code bits} with {@code c} switched the other way. */
    public static int toggle(int bits, Channel c) {
        return load(bits ^ c.bit);
    }

    /** True when at least one way that shows something is on (with only Team on, nobody sees anything). */
    public static boolean any(int bits) {
        for (Channel c : Channel.values()) if (c.shows() && on(bits, c)) return true;
        return false;
    }

    /** True when the owner's team gets the alerts too. */
    public static boolean toTeam(int bits) {
        return on(bits, Channel.TEAM);
    }

    /** The ways that show something and are on, in the shown order. */
    public static List<Channel> ways(int bits) {
        List<Channel> out = new ArrayList<>();
        for (Channel c : Channel.values()) if (c.shows() && on(bits, c)) out.add(c);
        return out;
    }

    /** #650: how far past the alarm level a value must come back before the alert can go out again, in percent points. */
    public static final int MARGIN_PCT = 2;
    /** #650: the shortest time between two alerts of one condition: 30 seconds, in ticks. Reactor alarms have none. */
    public static final long COOLDOWN_TICKS = 30 * 20;

    /** #650: is {@code value} back above {@code level} by the margin ("bad below" alarms)? */
    public static boolean clearAbove(double value, double level, double margin) {
        return value >= level + margin;
    }

    /** #650: is {@code value} back below {@code level} by the margin ("bad above" alarms)? */
    public static boolean clearBelow(double value, double level, double margin) {
        return value <= level - margin;
    }

    /**
     * One watched condition ("below the alarm level", "a stabilizer is missing"). {@link #check} returns true once,
     * when the condition turns bad; never on the first check (the block just loaded). #650: it goes out again only after
     * the value was clear of the level by a margin (a value hovering at the level alerts once) and at least its
     * cool-down after the last one: {@link #COOLDOWN_TICKS} for a plain {@code new Edge()}, none for a
     * {@link #reactor()} edge (a reactor that recovers past the margin and turns bad again alerts again at once).
     * Not saved: after a load the first check only learns the state.
     */
    public static final class Edge {
        private final long cooldown;
        private boolean primed, armed;
        private long lastFire = Long.MIN_VALUE;

        /** An edge with the usual 30 second cool-down ({@link #COOLDOWN_TICKS}): cores, tanks, Wards, Rift channels. */
        public Edge() {
            this(COOLDOWN_TICKS);
        }

        /** An edge with its own cool-down in ticks (0: none, only the margin). */
        public Edge(long cooldownTicks) {
            this.cooldown = Math.max(0, cooldownTicks);
        }

        /** #650: a reactor alarm's edge: the margin, but no cool-down (a reactor turning bad again is never held back). */
        public static Edge reactor() {
            return new Edge(0);
        }

        /** The shortest time between two alerts of this edge, in ticks. */
        public long cooldown() {
            return cooldown;
        }

        /** A yes / no condition: clear as soon as it is not bad. {@code now}: the game time. */
        public boolean check(boolean bad, long now) {
            return check(bad, !bad, now);
        }

        /**
         * Feeds the condition now; true when an alert should go out. {@code clear}: the value is past the margin (the
         * alert may go out again the next time it turns bad); {@code now}: the game time, for the cool-down.
         */
        public boolean check(boolean bad, boolean clear, long now) {
            if (!primed) {
                primed = true;
                armed = !bad;
                return false;
            }
            if (bad && armed && (lastFire == Long.MIN_VALUE || now - lastFire >= cooldown || now < lastFire)) {
                armed = false;
                lastFire = now;
                return true;
            }
            if (!bad && clear) armed = true;
            return false;
        }
    }
}
