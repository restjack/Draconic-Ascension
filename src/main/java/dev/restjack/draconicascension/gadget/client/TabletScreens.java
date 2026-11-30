package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;

/** The way in to the tablet's screens for {@code TabletClient} (job 07): open the screen or the wheel, hand over a state. */
public final class TabletScreens {
    private TabletScreens() {}

    /** Opens the tablet's screen (right-click it, or Alt+T). {@code tid}: the tablet's UUID, "" when it has none yet. */
    public static void openScreen(String tid) {
        Minecraft.getInstance().setScreen(new GadgetScreen(new TabletView(tid, TabletView.POINTS)));
    }

    /** Opens the hold-to-pick quick wheel (` held). */
    public static void openWheel(String tid) {
        Minecraft.getInstance().setScreen(new GadgetScreen(new TabletWheelView(tid)));
    }

    /** A state from the server: to the open tablet screen or wheel, if any. False when none took it. */
    public static boolean deliver(JsonObject msg) {
        if (Minecraft.getInstance().screen instanceof GadgetScreen screen && screen.view() instanceof TabletBase) {
            screen.receive(msg);
            return true;
        }
        return false;
    }
}
