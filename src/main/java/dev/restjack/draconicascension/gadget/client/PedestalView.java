package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Advanced Dislocator Pedestal test screen (job 05), 316 x 236: power, the settings toggles, one row per portal spot
 * (which point is on it, its state, Open / Close). The point button cycles through the first 100 points. Job 06
 * replaces this with the full Portals / Points / Power / Settings pages; the server actions stay the same.
 */
public final class PedestalView extends GadgetView {
    private static final int W = 316, H = 236, ROW_Y = 62, ROW_H = 14, MAX_ROWS = 10;

    PedestalView(BlockPos pos) {
        super(pos, "dislocator_pedestal");
    }

    /** Opens the screen (client). */
    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new GadgetScreen(new PedestalView(pos)));
    }

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        o.add("pts", new JsonArray());
        o.add("spots", new JsonArray());
        o.add("chans", new JsonArray());
        o.addProperty("edit", true);
        o.addProperty("use", true);
        o.addProperty("access", 1);
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof PedestalTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    void build(GuiElement<?> root) {
        var bar = tk.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
        place(bar.container(), root, 5, 16, 14, 186);

        // settings row
        int x = 24;
        place(toggle(root, () -> "power", () -> edit("hold"), () -> b("hold"), this::holdTip), root, x, 16, 16, 16);
        place(toggle(root, () -> "push", () -> edit("one"), () -> b("one"), toggleTip("one", () -> b("one"))), root, x += 18, 16, 16, 16);
        place(cycleButton(root, () -> "claims", () -> access(1), () -> access(-1), this::accessTip), root, x += 18, 16, 16, 16);
        place(toggle(root, () -> "area", () -> edit("listed"), () -> b("listed"), toggleTip("listed", () -> b("listed"))), root, x += 18, 16, 16, 16);
        place(iconButton(root, "add", () -> edit("addteam"), () -> List.of(tk.translate("addteam"), tk.translate("addteam.info").withStyle(ChatFormatting.GRAY))),
                root, x += 18, 16, 16, 16);
        place(iconButton(root, "clear", this::closeAll, () -> List.of(tk.translate("closeall"), tk.translate("closeall.info").withStyle(ChatFormatting.GRAY))),
                root, x += 18, 16, 16, 16);
        GuiButton ch = tk.createFlat3DButton(root, this::chanText).setTooltip(this::chanTip)
                .onPress(() -> cycleChannel(1), GuiButton.LEFT_CLICK).onPress(() -> cycleChannel(-1), GuiButton.RIGHT_CLICK);
        place(ch, root, x + 22, 17, W - x - 27 - 30, 14);

        // stats
        GuiRectangle stats = tk.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(() -> List.of(tk.translate("stats"),
                tk.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        place(stats, root, 24, 35, W - 29, 24);
        place(new GuiText(stats, this::powerLine).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true), stats, 3, 3, W - 35, 9);
        place(new GuiText(stats, this::settingsLine).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true), stats, 3, 13, W - 35, 9);

        // one row per spot
        for (int i = 0; i < MAX_ROWS; i++) {
            int row = i, y = ROW_Y + i * ROW_H;
            place(label(root, () -> row < spots() ? Component.literal("#" + (row + 1)) : Component.empty(), Align.LEFT)
                    .setTooltip(() -> List.of(tk.translate("spot", row + 1), tk.translate("spot.info").withStyle(ChatFormatting.GRAY)))
                    .setEnabled(() -> row < spots()), root, 24, y + 3, 16, 9);
            GuiButton pick = tk.createFlat3DButton(root, () -> pointText(row)).setTooltip(() -> pointTip(row))
                    .onPress(() -> cycle(row, 1), GuiButton.LEFT_CLICK).onPress(() -> cycle(row, -1), GuiButton.RIGHT_CLICK);
            pick.setEnabled(() -> row < spots());
            place(pick, root, 42, y, 150, 13);
            place(label(root, () -> stateText(row), Align.LEFT).setTooltip(() -> stateTip(row)).setEnabled(() -> row < spots()), root, 196, y + 3, 64, 9);
            GuiButton go = tk.createFlat3DButton(root, () -> tk.translate(state(row) < 0 ? "open" : "close")).setTooltip(() -> goTip(row))
                    .onPress(() -> openOrClose(row));
            go.setEnabled(() -> row < spots());
            place(go, root, 262, y, 50, 13);
        }

        statusBox(root, 24, H - 28, W - 29, this::summary, this::powerLine);
    }

    // ------------------------------------------------------------------ data

    private List<JsonObject> points() {
        List<JsonObject> out = new ArrayList<>();
        if (s.has("pts")) for (var e : s.getAsJsonArray("pts")) out.add(e.getAsJsonObject());
        return out;
    }

    private JsonObject point(String id) {
        if (id == null || id.isEmpty()) return null;
        for (JsonObject p : points()) if (p.get("id").getAsString().equals(id)) return p;
        return null;
    }

    private int spots() {
        return s.has("spots") ? Math.min(MAX_ROWS, s.getAsJsonArray("spots").size()) : 0;
    }

    private JsonObject spot(int i) {
        return i < spots() ? s.getAsJsonArray("spots").get(i).getAsJsonObject() : new JsonObject();
    }

    private String spotPoint(int i) {
        JsonObject sp = spot(i);
        return sp.has("p") ? sp.get("p").getAsString() : "";
    }

    /** -1 idle, 0 loading, 1 open, 2 closing. */
    private int state(int i) {
        JsonObject sp = spot(i);
        return sp.has("st") ? sp.get("st").getAsInt() : -1;
    }

    // ------------------------------------------------------------------ actions

    private void edit(String action) {
        if (!ready()) return;
        if (!b("edit")) {
            say("no_edit", str("owner"));
            return;
        }
        send(action);
        if (action.equals("addteam")) say(action);
        else say(action + (b(action) ? ".off" : ".on")); // the local copy still has the old value
    }

    private void access(int d) {
        if (!ready()) return;
        if (!b("edit")) {
            say("no_edit", str("owner"));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send("access", m);
        say("access", tk.translate("access." + PedestalLogic.ACCESS_KEYS[Math.floorMod(i("access") + d, 3)]));
    }

    private void closeAll() {
        if (!ready()) return;
        send("closeall");
        say("closeall");
    }

    /** Next / previous point on this spot; shift-click empties it. */
    private void cycle(int row, int d) {
        if (!ready()) return;
        if (!b("edit")) {
            say("no_edit", str("owner"));
            return;
        }
        List<JsonObject> pts = points();
        if (pts.isEmpty()) {
            say("no_points");
            return;
        }
        String now = spotPoint(row), next = "";
        if (!shift()) {
            int at = -1;
            for (int k = 0; k < pts.size(); k++) if (pts.get(k).get("id").getAsString().equals(now)) at = k;
            next = pts.get(Math.floorMod(at + d, pts.size())).get("id").getAsString();
        }
        JsonObject m = new JsonObject();
        m.addProperty("p", next);
        if (b("one")) send("onep", m);
        else {
            m.addProperty("s", row);
            send("spot", m);
        }
        JsonObject p = point(next);
        if (p == null) say("spot_cleared", row + 1);
        else say("spot_set", row + 1, p.get("n").getAsString());
    }

    private void openOrClose(int row) {
        if (!ready()) return;
        if (!b("use")) {
            say("no_use");
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("s", row);
        if (state(row) >= 0) {
            send("close", m);
            say("closing", row + 1);
            return;
        }
        JsonObject p = point(spotPoint(row));
        if (p == null) {
            say("empty_spot");
            return;
        }
        long eta = p.get("eta").getAsLong();
        if (eta != 0) {
            say(eta(eta));
            return;
        }
        send("open", m);
        say("opening", p.get("n").getAsString());
    }

    private void cycleChannel(int d) {
        if (!ready()) return;
        if (!b("edit")) {
            say("no_edit", str("owner"));
            return;
        }
        List<String> ids = new ArrayList<>();
        ids.add("");
        List<String> names = new ArrayList<>();
        names.add(tk.translate("channel.none").getString());
        if (s.has("chans")) for (var e : s.getAsJsonArray("chans")) {
            ids.add(e.getAsJsonObject().get("id").getAsString());
            names.add(e.getAsJsonObject().get("n").getAsString());
        }
        int at = Math.max(0, ids.indexOf(str("ch")));
        int next = Math.floorMod(at + d, ids.size());
        JsonObject m = new JsonObject();
        m.addProperty("v", ids.get(next));
        send("ch", m);
        say("channel", names.get(next));
    }

    @Override
    void onReceive() {
        if (!s.has("err")) return;
        String err = s.get("err").getAsString();
        if (err.startsWith("added_team:")) say("added_team", err.substring(11));
        else say(tk.translate("err." + err).withStyle(good(false)));
    }

    // ------------------------------------------------------------------ text

    private Component pointText(int row) {
        JsonObject p = point(spotPoint(row));
        if (p == null) return tk.translate(spotPoint(row).isEmpty() ? "empty" : "not_shown").withStyle(ChatFormatting.GRAY);
        return Component.literal(p.get("n").getAsString());
    }

    private List<Component> pointTip(int row) {
        List<Component> tip = new ArrayList<>();
        tip.add(tk.translate(b("one") ? "one_point" : "spot", row + 1).withStyle(ChatFormatting.GOLD));
        JsonObject p = point(spotPoint(row));
        if (p != null) {
            tip.add(Component.literal(p.get("n").getAsString()).withStyle(value()));
            tip.add(tk.translate("where", p.get("px").getAsInt(), p.get("py").getAsInt(), p.get("pz").getAsInt(), p.get("d").getAsString()).withStyle(ChatFormatting.GRAY));
            tip.add(tk.translate("cost", PedestalLogic.num(p.get("c").getAsLong())).withStyle(ChatFormatting.GRAY));
            tip.add(eta(p.get("eta").getAsLong()));
            if (p.get("ped").getAsBoolean()) tip.add(tk.translate("two_way").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tip.add(tk.translate("pick.info", i("np"), Math.min(100, i("np"))).withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component eta(long sec) {
        if (sec == 0) return tk.translate("eta.now").withStyle(good(true));
        if (sec < 0) return tk.translate("eta.never").withStyle(good(false));
        return tk.translate("eta.wait", sec).withStyle(ChatFormatting.YELLOW);
    }

    private Component stateText(int row) {
        JsonObject sp = spot(row);
        int st = state(row);
        if (st < 0) return tk.translate("state.idle");
        if (sp.has("ret") && sp.get("ret").getAsBoolean()) return tk.translate("state.return").withStyle(ChatFormatting.LIGHT_PURPLE);
        if (st == PedestalTile.LOADING) return tk.translate("state.loading").withStyle(ChatFormatting.YELLOW);
        if (st == PedestalTile.CLOSING) return tk.translate("state.closing");
        if (sp.has("warn") && sp.get("warn").getAsBoolean()) return tk.translate("state.low").withStyle(good(false));
        int left = sp.has("left") ? sp.get("left").getAsInt() : 0;
        return left < 0 ? tk.translate("state.held").withStyle(good(true)) : tk.translate("state.open", left).withStyle(good(true));
    }

    private List<Component> stateTip(int row) {
        return List.of(tk.translate("state"), stateText(row), tk.translate("state.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> goTip(int row) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate(state(row) < 0 ? "open" : "close"),
                tk.translate(state(row) < 0 ? "open.info" : "close.info").withStyle(ChatFormatting.GRAY)));
        JsonObject p = point(spotPoint(row));
        if (p != null && state(row) < 0) tip.add(eta(p.get("eta").getAsLong()));
        return tip;
    }

    private List<Component> holdTip() {
        return List.of(tk.translate("toggle.hold"), onOff(b("hold")),
                tk.translate("toggle.hold.info", PedestalLogic.num(l("holdcost"))).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> accessTip() {
        return List.of(tk.translate("toggle.access"), tk.translate("access." + PedestalLogic.ACCESS_KEYS[Math.floorMod(i("access"), 3)]).withStyle(ChatFormatting.GOLD),
                tk.translate("toggle.access.info").withStyle(ChatFormatting.GRAY));
    }

    private Component chanText() {
        String n = str("chn");
        return n.isEmpty() ? tk.translate("channel.none") : Component.literal(n);
    }

    private List<Component> chanTip() {
        return List.of(tk.translate("channel.title"), chanText().copy().withStyle(value()),
                tk.translate("channel.info").withStyle(ChatFormatting.GRAY));
    }

    private Component powerLine() {
        return tk.translate("power", FieldLogic.shortNumber(l("e")), FieldLogic.shortNumber(l("m")), FieldLogic.shortNumber(l("in")), i("links"))
                .withStyle(value());
    }

    private Component settingsLine() {
        MutableComponent c = tk.translate("access." + PedestalLogic.ACCESS_KEYS[Math.floorMod(i("access"), 3)]).copy();
        if (b("hold")) c.append(" · ").append(tk.translate("toggle.hold"));
        if (b("one")) c.append(" · ").append(tk.translate("toggle.one"));
        if (b("listed")) c.append(" · ").append(tk.translate("toggle.listed"));
        if (b("cap")) c.append(" · ").append(tk.translate("capacitor"));
        return c.append(" · ").append(tk.translate("points", i("np")));
    }

    private Component summary() {
        if (!b("use")) return tk.translate("locked", str("owner")).withStyle(good(false));
        if (i("np") == 0) return tk.translate("sum.no_points");
        boolean open = false, loading = false;
        for (int k = 0; k < spots(); k++) {
            open |= state(k) == PedestalTile.OPEN;
            loading |= state(k) == PedestalTile.LOADING;
        }
        if (open) return tk.translate("sum.open").withStyle(good(true));
        if (loading) return tk.translate("sum.loading").withStyle(ChatFormatting.YELLOW);
        // low power: when the cheapest point on a spot can't be paid yet, say when it can
        long best = Long.MAX_VALUE;
        for (int k = 0; k < spots(); k++) {
            JsonObject p = point(spotPoint(k));
            if (p == null) continue;
            long eta = p.get("eta").getAsLong();
            best = Math.min(best, eta < 0 ? Long.MAX_VALUE - 1 : eta);
        }
        if (best == Long.MAX_VALUE - 1) return eta(-1);
        if (best > 0 && best < Long.MAX_VALUE) return eta(best);
        return tk.translate("sum.idle");
    }

    @Override
    List<Component> infoTip() {
        return List.of(title(),
                Component.translatable("tooltip.draconicascension.dislocator_pedestal.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.add").withStyle(ChatFormatting.GRAY),
                tk.translate("info.power").withStyle(ChatFormatting.GRAY),
                tk.translate("info.test").withStyle(ChatFormatting.DARK_GRAY));
    }
}
