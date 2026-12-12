package dev.restjack.draconicascension.bench;

/**
 * Dev tool (#384): the client smoke run's steps, with no Minecraft classes so it is unit tested. The client half is
 * {@code bench.client.ClientSmoke}; how to run it is in docs/BENCH.md ("Client smoke run").
 * <p>
 * #383 crashed the client on the title screen (a client tick with no world loaded), which unit tests and GameTests never
 * run. The smoke run sits on the first title screen for {@link #TITLE_TICKS} ticks, makes a small superflat world
 * ({@link #WORLD}), stays in it for {@link #WORLD_TICKS} ticks, leaves it as the pause menu's button does, waits
 * {@link #BACK_TICKS} ticks on the title screen again, then quits (or hands over to the FPS bench).
 */
public final class SmokePlan {
    private SmokePlan() {}

    /** The system property that turns the smoke run on ({@code -Psmoke} in Gradle sets it for runClient). */
    public static final String PROPERTY = "draconicascension.smoke";
    /** The smoke run's world folder in saves/ (deleted and made again each run). */
    public static final String WORLD = "da-smoke";
    public static final long SEED = 384L;

    /** About 5 s on the first title screen, 3 s in the world, 2 s back on the title screen (20 ticks a second). */
    public static final int TITLE_TICKS = 100, WORLD_TICKS = 60, BACK_TICKS = 40;
    /** Longest wait for the world to load, and for the title screen to come back after leaving it (about 2 minutes). */
    public static final int LOAD_TIMEOUT_TICKS = 2400;

    /** The line the client logs when every stage ran; tools/run_client_bench.py looks for it. */
    public static final String PASSED = "Client smoke: passed";

    public enum Stage { TITLE, LOADING, WORLD, LEAVING, BACK, DONE, FAILED }

    /**
     * The stage after this client tick.
     *
     * @param stage   the stage now
     * @param ticks   client ticks spent in this stage, counting this one
     * @param onTitle the title screen is shown and no world is loaded
     * @param inWorld a world is loaded with a player in it and no screen on top (the loading screens are gone)
     */
    public static Stage next(Stage stage, int ticks, boolean onTitle, boolean inWorld) {
        return switch (stage) {
            case TITLE -> onTitle && ticks >= TITLE_TICKS ? Stage.LOADING : Stage.TITLE;
            case LOADING -> inWorld ? Stage.WORLD : ticks >= LOAD_TIMEOUT_TICKS ? Stage.FAILED : Stage.LOADING;
            case WORLD -> ticks >= WORLD_TICKS ? Stage.LEAVING : Stage.WORLD;
            case LEAVING -> onTitle ? Stage.BACK : ticks >= LOAD_TIMEOUT_TICKS ? Stage.FAILED : Stage.LEAVING;
            case BACK -> ticks >= BACK_TICKS ? Stage.DONE : Stage.BACK;
            case DONE, FAILED -> stage;
        };
    }
}
