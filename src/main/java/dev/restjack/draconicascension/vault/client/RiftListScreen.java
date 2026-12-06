package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.vault.RiftRemote;
import dev.restjack.draconicascension.vault.RiftTabletLogic;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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

/**
 * The Rift Tablet's and Rift Terminal's channel list, design A "Compact list" (Eli, 2026-12-05; spec
 * {@code docs/mockups/rift-remote-A.html}): a 322 x 231 dark window with a gold (tablet) or blue (terminal) frame; the
 * title and pair count, the charge or power bar with its numbers, the open cost under it; a search field, a sort menu
 * and a reverse button; All / Public / Team / Personal chips with counts; Pinned / Recent / Channels / Lost sections;
 * rows with a tier stripe, the pin star, the three key colours, name, tier and owner, a fill bar with the slots under
 * it, and the distance or dimension; a footer with the right-click hints. Hover a row for rename and unpair,
 * right-click it for the full menu. Everything comes from the server ({@link RiftRemote}); search, sort and the filter
 * are done here.
 */
public final class RiftListScreen implements GuiProvider {
    static final int W = 322, H = 231, P = 6, CW = W - 2 * P;
    static final int ROW = 19, GAP = 1, SECT = 11;
    static final int LIST_Y = 65, LIST_H = 149;
    static final int SORT_W = 62, DIR_W = 13;
    static final float SMALL = 0.75F;
    private static final String K = "screen.draconicascension.rift_list.";

    // the dark Draconic skin (docs/mockups/rift-remote-common.css)
    static final int BG2 = 0xFF262934, BG = 0xFF1D1F26, EDGE = 0xFF0D0E12, TXT = 0xFFE9E9EE, DIM = 0xFF9AA0B0;
    static final int ROW_BG = 0x0AFFFFFF, ROW_HI = 0x1AFFFFFF, BAD = 0xFFFF6A5C, OP = 0xFF3FA8E0, LOST = 0xFFFF9A5C, GOLD = 0xFFFFCF4A;
    static final int[] TC = {0xFF8D84A6, 0xFF9B59FF, 0xFFF2B632, 0xFFE0303A}, TC2 = {0xFFC4BCDC, 0xFFC9A2FF, 0xFFFFE08A, 0xFFFF7A5C};

    /** The visibility filter (Eli, 2026-12-05): all, public, team or personal; kept while the game runs, as the sort. */
    static final String[] FILTERS = {"all", "public", "team", "personal"};
    static final String[] SORTS = {"name", "tier", "dist", "fill"};
    static String filter = "all", sort = "name";
    static boolean reverse;

    JsonObject state;
    String query = "";
    /** The row being renamed (its channel), the box's text, and where the box sits (relative to the window). */
    String renaming;
    String renameText = "";
    double renameX, renameY, renameW = 100;
    private GuiTextField searchField, renameField;

    RiftListScreen(JsonObject state) {
        this.state = state;
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(K + key, args);
    }

    boolean terminal() {
        return state.has("x");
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

    // ------------------------------------------------------------------ the rows: data, search, sort, sections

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

    static String tierName(JsonObject r) {
        return Component.translatable("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[tier(r)]).getString();
    }

    /** All the rows the server sent: the channels, then the lost ones. */
    List<JsonObject> all() {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : state.getAsJsonArray("rows")) out.add(e.getAsJsonObject());
        if (state.has("lost")) for (JsonElement e : state.getAsJsonArray("lost")) out.add(e.getAsJsonObject());
        return out;
    }

    int count(String f) {
        int n = 0;
        for (JsonObject r : all()) if (RiftTabletLogic.shows(f, s(r, "scope"))) n++;
        return n;
    }

    boolean matches(JsonObject r) {
        if (!RiftTabletLogic.shows(filter, s(r, "scope"))) return false;
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        String hay = String.join(" ", label(r), s(r, "name"), keyName(r), tierName(r), who(r), dimName(s(r, "dim")), s(r, "scope"));
        return hay.toLowerCase(Locale.ROOT).contains(q);
    }

    static Comparator<JsonObject> order() {
        Comparator<JsonObject> byName = Comparator.comparing(r -> label(r).toLowerCase(Locale.ROOT));
        Comparator<JsonObject> c = switch (sort) {
            case "tier" -> Comparator.<JsonObject>comparingInt(r -> -tier(r)).thenComparing(byName);
            case "dist" -> Comparator.<JsonObject>comparingInt(r -> b(r, "lost") ? 1 : 0).thenComparingInt(r -> otherDim(r) ? 1 : 0)
                    .thenComparingLong(r -> l(r, "dist")).thenComparing(byName);
            case "fill" -> Comparator.<JsonObject>comparingDouble(r -> -l(r, "used") / (double) Math.max(1, l(r, "slots"))).thenComparing(byName);
            default -> byName;
        };
        return reverse ? c.reversed() : c;
    }

    /** One drawn line of the list: a section heading (row null) or a channel row. */
    record Item(String section, JsonObject row) {}

    /** Pinned, Recent (not pinned, newest first), Channels, Lost: only the sections with rows. */
    List<Item> items() {
        List<JsonObject> rows = new ArrayList<>();
        for (JsonObject r : all()) if (matches(r)) rows.add(r);
        rows.sort(order());
        List<JsonObject> pinned = new ArrayList<>(), recent = new ArrayList<>(), rest = new ArrayList<>(), lost = new ArrayList<>();
        for (JsonObject r : rows) {
            if (b(r, "lost")) lost.add(r);
            else if (b(r, "fav")) pinned.add(r);
            else if (r.has("recent")) recent.add(r);
            else rest.add(r);
        }
        recent.sort(Comparator.comparingLong(r -> l(r, "recent")));
        List<Item> out = new ArrayList<>();
        add(out, "pinned", pinned);
        add(out, "recent", recent);
        add(out, "channels", rest);
        add(out, "lost", lost);
        return out;
    }

    private static void add(List<Item> out, String section, List<JsonObject> rows) {
        if (rows.isEmpty()) return;
        out.add(new Item(section, null));
        for (JsonObject r : rows) out.add(new Item(section, r));
    }

    static int height(Item it) {
        return it.row == null ? SECT : ROW + GAP;
    }

    /** The row reopened by a plain right-click: the most recent one. */
    JsonObject last() {
        for (JsonObject r : all()) if (r.has("recent") && l(r, "recent") == 0) return r;
        return null;
    }

    // ------------------------------------------------------------------ text helpers

    /** "minecraft:the_nether" to "The Nether": the path, words capitalised. */
    static String dimName(String d) {
        String path = d.contains(":") ? d.substring(d.indexOf(':') + 1) : d;
        StringBuilder b = new StringBuilder();
        for (String w : path.split("[_/]")) {
            if (w.isEmpty()) continue;
            if (!b.isEmpty()) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    /** 128,000,000 to 128M; 18,400,000 to 18.4M; 20,000 to 20k. */
    static String shortNum(long v) {
        if (v >= 1_000_000_000L) return trim(v / 1e9) + "G";
        if (v >= 1_000_000L) return trim(v / 1e6) + "M";
        if (v >= 10_000L) return Math.round(v / 1e3) + "k";
        return VaultLogic.num(v);
    }

    private static String trim(double d) {
        String s = String.format(Locale.ROOT, d >= 10 ? "%.0f" : "%.1f", d);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    /** "1 item", "2 items" (count.item / count.items). */
    static String count(long n, String what) {
        return tr("count." + what + (n == 1 ? "" : "s"), VaultLogic.num(n)).getString();
    }

    static void small(GuiRender r, String s, double x, double y, int colour) {
        r.pose().pushPose();
        r.pose().translate((float) x, (float) y, 0);
        r.pose().scale(SMALL, SMALL, 1F);
        r.drawString(s, 0, 0, colour, false);
        r.pose().popPose();
    }

    static int smallWidth(Font f, String s) {
        return (int) Math.ceil(f.width(s) * SMALL);
    }

    static String fitSmall(Font f, String s, int w) {
        return VaultPanel.fit(f, s, (int) (w / SMALL));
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
        searchField = new GuiTextField(root);
        searchField.constrain(LEFT, relative(root.get(LEFT), P + 13)).constrain(TOP, relative(root.get(TOP), 38))
                .constrain(WIDTH, literal(CW - SORT_W - DIR_W - 4 - 16)).constrain(HEIGHT, literal(9));
        searchField.setMaxLength(48).setSuggestion(() -> query.isEmpty() ? tr("search") : Component.empty()).setSuggestionColour(0xFF6A7080)
                .setTextColor(TXT).setShadow(false).setTextState(TextState.create(() -> query, q -> query = q == null ? "" : q));
        renameField = new GuiTextField(root);
        renameField.constrain(LEFT, relative(root.get(LEFT), () -> renameX)).constrain(TOP, relative(root.get(TOP), () -> renameY))
                .constrain(WIDTH, dynamic(() -> renameW)).constrain(HEIGHT, literal(9));
        renameField.setEnabled(() -> renaming != null);
        renameField.setMaxLength(RiftTabletLogic.LABEL_MAX).setTextColor(TXT).setShadow(false)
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
    }

    void commitRename() {
        if (renaming == null) return;
        send("rename", renaming, renameText);
        cancelRename();
    }

    void cancelRename() {
        renaming = null;
        if (renameField != null) renameField.setFocus(false);
    }

    private final class Panel extends VaultPanel {
        private double scroll;
        private boolean sortOpen;
        /** The row whose right-click menu is open, and where. */
        private JsonObject menuRow;
        private double menuX, menuY;
        /** The row armed for unpair (a second click unpairs), and when. */
        private String armed;
        private long armedAt;

        Panel(GuiElement<?> parent) {
            super(parent);
        }

        int acc() {
            return terminal() ? 0xFF3FA8E0 : 0xFFF2B632;
        }

        int acc2() {
            return terminal() ? 0xFF9FDCFF : 0xFFFFE08A;
        }

        double sortX() {
            return xMin() + P + CW - SORT_W - DIR_W - 2;
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            Font font = r.font();
            if (armed != null && System.currentTimeMillis() - armedAt > 4000) armed = null;
            // frame: a soft glow, the accent line, the dark edge, then the body (top to bottom gradient in bands)
            r.rect(x - 2, y - 2, w + 4, h + 4, (acc() & 0xFFFFFF) | 0x30000000);
            r.rect(x - 1, y - 1, w + 2, h + 2, acc());
            r.rect(x, y, w, h, EDGE);
            for (int i = 0; i < 8; i++) {
                double by = y + 1 + (h - 2) * i / 8.0, bh = (h - 2) / 8.0 + 0.5;
                r.rect(x + 1, by, w - 2, bh, lerp(BG2, BG, i / 7F));
            }
            double cx = x + P;

            // line 1: title and the pair count (or "Opens are free")
            Component title = terminal() ? Component.translatable("block.draconicascension.rift_terminal")
                    : Component.translatable("item.draconicascension." + VaultLogic.TIER_NAMES[(int) l(state, "tier")] + "_rift_tablet");
            String right = terminal() ? tr("free").getString() : tr("paired", l(state, "paired"), l(state, "max")).getString();
            int rw = smallWidth(font, right);
            small(r, right, cx + CW - rw, y + 7, DIM);
            r.drawString(VaultPanel.fit(font, title.getString(), CW - rw - 8), cx, y + 5, TXT, false);
            hit(cx, y + 4, CW, 10, () -> List.of(title, Component.literal(right).withStyle(ChatFormatting.GRAY)), null);

            // line 2: the charge or power bar, its numbers to the right; line 3: the open cost or the drain
            long op = l(state, "op"), cap = Math.max(1, l(state, "cap"));
            String nums = tr("op", shortNum(op), shortNum(cap)).getString();
            int nw = smallWidth(font, nums);
            double bw = CW - nw - 5, f = Math.min(1, op / (double) cap);
            r.rect(cx, y + 17, bw, 4, 0xB0000000);
            r.rect(cx, y + 17, bw * f, 4, OP);
            r.rect(cx, y + 17, bw * f, 1, 0x60FFFFFF);
            small(r, nums, cx + CW - nw, y + 16, TXT);
            String line2 = terminal() ? tr("drain", VaultLogic.num(l(state, "use"))).getString()
                    : tr("open_cost", shortNum(l(state, "cost")), l(state, "costx")).getString();
            small(r, line2, cx, y + 25, DIM);
            Component full = tr(terminal() ? "power" : "charge", VaultLogic.num(op), VaultLogic.num(cap));
            hit(cx, y + 15, CW, 18, () -> List.of(full, Component.literal(line2).withStyle(ChatFormatting.GRAY)), null);

            // tools: search, sort menu, reverse
            double ty = y + 35, sw = CW - SORT_W - DIR_W - 4;
            box(r, cx, ty, sw, 13, searchField != null && searchField.isFocused());
            r.drawString("⌕", cx + 3, ty + 3, acc2(), false);
            hit(cx, ty, sw, 13, () -> List.of(tr("search.info")), b -> {
                if (searchField != null) searchField.setFocus(true);
            });
            double sx = cx + sw + 2;
            box(r, sx, ty, SORT_W, 13, sortOpen || hover(sx, ty, SORT_W, 13));
            small(r, fitSmall(font, tr("sort", tr("sort." + sort)).getString() + " ▾", SORT_W - 6), sx + 4, ty + 4, TXT);
            hit(sx, ty, SORT_W, 13, () -> List.of(tr("sort.info")), b -> sortOpen = !sortOpen);
            double dx = sx + SORT_W + 2;
            box(r, dx, ty, DIR_W, 13, hover(dx, ty, DIR_W, 13));
            r.drawString(reverse ? "↑" : "↓", dx + 4, ty + 3, TXT, false);
            hit(dx, ty, DIR_W, 13, () -> List.of(tr(reverse ? "dir.up" : "dir.down")), b -> {
                reverse = !reverse;
                scroll = 0;
            });

            // filter chips with counts
            double fx = cx, fy = y + 51;
            for (String fk : FILTERS) {
                int n = count(fk);
                String lab = (fk.equals("all") ? tr("filter.all") : Component.translatable("vault.draconicascension.scope." + fk)).getString();
                String num = String.valueOf(n);
                double cw = font.width(lab) + smallWidth(font, num) + 9;
                boolean on = fk.equals(filter), off = n == 0 && !on, hv = !off && hover(fx, fy, cw, 11);
                r.rect(fx, fy, cw, 11, on ? acc() : hv ? 0x40FFFFFF : 0x50000000);
                int tc = on ? 0xFF111111 : off ? 0x60FFFFFF : DIM;
                r.drawString(lab, fx + 3, fy + 2, tc, false);
                small(r, num, fx + 4 + font.width(lab), fy + 1, tc);
                hit(fx, fy, cw, 11, () -> List.of(off ? tr("filter.none") : fk.equals("all") ? tr("filter.all.info")
                        : tr("filter.one.info", Component.translatable("vault.draconicascension.scope." + fk))), off ? null : b -> {
                    filter = fk;
                    scroll = 0;
                });
                fx += cw + 1;
            }

            drawList(r, cx, y + LIST_Y, font);

            // footer: "RMB reopens <last>" and "Sneak + RMB this list"
            double fy2 = y + H - 13;
            r.rect(cx, fy2, CW, 1, 0x18FFFFFF);
            JsonObject last = last();
            String rmb = tr("key.rmb").getString(), sneak = tr("key.sneak").getString();
            double kx = kbd(r, font, rmb, cx, fy2 + 3);
            String re = " " + tr("foot.reopens", last == null ? tr("foot.last").getString() : label(last)).getString();
            small(r, fitSmall(font, re, (int) (CW / 2 - (kx - cx))), kx, fy2 + 4, DIM);
            String tail = " " + tr("foot.list").getString();
            double ex = cx + CW - smallWidth(font, tail);
            small(r, tail, ex, fy2 + 4, DIM);
            double kw2 = kbdWidth(font, rmb), kw1 = kbdWidth(font, sneak);
            kbd(r, font, rmb, ex - kw2, fy2 + 3);
            small(r, "+", ex - kw2 - 5, fy2 + 4, DIM);
            kbd(r, font, sneak, ex - kw2 - 6 - kw1, fy2 + 3);
            hit(cx, fy2 + 1, CW, 11, () -> List.of(tr(terminal() ? "foot.info.terminal" : "foot.info.tablet")), null);

            // the sort menu and the row menu draw last, so they sit on top and their hits win
            if (sortOpen) {
                double my0 = ty + 14;
                r.rect(sx - 1, my0 - 1, SORT_W + 2, SORTS.length * 11 + 2, acc());
                for (int i = 0; i < SORTS.length; i++) {
                    String k = SORTS[i];
                    double iy = my0 + i * 11;
                    r.rect(sx, iy, SORT_W, 11, hover(sx, iy, SORT_W, 11) ? 0xFF3A3E4C : 0xFF16171C);
                    small(r, tr("sort." + k).getString(), sx + 4, iy + 3, k.equals(sort) ? acc2() : TXT);
                    hit(sx, iy, SORT_W, 11, () -> List.of(tr("sort.by", tr("sort." + k))), b -> {
                        if (sort.equals(k)) reverse = !reverse;
                        else {
                            sort = k;
                            reverse = false;
                        }
                        sortOpen = false;
                        scroll = 0;
                    });
                }
            }
            if (menuRow != null) drawMenu(r, font);
        }

        private void drawList(GuiRender r, double cx, double ly, Font font) {
            List<Item> items = items();
            double total = 0;
            for (Item it : items) total += height(it);
            double maxScroll = Math.max(0, total - LIST_H);
            scroll = Math.max(0, Math.min(scroll, maxScroll));
            double rw = CW - (maxScroll > 0 ? 5 : 0);
            if (items.isEmpty()) {
                Component empty = !all().isEmpty() ? tr("empty") : tr(terminal() ? "empty.terminal" : "empty.tablet");
                VaultPanel.wrap(r, empty, cx + 4, ly + 6, CW - 8, DIM, 4);
                if (renaming != null) cancelRename();
                return;
            }
            boolean renamingShown = false;
            r.pushScissor(cx, ly, CW, LIST_H);
            double yy = ly - scroll;
            for (Item it : items) {
                double ih = height(it);
                if (yy + ih > ly && yy < ly + LIST_H) {
                    if (it.row == null) section(r, it.section, cx, yy, rw);
                    else renamingShown |= row(r, font, it.row, cx, yy, rw, ly);
                }
                yy += ih;
            }
            r.popScissor();
            if (renaming != null && !renamingShown) cancelRename();
            if (maxScroll > 0) {
                double bh = Math.max(12, LIST_H * LIST_H / total), by = ly + (LIST_H - bh) * scroll / maxScroll;
                r.rect(cx + CW - 3, ly, 3, LIST_H, 0x40000000);
                r.rect(cx + CW - 3, by, 3, bh, acc());
                hit(cx + CW - 3, ly, 3, LIST_H, () -> List.of(tr("scroll")), null);
            }
        }

        private void section(GuiRender r, String sect, double x, double y, double w) {
            int col = sect.equals("lost") ? LOST : acc2();
            String t = tr("sect." + sect).getString().toUpperCase(Locale.ROOT);
            small(r, t, x + 1, y + 3, col);
            double tw = smallWidth(Minecraft.getInstance().font, t);
            r.rect(x + tw + 4, y + 5, w - tw - 5, 1, (col & 0xFFFFFF) | 0x50000000);
            if (sect.equals("lost")) hit(x, y, w, SECT, () -> List.of(tr("sect.lost"), tr("lost.info").withStyle(ChatFormatting.GRAY)), null);
        }

        /** One channel row; true when it is the row being renamed (it placed the rename box). */
        private boolean row(GuiRender r, Font font, JsonObject row, double rx, double ry, double rw, double ly) {
            String ch = s(row, "c");
            int t = tier(row);
            boolean ok = ok(row), lost = b(row, "lost"), pin = b(row, "fav");
            boolean inList = my >= ly && my < ly + LIST_H, hv = inList && hover(rx, ry, rw, ROW) && menuRow == null && !sortOpen;
            boolean canUnpair = !terminal() && !lost, isArmed = ch.equals(armed);
            r.rect(rx, ry, rw, ROW, hv ? ROW_HI : lost ? 0x0DFF9A5C : ROW_BG);
            r.rect(rx, ry, 2, ROW, lost ? LOST : TC[t]);
            if (isArmed) {
                r.rect(rx, ry, rw, 1, BAD);
                r.rect(rx, ry + ROW - 1, rw, 1, BAD);
                r.rect(rx + rw - 1, ry, 1, ROW, BAD);
            }
            // star (pin)
            double x0 = rx + 4;
            if (!lost) r.drawString(pin ? "★" : "☆", x0, ry + 6, pin ? GOLD : inList && hover(x0 - 1, ry, 10, ROW) ? acc2() : DIM, false);
            // the three key colours, like the vault's inlays
            double kx = rx + 14;
            if (row.has("c1")) for (int i = 0; i < 3; i++) {
                int c = (int) l(row, "c" + (i + 1));
                r.rect(kx + i * 4, ry + 5, 3, 9, 0xAA000000);
                r.rect(kx + i * 4 + 0.5, ry + 5.5, 2, 8, 0xFF000000 | VaultScreen.dyeRgb(c));
            }
            // name, then tier (in its colour) and owner
            double nx = rx + 28, fillW = 58, whereW = 40, actsW = 16;
            double nameW = rw - (nx - rx) - fillW - whereW - actsW - 8;
            boolean isRenaming = ch.equals(renaming);
            if (isRenaming) {
                renameX = nx + 1 - xMin();
                renameY = ry + 2 - yMin();
                renameW = nameW - 2;
                r.rect(nx - 1, ry + 1, nameW + 2, 10, 0xE0000000);
                r.rect(nx - 1, ry + 10, nameW + 2, 1, acc2());
            } else r.drawString(VaultPanel.fit(font, label(row), (int) nameW), nx, ry + 2, ok ? TXT : DIM, false);
            String tn = tierName(row);
            small(r, tn, nx, ry + 12, TC2[t]);
            small(r, fitSmall(font, who(row), (int) (nameW - smallWidth(font, tn) - 3)), nx + smallWidth(font, tn) + 3, ry + 12, DIM);
            // fill bar and slots
            double fx = nx + nameW + 4;
            long used = l(row, "used"), slots = Math.max(1, l(row, "slots"));
            r.rect(fx, ry + 4, fillW, 4, 0x90000000);
            double fw = (fillW - 2) * Math.min(1, used / (double) slots);
            if (used > 0) fw = Math.max(1.5, fw);
            r.rect(fx + 1, ry + 5, fw, 2, used >= slots ? TC2[t] : TC[t]);
            String sl = fitSmall(font, tr("slots", VaultLogic.num(used), VaultLogic.num(slots)).getString(), (int) fillW);
            small(r, sl, fx + fillW - smallWidth(font, sl), ry + 11, DIM);
            // where it is, or why it won't open
            String where = !ok ? tr("why." + s(row, "why")).getString() : lost ? tr("no_vault").getString()
                    : row.has("dist") ? tr("dist", VaultLogic.num(l(row, "dist"))).getString() : dimName(s(row, "dim"));
            where = fitSmall(font, where, (int) whereW);
            double wx = fx + fillW + 4;
            small(r, where, wx + whereW - smallWidth(font, where), ry + 7, ok ? DIM : BAD);
            // hover actions: rename, unpair
            double ax = rx + rw - actsW - 1;
            boolean acts = hv || isArmed;
            if (acts) {
                r.drawString("✎", ax, ry + 6, hover(ax, ry, 8, ROW) ? acc2() : DIM, false);
                if (canUnpair) r.drawString("✕", ax + 8, ry + 6, isArmed || hover(ax + 8, ry, 8, ROW) ? BAD : DIM, false);
            }
            // dim a row that won't open (out of reach, no access, ...)
            if (!ok) r.rect(rx, ry, rw, ROW, 0x701D1F26);
            // hits: the whole row first, the small controls after (later hits win)
            clipHit(rx, ry, rw, ROW, ly, () -> tip(row), b -> {
                if (b == 1) openMenu(row);
                else if (b == 0) open(row);
            });
            if (!lost) clipHit(x0 - 1, ry, 10, ROW, ly, () -> List.of(tr(pin ? "unpin" : "pin")), b -> send("fav", ch, null));
            if (acts) {
                clipHit(ax, ry, 8, ROW, ly, () -> List.of(tr("rename"), tr("rename.info").withStyle(ChatFormatting.GRAY)), b -> startRename(row));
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
            String scope = Component.translatable("vault.draconicascension.scope." + s(row, "scope")).getString();
            l.add(Component.literal(tierName(row) + " " + scope + ", " + who(row)).withStyle(ChatFormatting.GRAY));
            if (!s(row, "label").isEmpty() && !s(row, "name").isEmpty()) l.add(tr("tip.channel", s(row, "name")).withStyle(ChatFormatting.GRAY));
            if (!label(row).equals(keyName(row))) l.add(tr("tip.keys", keyName(row)).withStyle(ChatFormatting.GRAY));
            long vaults = l(row, "vaults");
            l.add(tr("tip.fill", count(l(row, "items"), "item"), VaultLogic.num(l(row, "used")), VaultLogic.num(l(row, "slots")),
                    vaults > 0 ? ", " + count(vaults, "vault") : "").withStyle(ChatFormatting.GRAY));
            String dim = dimName(s(row, "dim"));
            l.add((lost ? tr("tip.where.lost") : row.has("dist") ? tr("tip.where.near", dim, VaultLogic.num(l(row, "dist"))) : Component.literal(dim))
                    .withStyle(ChatFormatting.GRAY));
            if (ok(row)) {
                if (terminal()) l.add(tr("tip.open.terminal", VaultLogic.num(l(state, "use"))).withStyle(ChatFormatting.AQUA));
                else if (otherDim(row)) l.add(tr("tip.open_x", VaultLogic.num(l(row, "cost")), l(state, "costx")).withStyle(ChatFormatting.AQUA));
                else l.add(tr("tip.open", VaultLogic.num(l(row, "cost"))).withStyle(ChatFormatting.AQUA));
            } else l.add(whyLong(row).withStyle(ChatFormatting.RED));
            l.add(tr("tip.hint").withStyle(ChatFormatting.DARK_GRAY));
            return l;
        }

        MutableComponent whyLong(JsonObject row) {
            String why = s(row, "why");
            return tr(terminal() && why.equals("dimension") ? "why_long.dimension.terminal" : "why_long." + why);
        }

        void open(JsonObject row) {
            if (!ok(row)) {
                Minecraft.getInstance().gui.setOverlayMessage(whyLong(row).withStyle(ChatFormatting.RED), false);
                return;
            }
            send("open", s(row, "c"), null);
        }

        void unpair(JsonObject row) {
            String ch = s(row, "c");
            if (ch.equals(armed)) {
                armed = null;
                send("unpair", ch, null);
                return;
            }
            armed = ch;
            armedAt = System.currentTimeMillis();
            Minecraft.getInstance().gui.setOverlayMessage(tr("unpair.arm", label(row)).withStyle(ChatFormatting.YELLOW), false);
        }

        void openMenu(JsonObject row) {
            menuRow = row;
            menuX = mx;
            menuY = my;
            sortOpen = false;
        }

        private record MenuItem(Component text, boolean enabled, boolean danger, Runnable run) {}

        private List<MenuItem> menuItems(JsonObject row) {
            List<MenuItem> out = new ArrayList<>();
            boolean ok = ok(row), lost = b(row, "lost");
            Component open = !ok || terminal() ? tr("menu.open") : tr("menu.open_cost", shortNum(l(row, "cost")));
            out.add(new MenuItem(open, ok, false, () -> open(row)));
            if (!lost) out.add(new MenuItem(tr(b(row, "fav") ? "unpin" : "pin"), true, false, () -> send("fav", s(row, "c"), null)));
            out.add(new MenuItem(tr("rename"), true, false, () -> startRename(row)));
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
            r.rect(x - 1, y - 1, w + 2, m[3] + 2, acc());
            r.rect(x, y, w, m[3], 0xF8111111);
            for (int i = 0; i < items.size(); i++) {
                MenuItem it = items.get(i);
                double iy = y + 1 + i * 11;
                if (it.enabled && hover(x, iy, w, 11)) r.rect(x + 1, iy, w - 2, 11, 0x30FFFFFF);
                r.drawString(it.text, x + 6, iy + 2, !it.enabled ? 0xFF666666 : it.danger ? 0xFFFF7A6A : 0xFFDDDDDD, false);
                hit(x, iy, w, 11, () -> List.of(it.text), b -> {
                    if (!it.enabled) return;
                    menuRow = null;
                    it.run.run();
                });
            }
        }

        private void box(GuiRender r, double x, double y, double w, double h, boolean focus) {
            r.rect(x, y, w, h, focus ? acc2() : lerp(acc(), 0xFF000000, 0.5F));
            r.rect(x + 1, y + 1, w - 2, h - 2, 0xFF15161B);
        }

        private double kbdWidth(Font font, String k) {
            return smallWidth(font, k) + 4;
        }

        /** A key cap; returns its right edge. */
        private double kbd(GuiRender r, Font font, String k, double x, double y) {
            double w = kbdWidth(font, k);
            r.rect(x, y, w, 8, 0x30FFFFFF);
            r.rect(x + 0.5, y + 0.5, w - 1, 7, 0xC0000000);
            small(r, k, x + 2, y + 1.5, TXT);
            return x + w;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            if (renaming != null && renameField != null && !renameField.isMouseOver()) commitRename();
            if (menuRow != null) {
                double[] m = menuBox(Minecraft.getInstance().font);
                if (!(mouseX >= m[0] && mouseX < m[0] + m[2] && mouseY >= m[1] && mouseY < m[1] + m[3])) {
                    menuRow = null;
                    return true;
                }
            }
            if (sortOpen) {
                double sx = sortX(), my0 = yMin() + 35 + 14;
                boolean inMenu = mouseX >= sx && mouseX < sx + SORT_W && mouseY >= my0 && mouseY < my0 + SORTS.length * 11;
                boolean onButton = mouseX >= sx && mouseX < sx + SORT_W && mouseY >= yMin() + 35 && mouseY < yMin() + 48;
                if (!inMenu && !onButton) {
                    sortOpen = false;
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
    public static final class Screen extends ModularGuiScreen {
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
