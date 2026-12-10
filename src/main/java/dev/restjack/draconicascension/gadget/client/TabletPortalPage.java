package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.tablet.TabletPortals;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.ji;
import static dev.restjack.draconicascension.gadget.client.PointText.jl;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * Tablet Portal page (job 07): four cards, Open (the point picked on the Points page, or the first active one;
 * right-click picks the next active point), Back, Recall home and Party portal, each with its cost or why it can't
 * open; under them the portals open now (click a row to close it) with Close all, and the cooldown line. Portals open
 * in front of you, facing you.
 */
final class TabletPortalPage {
    private static final int OPEN = 0, BACK = 1, HOME = 2, PARTY = 3, CW = 141, CH = 36, WELL_Y = 80, ROW_H = PointText.ROW;
    private static final String[] ICONS = {UiIcons.TAB_PORTALS.sprite(), UiIcons.BACK.sprite(), "gadget/home", "gadget/party"};
    private final TabletView v;
    private long crossArmed;

    TabletPortalPage(TabletView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        for (int k = 0; k < 4; k++) {
            int x = (k % 2) * (CW + 6), y = (k / 2) * (CH + 4);
            GadgetView.place(new Card(page, k), page, x, y, CW, CH);
        }
        v.box(page, 0, WELL_Y, 288, 3 * ROW_H + 2);
        GadgetView.place(new Well(page), page, 0, WELL_Y, 288, 3 * ROW_H + 2);
        GadgetView.place(v.label(page, this::cooldownLine, Align.LEFT).setTooltip(() -> List.of(v.tr("cd"),
                v.tr("cd.info", NumberFormat.seconds(v.i("cdmax"))).withStyle(ChatFormatting.GRAY))), page, 0, 146, 220, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("closeall"), v::closeAll, null, v.tip("closeall")), page, 224, 142, 64, 14);
        GadgetView.place(v.label(page, this::rulesLine, Align.LEFT).setTooltip(v.tip("rules")), page, 0, 158, 288, 9);
    }

    // ------------------------------------------------------------------ data

    /** The Open card's point: the one picked on the Points page if it is still known, else the first active one. */
    private JsonObject target() {
        JsonObject p = v.selected();
        if (p != null) return p;
        List<JsonObject> w = v.wheelPoints();
        return w.isEmpty() ? null : w.get(0);
    }

    private void next() {
        if (!v.ready()) return;
        List<JsonObject> w = v.wheelPoints();
        if (w.isEmpty()) {
            v.say("no_active");
            return;
        }
        int at = -1;
        for (int k = 0; k < w.size(); k++) if (js(w.get(k), "id").equals(v.selId)) at = k;
        JsonObject n = w.get((at + 1) % w.size());
        v.selId = js(n, "id");
        v.say("picked", js(n, "n"));
        v.send("get");
    }

    private void click(int card) {
        switch (card) {
            case OPEN -> {
                JsonObject p = target();
                if (p == null) {
                    if (v.ready()) v.say("no_active");
                    return;
                }
                var mc = net.minecraft.client.Minecraft.getInstance();
                String here = mc.level == null ? "" : mc.level.dimension().identifier().toString();
                if (!js(p, "d").equals(here) && v.b("confirm") && js(p, "why").isEmpty() && ScreenClock.millis() - crossArmed > 3000) {
                    crossArmed = ScreenClock.millis();
                    v.say(v.tr("msg.confirm_cross", js(p, "n")).withStyle(ChatFormatting.GOLD));
                    return;
                }
                crossArmed = 0;
                v.openPoint(p, false);
            }
            case BACK -> v.openBack();
            case HOME -> v.openHome();
            default -> {
                JsonObject p = target();
                if (!v.b("party")) {
                    if (v.ready()) v.say(v.whyText("no_party").copy().withStyle(GadgetView.good(false)));
                    return;
                }
                if (p == null) {
                    if (v.ready()) v.say("no_active");
                    return;
                }
                v.openPoint(p, true);
            }
        }
    }

    // ------------------------------------------------------------------ text

    private Component title(int card) {
        return switch (card) {
            case OPEN -> {
                JsonObject p = target();
                yield p == null ? v.tr("card.open.none") : v.tr("card.open", js(p, "n"));
            }
            case BACK -> v.tr("card.back");
            case HOME -> v.tr("card.home");
            default -> v.tr("card.party");
        };
    }

    /** The second line: the cost, or "" when it can't open. */
    private Component costLine(int card) {
        JsonObject p = card == BACK ? v.obj("back") : card == HOME ? v.obj("rec") : target();
        if (p == null) return Component.empty();
        long c = jl(p, "c");
        if (card == PARTY) c = (long) Math.ceil(c * (v.s.has("pmult") ? v.s.get("pmult").getAsDouble() : 2.0));
        return v.tr("cost", NumberFormat.full(c));
    }

    /** The third line: ready, or why not (in grey). */
    private Component whyLine(int card) {
        switch (card) {
            case OPEN -> {
                JsonObject p = target();
                return p == null ? v.tr("card.open.hint") : PointText.onList(v.readyText(p));
            }
            case BACK -> {
                JsonObject b = v.obj("back");
                return b == null ? v.tr("err.no_back") : PointText.onList(v.readyText(b));
            }
            case HOME -> {
                if (!v.b("recall")) return v.tr("err.no_recall");
                JsonObject r = v.obj("rec");
                return r == null ? v.tr("err.no_home") : PointText.onList(v.readyText(r));
            }
            default -> {
                if (!v.b("party")) return v.tr("err.no_party");
                JsonObject p = target();
                return p == null ? v.tr("card.open.hint") : PointText.onList(v.readyText(p));
            }
        }
    }

    private boolean can(int card) {
        if (card == PARTY && !v.b("party") || card == HOME && !v.b("recall")) return false;
        JsonObject p = card == BACK ? v.obj("back") : card == HOME ? v.obj("rec") : target();
        return p != null && js(p, "why").isEmpty();
    }

    private List<Component> cardTip(int card) {
        List<Component> tip = new ArrayList<>();
        tip.add(title(card).copy().withStyle(ChatFormatting.GOLD));
        JsonObject p = card == BACK ? v.obj("back") : card == HOME ? v.obj("rec") : target();
        if (p != null) {
            tip.add(PointText.where(p).withStyle(GadgetView.value()));
            tip.add(PointText.tr("far", js(p, "far")).withStyle(ChatFormatting.GRAY));
            tip.add(costLine(card));
        }
        tip.add(whyLine(card));
        String key = switch (card) {
            case OPEN -> "card.open.info";
            case BACK -> "card.back.info";
            case HOME -> v.str("homeVia").equals("pedestal") ? "card.home.info.pedestal" : "card.home.info";
            default -> "card.party.info";
        };
        tip.add(v.tr(key, NumberFormat.duration(v.i("secs")), NumberFormat.duration(v.i("psecs"))).withStyle(ChatFormatting.GRAY));
        if (card == OPEN) tip.addAll(GadgetView.hints(KeyHints.of().rightClick(v.lang + "card.open.next")));
        return tip;
    }

    private Component cooldownLine() {
        // #209: the wait in gold and the rest in grey, both readable on the light theme
        return v.tr("cd.line").append(v.cooldownText()).append(PointText.dim(v.tr("cd.after", NumberFormat.seconds(v.i("cdmax")))));
    }

    private Component rulesLine() {
        return PointText.dim(v.tr("rules.line", v.open().size(), v.i("max"), NumberFormat.duration(v.i("secs"))));
    }

    // ------------------------------------------------------------------ elements

    private final class Card extends GuiElement<Card> implements BackgroundRender {
        private final int card;

        Card(GuiElement<?> parent, int card) {
            super(parent);
            this.card = card;
            setTooltip(() -> cardTip(card));
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver()) return false;
            if (button > 1) return false;
            UiSounds.Client.click();
            if (button == 1 && (card == OPEN || card == PARTY)) next();
            else click(card);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            // #214 (#196): a flat button face; #209: a card that can't open greys its title (the Party portal card
            // without the upgrade), the cost and the reason in the greyed text colour. A card that can open draws them in
            // the normal grey hint colour, so it doesn't look greyed out on the light theme.
            double x = xMin(), y = yMin();
            boolean can = can(card);
            int text = FlatButton.face(r, x, y, xSize(), ySize(), isMouseOver(), false, can);
            r.texRect(FieldCrystalClient.TEX.get(ICONS[card]), x + 4, y + 4, 16, 16);
            if (!can) r.rect(x + 4, y + 4, 16, 16, UiIcons.OFF_DIM);
            int grey = can ? ListColours.dim() : FlatButton.text(false);
            PointText.drawTrim(r, title(card), x + 24, y + 3, CW - 28, text);
            PointText.drawTrim(r, costLine(card), x + 24, y + 13, CW - 28, grey);
            PointText.drawTrim(r, whyLine(card), x + 24, y + 23, CW - 28, grey);
        }
    }

    private final class Well extends GuiElement<Well> implements BackgroundRender {
        Well(GuiElement<?> parent) {
            super(parent);
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private JsonObject rowAt(double my) {
            int k = (int) Math.floor((my - yMin() - 1) / ROW_H);
            List<JsonObject> open = v.open();
            return k < 0 || k >= Math.min(3, open.size()) ? null : open.get(k);
        }

        private List<Component> tip() {
            JsonObject o = rowAt(getModularGui().computeMouseY());
            if (o == null) return List.of(v.tr("well"), v.tr("well.info", v.i("max")).withStyle(ChatFormatting.GRAY));
            return GadgetView.withHints(List.of(Component.literal(js(o, "n")).withStyle(ChatFormatting.GOLD), state(o),
                    v.tr(PointText.jb(o, "party") ? "well.party" : "well.normal").withStyle(ChatFormatting.GRAY)),
                    KeyHints.of().click(v.lang + "well.row.info"));
        }

        private Component state(JsonObject o) {
            return switch (ji(o, "st")) {
                // #243: the state's icon in front, in the list box's state colour (never colour alone, #102)
                case TabletPortals.LOADING -> StatusBox.onList(v.tr("state.loading"), StatusState.WAITING);
                case TabletPortals.OPEN -> StatusBox.onList(v.tr("state.open", NumberFormat.duration(ji(o, "left"))), StatusState.WORKING);
                default -> PointText.dim(v.tr("state.closing"));
            };
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0) return false;
            JsonObject o = rowAt(my);
            if (o == null) v.say(v.open().isEmpty() ? "none_open" : "no_row");
            else {
                UiSounds.Client.click();
                v.closePortal(o);
            }
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            List<JsonObject> open = v.open();
            if (open.isEmpty()) {
                r.drawString(v.tr("well.empty").getString(), x + 4, y + 1 + PointText.ROW_TEXT, ListColours.dim(), false);
                return;
            }
            // #214 (#196): 18 px flat rows, the flat close cross
            JsonObject hover = isMouseOver() ? rowAt(my) : null;
            for (int k = 0; k < Math.min(3, open.size()); k++) {
                JsonObject o = open.get(k);
                double ry = y + 1 + k * ROW_H, ty = ry + PointText.ROW_TEXT;
                int text = PointText.row(r, x + 1, ry, xSize() - 2, ROW_H, false, o == hover);
                // #276: every row has its icon (it left an empty gap before the name of a normal portal)
                r.texRect(FieldCrystalClient.TEX.get(PortalColumns.wellIcon(PointText.jb(o, "party"))), x + PortalColumns.WELL_ICON, ry + 3,
                        PortalColumns.WELL_ICON_W, PortalColumns.WELL_ICON_W);
                PointText.drawTrim(r, js(o, "n"), x + PortalColumns.WELL_NAME, ty, PortalColumns.WELL_NAME_W, text);
                PointText.drawTrim(r, state(o), x + PortalColumns.WELL_STATE, ty, PortalColumns.WELL_STATE_W, text);
                FlatButton.cross(r, x + PortalColumns.WELL_CROSS, ry + 4, 10, o == hover ? ListColours.on(0xFFFF6060) : ListColours.dim());
            }
        }
    }
}
