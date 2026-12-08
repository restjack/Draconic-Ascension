package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.UUID;

/**
 * The Core Monitor's plain rules (#123), no Minecraft classes, so unit tests cover them: the redstone output signal,
 * the state word the in-world screen shows, the unit choices and who owns a screen after a link.
 */
public final class CoreMonitorLogic {
    private CoreMonitorLogic() {}

    /** Saved unit ints: 0 Mine (the viewer's own Draconic Evolution setting), 1 OP, 2 RF, 3 FE, 4 J. */
    public static final int UNIT_MINE = 0, UNIT_OP = 1, UNIT_J = 4;
    /** The unit a newly placed monitor starts with (owner, 2026-12-07: default OP). Old monitors keep their saved one. */
    public static final int UNIT_DEFAULT = UNIT_OP;
    /** Shown unit names; index 0 is replaced by the viewer's own unit. */
    public static final String[] UNITS = {"Mine", "OP", "RF", "FE", "J"};

    /**
     * The redstone output for a saved option ({@link RedstoneOutput#MONITOR}): {@code pct} is the fill in percent (-1 for
     * an unlimited core), {@code net} in minus out per tick. While the core is not loaded only Fill level keeps its last
     * value; the on / off options give 0. Same numbers as before #123.
     */
    public static int signal(int code, double pct, int alarmAt, long net, boolean loaded) {
        RedstoneOutput.Option o = RedstoneOutput.MONITOR.option(code);
        if (o == RedstoneOutput.FILL_LEVEL) return pct < 0 ? RedstoneOutput.MAX : RedstoneOutput.level(Math.min(100, pct) / 100D);
        if (!loaded) return 0;
        if (o == RedstoneOutput.ON_BELOW_ALARM) return RedstoneOutput.on(pct >= 0 && pct < alarmAt);
        if (o == RedstoneOutput.ON_WHILE_FULL) return RedstoneOutput.on(pct >= 100);
        if (o == RedstoneOutput.ON_WHILE_DRAINING) return RedstoneOutput.on(net < 0);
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
        ACTIVE("screen.draconicascension.core_monitor.word.active", StatusState.WORKING);

        /** Lang key of the shown word ("CHARGING"). */
        public final String key;
        /** Green / amber / red (#101). */
        public final StatusState state;

        Word(String key, StatusState state) {
            this.key = key;
            this.state = state;
        }

        /** A word the small screen puts in its header instead of the name (something to look at). */
        public boolean attention() {
            return this != ACTIVE && this != CHARGING && this != DRAINING;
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
     * The owner after a Crystal Binder link (#123): the screen keeps its owner (the player who placed it, or who linked
     * it first), so a teammate or an op who relinks it does not take it over; a screen nobody owns is claimed by the
     * linker. Who may link at all is the settings rule (owner, team, ops: {@code TeamAccess.mayEdit}).
     */
    public static UUID ownerAfterLink(UUID owner, UUID linker) {
        return owner != null ? owner : linker;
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
}
