package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatRow;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.Texts;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.sensor.SensorLogic;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.RedstoneOutputPicker;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.sensor.SensorTile;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Sensor screen (job 09, #118), 298 x 230 (with the side column fits 320 x 240). Left: the watch (a list of every watch; ones a higher tier
 * opens are greyed with "opens at ..."), Invert, up to four number rows that follow the watch (#88: -/+ steps and a
 * box to type the value), the entity categories and a stats box. Right (Draconic+): the shared filter editor (#120) and
 * the "Seen" list. Status box across the bottom.
 * <p>
 * #213 (#196): the flat look (style guide 1b): flat buttons, fields and boxes, the watch list a titled flat pick list
 * (lavender picked row, readable locked rows, #209), filter rows 18 px with the kind on a dim second line (#207), no red
 * output number beside Invert (the status box shows it), and status line 2 the scan timing instead of the Watch / Invert
 * words again.
 */
final class SensorView extends GadgetView {
    private static final int W = 298, H = 230, ROW = 11, RX = 176;
    /** #213: filter list rows (two lines: what, and its kind) and watch list rows, 18 px (style guide 1b). */
    private static final int LIST_ROW = 18;
    /** #280: a Seen row's text width (the box is W - RX - 6 wide, text 4 px in). */
    private static final int SEEN_W = W - RX - 14;
    /** #213: the watch list box: a title row, then one row per watch. */
    private static final int PICK_Y = 32, PICK_TITLE = 13;
    private static final String[] CAT_ICON = {"players", "hostile", "passive", "ground_items"};
    private static final FilterList.Syntax SYNTAX = FilterList.WORLD.withMax(SensorLogic.FILTER_MAX);

    private GuiList<Integer> list;
    private GuiTextField field;
    private String text = "";
    /** The watch list is open (it covers the number rows). */
    private boolean picking;
    /** The "+ held item" picker (#120): a dropped-item entry for the held item, or a spawn egg's mob. */
    private final FilterEditor.HeldPicker held = new FilterEditor.HeldPicker(SYNTAX);

    SensorView(BlockPos pos) {
        super(pos, "sensor");
    }

    /** Screen export only ({@link SensorShots}): start with the watch list open. */
    void openWatchList() {
        picking = true;
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.sensor();
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof SensorTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    /** #213: the flat look (style guide 1b). */
    @Override
    boolean flat() {
        return true;
    }

    private int tier() { return SensorLogic.tier(i("t")); }
    private int watch() { return SensorLogic.validWatch(tier(), i("w")); }

    @Override
    void build(GuiElement<?> root) {
        // watch (opens the list) + invert
        // #213: a flat button with a caret (it opens a list); the red output number beside Invert went (the status box shows it)
        GuiButton wb = FlatButton.menu(root, () -> tk.translate(picking ? "watch.button.open" : "watch.button", watchName(watch())), null)
                .setTooltip(this::watchTip).onPress(this::toggleList);
        place(wb, root, 6, 16, 146, 14);
        place(toggle(root, () -> UiIcons.INVERT.sprite(), this::flipInvert, () -> b("inv"), this::invertTip), root, 154, 15, 16, 16);

        // the number rows follow the watch (hidden while the watch list is open)
        para(root, 6, 36, 164, 4, () -> tk.translate("help." + SensorLogic.WATCH_KEYS[watch()]), () -> !picking && SensorLogic.isOnOff(watch()) && watch() != SensorLogic.W_TIME);
        para(root, 6, 68, 164, 3, () -> tk.translate("help.time"), () -> !picking && watch() == SensorLogic.W_TIME);
        stepper(root, 0, "from", () -> watch() == SensorLogic.W_TIME);
        stepper(root, 1, "to", () -> watch() == SensorLogic.W_TIME);
        stepper(root, 0, "range", () -> watch() == SensorLogic.W_BOX);
        stepper(root, 1, "iv", () -> !SensorLogic.isOnOff(watch()));
        stepper(root, 2, "on", () -> !SensorLogic.isOnOff(watch()));
        stepper(root, 3, "full", () -> !SensorLogic.isOnOff(watch()));
        // ward: row 0 says which ward
        place(label(root, this::wardLine, Align.LEFT).setEnabled(() -> !picking && watch() == SensorLogic.W_WARD).setTooltip(() -> List.of(tk.translate("ward"),
                tk.translate("ward.info").withStyle(ChatFormatting.GRAY))), root, 6, 37, 164, 9);

        // entity categories
        for (int k = 0; k < 4; k++) {
            int c = k;
            GuiButton t = toggle(root, () -> CAT_ICON[c], () -> flipCat(c), () -> (i("cats") & (1 << c)) != 0, () -> catTip(c));
            t.setEnabled(() -> !picking && SensorLogic.isCount(watch()) && (SensorLogic.catMask(tier()) & (1 << c)) != 0);
            place(t, root, 6 + k * 18, 100, 16, 16);
        }
        place(label(root, () -> tk.translate("cats"), Align.LEFT).setEnabled(() -> !picking && SensorLogic.isCount(watch()))
                .setTooltip(() -> List.of(tk.translate("cats"), tk.translate("cats.info").withStyle(ChatFormatting.GRAY))), root, 80, 104, 90, 9);

        // the watch list: every watch, the ones a higher tier opens greyed (like the Solar Crystal's sealed corners).
        // #213: a flat box with its title, rows in the list colours (the picked one lavender, locked ones readable grey)
        GuiElement<?> pick = FlatButton.box(root);
        pick.setEnabled(() -> picking);
        place(pick, root, 6, PICK_Y, 164, PICK_TITLE + SensorLogic.WATCH_KEYS.length * LIST_ROW + 3);
        place(new GuiText(pick, () -> tk.translate("watch")).setTextColour(ListColours::dim).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                pick, 6, 3, 152, 9);
        for (int k = 0; k < SensorLogic.WATCH_KEYS.length; k++) {
            int w = k;
            GuiButton row = FlatRow.create(root, () -> watchRow(w), () -> watch() == w, () -> SensorLogic.allowed(tier(), w))
                    .setTooltip(() -> watchRowTip(w)).onPress(() -> pickWatch(w));
            row.setEnabled(() -> picking);
            place(row, root, 7, PICK_Y + PICK_TITLE + k * LIST_ROW, 162, LIST_ROW);
        }

        // stats: a flat box; #207: the lines wrap instead of trimming ("Comparator: 11 (before Invert)" in the pixel font).
        // #213 audit: the output signal is in the status box only (it showed three times)
        List<Supplier<Component>> lines = List.of(this::nowLine, this::cmpLine, this::areaLine);
        GuiElement<?> stats = FlatButton.box(root).setTooltip(() -> statsTip(lines));
        place(stats, root, 6, 142, 164, 54);
        SidePanel.text(stats, 5, 4, 154, 48, () -> {
            List<Component> out = new ArrayList<>();
            for (Supplier<Component> l : lines) if (!l.get().getString().isEmpty()) out.add(l.get());
            return out;
        }, ListColours::text);

        buildRight(root);
        statusBox(root, 6, 200, W - 12, this::summary, this::settingsLine);
    }

    /** Right column: filter + Seen (Draconic and up), or one line saying so. */
    private void buildRight(GuiElement<?> root) {
        Supplier<Boolean> drac = () -> SensorLogic.hasFilters(tier());
        para(root, RX, 18, W - RX - 6, 3, () -> tk.translate("right.locked"), () -> !drac.get());

        place(label(root, () -> tk.translate("filter.head", FilterEditor.count(s.has("fn") ? i("fn") : s.getAsJsonArray("filter").size(), SensorLogic.FILTER_MAX)), Align.LEFT).setEnabled(drac)
                .setTooltip(() -> List.of(tk.translate("filter"), tk.translate("filter.info").withStyle(ChatFormatting.GRAY),
                        tk.translate("filter.info2").withStyle(ChatFormatting.GRAY))), root, RX, 16, W - RX - 6, 9);
        var tf = FlatButton.field(tk, root, null);
        place(tf.container(), root, RX, 27, 62, 14);
        tf.container().setEnabled(drac);
        tf.container().setTooltip(() -> FilterEditor.typeTip(SYNTAX));
        field = tf.field().setMaxLength(SensorLogic.ENTRY_MAX).setEnterPressed(this::addTyped);
        field.setTextState(TextState.create(() -> text, v -> text = v));
        GuiButton add = iconButton(root, UiIcons.ADD.sprite(), this::addTyped, () -> List.of(tk.translate("filter.add"), tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY)));
        GuiButton hand = cycleButton(root, () -> "hand", this::addHand, this::nextHeld, () -> held.tooltip(hand()));
        GuiButton clear = iconButton(root, UiIcons.CLEAR.sprite(), this::clearFilter, FilterEditor::clearTip);
        for (GuiButton b : List.of(add, hand, clear)) b.setEnabled(drac);
        place(add, root, RX + 64, 26, 16, 16);
        place(hand, root, RX + 82, 26, 16, 16);
        place(clear, root, RX + 100, 26, 16, 16);

        // #213: flat list box, rows 18 px (four show), the flat scroll bar
        GuiElement<?> frame = FlatButton.box(root);
        frame.setEnabled(drac);
        place(frame, root, RX, 45, 105, 4 * LIST_ROW + 2);
        list = new GuiList<Integer>(frame).setDisplayBuilder((parent, idx) -> new EntryRow(parent, idx)).setItemSpacing(0);
        Constraints.bind(list, frame, 1);
        new GuiText(frame, () -> tk.translate(seesAll() ? "filter.empty" : "filter.hidden")).setTextColour(ListColours::dim).setShadow(false).setWrap(true)
                .setEnabled(() -> loaded && s.getAsJsonArray("filter").isEmpty())
                .constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(RIGHT, relative(frame.get(RIGHT), -4))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(40));
        var scroll = FlatButton.scrollBar(root, Axis.Y);
        scroll.container().setEnabled(drac);
        place(scroll.container(), root, RX + 106, 45, 10, 4 * LIST_ROW + 2);
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);
        scroll.container().setTooltip(() -> List.of(tk.translate("filter.scroll"), tk.translate("filter.scroll.info").withStyle(ChatFormatting.GRAY)));

        place(label(root, () -> tk.translate("seen"), Align.LEFT).setEnabled(drac)
                .setTooltip(() -> List.of(tk.translate("seen"), tk.translate("seen.info").withStyle(ChatFormatting.GRAY))), root, RX, 124, W - RX - 6, 9);
        GuiElement<?> sf = FlatButton.box(root);
        sf.setEnabled(drac);
        place(sf, root, RX, 135, W - RX - 6, 61);
        new GuiText(sf, () -> seesAll() ? tk.translate("seen.none") : tk.translate("seen.hidden", i("sn"))).setTextColour(ListColours::dim).setShadow(false).setWrap(true)
                .setEnabled(() -> loaded && s.getAsJsonArray("seen").isEmpty())
                .constrain(LEFT, relative(sf.get(LEFT), 4)).constrain(RIGHT, relative(sf.get(RIGHT), -4))
                .constrain(TOP, relative(sf.get(TOP), 6)).constrain(HEIGHT, literal(40));
        for (int k = 0; k < SensorLogic.SEEN_MAX; k++) {
            int row = k;
            place(new GuiText(sf, () -> seenRow(row)).setTextColour(ListColours::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setEnabled(() -> row < s.getAsJsonArray("seen").size()).setTooltip(() -> seenTip(row)), sf, 4, 4 + row * ROW, SEEN_W, 9);
        }
    }

    // ------------------------------------------------------------------ building blocks

    private void para(GuiElement<?> root, int x, int y, int w, int rows, Supplier<Component> text, Supplier<Boolean> shown) {
        place(new GuiText(root, text).setTextColour(ListColours::dim).setShadow(false).setWrap(true).setAlignment(Align.LEFT).setEnabled(shown)
                .setTooltip(() -> List.of(text.get())), root, x, y, w, rows * 10);
    }

    /**
     * One number row (#88): label, minus, a box with the value (click it to type), plus. Click steps 1, Shift 10, Ctrl
     * 100, Ctrl+Shift 1000 (the scan time in steps of 5 ticks), always inside the setting's limits.
     */
    private void stepper(GuiElement<?> root, int row, String key, Supplier<Boolean> when) {
        int y = 34 + row * 16;
        Supplier<Boolean> shown = () -> !picking && when.get();
        place(label(root, () -> tk.translate("row." + key), Align.LEFT).setEnabled(shown).setTooltip(() -> rowTip(key, 0, true)), root, 6, y + 3, 62, 9);
        GuiButton minus = FlatButton.create(root, () -> dev.restjack.draconicascension.ui.UiFont.pixel("-")).setTooltip(() -> rowTip(key, -1, false)).onPress(() -> adjust(key, -1));
        GuiButton plus = FlatButton.create(root, () -> dev.restjack.draconicascension.ui.UiFont.pixel("+")).setTooltip(() -> rowTip(key, 1, false)).onPress(() -> adjust(key, 1));
        minus.setEnabled(shown);
        plus.setEnabled(shown);
        place(minus, root, 70, y, 14, 14);
        place(plus, root, 128, y, 14, 14);
        var box = FlatButton.flatten(NumberBox.create(tk, root, (java.util.function.Function<String, NumberInput.Typed>) t -> read(key, t), () -> number(key), v -> shown(key, v),
                t -> typed(key, t)));
        box.container().setEnabled(shown);
        box.container().setTooltip(() -> rowTip(key, 0, true));
        place(box.container(), root, 86, y, 40, 14);
    }

    private Component watchName(int w) {
        return tk.translate("watch." + SensorLogic.WATCH_KEYS[w]);
    }

    private static String hour(long h) {
        return String.format(Locale.ROOT, "%02d:00", Math.floorMod(h, 24));
    }

    // ------------------------------------------------------------------ numbers (#88)

    /** The limits and steps of a number row, from the screen's copy of the tier's limits. */
    private NumberInput spec(String key) {
        return switch (key) {
            case "from", "to" -> SensorLogic.hours();
            case "range" -> NumberInput.numbers(1, Math.max(1, i("rmax")));
            case "iv" -> NumberInput.numbers(i("ivmin"), Math.max(i("ivmin"), SensorLogic.MAX_INTERVAL)).unit(5).suffix(" ticks");
            case "full" -> SensorLogic.levels(i("con"));
            default -> SensorLogic.levels(1);
        };
    }

    /** The state key a row shows. */
    private static String field(String key) {
        return switch (key) {
            case "range" -> "r";
            case "on" -> "con";
            case "full" -> "cfull";
            default -> key;
        };
    }

    private long number(String key) {
        return l(field(key));
    }

    /** How a row writes its value: "06:00", "0.25 s", "8". */
    private static String shown(String key, long v) {
        return switch (key) {
            case "from", "to" -> hour(v);
            case "iv" -> NumberFormat.seconds((int) v);
            default -> String.valueOf(v);
        };
    }

    /** Typed text as a value: hours take "6" or "06:00", the scan time seconds ("2.5") or ticks ("50 ticks"). */
    private NumberInput.Typed read(String key, String typed) {
        return switch (key) {
            case "from", "to" -> SensorLogic.typedHour(typed);
            case "iv" -> SensorLogic.typedInterval(spec(key), typed);
            default -> spec(key).typed(typed);
        };
    }

    private List<Component> rowTip(String key, int dir, boolean box) {
        NumberInput in = spec(key);
        List<Component> t = new ArrayList<>(List.of(tk.translate("row." + key), Component.literal(shown(key, number(key))).withStyle(value()),
                tk.translate("row." + key + ".info", shown(key, in.min()), shown(key, in.max())).withStyle(ChatFormatting.GRAY)));
        if (key.equals("iv")) t.add(tk.translate("row.iv.ticks").withStyle(ChatFormatting.GRAY));
        t.addAll(hints(box ? NumberInput.typeHints() : in.hints(dir)));
        return t;
    }

    private void adjust(String key, int dir) {
        if (!editable()) return;
        set(key, spec(key).next(number(key), dir, NumberBox.shift(), NumberBox.ctrl()), null);
    }

    private void typed(String key, NumberInput.Typed t) {
        if (!editable()) return;
        if (!t.ok()) {
            say(NumberBox.message(t, v -> shown(key, v)));
            return;
        }
        set(key, t.value(), t.result() == NumberInput.Result.SNAPPED ? t : null);
    }

    /** Local copy first (On at pushes Full at up), then the new value to the server, which checks it again. */
    private void set(String key, long v, NumberInput.Typed snapped) {
        s.addProperty(field(key), v);
        if (key.equals("on") && i("cfull") < v) s.addProperty("cfull", v);
        if (snapped != null) say(NumberBox.message(snapped, x -> shown(key, x)));
        else say("row." + key, key.equals("range") ? v + " (" + (2 * v + 1) + ")" : shown(key, v));
        JsonObject m = new JsonObject();
        m.addProperty("v", v);
        send(key, m);
    }

    // ------------------------------------------------------------------ text

    /** The stats box's lines in full (a long line is trimmed in the box). */
    private List<Component> statsTip(List<Supplier<Component>> lines) {
        List<Component> t = new ArrayList<>(List.of(tk.translate("stats"), tk.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        for (Supplier<Component> l : lines) {
            Component c = l.get();
            if (!c.getString().isEmpty()) t.add(c.copy().withStyle(ChatFormatting.AQUA));
        }
        t.add(outLine().copy().withStyle(ChatFormatting.AQUA)); // #213: the output signal, no longer a line in the box
        t.addAll(outTip().subList(2, outTip().size()));
        return t;
    }

    /** False for a player outside the owner's team: the server leaves out names. */
    private boolean seesAll() {
        return !s.has("all") || b("all");
    }

    private List<Component> watchTip() {
        List<Component> t = new ArrayList<>();
        t.add(tk.translate("watch"));
        t.add(watchName(watch()).copy().withStyle(ChatFormatting.GOLD));
        t.add(tk.translate("help." + SensorLogic.WATCH_KEYS[watch()]).withStyle(ChatFormatting.GRAY));
        t.addAll(hints(KeyHints.of().click(lang + (picking ? "watch.close" : "watch.open"))));
        return t;
    }

    /** "Rain", or a locked one: "Ward entities: Chaotic+" (#213: the row draws it in the list grey, #209; #207: was "opens at Chaotic", cut on the row). */
    private Component watchRow(int w) {
        // #102: the picked row has a tick as well as its fill
        if (SensorLogic.allowed(tier(), w)) return watch() == w ? Component.literal("\u2713 ").append(watchName(w)) : watchName(w);
        return tk.translate("watch.locked", watchName(w), tierName(SensorLogic.watchTier(w)));
    }

    private List<Component> watchRowTip(int w) {
        List<Component> t = new ArrayList<>(List.of(watchName(w).copy().withStyle(ChatFormatting.GOLD),
                tk.translate("help." + SensorLogic.WATCH_KEYS[w]).withStyle(ChatFormatting.GRAY)));
        if (!SensorLogic.allowed(tier(), w)) t.add(tk.translate("watch.locked.info", tierName(SensorLogic.watchTier(w))).withStyle(ChatFormatting.RED));
        else if (w == watch()) t.add(tk.translate("watch.picked").withStyle(ChatFormatting.GREEN));
        else t.addAll(hints(KeyHints.of().click(lang + "watch.pick")));
        return t;
    }

    private static Component tierName(int tier) {
        return Component.translatable("screen.draconicascension.sensor.tier." + SensorLogic.TIER_NAMES[SensorLogic.tier(tier)]);
    }

    /**
     * The output number's tooltip in the shared redstone output words (#148): "Redstone output", "Signal now: 12", what
     * it gives, and on Draconic+ that the comparator reads the value before Invert (#118).
     */
    private List<Component> outTip() {
        List<Component> t = new ArrayList<>(List.of(Component.translatable(RedstoneOutput.LABEL),
                RedstoneOutputPicker.now(i("out")).withStyle(ChatFormatting.GOLD), tk.translate("out.info").withStyle(ChatFormatting.GRAY)));
        if (SensorLogic.hasComparator(tier())) t.add(tk.translate("toggle.inv.cmp").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private List<Component> invertTip() {
        return List.of(tk.translate("toggle.inv"), onOff(b("inv")), tk.translate("toggle.inv.info").withStyle(ChatFormatting.GRAY),
                tk.translate("toggle.inv.cmp").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> catTip(int c) {
        boolean on = (i("cats") & (1 << c)) != 0;
        return List.of(tk.translate("cat." + SensorLogic.CAT_KEYS[c]), onOff(on), tk.translate("cat." + SensorLogic.CAT_KEYS[c] + ".info").withStyle(ChatFormatting.GRAY));
    }

    private Component wardLine() {
        if (str("st").equals("no_ward")) return tk.translate("st.no_ward").withStyle(good(false));
        return tk.translate("ward.chunks", i("wards"), i("wardt"));
    }

    private Component valueText() {
        int w = watch();
        long v = l("v");
        if (SensorLogic.isOnOff(w)) return tk.translate("val." + SensorLogic.WATCH_KEYS[w] + "." + (v > 0 ? "yes" : "no"));
        return tk.translate(v >= SensorLogic.COUNT_CAP ? "val.count_cap" : "val.count", v);
    }

    private Component nowLine() {
        if (!str("st").equals("running")) return tk.translate("now", tk.translate("st." + str("st")).withStyle(good(false)));
        return tk.translate("now", valueText().copy().withStyle(value()));
    }

    private Component outLine() {
        return tk.translate(b("inv") ? "out.line.inv" : "out.line", i("out"));
    }

    /** Draconic+: the comparator, which reads the value before Invert. */
    private Component cmpLine() {
        return SensorLogic.hasComparator(tier()) ? tk.translate("cmp.line", i("cmp")) : Component.empty();
    }

    private Component areaLine() {
        return switch (watch()) {
            case SensorLogic.W_BOX -> tk.translate("area.box", 2 * i("r") + 1);
            case SensorLogic.W_WARD -> tk.translate("ward.chunks", i("wards"), i("wardt"));
            case SensorLogic.W_TIME -> tk.translate("area.time", hour(i("from")), hour(i("to")));
            default -> tk.translate("area.weather");
        };
    }

    private Component nextLine() {
        if (SensorLogic.isOnOff(watch())) return tk.translate("next.second");
        return tk.translate("next", NumberFormat.seconds(i("iv")), NumberFormat.seconds(i("next")));
    }

    private Component seenRow(int row) {
        JsonArray a = s.getAsJsonArray("seen");
        if (row >= a.size()) return Component.empty();
        JsonObject e = a.get(row).getAsJsonObject();
        // #280: the name takes the "..." so the time stays whole ("Rotten Flesh  4 s a..." lost the time); hover shows both
        String ago = "  " + tk.translate("seen.ago", NumberFormat.durationShort(e.get("ago").getAsLong())).getString();
        String name = Texts.trimHead(dev.restjack.draconicascension.ui.UiFont.current(),
                SensorTile.seenName(e.get("n").getAsString(), e.get("lit").getAsBoolean()).getString(), ago, SEEN_W);
        return Component.empty().append(Component.literal(name)).append(Component.literal(ago).withColor(ListColours.dim() & 0xFFFFFF));
    }

    private List<Component> seenTip(int row) {
        JsonArray a = s.getAsJsonArray("seen");
        if (row >= a.size()) return List.of();
        JsonObject e = a.get(row).getAsJsonObject();
        return List.of(SensorTile.seenName(e.get("n").getAsString(), e.get("lit").getAsBoolean()).copy().withStyle(ChatFormatting.AQUA),
                tk.translate("seen.ago.long", NumberFormat.duration(e.get("ago").getAsLong())).withStyle(ChatFormatting.GRAY));
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.sensor.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.tier." + tier()).withStyle(ChatFormatting.GRAY),
                tk.translate("info.edit").withStyle(ChatFormatting.GRAY)));
        // #213: grey (the Info window draws it in its own text colour; dark grey was unreadable on the dark window)
        if (tier() < SensorLogic.CHAOTIC) tip.add(Component.translatable("tooltip.draconicascension.sensor.upgrade").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component summary() {
        if (!b("edit")) return StatusBox.paint(tk.translate("locked", str("owner")), StatusState.STOPPED);
        if (str("st").equals("starting")) return StatusBox.paint(tk.translate("st.starting"), StatusState.WAITING);
        if (!str("st").equals("running")) return StatusBox.paint(tk.translate("st." + str("st")), StatusState.STOPPED);
        return StatusBox.paint(tk.translate("sum", i("out"), valueText()), i("out") > 0 ? StatusState.WORKING : StatusState.WAITING);
    }

    /** Status line 2 (#213 audit: it repeated the Watch and Invert buttons): when it reads next. */
    private Component settingsLine() {
        return nextLine();
    }

    // ------------------------------------------------------------------ actions

    /** Loaded and this player may change the sensor (owner, owner's team or an op); says so when not. */
    private boolean editable() {
        if (!ready()) return false;
        if (!b("edit")) {
            say("locked", str("owner"));
            return false;
        }
        return true;
    }

    private void toggleList() {
        if (!ready()) return;
        picking = !picking;
        say(picking ? "watch_open" : "watch_close");
    }

    /** A row of the watch list: pick it (sent as its number, the server checks the tier), or say which tier opens it. */
    private void pickWatch(int w) {
        if (!SensorLogic.allowed(tier(), w)) {
            say("watch_locked", watchName(w), tierName(SensorLogic.watchTier(w)));
            return;
        }
        if (!editable()) return;
        picking = false;
        if (w == watch()) {
            say("watch_same", watchName(w));
            return;
        }
        s.addProperty("w", w);
        say("watch", watchName(w));
        JsonObject m = new JsonObject();
        m.addProperty("v", w);
        send("watch", m);
    }

    private void flipInvert() {
        if (!editable()) return;
        boolean v = !b("inv");
        s.addProperty("inv", v);
        say(v ? "inv_on" : "inv_off");
        send("inv");
    }

    private void flipCat(int c) {
        if (!editable()) return;
        int cats = i("cats") ^ (1 << c);
        s.addProperty("cats", cats);
        say((cats & (1 << c)) != 0 ? "cat_on" : "cat_off", tk.translate("cat." + SensorLogic.CAT_KEYS[c]));
        JsonObject m = new JsonObject();
        m.addProperty("i", c);
        send("cat", m);
    }

    // ------------------------------------------------------------------ filter (shared editor, #120)

    private static ItemStack hand() {
        var p = Minecraft.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getMainHandItem();
    }

    private void addTyped() {
        if (!editable()) return;
        if (text.strip().length() > SensorLogic.ENTRY_MAX) {
            say(FilterEditor.problem(FilterList.Problem.TOO_LONG, text.strip(), SYNTAX));
            return;
        }
        FilterList.Parsed p = FilterList.parse(text, SYNTAX, SensorView::isEntity, SensorView::isItem);
        if (!p.ok()) {
            say(FilterEditor.problem(p.problem(), text.strip(), SYNTAX));
            return;
        }
        if (!addEntry(p.entry())) return;
        text = "";
        JsonObject m = new JsonObject();
        m.addProperty("v", p.entry());
        send("fadd", m);
    }

    /** Click: add the picked choice (the held item as a dropped item, or a spawn egg's mob). Sent as a typed entry. */
    private void addHand() {
        if (!editable()) return;
        String e = held.current(hand());
        if (e == null) {
            say(FilterEditor.heldEmpty());
            return;
        }
        if (!addEntry(e)) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", e);
        send("fadd", m);
    }

    /** Right-click: the next choice. */
    private void nextHeld() {
        held.next(hand());
        say(held.said(hand()));
    }

    /** Local copy first; false (with a message) when full or already there. */
    private boolean addEntry(String e) {
        JsonArray f = s.getAsJsonArray("filter");
        List<String> now = new ArrayList<>();
        for (JsonElement x : f) now.add(x.getAsString());
        FilterList.Added a = FilterList.check(now, e, SensorLogic.FILTER_MAX);
        say(FilterEditor.added(a, e, SYNTAX));
        if (a != FilterList.Added.ADDED) return false;
        f.add(e);
        s.addProperty("fn", f.size());
        refreshList();
        return true;
    }

    private void removeEntry(int idx) {
        if (!editable()) return;
        JsonArray f = s.getAsJsonArray("filter");
        if (idx < 0 || idx >= f.size()) return;
        String e = f.remove(idx).getAsString();
        s.addProperty("fn", f.size());
        say(FilterEditor.removed(e, SYNTAX));
        refreshList();
        JsonObject m = new JsonObject();
        m.addProperty("i", idx);
        send("fdel", m);
    }

    private void clearFilter() {
        if (!editable()) return;
        if (s.getAsJsonArray("filter").isEmpty()) {
            say(FilterEditor.cleared(true));
            return;
        }
        s.add("filter", new JsonArray());
        s.addProperty("fn", 0);
        say(FilterEditor.cleared(false));
        refreshList();
        send("fclear");
    }

    private static boolean isEntity(String id) {
        Identifier i = Identifier.tryParse(id);
        return i != null && BuiltInRegistries.ENTITY_TYPE.containsKey(i);
    }

    private static boolean isItem(String id) {
        Identifier i = Identifier.tryParse(id);
        return i != null && BuiltInRegistries.ITEM.containsKey(i) && !id.equals("minecraft:air");
    }

    /** "Player: Steve", "Mob: Zombie", "Dropped item: Diamond" (the shared words, #120). */
    private Component describe(String e) {
        return FilterEditor.describe(e, SYNTAX);
    }

    /** #207: the entry's name alone ("Steve", "Zombie", "Diamond"): the shared words' argument, else the whole text. */
    private Component entryName(String e) {
        Component d = describe(e);
        if (d.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc && tc.getArgs().length > 0) {
            Object a = tc.getArgs()[0];
            return a instanceof Component c ? c : Component.literal(String.valueOf(a));
        }
        return d;
    }

    @Override
    void onReceive() {
        refreshList();
    }

    private void refreshList() {
        if (list == null) return;
        List<Integer> keys = new ArrayList<>();
        for (int k = 0; k < s.getAsJsonArray("filter").size(); k++) keys.add(k);
        if (!keys.equals(list.getList())) {
            list.getList().clear();
            list.getList().addAll(keys);
            list.markDirty();
        }
    }

    @Override
    boolean escape() {
        if (picking) {
            picking = false;
            say("watch_close");
            return true;
        }
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            text = "";
            say("edit_cancelled");
            return true;
        }
        return false;
    }

    private static String fit(Font font, String t, int width) {
        return Texts.trim(font, t, width);
    }

    /** One filter row: what it is, and an "x" on the right that removes it. */
    private final class EntryRow extends GuiElement<EntryRow> implements BackgroundRender {
        private final int idx;
        private double mx;

        EntryRow(@NotNull GuiParent<?> parent, int idx) {
            super(parent);
            this.idx = idx;
            constrain(HEIGHT, literal(LIST_ROW));
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private String entry() {
            JsonArray f = s.getAsJsonArray("filter");
            return idx < f.size() ? f.get(idx).getAsString() : null;
        }

        private boolean onX(double x) {
            return xMax() - x < 12;
        }

        private List<Component> tip() {
            String e = entry();
            if (e == null) return List.of();
            if (onX(mx)) return withHints(List.of(describe(e).copy().withStyle(ChatFormatting.AQUA)), KeyHints.of().click(FilterEditor.HINT_REMOVE));
            return withHints(FilterEditor.entryTip(e, SYNTAX, tk.translate("filter.row." + SensorLogic.kind(e)), null),
                    KeyHints.of().click(lang + "filter.remove_x"));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (entry() == null || !isMouseOver() || button != 0 || !onX(mouseX)) return false;
            removeEntry(idx);
            UiSounds.Client.click();
            return true;
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            String e = entry();
            if (e == null) return;
            Font font = render.font();
            double x = xMin(), y = yMin(), right = xMax();
            boolean hover = isMouseOver();
            if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
            char k = SensorLogic.kind(e);
            int colour = ListColours.on(k == 'p' ? 0xFF70D0FF : k == 'i' ? 0xFFE0A640 : ListColours.text());
            // #207: two lines in an 18 px row: the name, then its kind dim ("Rotten Flesh" / "Dropped item"; #280: was
            // "Dropped item entry", cut; the tooltip has the entry in full)
            render.drawString(fit(font, entryName(e).getString(), (int) (right - x - 16)), x + 3, y + 1, colour, false);
            render.drawString(fit(font, tk.translate("filter.row." + k).getString(), (int) (right - x - 16)), x + 3, y + 10, ListColours.dim(), false);
            // #213: the flat cross, grey until pointed at (a red x on every row read as errors)
            boolean xHover = hover && onX(mouseX);
            FlatButton.cross(render, right - 10, y + 5.5, 7, xHover ? ListColours.on(0xFFFF5050) : ListColours.dim());
        }
    }
}
