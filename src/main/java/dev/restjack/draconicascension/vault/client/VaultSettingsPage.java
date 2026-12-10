package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ui.ScreenClock;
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
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesPicker;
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
 * band. Channel (name, colours, scope), Screen (this player's switches; the message one is DA-wide, #130), Automation
 * (the isometric vault: click a side to cycle Off, In, Out, Both), Filter (Allow or Block list, 18 items, tag and mod
 * chips; JEI drags here), Vaults on this channel (the Locate eye, #91 / #130), Controls (the hidden clicks and keys,
 * #130) and Copy / Paste / Reset. Opened remotely (rule A), only Screen, the vault list and Controls show.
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
    /** #296, screen export only: the heading key of a card the page scrolls to (null: none). */
    private String showCard;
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
    /** The sides picker, made on first draw. */
    private SidesPicker picker;
    private static VaultFilter clipFilter;

    VaultSettingsPage(VaultScreen screen, GuiElement<?> root) {
        this.s = screen;
        frame = new Frame(root);
        scroll = new GuiScrolling(frame);
        scroll.constrain(LEFT, relative(frame.get(LEFT), 0)).constrain(TOP, relative(frame.get(TOP), 0))
                .constrain(RIGHT, relative(frame.get(RIGHT), -8)).constrain(BOTTOM, relative(frame.get(BOTTOM), 0));
        // a thin bar (6 px, vanilla's list scroller width), not the 8 px one the owner found too thick
        var bar = dev.restjack.draconicascension.ui.FlatButton.scrollBar(frame, Axis.Y); // #196: the flat 2 px bar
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
        f.setMaxLength(max).setTextState(TextState.create(get, set)).setSuggestion(() -> tr(hint)).setShadow(false).setTextColor(VaultSkin::text)
                .setSuggestionColour(dev.restjack.draconicascension.ui.FlatButton::hint).setSuggestionShadow(false); // #235
        f.setTooltip(() -> List.of(tr(hint + ".tip"), tr(hint + ".info").withStyle(ChatFormatting.GRAY)));
        return f;
    }

    GuiElement<?> container() {
        return frame;
    }

    /**
     * #296, screen export only: after each draw the page scrolls so the card with this heading key (e.g.
     * {@code "card.screen"}) shows from its top ({@link dev.restjack.draconicascension.export.ExportScroll}).
     */
    void exportShowCard(String heading) {
        showCard = heading;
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
        VaultScreen.reopenSettingsUntil = ScreenClock.millis() + 5000;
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
        VaultScreen.reopenSettingsUntil = ScreenClock.millis() + 5000;
        s.menu.sendPacketToServer(VaultMenu.PKT_SCOPE, b -> b.writeByte(to));
        s.show(tr("scope.sent", VaultNetwork.scopeName(VaultKey.Scope.of(to))));
    }

    /**
     * The sides picker (#87, shared with every block that has side settings), with the vault's box textures and card
     * colours. Sides are saved from the latch (relative); the server checks who may change them.
     */
    private SidesPicker sidesPicker() {
        if (picker != null) return picker;
        SidesPicker.Host host = new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return s.view().sides()[side];
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                s.menu.sendPacketToServer(VaultMenu.PKT_SIDE, b -> b.writeByte(side).writeByte(code));
                return true;
            }

            @Override
            public void say(Component message) {
                s.show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[SideControl.VAULT.code(mode)]);
            }

            @Override
            public List<Component> notes() {
                return List.of(tr("side.info"));
            }
        };
        SidesPicker.Look look = new SidesPicker.Look(VaultSkin::text, VaultSkin::dim, VaultSkin::row, VaultSkin::rowAlt,
                () -> 0xFFFFFFFF, () -> VaultSkin.accent(s.tier()), (r, ox, oy, iso, hw) -> {
            int edge = VaultSkin.alpha(VaultSkin.accent(s.tier()), s.tier() == VaultLogic.CHAOTIC ? 255 : 210);
            if (hw > SidesIso.SINGLE) {
                r.texRect(VaultSkin.tex("iso_double"), ox + VaultIso.DOUBLE_X, oy + VaultIso.DOUBLE_Y, VaultIso.DOUBLE_W, VaultIso.DOUBLE_H);
                r.texRect(VaultSkin.tex("iso_double_edge"), ox + VaultIso.DOUBLE_X, oy + VaultIso.DOUBLE_Y, VaultIso.DOUBLE_W, VaultIso.DOUBLE_H, edge);
            } else {
                r.texRect(VaultSkin.tex("iso_single"), ox + VaultIso.BOX_X, oy + VaultIso.BOX_Y, VaultIso.BOX, VaultIso.BOX);
                r.texRect(VaultSkin.tex("iso_single_edge"), ox + VaultIso.BOX_X, oy + VaultIso.BOX_Y, VaultIso.BOX, VaultIso.BOX, edge);
            }
        });
        picker = SidesPicker.fromFront(SideControl.VAULT, host, () -> s.view().facing()).iso(VaultIso.ISO).look(look)
                .halfWidth(() -> cards.isDouble() ? SidesIso.DOUBLE : SidesIso.SINGLE)
                .at(() -> s.menu == null ? null : s.menu.pos, dev.restjack.draconicascension.ui.SidesNet.Flow.ITEMS); // 3D view (#182)
        return picker;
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

    /** A mode pill's height and a vault list row's (style guide 1b: rows 18 px or more). */
    private static final int STRIP_H = 12, VROW = 18;

    /** Every card, drawn top to bottom. */
    private class Cards extends VaultPanel {
        int total = 400;
        private GuiRender r;
        private double cy;

        Cards(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        // the sides picker's 3D view (#182): drag to turn, release to click a face, wheel to zoom
        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            if (picker != null) picker.mouseMoved(mouseX, mouseY);
            super.mouseMoved(mouseX, mouseY);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button, boolean consumed) {
            if (picker != null && picker.release(mouseX, mouseY, button)) dev.restjack.draconicascension.ui.UiSounds.Client.click();
            return super.mouseReleased(mouseX, mouseY, button, consumed);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            return isMouseOver() && picker != null && picker.scroll(mouseX, mouseY, scrollY);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            this.r = r;
            filterBoxes.clear();
            chipShown = false;
            voidChipShown = false;
            cy = y + 2;
            drawY = y;
            shownTop = -1;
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
            controlsCard(x, w);
            if (s.controls()) footer(x, w);
            total = (int) Math.ceil(cy - y + 2);
            if (shownTop >= 0) scroll.scrollState(Axis.Y).setPos(dev.restjack.draconicascension.export.ExportScroll.toShow(shownTop, total, scroll.ySize()));
        }

        /** #296: the top of the card {@link #exportShowCard} names, from the page's top, as last drawn (-1: none). */
        private double shownTop = -1, drawY;

        /** Starts a card of height {@code h} at the current y: plate and heading. Returns its top. */
        private double card(double x, double w, double h, String heading) {
            double top = cy;
            if (heading.equals(showCard)) shownTop = top - drawY;
            VaultSkin.card(r, x + 1, top, w - 2, h);
            r.rect(x + 7, top + 5, 2, 9, VaultSkin.accent(s.tier()));
            r.drawString(tr(heading).getString(), x + 12, top + 6, VaultSkin.accent2(s.tier()), false);
            r.rect(x + 7, top + 15, w - 14, 1, dev.restjack.draconicascension.ui.FlatButton.divider());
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
            int col = dev.restjack.draconicascension.ui.FlatButton.face(r, x, y, tw, 12, hv, false, enabled);
            if (enabled && danger) col = VaultSkin.on(VaultSkin.RED); // the audit: a readable red on the flat button
            r.drawString(text.getString(), x + 5, y + 2, col, false);
            hit(x, y, tw, 12, tip, click);
            return tw;
        }

        /** A tag or mod chip with its remove cross (#196: flat, the list colours). */
        private void chip(double x, double y, double w, String text, boolean crossHover) {
            dev.restjack.draconicascension.ui.FlatButton.rounded(r, x, y, w, 12, dev.restjack.draconicascension.ui.ListColours.bg(),
                    dev.restjack.draconicascension.ui.ListColours.edge());
            r.drawString(text, x + 4, y + 2, dev.restjack.draconicascension.ui.ListColours.text(), false);
            dev.restjack.draconicascension.ui.FlatButton.cross(r, x + w - 10, y + 3, 6,
                    crossHover ? VaultSkin.on(VaultSkin.RED) : dev.restjack.draconicascension.ui.ListColours.dim());
        }

        private void sendScopeClick(int to) {
            sendScope(to);
        }

        private void textBox(double x, double y, double w) {
            VaultSkin.field(r, x, y, w, 12, false);
        }

        /**
         * #196: a mode pill ({@link dev.restjack.draconicascension.ui.SegmentStrip}, scope, allow / deny, the cards'
         * choices) with a hit per part; returns its width. {@code usable} false greys every part but the picked one.
         */
        private double strip(double x, double y, List<Component> names, int on, boolean usable, java.util.function.IntFunction<List<Component>> tip,
                              java.util.function.IntConsumer pick) {
            var font = r.font();
            double sw = dev.restjack.draconicascension.ui.SegmentStrip.widthOf(font, names);
            int hv = hover(x, y, sw, STRIP_H) ? dev.restjack.draconicascension.ui.SegmentStrip.partAt(font, x, sw, names, mx) : -1;
            dev.restjack.draconicascension.ui.SegmentStrip.draw(r, font, x, y, sw, STRIP_H, names, on, hv, k -> usable || k == on, -1);
            double px = x;
            for (int i = 0; i < names.size(); i++) {
                int idx = i;
                double pw = font.width(names.get(i)) + 2 * dev.restjack.draconicascension.ui.SegmentStrip.PAD;
                hit(px, y, pw, STRIP_H, () -> tip.apply(idx), b -> pick.accept(idx));
                px += pw;
            }
            return sw;
        }

        /** A house-style switch with its label; the whole row is the hit. */
        private void toggle(double x, double y, double w, String key, BooleanSupplier state, Runnable flip) {
            boolean on = state.getAsBoolean();
            VaultSkin.toggle(r, x, y + 1, on, hover(x, y, w, 12));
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
            int fillLines = Math.min(2, lines(r.font(), s.fillLine(), (int) w - 14)); // #207: wraps, never cut
            double top = card(x, w, 20 + 8 + (fillLines + 1) * 10 + 4, "card.storage");
            double bx = x + 7, by = top + 20, bw = w - 14;
            VaultSkin.track(r, bx, by, bw, 6);
            int filled = v.slots() <= 0 ? 0 : (int) Math.max(1, Math.round((bw - 2) * Math.min(1.0, v.used() / (double) v.slots())));
            if (v.used() > 0) r.gradientFillH(bx + 1, by + 1, bx + 1 + filled, by + 5, VaultSkin.accent(s.tier()), VaultSkin.accent2(s.tier()));
            hit(bx, by - 2, bw, 10, () -> {
                List<Component> l = new ArrayList<>(List.of(s.fillLine()));
                var note = s.slotsNote(); // #218: why the slots are doubled, in words
                if (note != null) l.add(note.withStyle(ChatFormatting.GRAY));
                l.add(tr("fill.why").withStyle(ChatFormatting.DARK_GRAY));
                return l;
            }, b -> s.show(s.fillLine()));
            wrap(r, s.fillLine(), bx, by + 9, (int) bw, VaultSkin.text(), fillLines);
            r.drawString(fit(r.font(), tr("fill.items", NumberFormat.full(v.items())).getString(), (int) bw), bx, by + 9 + fillLines * 10, VaultSkin.dim(), false);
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
                int dye = 0xFF000000 | VaultScreen.dyeRgb(shownColour(i)); // #196: the flat swatch
                dev.restjack.draconicascension.ui.FlatButton.rounded(r, sx, top + 34, 22, 12, dye, open || hv ? VaultSkin.text() : dev.restjack.draconicascension.ui.FlatButton.darker(dye));
                r.rect(sx + 2, top + 35, 18, 1, 0x40FFFFFF);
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
                    int dye = 0xFF000000 | VaultScreen.dyeRgb(c);
                    dev.restjack.draconicascension.ui.FlatButton.rounded(r, px, py, 16, 10, dye, on || hv ? VaultSkin.text() : dev.restjack.draconicascension.ui.FlatButton.darker(dye));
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
            List<Component> scopes = new ArrayList<>();
            for (VaultKey.Scope sc : VaultKey.Scope.values()) scopes.add(VaultNetwork.scopeName(sc));
            strip(vx, top + 50, scopes, v.scope(), v.mayScope(), k -> {
                VaultKey.Scope sc = VaultKey.Scope.values()[k];
                return List.of(tr("scope", VaultNetwork.scopeName(sc)), tr("scope." + sc.id() + ".info").withStyle(ChatFormatting.GRAY),
                        tr(v.mayScope() ? "scope.info" : "scope.owner_only", v.vaultOwnerName()).withStyle(ChatFormatting.DARK_GRAY));
            }, this::sendScopeClick);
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
            String[] keys = {"craft", "memory", "name_in_title", "status_line", "popups"};
            double colW = (w - 14) / 2;
            boolean fits = true; // #207: one column when a name would be cut in two
            for (String k : keys) fits &= r.font().width(tr(k)) <= colW - 26;
            boolean two = fits;
            int rows = two ? 3 : keys.length;
            double top = card(x, w, 18 + rows * 15 + 2, "card.screen");
            double cw = two ? colW : w - 14;
            java.util.function.IntFunction<double[]> at = i -> two ? new double[]{x + 7 + i % 2 * colW, top + 18 + i / 2 * 15}
                    : new double[]{x + 7, top + 18 + i * 15};
            double[] p0 = at.apply(0), p1 = at.apply(1), p2 = at.apply(2), p3 = at.apply(3), p4 = at.apply(4);
            toggle(p0[0], p0[1], cw, "craft", () -> s.craft, () -> s.setCraft(!s.craft));
            toggle(p1[0], p1[1], cw, "memory", VaultClientConfig::memory, () -> VaultClientConfig.setMemory(!VaultClientConfig.memory()));
            toggle(p2[0], p2[1], cw, "name_in_title", VaultClientConfig::nameInTitle, () -> VaultClientConfig.setNameInTitle(!VaultClientConfig.nameInTitle()));
            toggle(p3[0], p3[1], cw, "status_line", VaultClientConfig::statusLine, () -> {
                VaultClientConfig.setStatusLine(!VaultClientConfig.statusLine());
                s.relayout();
            });
            toggle(p4[0], p4[1], cw, "popups", VaultClientConfig::popups, () -> {
                VaultClientConfig.setPopups(!VaultClientConfig.popups());
                s.relayout();
            });
        }

        private void automationCard(double x, double w) {
            int noteLines = lines(r.font(), tr("auto.note"), (int) w - 14);
            double top = card(x, w, 18 + VaultIso.SIZE + 2 + noteLines * 10 + 4, "card.automation");
            double ix = x + 7, iy = top + 16;
            // the shared sides picker (#87): the drawing (one long box for a double vault, run 2g), the list and the legend
            if (isDouble()) r.drawString(tr("auto.double").getString(), ix, iy - 2, VaultSkin.dim(), false);
            SidesPicker p = sidesPicker();
            double pw = x + w - 7 - ix;
            p.draw(r, ix, iy, pw, mx, my, SidesPicker.Layout.FULL);
            hit(ix, iy, pw, p.height(SidesPicker.Layout.FULL), () -> p.tooltip(mx, my), b -> {
                if (!p.click(mx, my, b)) s.show(Component.translatable("ui.draconicascension.sides.pick"));
            });
            wrap(r, tr("auto.note"), x + 7, iy + VaultIso.SIZE + 2, (int) w - 14, VaultSkin.dim(), noteLines);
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
            Component hint = pub ? tr("cards.public") : tr("cards.info", c.sockets(), VaultLogic.MAX_CARDS, s.tierName()); // #215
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
                VaultSkin.slot(r, sx + 2, y + 2);
                if (locked && card.isEmpty()) for (int d = 3; d < 19; d++) r.rect(sx + d, y + 21 - d, 2, 1, 0xC0A03030);
                if (!card.isEmpty()) r.renderItem(card, sx + 3, y + 3);
                if (cardOpen == i) r.borderRect(sx - 1, y - 1, 24, 24, 1, 0, dev.restjack.draconicascension.ui.FlatButton.ON);
                else if (hover(sx, y, 22, 22)) r.rect(sx + 1, y + 1, 20, 20, dev.restjack.draconicascension.ui.ListColours.hover());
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
                case VOID -> 18 + 14 + voidInfoLines(card, w - 24) * 10 + 20 + 30 + 13 * 3 + 1 + 22 + 12 + 6; // #207: wrapped, one switch a row
            };
        }

        /** The Void card's mode line: up to two lines. */
        private int voidInfoLines(ItemStack card, double w) {
            var set = dev.restjack.draconicascension.vault.VaultCardItem.voidSetup(card);
            return Math.min(2, lines(r.font(), tr(set.mode() == 1 ? "void.when_full.info" : "void.always.info"), (int) w));
        }

        /** The open card's panel: its name, Take out and Close, then its own setup. */
        private void panel(double px, double py, double pw, double ph, int socket, ItemStack card) {
            var c = dev.restjack.draconicascension.vault.VaultCardItem.card(card);
            if (c == null) return;
            // the restyled page: a lighter inset row with the card's edge, the name in the heading colour
            dev.restjack.draconicascension.ui.FlatButton.rounded(r, px, py, pw, ph, VaultSkin.row(), VaultSkin.cardEdge());
            r.rect(px + 2, py + 3, 2, ph - 6, VaultSkin.accent(s.tier()));
            r.drawString(fit(r.font(), card.getHoverName().getString(), (int) pw - 120), px + 7, py + 4, VaultSkin.accent2(s.tier()), false);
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
            return strip(x, y, List.of(names), on, true, k -> tips[k].get(), pick);
        }

        @SuppressWarnings("unchecked")
        private void pushPanel(double kx, double y, double iw, int socket, ItemStack card) {
            var set = dev.restjack.draconicascension.vault.VaultCardItem.pushSetup(card);
            VaultMenu.Cards c = s.menu.cards;
            label("push.works", kx, y);
            // #250: the values start a few px after the widest label ("Rift channel" ran into the channel icon at kx + 60)
            double sx = kx + dev.restjack.draconicascension.vault.VaultLayout.valueColumn(r.font().width(tr("push.works")),
                    r.font().width(tr("push.power")), r.font().width(tr("push.channel")));
            double lw = sx - kx;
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
                pill(sx + 14, y, Component.literal(fit(r.font(), name, (int) (iw - lw - 20))), true, false,
                        () -> {
                            // #103: the full channel name when the pill trims it
                            List<Component> tip = new ArrayList<>(List.of(tr("push.channel")));
                            tip.addAll(Texts.fullIfTrimmed(r.font(), shown, (int) (iw - lw - 20)));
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
                r.drawString(fit(r.font(), tr("push.cable.hint").getString(), (int) (iw - lw - 14)), sx + 14, y + 2, VaultSkin.dim(), false); // #178: crystals fill it too
            }
            y += 14;
            String state = !c.hereIsThis() ? tr("push.state.not_here").getString()
                    : tr("push.state." + (c.pushState() == 2 ? "waiting" : c.pushState() == 1 ? "working" : "idle")).getString();
            String power = tr("push.stored", NumberFormat.full(c.energy()), NumberFormat.full(c.energyMax())).getString();
            r.drawString(fit(r.font(), power + " · " + state, (int) iw), kx, y + 2, c.pushState() == 2 ? VaultSkin.on(VaultSkin.RED) : VaultSkin.dim(), false);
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
            int infoLines = voidInfoLines(card, iw);
            wrap(r, tr(set.mode() == 1 ? "void.when_full.info" : "void.always.info"), kx, y, (int) iw, VaultSkin.dim(), infoLines);
            y += infoLines * 10;
            // 9 item boxes (click with an item, right-click clears; JEI drags here)
            for (int i = 0; i < dev.restjack.draconicascension.vault.VaultVoid.ITEMS; i++) {
                int idx = i;
                double bx = kx + i * 18, by = y;
                VaultSkin.slot(r, bx, by);
                boolean has = i < set.items().size();
                if (has) r.renderItem(VaultItemIcons.stack(set.items().get(i)), bx + 1, by + 1);
                if (hover(bx, by, 18, 18)) r.rect(bx + 1, by + 1, 16, 16, dev.restjack.draconicascension.ui.ListColours.hover());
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
                chip(fx, y, tw, ch, hover(fx + tw - 10, y, 10, 12));
                hit(fx, y, tw, 12, () -> List.of(Component.literal(ch), tr("chip.remove").withStyle(ChatFormatting.DARK_GRAY)), b -> {
                    sendCard(VaultMenu.C_VOID_UNCHIP, socket, idx, 0, "");
                    s.show(tr("chip.removing", ch));
                });
                fx += tw + 3;
                if (fx > kx + iw - 60) break;
            }
            double fw = kx + iw - fx; // #250: the rest of the row, so the hint ("#c:armors, @minecraft ... Enter") is not cut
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
            toggle(kx, y, iw, "void.unstackable", set::unstackable, () -> sendCard(VaultMenu.C_VOID_FLAG, socket, 0, set.unstackable() ? 0 : 1, ""));
            y += 13;
            toggle(kx, y, iw, "void.damaged", set::damaged, () -> sendCard(VaultMenu.C_VOID_FLAG, socket, 1, set.damaged() ? 0 : 1, ""));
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
                VaultSkin.slot(r, bx, y);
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
            List<Component> modes = List.of(FilterEditor.modeName(FilterList.Mode.ALLOW), FilterEditor.modeName(FilterList.Mode.DENY));
            String count = FilterEditor.countSplit(f.items.size(), VaultFilter.ITEMS, f.chips.size(), VaultFilter.CHIPS).getString();
            // #208: the count goes under the pill when they would touch
            boolean countBelow = dev.restjack.draconicascension.ui.SegmentStrip.widthOf(r.font(), modes) + 8 + r.font().width(count) > w - 14;
            double h = 18 + STRIP_H + 2 + (countBelow ? 10 : 0) + hintLines * 10 + 2 + 38 + 4 + chipsH + 4 + dropLines * 10 + 4;
            double top = card(x, w, h, "card.filter");
            double kx = x + 7, y = top + 18;
            // allow / block
            strip(kx, y, modes, f.block ? 1 : 0, true, k -> FilterEditor.modeTip(k == 1 ? FilterList.Mode.DENY : FilterList.Mode.ALLOW,
                    s.menu.filter.block == (k == 1), tr(k == 1 ? "filter.block.info" : "filter.allow.info")), k -> {
                boolean block = k == 1;
                s.menu.sendPacketToServer(VaultMenu.PKT_FILTER, p -> p.writeByte(VaultMenu.F_MODE).writeByte(block ? 1 : 0));
                s.show(tr(block ? "filter.block.sent" : "filter.allow.sent"));
            });
            if (countBelow) r.drawString(count, kx, y + STRIP_H + 2, VaultSkin.dim(), false);
            else r.drawString(count, x + w - 7 - r.font().width(count), y + 2, VaultSkin.dim(), false);
            y += STRIP_H + 2 + (countBelow ? 10 : 0);
            wrap(r, hint, kx, y, (int) w - 14, VaultSkin.dim(), hintLines);
            y += hintLines * 10 + 2;
            // 18 boxes
            for (int i = 0; i < VaultFilter.ITEMS; i++) {
                int idx = i;
                double bx = kx + (i % 9) * 18, by = y + (i / 9) * 18;
                VaultSkin.slot(r, bx, by);
                boolean has = i < f.items.size();
                if (has) r.renderItem(VaultItemIcons.stack(f.items.get(i)), bx + 1, by + 1);
                if (hover(bx, by, 18, 18)) r.rect(bx + 1, by + 1, 16, 16, dev.restjack.draconicascension.ui.ListColours.hover());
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
                chip(fx, y, tw, c, hover(fx + tw - 10, y, 10, 12));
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
            double h = 18 + hintLines * 10 + 2 + Math.max(1, list.size()) * (VROW + 1) + 4;
            double top = card(x, w, h, "card.vaults");
            wrap(r, tr("vaults.info"), x + 7, top + 18, (int) w - 14, VaultSkin.dim(), hintLines);
            double y = top + 18 + hintLines * 10 + 2;
            if (list.isEmpty()) r.drawString(tr("vaults.none").getString(), x + 7, y + 5, VaultSkin.dim(), false);
            int row = 0;
            for (VaultNetwork.VaultEntry e : list) {
                boolean here = s.menu.pos != null && e.hasPos() && e.x() == s.menu.pos.getX() && e.y() == s.menu.pos.getY() && e.z() == s.menu.pos.getZ();
                String name = here ? tr("vaults.here").getString() : e.name().isEmpty() ? tr("vaults.unnamed").getString() : e.name();
                String dim = e.dimension().contains(":") ? e.dimension().substring(e.dimension().indexOf(':') + 1) : e.dimension();
                String where = e.hasPos() ? dim + " · " + e.x() + ", " + e.y() + ", " + e.z() : dim;
                double rx = x + 7, rw = w - 14;
                dev.restjack.draconicascension.ui.FlatButton.rounded(r, rx, y, rw, VROW, row++ % 2 == 0 ? VaultSkin.row() : VaultSkin.rowAlt(), 0);
                if (hover(rx, y, rw, VROW)) r.rect(rx + 1, y + 1, rw - 2, VROW - 2, dev.restjack.draconicascension.ui.ListColours.hover());
                // #130: the shared Locate eye at the row's end; a click on the eye or the row locates it (#91)
                int eyeW = here ? 0 : 12;
                double nameW = Math.min(r.font().width(name), (rw - eyeW - 8) * 0.45);
                r.drawString(fit(r.font(), name, (int) nameW), rx + 4, y + 5, here ? VaultSkin.accent2(s.tier()) : VaultSkin.text(), false);
                r.drawString(fit(r.font(), where, (int) (rw - eyeW - 12 - nameW)), rx + 9 + nameW, y + 5, VaultSkin.dim(), false);
                // the server makes the vault shimmer for 30 s; with a shown position, also the outline and the chat waypoint
                BlockPos at = e.hasPos() ? new BlockPos(e.x(), e.y(), e.z()) : null;
                boolean lit = at != null && LocateButton.isOn(e.dimension(), at);
                hit(rx, y, rw, VROW, () -> {
                    List<Component> t = new ArrayList<>(List.of(Component.literal(name), Component.literal(where).withStyle(ChatFormatting.GRAY),
                            tr(e.hasPos() ? (e.loaded() ? "vaults.loaded" : "vaults.unloaded") : "vaults.hidden").withStyle(ChatFormatting.DARK_GRAY)));
                    if (!here) {
                        t.add(tr("vaults.locate.info").withStyle(ChatFormatting.GRAY));
                        t.addAll(ScreenKit.hints(LocateButton.hint(at != null && LocateButton.isOn(e.dimension(), at))));
                    }
                    return t;
                }, b -> {
                    if (here) {
                        s.show(Component.literal(name + " · " + where));
                        return;
                    }
                    s.menu.sendPacketToServer(VaultMenu.PKT_LOCATE, p -> p.writeUtf(e.member(), 512));
                    s.show(at == null ? tr("vaults.locate.sent", name)
                            : LocateButton.click(e.dimension(), s.menu.pos != null ? s.menu.pos : at, at, Component.literal(name)));
                });
                if (!here) LocateButton.drawEye(r, rx + rw - 12, y + 5, lit, hover(rx, y, rw, VROW), e.loaded() || at != null);
                y += VROW + 1;
            }
        }

        /**
         * #130: the clicks and keys the screen does not show (the Vault's Info text; it has no separate Info button).
         * The tablet key shows as the player bound it.
         */
        private void controlsCard(double x, double w) {
            List<Component> text = List.of(tr("controls.move_all"), tr("controls.middle"), tr("controls.shift_drag"), tr("controls.wheel"), tr("controls.lock"), tr("controls.right"),
                    tr("controls.tablet", RiftRemoteClient.KEY.getTranslatedKeyMessage()), tr("controls.keys"));
            int tw = (int) w - 14, n = 0;
            for (Component c : text) n += lines(r.font(), c, tw);
            double top = card(x, w, 18 + n * 10 + (text.size() - 1) * 3 + 4, "card.controls");
            double y = top + 18;
            for (Component c : text) y += wrap(r, c, x + 7, y, tw, VaultSkin.dim(), 99) + 3; // the audit: one entry at a time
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
            boolean confirming = ScreenClock.millis() - resetAsked < 3000;
            MutableComponent label = tr(confirming ? "reset.confirm" : "reset");
            double rw = r.font().width(label) + 10;
            pill(x + w - 3 - rw, y, label, true, true, () -> List.of(tr("reset"), tr("reset.info").withStyle(ChatFormatting.GRAY)), b -> {
                if (ScreenClock.millis() - resetAsked < 3000) {
                    resetAsked = 0;
                    s.menu.sendPacketToServer(VaultMenu.PKT_RESET, p -> {});
                    s.show(tr("reset.sent"));
                } else {
                    resetAsked = ScreenClock.millis();
                    s.show(tr("reset.ask"));
                }
            });
            cy = top + 18;
        }
    }
}
