package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.AnchorPopup;
import dev.restjack.draconicascension.ui.ChannelChip;
import dev.restjack.draconicascension.ui.ColourStrip;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import dev.restjack.draconicascension.weave.WeaveTapBlock;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Weave Relay / Weave I/O screen (#80, #185, #187), 300 x 236 with the side column (#86: Alerts and Network on the
 * I/O, Settings with the comparator colour and the owner lock, Info).
 * <ul>
 *     <li>Top: the network name, its save button and the Links button (the links in its tooltip).</li>
 *     <li>Tabs: Items, Fluids, Redstone, each with how many sides use it. The 3D view and the side list show only the
 *     open tab.</li>
 *     <li>Left: the 3D view in select mode. Each face is painted in its channel colour (In and Out split corner to
 *     corner on a Both side), with arrows in for In and out for Out. Drag turns it; a click on a face picks that side.</li>
 *     <li>Right: the six sides. A row has the side and its block, the Off / In / Out / Both strip and a chip for each
 *     colour it uses (the arrow says In or Out); a click on a chip opens the colour strip there. A side whose block
 *     can't take the type is greyed with why. The picked row is lilac with a green bar.</li>
 *     <li>Under them: the picked side ("North · Chest · Items") and a row per direction it uses: the colour chip,
 *     Filter, Speed and More (items, fluids), or Normal / Inverted and the power level (redstone).</li>
 *     <li>Status box: the state (always: what goes in and out, or why it waits), then links, crystals and wireless.</li>
 *     <li>Network (side column): the colours in use and the wireless cards in the view's place; a card's row edits it
 *     under them, a colour's row names it.</li>
 * </ul>
 */
final class WeaveView extends GadgetView {
    private static final int W = 300, H = 236;
    /** The view and list: top, size; the list's left and width; a list row; the detail rows. */
    private static final int VY = 47, VS = 108, LX = 118, LW = W - 6 - LX, ROW = 18, DY = VY + VS + 3, R1 = DY + 11, R2 = R1 + 17;
    /** In a list row: the name column, the mode strip and the chips. */
    private static final int STRIP_X = 50, STRIP_W = 86, CHIP_X = 139, CHIP_W = 14;
    private static final int REDSTONE = WeaveSides.REDSTONE, ITEMS = WeaveSides.ITEMS, FLUIDS = WeaveSides.FLUIDS;
    /** The tabs' order on screen. */
    private static final int[] TAB_ORDER = {ITEMS, FLUIDS, REDSTONE};
    private static final String[] TYPE_IDS = {WeaveCard.REDSTONE, "items", "fluids"};
    /** Lang prefix of this screen's hint effects. */
    private static final String HK = "screen.draconicascension.weave.";

    /** The side a Tap faces (its block), or -1 for a Relay or I/O. From the block, so it is right before the first reply. */
    private final int tapSide;
    private int side = -1, type = ITEMS, cardAt = -1, naming = -1; // naming: -1 = the network, else a dye id
    private boolean netView, typeChosen;
    private int hoverRow = -1;
    private String text = "";
    private boolean touched;
    private GuiTextField field;
    /** Copy / Paste in the More window: the copied direction's settings, and whether it was items / fluids or redstone. */
    private @Nullable JsonObject clip;
    private boolean clipMoves;

    WeaveView(BlockPos pos) {
        super(pos, "weave");
        var level = Minecraft.getInstance().level;
        BlockState st = level == null ? null : level.getBlockState(pos);
        tapSide = st != null && st.getBlock() instanceof WeaveTapBlock ? st.getValue(WeaveTapBlock.FACING).ordinal() : -1;
        if (tapSide >= 0) side = tapSide;
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.weave(DyeColor.RED.getId());
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof WeaveTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    boolean clickMessages() {
        return false; // #187: line 1 is always the state
    }

    private boolean isTap() {
        return tapSide >= 0;
    }

    private boolean io() {
        return b("io");
    }

    // ------------------------------------------------------------------ build

    @Override
    void build(GuiElement<?> root) {
        // the network row: name, save, links
        place(label(root, this::nameLabel, Align.LEFT), root, 6, 17, 44, 9);
        var tf = tk.createTextField(root);
        place(tf.container(), root, 52, 14, 128, 14);
        tf.container().setTooltip(() -> List.of(nameLabel(), tk.translate("name.info").withStyle(ChatFormatting.GRAY),
                tk.translate(naming < 0 ? "name.keys" : "name.keys.colour").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(32).setEnterPressed(this::sendName);
        field.setTextState(TextState.create(() -> text, v -> {
            text = v;
            touched = true;
        }));
        place(iconButton(root, UiIcons.RENAME.sprite(), this::sendName, () -> List.of(tk.translate("name.set"),
                tk.translate("name.set.info").withStyle(ChatFormatting.GRAY))), root, 182, 13, 16, 16);
        GuiButton links = tk.createFlat3DButton(root, () -> tk.translate("links", i("links"), i("lmax"))).setTooltip(this::linksTip)
                .onPress(this::flipNet);
        place(links, root, 200, 14, W - 206, 14);

        // Relay: what it is, in the view's place
        place(label(root, () -> tk.translate("relay.what"), Align.LEFT).setEnabled(() -> !io()), root, 6, VY, W - 12, 9);
        place(label(root, () -> tk.translate("relay.what2"), Align.LEFT).setEnabled(() -> !io()), root, 6, VY + 11, W - 12, 9);

        tabs(root);
        // the 3D view, the side list, or the Network view
        GuiElement<?> view = (isTap() ? tapPicker() : ioPicker()).element(root, 6, VY, VS, SidesPicker.Layout.DRAWING);
        view.setEnabled(() -> io() && !netView);
        sideList(root);
        place(new NetView(root), root, 6, VY, W - 12, VS).setEnabled(() -> io() && netView);

        detail(root);
        cardDetail(root);
        statusBox(root, 6, H - 28, W - 12, this::summary, this::second);
    }

    /** Items, Fluids, Redstone with "N on" each. */
    private void tabs(GuiElement<?> root) {
        int x = 6;
        for (int t : TAB_ORDER) {
            int w = t == REDSTONE ? 82 : 70;
            GuiButton tab = tk.createFlat3DButton(root, () -> tabText(t))
                    .setTooltip(() -> List.of(tk.translate("tab." + TYPE_IDS[t]), tk.translate("tab." + TYPE_IDS[t] + ".info").withStyle(ChatFormatting.GRAY),
                            tk.translate("tab.count", onCount(t)).withStyle(ChatFormatting.GRAY)))
                    .setToggleMode(() -> type == t).onPress(() -> {
                        type = t;
                        typeChosen = true;
                        closePopups();
                    });
            place(tab, root, x, 31, w, 14);
            tab.setEnabled(() -> io() && !netView);
            x += w + 2;
        }
        place(label(root, () -> tk.translate("net.title"), Align.LEFT).setEnabled(() -> io() && netView), root, 8, 34, 200, 9);
    }

    private Component tabText(int t) {
        int n = onCount(t);
        MutableComponent c = tk.translate("tab." + TYPE_IDS[t]).copy();
        if (n > 0) c.append(" ").append(tk.translate("tab.on", n).withStyle(type == t ? ChatFormatting.DARK_GREEN : ChatFormatting.GREEN));
        return c;
    }

    /** The six rows: background and names (SideRows), then each row's strip and chips on top. */
    private void sideList(GuiElement<?> root) {
        place(new SideRows(root), root, LX, VY, LW, VS).setEnabled(() -> io() && !netView);
        List<Supplier<Component>> words = List.of(() -> SidesPicker.word(SideControl.Mode.OFF), () -> SidesPicker.word(SideControl.Mode.IN),
                () -> SidesPicker.word(SideControl.Mode.OUT), () -> SidesPicker.word(SideControl.Mode.BOTH));
        for (int k = 0; k < 6; k++) {
            int sd = order()[k];
            double y = VY + k * ROW;
            SegmentStrip strip = new SegmentStrip(root, words, () -> mode(sd, type), m -> setMode(sd, m), m -> modeTip(sd, m));
            strip.setOpaque(true);
            place(strip, root, LX + STRIP_X, y + 3, STRIP_W, 12).setEnabled(() -> io() && !netView && rowShown(sd) && can(sd, type));
            ChannelChip a = new ChannelChip(root, () -> dyeRgb(chipColour(sd, 0)), () -> WeaveSides.hasIn(mode(sd, type)),
                    () -> openColour(sd, chipDir(sd, 0), LX + CHIP_X, y + 15), () -> chipTip(sd, chipDir(sd, 0)));
            a.setOpaque(true);
            place(a, root, LX + CHIP_X, y + 3, CHIP_W, 12).setEnabled(() -> io() && !netView && rowShown(sd) && can(sd, type) && mode(sd, type) != WeaveSides.OFF);
            ChannelChip b = new ChannelChip(root, () -> dyeRgb(chipColour(sd, 1)), () -> false,
                    () -> openColour(sd, WeaveSides.OUT, LX + CHIP_X + CHIP_W + 2, y + 15), () -> chipTip(sd, WeaveSides.OUT));
            b.setOpaque(true);
            place(b, root, LX + CHIP_X + CHIP_W + 2, y + 3, CHIP_W, 12).setEnabled(() -> io() && !netView && rowShown(sd) && can(sd, type)
                    && mode(sd, type) == WeaveSides.BOTH);
        }
    }

    /** The list's order: Up, Down, North, South, West, East. A Tap's one side comes first (it is the only row shown). */
    private int[] order() {
        int[] o = {1, 0, 2, 3, 4, 5};
        if (!isTap()) return o;
        int[] t = new int[6];
        t[0] = tapSide;
        int n = 1;
        for (int sd : o) if (sd != tapSide) t[n++] = sd;
        return t;
    }

    private boolean rowShown(int sd) {
        return !isTap() || sd == tapSide;
    }

    /** Chip {@code k} of a row: the first is In when the side takes in, else Out; the second is Out (Both). */
    private int chipDir(int sd, int k) {
        return k == 0 && WeaveSides.hasIn(mode(sd, type)) ? WeaveSides.IN : WeaveSides.OUT;
    }

    private int chipColour(int sd, int k) {
        return gi(dir(sd, type, k == 0 ? chipDir(sd, 0) : WeaveSides.OUT), "c");
    }

    // ------------------------------------------------------------------ the picked side's rows

    /** The detail under the list: the head, then a row per direction the picked side uses. */
    private void detail(GuiElement<?> root) {
        Supplier<Boolean> shown = () -> io() && !netView && side >= 0;
        place(label(root, this::detailHead, Align.LEFT).setTooltip(this::detailHeadTip).setEnabled(shown), root, 8, DY, W - 16, 9);
        place(label(root, this::detailNote, Align.LEFT).setTextColour(() -> dim()).setEnabled(() -> shown.get() && rowCount() == 0), root, 8, R1 + 4, W - 16, 9);
        for (int k = 0; k < 2; k++) {
            int row = k;
            double y = row == 0 ? R1 : R2;
            Supplier<Boolean> on = () -> shown.get() && row < rowCount();
            Supplier<Boolean> mv = () -> on.get() && type != REDSTONE;
            Supplier<Boolean> red = () -> on.get() && type == REDSTONE;
            Supplier<Boolean> redOut = () -> red.get() && rowDir(row) == WeaveSides.OUT;
            Supplier<Boolean> redIn = () -> red.get() && rowDir(row) == WeaveSides.IN;
            place(label(root, () -> dirWord(rowDir(row)), Align.LEFT).setTooltip(() -> dirTip(rowDir(row))).setEnabled(on), root, 8, y + 4, 30, 9);
            ChannelChip chip = new ChannelChip(root, () -> dyeRgb(gi(dir(side, type, rowDir(row)), "c")), () -> rowDir(row) == WeaveSides.IN,
                    () -> openColour(side, rowDir(row), 38, y + 15), () -> chipTip(side, rowDir(row)));
            place(chip, root, 38, y + 2, CHIP_W, 12).setEnabled(on);
            // items and fluids: Filter, Speed, More, the rate
            GuiButton filter = tk.createFlat3DButton(root, () -> filterText(dir(side, type, rowDir(row))))
                    .setTooltip(() -> filterTip(dir(side, type, rowDir(row)))).onPress(() -> openFilter(sideTgt(rowDir(row)), 54, y + 16));
            place(filter, root, 54, y + 1, 52, 14).setEnabled(mv);
            GuiButton speed = tk.createFlat3DButton(root, () -> speedText(dir(side, type, rowDir(row))))
                    .setTooltip(() -> speedTip(rowDir(row))).onPress(() -> openSpeed(sideTgt(rowDir(row)), 108, y + 16));
            place(speed, root, 108, y + 1, 54, 14).setEnabled(mv);
            GuiButton more = tk.createFlat3DButton(root, () -> moreText(sideTgt(rowDir(row))))
                    .setTooltip(() -> moreTip(sideTgt(rowDir(row)))).onPress(() -> openMore(sideTgt(rowDir(row)), 110, y + 16));
            place(more, root, 164, y + 1, 36, 14).setEnabled(() -> mv.get() || redOut.get());
            place(label(root, () -> rateText(rowDir(row)), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> speedTip(rowDir(row)))
                    .setEnabled(mv), root, 203, y + 4, W - 207, 9);
            // redstone: Normal / Inverted; In: what it does; Out: the power level and what it gives
            GuiButton inv = tk.createFlat3DButton(root, () -> tk.translate(gb(dir(side, type, rowDir(row)), "inv") ? "red.inverted" : "red.normal"))
                    .setTooltip(() -> invTip(rowDir(row))).onPress(() -> sendTo(sideTgt(rowDir(row)), "inv", null));
            place(inv, root, 54, y + 1, 52, 14).setEnabled(red);
            place(label(root, () -> redText(rowDir(row)), Align.LEFT).setTextColour(() -> dim()).setEnabled(redIn), root, 110, y + 4, W - 116, 9);
            GuiButton power = tk.createFlat3DButton(root, () -> powerText(gi(dir(side, type, WeaveSides.OUT), "pw")))
                    .setTooltip(this::powerTip)
                    .onPress(() -> sendTo(sideTgt(WeaveSides.OUT), "pw", null), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendTo(sideTgt(WeaveSides.OUT), "pw", m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
            place(power, root, 108, y + 1, 54, 14).setEnabled(redOut);
            place(label(root, () -> redText(WeaveSides.OUT), Align.LEFT).setTextColour(() -> dim()).setEnabled(redOut), root, 203, y + 4, W - 207, 9);
        }
    }

    /** How many direction rows the picked side shows: 0 (Off, or the block can't take the type), 1 or 2 (Both). */
    private int rowCount() {
        if (side < 0 || !can(side, type)) return 0;
        int m = mode(side, type);
        return m == WeaveSides.OFF ? 0 : m == WeaveSides.BOTH ? 2 : 1;
    }

    /** The direction of detail row {@code k}: the first is In when there is one. */
    private int rowDir(int k) {
        return k == 0 && WeaveSides.hasIn(mode(side, type)) ? WeaveSides.IN : WeaveSides.OUT;
    }

    // ------------------------------------------------------------------ a wireless card's row (Network view)

    private void cardDetail(GuiElement<?> root) {
        Supplier<Boolean> shown = () -> io() && netView && card() != null;
        Supplier<Boolean> mv = () -> shown.get() && card().has("fm");
        place(label(root, this::cardHead, Align.LEFT).setTooltip(this::cardHeadTip).setEnabled(shown), root, 8, DY, W - 16, 9);
        place(label(root, () -> tk.translate("net.pick"), Align.LEFT).setTextColour(() -> dim()).setEnabled(() -> io() && netView && card() == null),
                root, 8, DY, W - 16, 9);
        GuiButton mode = tk.createFlat3DButton(root, this::cardModeText).setTooltip(this::cardModeTip)
                .onPress(() -> sendTo(cardTgt(), "mode", null), GuiButton.LEFT_CLICK)
                .onPress(() -> sendTo(cardTgt(), "mode", m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
        place(mode, root, 6, R1 + 1, 32, 14).setEnabled(mv);
        place(label(root, () -> dirWord(WeaveSides.IN), Align.LEFT).setTooltip(() -> dirTip(WeaveSides.IN)).setEnabled(() -> shown.get() && !mv.get()),
                root, 8, R1 + 4, 30, 9);
        ChannelChip chip = new ChannelChip(root, () -> dyeRgb(gi(card(), "c")), () -> !mv.get() || gi(card(), "fm") == WeaveLogic.IN,
                () -> openColourCard(40, R1 + 15), () -> chipTipCard());
        place(chip, root, 40, R1 + 2, CHIP_W, 12).setEnabled(shown);
        GuiButton filter = tk.createFlat3DButton(root, () -> filterText(card())).setTooltip(() -> filterTip(card()))
                .onPress(() -> openFilter(cardTgt(), 58, R1 + 16));
        place(filter, root, 58, R1 + 1, 46, 14).setEnabled(mv);
        GuiButton more = tk.createFlat3DButton(root, () -> moreText(cardTgt())).setTooltip(() -> moreTip(cardTgt()))
                .onPress(() -> openMore(cardTgt(), 60, R1 + 16));
        place(more, root, 106, R1 + 1, 40, 14).setEnabled(mv);
        GuiButton inv = tk.createFlat3DButton(root, () -> tk.translate(gb(card(), "inv") ? "red.inverted" : "red.normal"))
                .setTooltip(() -> invTip(WeaveSides.IN)).onPress(() -> sendTo(cardTgt(), "inv", null));
        place(inv, root, 58, R1 + 1, 58, 14).setEnabled(() -> shown.get() && !mv.get());
        place(label(root, this::cardValue, Align.LEFT).setTextColour(() -> dim()).setEnabled(shown), root, 150, R1 + 4, 120, 9);
        GuiButton take = iconButton(root, UiIcons.CLEAR.sprite(), () -> sendTo(cardTgt(), "take", null), () -> withHints(List.of(tk.translate("row.take"),
                tk.translate("row.take.info").withStyle(ChatFormatting.GRAY)), KeyHints.of()));
        place(take, root, W - 22, R1, 16, 16).setEnabled(shown);
    }

    // ------------------------------------------------------------------ side column (#86)

    @Override
    void sideButtons(SideButtons sb) {
        // I/O only: Alerts (what can't work), then the Network view
        sb.button(icon(() -> UiIcons.TAB_ALERTS.sprite()), this::alertsTip, this::goToAlert, this::goToAlert).setEnabled(this::io);
        sb.toggle(icon(() -> UiIcons.TAB_NETWORK.sprite()), () -> netView, this::netTip, this::flipNet).setEnabled(this::io);
    }

    @Override
    int settingsHeight() {
        return super.settingsHeight() + 2 * (4 + 12 + SidePanel.ROW);
    }

    @Override
    void settings(GuiElement<?> body) {
        super.settings(body);
        int y = 34;
        SidePanel.heading(body, 0, y, SETTINGS_W - 10, tk.translate("cmp"));
        GuiButton cmp = tk.createFlat3DButton(body, null).setTooltip(this::cmpTip)
                .onPress(() -> act("cmp", 1), GuiButton.LEFT_CLICK).onPress(() -> act("cmp", -1), GuiButton.RIGHT_CLICK);
        place(cmp, body, 0, y + 12, 16, 16).setEnabled(this::io);
        place(new GuiRectangle(cmp).fill(() -> 0xFF000000 | dyeRgb(i("cmp"))), cmp, 3, 3, 10, 10);
        place(label(body, () -> io() ? colourLabel(i("cmp")) : tk.translate("cmp.relay"), Align.LEFT), body, 20, y + 16, SETTINGS_W - 30, 9);
        y += 4 + 12 + SidePanel.ROW;
        SidePanel.heading(body, 0, y, SETTINGS_W - 10, Component.translatable("ui.draconicascension.side.permissions"));
        GuiButton lock = toggle(body, () -> UiIcons.LOCK.sprite(), this::flipLock, () -> b("lock"), this::lockTip);
        place(lock, body, 0, y + 12, 16, 16);
        place(label(body, () -> lockTip().get(0), Align.LEFT), body, 20, y + 16, SETTINGS_W - 30, 9);
    }

    // ------------------------------------------------------------------ popups

    private record Tgt(int row, int type, int dir) {
        boolean card() {
            return row >= 6;
        }
    }

    private Tgt sideTgt(int dir) {
        return new Tgt(side, type, dir);
    }

    private Tgt cardTgt() {
        return new Tgt(6 + Math.max(0, cardAt), 0, WeaveSides.IN);
    }

    /** What a target edits: a side direction or a wireless card. */
    private @Nullable JsonObject data(@Nullable Tgt t) {
        if (t == null) return null;
        if (t.card()) {
            JsonArray c = cards();
            return t.row - 6 < c.size() ? c.get(t.row - 6).getAsJsonObject() : null;
        }
        return dir(t.row, t.type, t.dir);
    }

    private boolean moves(Tgt t) {
        JsonObject d = data(t);
        return d != null && (t.card() ? d.has("fm") : t.type != REDSTONE);
    }

    private final AnchorPopup colourPop = AnchorPopup.of(ColourStrip.WIDTH + 34, 14 + ColourStrip.HEIGHT + 4 + 14 + 4);
    private final AnchorPopup filterPop = AnchorPopup.of(170, 92);
    private final AnchorPopup speedPop = AnchorPopup.of(222, 14 + 4 * 12 + 26);
    private final AnchorPopup morePop = AnchorPopup.of(196, 14 + 4 * 16 + 4);
    private @Nullable Tgt popTgt;
    private String tagText = "";
    private GuiTextField tagField;

    private void closePopups() {
        colourPop.close();
        filterPop.close();
        speedPop.close();
        morePop.close();
    }

    private void openColour(int sd, int dir, double x, double y) {
        if (!ready()) return;
        side = sd;
        closePopups();
        popTgt = new Tgt(sd, type, dir);
        colourPop.openAt(x - colourPop.width() / 2.0, y);
    }

    private void openColourCard(double x, double y) {
        if (!ready() || card() == null) return;
        closePopups();
        popTgt = cardTgt();
        colourPop.openAt(x - colourPop.width() / 2.0, y);
    }

    private void openFilter(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        tagText = "";
        filterPop.openAt(x - 40, y - filterPop.height() - 18);
    }

    private void openSpeed(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        speedPop.openAt(x - 60, y - speedPop.height() - 18);
    }

    private void openMore(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        morePop.openAt(x, y - morePop.height() - 18);
    }

    @Override
    void windows(GuiElement<?> root) {
        colourWindow(colourPop.attach(tk, root, () -> popTitle("colour.title")));
        filterWindow(filterPop.attach(tk, root, () -> popTitle("filter.title")));
        speedWindow(speedPop.attach(tk, root, () -> popTitle("speed.title")));
        moreWindow(morePop.attach(tk, root, () -> popTitle("more.title")));
    }

    /** "North · In", "Items card 2". */
    private Component popTitle(String key) {
        Tgt t = popTgt;
        if (t == null) return Component.empty();
        Component where = t.card() ? tk.translate("card.n", tk.translate("kind." + cardKind(data(t))), t.row - 5)
                : tk.translate("where", WeaveCard.targetName(t.row), dirName(t.dir));
        return tk.translate(key, where);
    }

    private void colourWindow(GuiElement<?> box) {
        ColourStrip strip = new ColourStrip(box, WeaveLogic.ORDER, WeaveView::dyeRgb, () -> gi(data(popTgt), "c"), this::usedOnNet,
                dye -> WeaveLogic.slotOf(dye) >= i("cols"), this::pickColour, this::swatchTip);
        place(strip, box, 5, 14, ColourStrip.WIDTH, ColourStrip.HEIGHT);
        GuiButton same = tk.createFlat3DButton(box, () -> tk.translate("colour.same")).setTooltip(this::sameTip).onPress(() -> {
            int c = sameAsLinked();
            if (c >= 0) pickColour(c);
        });
        place(same, box, 5, 14 + ColourStrip.HEIGHT + 4, 80, 14);
        place(label(box, () -> tk.translate("colour.used"), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> List.of(tk.translate("colour.used.info"))),
                box, 89, 14 + ColourStrip.HEIGHT + 7, colourPop.width() - 93, 9);
    }

    private void pickColour(int dye) {
        Tgt t = popTgt;
        colourPop.close();
        if (t == null) return;
        sendTo(t, "col", m -> m.addProperty("c", dye));
    }

    private void filterWindow(GuiElement<?> box) {
        List<Supplier<Component>> words = List.of(() -> tk.translate("fmo.1"), () -> tk.translate("fmo.2"), () -> tk.translate("fmo.0"));
        int[] codes = {1, 2, 0};
        SegmentStrip mode = new SegmentStrip(box, words, () -> {
            int m = gi(data(popTgt), "fmo");
            return m == 1 ? 0 : m == 2 ? 1 : 2;
        }, k -> sendTo(popTgt, "fmo", m -> m.addProperty("v", codes[k])), k -> List.of(tk.translate("fmo." + codes[k]),
                tk.translate("fmo." + codes[k] + ".info").withStyle(ChatFormatting.GRAY)));
        place(mode, box, 5, 14, 96, 12);
        place(new FilterSlots(box), box, 5, 30, 9 * 14, 14);
        place(label(box, this::filterLine, Align.LEFT).setTextColour(() -> dim()), box, 5, 47, filterPop.width() - 10, 9);
        var tf = tk.createTextField(box);
        place(tf.container(), box, 5, 58, filterPop.width() - 40, 14);
        tf.container().setTooltip(() -> FilterEditor.typeTip(FilterList.ITEMS));
        tagField = tf.field().setMaxLength(64).setEnterPressed(this::addTag);
        tagField.setTextState(TextState.create(() -> tagText, v -> tagText = v));
        place(tk.createFlat3DButton(box, () -> tk.translate("filter.add")).setTooltip(() -> List.of(tk.translate("filter.add"),
                tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY))).onPress(this::addTag), box, filterPop.width() - 33, 58, 28, 14);
        GuiButton held = tk.createFlat3DButton(box, () -> tk.translate("filter.held")).setTooltip(this::heldTip)
                .onPress(this::addHeld, GuiButton.LEFT_CLICK).onPress(this::nextHeld, GuiButton.RIGHT_CLICK);
        place(held, box, 5, 75, 40, 14);
        place(label(box, () -> tk.translate("filter.hint"), Align.LEFT).setTextColour(() -> dim()), box, 48, 78, filterPop.width() - 52, 9);
    }

    private void addTag() {
        String e = tagText.strip();
        if (e.isEmpty() || popTgt == null) return;
        var parsed = FilterList.parse(e, FilterList.ITEMS);
        if (!parsed.ok()) {
            say(Component.translatable(parsed.problem().key()));
            return;
        }
        sendTo(popTgt, "fadd", m -> m.addProperty("v", parsed.entry()));
        tagText = "";
        if (tagField != null) tagField.setFocus(false);
    }

    private void speedWindow(GuiElement<?> box) {
        place(new SpeedList(box), box, 3, 14, speedPop.width() - 6, 4 * 12);
        place(label(box, () -> tk.translate("speed.note1"), Align.LEFT).setTextColour(() -> dim()), box, 5, 14 + 4 * 12 + 3, speedPop.width() - 10, 9);
        place(label(box, () -> tk.translate("speed.note2"), Align.LEFT).setTextColour(() -> dim()), box, 5, 14 + 4 * 12 + 13, speedPop.width() - 10, 9);
    }

    private void moreWindow(GuiElement<?> box) {
        Supplier<Boolean> mv = () -> popTgt != null && moves(popTgt);
        Supplier<Boolean> red = () -> popTgt != null && !moves(popTgt);
        // items and fluids: Priority, Order, Face, Keep (side Out) or Stock amount (a Stock card)
        int y = 16;
        place(label(box, () -> tk.translate("opt.pr"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton minus = tk.createFlat3DButton(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("-"))
                .setTooltip(() -> List.of(tk.translate("opt.pr"), tk.translate("opt.pr.down").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "pr", m -> m.addProperty("v", Math.max(-9, gi(data(popTgt), "pr") - 1))));
        place(minus, box, 58, y, 14, 14).setEnabled(mv);
        place(label(box, () -> Component.literal(String.valueOf(gi(data(popTgt), "pr"))), Align.CENTER).setEnabled(mv), box, 72, y + 3, 18, 9);
        GuiButton plus = tk.createFlat3DButton(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("+"))
                .setTooltip(() -> List.of(tk.translate("opt.pr"), tk.translate("opt.pr.up").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "pr", m -> m.addProperty("v", Math.min(9, gi(data(popTgt), "pr") + 1))));
        place(plus, box, 90, y, 14, 14).setEnabled(mv);
        place(label(box, () -> tk.translate("more.pr.hint"), Align.LEFT).setTextColour(() -> dim()).setEnabled(mv), box, 108, y + 3, 84, 9);
        y += 16;
        place(label(box, () -> tk.translate("more.order"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        SegmentStrip order = new SegmentStrip(box, List.of(() -> tk.translate("order.nearest"), () -> tk.translate("order.turns")),
                () -> gb(data(popTgt), "rr") ? 1 : 0, k -> sendTo(popTgt, "rr", m -> m.addProperty("v", k == 1)),
                k -> List.of(tk.translate(k == 0 ? "order.nearest" : "order.turns"), tk.translate(k == 0 ? "order.nearest.info" : "order.turns.info")
                        .withStyle(ChatFormatting.GRAY)));
        place(order, box, 58, y + 1, 110, 12).setEnabled(mv);
        y += 16;
        place(label(box, () -> tk.translate("opt.face"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton face = tk.createFlat3DButton(box, this::faceText).setTooltip(this::faceTip)
                .onPress(() -> stepFace(1), GuiButton.LEFT_CLICK).onPress(() -> stepFace(-1), GuiButton.RIGHT_CLICK);
        place(face, box, 58, y, 64, 14).setEnabled(mv);
        GuiButton copy = tk.createFlat3DButton(box, () -> tk.translate("more.copy")).setTooltip(() -> List.of(tk.translate("more.copy"),
                tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        place(copy, box, 126, y, 32, 14).setEnabled(() -> popTgt != null && !popTgt.card());
        GuiButton paste = tk.createFlat3DButton(box, () -> tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        place(paste, box, 160, y, 32, 14).setEnabled(() -> popTgt != null && !popTgt.card() && clip != null && clipMoves == moves(popTgt));
        y += 16;
        // Keep (Stock) on a side's Out, or the Stock amount of a Stock card
        GuiButton keep = tk.createFlat3DButton(box, () -> tk.translate(gb(data(popTgt), "keep") ? "keep.on" : "keep.off"))
                .setTooltip(() -> List.of(tk.translate("opt.keep"), tk.translate("opt.keep.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "keep", null));
        place(keep, box, 5, y, 50, 14).setEnabled(() -> mv.get() && !popTgt.card() && popTgt.dir == WeaveSides.OUT);
        GuiButton sk = tk.createFlat3DButton(box, this::stockText)
                .setTooltip(() -> withHints(List.of(tk.translate(popFluid() ? "opt.sk.fluid" : "opt.sk"), tk.translate(popFluid() ? "opt.sk.fluid.info" : "opt.sk.info")
                        .withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down").shiftClick(KeyHints.STEPS, 10)))
                .onPress(() -> sendTo(popTgt, "sk", m -> m.addProperty("big", shift())), GuiButton.LEFT_CLICK)
                .onPress(() -> sendTo(popTgt, "sk", m -> {
                    m.addProperty("d", -1);
                    m.addProperty("big", shift());
                }), GuiButton.RIGHT_CLICK);
        place(sk, box, 58, y, 64, 14).setEnabled(() -> mv.get() && gb(data(popTgt), "keep"));

        // redstone Out: Threshold, Toggle, Pulse, Delay
        String[] nums = {"th", "pu", "de"};
        for (int n = 0; n < 3; n++) {
            String k = nums[n];
            GuiButton b = tk.createFlat3DButton(box, () -> numText(k)).setTooltip(() -> optTip(k))
                    .onPress(() -> sendTo(popTgt, k, m -> m.addProperty("big", shift())), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendTo(popTgt, k, m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
            place(b, box, 5 + n * 62, 16, 60, 14).setEnabled(red);
        }
        GuiButton tog = tk.createFlat3DButton(box, () -> tk.translate(gb(data(popTgt), "tog") ? "tog.on" : "tog.off"))
                .setTooltip(() -> optTip("tog")).onPress(() -> sendTo(popTgt, "tog", null));
        place(tog, box, 5, 32, 60, 14).setEnabled(red);
        GuiButton rcopy = tk.createFlat3DButton(box, () -> tk.translate("more.copy")).setTooltip(() -> List.of(tk.translate("more.copy"),
                tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        place(rcopy, box, 126, 48, 32, 14).setEnabled(red);
        GuiButton rpaste = tk.createFlat3DButton(box, () -> tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        place(rpaste, box, 160, 48, 32, 14).setEnabled(() -> red.get() && clip != null && !clipMoves);
    }

    private boolean popFluid() {
        Tgt t = popTgt;
        if (t == null) return false;
        return t.card() ? WeaveCard.FLUID.equals(gs(data(t), "k")) : t.type == FLUIDS;
    }

    private void copyDir() {
        JsonObject d = data(popTgt);
        if (d == null) return;
        clip = new JsonObject();
        clipMoves = moves(popTgt);
        for (String k : new String[]{"fmo", "pr", "rr", "sp", "inv", "pw"}) if (d.has(k)) clip.add(k, d.get(k));
        if (d.has("fl")) clip.add("fl", d.get("fl").deepCopy());
    }

    private void pasteDir() {
        if (clip == null || popTgt == null) return;
        JsonObject p = clip.deepCopy();
        sendTo(popTgt, "paste", m -> m.add("p", p));
    }

    private List<Component> pasteTip() {
        List<Component> t = new ArrayList<>(List.of(tk.translate("more.paste")));
        t.add(tk.translate(clip == null ? "more.paste.empty" : "more.paste.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private void stepFace(int d) {
        Tgt t = popTgt;
        JsonObject o = t == null ? null : t.card() ? data(t) : typeObj(t.row, t.type);
        if (o == null) return;
        int k = Math.floorMod(gi(o, "face") + d, 6);
        sendTo(t, "face", m -> m.addProperty("k", k));
    }

    private Component faceText() {
        Tgt t = popTgt;
        JsonObject o = t == null ? null : t.card() ? data(t) : typeObj(t.row, t.type);
        if (o == null) return Component.empty();
        int f = gi(o, "face");
        if (!t.card() && f == Direction.values()[t.row].getOpposite().ordinal()) return tk.translate("face.touching");
        return WeaveCard.targetName(f);
    }

    private List<Component> faceTip() {
        return withHints(List.of(tk.translate("opt.face"), faceText().copy().withStyle(value()),
                tk.translate("opt.face.both").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    // ------------------------------------------------------------------ data

    private static int gi(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsInt() : 0;
    }

    private static boolean gb(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).getAsBoolean();
    }

    private static String gs(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsString() : "";
    }

    private JsonArray sd() {
        return s.has("sd") ? s.getAsJsonArray("sd") : new JsonArray();
    }

    private JsonArray cards() {
        return s.has("cards") ? s.getAsJsonArray("cards") : new JsonArray();
    }

    private @Nullable JsonObject sideObj(int i) {
        JsonArray a = sd();
        return i >= 0 && i < a.size() ? a.get(i).getAsJsonObject() : null;
    }

    private @Nullable JsonObject typeObj(int i, int t) {
        JsonObject o = sideObj(i);
        if (o == null || !o.has("t")) return null;
        JsonArray ts = o.getAsJsonArray("t");
        return t >= 0 && t < ts.size() ? ts.get(t).getAsJsonObject() : null;
    }

    private @Nullable JsonObject dir(int i, int t, int dir) {
        JsonObject o = typeObj(i, t);
        String k = dir == WeaveSides.IN ? "in" : "out";
        return o != null && o.has(k) ? o.getAsJsonObject(k) : null;
    }

    private int mode(int i, int t) {
        return WeaveSides.mode(gi(typeObj(i, t), "m"));
    }

    private boolean can(int i, int t) {
        return (gi(sideObj(i), "can") >> t & 1) != 0;
    }

    private int onCount(int t) {
        int n = 0;
        for (int i = 0; i < 6; i++) if (rowShown(i) && can(i, t) && mode(i, t) != WeaveSides.OFF) n++;
        return n;
    }

    private @Nullable JsonObject card() {
        JsonArray c = cards();
        return cardAt >= 0 && cardAt < c.size() ? c.get(cardAt).getAsJsonObject() : null;
    }

    private int channel(int dye) {
        return s.has("ch") ? s.getAsJsonArray("ch").get(dye).getAsInt() : 0;
    }

    private String channelName(int dye) {
        return s.has("cn") ? s.getAsJsonArray("cn").get(dye).getAsString() : "";
    }

    static int dyeRgb(int dye) {
        return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Is this colour used by any end on the network (the strip's white dot)? */
    private boolean usedOnNet(int dye) {
        if (!s.has("use")) return false;
        for (JsonElement e : s.getAsJsonArray("use")) if (e.getAsJsonObject().get("c").getAsInt() == dye) return true;
        return false;
    }

    /** The kind word of a type in the "use" list: "redstone", "item", "fluid". */
    private static String kindOf(int t) {
        return t == ITEMS ? WeaveCard.ITEM : t == FLUIDS ? WeaveCard.FLUID : WeaveCard.REDSTONE;
    }

    /**
     * "Same as linked": the colour of an end elsewhere on the network that pairs with this one (same type, the other
     * direction), the one most of them use; -1 when there is none.
     */
    private int sameAsLinked() {
        Tgt t = popTgt;
        if (t == null || !s.has("use")) return -1;
        String kind = t.card() ? (gs(data(t), "k").isEmpty() ? WeaveCard.REDSTONE : gs(data(t), "k")) : kindOf(t.type);
        boolean wantOut = t.card() ? !(data(t) != null && data(t).has("fm") && gi(data(t), "fm") != WeaveLogic.IN) : t.dir == WeaveSides.IN;
        Map<Integer, Integer> count = new LinkedHashMap<>();
        for (JsonElement e : s.getAsJsonArray("use")) {
            JsonObject u = e.getAsJsonObject();
            if (u.get("h").getAsBoolean() || !kind.equals(u.get("k").getAsString()) || u.get("o").getAsBoolean() != wantOut) continue;
            int c = u.get("c").getAsInt();
            if (WeaveLogic.slotOf(c) >= i("cols")) continue;
            count.merge(c, 1, Integer::sum);
        }
        int best = -1, most = 0;
        for (var e : count.entrySet()) if (e.getValue() > most) {
            best = e.getKey();
            most = e.getValue();
        }
        return best;
    }

    @Override
    void onReceive() {
        if (cardAt >= cards().size()) cardAt = cards().size() - 1;
        if (side < 0 && io()) { // first data: the first side in use, else the one facing the player
            for (int t : TAB_ORDER) for (int d : order()) if (side < 0 && can(d, t) && mode(d, t) != WeaveSides.OFF) {
                side = d;
                if (!typeChosen) type = t;
            }
            if (side < 0) side = SidesPicker.towardViewer();
            typeChosen = true;
        }
        if (!typeChosen && io()) { // a Tap: open the first tab in use
            for (int t : TAB_ORDER) if (!typeChosen && mode(side, t) != WeaveSides.OFF) type = t;
            typeChosen = true;
        }
        if (!touched && (field == null || !field.isFocused())) text = naming < 0 ? str("name") : channelName(naming);
    }

    // ------------------------------------------------------------------ the 3D view (#182, #187)

    private SidesPicker ioPicker;

    /** The crystal and its neighbours; a click picks a side. Faces in the open tab's channel colours. */
    private SidesPicker ioPicker() {
        if (ioPicker != null) return ioPicker;
        ioPicker = SidesPicker.world(SideControl.VAULT, new SidesPicker.Host() {
            @Override
            public int code(int sd) {
                return can(sd, type) ? mode(sd, type) : WeaveSides.OFF;
            }

            @Override
            public boolean change(int sd, int code, boolean back) {
                return false; // select mode: the list and the rows below change things
            }

            @Override
            public void say(Component message) {
                // #187: no click messages; the status box keeps the state
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate("side." + mode.id);
            }

            @Override
            public @Nullable Component detail(int sd) {
                return blockName(sideObj(sd));
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("side.note"));
            }

            @Override
            public int[] paint(int sd) {
                if (!rowShown(sd) || !can(sd, type)) return new int[]{-1, -1};
                int m = mode(sd, type);
                return new int[]{WeaveSides.hasIn(m) ? dyeRgb(gi(dir(sd, type, WeaveSides.IN), "c")) : -1,
                        WeaveSides.hasOut(m) ? dyeRgb(gi(dir(sd, type, WeaveSides.OUT), "c")) : -1};
            }
        }).select(() -> netView ? -1 : side, sd -> {
            if (!rowShown(sd)) return;
            side = sd;
            closePopups();
        }).iso(SidesIso.MEDIUM).sceneSize(VS).noLegend()
                .at(() -> pos, () -> type == ITEMS ? SidesNet.Flow.ITEMS : type == FLUIDS ? SidesNet.Flow.FLUIDS : SidesNet.Flow.REDSTONE)
                .sceneZoom(1.35).pointedBy(() -> hoverRow);
        return ioPicker;
    }

    private SidesPicker tapPicker;

    /**
     * Tap (#187): the block it sits on in the middle, the used face in the open tab's channel colours; a click picks the
     * face the items or fluids go through. Redstone always uses the face the Tap touches.
     */
    private SidesPicker tapPicker() {
        if (tapPicker != null) return tapPicker;
        tapPicker = SidesPicker.world(new SideControl(SideControl.Mode.OFF, SideControl.Mode.BOTH), new SidesPicker.Host() {
            @Override
            public int code(int f) {
                return usedFace() == f ? 1 : 0;
            }

            @Override
            public boolean change(int f, int code, boolean back) {
                return false;
            }

            @Override
            public void say(Component message) {
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.off" : "face.on");
            }

            @Override
            public MutableComponent word(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.word.off" : "face.word.on");
            }

            @Override
            public int[] paint(int f) {
                if (f != usedFace() || !can(tapSide, type)) return new int[]{-1, -1};
                int m = mode(tapSide, type);
                return new int[]{WeaveSides.hasIn(m) ? dyeRgb(gi(dir(tapSide, type, WeaveSides.IN), "c")) : -1,
                        WeaveSides.hasOut(m) ? dyeRgb(gi(dir(tapSide, type, WeaveSides.OUT), "c")) : -1};
            }
        }).select(this::usedFace, this::pickFace).iso(SidesIso.MEDIUM).sceneSize(VS).noLegend()
                .at(() -> pos.relative(Direction.values()[tapSide]), () -> type == FLUIDS ? SidesNet.Flow.FLUID_FACES : SidesNet.Flow.ITEM_FACES)
                .sceneZoom(1.35);
        return tapPicker;
    }

    /** The face of the Tap's block the open tab uses (redstone: the face the Tap touches). */
    private int usedFace() {
        int touching = Direction.values()[tapSide].getOpposite().ordinal();
        if (type == REDSTONE) return touching;
        JsonObject o = typeObj(tapSide, type);
        return o == null ? touching : gi(o, "face");
    }

    private void pickFace(int f) {
        closePopups();
        if (type == REDSTONE || f == usedFace() || !mayEdit() || !can(tapSide, type)) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", tapSide);
        m.addProperty("t", type);
        m.addProperty("k", f);
        send("face", m);
    }

    /** The Tap's face line under its row. */
    private Component tapFaceText() {
        if (type == REDSTONE) return tk.translate("tap.face.redstone");
        int f = usedFace();
        return tk.translate("tap.face", f == Direction.values()[tapSide].getOpposite().ordinal() ? tk.translate("face.touching") : WeaveCard.targetName(f));
    }

    // ------------------------------------------------------------------ clicks

    private boolean mayEdit() {
        if (!ready()) return false;
        if (!b("edit")) {
            say("locked", str("owner"));
            return false;
        }
        return true;
    }

    private void act(String a, int d) {
        if (!mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send(a, m);
    }

    /** A change to a side direction or a card. */
    private void sendTo(@Nullable Tgt t, String a, @Nullable Consumer<JsonObject> extra) {
        if (t == null || !mayEdit() || data(t) == null) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", t.row);
        m.addProperty("t", t.type);
        m.addProperty("dir", t.dir);
        m.addProperty("d", 1);
        if (extra != null) extra.accept(m);
        send(a, m);
        if (a.equals("take")) cardAt = -1;
    }

    private void setMode(int sd, int m) {
        side = sd;
        closePopups();
        if (!mayEdit() || !can(sd, type)) return;
        JsonObject msg = new JsonObject();
        msg.addProperty("i", sd);
        msg.addProperty("t", type);
        msg.addProperty("m", m);
        send("mode", msg);
    }

    private void flipNet() {
        netView = !netView;
        closePopups();
    }

    private void goToAlert() {
        List<int[]> a = alerts();
        if (a.isEmpty()) return;
        int[] f = a.get(0);
        if (f[0] >= 6) {
            netView = true;
            cardAt = f[0] - 6;
        } else {
            netView = false;
            side = f[0];
            type = f[1];
        }
    }

    private void flipLock() {
        if (!ready()) return;
        if (!b("own")) {
            say("lock.owner_only");
            return;
        }
        send("lock");
    }

    private void nameColour(int dye) {
        if (!ready()) return;
        naming = naming == dye ? -1 : dye;
        touched = false;
        text = naming < 0 ? str("name") : channelName(naming);
    }

    private void sendName() {
        if (!mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", text);
        if (naming >= 0) m.addProperty("i", naming);
        send(naming < 0 ? "name" : "cname", m);
        touched = false;
        if (field != null) field.setFocus(false);
    }

    @Override
    boolean escape() {
        if (tagField != null && tagField.isFocused()) {
            tagField.setFocus(false);
            return true;
        }
        if (colourPop.isOpen() || filterPop.isOpen() || speedPop.isOpen() || morePop.isOpen()) {
            closePopups();
            return true;
        }
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            touched = false;
            text = naming < 0 ? str("name") : channelName(naming);
            return true;
        }
        return false;
    }

    @Override
    boolean typing() {
        return field != null && field.isFocused() || tagField != null && tagField.isFocused();
    }

    // the Held button: the held item (items) or the fluid in it (fluids), its mod, or one of its tags
    private final FilterEditor.HeldPicker heldItems = new FilterEditor.HeldPicker(FilterList.ITEMS);
    private int fluidChoice;
    private String fluidHeld = "";

    private static ItemStack hand() {
        var p = Minecraft.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getMainHandItem();
    }

    private List<String> fluidChoices() {
        var fs = net.neoforged.neoforge.transfer.fluid.FluidUtil.getFirstStackContained(hand());
        if (fs.isEmpty()) return List.of();
        var h = fs.getFluid().builtInRegistryHolder();
        String id = h.unwrapKey().map(k -> k.identifier().toString()).orElse("");
        if (!id.equals(fluidHeld)) {
            fluidHeld = id;
            fluidChoice = 0;
        }
        return FilterList.choices(id, h.tags().map(t -> t.location().toString()).toList(), FilterList.ITEMS);
    }

    private @Nullable String heldChoice() {
        if (!popFluid()) return heldItems.current(hand());
        List<String> c = fluidChoices();
        return c.isEmpty() ? null : c.get(Math.floorMod(fluidChoice, c.size()));
    }

    private void addHeld() {
        String e = heldChoice();
        if (e == null) return;
        sendTo(popTgt, "fadd", m -> m.addProperty("v", e));
    }

    private void nextHeld() {
        if (popFluid()) fluidChoice++;
        else heldItems.next(hand());
    }

    private List<Component> heldTip() {
        if (!popFluid()) return heldItems.tooltip(hand());
        List<Component> tip = new ArrayList<>(List.of(tk.translate("held.fluid")));
        String e = heldChoice();
        tip.add(e == null ? tk.translate("held.no_fluid").withStyle(ChatFormatting.RED)
                : tk.translate("held.adds", FilterEditor.describe(e, FilterList.ITEMS)).withStyle(ChatFormatting.AQUA));
        tip.addAll(hints(KeyHints.of().click(FilterEditor.HINT_ADD).rightClick(FilterEditor.HINT_NEXT)));
        return tip;
    }

    // ------------------------------------------------------------------ text

    private Component nameLabel() {
        return naming < 0 ? tk.translate("name.network") : tk.translate("name.colour", WeaveCard.colourName(naming));
    }

    /** The block a side touches or a card reads, or "nothing". */
    private Component blockName(@Nullable JsonObject c) {
        String b = gs(c, "b");
        return b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
    }

    private static String cardKind(@Nullable JsonObject c) {
        String k = gs(c, "k");
        return k.isEmpty() ? WeaveCard.REDSTONE : k;
    }

    private Component dirName(int dir) {
        return tk.translate(dir == WeaveSides.IN ? "in" : "out");
    }

    /** "⬇ In" / "⬆ Out". */
    private Component dirWord(int dir) {
        return tk.translate(dir == WeaveSides.IN ? "dir.in" : "dir.out");
    }

    private List<Component> dirTip(int dir) {
        return List.of(dirWord(dir), tk.translate((dir == WeaveSides.IN ? "dir.in." : "dir.out.") + TYPE_IDS[type] + ".info").withStyle(ChatFormatting.GRAY));
    }

    private Component colourLabel(int dye) {
        String n = channelName(dye);
        return n.isEmpty() ? WeaveCard.colourName(dye) : Component.literal(n).append(" (").append(WeaveCard.colourName(dye)).append(")");
    }

    private Component typeWord(int t) {
        return tk.translate("type." + TYPE_IDS[t]);
    }

    /** "a chest has no fluids", "nothing here takes items". */
    private Component cantText(int sd, int t) {
        JsonObject o = sideObj(sd);
        if (gs(o, "b").isEmpty()) return tk.translate("cant.air", typeWord(t));
        return tk.translate("cant", blockName(o).getString().toLowerCase(Locale.ROOT), typeWord(t));
    }

    private List<Component> modeTip(int sd, int k) {
        SideControl.Mode m = SideControl.VAULT.mode(k);
        List<Component> t = new ArrayList<>(List.of(Component.empty().append(WeaveCard.targetName(sd)).append(": ").append(SidesPicker.word(m))));
        t.add(tk.translate("mode." + m.id + "." + TYPE_IDS[type]).withStyle(ChatFormatting.GRAY));
        if (k != WeaveSides.OFF && mode(sd, type) == WeaveSides.OFF) t.add(tk.translate("mode.colour_free").withStyle(ChatFormatting.GRAY));
        t.addAll(hints(KeyHints.of().click(HK + "hint.set")));
        return t;
    }

    private List<Component> chipTip(int sd, int dir) {
        JsonObject d = dir(sd, type, dir);
        return withHints(List.of(tk.translate("chip", dirName(dir)), colourLabel(gi(d, "c")).copy().withStyle(value()),
                tk.translate("chip.info").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.colour"));
    }

    private List<Component> chipTipCard() {
        return withHints(List.of(tk.translate("chip", tk.translate("card")), colourLabel(gi(card(), "c")).copy().withStyle(value())),
                KeyHints.of().click(HK + "hint.colour"));
    }

    private List<Component> swatchTip(int dye) {
        List<Component> t = new ArrayList<>(List.of(colourLabel(dye)));
        if (WeaveLogic.slotOf(dye) >= i("cols")) t.add(tk.translate("colour.locked", tierName(), i("cols")).withStyle(ChatFormatting.RED));
        else if (usedOnNet(dye)) t.add(tk.translate("colour.used.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private Component tierName() {
        return tk.translate("tier." + Math.clamp(i("t"), 0, 3));
    }

    private List<Component> sameTip() {
        int c = sameAsLinked();
        List<Component> t = new ArrayList<>(List.of(tk.translate("colour.same")));
        t.add(c < 0 ? tk.translate("colour.same.none").withStyle(ChatFormatting.GOLD) : tk.translate("colour.same.is", colourLabel(c)).withStyle(value()));
        t.add(tk.translate("colour.same.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private Component detailHead() {
        if (side < 0) return Component.empty();
        return tk.translate("head.side3", WeaveCard.targetName(side), blockName(sideObj(side)), WeaveCard.typeName(type));
    }

    private List<Component> detailHeadTip() {
        return List.of(detailHead(), tk.translate(isTap() ? "head.tap.info" : "head.side.info").withStyle(ChatFormatting.GRAY));
    }

    private Component detailNote() {
        if (side < 0) return Component.empty();
        if (!can(side, type)) return tk.translate("detail.cant", cantText(side, type));
        return tk.translate("detail.off");
    }

    private Component filterText(@Nullable JsonObject d) {
        int m = gi(d, "fmo");
        int n = d != null && d.has("fl") ? d.getAsJsonArray("fl").size() : 0;
        return m == 0 ? tk.translate("filter.btn.off") : tk.translate("filter.btn", tk.translate("fmo." + m), n);
    }

    private List<Component> filterTip(@Nullable JsonObject d) {
        List<Component> t = new ArrayList<>(List.of(tk.translate("fmo"), filterText(d).copy().withStyle(value())));
        for (String e : filterOf(d)) t.add(Component.literal("- ").append(FilterEditor.describe(e, FilterList.ITEMS)).withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("fmo.dir.info").withStyle(ChatFormatting.GRAY));
        t.addAll(hints(KeyHints.of().click(HK + "hint.open")));
        return t;
    }

    private static List<String> filterOf(@Nullable JsonObject d) {
        List<String> l = new ArrayList<>();
        if (d != null && d.has("fl")) for (var e : d.getAsJsonArray("fl")) l.add(e.getAsString());
        return l;
    }

    private Component filterLine() {
        List<String> f = filterOf(data(popTgt));
        if (f.isEmpty()) return tk.translate(popFluid() ? "filter.empty.fluid" : "filter.empty");
        List<String> names = new ArrayList<>();
        for (String e : f) names.add(FilterEditor.describe(e, FilterList.ITEMS).getString());
        return Component.literal(String.join(" · ", names));
    }

    private Component speedName(int sp) {
        return tk.translate("speed." + WeaveSides.SPEED_KEYS[WeaveSides.speed(sp)]);
    }

    private Component speedText(@Nullable JsonObject d) {
        return tk.translate("speed.btn", speedName(gi(d, "sp")));
    }

    private List<Component> speedTip(int dir) {
        JsonObject d = dir(side, type, dir);
        return withHints(List.of(tk.translate("speed"), speedName(gi(d, "sp")).copy().withStyle(value()),
                WeaveCard.rateFull(type == FLUIDS, i("t"), gi(d, "sp")).copy().withStyle(value()),
                tk.translate(dir == WeaveSides.IN ? "speed.in.info" : "speed.out.info").withStyle(ChatFormatting.GRAY),
                tk.translate("speed.note").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.open"));
    }

    private Component rateText(int dir) {
        return WeaveCard.rate(type == FLUIDS, i("t"), gi(dir(side, type, dir), "sp"));
    }

    /** "More", with a dot when something in it is not the default. */
    private Component moreText(Tgt t) {
        JsonObject d = data(t);
        boolean changed;
        if (moves(t)) {
            JsonObject face = t.card() ? d : typeObj(t.row, t.type);
            boolean faceMoved = !t.card() && t.row >= 0 && gi(face, "face") != Direction.values()[t.row].getOpposite().ordinal();
            changed = gi(d, "pr") != 0 || gb(d, "rr") || gb(d, "keep") || faceMoved;
        } else changed = gi(d, "th") != 0 || gb(d, "tog") || gi(d, "pu") != 0 || gi(d, "de") != 0;
        MutableComponent c = tk.translate("more").copy();
        if (changed) c.append(" ").append(Component.literal("•").withStyle(ChatFormatting.GREEN));
        return c;
    }

    private List<Component> moreTip(Tgt t) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("more"), tk.translate(moves(t) ? "more.info" : "more.red.info").withStyle(ChatFormatting.GRAY)));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.open")));
        return tip;
    }

    private List<Component> invTip(int dir) {
        return withHints(List.of(tk.translate("opt.inv"), tk.translate(dir == WeaveSides.IN ? "opt.inv.in.info" : "opt.inv.out.info").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(HK + "hint.switch_inv"));
    }

    private Component powerText(int pw) {
        return pw == WeaveSides.POWER_SAME ? tk.translate("power.same") : tk.translate("power.n", pw);
    }

    private List<Component> powerTip() {
        return withHints(List.of(tk.translate("power"), powerText(gi(dir(side, type, WeaveSides.OUT), "pw")).copy().withStyle(value()),
                tk.translate("power.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    /** Redstone: In "sends on Red while the block is powered"; Out "gives 15 now". */
    private Component redText(int dir) {
        JsonObject d = dir(side, type, dir);
        if (gb(d, "broken")) return tk.translate("problem.broken").withStyle(good(false));
        if (gb(d, "held")) return tk.translate("problem.held").withStyle(ChatFormatting.GOLD);
        if (dir == WeaveSides.IN) return tk.translate(gb(d, "inv") ? "red.in.desc.inv" : "red.in.desc", WeaveCard.colourName(gi(d, "c")));
        return tk.translate("red.out.desc", gi(d, "v"));
    }

    private Component numText(String k) {
        int v = gi(data(popTgt), k);
        if (k.equals("th")) return v == 0 ? tk.translate("th.off") : tk.translate("th.n", v);
        return v == 0 ? tk.translate(k + ".off") : tk.translate(k + ".n", v);
    }

    private List<Component> optTip(String k) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt." + k), tk.translate("opt." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (!k.equals("tog")) {
            KeyHints h = KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down");
            if (!k.equals("th")) h.shiftClick(KeyHints.STEPS, 10);
            tip.addAll(hints(h));
        }
        return tip;
    }

    private Component stockText() {
        return WeaveCard.amount(popFluid(), gi(data(popTgt), "sk"));
    }

    private Component cardHead() {
        JsonObject c = card();
        if (c == null) return Component.empty();
        return tk.translate("head.card", tk.translate("kind." + cardKind(c)), blockName(c));
    }

    private List<Component> cardHeadTip() {
        List<Component> tip = new ArrayList<>(List.of(cardHead()));
        JsonObject c = card();
        if (c != null && !gs(c, "p").isEmpty()) tip.add(Component.literal(gs(c, "p")).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(tk.translate("head.card.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component cardModeText() {
        int m = gi(card(), "fm");
        return tk.translate("fm." + m).withStyle(m == WeaveLogic.IN ? ChatFormatting.AQUA : m == WeaveLogic.OUT ? ChatFormatting.GOLD : ChatFormatting.GREEN);
    }

    private List<Component> cardModeTip() {
        int m = gi(card(), "fm");
        return withHints(List.of(tk.translate("row.mode"), cardModeText(), tk.translate("fm." + m + ".info").withStyle(ChatFormatting.GRAY),
                tk.translate("row.mode.mover.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    private Component cardValue() {
        JsonObject c = card();
        if (c == null) return Component.empty();
        if (gb(c, "broken")) return tk.translate("problem.broken").withStyle(good(false));
        if (c.has("fm")) return tk.translate("card.moved", WeaveCard.amount(WeaveCard.FLUID.equals(gs(c, "k")), gi(c, "v")));
        return tk.translate("card.reads", gi(c, "v"));
    }

    private List<Component> cmpTip() {
        return withHints(List.of(tk.translate("cmp"), colourLabel(i("cmp")).copy().withStyle(value()),
                tk.translate("cmp.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    private List<Component> netTip() {
        return List.of(tk.translate("net"), tk.translate(netView ? "net.on.info" : "net.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> linksTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("links", i("links"), i("lmax")), tk.translate("links.info", i("range")).withStyle(ChatFormatting.GRAY)));
        if (s.has("lk")) for (var e : s.getAsJsonArray("lk")) {
            JsonObject l = e.getAsJsonObject();
            String b = l.get("b").getAsString(), n = l.get("n").getAsString();
            MutableComponent line = b.isEmpty() ? tk.translate(l.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded") : Component.translatable(b);
            line = Component.literal("- ").append(line).append(tk.translate("links.dist", l.get("d").getAsInt()));
            if (!n.isEmpty()) line.append(" \"" + n + "\"");
            if (!l.get("p").getAsString().isEmpty()) line.append(Component.literal("  " + l.get("p").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
            tip.add(line.withStyle(l.get("ok").getAsBoolean() ? ChatFormatting.WHITE : ChatFormatting.RED));
        }
        if (!s.has("lk") || s.getAsJsonArray("lk").isEmpty()) tip.add(tk.translate("links.none").withStyle(ChatFormatting.GOLD));
        if (io()) tip.addAll(hints(KeyHints.of().click(HK + "hint.network")));
        return tip;
    }

    private List<Component> lockTip() {
        return List.of(tk.translate("toggle.lock"), onOff(b("lock")), tk.translate("toggle.lock.info").withStyle(ChatFormatting.GRAY));
    }

    /** Problems: {row, type} for each side direction or card that can't work; row 6+ is a card. */
    private List<int[]> alerts() {
        List<int[]> a = new ArrayList<>();
        if (!io()) return a;
        for (int sd = 0; sd < 6; sd++) {
            if (!rowShown(sd)) continue;
            for (int t : TAB_ORDER) {
                int m = mode(sd, t);
                if (m == WeaveSides.OFF) continue;
                boolean bad = !can(sd, t);
                for (int d = 0; d < 2; d++) if (WeaveSides.has(m, d) && (gb(dir(sd, t, d), "broken") || gb(dir(sd, t, d), "held"))) bad = true;
                if (bad) a.add(new int[]{sd, t});
            }
        }
        JsonArray c = cards();
        for (int k = 0; k < c.size(); k++) if (gb(c.get(k).getAsJsonObject(), "broken")) a.add(new int[]{6 + k, 0});
        return a;
    }

    private List<Component> alertsTip() {
        List<Component> t = new ArrayList<>(List.of(tk.translate("alerts")));
        List<int[]> a = alerts();
        int links = i("links") == 0 && b("pair") ? 1 : i("links");
        if (links == 0) t.add(tk.translate("alerts.no_links").withStyle(ChatFormatting.GOLD));
        for (int[] e : a) {
            if (e[0] >= 6) {
                t.add(tk.translate("alerts.card", tk.translate("card.n", tk.translate("kind." + cardKind(cards().get(e[0] - 6).getAsJsonObject())), e[0] - 5))
                        .withStyle(ChatFormatting.RED));
                continue;
            }
            int sd = e[0], ty = e[1];
            Component where = tk.translate("where", WeaveCard.targetName(sd), WeaveCard.typeName(ty));
            if (!can(sd, ty)) t.add(Component.empty().append(where).append(": ").append(cantText(sd, ty)).withStyle(ChatFormatting.RED));
            else {
                boolean held = gb(dir(sd, ty, WeaveSides.OUT), "held");
                t.add(Component.empty().append(where).append(": ").append(tk.translate(held ? "problem.held" : "problem.broken"))
                        .withStyle(held ? ChatFormatting.GOLD : ChatFormatting.RED));
            }
        }
        if (a.isEmpty() && links > 0) t.add(tk.translate("alerts.none").withStyle(good(true)));
        if (!a.isEmpty()) t.addAll(hints(KeyHints.of().click(HK + "hint.alert")));
        return t;
    }

    @Override
    List<Component> infoTip() {
        boolean io = io();
        List<Component> t = new ArrayList<>(List.of(title()));
        if (!io) {
            t.add(tk.translate("info.relay").withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.numbers", i("lmax"), i("range"), i("cols")).withStyle(ChatFormatting.GRAY));
        } else {
            t.add(tk.translate(isTap() ? "info.tap" : "info.io").withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.redstone").withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.items").withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.fluids").withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.speed", WeaveCard.rate(false, i("t"), WeaveSides.MAX), WeaveCard.rate(true, i("t"), WeaveSides.MAX)).withStyle(ChatFormatting.GRAY));
            t.add(tk.translate("info.numbers", i("lmax"), i("range"), i("cols")).withStyle(ChatFormatting.GRAY));
            if (!isTap()) t.add(tk.translate("info.numbers.io", i("rmax"), i("rrange")).withStyle(ChatFormatting.GRAY));
        }
        t.add(tk.translate("info.owner", str("owner").isEmpty() ? "-" : str("owner")).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** Line 1: the state, always ("Working: Red items in · Cyan fluid out" or why it waits). */
    private Component summary() {
        if (!b("edit")) return StatusBox.paint(tk.translate("locked", str("owner")), StatusState.STOPPED);
        if (!io()) {
            int links = i("links");
            return links == 0 ? StatusBox.paint(tk.translate("st.no_links"), StatusState.WAITING)
                    : StatusBox.paint(tk.translate("st.relay", i("net")), StatusState.WORKING);
        }
        int bad = 0, held = 0;
        List<String> parts = new ArrayList<>();
        for (int t : TAB_ORDER) for (int sd : order()) {
            if (!rowShown(sd) || !can(sd, t)) continue;
            int m = mode(sd, t);
            for (int d = 0; d < 2; d++) {
                if (!WeaveSides.has(m, d)) continue;
                JsonObject o = dir(sd, t, d);
                if (gb(o, "broken")) bad++;
                if (gb(o, "held")) held++;
                String p = tk.translate("st.part", WeaveCard.colourName(gi(o, "c")), tk.translate("st.type." + TYPE_IDS[t]), dirName(d).getString()
                        .toLowerCase(Locale.ROOT)).getString();
                if (!parts.contains(p)) parts.add(p);
            }
        }
        for (var e : cards()) {
            JsonObject c = e.getAsJsonObject();
            if (gb(c, "broken")) bad++;
        }
        if (bad > 0) return StatusBox.paint(tk.translate("st.stopped", bad), StatusState.STOPPED);
        if (held > 0) return StatusBox.paint(tk.translate("st.held", held), StatusState.WAITING);
        if (parts.isEmpty() && cards().isEmpty()) return StatusBox.paint(tk.translate("st.off"), StatusState.WAITING);
        int links = i("links") == 0 && b("pair") ? 1 : i("links"); // #69: an In / Out pair in this I/O needs no link
        if (links == 0) return StatusBox.paint(tk.translate("st.no_links"), StatusState.WAITING);
        if (parts.isEmpty()) return StatusBox.paint(tk.translate("st.cards", cards().size()), StatusState.WORKING);
        return StatusBox.paint(tk.translate("st.working", String.join(" · ", parts)), StatusState.WORKING);
    }

    private Component second() {
        Component net = tk.translate("sum.net", i("links"), i("lmax"), i("net"));
        if (!io() || isTap()) return net;
        return Component.empty().append(net).append(" · ").append(tk.translate("sum.remotes", cards().size(), i("rmax")).withStyle(value()));
    }

    // ------------------------------------------------------------------ list parts

    /** The six side rows' fill, names and the greyed "can't" line; a click on a row picks it. Strips and chips lie on top. */
    private final class SideRows extends GuiElement<SideRows> implements BackgroundRender {
        private double mx = -1, my = -1;

        SideRows(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int sd = rowAt(mx, my);
                return sd < 0 ? List.of() : rowTip(sd);
            });
        }

        private int rowAt(double x, double y) {
            int k = (int) Math.floor((y - yMin()) / ROW);
            if (!isMouseOver() || x < xMin() || x >= xMax() || k < 0 || k >= 6) return -1;
            int sd = order()[k];
            return rowShown(sd) ? sd : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int hover = rowAt(mouseX, mouseY);
            hoverRow = hover;
            r.borderRect(xMin() - 1, yMin() - 1, xSize() + 2, ySize() + 2, 1, ListColours.bg(), ListColours.edge());
            for (int k = 0; k < 6; k++) {
                int sd = order()[k];
                double y = yMin() + k * ROW;
                boolean picked = sd == side, shown = rowShown(sd);
                if (!shown && isTap()) continue; // a Tap has one side
                if (picked) {
                    r.rect(xMin(), y, xSize(), ROW, ListColours.picked());
                    r.rect(xMin(), y, 2, ROW, ListColours.pickedBar());
                } else if (sd == hover) r.rect(xMin(), y, xSize(), ROW, ListColours.hover());
                int text = picked ? ListColours.pickedText() : shown ? ListColours.text() : ListColours.dim();
                int dimc = picked ? ListColours.pickedDim() : ListColours.dim();
                r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + 1, text, false);
                r.drawString(Texts.trim(r.font(), blockName(sideObj(sd)).getString(), STRIP_X - 6), xMin() + 4, y + 10, dimc, false);
                if (!shown) continue;
                if (isTap()) { // the face, under the one row
                    r.drawString(Texts.trim(r.font(), tapFaceText().getString(), (int) xSize() - 8), xMin() + 4, y + ROW + 5, ListColours.text(), false);
                    if (type != REDSTONE) r.drawString(Texts.trim(r.font(), tk.translate("tap.face.pick").getString(), (int) xSize() - 8),
                            xMin() + 4, y + ROW + 16, ListColours.dim(), false);
                }
                if (!can(sd, type)) {
                    r.drawString(Texts.trim(r.font(), cantText(sd, type).getString(), (int) xSize() - STRIP_X - 2), xMin() + STRIP_X, y + 5, dimc, false);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int sd = rowAt(mouseX, mouseY);
            if (sd < 0) return false;
            side = sd;
            closePopups();
            UiSounds.Client.click();
            return true;
        }
    }

    private List<Component> rowTip(int sd) {
        List<Component> t = new ArrayList<>(List.of(Component.empty().append(WeaveCard.targetName(sd)).append(" · ").append(blockName(sideObj(sd)))));
        if (!can(sd, type)) t.add(cantText(sd, type).copy().withStyle(ChatFormatting.GRAY));
        else {
            int m = mode(sd, type);
            if (m == WeaveSides.OFF) t.add(tk.translate("row.off", WeaveCard.typeName(type)).withStyle(ChatFormatting.GRAY));
            for (int d = 0; d < 2; d++) {
                if (!WeaveSides.has(m, d)) continue;
                JsonObject o = dir(sd, type, d);
                t.add(Component.empty().append(dirWord(d)).append(" ").append(colourLabel(gi(o, "c"))).withStyle(value()));
            }
        }
        t.addAll(hints(KeyHints.of().click(HK + "hint.pick_side")));
        return t;
    }

    /** Network view: the colours in use (left; click one to name it) and the wireless cards (right; click one to edit it). */
    private final class NetView extends GuiElement<NetView> implements BackgroundRender {
        static final int ROW_C = 10, ROW_K = 12, HEAD = 11;
        private double mx = -1, my = -1;
        private int scrollC, scrollK;

        NetView(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int c = colourAt(mx, my);
                if (c >= 0) return channelTip(c);
                int k = cardAtMouse(mx, my);
                if (k >= 0) {
                    JsonObject o = cards().get(k).getAsJsonObject();
                    return withHints(List.of(tk.translate("head.card", tk.translate("kind." + cardKind(o)), blockName(o)),
                            Component.literal(gs(o, "p")).withStyle(ChatFormatting.DARK_GRAY)), KeyHints.of().click(HK + "hint.edit_card"));
                }
                return List.of();
            });
        }

        private double half() {
            return Math.floor((xSize() - 4) / 2);
        }

        /** The colours with any end on the network, in channel order. */
        private List<Integer> colours() {
            List<Integer> l = new ArrayList<>();
            for (int dye : WeaveLogic.ORDER) if (usedOnNet(dye) || channel(dye) > 0 || !channelName(dye).isEmpty()) l.add(dye);
            return l;
        }

        private int rowsC() {
            return (int) ((ySize() - HEAD - 2) / ROW_C);
        }

        private int rowsK() {
            return (int) ((ySize() - HEAD - 2) / ROW_K);
        }

        private int colourAt(double x, double y) {
            if (!isMouseOver() || x < xMin() || x >= xMin() + half()) return -1;
            int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_C);
            List<Integer> l = colours();
            return k >= 0 && k < rowsC() && k + scrollC < l.size() ? l.get(k + scrollC) : -1;
        }

        private int cardAtMouse(double x, double y) {
            double x0 = xMin() + half() + 4;
            if (!isMouseOver() || x < x0 || x >= xMax()) return -1;
            int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_K);
            return k >= 0 && k < rowsK() && k + scrollK < cards().size() ? k + scrollK : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            double hw = half(), x0 = xMin(), x1 = xMin() + hw + 4;
            r.borderRect(x0, yMin(), hw, ySize(), 1, ListColours.bg(), ListColours.edge());
            r.borderRect(x1, yMin(), hw, ySize(), 1, ListColours.bg(), ListColours.edge());
            r.drawString(Texts.trim(r.font(), tk.translate("net.colours").getString(), (int) hw - 6), x0 + 3, yMin() + 2, ListColours.dim(), false);
            r.drawString(Texts.trim(r.font(), tk.translate("net.cards", cards().size(), i("rmax")).getString(), (int) hw - 6), x1 + 3, yMin() + 2, ListColours.dim(), false);
            // colours
            List<Integer> cols = colours();
            scrollC = Math.clamp(scrollC, 0, Math.max(0, cols.size() - rowsC()));
            int hc = colourAt(mouseX, mouseY);
            if (cols.isEmpty()) wrap(r, tk.translate("net.none").getString(), x0 + 3, yMin() + HEAD + 2, (int) hw - 6);
            for (int k = 0; k < rowsC() && k + scrollC < cols.size(); k++) {
                int dye = cols.get(k + scrollC);
                double y = yMin() + HEAD + 1 + k * ROW_C;
                boolean picked = dye == naming;
                if (picked) {
                    r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.picked());
                    r.rect(x0 + 1, y, 2, ROW_C, ListColours.pickedBar());
                } else if (dye == hc) r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.hover());
                r.borderRect(x0 + 4, y + 2, 6, 6, 1, 0xFF000000 | dyeRgb(dye), 0xFF000000);
                String v = colourUse(dye);
                int vw = r.font().width(v);
                r.drawString(v, x0 + hw - 3 - vw, y + 1, picked ? ListColours.pickedDim() : ListColours.value(), false);
                String name = channelName(dye).isEmpty() ? WeaveCard.colourName(dye).getString() : channelName(dye);
                r.drawString(Texts.trim(r.font(), name, (int) (hw - 20 - vw)), x0 + 13, y + 1, picked ? ListColours.pickedText() : ListColours.text(), false);
            }
            // cards
            JsonArray cs = cards();
            scrollK = Math.clamp(scrollK, 0, Math.max(0, cs.size() - rowsK()));
            int hk = cardAtMouse(mouseX, mouseY);
            if (cs.isEmpty()) wrap(r, tk.translate("wireless.none", i("rrange")).getString(), x1 + 3, yMin() + HEAD + 2, (int) hw - 6);
            for (int k = 0; k < rowsK() && k + scrollK < cs.size(); k++) {
                int idx = k + scrollK;
                JsonObject c = cs.get(idx).getAsJsonObject();
                double y = yMin() + HEAD + 1 + k * ROW_K;
                boolean picked = idx == cardAt;
                if (picked) {
                    r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.picked());
                    r.rect(x1 + 1, y, 2, ROW_K, ListColours.pickedBar());
                } else if (idx == hk) r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.hover());
                r.borderRect(x1 + 4, y + 3, 6, 6, 1, 0xFF000000 | dyeRgb(gi(c, "c")), 0xFF000000);
                String mode = (c.has("fm") ? tk.translate("fm." + gi(c, "fm")) : tk.translate("in")).getString();
                int mw = r.font().width(mode);
                r.drawString(mode, x1 + hw - 3 - mw, y + 2, picked ? ListColours.pickedDim() : ListColours.value(), false);
                String what = tk.translate("head.card", tk.translate("kind." + cardKind(c)), blockName(c)).getString();
                r.drawString(Texts.trim(r.font(), what, (int) (hw - 20 - mw)), x1 + 13, y + 2, picked ? ListColours.pickedText() : ListColours.text(), false);
            }
        }

        /** Text wrapped to {@code w}, as many lines as fit (#187: the old empty text was cut off). */
        private void wrap(GuiRender r, String text, double x, double y, int w) {
            List<FormattedCharSequence> lines = r.font().split(Component.literal(text), w);
            for (int k = 0; k < lines.size() && y + k * 10 + 9 <= yMax(); k++) r.drawString(lines.get(k), (float) x, (float) (y + k * 10), ListColours.dim(), false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int c = colourAt(mouseX, mouseY);
            if (c >= 0) {
                nameColour(c);
                UiSounds.Client.click();
                return true;
            }
            int k = cardAtMouse(mouseX, mouseY);
            if (k < 0) return false;
            cardAt = k;
            closePopups();
            UiSounds.Client.click();
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver()) return false;
            int d = scrollY > 0 ? -1 : 1;
            if (mouseX < xMin() + half()) scrollC += d;
            else scrollK += d;
            return true;
        }
    }

    /** "redstone 15 · items": what a colour carries on the network. */
    private String colourUse(int dye) {
        boolean red = false, item = false, fluid = false;
        if (s.has("use")) for (JsonElement e : s.getAsJsonArray("use")) {
            JsonObject u = e.getAsJsonObject();
            if (u.get("c").getAsInt() != dye) continue;
            switch (u.get("k").getAsString()) {
                case WeaveCard.ITEM -> item = true;
                case WeaveCard.FLUID -> fluid = true;
                default -> red = true;
            }
        }
        List<String> l = new ArrayList<>();
        if (red) l.add(tk.translate("use.red", channel(dye)).getString());
        if (item) l.add(tk.translate("st.type.items").getString());
        if (fluid) l.add(tk.translate("st.type.fluids").getString());
        return String.join(" · ", l);
    }

    private List<Component> channelTip(int dye) {
        List<Component> tip = new ArrayList<>(List.of(colourLabel(dye).copy().withStyle(ChatFormatting.GOLD)));
        if (channel(dye) > 0) tip.add(tk.translate("channel.value", channel(dye)).withStyle(value()));
        if (s.has("use")) for (boolean out : new boolean[]{false, true}) {
            List<Component> who = new ArrayList<>();
            for (var e : s.getAsJsonArray("use")) {
                JsonObject u = e.getAsJsonObject();
                if (u.get("c").getAsInt() != dye || u.get("o").getAsBoolean() != out) continue;
                String b = u.get("b").getAsString();
                MutableComponent n = b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
                n = tk.translate("use.kind", n, tk.translate("st.type." + switch (u.get("k").getAsString()) {
                    case WeaveCard.ITEM -> "items";
                    case WeaveCard.FLUID -> "fluids";
                    default -> TYPE_IDS[REDSTONE];
                }));
                if (u.get("w").getAsBoolean()) n = tk.translate("use.wireless", n);
                if (u.get("h").getAsBoolean()) n = tk.translate("use.here", n);
                who.add(n);
            }
            if (who.isEmpty()) continue;
            MutableComponent line = tk.translate(out ? "use.takes" : "use.sends").withStyle(out ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            for (int k = 0; k < who.size() && k < 6; k++) line.append(k == 0 ? " " : ", ").append(who.get(k));
            if (who.size() > 6) line.append(tk.translate("use.more", who.size() - 6));
            tip.add(line);
        }
        tip.add(tk.translate("channel.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.name_colour")));
        return tip;
    }

    /** The Speed window's four rows: the speed and "64 items / 10 ticks · 128 items/s"; one click picks and closes. */
    private final class SpeedList extends GuiElement<SpeedList> implements BackgroundRender {
        static final int ROW_S = 12;
        private double mx = -1, my = -1;

        SpeedList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = at(mx, my);
                return k < 0 ? List.of() : List.of(speedName(k), tk.translate("speed." + WeaveSides.SPEED_KEYS[k] + ".info").withStyle(ChatFormatting.GRAY));
            });
        }

        private int at(double x, double y) {
            int k = (int) Math.floor((y - yMin()) / ROW_S);
            return isMouseOver() && k >= 0 && k < WeaveSides.SPEEDS ? k : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int hover = at(mouseX, mouseY), cur = WeaveSides.speed(gi(data(popTgt), "sp"));
            r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, ListColours.bg(), ListColours.edge());
            for (int k = 0; k < WeaveSides.SPEEDS; k++) {
                double y = yMin() + k * ROW_S;
                boolean picked = k == cur;
                if (picked) {
                    r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.picked());
                    r.rect(xMin() + 1, y + 1, 2, ROW_S - 1, ListColours.pickedBar());
                } else if (k == hover) r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.hover());
                r.drawString(speedName(k).getString(), xMin() + 5, y + 2, picked ? ListColours.pickedText() : ListColours.text(), false);
                String rate = WeaveCard.rateFull(popFluid(), i("t"), k).getString();
                int w = r.font().width(rate);
                r.drawString(rate, xMax() - 4 - w, y + 2, picked ? ListColours.pickedDim() : ListColours.dim(), false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = at(mouseX, mouseY);
            if (k < 0) return false;
            Tgt t = popTgt;
            speedPop.close();
            sendTo(t, "sp", m -> m.addProperty("v", k));
            UiSounds.Client.click();
            return true;
        }
    }

    /** The Filter window's nine sunken slots: an item's icon, or "@" / "#" for a mod or tag; right-click one to remove it. */
    private final class FilterSlots extends GuiElement<FilterSlots> implements BackgroundRender {
        static final int SLOT = 14;
        private double mx = -1, my = -1;

        FilterSlots(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = slotAt(mx, my);
                List<String> f = filterOf(data(popTgt));
                if (k < 0) return List.of();
                if (k >= f.size()) return List.of(tk.translate("fslot.empty"), tk.translate("fslot.empty.info2").withStyle(ChatFormatting.GRAY));
                return withHints(List.of(FilterEditor.describe(f.get(k), FilterList.ITEMS)), KeyHints.of().rightClick(HK + "hint.remove_entry"));
            });
        }

        private int slotAt(double x, double y) {
            if (!isMouseOver()) return -1;
            int k = (int) Math.floor((x - xMin()) / SLOT);
            return k >= 0 && k < WeaveLogic.CARD_FILTER_MAX ? k : -1;
        }

        private ItemStack icon(String entry) {
            Identifier id = Identifier.tryParse(entry);
            if (id == null || entry.startsWith("@") || entry.startsWith("#")) return ItemStack.EMPTY;
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isPresent() && item.get() != net.minecraft.world.item.Items.AIR) return new ItemStack(item.get());
            var fl = BuiltInRegistries.FLUID.getOptional(id);
            return fl.map(f -> new ItemStack(f.getBucket())).orElse(ItemStack.EMPTY);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            List<String> f = filterOf(data(popTgt));
            int hover = slotAt(mouseX, mouseY);
            for (int k = 0; k < WeaveLogic.CARD_FILTER_MAX; k++) {
                double x = xMin() + k * SLOT;
                // #187: sunken slots in the theme's slot colours (they were white boxes)
                r.shadedRect(x, yMin(), SLOT - 1, SLOT, 1, Palette.Slot.accentDark(), Palette.Slot.accentLight(), Palette.Slot.fill());
                if (k == hover) r.rect(x + 1, yMin() + 1, SLOT - 3, SLOT - 2, 0x40FFFFFF);
                if (k >= f.size()) continue;
                ItemStack st = icon(f.get(k));
                if (!st.isEmpty()) r.renderItem(st, x + 0.5, yMin() + 1, 12);
                else {
                    String t = f.get(k).startsWith("#") ? "#" : f.get(k).startsWith("@") ? "@" : "?";
                    r.drawString(t, x + (SLOT - 1 - r.font().width(t)) / 2.0, yMin() + 3, Palette.Slot.text(), false);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = slotAt(mouseX, mouseY);
            if (k < 0) return false;
            if (button == 1 && k < filterOf(data(popTgt)).size()) {
                sendTo(popTgt, "fdel", m -> m.addProperty("k", k));
                UiSounds.Client.click();
            }
            return true;
        }
    }
}
