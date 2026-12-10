package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.tablet.TabletService;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Portal Tablet (job 07): the four pages at
 * Draconic, the Points page at Drake (1 active), and the quick wheel at Wyvern, at Draconic (two pages) and with no
 * favourites. Sample state from {@link TabletShotData} (#258: numbers inside the tier's limits).
 */
public final class TabletShots {
    private TabletShots() {}

    private static final String TID = TabletShotData.TID;
    private static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                page("tablet_points", TabletView.POINTS, 2),
                page("tablet_capture", TabletView.CAPTURE, 2),
                page("tablet_portal", TabletView.PORTAL, 2),
                page("tablet_settings", TabletView.SETTINGS, 2),
                page("tablet_points_drake", TabletView.POINTS, 0),
                wheel("tablet_wheel_wyvern", 1, true),
                wheel("tablet_wheel_draconic", 2, true),
                wheel("tablet_wheel_nofav", 1, false),
                // #214: the Info window, no points at all, and the cooldown running (the #209 lines)
                new ScreenExport.Shot("tablet_info", SidePanel.exportOpen("info", () -> screen(TabletView.POINTS, 2)), s -> fill(s, 2, TabletView.POINTS, o -> {})),
                new ScreenExport.Shot("tablet_points_empty", () -> screen(TabletView.POINTS, 2), s -> fill(s, 2, TabletView.POINTS, TabletShots::empty)),
                new ScreenExport.Shot("tablet_portal_cooldown", () -> screen(TabletView.PORTAL, 3), s -> fill(s, 3, TabletView.PORTAL, TabletShotData.cooldownShown(), o -> {})),
                new ScreenExport.Shot("tablet_wheel_empty", () -> new GadgetScreen(new TabletWheelView(TID)), s -> {
                    JsonObject o = TabletShotData.state(1, TabletService.TAB_WHEEL, true);
                    empty(o);
                    ((GadgetScreen) s).receive(o);
                }));
    }

    private static Screen screen(int tab, int tier) {
        GadgetScreen s = new GadgetScreen(new TabletView(TID, tab));
        s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension." + TIERS[tier] + "_dislocator_tablet"));
        return s;
    }

    private static void fill(Screen screen, int tier, int tab, java.util.function.Consumer<JsonObject> change) {
        fill(screen, tier, tab, 0, change);
    }

    /** {@code cd}: ticks of cooldown left (#258: within the real cooldown, and the cards say it too). */
    private static void fill(Screen screen, int tier, int tab, long cd, java.util.function.Consumer<JsonObject> change) {
        TabletView v = (TabletView) ((GadgetScreen) screen).view();
        v.selId = UUID.nameUUIDFromBytes(TabletShotData.POINTS[0].name().getBytes()).toString();
        JsonObject o = TabletShotData.state(tier, tab == TabletView.POINTS ? TabletService.TAB_POINTS : TabletService.TAB_PORTAL, true, cd);
        change.accept(o);
        ((GadgetScreen) screen).receive(o);
    }

    /** #214: a new tablet: no points, nothing active, no home. */
    private static void empty(JsonObject o) {
        for (String k : new String[]{"lib", "wheel", "sel", "rec", "back", "home"}) o.remove(k);
        o.add("lib", new JsonArray());
        o.add("wheel", new JsonArray());
        o.addProperty("np", 0);
        o.addProperty("nf", 0);
        o.addProperty("act", 0);
    }

    private static ScreenExport.Shot page(String name, int tab, int tier) {
        return new ScreenExport.Shot(name, () -> {
            GadgetScreen s = new GadgetScreen(new TabletView(TID, tab));
            s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension." + TIERS[tier] + "_dislocator_tablet"));
            return s;
        }, s -> {
            TabletView v = (TabletView) ((GadgetScreen) s).view();
            v.selId = UUID.nameUUIDFromBytes(TabletShotData.POINTS[0].name().getBytes()).toString();
            ((GadgetScreen) s).receive(TabletShotData.state(tier, tab == TabletView.POINTS ? TabletService.TAB_POINTS : TabletService.TAB_PORTAL, true));
        });
    }

    private static ScreenExport.Shot wheel(String name, int tier, boolean favs) {
        return new ScreenExport.Shot(name, () -> new GadgetScreen(new TabletWheelView(TID)),
                s -> ((GadgetScreen) s).receive(TabletShotData.state(tier, TabletService.TAB_WHEEL, favs)));
    }
}
