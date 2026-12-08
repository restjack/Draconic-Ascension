package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.ui.ChannelRows;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.LocateButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiScrolling;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.vault.VaultClientConfig;
import dev.restjack.draconicascension.vault.VaultFilter;
import dev.restjack.draconicascension.vault.VaultIso;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultSides;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.vault.client.VaultScreen.tr;

/**
 * The vault's settings page (run 2f, a full redesign): cards with headings, scrolling when taller than the window's
 * band. Channel (name, colours, scope), Screen (this player's switches), Automation (the isometric vault: click a side
 * to cycle Off, In, Out, Both), Filter (Allow or Block list, 18 items, tag and mod chips; JEI drags here), Vaults on
 * this channel (with Ping) and Copy / Paste / Reset. Opened remotely (rule A), only Screen and the vault list show.
 * Each card is drawn in one pass that also lays out its clickable spots ({@link VaultPanel}); the two text fields are
 * real fields placed where the pass put their boxes.
 */
final class VaultSettingsPage {
    /** The vault screen's lang prefix, with the dot. */
    private static final String V = "screen.draconicascension.rift_vault.";

    /** {@code tip} followed by its key hint lines (#104). */
    private static List<Component> withHints(List<Component> tip, KeyHints hints) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(hints));
        return out;
    }
    private final VaultScreen s;
    private final Frame frame;
    private final GuiScrolling scroll;
    private final Cards cards;
    private final GuiTextField nameField, chipField, voidChipField;
    private String nameText = "", chipText = "", voidChipText = "";
    private double nameX, nameY, nameW, chipX, chipY, chipW, vChipX, vChipY, vChipW;
    private boolean chipShown, voidChipShown;
    /** The card socket whose panel is open (run 2g), or -1. */
    private int cardOpen = -1;
    /**
     * The shared "+ held item" picker (#120) on the item on the cursor: the item goes in the next free box, its mod or a
     * tag becomes a chip.
     */
    private final FilterEditor.HeldPicker held = new FilterEditor.HeldPicker(FilterList.ITEMS);
    /** The filter's 18 boxes as last drawn (absolute), for JEI's drag targets. */
    private final List<double[]> filterBoxes = new ArrayList<>();
    private long resetAsked;
    /** Colours picked on this page but not applied yet (null: none), and the inlay whose palette is open (-1: none). */
    private int[] pending;
    private int palette = -1;
    /** Copied settings (this computer only, until the game closes): sides and filter. */
    private static int[] clipSides;
    private static VaultFilter clipFilter;

    VaultSettingsPage(VaultScreen screen, GuiElement<?> root) {
        this.s = screen;
        frame = new Frame(root);
        scroll = new GuiScrolling(frame);
        scroll.constrain(LEFT, relative(frame.get(LEFT), 0)).constrain(TOP, relative(frame.get(TOP), 0))
                .constrain(RIGHT, relative(frame.get(RIGHT), -8)).constrain(BOTTOM, relative(frame.get(BOTTOM), 0));
        // a thin bar (6 px, vanilla's list scroller width), not the 8 px one the owner found too thick
        var bar = VaultScreen.TOOLKIT.vanillaScrollBar(frame, Axis.Y);
        bar.container().constrain(LEFT, relative(frame.get(RIGHT), -6)).constrain(TOP, relative(frame.get(TOP), 0))
                .constrain(WIDTH, literal(6)).constrain(BOTTOM, relative(frame.get(BOTTOM), 0));
        bar.slider().setSliderState(scroll.scrollState(Axis.Y));
        bar.container().setEnabled(() -> scroll.hiddenSize(Axis.Y) > 0);
        bar.container().setTooltip(() -> List.of(tr("settings.scroll"), tr("settings.scroll.info").withStyle(ChatFormatting.GRAY)));
        GuiElement<?> content = scroll.getContentElement();
        cards = new Cards(content);
        cards.constrain(LEFT, relative(content.get(LEFT), 0)).constrain(TOP, relative(content.get(TOP), 0))
                .constrain(WIDTH, dynamic(() -> scroll.xSize())).constrain(HEIGHT, dynamic(() -> (double) cards.total));
        nameText = s.view().name();
        nameField = field(cards, () -> nameX, () -> nameY, () -> nameW, VaultMenu.NAME_MAX, () -> nameText, v -> nameText = v, "name.hint");
        nameField.setEnterPressed(this::sendName);
        nameField.setEnabled(s::controls);
        chipField = field(cards, () -> chipX, () -> chipY, () -> chipW, VaultFilter.CHIP_MAX, () -> chipText, v -> chipText = v, "chip.hint");
        chipField.setEnterPressed(this::sendChip);
        chipField.setEnabled(() -> s.controls() && chipShown);
        chipField.setTooltip(() -> FilterEditor.typeTip(FilterList.MODS_AND_TAGS));
        voidChipField = field(cards, () -> vChipX, () -> vChipY, () -> vChipW, VaultFilter.CHIP_MAX, () -> voidChipText, v -> voidChipText = v, "void.chip.hint");
        voidChipField.setEnterPressed(this::sendVoidChip);
        voidChipField.setEnabled(() -> s.controls() && voidChipShown);
    }

    /** A card change (run 2g): op, socket, two small numbers and a text. */
    private void sendCard(int op, int socket, int x, int y, String text) {
        s.menu.sendPacketToServer(VaultMenu.PKT_CARD, b -> b.writeByte(op).writeByte(socket).writeByte(x).writeByte(y).writeUtf(text, 256));
    }

    private void sendVoidChip() {
        String raw = voidChipText.trim();
        String c = VaultFilter.chip(raw);
        if (c == null) {
            s.show(Component.translatable("vault.draconicascension.msg.chip_bad", raw));
            return;
        }
        sendCard(VaultMenu.C_VOID_CHIP, cardOpen, 0, 0, c);
        voidChipText = "";
        s.show(tr("chip.sent", c));
    }

    private static GuiTextField field(GuiElement<?> parent, Supplier<Double> x, Supplier<Double> y, Supplier<Double> w, int max,
                                      Supplier<String> get, Consumer<String> set, String hint) {
        GuiTextField f = new GuiTextField(parent);
        f.constrain(LEFT, relative(parent.get(LEFT), () -> x.get() + 3)).constrain(TOP, relative(parent.get(TOP), () -> y.get() + 2))
                .constrain(WIDTH, dynamic(() -> Math.max(10, w.get() - 6))).constrain(HEIGHT, literal(9));
        f.setMaxLength(max).setTextState(TextState.create(get, set)).setSuggestion(() -> tr(hint)).setShadow(false).setTextColor(() -> 0xFFE0E0E0)
                .setSuggestionColour(() -> 0xFF808080);
        f.setTooltip(() -> List.of(tr(hint + ".tip"), tr(hint + ".info").withStyle(ChatFormatting.GRAY)));
        return f;
    }

    GuiElement<?> container() {
        return frame;
    }

    /** The filter boxes on screen (absolute x, y, w, h, index), for JEI's ghost-ingredient drag. Empty when hidden. */
    List<double[]> filterTargets() {
        if (!s.settings || !s.controls()) return List.of();
        List<double[]> out = new ArrayList<>();
        double top = scroll.yMin(), bottom = scroll.yMax();
        for (double[] b : filterBoxes) if (b[1] >= top && b[1] + b[3] <= bottom) out.add(b);
        return out;
    }

    /** A JEI drag dropped an item on filter box {@code index} (100 and up: the open Void card's boxes). */
    void dropOnFilter(int index, ItemStack stack) {
        if (stack.isEmpty()) return;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (index >= 100) {
            sendCard(VaultMenu.C_VOID_ID, cardOpen, index - 100, 0, id);
            s.show(tr("filter.adding", stack.getHoverName()));
            return;
        }
        s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, b -> b.writeByte(VaultMenu.F_ID).writeByte(index).writeUtf(id, 256));
        s.show(tr("filter.adding", stack.getHoverName()));
    }

    // ------------------------------------------------------------------ actions

    private void sendName() {
        String n = nameText.trim();
        s.menu.sendPacketToServer(VaultMenu.PKT_NAME, b -> b.writeUtf(n, VaultMenu.NAME_MAX * 4));
        s.show(tr(n.isEmpty() ? "name.clearing" : "name.sent", n));
    }

    private void sendChip() {
        String raw = chipText.trim();
        String c = VaultFilter.chip(raw);
        if (c == null) {
            FilterList.Parsed p = FilterList.parse(raw, FilterList.MODS_AND_TAGS);
            s.show(FilterEditor.problem(p.ok() ? FilterList.Problem.TOO_LONG : p.problem(), raw, FilterList.MODS_AND_TAGS));
            return;
        }
        s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, b -> b.writeByte(VaultMenu.F_CHIP).writeByte(0).writeUtf(c, 256));
        chipText = "";
        s.show(tr("chip.sent", c));
    }

    private void sendSide(int rel, boolean back) {
        int to = VaultLogic.nextMode(s.view().sides()[rel], back);
        s.menu.sendPacketToServer(VaultMenu.PKT_SIDE, b -> b.writeByte(rel).writeByte(to));
        s.show(tr("side.set", sideName(rel), modeName(to, false)));
    }

    /** The colour inlay {@code i} shows on this page: the picked one, else the vault's. */
    private int shownColour(int i) {
        return pending != null ? pending[i] : s.colour(i);
    }

    /** Picks a colour without sending it: every change goes in one re-key when the player presses Apply. */
    private void pick(int inlay, int colour, boolean all) {
        if (pending == null) pending = new int[]{s.colour(0), s.colour(1), s.colour(2)};
        if (all) java.util.Arrays.fill(pending, colour);
        else pending[inlay] = colour;
        if (pending[0] == s.colour(0) && pending[1] == s.colour(1) && pending[2] == s.colour(2)) pending = null;
    }

    private void applyColours() {
        if (pending == null) return;
        int[] c = pending.clone();
        pending = null;
        palette = -1;
        VaultScreen.reopenSettingsUntil = System.currentTimeMillis() + 5000;
        s.menu.sendPacketToServer(VaultMenu.PKT_COLOURS, b -> {
            for (int v : c) b.writeByte(v);
        });
        s.show(tr("colours.sent", VaultNetwork.colourName(c[0]), VaultNetwork.colourName(c[1]), VaultNetwork.colourName(c[2])));
    }

    private void sendScope(int to) {
        if (!s.view().mayScope()) {
            s.show(tr("scope.owner_only", s.view().vaultOwnerName()));
            return;
        }
        if (to == s.view().scope()) {
            s.show(tr("scope.same", VaultNetwork.scopeName(VaultKey.Scope.of(to))));
            return;
        }
        VaultScreen.reopenSettingsUntil = System.currentTimeMillis() + 5000;
        s.menu.sendPacketToServer(VaultMenu.PKT_SCOPE, b -> b.writeByte(to));
        s.show(tr("scope.sent", VaultNetwork.scopeName(VaultKey.Scope.of(to))));
    }

    static Component sideName(int rel) {
        return Component.translatable("vault.draconicascension.side." + VaultSides.NAMES[rel]);
    }

    static Component modeName(int m, boolean shortName) {
        return Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[VaultLogic.mode(m)] + (shortName ? ".short" : ""));
    }

    /** The compass side of a relative side, as a short letter (N, E, S, W, U, D). */
    private String compass(int rel) {
        int w = VaultSides.world(rel, s.view().facing());
        return Component.translatable("vault.draconicascension.side." + VaultSides.WORLD_NAMES[w] + ".short").getString();
    }

    // ------------------------------------------------------------------ the page

    /** The page's backing: a plate, the mouse wheel scrolls it. */
    private class Frame extends VaultPanel {
        Frame(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip((java.util.function.Supplier<java.util.List<net.minecraft.network.chat.Component>>) null);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            double hidden = scroll.hiddenSize(Axis.Y);
            if (hidden <= 0) return false;
            var st = scroll.scrollState(Axis.Y);
            st.setPos(Math.max(0, Math.min(1, st.getPos() - Math.signum(scrollY) * 20 / hidden)));
            return true;
        }
    }

    /** Every card, drawn top to bottom. */
    private class Cards extends VaultPanel {
        int total = 400;
        private GuiRender r;
        private double cy;

        Cards(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            this.r = r;
            filterBoxes.clear();
            chipShown = false;
            voidChipShown = false;
            cy = y + 2;
            storageCard(x, w);
            if (!s.controls()) remoteCard(x, w);
            else channelCard(x, w);
            screenCard(x, w);
            if (s.controls()) {
                automationCard(x, w);
                cardsCard(x, w);
                filterCard(x, w);
            }
            vaultsCard(x, w);
            if (s.controls()) footer(x, w);
            total = (int) Math.ceil(cy - y + 2);
        }

        /** Starts a card of height {@code h} at the current y: plate and heading. Returns its top. */
        private double card(double x, double w, double h, String heading) {
            double top = cy;
            VaultSkin.card(r, x + 1, top, w - 2, h);
            int acc = VaultSkin.accent(s.tier());
            r.rect(x + 7, top + 5, 2, 9, acc);
            r.drawString(tr(heading).getString(), x + 12, top + 6, VaultSkin.darker(acc, 0.8F), false);
            r.rect(x + 7, top + 15, w - 14, 1, 0x1F000000);
            cy = top + h + 4;
            return top;
        }

        private void label(String key, double x, double y) {
            r.drawString(tr(key).getString(), x, y + 2, VaultSkin.dim(), false);
        }

        /** A small flat button with text; returns its width. */
        private double pill(double x, double y, Component text, boolean enabled, boolean danger, Supplier<List<Component>> tip, java.util.function.IntConsumer click) {
            int tw = r.font().width(text) + 10;
            boolean hv = hover(x, y, tw, 12);
            if (enabled) VaultSkin.button(r, x, y, tw, 12, hv, false, s.tier());
            else VaultSkin.buttonOff(r, x, y, tw, 12);
            int col = !enabled ? 0xFFA0A0A0 : danger ? 0xFFFF7A7A : hv ? 0xFFFFFFA0 : 0xFFFFFFFF;
            r.drawString(text.getString(), x + 5, y + 2, col, enabled);
            hit(x, y, tw, 12, tip, click);
            return tw;
        }

        private void textBox(double x, double y, double w) {
            VaultSkin.field(r, x, y, w, 12, false);
        }

        /** One segment of a segmented control (scope, allow / block); returns its width. */
        private int segment(double x, double y, Component name, boolean on, boolean enabled) {
            int sw = r.font().width(name) + 10;
            boolean hv = hover(x, y, sw, 12);
            if (on) VaultSkin.segmentOn(r, x, y, sw, 12, s.tier());
            else if (enabled) VaultSkin.button(r, x, y, sw, 12, hv, false, s.tier());
            else VaultSkin.buttonOff(r, x, y, sw, 12);
            r.drawString(name.getString(), x + 5, y + 2, on || enabled ? (hv && !on ? 0xFFFFFFA0 : 0xFFFFFFFF) : 0xFFA0A0A0, on || enabled);
            return sw;
        }

        /** A house-style switch with its label; the whole row is the hit. */
        private void toggle(double x, double y, double w, String key, BooleanSupplier state, Runnable flip) {
            boolean on = state.getAsBoolean();
            VaultSkin.toggle(r, x, y + 1, on);
            r.drawString(fit(r.font(), tr(key).getString(), (int) w - 24), x + 23, y + 2, VaultSkin.text(), false);
            hit(x, y, w, 12, () -> List.of(tr(key).append(": ").append(tr(state.getAsBoolean() ? "on" : "off")), tr(key + ".info").withStyle(ChatFormatting.GRAY)), b -> {
                flip.run();
                s.show(tr(key).append(": ").append(tr(state.getAsBoolean() ? "on" : "off")));
            });
        }

        // -------------------------------------------------------------- cards

        /** How full the channel is: the fill bar and its numbers (moved here from the header). */
        private void storageCard(double x, double w) {
            VaultMenu.View v = s.view();
            double top = card(x, w, 20 + 8 + 2 * 10 + 4, "card.storage");
            double bx = x + 7, by = top + 20, bw = w - 14;
            VaultSkin.track(r, bx, by, bw, 6);
            int filled = v.slots() <= 0 ? 0 : (int) Math.max(1, Math.round((bw - 2) * Math.min(1.0, v.used() / (double) v.slots())));
            if (v.used() > 0) r.gradientFillH(bx + 1, by + 1, bx + 1 + filled, by + 5, VaultSkin.accent(s.tier()), VaultSkin.accent2(s.tier()));
            hit(bx, by - 2, bw, 10, () -> List.of(s.fillLine(), tr("fill.why").withStyle(ChatFormatting.DARK_GRAY)), b -> s.show(s.fillLine()));
            r.drawString(fit(r.font(), s.fillLine().getString(), (int) bw), bx, by + 9, VaultSkin.text(), false);
            r.drawString(fit(r.font(), tr("fill.items", NumberFormat.full(v.items())).getString(), (int) bw), bx, by + 19, VaultSkin.dim(), false);
        }

        private void remoteCard(double x, double w) {
            int lines = lines(r.font(), tr("settings.remote.info"), (int) w - 14);
            double top = card(x, w, 20 + lines * 10 + 4, "settings.remote");
            wrap(r, tr("settings.remote.info"), x + 7, top + 18, (int) w - 14, VaultSkin.dim(), lines);
        }

        private void channelCard(double x, double w) {
            VaultMenu.View v = s.view();
            int noteLines = lines(r.font(), tr("settings.note"), (int) w - 14);
            double po = palette >= 0 ? 28 : 0;
            double top = card(x, w, 80 + po + noteLines * 10 + 4, "card.channel");
            double kx = x + 7, vx = x + 50;
            // name
            label("name", kx, top + 18);
            int setW = r.font().width(tr("name.set")) + 10;
            nameX = vx - x;
            nameY = top + 18 - yMin();
            nameW = w - 7 - setW - 4 - (vx - x);
            textBox(vx, top + 18, nameW);
            pill(vx + nameW + 4, top + 18, tr("name.set"), true, false, () -> List.of(tr("name.set"), tr("name.info").withStyle(ChatFormatting.GRAY)), b -> sendName());
            // colours: click a swatch to open its palette; nothing changes until Apply
            label("colours", kx, top + 34);
            for (int i = 0; i < 3; i++) {
                int inlay = i;
                double sx = vx + i * 26;
                boolean hv = hover(sx, top + 34, 22, 12), open = palette == i;
                r.borderRect(sx, top + 34, 22, 12, 1, VaultScreen.dyeRgb(shownColour(i)), open || hv ? VaultSkin.accent(s.tier()) : 0xFF373737);
                r.rect(sx + 1, top + 35, 20, 1, 0x50FFFFFF);
                if (open) r.rect(sx + 9, top + 46, 4, 2, VaultSkin.accent(s.tier()));
                hit(sx, top + 34, 22, 12, () -> List.of(tr("colour", inlay + 1, VaultNetwork.colourName(shownColour(inlay))),
                        tr("colour.pick").withStyle(ChatFormatting.GRAY)), b -> palette = palette == inlay ? -1 : inlay);
            }
            double ax = vx + 80;
            if (pending != null) {
                ax += pill(ax, top + 34, tr("colours.apply"), true, false, () -> List.of(tr("colours.apply"), tr("colours.apply.info").withStyle(ChatFormatting.GRAY)),
                        b -> applyColours()) + 3;
                pill(ax, top + 34, tr("colours.undo"), true, false, () -> List.of(tr("colours.undo")), b -> {
                    pending = null;
                    palette = -1;
                });
            } else {
                String names = VaultNetwork.colourName(v.c1()).getString() + " / " + VaultNetwork.colourName(v.c2()).getString() + " / "
                        + VaultNetwork.colourName(v.c3()).getString();
                int nw = (int) (x + w - 7 - ax);
                r.drawString(fit(r.font(), names, nw), ax, top + 36, VaultSkin.dim(), false);
                // #103: a trimmed line shows in full on hover
                if (Texts.trimmed(r.font(), names, nw)) hit(ax, top + 34, nw, 12, () -> Texts.fullIfTrimmed(r.font(), names, nw), b -> s.show(Component.literal(names)));
            }
            // the palette: 16 colours in two rows; shift-click sets all three inlays
            if (palette >= 0) {
                for (int c = 0; c < VaultKey.COLOURS; c++) {
                    int colour = c;
                    double px = vx + (c % 8) * 18, py = top + 49 + (c / 8) * 12;
                    boolean hv = hover(px, py, 16, 10), on = shownColour(palette) == c;
                    r.borderRect(px, py, 16, 10, 1, VaultScreen.dyeRgb(c), on ? 0xFFFFFFFF : hv ? VaultSkin.accent(s.tier()) : 0xFF373737);
                    hit(px, py, 16, 10, () -> withHints(List.of(VaultNetwork.colourName(colour)),
                            KeyHints.of().click(V + "colour.palette.info").shiftClick(V + "colour.palette.all")), b -> {
                        pick(palette, colour, Minecraft.getInstance().hasShiftDown());
                        palette = -1;
                    });
                }
            }
            top += po;
            // scope: one segmented control
            label("scope.label", kx, top + 50);
            double sx = vx;
            for (VaultKey.Scope sc : VaultKey.Scope.values()) {
                Component name = VaultNetwork.scopeName(sc);
                boolean on = v.scope() == sc.ordinal();
                int sw = segment(sx, top + 50, name, on, v.mayScope());
                int to = sc.ordinal();
                hit(sx, top + 50, sw, 12, () -> List.of(tr("scope", VaultNetwork.scopeName(sc)), tr("scope." + sc.id() + ".info").withStyle(ChatFormatting.GRAY),
                        tr(v.mayScope() ? "scope.info" : "scope.owner_only", v.vaultOwnerName()).withStyle(ChatFormatting.DARK_GRAY)), b -> sendScope(to));
                sx += sw;
            }
            // owner or team
            Component owner = switch (v.scopeEnum()) {
                case PUBLIC -> tr("owner.anyone");
                case TEAM -> tr("owner.team", v.keyOwner());
                case PERSONAL -> tr("owner.player", v.keyOwner());
            };
            int ow = (int) (x + w - 7 - vx);
            r.drawString(fit(r.font(), owner.getString(), ow), vx, top + 66, VaultSkin.dim(), false);
            // #103: a trimmed owner or team name shows in full on hover
            if (Texts.trimmed(r.font(), owner.getString(), ow)) hit(vx, top + 64, ow, 12, () -> List.of(owner), b -> s.show(owner));
            if (v.mayTakeOver()) {
                double tw = r.font().width(tr("take_over")) + 10;
                pill(x + w - 7 - tw, top + 64, tr("take_over"), true, false, () -> List.of(tr("take_over"), tr("take_over.info").withStyle(ChatFormatting.GRAY)), b -> {
                    s.menu.sendPacketToServer(VaultMenu.PKT_TAKE_OVER, p -> {});
                    s.show(tr("take_over.sent"));
                });
            }
            wrap(r, tr("settings.note"), kx, top + 80, (int) w - 14, VaultSkin.dim(), noteLines);
        }

        private void screenCard(double x, double w) {
            double top = card(x, w, 18 + 3 * 13 + 4, "card.screen");
            double colW = (w - 14) / 2;
            double c1 = x + 7, c2 = x + 7 + colW;
            toggle(c1, top + 18, colW, "craft", () -> s.craft, () -> s.setCraft(!s.craft));
            toggle(c2, top + 18, colW, "memory", VaultClientConfig::memory, () -> VaultClientConfig.setMemory(!VaultClientConfig.memory()));
            toggle(c1, top + 31, colW, "name_in_title", VaultClientConfig::nameInTitle, () -> VaultClientConfig.setNameInTitle(!VaultClientConfig.nameInTitle()));
            toggle(c2, top + 31, colW, "status_line", VaultClientConfig::statusLine, () -> {
                VaultClientConfig.setStatusLine(!VaultClientConfig.statusLine());
                s.relayout();
            });
            toggle(c1, top + 44, colW, "popups", VaultClientConfig::popups, () -> {
                VaultClientConfig.setPopups(!VaultClientConfig.popups());
                s.relayout();
            });
        }

        private void automationCard(double x, double w) {
            VaultMenu.View v = s.view();
            int noteLines = lines(r.font(), tr("auto.note"), (int) w - 14);
            double top = card(x, w, 18 + VaultIso.SIZE + 2 + noteLines * 10 + 4, "card.automation");
            double ix = x + 7, iy = top + 16;
            // the drawing: one long box with a dashed seam for a double vault (run 2g); one setting covers both halves
            boolean dbl = isDouble();
            double hw = dbl ? VaultIso.DOUBLE : VaultIso.SINGLE;
            int edge = VaultSkin.alpha(VaultSkin.accent(s.tier()), s.tier() == VaultLogic.CHAOTIC ? 255 : 210);
            if (dbl) {
                r.texRect(VaultSkin.tex("iso_double"), ix + VaultIso.DOUBLE_X, iy + VaultIso.DOUBLE_Y, VaultIso.DOUBLE_W, VaultIso.DOUBLE_H);
                r.texRect(VaultSkin.tex("iso_double_edge"), ix + VaultIso.DOUBLE_X, iy + VaultIso.DOUBLE_Y, VaultIso.DOUBLE_W, VaultIso.DOUBLE_H, edge);
                r.drawString(tr("auto.double").getString(), ix, iy - 2, VaultSkin.dim(), false);
            } else {
                r.texRect(VaultSkin.tex("iso_single"), ix + VaultIso.BOX_X, iy + VaultIso.BOX_Y, VaultIso.BOX, VaultIso.BOX);
                r.texRect(VaultSkin.tex("iso_single_edge"), ix + VaultIso.BOX_X, iy + VaultIso.BOX_Y, VaultIso.BOX, VaultIso.BOX, edge);
            }
            for (int pass = 0; pass < 2; pass++)
                for (int rel = 0; rel < VaultSides.COUNT; rel++)
                    if (VaultSides.hidden(rel) == (pass == 0)) arrow(ix, iy, rel, v.sides()[rel], hw);
            hit(ix, iy, VaultIso.SIZE, VaultIso.SIZE, () -> {
                int rel = VaultIso.pick(mx - ix, my - iy, hw);
                if (rel < 0) return List.of(tr("auto.drawing"), tr("auto.drawing.info").withStyle(ChatFormatting.GRAY));
                return withHints(List.of(tr("side", sideName(rel), compass(rel)), modeName(v.sides()[rel], false).copy().withStyle(ChatFormatting.GOLD),
                        tr("side.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
            }, b -> {
                int rel = VaultIso.pick(mx - ix, my - iy, hw);
                if (rel < 0) s.show(tr("auto.pick_side"));
                else sendSide(rel, b == 1);
            });
            // the list
            double lx = ix + VaultIso.SIZE + 4, lw = x + w - 7 - lx;
            for (int rel = 0; rel < VaultSides.COUNT; rel++) {
                int m = v.sides()[rel], side = rel;
                double ry = iy + 4 + rel * 13;
                boolean hv = hover(lx, ry, lw, 12);
                r.rect(lx, ry, lw, 12, hv ? 0xFFFFFFFF : rel % 2 == 0 ? VaultSkin.ROW : VaultSkin.ROW_ALT);
                if (hv) r.rect(lx, ry, 1, 12, VaultSkin.accent(s.tier()));
                r.rect(lx + 3, ry + 4, 4, 4, VaultSkin.MODE[m]);
                String nm = sideName(rel).getString();
                r.drawString(nm, lx + 10, ry + 2, VaultSkin.text(), false);
                r.drawString(compass(rel), lx + 12 + r.font().width(nm), ry + 2, VaultSkin.dim(), false);
                String mode = modeName(m, true).getString();
                r.drawString(mode, lx + lw - 3 - r.font().width(mode), ry + 2, VaultSkin.MODE[m], false);
                hit(lx, ry, lw, 12, () -> withHints(List.of(tr("side", sideName(side), compass(side)), modeName(v.sides()[side], false).copy().withStyle(ChatFormatting.GOLD),
                        tr("side.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle()), b -> sendSide(side, b == 1));
            }
            // legend
            double gy = iy + 4 + 6 * 13 + 2, gx = lx;
            for (int m = 0; m < VaultLogic.MODES; m++) {
                String word = modeName(m, true).getString();
                r.rect(gx, gy + 3, 4, 4, VaultSkin.MODE[m]);
                r.drawString(word, gx + 6, gy + 1, VaultSkin.dim(), false);
                gx += 10 + r.font().width(word);
            }
            hit(lx, gy, lw, 10, () -> List.of(tr("auto.legend"), tr("auto.legend.info").withStyle(ChatFormatting.GRAY)), b -> s.show(tr("auto.legend.info")));
            wrap(r, tr("auto.note"), x + 7, iy + VaultIso.SIZE + 2, (int) w - 14, VaultSkin.dim(), noteLines);
        }

        /** One side's arrow: In points into the vault, Out away, Both both ways, Off a cross. Hidden sides are dashed. */
        private void arrow(double ox, double oy, int rel, int mode, double hw) {
            double[] a = VaultIso.arrow(rel, hw), n = VaultIso.normal(rel), l = VaultIso.label(rel, hw);
            int col = VaultSkin.MODE[VaultLogic.mode(mode)];
            boolean dashed = VaultSides.hidden(rel);
            if (mode == VaultLogic.OFF) {
                r.drawString("✕", ox + a[2] - 3, oy + a[3] - 4, col, true);
            } else {
                line(ox + a[0], oy + a[1], ox + a[2], oy + a[3], col, dashed);
                if (mode == VaultLogic.INSERT || mode == VaultLogic.BOTH) head(ox + a[0], oy + a[1], -n[0], -n[1], col);
                if (mode == VaultLogic.EXTRACT || mode == VaultLogic.BOTH) head(ox + a[2], oy + a[3], n[0], n[1], col);
            }
            String name = sideName(rel).getString();
            r.drawString(name, ox + l[0] - r.font().width(name) / 2.0, oy + l[1] - 4, VaultSkin.text(), false);
        }

        /** A 2 px line made of small squares (Brandon's renderer has no lines); dashed: 3 on, 2 off. */
        private void line(double x0, double y0, double x1, double y1, int col, boolean dashed) {
            double len = Math.hypot(x1 - x0, y1 - y0);
            for (double t = 0; t <= len; t += 1) {
                if (dashed && (int) t % 5 >= 3) continue;
                double f = len == 0 ? 0 : t / len;
                r.rect(x0 + (x1 - x0) * f - 1, y0 + (y1 - y0) * f - 1, 2, 2, col);
            }
        }

        /** A filled arrow head with its tip at (x, y) pointing along (dx, dy). */
        private void head(double x, double y, double dx, double dy, int col) {
            double px = -dy, py = dx;
            for (double t = 0; t <= 6; t += 0.5) {
                double half = t * 0.7;
                double cx = x - dx * t, cy = y - dy * t;
                for (double sdev = -half; sdev <= half; sdev += 0.75) r.rect(cx + px * sdev - 0.5, cy + py * sdev - 0.5, 1.2, 1.2, col);
            }
        }

        // -------------------------------------------------------------- run 2g: Upgrade cards

        /**
         * Settings > Upgrade cards: the channel's card slots (shared by every vault on it). Click an empty socket holding a
         * card to put it in; click a card to open its panel (setup, Take out, Close). Public channels hold none.
         */
        private void cardsCard(double x, double w) {
            VaultMenu.Cards c = s.menu.cards;
            VaultMenu.View v = s.view();
            boolean pub = v.scopeEnum() == VaultKey.Scope.PUBLIC;
            if (cardOpen >= 0 && c.card(cardOpen).isEmpty()) cardOpen = -1;
            Component hint = pub ? tr("cards.public") : tr("cards.info", c.sockets(), VaultLogic.MAX_CARDS, dev.restjack.draconicascension.vault.RiftVaults.tierName(s.tier()));
            double hx = x + 7 + VaultLogic.MAX_CARDS * 26 + 4;
            int hintLines = lines(r.font(), hint, (int) (x + w - 7 - hx));
            double row = Math.max(26, hintLines * 10 + 4);
            double panelH = cardOpen >= 0 ? panelHeight(c.card(cardOpen), w) : 0;
            double top = card(x, w, 18 + row + (panelH > 0 ? panelH + 4 : 0) + 4, "card.cards");
            double y = top + 18;
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
                int socket = i;
                double sx = x + 7 + i * 26;
                boolean locked = pub || i >= c.sockets();
                ItemStack card = c.card(i);
                // vanilla style (the owner, 2026-12-05): an inset bevel; a slot this channel lacks gets a red bar
                VaultSkin.plate(r, sx, y, 22, 22);
                r.texRect(VaultSkin.slot(), sx + 2, y + 2, 18, 18);
                if (locked && card.isEmpty()) for (int d = 3; d < 19; d++) r.rect(sx + d, y + 21 - d, 2, 1, 0xC0A03030);
                if (!card.isEmpty()) r.renderItem(card, sx + 3, y + 3);
                if (cardOpen == i) r.borderRect(sx - 1, y - 1, 24, 24, 1, 0, VaultSkin.accent2(s.tier()));
                else if (hover(sx, y, 22, 22)) r.rect(sx + 1, y + 1, 20, 20, 0x40FFFFFF);
                hit(sx, y, 22, 22, () -> socketTip(socket, card, locked, pub), b -> socketClick(socket, card, locked, pub));
            }
            wrap(r, hint, hx, y + 2, (int) (x + w - 7 - hx), VaultSkin.dim(), hintLines);
            if (panelH > 0) panel(x + 7, y + row + 4, w - 14, panelH, cardOpen, c.card(cardOpen));
        }

        private List<Component> socketTip(int socket, ItemStack card, boolean locked, boolean pub) {
            List<Component> l = new ArrayList<>();
            if (!card.isEmpty()) {
                l.add(card.getHoverName());
                l.addAll(ScreenKit.hints(KeyHints.of().click(V + "cards.open")));
            } else if (pub) {
                l.add(tr("cards.socket"));
                l.add(tr("cards.public").withStyle(ChatFormatting.GRAY));
            } else if (locked) {
                l.add(tr("cards.socket"));
                l.add(tr("cards.locked", socket + 1).withStyle(ChatFormatting.GRAY));
            } else {
                l.add(tr("cards.socket"));
                l.add(tr("cards.empty").withStyle(ChatFormatting.GRAY));
            }
            if (s.menu.cards.locked()[socket]) l.add(tr("cards.unreadable").withStyle(ChatFormatting.RED));
            return l;
        }

        private void socketClick(int socket, ItemStack card, boolean locked, boolean pub) {
            ItemStack carried = s.menu.getCarried();
            if (!carried.isEmpty()) {
                if (pub) {
                    s.show(tr("cards.public"));
                    return;
                }
                sendCard(VaultMenu.C_INSERT, socket, 0, 0, "");
                s.show(tr("cards.inserting", carried.getHoverName()));
                return;
            }
            if (card.isEmpty()) {
                s.show(tr(locked ? "cards.locked" : "cards.empty", socket + 1));
                return;
            }
            cardOpen = cardOpen == socket ? -1 : socket;
            s.show(tr(cardOpen >= 0 ? "cards.opened" : "cards.closed", card.getHoverName()));
        }

        private double panelHeight(ItemStack card, double w) {
            var c = dev.restjack.draconicascension.vault.VaultCardItem.card(card);
            if (c == null) return 0;
            return switch (c.kind()) {
                case STACK, COMPACTING, REMOTE_RANGE -> 18 + 2 * 10 + 6;
                case PUSH_PULL -> 18 + 14 + 14 + 14 + 12 + 6;
                case VOID -> 18 + 14 + 10 + 20 + 30 + 14 + 14 + 22 + 12 + 6;
            };
        }

        /** The open card's panel: its name, Take out and Close, then its own setup. */
        private void panel(double px, double py, double pw, double ph, int socket, ItemStack card) {
            var c = dev.restjack.draconicascension.vault.VaultCardItem.card(card);
            if (c == null) return;
            // the restyled page: a lighter inset row with the card's edge, the name in the heading colour
            r.borderRect(px, py, pw, ph, 1, VaultSkin.ROW, VaultSkin.CARD_EDGE);
            r.rect(px + 1, py + 1, 2, ph - 2, VaultSkin.accent(s.tier()));
            r.drawString(fit(r.font(), card.getHoverName().getString(), (int) pw - 120), px + 6, py + 4, VaultSkin.darker(VaultSkin.accent(s.tier()), 0.8F), false);
            // #103: a trimmed card name shows in full on hover
            if (Texts.trimmed(r.font(), card.getHoverName().getString(), (int) pw - 120))
                hit(px + 6, py + 2, pw - 120, 12, () -> List.of(card.getHoverName()), b -> s.show(card.getHoverName()));
            double cw = r.font().width(tr("cards.close")) + 10;
            pill(px + pw - 4 - cw, py + 3, tr("cards.close"), true, false, () -> List.of(tr("cards.close")), b -> {
                cardOpen = -1;
                s.show(tr("cards.closed", card.getHoverName()));
            });
            double tw = r.font().width(tr("cards.take")) + 10;
            pill(px + pw - 8 - cw - tw, py + 3, tr("cards.take"), true, false,
                    () -> List.of(tr("cards.take"), tr("cards.take.info").withStyle(ChatFormatting.GRAY)), b -> {
                        sendCard(VaultMenu.C_TAKE, socket, 0, 0, "");
                        s.show(tr("cards.taking", card.getHoverName()));
                    });
            double y = py + 18, kx = px + 5, iw = pw - 10;
            switch (c.kind()) {
                case STACK -> {
                    int mult = s.view().mult();
                    wrap(r, tr("cards.stack.info", NumberFormat.full(mult), NumberFormat.full(64L * mult)), kx, y, (int) iw, VaultSkin.dim(), 2);
                }
                case COMPACTING -> wrap(r, tr("cards.compacting.info"), kx, y, (int) iw, VaultSkin.dim(), 2);
                case REMOTE_RANGE -> wrap(r, tr("cards.remote_range.info"), kx, y, (int) iw, VaultSkin.dim(), 2);
                case PUSH_PULL -> pushPanel(kx, y, iw, socket, card);
                case VOID -> voidPanel(kx, y, iw, socket, card);
            }
        }

        /** A small segmented control; returns its width. */
        private double segments(double x, double y, Component[] names, int on, Supplier<List<Component>>[] tips, java.util.function.IntConsumer pick) {
            double sx = x;
            for (int i = 0; i < names.length; i++) {
                int idx = i;
                int sw = segment(sx, y, names[i], on == i, true);
                hit(sx, y, sw, 12, tips[i], b -> pick.accept(idx));
                sx += sw;
            }
            return sx - x;
        }

        @SuppressWarnings("unchecked")
        private void pushPanel(double kx, double y, double iw, int socket, ItemStack card) {
            var set = dev.restjack.draconicascension.vault.VaultCardItem.pushSetup(card);
            VaultMenu.Cards c = s.menu.cards;
            label("push.works", kx, y);
            double sx = kx + 60;
            segments(sx, y, new Component[]{tr("push.here"), tr("push.every")}, set.everyVault() ? 1 : 0,
                    new Supplier[]{() -> List.of(tr("push.here"), tr("push.here.info").withStyle(ChatFormatting.GRAY)),
                            () -> List.of(tr("push.every"), tr("push.every.info").withStyle(ChatFormatting.GRAY))}, i -> {
                        sendCard(VaultMenu.C_PP_EVERY, socket, i, 0, "");
                        s.show(tr(i == 1 ? "push.every" : "push.here"));
                    });
            y += 14;
            label("push.power", kx, y);
            segments(sx, y, new Component[]{tr("push.power.rift"), tr("push.power.cable")}, set.power(),
                    new Supplier[]{() -> List.of(tr("push.power.rift"), tr("push.power.rift.info").withStyle(ChatFormatting.GRAY)),
                            () -> List.of(tr("push.power.cable"), tr("push.power.cable.info").withStyle(ChatFormatting.GRAY))}, i -> {
                        sendCard(VaultMenu.C_PP_POWER, socket, i, 0, "");
                        s.show(tr("push.power." + dev.restjack.draconicascension.vault.VaultPushPull.POWER_NAMES[i]));
                    });
            y += 14;
            if (set.power() == dev.restjack.draconicascension.vault.VaultPushPull.RIFT) {
                label("push.channel", kx, y);
                String name = tr("push.channel.none").getString();
                int at = -1;
                for (int i = 0; i < c.power().size(); i++) if (c.power().get(i).id().equals(set.channel())) at = i;
                if (at >= 0) name = c.power().get(at).name();
                else if (set.channel() != null) name = tr("push.channel.other").getString();
                int cur = at;
                r.texRect(VaultSkin.tex("icon_power_rift"), sx, y, 12, 12);
                String shown = name;
                pill(sx + 14, y, Component.literal(fit(r.font(), name, (int) (iw - 80))), true, false,
                        () -> {
                            // #103: the full channel name when the pill trims it
                            List<Component> tip = new ArrayList<>(List.of(tr("push.channel")));
                            tip.addAll(Texts.fullIfTrimmed(r.font(), shown, (int) (iw - 80)));
                            tip.add(tr("push.channel.info").withStyle(ChatFormatting.GRAY));
                            return withHints(tip, KeyHints.of().click(ChannelList.P_OPEN).rightClick(KeyHints.BACK));
                        },
                        b -> {
                            List<VaultMenu.PowerChannel> l = c.power();
                            boolean back = b == 1 || Minecraft.getInstance().hasShiftDown();
                            if (!back) { // #93: click opens the shared channel list; right-click steps back as before
                                JsonArray rows = new JsonArray();
                                for (VaultMenu.PowerChannel pc : l) {
                                    JsonObject row = new JsonObject();
                                    row.addProperty(ChannelRows.ID, pc.id().toString());
                                    row.addProperty(ChannelRows.NAME, pc.name());
                                    rows.add(row);
                                }
                                ChannelPicker.open(tr("push.channel"), rows, set.channel() == null ? "" : set.channel().toString(), row -> {
                                    String id = row.get(ChannelRows.ID).getAsString();
                                    sendCard(VaultMenu.C_PP_CHANNEL, socket, 0, 0, id);
                                    s.show(id.isEmpty() ? tr("push.channel.none") : tr("push.channel.sent", row.get(ChannelRows.NAME).getAsString()));
                                });
                                return;
                            }
                            // the list plus "none" at its end
                            int n = l.size() + 1, i = cur < 0 ? l.size() : cur;
                            int next = Math.floorMod(i + (back ? -1 : 1), n);
                            String id = next < l.size() ? l.get(next).id().toString() : "";
                            sendCard(VaultMenu.C_PP_CHANNEL, socket, 0, 0, id);
                            s.show(next < l.size() ? tr("push.channel.sent", l.get(next).name()) : tr("push.channel.none"));
                        });
            } else {
                r.texRect(VaultSkin.tex("icon_power_cable"), sx, y, 12, 12);
                r.drawString(tr("push.cable.hint").getString(), sx + 14, y + 2, VaultSkin.dim(), false);
            }
            y += 14;
            String state = !c.hereIsThis() ? tr("push.state.not_here").getString()
                    : tr("push.state." + (c.pushState() == 2 ? "waiting" : c.pushState() == 1 ? "working" : "idle")).getString();
            String power = tr("push.stored", NumberFormat.full(c.energy()), NumberFormat.full(c.energyMax())).getString();
            r.drawString(fit(r.font(), power + " · " + state, (int) iw), kx, y + 2, c.pushState() == 2 ? VaultSkin.RED : VaultSkin.dim(), false);
            hit(kx, y, iw, 12, () -> List.of(tr("push.stored", NumberFormat.full(c.energy()), NumberFormat.full(c.energyMax())),
                    tr("push.cost").withStyle(ChatFormatting.GRAY)), b -> s.show(tr("push.cost")));
        }

        @SuppressWarnings("unchecked")
        private void voidPanel(double kx, double y, double iw, int socket, ItemStack card) {
            var set = dev.restjack.draconicascension.vault.VaultCardItem.voidSetup(card);
            VaultMenu.Cards c = s.menu.cards;
            label("void.when", kx, y);
            double sx = kx + 60;
            segments(sx, y, new Component[]{tr("void.always"), tr("void.when_full")}, set.mode(),
                    new Supplier[]{() -> List.of(tr("void.always"), tr("void.always.info").withStyle(ChatFormatting.GRAY)),
                            () -> List.of(tr("void.when_full"), tr("void.when_full.info").withStyle(ChatFormatting.GRAY))}, i -> {
                        sendCard(VaultMenu.C_VOID_MODE, socket, i, 0, "");
                        s.show(tr(i == 1 ? "void.when_full" : "void.always"));
                    });
            y += 14;
            r.drawString(fit(r.font(), tr(set.mode() == 1 ? "void.when_full.info" : "void.always.info").getString(), (int) iw), kx, y, VaultSkin.dim(), false);
            y += 10;
            // 9 item boxes (click with an item, right-click clears; JEI drags here)
            for (int i = 0; i < dev.restjack.draconicascension.vault.VaultVoid.ITEMS; i++) {
                int idx = i;
                double bx = kx + i * 18, by = y;
                r.texRect(VaultSkin.slot(), bx, by, 18, 18);
                boolean has = i < set.items().size();
                if (has) r.renderItem(VaultItemIcons.stack(set.items().get(i)), bx + 1, by + 1);
                if (hover(bx, by, 18, 18)) r.rect(bx + 1, by + 1, 16, 16, 0x50FFFFFF);
                filterBoxes.add(new double[]{bx, by, 18, 18, 100 + i});
                hit(bx, by, 18, 18, () -> has ? List.of(VaultMenu.itemName(set.items().get(idx)), tr("filter.box.remove").withStyle(ChatFormatting.GRAY))
                        : List.of(tr("void.box"), tr("filter.box.info").withStyle(ChatFormatting.GRAY)), b -> {
                    if (b == 1) {
                        if (idx < set.items().size()) {
                            sendCard(VaultMenu.C_VOID_REMOVE, socket, idx, 0, "");
                            s.show(tr("filter.removing", VaultMenu.itemName(set.items().get(idx))));
                        }
                        return;
                    }
                    ItemStack carried = s.menu.getCarried();
                    if (carried.isEmpty()) {
                        s.show(Component.translatable("vault.draconicascension.msg.filter_hold"));
                        return;
                    }
                    sendCard(VaultMenu.C_VOID_HELD, socket, Math.min(idx, set.items().size()), 0, "");
                    s.show(tr("filter.adding", carried.getHoverName()));
                });
            }
            y += 20;
            // tag and mod chips, then the field to add one
            double fx = kx;
            for (int i = 0; i < set.chips().size() && i < 4; i++) {
                String ch = set.chips().get(i);
                int tw = r.font().width(ch) + 16, idx = i;
                r.borderRect(fx, y, tw, 12, 1, VaultSkin.ROW, VaultSkin.CARD_EDGE);
                r.drawString(ch, fx + 4, y + 2, VaultSkin.text(), false);
                r.drawString("✕", fx + tw - 9, y + 2, hover(fx + tw - 10, y, 10, 12) ? 0xFFD03030 : 0xFF808080, false);
                hit(fx, y, tw, 12, () -> List.of(Component.literal(ch), tr("chip.remove").withStyle(ChatFormatting.DARK_GRAY)), b -> {
                    sendCard(VaultMenu.C_VOID_UNCHIP, socket, idx, 0, "");
                    s.show(tr("chip.removing", ch));
                });
                fx += tw + 3;
                if (fx > kx + iw - 60) break;
            }
            double fw = Math.min(150, kx + iw - fx);
            if (set.chips().size() < VaultFilter.CHIPS && fw >= 40) {
                voidChipShown = true;
                vChipX = fx - xMin();
                vChipY = y - yMin();
                vChipW = fw;
                textBox(fx, y, fw);
            }
            y += 16;
            if (set.chips().size() > 4) {
                r.drawString(tr("void.more_chips", set.chips().size() - 4).getString(), kx, y - 2, VaultSkin.dim(), false);
            }
            y += 14 - 0;
            // quick picks and the safety switch
            double colW = iw / 2;
            toggle(kx, y, colW, "void.unstackable", set::unstackable, () -> sendCard(VaultMenu.C_VOID_FLAG, socket, 0, set.unstackable() ? 0 : 1, ""));
            toggle(kx + colW, y, colW, "void.damaged", set::damaged, () -> sendCard(VaultMenu.C_VOID_FLAG, socket, 1, set.damaged() ? 0 : 1, ""));
            y += 13;
            toggle(kx, y, iw, "void.keep_enchanted", set::keepEnchanted, () -> sendCard(VaultMenu.C_VOID_FLAG, socket, 2, set.keepEnchanted() ? 0 : 1, ""));
            y += 14;
            // Recently destroyed: the last 9, click to take one stack back
            label("void.tray", kx, y);
            double tx = kx + 80;
            for (int i = 0; i < dev.restjack.draconicascension.vault.VaultVoid.TRAY; i++) {
                int idx = i;
                double bx = tx + i * 18;
                if (bx + 18 > kx + iw) break;
                r.texRect(VaultSkin.slot(), bx, y, 18, 18);
                r.rect(bx + 1, y + 1, 16, 16, 0x30C03030); // the tray's slots are tinted red
                ItemStack t = i < c.tray().size() ? c.tray().get(i) : ItemStack.EMPTY;
                if (!t.isEmpty()) {
                    r.renderItem(t, bx + 1, y + 1);
                    if (t.getCount() > 1) {
                        String n = NumberFormat.shortNum(t.getCount());
                        r.drawString(n, bx + 17 - r.font().width(n), y + 9, 0xFFFFFFFF, true);
                    }
                }
                hit(bx, y, 18, 18, () -> t.isEmpty() ? List.of(tr("void.tray"), tr("void.tray.info").withStyle(ChatFormatting.GRAY))
                        : withHints(List.of(t.getHoverName().copy().append(" ×" + NumberFormat.full(t.getCount()))), KeyHints.of().click(V + "void.tray.take")), b -> {
                    if (t.isEmpty()) return;
                    sendCard(VaultMenu.C_TRAY, socket, idx, 0, "");
                    s.show(tr("void.tray.taking", t.getHoverName()));
                });
            }
            y += 22;
            r.drawString(fit(r.font(), tr("void.today", NumberFormat.full(c.destroyedToday())).getString() + " · " + tr("void.hand").getString(), (int) iw),
                    kx, y, VaultSkin.dim(), false);
        }

        private boolean isDouble() {
            var lvl = Minecraft.getInstance().level;
            if (lvl == null || s.menu.pos == null) return false;
            var st = lvl.getBlockState(s.menu.pos);
            return st.hasProperty(dev.restjack.draconicascension.vault.VaultBlock.TYPE)
                    && st.getValue(dev.restjack.draconicascension.vault.VaultBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
        }

        private void filterCard(double x, double w) {
            VaultFilter f = s.menu.filter;
            Component hint = tr(f.block ? "filter.block.info" : "filter.allow.info");
            int hintLines = lines(r.font(), hint, (int) w - 14);
            // chips flow, then the add field
            double cw = w - 14;
            double chipsH = 12;
            double rowX = 0;
            for (String c : f.chips) {
                double tw = r.font().width(c) + 16;
                if (rowX + tw > cw) {
                    rowX = 0;
                    chipsH += 14;
                }
                rowX += tw + 3;
            }
            double heldW = r.font().width(FilterEditor.heldLabel()) + 10;
            if (f.chips.size() < VaultFilter.CHIPS && rowX + 90 + heldW + 3 > cw) chipsH += 14;
            int dropLines = lines(r.font(), tr("filter.drop"), (int) w - 14);
            double h = 18 + 14 + hintLines * 10 + 2 + 38 + 4 + chipsH + 4 + dropLines * 10 + 4;
            double top = card(x, w, h, "card.filter");
            double kx = x + 7, y = top + 18;
            // allow / block
            double sx = kx;
            for (int i = 0; i < 2; i++) {
                boolean block = i == 1, on = f.block == block;
                Component name = FilterEditor.modeName(block ? FilterList.Mode.DENY : FilterList.Mode.ALLOW);
                int sw = segment(sx, y, name, on, true);
                hit(sx, y, sw, 12, () -> FilterEditor.modeTip(block ? FilterList.Mode.DENY : FilterList.Mode.ALLOW, s.menu.filter.block == block,
                        tr(block ? "filter.block.info" : "filter.allow.info")), b -> {
                    s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_MODE).writeByte(block ? 1 : 0));
                    s.show(tr(block ? "filter.block.sent" : "filter.allow.sent"));
                });
                sx += sw;
            }
            String count = FilterEditor.countSplit(f.items.size(), VaultFilter.ITEMS, f.chips.size(), VaultFilter.CHIPS).getString();
            r.drawString(count, x + w - 7 - r.font().width(count), y + 2, VaultSkin.dim(), false);
            y += 14;
            wrap(r, hint, kx, y, (int) w - 14, VaultSkin.dim(), hintLines);
            y += hintLines * 10 + 2;
            // 18 boxes
            for (int i = 0; i < VaultFilter.ITEMS; i++) {
                int idx = i;
                double bx = kx + (i % 9) * 18, by = y + (i / 9) * 18;
                r.texRect(VaultSkin.slot(), bx, by, 18, 18);
                boolean has = i < f.items.size();
                if (has) r.renderItem(VaultItemIcons.stack(f.items.get(i)), bx + 1, by + 1);
                if (hover(bx, by, 18, 18)) r.rect(bx + 1, by + 1, 16, 16, 0x50FFFFFF);
                filterBoxes.add(new double[]{bx, by, 18, 18, i});
                hit(bx, by, 18, 18, () -> has ? List.of(VaultMenu.itemName(f.items.get(idx)), tr("filter.box.remove").withStyle(ChatFormatting.GRAY))
                        : List.of(tr("filter.box"), tr("filter.box.info").withStyle(ChatFormatting.GRAY)), b -> filterClick(idx, b, f));
            }
            y += 38;
            // chips
            double fx = kx;
            for (int i = 0; i < f.chips.size(); i++) {
                String c = f.chips.get(i);
                int tw = r.font().width(c) + 16, idx = i;
                if (fx + tw > kx + cw) {
                    fx = kx;
                    y += 14;
                }
                r.borderRect(fx, y, tw, 12, 1, VaultSkin.ROW, VaultSkin.CARD_EDGE);
                r.drawString(c, fx + 4, y + 2, VaultSkin.text(), false);
                boolean hx = hover(fx + tw - 10, y, 10, 12);
                r.drawString("✕", fx + tw - 9, y + 2, hx ? 0xFFD03030 : 0xFF808080, false);
                hit(fx, y, tw, 12, () -> FilterEditor.entryTip(c, FilterList.MODS_AND_TAGS, tr(c.startsWith("#") ? "chip.tag" : "chip.mod"),
                        KeyHints.of().click(FilterEditor.HINT_REMOVE)), b -> {
                    s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_UNCHIP).writeByte(idx));
                    s.show(tr("chip.removing", c));
                });
                fx += tw + 3;
            }
            if (f.chips.size() < VaultFilter.CHIPS) {
                if (fx + 90 + heldW + 3 > kx + cw) {
                    fx = kx;
                    y += 14;
                }
                fx += pill(fx, y, FilterEditor.heldLabel(), true, false, () -> held.tooltip(s.menu.getCarried()), this::heldClick) + 3;
                chipShown = true;
                double fw = Math.min(140, kx + cw - fx);
                chipX = fx - x;
                chipY = y - yMin();
                chipW = fw;
                textBox(fx, y, fw);
            }
            y += 16;
            wrap(r, tr("filter.drop"), kx, y, (int) w - 14, VaultSkin.dim(), dropLines);
        }

        /** The "+ held item" picker: Click adds the shown choice, Right-click shows the next, Shift-click adds the mod. */
        private void heldClick(int button) {
            ItemStack carried = s.menu.getCarried();
            if (button == 1) {
                held.next(carried);
                s.show(held.said(carried));
                return;
            }
            String e = Minecraft.getInstance().hasShiftDown() ? held.mod(carried) : held.current(carried);
            if (e == null) {
                s.show(FilterEditor.heldEmpty());
                return;
            }
            if (FilterList.kind(e, FilterList.ITEMS) == FilterList.Kind.ITEM) {
                VaultFilter f = s.menu.filter;
                s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_HELD).writeByte(f.items.size()));
            } else s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_CHIP).writeByte(0).writeUtf(e, 256));
            s.show(tr("filter.adding", FilterEditor.describe(e, FilterList.ITEMS)));
        }

        private void filterClick(int idx, int button, VaultFilter f) {
            ItemStack carried = s.menu.getCarried();
            if (button == 1) {
                if (idx < f.items.size()) {
                    s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_REMOVE).writeByte(idx));
                    s.show(tr("filter.removing", VaultMenu.itemName(f.items.get(idx))));
                } else s.show(Component.translatable("vault.draconicascension.msg.filter_empty"));
                return;
            }
            if (carried.isEmpty()) {
                s.show(Component.translatable("vault.draconicascension.msg.filter_hold"));
                return;
            }
            int at = Math.min(idx, f.items.size());
            s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_HELD).writeByte(at));
            s.show(tr("filter.adding", carried.getHoverName()));
        }

        private void vaultsCard(double x, double w) {
            List<VaultNetwork.VaultEntry> list = s.menu.vaults;
            int hintLines = lines(r.font(), tr("vaults.info"), (int) w - 14);
            double h = 18 + hintLines * 10 + 2 + Math.max(1, list.size()) * 13 + 4;
            double top = card(x, w, h, "card.vaults");
            wrap(r, tr("vaults.info"), x + 7, top + 18, (int) w - 14, VaultSkin.dim(), hintLines);
            double y = top + 18 + hintLines * 10 + 2;
            if (list.isEmpty()) r.drawString(tr("vaults.none").getString(), x + 7, y + 2, VaultSkin.dim(), false);
            int row = 0;
            for (VaultNetwork.VaultEntry e : list) {
                boolean here = s.menu.pos != null && e.hasPos() && e.x() == s.menu.pos.getX() && e.y() == s.menu.pos.getY() && e.z() == s.menu.pos.getZ();
                String name = here ? tr("vaults.here").getString() : e.name().isEmpty() ? tr("vaults.unnamed").getString() : e.name();
                String dim = e.dimension().contains(":") ? e.dimension().substring(e.dimension().indexOf(':') + 1) : e.dimension();
                String where = e.hasPos() ? dim + " · " + e.x() + ", " + e.y() + ", " + e.z() : dim;
                double rx = x + 7, rw = w - 14;
                r.rect(rx, y, rw, 12, row++ % 2 == 0 ? VaultSkin.ROW : VaultSkin.ROW_ALT);
                int pingW = r.font().width(tr("vaults.ping")) + 10;
                double nameW = Math.min(r.font().width(name), (rw - pingW - 8) * 0.45);
                r.drawString(fit(r.font(), name, (int) nameW), rx + 3, y + 2, here ? VaultSkin.darker(VaultSkin.accent(s.tier()), 0.8F) : VaultSkin.text(), false);
                r.drawString(fit(r.font(), where, (int) (rw - pingW - 12 - nameW)), rx + 8 + nameW, y + 2, VaultSkin.dim(), false);
                hit(rx, y, rw - pingW - 2, 12, () -> List.of(Component.literal(name), Component.literal(where).withStyle(ChatFormatting.GRAY),
                        tr(e.hasPos() ? (e.loaded() ? "vaults.loaded" : "vaults.unloaded") : "vaults.hidden").withStyle(ChatFormatting.DARK_GRAY)),
                        b -> s.show(Component.literal(name + " · " + where)));
                // shared Locate (#91): the server makes the vault shimmer for 30 s; with a shown position, also the outline and waypoint
                BlockPos at = e.hasPos() ? new BlockPos(e.x(), e.y(), e.z()) : null;
                if (!here) pill(rx + rw - pingW, y, tr("vaults.ping"), e.loaded(), false,
                        () -> LocateButton.tooltip(at != null && LocateButton.isOn(e.dimension(), at), tr("vaults.ping.info").withStyle(ChatFormatting.GRAY)), b -> {
                            s.menu.sendPacketToServer(VaultMenu.PKT_PING, p -> p.writeUtf(e.member(), 512));
                            s.show(at == null ? tr("vaults.ping.sent", name)
                                    : LocateButton.click(e.dimension(), s.menu.pos != null ? s.menu.pos : at, at, Component.literal(name)));
                        });
                y += 13;
            }
        }

        private void footer(double x, double w) {
            double top = cy, y = top + 2;
            double fx = x + 3;
            fx += pill(fx, y, tr("copy"), true, false, () -> List.of(tr("copy"), tr("copy.info").withStyle(ChatFormatting.GRAY)), b -> {
                clipSides = s.view().sides().clone();
                clipFilter = s.menu.filter;
                s.show(tr("copy.done"));
            }) + 3;
            boolean canPaste = clipSides != null;
            pill(fx, y, tr("paste"), canPaste, false, () -> List.of(tr("paste"), tr(canPaste ? "paste.info" : "paste.none").withStyle(ChatFormatting.GRAY)), b -> {
                if (clipSides == null) {
                    s.show(tr("paste.none"));
                    return;
                }
                int[] sides = clipSides;
                VaultFilter f = clipFilter == null ? VaultFilter.EMPTY : clipFilter;
                s.menu.sendPacketToServer(VaultMenu.PKT_PASTE, p -> {
                    for (int i = 0; i < VaultSides.COUNT; i++) p.writeByte(sides[i]);
                    VaultMenu.writeFilter(p, f);
                });
                s.show(tr("paste.sent"));
            });
            boolean confirming = System.currentTimeMillis() - resetAsked < 3000;
            MutableComponent label = tr(confirming ? "reset.confirm" : "reset");
            double rw = r.font().width(label) + 10;
            pill(x + w - 3 - rw, y, label, true, true, () -> List.of(tr("reset"), tr("reset.info").withStyle(ChatFormatting.GRAY)), b -> {
                if (System.currentTimeMillis() - resetAsked < 3000) {
                    resetAsked = 0;
                    s.menu.sendPacketToServer(VaultMenu.PKT_RESET, p -> {});
                    s.show(tr("reset.sent"));
                } else {
                    resetAsked = System.currentTimeMillis();
                    s.show(tr("reset.ask"));
                }
            });
            cy = top + 18;
        }
    }
}
