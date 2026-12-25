package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Monitor's plain rules (#123; #107 merged the Rift Meter in), no Minecraft classes, so unit tests cover them: the
 * redstone output signal, the state word the in-world screen shows, the unit choices, who owns a screen after a link,
 * and since #107 what it watches, the Rift channel alarms, the comparator, who joined, and how an old Rift Meter's
 * settings load.
 */
public final class CoreMonitorLogic {
    private CoreMonitorLogic() {}

    /** Saved unit ints: 0 Mine (the viewer's own Draconic Evolution setting), 1 OP, 2 RF, 3 FE, 4 J. */
    public static final int UNIT_MINE = 0, UNIT_OP = 1, UNIT_J = 4;
    /** The unit a newly placed monitor starts with (owner, 2026-12-07: default OP). Old monitors keep their saved one. */
    public static final int UNIT_DEFAULT = UNIT_OP;
    /**
     * #291: the soft card tints on the Control page (0xRRGGBB): a working core or reactor, one not loaded, and one
     * unlinked or stopped. A Rift card takes its channel's colour. {@code SoftTintTest} checks the words on them read.
     */
    public static final int CARD_ACTIVE = 0x8800FF, CARD_IDLE = 0x6A6A78, CARD_BAD = 0xFF5555;
    /** Shown unit names; index 0 is replaced by the viewer's own unit. */
    public static final String[] UNITS = {"Mine", "OP", "RF", "FE", "J"};

    /**
     * The redstone output for a saved option ({@link RedstoneOutput#MONITOR}): {@code pct} is the fill in percent (-1 for
     * an unlimited core), {@code net} in minus out per tick. While the core is not loaded only Fill level keeps its last
     * value; the on / off options give 0. Same numbers as before #123.
     */
    public static int signal(int code, double pct, int alarmAt, long net, boolean loaded) {
        return signal(code, pct, alarmAt, net, loaded, false);
    }

    /** {@link #signal(int, double, int, long, boolean)} plus #107's "On while the alarm rings" ({@code ringing}). */
    public static int signal(int code, double pct, int alarmAt, long net, boolean loaded, boolean ringing) {
        RedstoneOutput.Option o = RedstoneOutput.MONITOR.option(code);
        if (o == RedstoneOutput.FILL_LEVEL) return pct < 0 ? RedstoneOutput.MAX : RedstoneOutput.level(Math.min(100, pct) / 100D);
        if (!loaded) return 0;
        if (o == RedstoneOutput.ON_BELOW_ALARM) return RedstoneOutput.on(pct >= 0 && pct < alarmAt);
        if (o == RedstoneOutput.ON_WHILE_FULL) return RedstoneOutput.on(pct >= 100);
        if (o == RedstoneOutput.ON_WHILE_DRAINING) return RedstoneOutput.on(net < 0);
        if (o == RedstoneOutput.ON_WHILE_ALARM) return RedstoneOutput.on(ringing);
        return 0;
    }

    /** The state word on the in-world screen, worst first. */
    public enum Word {
        NOT_LOADED("screen.draconicascension.core_monitor.word.not_loaded", StatusState.WAITING),
        INACTIVE("screen.draconicascension.core_monitor.word.inactive", StatusState.STOPPED),
        STABILIZER("screen.draconicascension.core_monitor.word.stabilizer", StatusState.STOPPED),
        FULL("screen.draconicascension.core_monitor.word.full", StatusState.WORKING),
        LOW("screen.draconicascension.core_monitor.word.low", StatusState.STOPPED),
        DRAINING("screen.draconicascension.core_monitor.word.draining", StatusState.WORKING),
        CHARGING("screen.draconicascension.core_monitor.word.charging", StatusState.WORKING),
        ACTIVE("screen.draconicascension.core_monitor.word.active", StatusState.WORKING),
        // #107 (Rift channels); added at the end so a saved / sent ordinal keeps its word
        NO_CHANNEL("screen.draconicascension.core_monitor.word.no_channel", StatusState.STOPPED),
        NO_ACCESS("screen.draconicascension.core_monitor.word.no_access", StatusState.STOPPED),
        ALARM("screen.draconicascension.core_monitor.word.alarm", StatusState.STOPPED),
        PAUSED("screen.draconicascension.core_monitor.word.paused", StatusState.WAITING),
        // #15 (reactor); added at the end so a saved / sent ordinal keeps its word
        R_NO_STRUCTURE("screen.draconicascension.core_monitor.word.r_no_structure", StatusState.STOPPED),
        R_OFFLINE("screen.draconicascension.core_monitor.word.r_offline", StatusState.WAITING),
        R_RUNNING("screen.draconicascension.core_monitor.word.r_running", StatusState.WORKING),
        R_STOPPING("screen.draconicascension.core_monitor.word.r_stopping", StatusState.WAITING),
        R_COOLING("screen.draconicascension.core_monitor.word.r_cooling", StatusState.WAITING),
        R_FIELD_LOW("screen.draconicascension.core_monitor.word.r_field_low", StatusState.STOPPED),
        R_HOT("screen.draconicascension.core_monitor.word.r_hot", StatusState.STOPPED),
        R_CRITICAL("screen.draconicascension.core_monitor.word.r_critical", StatusState.STOPPED),
        // #175: the core's chunk is loaded but no core stands at the linked spot; added at the end (ordinals)
        NOT_BUILT("screen.draconicascension.core_monitor.word.not_built", StatusState.STOPPED);

        /** Lang key of the shown word on the wall display ("CHARGING"). */
        public final String key;
        /** Green / amber / red (#101). */
        public final StatusState state;

        Word(String key, StatusState state) {
            this.key = key;
            this.state = state;
        }

        /** #254: lang key of the same word in sentence case ("Charging"), for the Monitor's screen; capitals stay on the wall. */
        public String screenKey() {
            return key.replace(".word.", ".screen_word.");
        }

        /** A word the small screen puts in its header instead of the name (something to look at). */
        public boolean attention() {
            return this != ACTIVE && this != CHARGING && this != DRAINING && this != PAUSED && this != R_RUNNING;
        }
    }

    /** Which word the screen shows. {@code pct} -1 for an unlimited core. */
    public static Word word(boolean loaded, boolean active, boolean stabilizersOk, double pct, int alarmAt, long net) {
        if (!loaded) return Word.NOT_LOADED;
        if (!active) return Word.INACTIVE;
        if (!stabilizersOk) return Word.STABILIZER;
        if (pct >= 100) return Word.FULL;
        if (pct >= 0 && pct < alarmAt) return Word.LOW;
        return net < 0 ? Word.DRAINING : net > 0 ? Word.CHARGING : Word.ACTIVE;
    }

    /**
     * The word for any kind (#107). {@code found} = the core is loaded / the channel is there and its owner may see it.
     * A Rift channel that is gone or that the owner may not see says so; an alarm that rings (and is not already
     * "LOW") shows ALARM; alarms paused by redstone show PAUSED. Energy Cores keep their own words.
     */
    public static Word word(int watch, boolean linked, boolean found, boolean access, boolean active, boolean stabilizersOk,
                            double pct, int alarmAt, long net, boolean ringing, boolean paused) {
        return word(watch, linked, found, false, access, active, stabilizersOk, pct, alarmAt, net, ringing, paused);
    }

    /**
     * #175: why a linked core is not seen. {@code chunkLoaded}: the linked spot's chunk is loaded (so the core is not
     * there or not a core yet, "Core not built"); otherwise the chunk is not loaded ("Core not loaded"). A core that is
     * there but not formed or not active is {@link Word#INACTIVE}. Not for Rift channels (no chunk).
     */
    public static Missing missing(int watch, boolean linked, boolean found, boolean chunkLoaded) {
        if (!linked || found || watch == WATCH_RIFT) return Missing.NONE;
        return chunkLoaded ? Missing.NOT_BUILT : Missing.NOT_LOADED;
    }

    /** #175: a linked core the monitor does not see: none (seen, or not linked), chunk not loaded, or nothing built there. */
    public enum Missing {
        NONE, NOT_LOADED, NOT_BUILT
    }

    /** {@link #word(int, boolean, boolean, boolean, boolean, boolean, double, int, long, boolean, boolean)}, plus #175's "not built". */
    public static Word word(int watch, boolean linked, boolean found, boolean chunkLoaded, boolean access, boolean active, boolean stabilizersOk,
                            double pct, int alarmAt, long net, boolean ringing, boolean paused) {
        if (missing(watch, linked, found, chunkLoaded) == Missing.NOT_BUILT) return Word.NOT_BUILT;
        if (watch == WATCH_RIFT) {
            if (!linked) return Word.NO_CHANNEL;
            if (!found) return Word.NO_CHANNEL;
            if (!access) return Word.NO_ACCESS;
        }
        Word w = word(found, watch != WATCH_CORE || active, watch != WATCH_CORE || stabilizersOk, pct, alarmAt, net);
        if (w == Word.NOT_LOADED) return w;
        if (paused) return Word.PAUSED;
        if (ringing && w != Word.LOW && w != Word.INACTIVE && w != Word.STABILIZER) return Word.ALARM;
        return w;
    }

    // ------------------------------------------------------------------ #107: what a Monitor watches

    /** What a Monitor watches, saved as the byte "watch": 0 for every monitor saved before #107; 3 Reactor since #15. */
    public static final int WATCH_CORE = 0, WATCH_COMPACT = 1, WATCH_RIFT = 2, WATCH_REACTOR = 3;

    /**
     * Seconds until full ({@code net} > 0) or empty ({@code net} < 0) for the computer's getEta(); -1 when not changing,
     * unlimited, or (#653) for a reactor, whose numbers are saturation, generation and field input, not a store (the
     * screen shows no time for a reactor either).
     */
    public static double eta(int watch, boolean unlimited, long stored, long capacity, long net) {
        if (watch == WATCH_REACTOR || net == 0 || unlimited) return -1;
        long left = net > 0 ? capacity - stored : stored;
        return left / (double) Math.abs(net) / 20D;
    }
    /** Lang key ends and peripheral words, by watch. */
    public static final String[] WATCH_IDS = {"energy_core", "compact_core", "rift", "reactor"};

    /** A saved watch, made safe: anything unknown reads as an Energy Core (what every old monitor watched). */
    public static int watchOf(int saved) {
        return saved >= 0 && saved < WATCH_IDS.length ? saved : WATCH_CORE;
    }

    /** A Rift channel as a Monitor sees it, once a second ({@code online} counts loaded, running members). */
    public record Channel(boolean found, boolean access, long stored, long capacity, long flowIn, long flowOut, int members,
                          int online, boolean hadSource) {
        public static final Channel NONE = new Channel(false, false, 0, 0, 0, 0, 0, 0, false);

        /** Seen: there, and the owner may see it. */
        public boolean seen() {
            return found && access;
        }
    }

    /** The Rift alarm conditions (#37, the Meter's; now the Monitor's Alerts page). JOINED is an event, not a state. */
    public enum RiftAlarm {
        LOW, FLOW, OFFLINE, SOURCE
    }

    /** True while {@code a} is bad. Store low uses the shared "Alarm below" level; 0 switches a condition off. */
    public static boolean riftBad(RiftAlarm a, Channel c, int alarmPct, long flowBelow, boolean onOffline, boolean onSource) {
        if (!c.seen()) return false;
        return switch (a) {
            case LOW -> RiftLogic.belowPct(c.stored(), c.capacity(), alarmPct);
            case FLOW -> flowBelow > 0 && c.flowOut() < flowBelow;
            // a Monitor is not a member (#107): every member counts, none may be offline
            case OFFLINE -> onOffline && c.online() < c.members();
            case SOURCE -> onSource && !c.hadSource() && c.members() > 0;
        };
    }

    /**
     * #650: is {@code a} clear by the margin, so its alert may go out again: the store 2 points above the level, the flow
     * 2% (at least 1) above the set amount; members and source as soon as they are fine. A channel not seen is not clear
     * (nothing is known), and an alarm that is off is clear.
     */
    public static boolean riftClear(RiftAlarm a, Channel c, int alarmPct, long flowBelow, boolean onOffline, boolean onSource) {
        if (!c.seen()) return false;
        return switch (a) {
            case LOW -> c.capacity() <= 0 || Alerts.clearAbove(c.stored() * 100D / c.capacity(), alarmPct, Alerts.MARGIN_PCT);
            case FLOW -> flowBelow <= 0 || c.flowOut() >= flowBelow + Math.max(1, flowBelow * Alerts.MARGIN_PCT / 100);
            case OFFLINE, SOURCE -> !riftBad(a, c, alarmPct, flowBelow, onOffline, onSource);
        };
    }

    /** Any Rift condition bad: the alarm rings. */
    public static boolean riftRinging(Channel c, int alarmPct, long flowBelow, boolean onOffline, boolean onSource) {
        for (RiftAlarm a : RiftAlarm.values()) if (riftBad(a, c, alarmPct, flowBelow, onOffline, onSource)) return true;
        return false;
    }

    /** An Energy Core's or Compact Core's alarm: below the alarm level, or (Energy Core) stabilizers missing or core off. */
    public static boolean coreRinging(boolean loaded, boolean active, boolean stabilizersOk, double pct, int alarmAt) {
        return loaded && (!active || !stabilizersOk || (pct >= 0 && pct < alarmAt));
    }

    /** Comparator choices of a Rift Monitor (the Meter's saved "cmp"): 0 Store level, 1 Flow level, 2 Members online. */
    public static final int CMP_STORE = 0, CMP_FLOW = 1, CMP_MEMBERS = 2;
    public static final String[] CMP_IDS = {"store", "flow", "members"};

    /**
     * The comparator reading (#107). Cores: the fill level (15 for an unlimited core; 0 empty). Rift: the picked
     * reading, as the Meter: store fill, flow out on a log scale (1 OP/t = 1, about 1G OP/t = 15), or members online.
     */
    public static int comparator(int watch, int cmp, double pct, Channel c) {
        if (watch != WATCH_RIFT) return pct < 0 ? RedstoneOutput.MAX : RiftLogic.comparator(Math.round(Math.min(100, pct) * 100), 100 * 100);
        if (!c.seen()) return 0;
        return switch (cmp) {
            case CMP_FLOW -> c.flowOut() <= 0 ? 0 : RiftLogic.clamp(1 + (int) (Math.log10(c.flowOut()) * 14 / 9), 1, 15);
            case CMP_MEMBERS -> RiftLogic.comparator(c.online(), Math.max(1, c.members()));
            default -> RiftLogic.comparator(c.stored(), c.capacity());
        };
    }

    /** Members that joined since the last check ({@code before} null = the first check after a load: none). */
    public static List<String> joined(Set<String> before, Set<String> now) {
        List<String> out = new ArrayList<>();
        if (before == null) return out;
        for (String k : now) if (!before.contains(k)) out.add(k);
        return out;
    }

    /**
     * Which way an old Rift Meter's Monitor faces (index into north, east, south, west): the first with open space in
     * front and no same-facing Monitor beside it, so two Meters side by side never join into one screen; then the
     * first that joins nothing, then the first open one, then north.
     */
    public static int pickFacing(boolean[] open, boolean[] joins) {
        for (int i = 0; i < 4; i++) if (open[i] && !joins[i]) return i;
        for (int i = 0; i < 4; i++) if (!joins[i]) return i;
        for (int i = 0; i < 4; i++) if (open[i]) return i;
        return 0;
    }

    /**
     * An old Rift Meter's settings as the Monitor keeps them (#107, owner rule 7). The Meter's "store low" percent is
     * the Monitor's alarm level; its sound is the bell; its redstone control and comparator choice stay; its alarm
     * output (the boolean "rso") becomes "On while the alarm rings" (5) or Off. Old Meters never chatted, so no alert
     * way is on; "someone joined" starts off.
     */
    public record RiftSettings(int alarmAt, boolean bell, int redstone, int output, int cmp, boolean onOffline, boolean onSource,
                               long flowBelow, boolean onJoin, int alerts) {}

    /** {@link RiftSettings} from the Meter's saved values (out-of-range values are made safe, as the Meter loaded them). */
    public static RiftSettings fromMeter(int red, int cmp, int low, boolean sound, boolean rso, boolean offline, boolean source, long flowBelow) {
        int output = rso ? RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_ALARM) : 0;
        return new RiftSettings(RiftLogic.clamp(low, 0, 100), sound, RedstoneControl.STANDARD.load(red), output, RiftLogic.clamp(cmp, 0, 2),
                offline, source, Math.max(0, flowBelow), false, 0);
    }

    /**
     * The owner after a Crystal Binder link (#123): the screen keeps its owner (the player who placed it, or who linked
     * it first), so a teammate or an op who relinks it does not take it over; a screen nobody owns is claimed by the
     * linker. Who may link at all is the settings rule (owner, team, ops: {@code TeamAccess.mayEdit}).
     */
    public static UUID ownerAfterLink(UUID owner, UUID linker) {
        return owner != null ? owner : linker;
    }

    /**
     * #648: may a player change a block in a chunk claimed by {@code claimTeam} (null: unclaimed, open to all)? Their
     * own team's claim (or their own, with no team), or an allied team's. Operators pass before this.
     */
    public static boolean claimAllows(@org.jetbrains.annotations.Nullable UUID claimTeam, UUID player, UUID playerTeam, boolean allied) {
        return claimTeam == null || claimTeam.equals(playerTeam) || claimTeam.equals(player) || allied;
    }

    /**
     * #167: the gap between the Info page's paragraphs. {@code heights} are the wrapped paragraphs' heights, {@code room}
     * the height they may fill: the full {@code maxGap} when it fits, else as much as fits (0 at least), so the text
     * never runs past the bottom edge of its box when it still fits without gaps.
     */
    public static int infoGap(int[] heights, int room, int maxGap) {
        if (heights.length < 2) return maxGap;
        int sum = 0;
        for (int h : heights) sum += h;
        int gaps = heights.length - 1;
        return Math.max(0, Math.min(maxGap, (room - sum) / gaps));
    }

    /** A day of the core's minute samples (Draconic's {@code TileEnergyCore.MINUTE_SAMPLES}). */
    public static final int DAY_MINUTES = 1440;

    /**
     * #656: whether the Low card covers less than a day: the core has some minute samples but not a full day (they
     * start over when its chunk unloads or the server restarts). Then the card says how far back it goes.
     */
    public static boolean partialDay(int minutes) {
        return minutes > 0 && minutes < DAY_MINUTES;
    }
}
