package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.TabletPortals;
import dev.restjack.draconicascension.tablet.client.TabletClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.jb;
import static dev.restjack.draconicascension.gadget.client.PointText.jl;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * What the tablet's screen ({@link TabletView}) and its quick wheel ({@link TabletWheelView}) share (job 07): the JSON
 * state from {@code TabletService.state}, sent through the tablet's own packets ({@code TabletNet}, not tied to a
 * block); the status line; and the actions both use: open a point, Back, Recall home, party portal, close. The screen
 * stays open while the tablet is held or worn.
 */
abstract class TabletBase extends GadgetView {
    /** The tablet's UUID ("" until the server says, for a brand-new tablet). */
    String tid;
    /** Counts actions; the server echoes the last one it saw ("ack"). */
    int seq;
    private int waitFor = -1;
    /** The first message asks for an auto-sync (screen or wheel just opened). */
    private boolean first = true;

    TabletBase(String tid) {
        super(BlockPos.ZERO, "dislocator_tablet");
        this.tid = tid == null ? "" : tid;
        JsonObject cached = TabletClient.lastState(this.tid);
        if (cached != null) s = cached; // the wheel draws at once while the reply is on its way
    }

    abstract int viewTab();

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        o.add("open", new JsonArray());
        o.addProperty("autosync", true);
        o.addProperty("confirm", true);
        o.addProperty("pets", true);
        o.addProperty("petsok", true);
        o.addProperty("max", 1);
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return true;
    }

    /** Open while the tablet is still held or worn (not tied to a block). */
    @Override
    boolean stillValid(Minecraft mc) {
        return mc.player != null && !TabletClient.find(mc.player, tid).isEmpty();
    }

    @Override
    void transmit(JsonObject msg) {
        msg.addProperty("tid", tid.isEmpty() ? "worn" : tid);
        TabletClient.send(msg);
    }

    @Override
    boolean accepts(JsonObject msg) {
        if (!msg.has("tid")) return false;
        String t = msg.get("tid").getAsString();
        return tid.isEmpty() || tid.equals(t) || t.equals("worn");
    }

    @Override
    void receive(JsonObject msg) {
        if (!accepts(msg)) return;
        if (jb(msg, "gone")) {
            Minecraft.getInstance().setScreen(null);
            return;
        }
        if (tid.isEmpty()) tid = js(msg, "tid");
        super.receive(msg);
    }

    JsonObject viewState() {
        JsonObject v = new JsonObject();
        v.addProperty("tab", viewTab());
        v.addProperty("n", seq);
        if (first) v.addProperty("first", true);
        first = false;
        return v;
    }

    @Override
    void decorate(JsonObject msg) {
        msg.add("v", viewState());
    }

    @Override
    void send(String action, JsonObject msg) {
        if (!action.equals("get")) seq++;
        super.send(action, msg);
    }

    @Override
    net.minecraft.network.chat.Component title() {
        var mc = Minecraft.getInstance();
        ItemStack st = mc.player == null ? ItemStack.EMPTY : TabletClient.find(mc.player, tid);
        return st.isEmpty() ? tk.translate("title") : st.getHoverName();
    }

    // ------------------------------------------------------------------ JSON

    JsonArray arr(String k) {
        return s.has(k) && s.get(k).isJsonArray() ? s.getAsJsonArray(k) : new JsonArray();
    }

    JsonObject obj(String k) {
        return s.has(k) && s.get(k).isJsonObject() ? s.getAsJsonObject(k) : null;
    }

    int tier() {
        return TabletLogic.tier(i("t"));
    }

    String tierName() {
        return Component.translatable("screen.draconicascension.dislocator_tablet.tier." + TabletLogic.TIER_NAMES[tier()]).getString();
    }

    /** Portals of this player open now. */
    List<JsonObject> open() {
        return PointText.objects(arr("open"));
    }

    /** Points the wheel shows (favourites among the active ones, or all active). */
    List<JsonObject> wheelPoints() {
        return PointText.objects(arr("wheel"));
    }

    /** Ticks of cooldown left, counted down here between replies. */
    long cooldown() {
        long cd = l("cd") - (System.currentTimeMillis() - flashBase) / 50;
        return Math.max(0, cd);
    }

    private long flashBase = System.currentTimeMillis();

    @Override
    void onReceive() {
        flashBase = System.currentTimeMillis();
        TabletClient.remember(tid, s);
        boolean answered = waitFor >= 0 && i("ack") >= waitFor;
        if (s.has("err")) {
            String err = s.get("err").getAsString();
            if (err.startsWith("info:")) info(err.substring(5));
            else say(whyText(err).copy().withStyle(good(false)));
            if (answered) waitFor = -1;
            return;
        }
        if (answered) {
            waitFor = -1;
            openAccepted();
        }
    }

    /** Called after an opening was sent: the wheel closes once the server accepts it. */
    void opened() {
        waitFor = seq;
    }

    void openAccepted() {}

    /** "info:..." answers. */
    void info(String what) {
        String[] parts = what.split(":", -1);
        switch (parts[0]) {
            case "captured" -> captured(parts.length > 1 ? parts[1] : "", parts.length > 2 && parts[2].equals("1"));
            case "synced" -> say("synced", part(parts, 1), part(parts, 2), part(parts, 3));
            case "unlinked" -> say("unlinked");
            case "retake" -> retake(part(parts, 1), parts);
            default -> say(tk.translate("msg." + parts[0]));
        }
    }

    private static String part(String[] parts, int i) {
        return parts.length > i ? parts[i] : "0";
    }

    /** The point whose picture the Capture page shows (the last one captured or retaken here). */
    String lastPicture = "";

    /** The server saved a new point (Capture): job 08 takes its first picture where the player stands. */
    void captured(String id, boolean active) {
        say(active ? "captured.active" : "captured");
        PointPicture.captured(tid, id);
        lastPicture = id;
    }

    /** "Retake picture": the server found the point the player stands at ({@code info:retake:<id>:<x>:<y>:<z>}). */
    private void retake(String id, String[] parts) {
        if (!PointPicture.available()) {
            say(PictureBox.tr("msg.off.config").withStyle(good(false)));
            return;
        }
        if (!PointPicture.shown(tid)) {
            say(PictureBox.tr("msg.off.here").withStyle(good(false)));
            return;
        }
        try {
            PointPicture.retake(tid, id, Integer.parseInt(part(parts, 2)), Integer.parseInt(part(parts, 3)), Integer.parseInt(part(parts, 4)));
        } catch (NumberFormatException e) {
            return;
        }
        lastPicture = id;
        say("retaking");
    }

    // ------------------------------------------------------------------ text

    /** A refusal or error key as text (the same keys the server uses). */
    Component whyText(String why) {
        return switch (why) {
            case "cooldown" -> tk.translate("err.cooldown", NumberFormat.durationTicks(cooldown()));
            case "max_open" -> tk.translate("err.max_open", i("max"));
            default -> tk.translate("err." + why);
        };
    }

    Component chargeText() {
        return Component.literal(NumberFormat.shortNum(l("e")) + " / " + NumberFormat.shortNum(l("m")) + " OP").withStyle(value());
    }

    /** "⟳ ready" or "⟳ 12 s". */
    Component cooldownText() {
        long cd = cooldown();
        return cd <= 0 ? tk.translate("cd.ready").withStyle(good(true)) : tk.translate("cd.wait", NumberFormat.durationTicks(cd)).withStyle(ChatFormatting.YELLOW);
    }

    /** Ready, or why it can't open (a point row, the Back / home object). */
    Component readyText(JsonObject p) {
        String why = js(p, "why");
        if (why.equals("cooldown")) return cooldownText();
        return why.isEmpty() ? tk.translate("state.ready").withStyle(good(true)) : whyText(why).copy().withStyle(good(false));
    }

    /** A point's tooltip: name, where, far, cost (x4 note), used, ready / why, active and home. */
    List<Component> pointTip(JsonObject p, String heading) {
        List<Component> tip = new ArrayList<>();
        if (!heading.isEmpty()) tip.add(Component.literal(heading).withStyle(ChatFormatting.GOLD));
        if (p == null) {
            tip.add(tk.translate("none").withStyle(ChatFormatting.GRAY));
            return tip;
        }
        tip.add(Component.literal((jb(p, "fav") ? "★ " : "") + (jb(p, "home") ? "⌂ " : "") + js(p, "n")).withStyle(value()));
        tip.add(PointText.where(p).withStyle(ChatFormatting.GRAY));
        tip.add(PointText.tr("far", js(p, "far")).withStyle(ChatFormatting.GRAY));
        tip.add(costLine(p).withStyle(ChatFormatting.GRAY));
        if (p.has("u")) tip.add(PointText.tr("used", PedestalList.ago(jl(p, "u"))).withStyle(ChatFormatting.GRAY));
        if (p.has("act")) tip.add(tk.translate(jb(p, "act") ? "active.yes" : "active.no").withStyle(jb(p, "act") ? good(true) : ChatFormatting.GRAY));
        tip.add(readyText(p));
        return tip;
    }

    /** "Cost: 74,000 OP" plus " (x4: other dimension)" when it crosses. */
    MutableComponent costLine(JsonObject p) {
        MutableComponent c = tk.translate("cost", NumberFormat.full(jl(p, "c")));
        Minecraft mc = Minecraft.getInstance();
        String here = mc.level == null ? "" : mc.level.dimension().identifier().toString();
        if (!js(p, "d").equals(here)) c.append(tk.translate("cost.cross", trimNum(s.has("xm") ? s.get("xm").getAsDouble() : 4.0)).withStyle(ChatFormatting.RED));
        return c;
    }

    static String trimNum(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    Component summary() {
        if (!b("enabled") && loaded) return StatusBox.paint(tk.translate("sum.disabled"), StatusState.STOPPED);
        List<JsonObject> open = open();
        for (JsonObject o : open) if (ji(o, "st") == TabletPortals.OPEN) return StatusBox.paint(tk.translate("sum.open", js(o, "n"), NumberFormat.duration(ji(o, "left"))), StatusState.WORKING);
        for (JsonObject o : open) if (ji(o, "st") == TabletPortals.LOADING) return StatusBox.paint(tk.translate("sum.loading", js(o, "n")), StatusState.WAITING);
        if (i("np") == 0) return StatusBox.paint(tk.translate("sum.no_points"), StatusState.WAITING);
        if (i("act") == 0) return StatusBox.paint(tk.translate("sum.no_active"), StatusState.WAITING);
        return StatusBox.paint(tk.translate("sum.idle"), StatusState.WORKING);
    }

    static int ji(JsonObject o, String k) {
        return PointText.ji(o, k);
    }

    Component secondLine() {
        return Component.empty().append(tk.translate("charge.short")).append(" ").append(chargeText()).append(" · ").append(cooldownText());
    }

    // ------------------------------------------------------------------ actions

    /** Can a click do something: loaded, and the server lets tablets open portals. */
    boolean usable() {
        if (!ready()) return false;
        if (!b("enabled")) {
            say(tk.translate("err.disabled").withStyle(good(false)));
            return false;
        }
        return true;
    }

    /** Opens a point (or a party portal to it). The reason shows at once when it can't. */
    void openPoint(JsonObject p, boolean party) {
        if (!usable()) return;
        if (p == null) {
            say("pick_point");
            return;
        }
        String why = js(p, "why");
        if (party && !b("party")) why = "no_party";
        if (!why.isEmpty()) {
            say(whyText(why).copy().withStyle(good(false)));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("p", js(p, "id"));
        send(party ? "party" : "open", m);
        say(party ? "opening.party" : "opening", js(p, "n"));
        opened();
    }

    void openBack() {
        if (!usable()) return;
        JsonObject b = obj("back");
        if (b == null) {
            say("no_back");
            return;
        }
        if (!js(b, "why").isEmpty()) {
            say(whyText(js(b, "why")).copy().withStyle(good(false)));
            return;
        }
        send("back");
        say("opening.back");
        opened();
    }

    void openHome() {
        if (!usable()) return;
        if (!b("recall")) {
            say(whyText("no_recall").copy().withStyle(good(false)));
            return;
        }
        JsonObject r = obj("rec");
        if (r == null) {
            say(whyText("no_home").copy().withStyle(good(false)));
            return;
        }
        if (!js(r, "why").isEmpty()) {
            say(whyText(js(r, "why")).copy().withStyle(good(false)));
            return;
        }
        send("home");
        say("opening.home", js(r, "n"));
        opened();
    }

    void closePortal(JsonObject o) {
        if (!ready()) return;
        JsonObject m = new JsonObject();
        m.addProperty("id", ji(o, "id"));
        send("close", m);
        say("closing", js(o, "n"));
    }

    void closeAll() {
        if (!ready()) return;
        if (open().isEmpty()) {
            say("none_open");
            return;
        }
        send("closeall");
        say("closeall");
    }

    MutableComponent tr(String key, Object... args) {
        return tk.translate(key, args);
    }
}
