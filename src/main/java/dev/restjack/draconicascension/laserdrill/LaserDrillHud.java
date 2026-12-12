package dev.restjack.draconicascension.laserdrill;

/**
 * When the Laser Drill's short line above the hotbar shows (#402 part 3), in plain Java so it is unit tested.
 * <p>
 * Two lines, both on the action bar, so the game's own timer shows each for {@link #SHOW_TICKS} and fades it out:
 * <ul>
 *   <li>the summary, "3x3, 1 deep · range 32 · drops: feet": once when a drill comes into a hand (picked in the hotbar,
 *   or put in the off hand) and once when what it says changes (a setting on the wheel or the config screen, a module
 *   switched on or off). Not while firing; a refusal or warning still on the bar goes first, then the summary.</li>
 *   <li>"N blocks left · E a block" while a dig runs (#396), every {@code BAR_GAP} ticks; when the dig ends nothing more
 *   is sent, so it fades.</li>
 * </ul>
 */
public final class LaserDrillHud {
    private LaserDrillHud() {}

    /** How long the game shows an action bar line (ticks; it fades over the last second). */
    public static final int SHOW_TICKS = 60;
    /** While the drill stays in hand, the summary is looked at for changes every this many ticks. */
    public static final int CHECK_GAP = 5;

    public enum Step { NONE, WAIT, SHOW }

    /**
     * Did the drill just come into a hand: no held drill ticked last tick ({@code lastHeld}, game time; MIN_VALUE never).
     * A clock that went backwards (a time command) counts as new too.
     */
    public static boolean newlyHeld(long now, long lastHeld) {
        return lastHeld == Long.MIN_VALUE || now < lastHeld || now - lastHeld > 1;
    }

    /** Should the summary be worked out this tick: when newly held, a summary is waiting, or on the check gap. */
    public static boolean check(long now, boolean newlyHeld, boolean pending) {
        return newlyHeld || pending || Math.floorMod(now, CHECK_GAP) == 0;
    }

    /**
     * What to do with the summary this tick. {@code wanted}: newly held or the summary changed; {@code pending}: one is
     * waiting from before; {@code firing}: the drill is in use (the dig line has the bar, the summary is dropped);
     * {@code holding}: a refusal, warning or note is still on the bar (wait for it).
     */
    public static Step summary(boolean wanted, boolean pending, boolean firing, boolean holding) {
        if (!wanted && !pending) return Step.NONE;
        if (firing) return Step.NONE;
        return holding ? Step.WAIT : Step.SHOW;
    }
}
