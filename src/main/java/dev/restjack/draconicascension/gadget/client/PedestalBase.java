package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.client.RadialWheel;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import dev.restjack.draconicascension.pedestal.WheelGeo;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * What the pedestal's full screen ({@link PedestalView}) and its wheel ({@link PedestalWheelView}) share (job 06): the
 * JSON state from {@code PedestalTile.screenState}, the spot ("slot") and point helpers, the open / close / Back /
 * Locate actions with their status messages, keys 1-0, and the wheel model that both the wheel and the Portals page's
 * small ring use.
 * <p>
 * Words: a <b>slot</b> is one of the tier's portal spots and the point on it ({@code slots} in the JSON, also in One
 * portal mode); a <b>spot</b> is a physical portal place now ({@code spots}: one in One portal mode).
 */
abstract class PedestalBase extends GadgetView {
    /** Counts actions; the server echoes the last one it saw ("ack"), so a view can wait for the answer to its own click. */
    int seq;
    private int waitFor = -1;

    PedestalBase(BlockPos pos) {
        super(pos, "dislocator_pedestal");
    }

    abstract int viewTab();

    /** #214 (#196): the flat look (style guide 1b) for the screen and the wheel's status box. */
    @Override
    boolean flat() {
        return true;
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.pedestal();
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof PedestalTile;
    }

    /** The view state for the server: which tab, and the Points page's page, sort and search. */
    JsonObject viewState() {
        JsonObject v = new JsonObject();
        v.addProperty("tab", viewTab());
        v.addProperty("n", seq);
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

    // ------------------------------------------------------------------ JSON

    JsonArray arr(String k) {
        return s.has(k) && s.get(k).isJsonArray() ? s.getAsJsonArray(k) : new JsonArray();
    }

    static List<JsonObject> objects(JsonArray a) {
        return PointText.objects(a);
    }

    static String js(JsonObject o, String k) {
        return PointText.js(o, k);
    }

    static long jl(JsonObject o, String k) {
        return PointText.jl(o, k);
    }

    static int ji(JsonObject o, String k) {
        return PointText.ji(o, k);
    }

    static boolean jb(JsonObject o, String k) {
        return PointText.jb(o, k);
    }

    /** The tier's spots (also in One portal mode). */
    int slotCount() {
        return arr("slots").size();
    }

    /** The point on slot i, or null when it is empty. */
    JsonObject slotPoint(int i) {
        JsonArray a = arr("slots");
        if (i < 0 || i >= a.size()) return null;
        JsonObject p = a.get(i).getAsJsonObject();
        return p.has("id") ? p : null;
    }

    int spotCount() {
        return arr("spots").size();
    }

    JsonObject spot(int i) {
        JsonArray a = arr("spots");
        return i >= 0 && i < a.size() ? a.get(i).getAsJsonObject() : new JsonObject();
    }

    /** The physical spot slot i opens on (-1: in One portal mode, the single portal shows another point). */
    int spotOfSlot(int i) {
        if (!b("one")) return i < spotCount() ? i : -1;
        JsonObject p = slotPoint(i);
        return p != null && js(spot(0), "p").equals(js(p, "id")) && ji(spot(0), "st") >= 0 ? 0 : -1;
    }

    /** -1 idle, 0 loading, 1 open, 2 closing (portal state of slot i). */
    int slotState(int i) {
        int sp = spotOfSlot(i);
        if (sp < 0) return -1;
        JsonObject o = spot(sp);
        return o.has("st") ? o.get("st").getAsInt() : -1;
    }

    /** Spot i shows a return portal or a Back portal (not the slot's own point). */
    boolean foreign(int i) {
        int sp = spotOfSlot(i);
        return sp >= 0 && (jb(spot(sp), "ret") || jb(spot(sp), "bk"));
    }

    JsonObject back() {
        return s.has("back") ? s.getAsJsonObject("back") : null;
    }

    ItemStack stack(String id) {
        return PointText.stack(id);
    }

    ItemStack icon(JsonObject p) {
        return PointText.icon(p);
    }

    // ------------------------------------------------------------------ text

    Component eta(long sec) {
        if (sec == 0) return tk.translate("eta.now").withStyle(good(true));
        if (sec < 0) return tk.translate("eta.never").withStyle(good(false));
        return StatusBox.paint(tk.translate("eta.wait", NumberFormat.duration(sec)), StatusState.WAITING);
    }

    /** Short state for a slot's row / the wheel's centre: Ready, ~40 s, Loading, Open 8 s, Held, Closing... */
    Component slotStateText(int i) {
        JsonObject p = slotPoint(i);
        int st = slotState(i);
        int sp = spotOfSlot(i);
        JsonObject o = spot(Math.max(0, sp));
        if (st >= 0 && jb(o, "ret")) return PointText.on(tk.translate("state.return"), ChatFormatting.LIGHT_PURPLE); // #209
        if (st >= 0 && jb(o, "bk")) return PointText.on(tk.translate("state.back"), ChatFormatting.LIGHT_PURPLE);
        if (st == PedestalTile.LOADING) return StatusBox.paint(tk.translate("state.loading"), StatusState.WAITING);
        if (st == PedestalTile.CLOSING) return tk.translate("state.closing");
        if (st == PedestalTile.OPEN) {
            // #243: a state word has its state's icon in front (never colour alone, #102); Low power! = waiting (still open)
            if (jb(o, "warn")) return StatusBox.paint(tk.translate("state.low"), StatusState.WAITING);
            int left = ji(o, "left");
            return StatusBox.paint(left < 0 ? tk.translate("state.held") : tk.translate("state.open", NumberFormat.duration(left)), StatusState.WORKING);
        }
        if (p == null) return PointText.dim(tk.translate("state.empty"));
        return pointReady(p);
    }

    /** Can this point open now: Ready, ~N s, No power, Draconic+. */
    Component pointReady(JsonObject p) {
        // #243: each with its state's icon (never colour alone, #102)
        if (js(p, "why").equals("no_cross_dim")) return StatusBox.paint(tk.translate("state.cross"), StatusState.STOPPED);
        long eta = jl(p, "eta");
        if (eta == 0) return StatusBox.paint(tk.translate("state.ready"), StatusState.WORKING);
        if (eta < 0) return StatusBox.paint(tk.translate("state.no_power"), StatusState.STOPPED);
        return StatusBox.paint(tk.translate("state.wait", NumberFormat.durationShort(eta)), StatusState.WAITING);
    }

    MutableComponent where(JsonObject p) {
        return PointText.where(p);
    }

    /** "Overworld", "Nether", "End", else the dimension id. */
    Component dimName(String dim) {
        return PointText.dimName(dim);
    }

    /** The tooltip of a point (rows, wheel segments, the details box). */
    List<Component> pointTip(JsonObject p, String heading) {
        List<Component> tip = new ArrayList<>();
        if (!heading.isEmpty()) tip.add(Component.literal(heading).withStyle(ChatFormatting.GOLD));
        if (p == null) {
            tip.add(tk.translate("state.empty").withStyle(ChatFormatting.GRAY));
            return tip;
        }
        tip.add(Component.literal((jb(p, "fav") ? "★ " : "") + js(p, "n")).withStyle(value()));
        tip.add(where(p).withStyle(ChatFormatting.GRAY));
        tip.add(tk.translate("far", js(p, "far")).withStyle(ChatFormatting.GRAY));
        tip.add(tk.translate("cost", NumberFormat.full(jl(p, "c"))).withStyle(ChatFormatting.GRAY));
        tip.add(tk.translate("used", PedestalList.ago(jl(p, "u"))).withStyle(ChatFormatting.GRAY));
        if (js(p, "why").equals("no_cross_dim")) tip.add(tk.translate("err.no_cross_dim").withStyle(good(false)));
        else tip.add(eta(jl(p, "eta")));
        if (jb(p, "ped")) tip.add(tk.translate("two_way").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(tk.translate("landing.info").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    /**
     * True once the state has come and the pedestal holds no point at all (#84): the wheel, the Portals page and an
     * empty spot's click then say "Right-click me with a Dislocator to add its points".
     */
    boolean noPoints() {
        return loaded && s.has("np") && i("np") == 0;
    }

    Component powerLine() {
        return tk.translate("power", NumberFormat.shortNum(l("e")), NumberFormat.shortNum(l("m")), NumberFormat.shortNum(l("in")))
                .withStyle(value());
    }

    /** The status box's top line when nothing flashes: the most useful one-line state (#101: {@link PedestalLogic#summary}). */
    Component summary() {
        boolean open = false, loading = false;
        for (int k = 0; k < spotCount(); k++) {
            int st = ji(spot(k), "st");
            open |= spot(k).has("st") && st == PedestalTile.OPEN;
            loading |= spot(k).has("st") && st == PedestalTile.LOADING;
        }
        // low power: when the cheapest point on a spot can't be paid yet, say when it can (improvement 12)
        long best = Long.MAX_VALUE;
        for (int k = 0; k < slotCount(); k++) {
            JsonObject p = slotPoint(k);
            if (p == null || js(p, "why").equals("no_cross_dim")) continue;
            long eta = jl(p, "eta");
            best = Math.min(best, eta < 0 ? Long.MAX_VALUE - 1 : eta);
        }
        if (best == Long.MAX_VALUE - 1) best = -1;
        return StatusBox.text(PedestalLogic.summary(b("use"), str("owner"), i("np"), open, loading, best));
    }

    static String trim(Font font, String text, double w) {
        return PointText.trim(font, text, w);
    }

    static void drawTrim(GuiRender r, String text, double x, double y, double w, int colour) {
        PointText.drawTrim(r, text, x, y, w, colour);
    }

    static void drawTrim(GuiRender r, Component text, double x, double y, double w, int colour) {
        PointText.drawTrim(r, text, x, y, w, colour);
    }

    // ------------------------------------------------------------------ actions

    boolean usable() {
        if (!ready()) return false;
        if (!b("use")) {
            // issue #14: the shared line for the pedestal's scope (Personal names the owner, else the owner's team)
            say(dev.restjack.draconicascension.team.TeamAccess.blocked(dev.restjack.draconicascension.team.TeamRules.Scope.of(i("access")), str("owner")));
            return false;
        }
        return true;
    }

    boolean editable() {
        if (!ready()) return false;
        if (!b("edit")) {
            say(dev.restjack.draconicascension.team.TeamAccess.blocked(str("owner"))); // issue #14: the shared line
            return false;
        }
        return true;
    }

    /** Opens slot i's point (in One portal mode through the single portal), or closes it when it is open. */
    void toggleSlot(int i) {
        if (slotState(i) >= 0 && !foreign(i)) closeSlot(i);
        else openSlot(i);
    }

    void openSlot(int i) {
        if (!usable()) return;
        if (i < 0 || i >= slotCount()) {
            say("no_such_spot", i + 1);
            return;
        }
        JsonObject p = slotPoint(i);
        if (p == null) {
            if (noPoints()) say("sum.no_points"); // #84: an empty pedestal says how points get in
            else say("empty_spot", i + 1);
            return;
        }
        if (js(p, "why").equals("no_cross_dim")) {
            say(tk.translate("err.no_cross_dim").withStyle(good(false)));
            return;
        }
        long eta = jl(p, "eta");
        if (eta != 0) {
            say(eta(eta));
            return;
        }
        JsonObject m = new JsonObject();
        if (b("one")) {
            m.addProperty("p", js(p, "id"));
            send("openp", m);
        } else {
            if (slotState(i) >= 0) {
                say("busy", i + 1);
                return;
            }
            m.addProperty("s", i);
            send("open", m);
        }
        say("opening", js(p, "n"));
        opened();
    }

    void closeSlot(int i) {
        if (!usable()) return;
        int sp = spotOfSlot(i);
        if (sp < 0 || slotState(i) < 0) {
            say("not_open", i + 1);
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("s", sp);
        send("close", m);
        say("closing", i + 1);
    }

    void openBack() {
        if (!usable()) return;
        JsonObject b = back();
        if (b == null) {
            say("no_back");
            return;
        }
        if (js(b, "why").equals("no_cross_dim")) {
            say(tk.translate("err.no_cross_dim").withStyle(good(false)));
            return;
        }
        long eta = jl(b, "eta");
        if (eta != 0) {
            say(eta(eta));
            return;
        }
        send("back");
        say("opening_back");
        opened();
    }

    void openAll() {
        if (!usable()) return;
        send("openall");
        say("opening_all");
        opened();
    }

    void closeAll() {
        if (!usable()) return;
        send("closeall");
        say("closeall");
    }

    /** Shared Locate (#91): the point for 30 s (this dimension only), a line from the pedestal, waypoint in chat; click again to stop. */
    void locate(JsonObject p) {
        if (p == null) {
            say("locate_none");
            return;
        }
        var level = Minecraft.getInstance().level;
        String here = level == null ? "" : level.dimension().identifier().toString();
        if (!js(p, "d").equals(here)) {
            say(tk.translate("msg.locate_dim", where(p)));
            return;
        }
        BlockPos at = new BlockPos(ji(p, "px"), ji(p, "py"), ji(p, "pz"));
        say(LocateButton.click(pos, at, Component.literal(js(p, "n"))));
    }

    /** Is the point {@code p} located now (it must be in this dimension)? */
    boolean located(JsonObject p) {
        var level = Minecraft.getInstance().level;
        return p != null && level != null && js(p, "d").equals(level.dimension().identifier().toString())
                && LocateButton.isOn(new BlockPos(ji(p, "px"), ji(p, "py"), ji(p, "pz")));
    }

    /** The Locate button's tooltip for the point {@code p} (the shared one, plus "this dimension only"). */
    List<Component> locateTip(JsonObject p) {
        return LocateButton.tooltip(located(p), tk.translate("locate.where").withStyle(ChatFormatting.GRAY));
    }

    /** Called after an opening was sent: the wheel waits for the server's answer, then closes. */
    void opened() {
        waitFor = seq;
    }

    /** The server answered the click sent by {@link #opened()}: no error. */
    void openAccepted() {}

    @Override
    void onReceive() {
        boolean answered = waitFor >= 0 && i("ack") >= waitFor;
        if (s.has("err")) {
            String err = s.get("err").getAsString();
            if (err.startsWith("added_team:")) say(dev.restjack.draconicascension.ui.Plural.key("added_team", count(err.substring(11))), err.substring(11));
            else if (err.startsWith("info:")) info(err.substring(5));
            else if (err.startsWith("spot_blocked:")) {
                // job 14: "spot_blocked:<spot>:<x y z>", the first cell in the way
                String[] p = err.split(":", 3);
                say(tk.translate("err.spot_blocked_at", p[1], p.length > 2 ? p[2] : "?").withStyle(good(false)));
            }
            else say(tk.translate("err." + err).withStyle(good(false)));
            if (answered) waitFor = -1;
            return;
        }
        if (answered) {
            waitFor = -1;
            openAccepted();
        }
    }

    /** #254: a count sent as text, for its plural key (0 when it is not a number). */
    private static long count(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** "info:..." answers: good news with numbers. */
    void info(String what) {
        String[] parts = what.split(":", -1);
        switch (parts[0]) {
            case "imported" -> say(dev.restjack.draconicascension.ui.Plural.key("imported", count(parts.length > 1 ? parts[1] : "0")), parts.length > 1 ? parts[1] : "0", parts.length > 2 ? parts[2] : "0");
            case "cap_in" -> say("cap_in", what.length() > 7 ? what.substring(7) : "");
            case "cap_out" -> say("cap_out");
            case "opened_all" -> say(dev.restjack.draconicascension.ui.Plural.key("opened_all", count(parts.length > 1 ? parts[1] : "0")), parts.length > 1 ? parts[1] : "0");
            case "tsync" -> say("tsync", parts.length > 1 ? parts[1] : "0", parts.length > 2 ? parts[2] : "0", parts.length > 3 ? parts[3] : "0");
            default -> say(tk.translate("msg." + parts[0]));
        }
    }

    /** Keys 1-0 open (or close) spots 1-10. */
    boolean numberKey(int key) {
        int slot = key == GLFW.GLFW_KEY_0 ? 9 : key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 ? key - GLFW.GLFW_KEY_1 : -1;
        if (slot < 0) return false;
        if (slot >= slotCount()) {
            say("no_such_spot", slot + 1);
            return true;
        }
        toggleSlot(slot);
        return true;
    }

    // ------------------------------------------------------------------ the wheel's model (also the Portals page's small ring)

    /** Spot segments outside, Back / Manage / Close all inside (when {@code withInner}). */
    class SlotWheel implements RadialWheel.Model {
        static final int BACK = 0, MANAGE = 1, CLOSE_ALL = 2;
        private final boolean withInner;
        private final java.util.function.BiConsumer<Integer, Integer> onSlot;
        private final Runnable onManage, onCentre;

        SlotWheel(boolean withInner, java.util.function.BiConsumer<Integer, Integer> onSlot, Runnable onManage, Runnable onCentre) {
            this.withInner = withInner;
            this.onSlot = onSlot;
            this.onManage = onManage;
            this.onCentre = onCentre;
        }

        @Override
        public int outer() {
            return Math.min(WheelGeo.MAX_OUTER, slotCount());
        }

        @Override
        public int inner() {
            return withInner ? 3 : 0;
        }

        @Override
        public ItemStack icon(int ring, int i) {
            return ring == WheelGeo.OUTER_RING ? PedestalBase.this.icon(slotPoint(i)) : ItemStack.EMPTY;
        }

        @Override
        public com.brandon3055.brandonscore.client.gui.modular.sprite.Material sprite(int ring, int i) {
            if (ring != WheelGeo.INNER_RING) return null;
            return GadgetView.icon(() -> switch (i) {
                case BACK -> UiIcons.BACK.sprite();
                case MANAGE -> "manage";
                default -> UiIcons.CLEAR.sprite();
            }).get();
        }

        @Override
        public String label(int ring, int i) {
            if (ring == WheelGeo.OUTER_RING) {
                JsonObject p = slotPoint(i);
                return p == null ? tk.translate("empty").getString() : js(p, "n"); // #214 audit: an empty wedge says so
            }
            return "";
        }

        @Override
        public int labelColour(int ring, int i) {
            return ring == WheelGeo.OUTER_RING && slotPoint(i) == null ? 0xFFA0A0AC : 0xFFFFFFFF;
        }

        @Override
        public String number(int ring, int i) {
            return ring == WheelGeo.OUTER_RING ? String.valueOf(i + 1) : "";
        }

        @Override
        public boolean filled(int ring, int i) {
            if (ring == WheelGeo.OUTER_RING) return slotPoint(i) != null;
            return i != BACK || back() != null;
        }

        @Override
        public boolean glow(int ring, int i) {
            return ring == WheelGeo.OUTER_RING && slotState(i) >= 0;
        }

        @Override
        public int colour(int ring, int i) {
            if (ring == WheelGeo.INNER_RING) return i == CLOSE_ALL ? 0x803040 : 0x405090;
            JsonObject p = slotPoint(i);
            if (p == null) return 0x303038;
            if (js(p, "why").equals("no_cross_dim") || jl(p, "eta") < 0) return 0x703030;
            if (jl(p, "eta") > 0) return 0x806020;
            return jb(p, "fav") ? 0x9050D0 : 0x6038B0;
        }

        @Override
        public List<Component> tooltip(int ring, int i) {
            if (ring == WheelGeo.CENTRE) return withInner ? List.of(tk.translate("wheel.centre"), tk.translate("wheel.centre.info").withStyle(ChatFormatting.GRAY))
                    : List.of(tk.translate("ring.tip"), tk.translate("ring.tip.info").withStyle(ChatFormatting.GRAY));
            if (ring == WheelGeo.INNER_RING) {
                return switch (i) {
                    case BACK -> backTip();
                    case MANAGE -> List.of(tk.translate("wheel.manage"), tk.translate("wheel.manage.info").withStyle(ChatFormatting.GRAY));
                    default -> List.of(tk.translate("closeall"), tk.translate("closeall.info").withStyle(ChatFormatting.GRAY));
                };
            }
            List<Component> tip = pointTip(slotPoint(i), tk.translate("spot", i + 1).getString());
            tip.add(1, slotStateText(i));
            if (noPoints()) tip.add(2, tk.translate("sum.no_points").withStyle(ChatFormatting.GOLD)); // #84
            if (withInner) tip.add(tk.translate("wheel.seg.info").withStyle(ChatFormatting.DARK_GRAY));
            tip.addAll(hints(KeyHints.of().click(lang + (withInner ? "wheel.seg.open" : "ring.seg.info")).rightClick(KeyHints.LOCATE)));
            return tip;
        }

        @Override
        public void miss(int button) {
            say("wheel_gap");
        }

        @Override
        public void click(int ring, int i, int button) {
            if (ring == WheelGeo.OUTER_RING) onSlot.accept(i, button);
            else if (ring == WheelGeo.INNER_RING) {
                switch (i) {
                    case BACK -> openBack();
                    case MANAGE -> onManage.run();
                    default -> closeAll();
                }
            } else if (withInner) onCentre.run();
            else say("ring_centre");
        }
    }

    List<Component> backTip() {
        JsonObject b = back();
        List<Component> tip = new ArrayList<>();
        tip.add(tk.translate("back"));
        if (b == null) tip.add(tk.translate("back.none").withStyle(ChatFormatting.GRAY));
        else {
            tip.add(where(b).withStyle(value()));
            tip.add(tk.translate("far", js(b, "far")).withStyle(ChatFormatting.GRAY));
            tip.add(tk.translate("cost", NumberFormat.full(jl(b, "c"))).withStyle(ChatFormatting.GRAY));
            if (js(b, "why").equals("no_cross_dim")) tip.add(tk.translate("err.no_cross_dim").withStyle(good(false)));
            else tip.add(eta(jl(b, "eta")));
        }
        tip.add(tk.translate("back.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    MutableComponent tr(String key, Object... args) {
        return tk.translate(key, args);
    }
}
