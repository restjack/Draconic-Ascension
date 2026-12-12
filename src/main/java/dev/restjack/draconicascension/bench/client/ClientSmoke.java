package dev.restjack.draconicascension.bench.client;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.bench.SmokePlan;
import dev.restjack.draconicascension.bench.SmokePlan.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Dev tool (#384): the client smoke run. Does nothing unless the game starts with the system property
 * {@link SmokePlan#PROPERTY} = true ({@code tools/run_client_bench.py --smoke}, or {@code gradlew runClient -Psmoke}).
 * <p>
 * Follows {@link SmokePlan}: sits on the first title screen (client ticks with no world, where #383 crashed), makes the
 * superflat world {@link SmokePlan#WORLD} (the same way as the FPS bench), stays in it a few seconds, leaves it as the
 * pause menu's button does, waits on the title screen again and logs {@link SmokePlan#PASSED}. Then it quits, unless
 * the FPS bench runs too ({@code -Pbench}): then the bench starts from that title screen. The script reads the log
 * for crashes and DA errors; this class only drives the client.
 */
public final class ClientSmoke {
    /** Null until the first title screen (or when off). */
    private static Stage stage;
    private static int ticks;

    private ClientSmoke() {}

    public static boolean requested() {
        return Boolean.getBoolean(SmokePlan.PROPERTY);
    }

    /** True until the smoke run has passed: the FPS bench waits for it, so it never starts after a failed one. */
    public static boolean busy() {
        return requested() && stage != Stage.DONE;
    }

    public static void register() {
        if (!requested()) return; // normal play: no listeners at all
        NeoForge.EVENT_BUS.addListener(ClientSmoke::onInit);
        NeoForge.EVENT_BUS.addListener(ClientSmoke::onTick);
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        if (stage == null && event.getScreen() instanceof TitleScreen) {
            stage = Stage.TITLE;
            ticks = 0;
            DraconicAscension.LOG.info("Client smoke: on the title screen, waiting {} ticks", SmokePlan.TITLE_TICKS);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (stage == null || stage == Stage.DONE || stage == Stage.FAILED) return;
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        boolean onTitle = mc.screen instanceof TitleScreen && mc.level == null;
        // a pause menu (the window lost focus) still counts as in the world; the loading screens do not
        boolean inWorld = mc.level != null && mc.player != null && (mc.screen == null || mc.screen instanceof PauseScreen);
        Stage from = stage, to = SmokePlan.next(stage, ticks, onTitle, inWorld);
        if (to == from) return;
        stage = to;
        ticks = 0;
        switch (to) {
            case LOADING -> {
                DraconicAscension.LOG.info("Client smoke: making the world {}", SmokePlan.WORLD);
                try {
                    ClientBench.makeFlatWorld(mc, mc.screen, SmokePlan.WORLD, SmokePlan.SEED);
                } catch (Exception e) {
                    fail(mc, "could not make the world", e);
                }
            }
            case WORLD -> DraconicAscension.LOG.info("Client smoke: in the world, waiting {} ticks", SmokePlan.WORLD_TICKS);
            case LEAVING -> {
                DraconicAscension.LOG.info("Client smoke: leaving the world");
                mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            }
            case BACK -> DraconicAscension.LOG.info("Client smoke: back on the title screen, waiting {} ticks", SmokePlan.BACK_TICKS);
            case DONE -> {
                DraconicAscension.LOG.info(SmokePlan.PASSED);
                if (!ClientBench.requested()) {
                    DraconicAscension.LOG.info("Client smoke: quitting");
                    mc.stop();
                }
            }
            case FAILED -> fail(mc, from == Stage.LOADING ? "the world did not load in time" : "the title screen did not come back in time", null);
            default -> {}
        }
    }

    /** Logs the failure (an ERROR line, which the script reports) and quits; the bench does not run after a failed smoke run. */
    private static void fail(Minecraft mc, String why, Exception e) {
        stage = Stage.FAILED;
        if (e != null) DraconicAscension.LOG.error("Client smoke failed: {}", why, e);
        else DraconicAscension.LOG.error("Client smoke failed: {}", why);
        mc.stop();
    }
}
