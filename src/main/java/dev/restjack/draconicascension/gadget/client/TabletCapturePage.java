package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.KeyHints;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.tablet.TabletLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.ji;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * Tablet Capture page (job 07): saves where you stand (x y z, facing, dimension) as a new point. Left: the view box
 * (job 08: the picture of the point just captured or retaken; else the dimension's icon) and where you are. Right:
 * the name (prefilled with the biome, made unique on the server), the icon (the item in your other hand, or
 * automatic), Active and Make home, the big Capture button and what it will do, and "Retake picture" (the tablet point
 * you stand at, within 4 blocks).
 */
final class TabletCapturePage {
    private static final int RX = 150, RW = 138;
    private final TabletView v;
    private String name = "", prefilledFor = "", prefilledName = "";
    private boolean useIcon, activeOn = true, makeHome, activeTouched;

    TabletCapturePage(TabletView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        v.box(page, 0, 0, 140, 96).setTooltip(this::viewTip);
        GadgetView.place(new View(page).setTooltip(this::viewTip), page, 0, 0, 140, 96);
        GadgetView.place(v.label(page, this::hereLine, Align.LEFT).setTooltip(this::hereTip), page, 0, 100, 140, 9);
        GadgetView.place(v.label(page, this::biomeLine, Align.LEFT).setTooltip(this::hereTip), page, 0, 111, 140, 9);
        GadgetView.place(v.label(page, () -> v.tr("capture.saves").withStyle(ChatFormatting.GRAY), Align.LEFT)
                .setTooltip(() -> List.of(v.tr("capture.saves"), v.tr("capture.saves.info").withStyle(ChatFormatting.GRAY))), page, 0, 124, 140, 9);

        v.field(page, RX, 0, RW, TabletLogic.NAME_MAX, () -> name, t -> name = t, "capture.name_hint", v.tip("capture.name"));
        GadgetView.place(v.cycleButton(page, () -> "hand", () -> icon(true), () -> icon(false), this::iconTip), page, RX, 18, 16, 16);
        GadgetView.place(v.label(page, this::iconLine, Align.LEFT).setTooltip(this::iconTip), page, RX + 20, 22, RW - 20, 9);
        GadgetView.place(v.toggle(page, () -> "active", this::active, () -> activeOn, v.toggleTip("capture.active", () -> activeOn)), page, RX, 38, 16, 16);
        GadgetView.place(v.label(page, () -> v.tr("toggle.capture.active").append(": ").append(GadgetView.onOff(activeOn)), Align.LEFT)
                .setTooltip(v.toggleTip("capture.active", () -> activeOn)), page, RX + 20, 42, RW - 20, 9);
        GadgetView.place(v.toggle(page, () -> "home", this::home, () -> makeHome, v.toggleTip("capture.home", () -> makeHome)), page, RX, 58, 16, 16);
        GadgetView.place(v.label(page, () -> v.tr("toggle.capture.home").append(": ").append(GadgetView.onOff(makeHome)), Align.LEFT)
                .setTooltip(v.toggleTip("capture.home", () -> makeHome)), page, RX + 20, 62, RW - 20, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("capture.go"), this::capture, null, v.tip("capture.go")), page, RX, 78, RW, 24);
        GadgetView.place(v.label(page, this::resultLine, Align.LEFT).setTooltip(v.tip("capture.result")), page, RX, 106, RW, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("retake"), this::retake, null, v.tip("retake")), page, RX, 122, RW, 20);
    }

    // ------------------------------------------------------------------ data

    private JsonObject here() {
        JsonObject h = v.obj("here");
        return h == null ? new JsonObject() : h;
    }

    private Component biomeName() {
        String b = js(here(), "biome");
        int colon = b.indexOf(':');
        if (b.isEmpty() || colon < 0) return v.tr("capture.point");
        return Component.translatable("biome." + b.substring(0, colon) + "." + b.substring(colon + 1).replace('/', '.'));
    }

    /** The name field follows the biome until you type in it. */
    void received() {
        String biome = js(here(), "biome");
        if (biome.isEmpty() || biome.equals(prefilledFor)) return;
        prefilledFor = biome;
        if (name.isEmpty() || name.equals(prefilledName)) {
            name = nameFor(biome);
            prefilledName = name;
        }
        if (!activeTouched) activeOn = room();
    }

    private String nameFor(String biome) {
        if (biome.isEmpty()) return "";
        String s = biomeName().getString();
        return s.length() > TabletLogic.NAME_MAX ? s.substring(0, TabletLogic.NAME_MAX) : s;
    }

    private boolean room() {
        return TabletLogic.roomToActivate(v.i("act"), v.i("actMax"));
    }

    // ------------------------------------------------------------------ actions

    private void icon(boolean fromHand) {
        if (!v.ready()) return;
        if (!fromHand) {
            useIcon = false;
            v.say("icon.auto");
            return;
        }
        ItemStack hand = TabletPointsPage.otherHand(v.tid);
        if (hand.isEmpty()) {
            v.say("icon.hand");
            return;
        }
        useIcon = true;
        v.say("icon.set", hand.getHoverName());
    }

    private void active() {
        if (!v.ready()) return;
        activeTouched = true;
        if (!activeOn && !room()) {
            v.say(v.whyText("active_full").copy().withStyle(GadgetView.good(false)));
            return;
        }
        activeOn = !activeOn;
        v.say(activeOn ? "capture.active.on" : "capture.active.off");
    }

    private void home() {
        if (!v.ready()) return;
        makeHome = !makeHome;
        v.say(makeHome ? "capture.home.on" : "capture.home.off");
    }

    private void capture() {
        if (!v.ready()) return;
        if (useIcon && TabletPointsPage.otherHand(v.tid).isEmpty()) {
            v.say("icon.hand");
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("n", name.strip());
        m.addProperty("icon", useIcon);
        m.addProperty("act", activeOn && room());
        m.addProperty("home", makeHome);
        v.send("capture", m);
        v.say("capturing", name.isBlank() ? biomeName().getString() : name.strip());
        name = "";
        prefilledFor = "";
        prefilledName = "";
        makeHome = false;
        activeTouched = false;
    }

    /** Job 08: the server finds the tablet point within 4 blocks and answers info:retake; the picture is taken then. */
    private void retake() {
        if (!v.ready()) return;
        if (!PointPicture.available()) {
            v.say(PictureBox.tr("msg.off.config").withStyle(GadgetView.good(false)));
            return;
        }
        if (!PointPicture.shown(v.tid)) {
            v.say(PictureBox.tr("msg.off.here").withStyle(GadgetView.good(false)));
            return;
        }
        v.send("retake");
        v.say("retake.asking");
    }

    // ------------------------------------------------------------------ text

    private List<Component> viewTip() {
        List<Component> tip = new ArrayList<>(List.of(v.tr("view")));
        PointPicture.Pic pic = picture();
        if (pic != null) tip.add(PictureBox.tr("taken", PointPicture.age(pic)).withStyle(GadgetView.value()));
        tip.add(v.tr("view.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    /** The picture of the point last captured or retaken from this screen. */
    private PointPicture.Pic picture() {
        return v.lastPicture.isEmpty() ? null : PointPicture.get(v.tid, v.lastPicture);
    }

    private Component hereLine() {
        JsonObject h = here();
        if (!h.has("d")) return v.tr("rows.loading").withStyle(ChatFormatting.GRAY);
        return v.tr("capture.here", PedestalList.dimLetter(js(h, "d")), ji(h, "x"), ji(h, "y"), ji(h, "z"));
    }

    private Component biomeLine() {
        return biomeName().copy().withStyle(GadgetView.value());
    }

    private List<Component> hereTip() {
        JsonObject h = here();
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("capture.here.tip"));
        if (h.has("d")) {
            tip.add(Component.literal(ji(h, "x") + " " + ji(h, "y") + " " + ji(h, "z")).append(" · ").append(PointText.dimName(js(h, "d"))).withStyle(GadgetView.value()));
            tip.add(biomeName());
        }
        tip.add(v.tr("capture.here.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component iconLine() {
        if (!useIcon) return v.tr("capture.icon.auto").withStyle(ChatFormatting.GRAY);
        ItemStack hand = TabletPointsPage.otherHand(v.tid);
        return hand.isEmpty() ? v.tr("capture.icon.empty").withStyle(GadgetView.good(false)) : v.tr("capture.icon.hand", hand.getHoverName());
    }

    private List<Component> iconTip() {
        return GadgetView.withHints(List.of(v.tr("icon"), iconLine()),
                KeyHints.of().click(v.lang + "capture.icon.info").rightClick(v.lang + "capture.icon.info.auto"));
    }

    private Component resultLine() {
        int max = v.i("actMax"), n = v.i("act");
        String m = max == 0 ? "∞" : String.valueOf(max);
        if (activeOn && room()) return v.tr("capture.will_active", n + 1, m).withStyle(GadgetView.good(true));
        if (!room()) return v.tr("capture.will_full", n).withStyle(ChatFormatting.YELLOW);
        return v.tr("capture.will_saved").withStyle(ChatFormatting.GRAY);
    }

    /** The view box: the picture of the point last captured or retaken here; else the dimension's icon and a hint. */
    private final class View extends GuiElement<View> implements BackgroundRender {
        View(GuiElement<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            PointPicture.Pic pic = picture();
            if (pic != null) {
                PointPicture.draw(r, pic, xMin() + 1, yMin() + 1, xSize() - 2, ySize() - 2);
                r.drawString(PointPicture.age(pic), xMin() + 3, yMax() - 10, 0xFFE0E0E0, true);
                return;
            }
            String d = js(here(), "d");
            if (d.isEmpty()) return;
            r.renderItem(PointText.stack(PedestalList.defaultIcon(d, -1)), xMin() + 54, yMin() + 22, 32);
            String hint = !v.lastPicture.isEmpty() && PointPicture.taking(v.lastPicture) ? "view.taking" : "view.hint";
            r.drawCenteredString(v.tr(hint).getString(), xMin() + 70, yMin() + 72, 0xFF909090, false);
        }
    }
}
