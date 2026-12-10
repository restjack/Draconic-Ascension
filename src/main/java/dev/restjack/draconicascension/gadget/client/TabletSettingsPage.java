package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import dev.restjack.draconicascension.ui.ListColours;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.client.TabletClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.jb;
import static dev.restjack.draconicascension.gadget.client.PointText.ji;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * Tablet Settings page (job 07): the home pedestal (sync now, unlink, when it last synced), the toggles (Auto-sync, Ask
 * before other dimension, Pets and leashed mobs, job 08's "Show pictures" kept on this computer), the four hotkeys as bound
 * now with a button to Controls, where the tablet is (worn / held), and the tier's limits. Since #167 also the light /
 * dark theme: the side Settings button opens this page, so there is one Settings.
 */
final class TabletSettingsPage {
    private static final int TOGGLE_Y = 31, ROW = 18, COL2 = 144, KEYS_Y = 86;
    /**
     * #207: the key lines (4 to 178) and the Controls button (180 to 284, 4 px inside the box's right edge). The button
     * was 100 px at x 184, which trimmed "Change in Controls" (95 px in the pixel font, a flat button keeps 3 px a side).
     */
    static final int KEY_LINE_W = 174, CONTROLS_X = 180, CONTROLS_W = 104;
    private final TabletView v;

    TabletSettingsPage(TabletView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        GadgetView.place(v.label(page, this::linkLine, Align.LEFT).setTooltip(this::linkTip), page, 0, 1, 288, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("sync"), this::sync, null, v.tip("sync")), page, 0, 13, 60, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("unlink"), this::unlink, null, v.tip("unlink")), page, 64, 13, 40, 14);
        GadgetView.place(v.label(page, this::syncedLine, Align.LEFT).setTooltip(this::linkTip), page, 108, 16, 288 - 108, 9); // #65: ends at the page edge (was 198 wide)

        // #214 audit: flat switches with their names, like the pedestal's Settings page
        toggle(page, 0, TOGGLE_Y, "autosync", "autosync");
        toggle(page, COL2, TOGGLE_Y, "confirm", "confirm");
        toggle(page, 0, TOGGLE_Y + ROW, "pets", "pets");
        SidePanel.flatToggleRow(page, COL2, TOGGLE_Y + ROW, this::picturesOn, this::pictures, v.tr("toggle.pictures"), v.toggleTip("pictures", this::picturesOn));
        // #167: the light / dark row, the same one every Settings window has (the side Settings button opens this page)
        SidePanel.flatThemeRow(page, 0, TOGGLE_Y + 2 * ROW, v::say);

        v.box(page, 0, KEYS_Y, 288, 46).setTooltip(v.tip("keys"));
        KeyMapping[] keys = {TabletClient.WHEEL, TabletClient.OPEN, TabletClient.BACK, TabletClient.HOME};
        String[] names = {"key.wheel", "key.open", "key.back", "key.home"};
        for (int k = 0; k < 4; k++) {
            int i = k;
            GadgetView.place(v.label(page, () -> v.tr(names[i], keyName(keys[i])), Align.LEFT).setTextColour(ListColours::text)
                    .setTooltip(() -> List.of(v.tr(names[i], keyName(keys[i])), v.tr(names[i] + ".info").withStyle(ChatFormatting.GRAY))),
                    page, 4, KEYS_Y + 3 + k * 10, KEY_LINE_W, 9); // #65: stops before the Controls button (was 196 wide)
        }
        GadgetView.place(v.textButton(page, () -> v.tr("controls"), this::controls, null, v.tip("controls")), page, CONTROLS_X, KEYS_Y + 16, CONTROLS_W, 14);

        GadgetView.place(v.label(page, this::wornLine, Align.LEFT).setTooltip(this::wornTip), page, 0, 135, 288, 9);
        GadgetView.place(v.label(page, this::tierLine, Align.LEFT).setTooltip(this::tierTip), page, 0, 146, 288, 9);
        GadgetView.place(v.label(page, this::tierLine2, Align.LEFT).setTooltip(this::tierTip), page, 0, 157, 288, 9);
    }

    private void toggle(GuiElement<?> page, int x, int y, String key, String action) {
        SidePanel.flatToggleRow(page, x, y, () -> v.b(key), () -> flip(key, action), v.tr("toggle." + key), v.toggleTip(key, () -> v.b(key)));
    }

    /** #214 audit: a key's name as the player reads it (shared with the Info window since #255). */
    private Component keyName(KeyMapping key) {
        return TabletClient.keyName(key);
    }

    private void flip(String key, String action) {
        if (!v.ready()) return;
        boolean on = !v.b(key);
        v.s.addProperty(key, on); // shows at once; the server's reply replaces it
        v.send(action);
        v.say("toggle." + key + (on ? ".on" : ".off"));
    }

    /** Job 08: "Show pictures" for this tablet, this player's own choice kept on their computer. */
    private boolean picturesOn() {
        return PointPicture.shown(v.tid);
    }

    private void pictures() {
        if (!PointPicture.available()) {
            v.say(PictureBox.tr("msg.off.config").withStyle(GadgetView.good(false)));
            return;
        }
        boolean on = !picturesOn();
        PointPicture.setShown(v.tid, on);
        v.say(on ? "toggle.pictures.on" : "toggle.pictures.off");
    }

    private void sync() {
        if (!v.ready()) return;
        JsonObject l = v.obj("link");
        if (l == null) {
            v.say(v.whyText(v.b("linkGone") ? "link_gone" : "no_link").copy().withStyle(GadgetView.good(false)));
            return;
        }
        if (!jb(l, "edit")) {
            v.say(v.whyText("sync_no_edit").copy().withStyle(GadgetView.good(false)));
            return;
        }
        v.send("sync");
        v.say("syncing");
    }

    private void unlink() {
        if (!v.ready()) return;
        if (v.obj("link") == null && !v.b("linkGone")) {
            v.say(v.whyText("no_link").copy().withStyle(GadgetView.good(false)));
            return;
        }
        v.send("unlink");
        v.say("unlinking");
    }

    private void controls() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new KeyBindsScreen(mc.screen, mc.options));
    }

    // ------------------------------------------------------------------ text

    private Component linkLine() {
        JsonObject l = v.obj("link");
        if (l == null) return PointText.dim(v.tr(v.b("linkGone") ? "link.gone" : "link.none"));
        String name = js(l, "n").isEmpty() ? v.tr("link.unnamed", js(l, "owner")).getString() : js(l, "n");
        String tier = Component.translatable("screen.draconicascension.dislocator_tablet.tier." + TabletLogic.TIER_NAMES[TabletLogic.tier(ji(l, "tier"))]).getString();
        return v.tr("link", name, tier, PedestalList.dimLetter(js(l, "d")), ji(l, "px"), ji(l, "pz"));
    }

    private Component syncedLine() {
        JsonObject l = v.obj("link");
        if (l == null) return PointText.dim(v.tr("synced.never"));
        long ago = v.l("syncedAgo");
        Component when = ago < 0 ? v.tr("synced.not_yet") : v.tr("synced.ago", PedestalList.ago(ago));
        return v.tr("synced.line", when, v.i("np"));
    }

    private List<Component> linkTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("link.tip"));
        JsonObject l = v.obj("link");
        if (l != null) {
            tip.add(linkLine().copy().withStyle(GadgetView.value()));
            tip.add(v.tr("link.owner", js(l, "owner")).withStyle(ChatFormatting.GRAY));
            tip.add(v.tr(dev.restjack.draconicascension.ui.Plural.key("link.points", ji(l, "np")), ji(l, "np")).withStyle(ChatFormatting.GRAY));
            if (!jb(l, "edit")) tip.add(v.whyText("sync_no_edit").copy().withStyle(GadgetView.good(false)));
            if (!jb(l, "placed")) tip.add(v.tr("link.unplaced").withStyle(ChatFormatting.YELLOW));
        }
        tip.add(v.tr("link.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component wornLine() {
        var mc = Minecraft.getInstance();
        String where = mc.player == null ? "" : TabletClient.where(mc.player, v.tid);
        if (where.isEmpty()) where = v.str("worn");
        if (where.equals("worn")) return PointText.on(v.tr("worn.charm"), ChatFormatting.GREEN); // #209: readable on light
        return PointText.dim(v.tr(v.b("curios") ? "worn.held" : "worn.no_curios"));
    }

    private List<Component> wornTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("worn"));
        tip.add(wornLine());
        if (!v.str("holder").isEmpty()) tip.add(v.tr("holder", v.str("holder")).withStyle(ChatFormatting.GRAY));
        tip.add(v.tr("worn.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component tierLine() {
        int max = v.i("actMax");
        return v.tr(dev.restjack.draconicascension.ui.Plural.key("tier.line", v.i("max")), v.tierName(), max == 0 ? "∞" : String.valueOf(max), v.i("max"), NumberFormat.seconds(v.i("cdmax")));
    }

    private Component tierLine2() {
        // #207: ✔ / ✖ marks, not "yes" / "no" words, so "Party portal" is no longer cut at the end
        return v.tr("tier.line2", mark(v.b("cross")), mark(v.b("recall")), mark(v.b("party")));
    }

    private static Component mark(boolean on) {
        return PointText.on(Component.literal(on ? "✔" : "✖"), on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private List<Component> tierTip() {
        return List.of(v.tr("tier.tip", v.tierName()), v.tr("tier.info").withStyle(ChatFormatting.GRAY));
    }
}
