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
    static final int W = 260, ROW = 22, HEAD = 34, MAX_ROWS = 9;
    private static final String K = "screen.draconicascension.rift_list.";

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

    /** The rows, the lost channels after a heading row (null). */
    List<JsonObject> rows() {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : state.getAsJsonArray("rows")) out.add(e.getAsJsonObject());
        JsonArray lost = state.has("lost") ? state.getAsJsonArray("lost") : new JsonArray();
        if (!lost.isEmpty()) {
            out.add(null);
            for (JsonElement e : lost) out.add(e.getAsJsonObject());
        }
        return out;
    }

    int height() {
        int n = Math.max(1, Math.min(MAX_ROWS, rows().size()));
        return HEAD + n * ROW + 8;
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return new GuiElement<>(gui);
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initStandardGui(W, height());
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

    private static String shortDim(String d) {
        return d.contains(":") ? d.substring(d.indexOf(':') + 1) : d;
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
            r.drawString(title.getString(), x + 8, y + 6, text, false);
            // the charge (tablet) or power (terminal), and the pair count
            long op = l(state, "op"), cap = Math.max(1, l(state, "cap"));
            Component line = terminal() ? tr("power", VaultLogic.num(op), VaultLogic.num(cap), VaultLogic.num(l(state, "use")))
                    : tr("charge", VaultLogic.num(op), VaultLogic.num(cap), l(state, "paired"), l(state, "max"));
            r.drawString(line.getString(), x + 8, y + 18, dim, false);
            VaultSkin.track(r, x + w - 58, y + 7, 50, 5);
            r.rect(x + w - 57, y + 8, 48.0 * op / cap, 3, 0xFF3FA8E0);
            hit(x + w - 58, y + 5, 50, 9, () -> List.of(line), null);

            List<JsonObject> rows = rows();
            int visible = Math.min(MAX_ROWS, Math.max(1, rows.size()));
            scroll = Math.max(0, Math.min(scroll, rows.size() - visible));
            rowRects.clear();
            if (rows.isEmpty()) {
                wrap(r, tr(terminal() ? "empty.terminal" : "empty.tablet"), x + 8, y + HEAD + 4, (int) w - 16, dim, 2);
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
            r.rect(bx + 1, ry + 5, 58.0 * Math.min(1, l(row, "used") / (double) slots), 2, VaultSkin.accent(tier));
            Component where = !ok ? tr("why." + why) : lost ? tr("no_vault")
                    : row.has("dist") ? tr("dist", VaultLogic.num(l(row, "dist"))) : Component.literal(shortDim(s(row, "dim")));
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
            if (row.has("items")) l.add(tr("items", VaultLogic.num(l(row, "items")), l(row, "used"), l(row, "slots"), l(row, "vaults")).withStyle(ChatFormatting.GRAY));
            if (row.has("dim") && !s(row, "dim").isEmpty()) l.add(tr("dim", s(row, "dim")).withStyle(ChatFormatting.GRAY));
            if (row.has("cost")) l.add(tr("cost", VaultLogic.num(l(row, "cost"))).withStyle(ChatFormatting.AQUA));
            String why = s(row, "why");
            if (!why.isEmpty()) l.add(tr("why." + why).withStyle(ChatFormatting.RED));
            l.add(tr(pairRow ? "hint.tablet" : "hint.open").withStyle(ChatFormatting.DARK_GRAY));
            return l;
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
                if (s.list.height() != before) s.getModularGui().initStandardGui(W, s.list.height());
                return;
            }
            mc.setScreen(new Screen(new RiftListScreen(o)));
        }
    }
}
