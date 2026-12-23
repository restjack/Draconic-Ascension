package dev.restjack.draconicascension.ward.client;

import dev.restjack.draconicascension.ui.DaScreen;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Ward Crystal screen. SPEC: the Ward Crystal mockup v3 (owner, 2026-11-27, "build must match this mockup"): same pages,
 * wording, icons, coordinates and colours. Fusion Conductor style like the Field Crystal (Brandon's Core modular GUI,
 * theme + info top right, DE energy bar, 16 px icon toggles green = on / grey + red corner = off, a status line for every
 * click, tooltips everywhere). 312 x 236, fits 320 x 240. Text is never scaled down: long lines wrap to a second line,
 * and only names from other mods can end in "..." (their row tooltip has the full name). State comes from WardNet as JSON;
 * every control changes the local copy at once.
 */
final class WardScreen extends DaScreen {
    private final WardView view;
    private int poll;

    WardScreen(BlockPos pos) {
        this(new WardView(pos));
    }

    private WardScreen(WardView view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(view.title());
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getBlockEntity(view.pos) instanceof WardCrystalTile)
                || mc.player.distanceToSqr(view.pos.getCenter()) > 15 * 15) {
            onClose();
            return;
        }
        super.tick();
        if (++poll % 10 == 0) {
            // the Wards page polls its list; the map page re-reads other crystals (and terrain) every 10 s
            // #111: a map asked for too soon after the last one comes back without it; ask again until it arrives
            if (poll >= 200 && WardView.tab == 0 || !view.mapLoaded) {
                poll = 0;
                view.send("map");
            } else view.send(WardView.tab == 5 ? "wards" : "get");
        }
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }
}
