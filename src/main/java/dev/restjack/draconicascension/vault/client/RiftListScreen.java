package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.vault.RiftRemote;
import dev.restjack.draconicascension.vault.RiftTabletLogic;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.match;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * The Rift Tablet's and Rift Terminal's channel list (job 19, part 2): name, colours, tier, fill bar, where the vault
 * is; favourites and the most recently opened on top. Click a row to open its vault screen (remote: items only); hold a
 * row for a second to unpair it (tablet only); click the star for a favourite. A tablet also lists the player's and
 * team's lost channels (items, no vault) so they can be emptied. Everything comes from the server ({@link RiftRemote}).
 */
public final class RiftListScreen implements GuiProvider {
    static final int ROW = 22, HEAD = 46;
    private static final String K = "screen.draconicascension.rift_list.";
    /** The visibility filter (Eli, 2026-12-05): all, public, team or personal; kept while the game runs. */
    static final String[] FILTERS = {"all", "public", "team", "personal"};
    static String filter = "all";

    /** Width and row count from the screen size (the list was a fixed 260 px with 9 rows). */
    static int width() {
        return Math.max(260, Math.min(340, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 40));
    }

    static int maxRows() {
        return Math.max(4, Math.min(12, (Minecraft.getInstance().getWindow().getGuiScaledHeight() - 40 - HEAD - 8) / ROW));
    }

    JsonObject state;
    private int scroll;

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

    void send(String action, String channel) {
        JsonObject o = new JsonObject();
        o.addProperty("a", action);
        if (terminal()) {
            o.addProperty("x", state.get("x").getAsInt());
            o.addProperty("y", state.get("y").getAsInt());
            o.addProperty("z", state.get("z").getAsInt());
        } else o.addProperty("t", state.get("t").getAsString());
        if (channel != null) o.addProperty("c", channel);
        ClientPacketDistributor.sendToServer(new RiftRemote.Up(o.toString()));
    }

    /** The rows that pass the filter, the lost channels after a heading row (null). */
    List<JsonObject> rows() {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : state.getAsJsonArray("rows")) if (passes(e.getAsJsonObject())) out.add(e.getAsJsonObject());
        List<JsonObject> lost = new ArrayList<>();
        if (state.has("lost")) for (JsonElement e : state.getAsJsonArray("lost")) if (passes(e.getAsJsonObject())) lost.add(e.getAsJsonObject());
        if (!lost.isEmpty()) {
            out.add(null);
            out.addAll(lost);
        }
        return out;
    }

    private static boolean passes(JsonObject row) {
        return !row.has("scope") || RiftTabletLogic.shows(filter, row.get("scope").getAsString());
    }

    int height() {
        int n = Math.max(1, Math.min(maxRows(), rows().size()));
        return HEAD + n * ROW + 8;
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return new GuiElement<>(gui);
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initStandardGui(width(), height());
        gui.setPauseScreen(false);
        GuiElement<?> root = gui.getRoot();
        Panel p = new Panel(root);
        p.constrain(LEFT, match(root.get(LEFT))).constrain(TOP, match(root.get(TOP))).constrain(WIDTH, match(root.get(WIDTH)))
                .constrain(HEIGHT, match(root.get(HEIGHT)));
    }

    private static String s(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsString() : "";
    }

    private static long l(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsLong() : 0;
    }

    private static Component rowName(JsonObject r) {
        String n = s(r, "name");
        if (!n.isEmpty()) return Component.literal(n);
        if (!r.has("c1")) return tr("gone");
        return Component.translatable("color.minecraft." + VaultLogic.COLOUR_NAMES[r.get("c1").getAsInt()]).append("/")
                .append(Component.translatable("color.minecraft." + VaultLogic.COLOUR_NAMES[r.get("c2").getAsInt()])).append("/")
                .append(Component.translatable("color.minecraft." + VaultLogic.COLOUR_NAMES[r.get("c3").getAsInt()]));
    }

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

    /** 128,000,000 to 128M; 2,500 to 2.5k. */
    static String shortNum(long v) {
        if (v >= 1_000_000_000L) return trim(v / 1e9) + "G";
        if (v >= 1_000_000L) return trim(v / 1e6) + "M";
        if (v >= 10_000L) return trim(v / 1e3) + "k";
        return VaultLogic.num(v);
    }

    private static String trim(double d) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", d);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private final class Panel extends VaultPanel {
        /** The row being held (its channel), when, and whether its long press already fired. */
        private String pressed;
        private long pressedAt;
        private boolean fired;
        private final List<Object[]> rowRects = new ArrayList<>();

        Panel(GuiElement<?> parent) {
            super(parent);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            VaultSkin.window(r, x, y, w, h, 0);
            int text = VaultSkin.text(), dim = VaultSkin.dim();
            Component title = terminal() ? Component.translatable("block.draconicascension.rift_terminal")
                    : Component.translatable("item.draconicascension." + VaultLogic.TIER_NAMES[(int) l(state, "tier")] + "_rift_tablet");
            // line 1: the title, the charge or power bar on the right; line 2: the OP left, the pair count or use right
            r.drawString(fit(r.font(), title.getString(), (int) w - 80), x + 8, y + 6, text, false);
            long op = l(state, "op"), cap = Math.max(1, l(state, "cap"));
            Component full = terminal() ? tr("power", VaultLogic.num(op), VaultLogic.num(cap)) : tr("charge", VaultLogic.num(op), VaultLogic.num(cap));
            Component left = terminal() ? tr("power", shortNum(op), shortNum(cap)) : tr("charge", shortNum(op), shortNum(cap));
            Component right = terminal() ? tr("use", VaultLogic.num(l(state, "use"))) : tr("paired", l(state, "paired"), l(state, "max"));
            int rtw = r.font().width(right.getString());
            r.drawString(right.getString(), x + w - 8 - rtw, y + 18, dim, false);
            r.drawString(fit(r.font(), left.getString(), (int) w - 24 - rtw), x + 8, y + 18, dim, false);
            VaultSkin.track(r, x + w - 66, y + 6, 58, 5);
            r.rect(x + w - 65, y + 7, 56.0 * Math.min(1, op / (double) cap), 3, 0xFF3FA8E0);
            hit(x + 8, y + 4, w - 16, 22, () -> List.of(full, right), null);
            // line 3: the visibility filter
            double fx = x + 8;
            for (String f : FILTERS) {
                Component label = f.equals("all") ? tr("filter.all") : Component.translatable("vault.draconicascension.scope." + f);
                int bw = r.font().width(label.getString()) + 10;
                boolean on = f.equals(filter), hv = hover(fx, y + 30, bw, 12);
                r.rect(fx, y + 30, bw, 12, on ? VaultSkin.accent(0) : hv ? 0xFFFFFFFF : VaultSkin.ROW);
                r.drawString(label.getString(), fx + 5, y + 32, on ? 0xFFFFFFFF : text, false);
                hit(fx, y + 30, bw, 12, () -> List.of(tr("filter." + f + ".info")), b -> setFilter(f));
                fx += bw + 3;
            }

            List<JsonObject> rows = rows();
            int visible = Math.min(maxRows(), Math.max(1, rows.size()));
            scroll = Math.max(0, Math.min(scroll, rows.size() - visible));
            rowRects.clear();
            if (rows.isEmpty()) {
                wrap(r, tr(!filter.equals("all") ? "empty.filter" : terminal() ? "empty.terminal" : "empty.tablet"), x + 8, y + HEAD + 4, (int) w - 16, dim, 2);
                return;
            }
            for (int i = 0; i < visible; i++) {
                JsonObject row = rows.get(scroll + i);
                double ry = y + HEAD + i * ROW, rx = x + 6, rw = w - 12;
                if (row == null) {
                    r.drawString(tr("lost").getString(), rx + 2, ry + 8, VaultSkin.accent2(0), false);
                    hit(rx, ry, rw, ROW - 2, () -> List.of(tr("lost"), tr("lost.info").withStyle(ChatFormatting.GRAY)), null);
                    continue;
                }
                drawRow(r, row, rx, ry, rw);
            }
            if (rows.size() > visible) {
                double th = h - HEAD - 8, bh = Math.max(8, th * visible / rows.size());
                double by = y + HEAD + (th - bh) * scroll / Math.max(1, rows.size() - visible);
                r.rect(x + w - 5, y + HEAD, 2, th, 0x30000000);
                r.rect(x + w - 5, by, 2, bh, 0xFF808080);
            }
            // a held row: unpair after the long press
            if (pressed != null && !fired && System.currentTimeMillis() - pressedAt >= RiftTabletLogic.LONG_PRESS_TICKS * 50L) {
                fired = true;
                send("unpair", pressed);
            }
        }

        private void drawRow(GuiRender r, JsonObject row, double rx, double ry, double rw) {
            String ch = s(row, "c"), why = s(row, "why");
            boolean ok = why.isEmpty(), hv = hover(rx, ry, rw, ROW - 2), fav = row.has("fav") && row.get("fav").getAsBoolean();
            boolean lost = row.has("lost"), pairRow = !terminal() && !lost;
            int tier = row.has("tier") ? row.get("tier").getAsInt() : 0;
            r.rect(rx, ry, rw, ROW - 2, hv ? 0xFFFFFFFF : VaultSkin.ROW);
            r.rect(rx, ry, 2, ROW - 2, VaultSkin.accent(tier));
            // the long press: a bar filling under the row
            if (ch.equals(pressed) && !fired && pairRow) {
                double f = Math.min(1, (System.currentTimeMillis() - pressedAt) / (RiftTabletLogic.LONG_PRESS_TICKS * 50.0));
                r.rect(rx, ry + ROW - 4, rw * f, 2, 0xFFE04040);
            }
            double cx = rx + 5;
            if (pairRow) {
                r.drawString(fav ? "★" : "☆", cx, ry + 6, fav ? 0xFFE0A020 : VaultSkin.dim(), false);
                double sx = cx;
                hit(sx - 1, ry, 10, ROW - 2, () -> List.of(tr(fav ? "unfav" : "fav")), b -> send("fav", ch));
                cx += 11;
            }
            if (row.has("c1")) for (int i = 0; i < 3; i++) {
                int c = row.get("c" + (i + 1)).getAsInt();
                r.rect(cx + i * 5, ry + 5, 4, 10, 0xFF000000 | VaultScreen.dyeRgb(c));
            }
            cx += 18;
            String tierName = Component.translatable("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[VaultLogic.tier(tier)]).getString();
            String name = fit(r.font(), rowName(row).getString(), (int) (rw - (cx - rx) - 70));
            r.drawString(name, cx, ry + 2, ok ? VaultSkin.text() : VaultSkin.dim(), false);
            r.drawString(tierName, cx, ry + 11, VaultSkin.accent2(tier), false);
            // the fill bar and where it is (or why it won't open)
            long slots = Math.max(1, l(row, "slots"));
            double bx = rx + rw - 66;
            VaultSkin.track(r, bx, ry + 4, 60, 4);
            long used = l(row, "used");
            double fw = 58.0 * Math.min(1, used / (double) slots);
            if (used > 0) fw = Math.max(2, fw);
            r.rect(bx + 1, ry + 5, fw, 2, VaultSkin.accent(tier));
            Component where = !ok ? tr("why." + why) : lost ? tr("no_vault")
                    : row.has("dist") ? tr("dist", VaultLogic.num(l(row, "dist"))) : Component.literal(dimName(s(row, "dim")));
            String ws = fit(r.font(), where.getString(), 62);
            r.drawString(ws, rx + rw - 4 - r.font().width(ws), ry + 11, ok ? VaultSkin.dim() : 0xFFB03030, false);
            rowRects.add(new Object[]{ch, rx + (pairRow ? 16 : 0), ry, rw - (pairRow ? 16 : 0), (double) ROW - 2, pairRow});
            hit(rx + (pairRow ? 16 : 0), ry, rw - (pairRow ? 16 : 0), ROW - 2, () -> tip(row, pairRow), null);
        }

        private List<Component> tip(JsonObject row, boolean pairRow) {
            List<Component> l = new ArrayList<>();
            l.add(rowName(row));
            if (row.has("tier")) l.add(Component.translatable("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[VaultLogic.tier(row.get("tier").getAsInt())])
                    .append(" ").append(Component.translatable("vault.draconicascension.scope." + s(row, "scope")))
                    .append(s(row, "owner").isEmpty() ? "" : " " + s(row, "owner")).withStyle(ChatFormatting.GRAY));
            if (row.has("items")) {
                l.add(tr("items", VaultLogic.num(l(row, "items"))).withStyle(ChatFormatting.GRAY));
                l.add(tr("slots", VaultLogic.num(l(row, "used")), VaultLogic.num(l(row, "slots"))).withStyle(ChatFormatting.GRAY));
                l.add(tr("vaults", l(row, "vaults")).withStyle(ChatFormatting.GRAY));
            }
            if (row.has("dim") && !s(row, "dim").isEmpty()) l.add(tr("dim", dimName(s(row, "dim"))).withStyle(ChatFormatting.GRAY));
            if (row.has("cost")) l.add(tr("cost", VaultLogic.num(l(row, "cost"))).withStyle(ChatFormatting.AQUA));
            String why = s(row, "why");
            if (!why.isEmpty()) l.add(tr("why." + why).withStyle(ChatFormatting.RED));
            l.add(tr(pairRow ? "hint.tablet" : "hint.open").withStyle(ChatFormatting.DARK_GRAY));
            return l;
        }

        private void setFilter(String f) {
            if (f.equals(filter)) return;
            filter = f;
            scroll = 0;
            getModularGui().initStandardGui(width(), height());
        }

        private Object[] rowAt(double mx, double my) {
            for (Object[] o : rowRects) {
                double x = (double) o[1], y = (double) o[2], w = (double) o[3], h = (double) o[4];
                if (mx >= x && mx < x + w && my >= y && my < y + h) return o;
            }
            return null;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            Object[] row = button == 0 ? rowAt(mouseX, mouseY) : null;
            if (row != null) {
                pressed = (String) row[0];
                pressedAt = System.currentTimeMillis();
                fired = !(boolean) row[5]; // only tablet pairs unpair on a long press
                if (fired) {
                    pressed = null;
                    click();
                    send("open", (String) row[0]);
                }
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (button != 0 || pressed == null) return false;
            String ch = pressed;
            boolean wasFired = fired;
            pressed = null;
            Object[] row = rowAt(mouseX, mouseY);
            if (!wasFired && row != null && ch.equals(row[0])) {
                click();
                send("open", ch);
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            scroll -= (int) Math.signum(scrollY);
            return true;
        }

        @Override
        protected boolean consumesClicks() {
            return true;
        }
    }

    /** The screen; the hotkey (or Esc) closes it. */
    public static final class Screen extends ModularGuiScreen {
        final RiftListScreen list;

        Screen(RiftListScreen list) {
            super(list);
            this.list = list;
        }

        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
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
                int before = s.list.height();
                s.list.state = o;
                if (s.list.height() != before) s.getModularGui().initStandardGui(width(), s.list.height());
                return;
            }
            mc.setScreen(new Screen(new RiftListScreen(o)));
        }
    }
}
