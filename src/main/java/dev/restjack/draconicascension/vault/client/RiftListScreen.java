package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.compat.JadeLines;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.Plural;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusLine;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.vault.RiftListLayout;
import dev.restjack.draconicascension.vault.RiftListLogic;
import dev.restjack.draconicascension.vault.RiftListLogic.Entry;
import dev.restjack.draconicascension.vault.RiftListLogic.Line;
import dev.restjack.draconicascension.vault.RiftRemote;
import dev.restjack.draconicascension.vault.RiftTabletLogic;
import dev.restjack.draconicascension.vault.TerminalStatus;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.match;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;
import static dev.restjack.draconicascension.vault.RiftListLayout.*;

/**
 * The Vault Tablet's and Vault Terminal's channel list, design A "Compact list" (the owner, 2026-12-05; issue #1; spec
 * {@code docs/mockups/rift-remote-A.html}): a 314 x 231 dark window with a gold (tablet) or blue (terminal) frame; the
 * title and pair count, the charge or power bar with its numbers, the open cost (terminal: its status line, #119) on its own line under it; a search
 * field, a sort menu and a reverse button; All / Public / Team / Personal chips with counts; Pinned / Recent /
 * Channels / Lost sections; rows with a tier stripe, the pin star, the three key colours, name, tier and owner, a fill
 * bar with the slots under it, and the distance or dimension; a footer with the right-click hints. Hover a row for
 * rename and unpair, right-click it for the full menu. Every click answers in a pop-up hint over the list's foot.
 * Everything comes from the server ({@link RiftRemote}); search, sort, filter and sections are {@link RiftListLogic},
 * the places {@link RiftListLayout}.
 */
public final class RiftListScreen implements GuiProvider {
    private static final String K = "screen.draconicascension.rift_list.";

    // #196: the flat look (STYLE-GUIDE 1b) in the player's light or dark theme; accents go through ListColours.on (#209)
    static final int BAD_RAW = 0xFFFF6A5C, OP = 0xFF3FA8E0, LOST_RAW = 0xFFFF9A5C, GOLD_RAW = 0xFFFFCF4A;

    static int txt() {
        return dev.restjack.draconicascension.ui.FlatButton.text(true);
    }

    static int dim() {
        return dev.restjack.draconicascension.ui.ListColours.dim();
    }

    static int bad() {
        return dev.restjack.draconicascension.ui.ListColours.on(BAD_RAW);
    }

    static int lostCol() {
        return dev.restjack.draconicascension.ui.ListColours.on(LOST_RAW);
    }

    static int gold() {
        return dev.restjack.draconicascension.ui.ListColours.on(0xFFE0A800);
    }

    static int rowBg() {
        return dev.restjack.draconicascension.ui.FlatButton.cardFill();
    }

    static int rowHi() {
        return com.brandon3055.brandonscore.BCConfig.darkMode ? 0xFF404352 : 0xFFFAFBFE;
    }

    /** The visibility filter and the sort (the owner, 2026-12-05): kept while the game runs. */
    static String filter = "all", sort = "name";
    static boolean reverse;

    JsonObject state;
    String query = "";
    /** The row being renamed (its channel), the box's text, and where the box sits (relative to the window). */
    String renaming;
    String renameText = "";
    double renameX, renameY, renameW = 100;
    private GuiTextField searchField, renameField;
    /** The last click's answer and when (the pop-up hint shows it for about 2 s). */
    private Component message;
    private long messageAt;

    RiftListScreen(JsonObject state) {
        this.state = state;
    }

    /** The lang prefix of this screen, with the dot. */
    private static final String R = "screen.draconicascension.rift_list.";

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(K + key, args);
    }

    /** A click's answer (style rule: every click shows a message). */
    void say(Component c) {
        message = c;
        messageAt = ScreenClock.millis();
    }

    boolean terminal() {
        return state.has("x");
    }

    /** The terminal's status line: its power, and how far the player is from it (#119). */
    StatusLine terminalStatus() {
        var pl = Minecraft.getInstance().player;
        double d = pl == null || dev.restjack.draconicascension.monitor.client.ScreenExport.running() ? 0 : pl.distanceToSqr(l(state, "x") + 0.5, l(state, "y") + 0.5, l(state, "z") + 0.5);
        return TerminalStatus.of(l(state, "op"), l(state, "use"), d);
    }

    /** Same source as this message (the same tablet, or the same terminal)? */
    boolean sameSource(JsonObject o) {
        if (terminal()) return o.has("x") && o.get("x").getAsInt() == state.get("x").getAsInt() && o.get("y").getAsInt() == state.get("y").getAsInt()
                && o.get("z").getAsInt() == state.get("z").getAsInt();
        return o.has("t") && state.has("t") && o.get("t").getAsString().equals(state.get("t").getAsString());
    }

    void send(String action, String channel, String name) {
        JsonObject o = new JsonObject();
        o.addProperty("a", action);
        if (terminal()) {
            o.addProperty("x", state.get("x").getAsInt());
            o.addProperty("y", state.get("y").getAsInt());
            o.addProperty("z", state.get("z").getAsInt());
        } else o.addProperty("t", state.get("t").getAsString());
        if (channel != null) o.addProperty("c", channel);
        if (name != null) o.addProperty("n", name);
        ClientPacketDistributor.sendToServer(new RiftRemote.Up(o.toString()));
    }

    // ------------------------------------------------------------------ the rows: the server's JSON as list entries

    private static String s(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsString() : "";
    }

    private static long l(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsLong() : 0;
    }

    private static boolean b(JsonObject o, String k) {
        return o.has(k) && o.get(k).getAsBoolean();
    }

    static int tier(JsonObject r) {
        return VaultLogic.tier((int) l(r, "tier"));
    }

    static String keyName(JsonObject r) {
        if (!r.has("c1")) return tr("gone").getString();
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 3; i++) {
            if (i > 1) sb.append(" / ");
            sb.append(Component.translatable("color.minecraft." + VaultLogic.COLOUR_NAMES[(int) l(r, "c" + i)]).getString());
        }
        return sb.toString();
    }

    /** The label (this list's own name), else the channel's name, else its colours. */
    static String label(JsonObject r) {
        String n = s(r, "label");
        if (n.isEmpty()) n = s(r, "name");
        return n.isEmpty() ? keyName(r) : n;
    }

    /** Owner line: the owner (Personal), "Team <name>", or "Public". */
    static String who(JsonObject r) {
        String owner = s(r, "owner");
        return switch (s(r, "scope")) {
            case "team" -> tr("who.team", owner).getString();
            case "public" -> owner.isEmpty() ? tr("who.public").getString() : tr("who.public_owner", owner).getString();
            default -> owner;
        };
    }

    static boolean ok(JsonObject r) {
        return s(r, "why").isEmpty();
    }

    static boolean otherDim(JsonObject r) {
        return !b(r, "lost") && !r.has("dist");
    }

    /** The row's tier word; #215: "Creative" while a Creative Vault is on the channel. */
    static String tierName(JsonObject r) {
        return dev.restjack.draconicascension.ui.CreativeTier.tierName(b(r, "creative"),
                Component.translatable("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[tier(r)])).getString();
    }

    static String scopeName(String scope) {
        return Component.translatable("vault.draconicascension.scope." + scope).getString();
    }

    static Entry<JsonObject> entry(JsonObject r) {
        String search = String.join(" ", label(r), s(r, "name"), keyName(r), tierName(r), who(r), RiftListLogic.dimName(s(r, "dim")), s(r, "scope"),
                b(r, "tank") ? "tank " + tr("tank.word").getString() : "");
        return new Entry<>(r, label(r), search, tier(r), s(r, "scope"), b(r, "lost"), b(r, "fav"), r.has("recent") ? (int) l(r, "recent") : -1,
                otherDim(r), l(r, "dist"), l(r, "used"), l(r, "slots"));
    }

    /** All the rows the server sent: the channels, then the lost ones. */
    List<Entry<JsonObject>> all() {
        List<Entry<JsonObject>> out = new ArrayList<>();
        for (JsonElement e : state.getAsJsonArray("rows")) out.add(entry(e.getAsJsonObject()));
        if (state.has("lost")) for (JsonElement e : state.getAsJsonArray("lost")) out.add(entry(e.getAsJsonObject()));
        return out;
    }

    List<Line<JsonObject>> lines() {
        return RiftListLogic.lines(all(), filter, query, sort, reverse);
    }

    static int height(Line<?> it) {
        return it.heading() ? SECT : ROW + GAP;
    }

    /** The row reopened by a plain right-click: the most recent one. */
    JsonObject last() {
        for (Entry<JsonObject> e : all()) if (e.recent() == 0) return e.ref();
        return null;
    }

    // ------------------------------------------------------------------ text helpers

    /** #11 pick 3: the unit tank amounts show in (0 mB, 1 B, 2 kB); click a tank's amount to change it. */
    static int tankUnit = 1;
    static final String[] UNITS = {"mB", "B", "kB"};

    /** A tank amount in the chosen unit, short ("45.2k mB", "45.2 B", "0.05 kB"). */
    static String fluid(long mb) {
        return switch (tankUnit) {
            case 0 -> NumberFormat.shortNum(mb) + " mB";
            case 2 -> trim(mb / 1_000_000.0) + " kB";
            default -> trim(mb / 1000.0) + " B";
        };
    }

    private static String trim(double d) {
        String t = String.format(java.util.Locale.ROOT, d >= 100 ? "%.0f" : d >= 1 ? "%.1f" : "%.2f", d);
        return t.contains(".") ? t.replaceAll("0+$", "").replaceAll("\\.$", "") : t;
    }

    /** "1 item", "2 items" (count.item / count.items). */
    static String count(long n, String what) {
        return tr("count." + RiftListLogic.plural(n, what), NumberFormat.full(n)).getString();
    }

    /** A text at full size (#177: the list had 3/4-size second lines and hints; text is trimmed now, never scaled). */
    static void text(GuiRender r, String s, double x, double y, int colour) {
        r.drawString(s, x, y, colour, false);
    }

    static int lerp(int a, int b, float t) {
        int ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    // ------------------------------------------------------------------ the window

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return new GuiElement<>(gui);
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initStandardGui(W, H);
        gui.setPauseScreen(false);
        GuiElement<?> root = gui.getRoot();
        Panel p = new Panel(root);
        p.constrain(LEFT, match(root.get(LEFT))).constrain(TOP, match(root.get(TOP))).constrain(WIDTH, match(root.get(WIDTH)))
                .constrain(HEIGHT, match(root.get(HEIGHT)));
        RiftListLayout.Rect sr = search();
        searchField = new GuiTextField(root);
        searchField.constrain(LEFT, relative(root.get(LEFT), sr.x() + 13)).constrain(TOP, relative(root.get(TOP), sr.y() + 3))
                .constrain(WIDTH, literal(sr.w() - 16)).constrain(HEIGHT, literal(9));
        searchField.setMaxLength(48).setSuggestion(() -> query.isEmpty() ? tr("search") : Component.empty()).setSuggestionColour(dev.restjack.draconicascension.ui.FlatButton::hint).setSuggestionShadow(false)
                .setTextColor(RiftListScreen::txt).setShadow(false).setTextState(TextState.create(() -> query, q -> query = q == null ? "" : q));
        renameField = new GuiTextField(root);
        renameField.constrain(LEFT, relative(root.get(LEFT), () -> renameX)).constrain(TOP, relative(root.get(TOP), () -> renameY))
                .constrain(WIDTH, dynamic(() -> renameW)).constrain(HEIGHT, literal(9));
        renameField.setEnabled(() -> renaming != null);
        renameField.setMaxLength(RiftTabletLogic.LABEL_MAX).setTextColor(RiftListScreen::txt).setShadow(false)
                .setTextState(TextState.create(() -> renameText, t -> renameText = t == null ? "" : t))
                .setEnterPressed(this::commitRename);
    }

    void startRename(JsonObject row) {
        renaming = s(row, "c");
        renameText = s(row, "label").isEmpty() ? s(row, "name") : s(row, "label");
        if (renameField != null) {
            renameField.setValue(renameText);
            renameField.setFocus(true);
        }
        say(tr("msg.renaming", label(row)));
    }

    void commitRename() {
        if (renaming == null) return;
        String clean = RiftTabletLogic.cleanLabel(renameText);
        send("rename", renaming, renameText);
        say(clean.isEmpty() ? tr("msg.label_cleared") : tr("msg.label_saved", clean));
        endRename();
    }

    void cancelRename() {
        if (renaming != null) say(tr("msg.rename_cancelled"));
        endRename();
    }

    private void endRename() {
        renaming = null;
        if (renameField != null) renameField.setFocus(false);
    }

    private final class Panel extends VaultPanel {
        private double scroll;
        private boolean sortOpen;
        /** The row whose right-click menu is open, and where. */
        private JsonObject menuRow;
        private double menuX, menuY;
        /** The tank channel whose details are open (#11 picks 3 and 17), or null. */
        private String tankId;
        /** The row armed for unpair (a second click unpairs), and when. */
        private String armed;
        private long armedAt;

        Panel(GuiElement<?> parent) {
            super(parent);
        }

        int acc() {
            return terminal() ? 0xFF3FA8E0 : 0xFFF2B632;
        }

        /** The accent as text or a line: on the panel of either theme (#209). */
        int acc2() {
            return dev.restjack.draconicascension.ui.ListColours.on(terminal() ? 0xFF3FA8E0 : 0xFFE0A800);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            Font font = r.font();
            if (armed != null && ScreenClock.millis() - armedAt > 4000) armed = null;
            // #196: the flat window; the tablet's gold or the terminal's blue as a line along the top
            dev.restjack.draconicascension.ui.FlatButton.panel(r, x, y, w, h);
            r.rect(x + 3, y + 1, w - 6, 2, acc());
            double cx = x + P;

            // line 1: title and the pair count (or "Opens are free")
            Component title = terminal() ? Component.translatable("block.draconicascension.rift_terminal")
                    : Component.translatable("item.draconicascension." + VaultLogic.TIER_NAMES[(int) l(state, "tier")] + "_rift_tablet");
            // the terminal says what it lists (#119): its own dimension, plus lost channels
            String right = terminal() ? tr("this_dim").getString() : tr("paired", l(state, "paired"), l(state, "max")).getString();
            int rw = font.width(right);
            text(r, right, cx + CW - rw, y + TITLE_Y, dim());
            r.drawString(VaultPanel.fit(font, title.getString(), CW - rw - 8), cx, y + TITLE_Y, txt(), false);
            hit(cx, y + TITLE_Y - 1, CW, 10, () -> terminal()
                    ? List.of(title, tr("this_dim.info").withStyle(ChatFormatting.GRAY), tr("free").withStyle(ChatFormatting.GRAY),
                            tr("this_dim.tablet").withStyle(ChatFormatting.GRAY))
                    : List.of(title, Component.literal(right).withStyle(ChatFormatting.GRAY)), null);

            // line 2: the charge or power bar, its numbers to the right; line 3, on its own: the open cost or the drain
            long op = l(state, "op"), cap = Math.max(1, l(state, "cap"));
            String nums = tr("op", NumberFormat.shortNum(op), NumberFormat.shortNum(cap)).getString();
            int nw = font.width(nums);
            double bw = CW - nw - BAR_GAP, f = Math.min(1, op / (double) cap);
            dev.restjack.draconicascension.ui.FlatButton.track(r, cx, y + BAR_Y - 1, bw, BAR_H + 2);
            if (f > 0) r.rect(cx + 1, y + BAR_Y, Math.max(1, (bw - 2) * f), BAR_H, OP);
            text(r, nums, cx + CW - nw, y + BAR_Y - 1, txt());
            // the terminal's line 3 is its status line (#119, #101): the power draw, no power, or the 8-block limit
            StatusLine status = terminal() ? terminalStatus() : null;
            String line2 = status != null ? Component.translatable(status.key(), status.argArray()).getString()
                    : tr("open_cost", NumberFormat.shortNum(l(state, "cost")), l(state, "costx")).getString();
            // #102: the status line starts with the state's icon
            text(r, VaultPanel.fit(font, status != null ? StatusBox.prefixed(line2, status.state()) : line2, CW), cx, y + LINE2_Y,
                    status != null ? 0xFF000000 | status.state().colour(com.brandon3055.brandonscore.BCConfig.darkMode) : dim());
            hit(cx, y + BAR_Y - 2, CW, LINE2_Y - BAR_Y + 9, () -> {
                if (status == null) return List.of(tr("charge", NumberFormat.full(op), NumberFormat.full(cap)),
                        Component.literal(line2).withStyle(ChatFormatting.GRAY));
                return List.of(JadeLines.stored(op, cap).withStyle(ChatFormatting.WHITE), tr("power", NumberFormat.full(op), NumberFormat.full(cap)).withStyle(ChatFormatting.GRAY),
                        Component.translatable(status.state().key()).append(": ").append(line2).withColor(status.state().colour(true)));
            }, null);

            // tools: search, sort menu, reverse
            RiftListLayout.Rect sr = search(), so = RiftListLayout.sort(), di = dir();
            double ty = y + TOOLS_Y;
            box(r, x + sr.x(), ty, sr.w(), TOOLS_H, searchField != null && searchField.isFocused());
            // #569: the controls' glyphs are HD sprites (were the text characters ⌕ ▾ ↑ ↓ ✎ ✕)
            FlatButton.SEARCH.draw(r, x + sr.x() + 3, ty + 3, acc2());
            hit(x + sr.x(), ty, sr.w(), TOOLS_H, () -> List.of(tr("search.info")), b -> {
                if (searchField != null) searchField.setFocus(true);
                say(tr("msg.search"));
            });
            double sx = x + so.x();
            box(r, sx, ty, SORT_W, TOOLS_H, sortOpen || hover(sx, ty, SORT_W, TOOLS_H));
            text(r, VaultPanel.fit(font, tr("sort", tr("sort." + sort)).getString(), SORT_W - 14), sx + 4, ty + 3, txt());
            FlatButton.CARET.draw(r, sx + SORT_W - 10, ty + 3, acc2());
            hit(sx, ty, SORT_W, TOOLS_H, () -> List.of(tr("sort.info")), b -> {
                sortOpen = !sortOpen;
                say(tr(sortOpen ? "msg.sort_open" : "msg.sort_closed"));
            });
            double dx = x + di.x();
            box(r, dx, ty, DIR_W, TOOLS_H, hover(dx, ty, DIR_W, TOOLS_H));
            (reverse ? FlatButton.ARROW_UP : FlatButton.ARROW_DOWN).draw(r, dx + (DIR_W - 8) / 2.0, ty + 3, txt());
            hit(dx, ty, DIR_W, TOOLS_H, () -> List.of(tr(reverse ? "dir.up" : "dir.down")), b -> {
                reverse = !reverse;
                scroll = 0;
                say(sorted());
            });

            // filter chips with counts
            List<Entry<JsonObject>> all = all();
            double fx = cx, fy = y + CHIPS_Y;
            for (String fk : RiftListLogic.FILTERS) {
                int n = RiftListLogic.count(all, fk);
                String lab = chipLabel(fk);
                String num = String.valueOf(n);
                double cw = chipW(font.width(lab), font.width(num));
                boolean on = fk.equals(filter), off = n == 0 && !on, hv = !off && hover(fx, fy, cw, CHIP_H);
                int tc = dev.restjack.draconicascension.ui.FlatButton.face(r, fx, fy, cw, CHIP_H, hv, on, !off); // #196: flat chips, the picked one blue
                r.drawString(lab, fx + 3, fy + 2, tc, false);
                text(r, num, fx + 6 + font.width(lab), fy + 2, tc);
                hit(fx, fy, cw, CHIP_H, () -> List.of(off ? tr("filter.none") : fk.equals("all") ? tr("filter.all.info")
                        : tr("filter.one.info", scopeName(fk))), b -> {
                    if (off) {
                        say(tr("msg.filter_none", lab));
                        return;
                    }
                    filter = fk;
                    scroll = 0;
                    // #269: "Showing 1 Personal channel", a real plural key (#254), the count first
                    say(fk.equals("all") ? tr(Plural.key("msg.filter_all", n), n) : tr(Plural.key("msg.filter_scope", n), n, lab));
                });
                fx += cw + CHIP_GAP;
            }

            drawList(r, cx, y + LIST_Y, font);
            drawToast(r, font, cx, y + LIST_Y + LIST_H - TOAST_H - 2);

            // footer: "RMB reopens <last>" and "Sneak + RMB this list"
            double fy2 = y + FOOT_Y;
            r.rect(cx, fy2, CW, 1, dev.restjack.draconicascension.ui.FlatButton.divider());
            JsonObject last = last();
            String rmb = tr("key.rmb").getString(), sneak = tr("key.sneak").getString();
            double kx = kbd(r, font, rmb, cx, fy2 + 1);
            String re = " " + tr("foot.reopens", last == null ? tr("foot.last").getString() : label(last)).getString();
            text(r, VaultPanel.fit(font, re, (int) (CW / 2 - (kx - cx))), kx, fy2 + 2, dim());
            String tail = " " + tr("foot.list").getString();
            double ex = cx + CW - font.width(tail);
            text(r, tail, ex, fy2 + 2, dim());
            double kw2 = kbdWidth(font, rmb), kw1 = kbdWidth(font, sneak);
            kbd(r, font, rmb, ex - kw2, fy2 + 1);
            text(r, "+", ex - kw2 - KEY_GAP + 1, fy2 + 2, dim());
            kbd(r, font, sneak, ex - kw2 - KEY_GAP - kw1, fy2 + 1);
            hit(cx, fy2 + 1, CW, FOOT_H, () -> {
                List<Component> t = new ArrayList<>(List.of(tr(terminal() ? "foot.info.terminal" : "foot.info.tablet")));
                t.addAll(ScreenKit.hints(KeyHints.of().rightClick(R + (terminal() ? "foot.use.terminal" : "foot.use.tablet"))
                        .sneakRightClick(R + "foot.use.sneak")));
                return t;
            }, null);

            // the sort menu and the row menu draw last, so they sit on top and their hits win
            if (sortOpen) {
                double my0 = ty + TOOLS_H + 1;
                String[] sorts = RiftListLogic.SORTS;
                dev.restjack.draconicascension.ui.FlatButton.panel(r, sx - 1, my0 - 1, SORT_W + 2, sorts.length * 11 + 2);
                for (int i = 0; i < sorts.length; i++) {
                    String k = sorts[i];
                    double iy = my0 + i * 11;
                    if (k.equals(sort)) dev.restjack.draconicascension.ui.FlatButton.rounded(r, sx + 1, iy, SORT_W - 2, 11, dev.restjack.draconicascension.ui.ListColours.picked(), 0);
                    else if (hover(sx, iy, SORT_W, 11)) r.rect(sx + 1, iy, SORT_W - 2, 11, dev.restjack.draconicascension.ui.ListColours.hover());
                    int ic = k.equals(sort) ? dev.restjack.draconicascension.ui.ListColours.pickedText() : txt();
                    text(r, tr("sort." + k).getString(), sx + 4, iy + 2, ic);
                    if (k.equals(sort)) (reverse ? FlatButton.ARROW_UP : FlatButton.ARROW_DOWN).draw(r, sx + SORT_W - 10, iy + 2, ic);
                    hit(sx, iy, SORT_W, 11, () -> List.of(tr("sort.by", tr("sort." + k))), b -> {
                        reverse = RiftListLogic.reverseAfterPick(sort, reverse, k);
                        sort = k;
                        sortOpen = false;
                        scroll = 0;
                        say(sorted());
                    });
                }
            }
            if (menuRow != null) drawMenu(r, font);
            if (tankId != null) drawTank(r, font);
        }

        void cycleUnit() {
            tankUnit = (tankUnit + 1) % UNITS.length;
            say(tr("tank.unit", UNITS[tankUnit]));
        }

        private JsonObject tankRowNow() {
            for (Entry<JsonObject> e : all()) if (s(e.ref(), "c").equals(tankId)) return e.ref();
            return null;
        }

        private static final double TK_X = P, TK_Y = 20, TK_W = CW, TK_H = H - 36;

        /** #11 picks 3 and 17: a tank channel's slots (fluid, bar, amount in the chosen unit) and its last hour. */
        private void drawTank(GuiRender r, Font font) {
            JsonObject row = tankRowNow();
            if (row == null) {
                tankId = null;
                return;
            }
            double x = xMin() + TK_X, y = yMin() + TK_Y, w = TK_W, h = TK_H;
            dev.restjack.draconicascension.ui.FlatButton.panel(r, x - 1, y - 1, w + 2, h + 2);
            hit(x, y, w, h, () -> List.of(), b -> {}); // first, so the panel's own hits win and the rows under it get none
            int t = tier(row);
            text(r, VaultPanel.fit(font, label(row), (int) w - 80), x + 4, y + 3, txt());
            text(r, tierName(row) + " " + tr("tank.word").getString(), x + 4, y + 13, dev.restjack.draconicascension.ui.ListColours.on(RiftListLayout.tierText(t)));
            // unit button and close
            String unit = UNITS[tankUnit];
            double ux = x + w - 34, cx2 = x + w - 12;
            box(r, ux, y + 3, 20, 11, hover(ux, y + 3, 20, 11));
            text(r, unit, ux + 10 - font.width(unit) / 2.0, y + 5, acc2());
            hit(ux, y + 3, 20, 11, () -> {
                List<Component> t2 = new ArrayList<>(List.of(tr("tank.unit", unit)));
                t2.addAll(ScreenKit.hints(KeyHints.of().click(R + "tank.unit.next")));
                return t2;
            }, b -> cycleUnit());
            FlatButton.cross(r, cx2, y + 5, 7, hover(cx2 - 2, y + 3, 11, 11) ? bad() : dim());
            hit(cx2 - 2, y + 3, 11, 11, () -> List.of(tr("tank.close")), b -> {
                tankId = null;
                say(tr("msg.menu_closed"));
            });
            // the slots: two columns when there are more than eight
            com.google.gson.JsonArray fl = row.has("fl") ? row.getAsJsonArray("fl") : new com.google.gson.JsonArray();
            long cap = Math.max(1, l(row, "cap"));
            int n = fl.size(), perCol = n > 8 ? (n + 1) / 2 : n;
            double colW = n > 8 ? (w - 12) / 2 : w - 8, sy = y + 26;
            for (int i = 0; i < n; i++) {
                com.google.gson.JsonArray e = fl.get(i).getAsJsonArray();
                net.minecraft.world.level.material.Fluid f = fluidOf(e.get(0).getAsString());
                long a = e.get(1).getAsLong();
                double rx = x + 4 + (i / perCol) * (colW + 4), ry = sy + (i % perCol) * 11;
                int col = f == net.minecraft.world.level.material.Fluids.EMPTY ? 0xFF505050 : fluidColour(f);
                r.rect(rx, ry + 1, 8, 8, col);
                String name = f == net.minecraft.world.level.material.Fluids.EMPTY ? tr("tank.empty").getString()
                        : net.minecraft.network.chat.Component.translatable(f.getFluidType().getDescriptionId()).getString();
                String amt = fluid(a) + " / " + fluid(cap);
                double barX = rx + 11 + 62, barW = colW - 11 - 62 - font.width(amt) - 4;
                text(r, VaultPanel.fit(font, name, 60), rx + 11, ry + 1, a > 0 ? txt() : dim());
                if (barW > 6) {
                    dev.restjack.draconicascension.ui.FlatButton.track(r, barX, ry + 2, barW, 6);
                    if (a > 0) r.rect(barX + 0.5, ry + 3.5, Math.max(1, (barW - 1) * Math.min(1, a / (double) cap)), 3, col);
                }
                text(r, amt, rx + colW - font.width(amt), ry + 1, dim());
            }
            if (l(row, "xp") > 0) text(r, tr("tank.xp", NumberFormat.full(l(row, "xp"))).getString(), x + 4, sy + perCol * 11 + 1, dim());
            // the last hour, one line per slot (a sample a minute)
            double gx = x + 4, gw = w - 8, gh = 46, gy = y + h - gh - 4;
            dev.restjack.draconicascension.ui.FlatButton.rounded(r, gx, gy, gw, gh, dev.restjack.draconicascension.ui.ListColours.bg(), dev.restjack.draconicascension.ui.ListColours.edge());
            text(r, tr("tank.history").getString(), gx + 3, gy + 2, dev.restjack.draconicascension.ui.ListColours.dim());
            com.google.gson.JsonArray hist = row.has("hist") ? row.getAsJsonArray("hist") : new com.google.gson.JsonArray();
            for (int i = 0; i < hist.size(); i++) {
                com.google.gson.JsonArray hr = hist.get(i).getAsJsonArray();
                net.minecraft.world.level.material.Fluid f = i < n ? fluidOf(fl.get(i).getAsJsonArray().get(0).getAsString())
                        : net.minecraft.world.level.material.Fluids.EMPTY;
                int col = f == net.minecraft.world.level.material.Fluids.EMPTY ? dim() : fluidColour(f);
                double step = (gw - 4) / Math.max(1, hr.size() - 1.0);
                for (int k = 0; k < hr.size(); k++) {
                    int pc = hr.get(k).getAsInt();
                    if (pc <= 0) continue;
                    r.rect(gx + 2 + k * step, gy + gh - 2 - (gh - 4) * pc / 100.0, Math.max(1, step), 1, col);
                }
            }
        }

        private static net.minecraft.world.level.material.Fluid fluidOf(String id) {
            net.minecraft.resources.Identifier rl = id.isEmpty() ? null : net.minecraft.resources.Identifier.tryParse(id);
            return rl == null ? net.minecraft.world.level.material.Fluids.EMPTY
                    : net.minecraft.core.registries.BuiltInRegistries.FLUID.getOptional(rl).orElse(net.minecraft.world.level.material.Fluids.EMPTY);
        }

        private static int fluidColour(net.minecraft.world.level.material.Fluid f) {
            if (f.isSame(net.minecraft.world.level.material.Fluids.LAVA)) return 0xFFFF7A1A;
            return 0xFF000000 | com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank.getColour(f);
        }

        String chipLabel(String fk) {
            return fk.equals("all") ? tr("filter.all").getString() : scopeName(fk);
        }

        Component sorted() {
            return tr(reverse ? "msg.sorted_rev" : "msg.sorted", tr("sort." + sort));
        }

        /** The pop-up hint: the last click's answer for about 2 s, centred over the list's foot. Takes no clicks. */
        private void drawToast(GuiRender r, Font font, double cx, double ty) {
            if (message == null) return;
            long age = ScreenClock.millis() - messageAt;
            if (age > StatusBox.FLASH_MS) return; // #167: the shared time
            String s = VaultPanel.fit(font, message.getString(), CW - 16);
            int tw = font.width(s) + 12;
            int a = StatusBox.fadeAlpha(age);
            double tx = cx + (CW - tw) / 2.0;
            if (a < 30) return;
            dev.restjack.draconicascension.ui.FlatButton.panel(r, tx - 1, ty - 1, tw + 2, TOAST_H + 2);
            r.rect(tx + 1, ty + 2, 2, TOAST_H - 4, acc());
            r.drawString(s, tx + 6, ty + 2, a << 24 | txt() & 0xFFFFFF, false);
        }

        private void drawList(GuiRender r, double cx, double ly, Font font) {
            List<Line<JsonObject>> items = RiftListScreen.this.lines();
            double total = 0;
            for (Line<JsonObject> it : items) total += height(it);
            double maxScroll = Math.max(0, total - LIST_H);
            scroll = Math.max(0, Math.min(scroll, maxScroll));
            double rw = rowW(maxScroll > 0);
            if (items.isEmpty()) {
                Component empty = !all().isEmpty() ? tr("empty") : tr(terminal() ? "empty.terminal" : "empty.tablet");
                VaultPanel.wrap(r, empty, cx + 4, ly + 6, CW - 8, dim(), 4);
                if (renaming != null) endRename();
                return;
            }
            boolean renamingShown = false;
            r.pushScissorRect(cx, ly, CW, LIST_H);   // x, y, width, height (pushScissor takes corners)
            double yy = ly - scroll;
            for (Line<JsonObject> it : items) {
                double ih = height(it);
                if (yy + ih > ly && yy < ly + LIST_H) {
                    if (it.heading()) section(r, it.section(), cx, yy, rw);
                    else renamingShown |= row(r, font, it.entry().ref(), cx, yy, rw, ly);
                }
                yy += ih;
            }
            r.popScissor();
            if (renaming != null && !renamingShown) endRename();
            if (maxScroll > 0) {
                double bh = Math.max(12, LIST_H * LIST_H / total), by = ly + (LIST_H - bh) * scroll / maxScroll;
                dev.restjack.draconicascension.ui.FlatButton.rounded(r, cx + CW - 2, by, 2, bh, dev.restjack.draconicascension.ui.FlatButton.edge(), 0); // 1b: 2 px, no track
                hit(cx + CW - 3, ly, 3, LIST_H, () -> List.of(tr("scroll")), b -> say(tr("scroll")));
            }
        }

        private void section(GuiRender r, RiftListLogic.Section sect, double x, double y, double w) {
            boolean lost = sect == RiftListLogic.Section.LOST;
            int col = lost ? lostCol() : acc2();
            String t = tr("sect." + sect.id).getString().toUpperCase(java.util.Locale.ROOT);
            text(r, t, x + 1, y + 1, col);
            double tw = dev.restjack.draconicascension.ui.UiFont.current().width(t);
            r.rect(x + tw + 4, y + 5, w - tw - 5, 1, (col & 0xFFFFFF) | 0x50000000);
            if (lost) hit(x, y, w, SECT, () -> List.of(tr("sect.lost"), tr("lost.info").withStyle(ChatFormatting.GRAY)), null);
        }

        /** One channel row; true when it is the row being renamed (it placed the rename box). */
        private boolean row(GuiRender r, Font font, JsonObject row, double rx, double ry, double rw, double ly) {
            String ch = s(row, "c");
            int t = tier(row);
            boolean ok = ok(row), lost = b(row, "lost"), pin = b(row, "fav");
            boolean inList = my >= ly && my < ly + LIST_H, hv = inList && hover(rx, ry, rw, ROW) && menuRow == null && !sortOpen;
            boolean tank = b(row, "tank");
            boolean canUnpair = !terminal() && !lost, isArmed = ch.equals(armed);
            RiftListLayout.Cols c = cols((int) rw);
            dev.restjack.draconicascension.ui.FlatButton.rounded(r, rx, ry, rw, ROW, hv ? rowHi() : rowBg(), 0);
            r.rect(rx + 1, ry + 3, 2, ROW - 6, lost ? LOST_RAW : RiftListLayout.tierBar(t));
            if (isArmed) r.borderRect(rx, ry, rw, ROW, 1, 0, bad());
            // star (pin)
            double x0 = rx + STAR_X;
            if (!lost) r.drawString(pin ? "★" : "☆", x0, ry + 6, pin ? gold() : inList && hover(x0 - 1, ry, 10, ROW) ? acc2() : dim(), false);
            // the three key colours, like the vault's inlays
            double kx = rx + KEYS_X;
            if (row.has("c1")) for (int i = 0; i < 3; i++) {
                int col = (int) l(row, "c" + (i + 1));
                int dye = 0xFF000000 | VaultScreen.dyeRgb(col);
                dev.restjack.draconicascension.ui.FlatButton.rounded(r, kx + i * 4, ry + 6, 3, 9, dye, dev.restjack.draconicascension.ui.FlatButton.darker(dye));
            }
            // name, then tier (in its colour) and owner
            double nx = rx + c.nameX(), nameW = c.nameW();
            boolean isRenaming = ch.equals(renaming);
            if (isRenaming) {
                renameX = nx + 1 - xMin();
                renameY = ry + 2 - yMin();
                renameW = nameW - 2;
                dev.restjack.draconicascension.ui.FlatButton.fieldBox(r, nx - 2, ry + 1, nameW + 4, 11, true, false);
            } else r.drawString(VaultPanel.fit(font, label(row), (int) nameW), nx, ry + 2, ok ? txt() : dim(), false);
            // #328: a Tank row says "Tank" in its tier's colour ("Draconic Tank" left the owner 7 wide letters); the
            // tier is in the colour, the stripe, the fill bar and the row tooltip
            String tn = tank ? tr("tank.word").getString() : tierName(row);
            text(r, tn, nx, ry + 11, dev.restjack.draconicascension.ui.ListColours.on(RiftListLayout.tierText(t)));
            text(r, VaultPanel.fit(font, who(row), (int) (nameW - font.width(tn) - 3)), nx + font.width(tn) + 3, ry + 11, dim());
            // fill bar and slots
            double fx = rx + c.fillX();
            long used = l(row, "used"), slots = Math.max(1, l(row, "slots"));
            dev.restjack.draconicascension.ui.FlatButton.track(r, fx, ry + 3, FILL_W, 6);
            double fw = (FILL_W - 2) * Math.min(1, used / (double) slots);
            if (used > 0) fw = Math.max(1.5, fw);
            r.rect(fx + 1, ry + 4, fw, 4, RiftListLayout.tierBar(t));
            String sl = VaultPanel.fit(font, tank ? fluid(used) + " / " + fluid(slots)
                    : tr("slots", NumberFormat.full(used), NumberFormat.full(slots)).getString(), FILL_W);
            text(r, sl, fx + FILL_W - font.width(sl), ry + 11, dim());
            // where it is, or why it won't open
            String where = !ok ? tr("why." + s(row, "why")).getString() : lost ? tr(tank ? "tank.none" : "no_vault").getString()
                    : row.has("dist") ? tr("dist", NumberFormat.full(l(row, "dist"))).getString() : RiftListLogic.dimName(s(row, "dim"));
            where = VaultPanel.fit(font, where, WHERE_W);
            double wx = rx + c.whereX();
            text(r, where, wx + WHERE_W - font.width(where), ry + 6, ok ? dim() : bad());
            // hover actions: rename, unpair
            double ax = rx + c.actsX();
            boolean acts = hv || isArmed;
            if (acts) {
                if (!tank) FlatButton.PENCIL.draw(r, ax, ry + 6, hover(ax, ry, 8, ROW) ? acc2() : dim());
                if (canUnpair) FlatButton.cross(r, ax + 8, ry + 6, 7, isArmed || hover(ax + 8, ry, 8, ROW) ? bad() : dim());
            }
            // dim a row that won't open (out of reach, no access, ...)
            if (!ok) r.rect(rx, ry, rw, ROW, dev.restjack.draconicascension.ui.FlatButton.panelFill() & 0xFFFFFF | 0x70000000);
            // hits: the whole row first, the small controls after (later hits win)
            clipHit(rx, ry, rw, ROW, ly, () -> tip(row), b -> {
                if (b == 1) openMenu(row);
                else if (b == 0) open(row);
            });
            if (!lost) clipHit(x0 - 1, ry, 10, ROW, ly, () -> List.of(tr(pin ? "unpin" : "pin")), b -> pin(row));
            if (tank) clipHit(fx, ry + 10, FILL_W, 10, ly, () -> {
                List<Component> t2 = new ArrayList<>(List.of(tr("tank.unit", UNITS[tankUnit])));
                t2.addAll(ScreenKit.hints(KeyHints.of().click(R + "tank.unit.next")));
                return t2;
            }, b -> cycleUnit());
            if (acts) {
                if (!tank) clipHit(ax, ry, 8, ROW, ly, () -> List.of(tr("rename"), tr("rename.info").withStyle(ChatFormatting.GRAY)), b -> startRename(row));
                if (canUnpair) clipHit(ax + 8, ry, 8, ROW, ly, () -> List.of(tr("unpair.info")), b -> unpair(row));
            }
            return isRenaming;
        }

        /** A hit cut to the list area (a row scrolled half out of view only answers where it shows). */
        private void clipHit(double x, double y, double w, double h, double ly, Supplier<List<Component>> tip, IntConsumer click) {
            double y0 = Math.max(y, ly), y1 = Math.min(y + h, ly + LIST_H);
            if (y1 > y0) hit(x, y0, w, y1 - y0, tip, click);
        }

        private List<Component> tip(JsonObject row) {
            List<Component> l = new ArrayList<>();
            boolean lost = b(row, "lost");
            l.add(Component.literal(label(row)));
            l.add(Component.literal((b(row, "tank") ? tierName(row) + " " + tr("tank.word").getString() : tierName(row)) + " "
                    + scopeName(s(row, "scope")) + ", " + who(row)).withStyle(ChatFormatting.GRAY));
            if (!s(row, "label").isEmpty() && !s(row, "name").isEmpty()) l.add(tr("tip.channel", s(row, "name")).withStyle(ChatFormatting.GRAY));
            if (!label(row).equals(keyName(row))) l.add(tr("tip.keys", keyName(row)).withStyle(ChatFormatting.GRAY));
            long vaults = l(row, "vaults");
            if (b(row, "tank"))
                l.add(tr("tank.tip.fill", count(l(row, "items"), "fluid"), fluid(l(row, "used")), fluid(l(row, "slots")),
                        vaults > 0 ? ", " + count(vaults, "tank") : "").withStyle(ChatFormatting.GRAY));
            else l.add(tr("tip.fill", count(l(row, "items"), "item"), NumberFormat.full(l(row, "used")), NumberFormat.full(l(row, "slots")),
                    vaults > 0 ? ", " + count(vaults, "vault") : "").withStyle(ChatFormatting.GRAY));
            String dim = RiftListLogic.dimName(s(row, "dim"));
            l.add((lost ? tr("tip.where.lost") : row.has("dist") ? tr("tip.where.near", dim, NumberFormat.full(l(row, "dist"))) : Component.literal(dim))
                    .withStyle(ChatFormatting.GRAY));
            if (b(row, "tank")) {
                // a tank has no remote screen: a click shows its details here
            } else if (ok(row)) {
                if (terminal()) l.add(tr("tip.open.terminal", NumberFormat.full(l(state, "use"))).withStyle(ChatFormatting.AQUA));
                else if (b(row, "nexus")) l.add(tr("tip.open.nexus", NumberFormat.full(l(row, "cost"))).withStyle(ChatFormatting.AQUA)); // #12
                else if (otherDim(row)) l.add(tr("tip.open_x", NumberFormat.full(l(row, "cost")), l(state, "costx")).withStyle(ChatFormatting.AQUA));
                else l.add(tr("tip.open", NumberFormat.full(l(row, "cost"))).withStyle(ChatFormatting.AQUA));
            } else l.add(whyLong(row).withStyle(ChatFormatting.RED));
            l.addAll(ScreenKit.hints(KeyHints.of().click(R + (b(row, "tank") ? "tank.tip.open" : "tip.hint")).rightClick(R + "tip.menu")));
            return l;
        }

        MutableComponent whyLong(JsonObject row) {
            String why = s(row, "why");
            return tr(terminal() && why.equals("dimension") ? "why_long.dimension.terminal" : "why_long." + why);
        }

        void open(JsonObject row) {
            if (b(row, "tank")) {
                tankId = s(row, "c");
                menuRow = null;
                sortOpen = false;
                say(tr("msg.tank_details", label(row)));
                return;
            }
            if (!ok(row)) {
                say(whyLong(row).withStyle(ChatFormatting.RED));
                return;
            }
            say(tr("msg.opening", label(row)));
            send("open", s(row, "c"), null);
        }

        void pin(JsonObject row) {
            say(tr(b(row, "fav") ? "msg.unpinned" : "msg.pinned", label(row)));
            send("fav", s(row, "c"), null);
        }

        void unpair(JsonObject row) {
            String ch = s(row, "c");
            if (ch.equals(armed)) {
                armed = null;
                say(tr("msg.unpaired", label(row)));
                send("unpair", ch, null);
                return;
            }
            armed = ch;
            armedAt = ScreenClock.millis();
            say(tr("unpair.arm", label(row)).withStyle(ChatFormatting.YELLOW));
        }

        void openMenu(JsonObject row) {
            menuRow = row;
            menuX = mx;
            menuY = my;
            sortOpen = false;
            say(tr("msg.menu", label(row)));
        }

        private record MenuItem(Component text, boolean enabled, boolean danger, Runnable run) {}

        private List<MenuItem> menuItems(JsonObject row) {
            List<MenuItem> out = new ArrayList<>();
            boolean ok = ok(row), lost = b(row, "lost");
            boolean tank = b(row, "tank");
            Component open = tank ? tr("menu.details") : !ok || terminal() ? tr("menu.open") : tr("menu.open_cost", NumberFormat.shortNum(l(row, "cost")));
            out.add(new MenuItem(open, ok, false, () -> open(row)));
            if (!lost) out.add(new MenuItem(tr(b(row, "fav") ? "unpin" : "pin"), true, false, () -> pin(row)));
            if (!tank) out.add(new MenuItem(tr("rename"), true, false, () -> startRename(row)));
            if (!terminal() && !lost) out.add(new MenuItem(tr("unpair"), true, true, () -> unpair(row)));
            return out;
        }

        /** The menu's box: x, y, width, height. */
        private double[] menuBox(Font font) {
            List<MenuItem> items = menuItems(menuRow);
            double w = 0;
            for (MenuItem it : items) w = Math.max(w, font.width(it.text) + 12);
            double h = items.size() * 11 + 2;
            return new double[]{Math.min(menuX, xMin() + W - w - 2), Math.min(menuY, yMin() + H - h - 2), w, h};
        }

        private void drawMenu(GuiRender r, Font font) {
            List<MenuItem> items = menuItems(menuRow);
            double[] m = menuBox(font);
            double x = m[0], y = m[1], w = m[2];
            dev.restjack.draconicascension.ui.FlatButton.panel(r, x - 1, y - 1, w + 2, m[3] + 2);
            for (int i = 0; i < items.size(); i++) {
                MenuItem it = items.get(i);
                double iy = y + 1 + i * 11;
                if (it.enabled && hover(x, iy, w, 11)) r.rect(x + 1, iy, w - 2, 11, dev.restjack.draconicascension.ui.ListColours.hover());
                r.drawString(it.text, x + 6, iy + 2, !it.enabled ? dev.restjack.draconicascension.ui.FlatButton.text(false) : it.danger ? bad() : txt(), false);
                JsonObject row = menuRow;
                hit(x, iy, w, 11, () -> it.enabled ? List.of(it.text) : List.of(it.text, whyLong(row).withStyle(ChatFormatting.RED)), b -> {
                    if (!it.enabled) {
                        say(whyLong(row).withStyle(ChatFormatting.RED));
                        return;
                    }
                    menuRow = null;
                    it.run.run();
                });
            }
        }

        private void box(GuiRender r, double x, double y, double w, double h, boolean focus) {
            dev.restjack.draconicascension.ui.FlatButton.fieldBox(r, x, y, w, h, focus, false);
        }

        private double kbdWidth(Font font, String k) {
            return keyW(font.width(k));
        }

        /** A key cap; returns its right edge. */
        private double kbd(GuiRender r, Font font, String k, double x, double y) {
            double w = kbdWidth(font, k);
            dev.restjack.draconicascension.ui.FlatButton.rounded(r, x, y, w, 10, dev.restjack.draconicascension.ui.FlatButton.fill(false, false), dev.restjack.draconicascension.ui.FlatButton.edge());
            text(r, k, x + 2, y + 1, txt());
            return x + w;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            if (renaming != null && renameField != null && !renameField.isMouseOver()) commitRename();
            if (tankId != null) {
                double x = xMin() + TK_X, y = yMin() + TK_Y;
                if (!(mouseX >= x && mouseX < x + TK_W && mouseY >= y && mouseY < y + TK_H)) {
                    tankId = null;
                    say(tr("msg.menu_closed"));
                    return true;
                }
            }
            if (menuRow != null) {
                double[] m = menuBox(dev.restjack.draconicascension.ui.UiFont.current());
                if (!(mouseX >= m[0] && mouseX < m[0] + m[2] && mouseY >= m[1] && mouseY < m[1] + m[3])) {
                    menuRow = null;
                    say(tr("msg.menu_closed"));
                    return true;
                }
            }
            if (sortOpen) {
                RiftListLayout.Rect so = RiftListLayout.sort();
                double sx = xMin() + so.x(), by = yMin() + so.y(), my0 = by + TOOLS_H + 1;
                boolean inMenu = mouseX >= sx && mouseX < sx + SORT_W && mouseY >= my0 && mouseY < my0 + RiftListLogic.SORTS.length * 11;
                boolean onButton = mouseX >= sx && mouseX < sx + SORT_W && mouseY >= by && mouseY < by + TOOLS_H;
                if (!inMenu && !onButton) {
                    sortOpen = false;
                    say(tr("msg.sort_closed"));
                    return true;
                }
            }
            if (searchField != null && searchField.isFocused() && !searchField.isMouseOver()) searchField.setFocus(false);
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            scroll -= Math.signum(scrollY) * (ROW + GAP);
            menuRow = null;
            return true;
        }

        @Override
        protected boolean consumesClicks() {
            return true;
        }
    }

    /** The screen; the hotkey (or Esc) closes it, Esc first ends a rename. */
    public static final class Screen extends DaScreen {
        final RiftListScreen list;

        Screen(RiftListScreen list) {
            super(list);
            this.list = list;
        }

        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
            if (list.renaming != null && event.key() == 256) {
                list.cancelRename();
                return true;
            }
            if (RiftRemoteClient.closes(event)) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }

        /** A new list from the server: the same source updates (the window keeps its place), else a new screen. */
        static void receive(JsonObject o) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof Screen s && s.list.sameSource(o)) {
                s.list.state = o;
                return;
            }
            mc.setScreen(new Screen(new RiftListScreen(o)));
        }
    }
}
