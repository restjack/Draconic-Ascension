package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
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
import dev.restjack.draconicascension.sensor.SensorTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Draconic Sensor screen (job 09), 316 x 230 (fits 320 x 240). Left: the watch (cycle), Invert, up to four -/+ rows that
 * follow the watch, the entity categories, the Rift channel (Chaotic) and a stats box. Right (Draconic+): the filter list
 * with a text field, and the "Seen" list. Status box across the bottom.
 */
final class SensorView extends GadgetView {
    private static final int W = 316, H = 230, ROW = 11, RX = 176;
    private static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A;
    private static final String[] CAT_ICON = {"players", "hostile", "passive", "ground_items"};

    private GuiList<Integer> list;
    private GuiTextField field;
    private String text = "";

    SensorView(BlockPos pos) {
        super(pos, "sensor");
    }

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("t", 0);
        o.addProperty("w", 0);
        o.addProperty("r", 8);
        o.addProperty("rmax", 8);
        o.addProperty("iv", 20);
        o.addProperty("ivmin", 20);
        o.addProperty("from", 6);
        o.addProperty("to", 18);
        o.addProperty("con", 1);
        o.addProperty("cfull", 15);
        o.addProperty("pon", 1);
        o.addProperty("pfull", 100);
        o.addProperty("st", "running");
        o.add("filter", new JsonArray());
        o.add("seen", new JsonArray());
        o.add("chans", new JsonArray());
        o.addProperty("edit", true);
        o.addProperty("all", true);
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof SensorTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    private int tier() { return SensorLogic.tier(i("t")); }
    private int watch() { return SensorLogic.validWatch(tier(), i("w")); }

    @Override
    void build(GuiElement<?> root) {
        // watch + invert
        GuiButton wb = tk.createFlat3DButton(root, () -> tk.translate("watch.button", watchName(watch()))).setTooltip(this::watchTip)
                .onPress(() -> cycleWatch(1), GuiButton.LEFT_CLICK).onPress(() -> cycleWatch(-1), GuiButton.RIGHT_CLICK);
        place(wb, root, 6, 16, 128, 14);
        place(toggle(root, () -> "invert", this::flipInvert, () -> b("inv"), toggleTip("inv", () -> b("inv"))), root, 138, 15, 16, 16);
        place(label(root, () -> Component.literal(String.valueOf(i("out"))).withStyle(i("out") > 0 ? ChatFormatting.RED : ChatFormatting.GRAY), Align.CENTER)
                .setTooltip(() -> List.of(tk.translate("out"), tk.translate("out.info").withStyle(ChatFormatting.GRAY))), root, 156, 19, 14, 9);

        // the -/+ rows follow the watch
        para(root, 6, 36, 164, 4, () -> tk.translate("help." + SensorLogic.WATCH_KEYS[watch()]), () -> SensorLogic.isOnOff(watch()) && watch() != SensorLogic.W_TIME);
        para(root, 6, 68, 164, 3, () -> tk.translate("help.time"), () -> watch() == SensorLogic.W_TIME);
        stepper(root, 0, "from", () -> watch() == SensorLogic.W_TIME, () -> hour(i("from")));
        stepper(root, 1, "to", () -> watch() == SensorLogic.W_TIME, () -> hour(i("to")));
        stepper(root, 0, "range", () -> watch() == SensorLogic.W_BOX, () -> String.valueOf(i("r")));
        stepper(root, 1, "iv", () -> !SensorLogic.isOnOff(watch()), () -> SensorLogic.seconds(i("iv")));
        stepper(root, 2, "on", () -> !SensorLogic.isOnOff(watch()), () -> level(i(onKey())));
        stepper(root, 3, "full", () -> !SensorLogic.isOnOff(watch()), () -> level(i(fullKey())));
        // ward: row 0 says which ward; energy: row 0 is the source
        place(label(root, this::wardLine, Align.LEFT).setEnabled(() -> watch() == SensorLogic.W_WARD).setTooltip(() -> List.of(tk.translate("ward"),
                tk.translate("ward.info").withStyle(ChatFormatting.GRAY))), root, 6, 37, 164, 9);
        GuiButton src = tk.createFlat3DButton(root, () -> tk.translate("src.button", tk.translate("src." + SensorLogic.SRC_KEYS[src()])))
                .setTooltip(this::srcTip).onPress(() -> cycleSrc(1), GuiButton.LEFT_CLICK).onPress(() -> cycleSrc(-1), GuiButton.RIGHT_CLICK);
        src.setEnabled(() -> watch() == SensorLogic.W_ENERGY);
        place(src, root, 6, 34, 146, 14);
        GuiButton unlink = iconButton(root, "clear", this::unlink, () -> List.of(tk.translate("unlink"),
                tk.translate("unlink.info", coreText(), str("cdim")).withStyle(ChatFormatting.GRAY)));
        unlink.setEnabled(() -> watch() == SensorLogic.W_ENERGY && src() == SensorLogic.SRC_CORE);
        place(unlink, root, 154, 33, 16, 16);

        // entity categories
        for (int k = 0; k < 4; k++) {
            int c = k;
            GuiButton t = toggle(root, () -> CAT_ICON[c], () -> flipCat(c), () -> (i("cats") & (1 << c)) != 0, () -> catTip(c));
            t.setEnabled(() -> SensorLogic.isCount(watch()) && (SensorLogic.catMask(tier()) & (1 << c)) != 0);
            place(t, root, 6 + k * 18, 100, 16, 16);
        }
        place(label(root, () -> tk.translate("cats"), Align.LEFT).setEnabled(() -> SensorLogic.isCount(watch()))
                .setTooltip(() -> List.of(tk.translate("cats"), tk.translate("cats.info").withStyle(ChatFormatting.GRAY))), root, 80, 104, 90, 9);

        // Rift channel (Chaotic)
        GuiButton chan = tk.createFlat3DButton(root, this::chanText).setTooltip(this::chanTip)
                .onPress(() -> cycleChannel(1), GuiButton.LEFT_CLICK).onPress(() -> cycleChannel(-1), GuiButton.RIGHT_CLICK);
        chan.setEnabled(() -> SensorLogic.hasRift(tier()));
        place(chan, root, 6, 120, 164, 14);
        new GuiRectangle(chan).fill(() -> 0xFF000000 | (i("chc") & 0xFFFFFF)).setEnabled(() -> !str("chan").isEmpty() && s.has("chc"))
                .constrain(LEFT, relative(chan.get(LEFT), 3)).constrain(TOP, relative(chan.get(TOP), 3))
                .constrain(WIDTH, literal(8)).constrain(HEIGHT, literal(8));
        place(label(root, () -> tk.translate("chan.locked").withStyle(ChatFormatting.GRAY), Align.LEFT).setEnabled(() -> !SensorLogic.hasRift(tier()))
                .setTooltip(() -> List.of(tk.translate("chan"), tk.translate("chan.locked.info").withStyle(ChatFormatting.GRAY))), root, 6, 123, 164, 9);

        // stats
        List<Supplier<Component>> lines = List.of(this::nowLine, this::outLine, this::areaLine, this::nextLine, this::riftLine);
        GuiRectangle stats = tk.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(() -> statsTip(lines));
        place(stats, root, 6, 138, 164, 58);
        for (int k = 0; k < lines.size(); k++)
            place(new GuiText(stats, lines.get(k)).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    stats, 3, 3 + k * 11, 158, 9);

        buildRight(root);
        statusBox(root, 6, 200, W - 12, this::summary, this::settingsLine);
    }

    /** Right column: filter + Seen (Draconic and up), or one line saying so. */
    private void buildRight(GuiElement<?> root) {
        Supplier<Boolean> drac = () -> SensorLogic.hasFilters(tier());
        para(root, RX, 18, W - RX - 6, 3, () -> tk.translate("right.locked"), () -> !drac.get());

        place(label(root, () -> tk.translate("filter.head", s.has("fn") ? i("fn") : s.getAsJsonArray("filter").size(), SensorLogic.FILTER_MAX), Align.LEFT).setEnabled(drac)
                .setTooltip(() -> List.of(tk.translate("filter"), tk.translate("filter.info").withStyle(ChatFormatting.GRAY),
                        tk.translate("filter.info2").withStyle(ChatFormatting.GRAY))), root, RX, 16, W - RX - 6, 9);
        var tf = tk.createTextField(root);
        place(tf.container(), root, RX, 27, 80, 14);
        tf.container().setEnabled(drac);
        tf.container().setTooltip(() -> List.of(tk.translate("filter.type"), tk.translate("filter.type.info").withStyle(ChatFormatting.GRAY),
                tk.translate("filter.type.info2").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(SensorLogic.ENTRY_MAX).setEnterPressed(this::addTyped);
        field.setTextState(TextState.create(() -> text, v -> text = v));
        GuiButton add = iconButton(root, "add", this::addTyped, () -> List.of(tk.translate("filter.add"), tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY)));
        GuiButton hand = iconButton(root, "hand", this::addHand, this::handTip);
        GuiButton clear = iconButton(root, "clear", this::clearFilter, () -> List.of(tk.translate("filter.clear"), tk.translate("filter.clear.info").withStyle(ChatFormatting.GRAY)));
        for (GuiButton b : List.of(add, hand, clear)) b.setEnabled(drac);
        place(add, root, RX + 82, 26, 16, 16);
        place(hand, root, RX + 100, 26, 16, 16);
        place(clear, root, RX + 118, 26, 16, 16);

        GuiRectangle frame = new GuiRectangle(root).rectangle(LIST_BG, LIST_EDGE);
        frame.setEnabled(drac);
        place(frame, root, RX, 45, 123, 68);
        list = new GuiList<Integer>(frame).setDisplayBuilder((parent, idx) -> new EntryRow(parent, idx)).setItemSpacing(0);
        Constraints.bind(list, frame, 1);
        new GuiText(frame, () -> tk.translate(seesAll() ? "filter.empty" : "filter.hidden")).setTextColour(DIM).setShadow(false).setWrap(true)
                .setEnabled(() -> loaded && s.getAsJsonArray("filter").isEmpty())
                .constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(RIGHT, relative(frame.get(RIGHT), -4))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(40));
        var scroll = tk.vanillaScrollBar(root, Axis.Y);
        scroll.container().setEnabled(drac);
        place(scroll.container(), root, RX + 124, 45, 10, 68);
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);
        scroll.container().setTooltip(() -> List.of(tk.translate("filter.scroll"), tk.translate("filter.scroll.info").withStyle(ChatFormatting.GRAY)));

        place(label(root, () -> tk.translate("seen"), Align.LEFT).setEnabled(drac)
                .setTooltip(() -> List.of(tk.translate("seen"), tk.translate("seen.info").withStyle(ChatFormatting.GRAY))), root, RX, 118, W - RX - 6, 9);
        GuiRectangle sf = new GuiRectangle(root).rectangle(LIST_BG, LIST_EDGE);
        sf.setEnabled(drac);
        place(sf, root, RX, 129, W - RX - 6, 57);
        new GuiText(sf, () -> seesAll() ? tk.translate("seen.none") : tk.translate("seen.hidden", i("sn"))).setTextColour(DIM).setShadow(false).setWrap(true)
                .setEnabled(() -> loaded && s.getAsJsonArray("seen").isEmpty())
                .constrain(LEFT, relative(sf.get(LEFT), 4)).constrain(RIGHT, relative(sf.get(RIGHT), -4))
                .constrain(TOP, relative(sf.get(TOP), 6)).constrain(HEIGHT, literal(40));
        for (int k = 0; k < SensorLogic.SEEN_MAX; k++) {
            int row = k;
            place(new GuiText(sf, () -> seenRow(row)).setTextColour(() -> LIST_TEXT).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setEnabled(() -> row < s.getAsJsonArray("seen").size()).setTooltip(() -> seenTip(row)), sf, 3, 2 + row * ROW, W - RX - 12, 9);
        }
    }

    // ------------------------------------------------------------------ building blocks

    private void para(GuiElement<?> root, int x, int y, int w, int rows, Supplier<Component> text, Supplier<Boolean> shown) {
        place(new GuiText(root, text).setTextColour(() -> DIM).setShadow(false).setWrap(true).setAlignment(Align.LEFT).setEnabled(shown)
                .setTooltip(() -> List.of(text.get())), root, x, y, w, rows * 10);
    }

    /** One "-  value  +" row: label (tooltip), the two buttons (Shift = bigger step), the value. */
    private void stepper(GuiElement<?> root, int row, String key, Supplier<Boolean> shown, Supplier<String> value) {
        int y = 34 + row * 16;
        Supplier<List<Component>> tip = () -> List.of(tk.translate("row." + key), Component.literal(value.get()).withStyle(value()),
                tk.translate("row." + key + ".info", minText(key), maxText(key)).withStyle(ChatFormatting.GRAY),
                tk.translate("row.shift").withStyle(ChatFormatting.DARK_GRAY));
        place(label(root, () -> tk.translate("row." + key), Align.LEFT).setEnabled(shown).setTooltip(tip), root, 6, y + 3, 62, 9);
        GuiButton minus = tk.createFlat3DButton(root, () -> Component.literal("-")).setTooltip(tip).onPress(() -> adjust(key, -1));
        GuiButton plus = tk.createFlat3DButton(root, () -> Component.literal("+")).setTooltip(tip).onPress(() -> adjust(key, 1));
        minus.setEnabled(shown);
        plus.setEnabled(shown);
        place(minus, root, 70, y, 14, 14);
        place(plus, root, 128, y, 14, 14);
        place(label(root, () -> Component.literal(value.get()), Align.CENTER).setEnabled(shown).setTooltip(tip), root, 86, y + 3, 40, 9);
    }

    // ------------------------------------------------------------------ text

    private Component watchName(int w) {
        return tk.translate("watch." + SensorLogic.WATCH_KEYS[w]);
    }

    private static String hour(int h) {
        return String.format(Locale.ROOT, "%02d:00", Math.floorMod(h, 24));
    }

    private String onKey() {
        return watch() == SensorLogic.W_ENERGY ? "pon" : "con";
    }

    private String fullKey() {
        return watch() == SensorLogic.W_ENERGY ? "pfull" : "cfull";
    }

    private String level(int v) {
        return watch() == SensorLogic.W_ENERGY ? v + "%" : String.valueOf(v);
    }

    private String minText(String key) {
        return switch (key) {
            case "from", "to" -> "00:00";
            case "range" -> "1";
            case "iv" -> SensorLogic.seconds(i("ivmin"));
            default -> level(SensorLogic.onMin(watch()));
        };
    }

    private String maxText(String key) {
        return switch (key) {
            case "from", "to" -> "23:00";
            case "range" -> String.valueOf(i("rmax"));
            case "iv" -> SensorLogic.seconds(SensorLogic.MAX_INTERVAL);
            default -> level(SensorLogic.levelMax(watch()));
        };
    }

    private int src() {
        return Math.floorMod(i("src"), SensorLogic.SRC_KEYS.length);
    }

    /** The stats box's lines in full (a long line, such as far core coordinates, is trimmed in the box). */
    private List<Component> statsTip(List<Supplier<Component>> lines) {
        List<Component> t = new ArrayList<>(List.of(tk.translate("stats"), tk.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        for (Supplier<Component> l : lines) {
            Component c = l.get();
            if (!c.getString().isEmpty()) t.add(c.copy().withStyle(ChatFormatting.AQUA));
        }
        return t;
    }

    /** False for a player outside the owner's team: the server leaves out names and the core's position. */
    private boolean seesAll() {
        return !s.has("all") || b("all");
    }

    private Component coreText() {
        if (!str("core").isEmpty()) return Component.literal(str("core"));
        return tk.translate(b("clinked") ? "core.hidden" : "core.none");
    }

    private List<Component> watchTip() {
        List<Component> t = new ArrayList<>();
        t.add(tk.translate("watch"));
        t.add(watchName(watch()).copy().withStyle(ChatFormatting.GOLD));
        t.add(tk.translate("help." + SensorLogic.WATCH_KEYS[watch()]).withStyle(ChatFormatting.GRAY));
        List<String> have = new ArrayList<>();
        for (int w = 0; w < SensorLogic.WATCH_KEYS.length; w++) if (SensorLogic.allowed(tier(), w)) have.add(watchName(w).getString());
        t.add(tk.translate("watch.list", String.join(", ", have)).withStyle(ChatFormatting.DARK_AQUA));
        t.add(tk.translate("watch.cycle").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private List<Component> srcTip() {
        return List.of(tk.translate("src"), tk.translate("src." + SensorLogic.SRC_KEYS[src()]).withStyle(ChatFormatting.GOLD),
                tk.translate("src." + SensorLogic.SRC_KEYS[src()] + ".info").withStyle(ChatFormatting.GRAY),
                tk.translate("watch.cycle").withStyle(ChatFormatting.DARK_GRAY));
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
        if (w == SensorLogic.W_ENERGY) return tk.translate("val.energy", v);
        return tk.translate(v >= SensorLogic.COUNT_CAP ? "val.count_cap" : "val.count", v);
    }

    private Component nowLine() {
        if (!str("st").equals("running")) return tk.translate("now", tk.translate("st." + str("st")).withStyle(good(false)));
        return tk.translate("now", valueText().copy().withStyle(value()));
    }

    private Component outLine() {
        return SensorLogic.hasComparator(tier()) ? tk.translate("out.line.cmp", i("out"), i("cmp")) : tk.translate("out.line", i("out"));
    }

    private Component areaLine() {
        return switch (watch()) {
            case SensorLogic.W_BOX -> tk.translate("area.box", 2 * i("r") + 1);
            case SensorLogic.W_WARD -> tk.translate("ward.chunks", i("wards"), i("wardt"));
            case SensorLogic.W_ENERGY -> src() == SensorLogic.SRC_CORE ? tk.translate("area.core", coreText())
                    : src() == SensorLogic.SRC_REACTOR ? tk.translate("area.reactor") : tk.translate("area.channel");
            case SensorLogic.W_TIME -> tk.translate("area.time", hour(i("from")), hour(i("to")));
            default -> tk.translate("area.weather");
        };
    }

    private Component nextLine() {
        if (SensorLogic.isOnOff(watch())) return tk.translate("next.second");
        return tk.translate("next", SensorLogic.seconds(i("iv")), SensorLogic.seconds(i("next")));
    }

    private Component riftLine() {
        if (!SensorLogic.hasRift(tier())) return Component.empty();
        if (str("chan").isEmpty()) return tk.translate("rift.none").withStyle(ChatFormatting.GRAY);
        if (!b("son")) return tk.translate("rift.waiting").withStyle(good(false));
        return tk.translate("rift.on", i("chsig"));
    }

    private Component seenRow(int row) {
        JsonArray a = s.getAsJsonArray("seen");
        if (row >= a.size()) return Component.empty();
        JsonObject e = a.get(row).getAsJsonObject();
        return Component.empty().append(SensorTile.seenName(e.get("n").getAsString(), e.get("lit").getAsBoolean()))
                .append(Component.literal("  ")).append(tk.translate("seen.ago", e.get("ago").getAsLong()).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> seenTip(int row) {
        JsonArray a = s.getAsJsonArray("seen");
        if (row >= a.size()) return List.of();
        JsonObject e = a.get(row).getAsJsonObject();
        return List.of(SensorTile.seenName(e.get("n").getAsString(), e.get("lit").getAsBoolean()).copy().withStyle(ChatFormatting.AQUA),
                tk.translate("seen.ago.long", e.get("ago").getAsLong()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.sensor.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.tier." + tier()).withStyle(ChatFormatting.GRAY),
                tk.translate("info.edit").withStyle(ChatFormatting.GRAY)));
        if (tier() < SensorLogic.CHAOTIC) tip.add(Component.translatable("tooltip.draconicascension.sensor.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private Component summary() {
        if (!b("edit")) return tk.translate("locked", str("owner")).withStyle(good(false));
        if (!str("st").equals("running")) return tk.translate("st." + str("st")).withStyle(good(false));
        return tk.translate("sum", i("out"), valueText()).withStyle(good(i("out") > 0));
    }

    private Component settingsLine() {
        return Component.empty().append(tk.translate("summary.watch", watchName(watch())).withStyle(value())).append("  ")
                .append(tk.translate(b("inv") ? "summary.inv_on" : "summary.inv_off"));
    }

    // ------------------------------------------------------------------ channel

    private List<JsonObject> channels() {
        List<JsonObject> out = new ArrayList<>();
        if (s.has("chans")) for (JsonElement e : s.getAsJsonArray("chans")) out.add(e.getAsJsonObject());
        return out;
    }

    private String chanName() {
        String id = str("chan");
        if (id.isEmpty()) return "";
        if (s.has("chn")) return s.get("chn").getAsString();
        for (JsonObject c : channels()) if (c.get("id").getAsString().equals(id)) return c.get("n").getAsString();
        return "?";
    }

    /** Room for the channel name on the 164 px button: its 14 px edges (the colour square) and "Send on: " stay clear. */
    private static final int CHAN_NAME_W = 164 - 2 * 14 - 46;

    /** The button: a long channel name (up to 32 letters) is trimmed with "...", in full in the tooltip. */
    private Component chanText() {
        return str("chan").isEmpty() ? tk.translate("chan.none") : tk.translate("chan.button", fit(net.minecraft.client.Minecraft.getInstance().font, chanName(), CHAN_NAME_W));
    }

    private List<Component> chanTip() {
        Component full = str("chan").isEmpty() ? tk.translate("chan.none") : tk.translate("chan.button", chanName());
        return List.of(tk.translate("chan"), full.copy().withStyle(ChatFormatting.GOLD),
                tk.translate("chan.info").withStyle(ChatFormatting.GRAY),
                tk.translate(channels().isEmpty() ? "chan.pick.none" : "chan.pick.info", channels().size()).withStyle(ChatFormatting.GRAY),
                tk.translate("watch.cycle").withStyle(ChatFormatting.DARK_GRAY));
    }

    private void cycleChannel(int step) {
        if (!editable()) return;
        List<JsonObject> chans = channels();
        if (chans.isEmpty()) {
            say("no_channels");
            return;
        }
        int at = -1;
        for (int k = 0; k < chans.size(); k++) if (chans.get(k).get("id").getAsString().equals(str("chan"))) at = k;
        int next = Math.floorMod(at + 1 + step, chans.size() + 1) - 1; // -1 = no channel
        String id = next < 0 ? "" : chans.get(next).get("id").getAsString();
        s.addProperty("chan", id);
        s.remove("chn");
        if (next >= 0) s.addProperty("chn", chans.get(next).get("n").getAsString());
        if (next < 0) say("chan_none");
        else say("chan", chans.get(next).get("n").getAsString());
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        send("chan", m);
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

    private void cycleWatch(int step) {
        if (!editable()) return;
        int w = SensorLogic.nextWatch(tier(), watch(), step);
        s.addProperty("w", w);
        say("watch", watchName(w));
        JsonObject m = new JsonObject();
        m.addProperty("d", step);
        send("watch", m);
    }

    private void flipInvert() {
        if (!editable()) return;
        boolean v = !b("inv");
        s.addProperty("inv", v);
        say(v ? "inv_on" : "inv_off");
        send("inv");
    }

    private void adjust(String key, int dir) {
        if (!editable()) return;
        boolean big = shift();
        int w = watch();
        String shown;
        switch (key) {
            case "from", "to" -> {
                int v = Math.floorMod(i(key) + dir * SensorLogic.step("hour", big), 24);
                s.addProperty(key, v);
                shown = hour(v);
            }
            case "range" -> {
                int v = SensorLogic.clamp(i("r") + dir * SensorLogic.step("range", big), 1, Math.max(1, i("rmax")));
                s.addProperty("r", v);
                shown = v + " (" + (2 * v + 1) + ")";
            }
            case "iv" -> {
                int v = SensorLogic.clamp(i("iv") + dir * SensorLogic.step("interval", big), i("ivmin"), SensorLogic.MAX_INTERVAL);
                s.addProperty("iv", v);
                shown = SensorLogic.seconds(v);
            }
            default -> {
                int step = dir * SensorLogic.step(w == SensorLogic.W_ENERGY ? "pct" : "count", big);
                int on = i(onKey()), full = i(fullKey());
                if (key.equals("on")) on = SensorLogic.clampOn(w, on + step);
                else full = full + step;
                full = SensorLogic.clampFull(w, on, full);
                s.addProperty(onKey(), on);
                s.addProperty(fullKey(), full);
                shown = level(key.equals("on") ? on : full);
            }
        }
        say("row." + key, shown);
        JsonObject m = new JsonObject();
        m.addProperty("d", dir);
        m.addProperty("big", big);
        send(key, m);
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

    private void cycleSrc(int step) {
        if (!editable()) return;
        int v = Math.floorMod(src() + step, SensorLogic.SRC_KEYS.length);
        s.addProperty("src", v);
        say("src", tk.translate("src." + SensorLogic.SRC_KEYS[v]));
        JsonObject m = new JsonObject();
        m.addProperty("d", step);
        send("src", m);
    }

    private void unlink() {
        if (!editable()) return;
        if (str("core").isEmpty()) {
            say("unlink_none");
            return;
        }
        s.addProperty("core", "");
        say("unlink");
        send("unlink");
    }

    // ------------------------------------------------------------------ filter

    private List<Component> handTip() {
        String h = str("hand");
        return List.of(tk.translate("filter.hand"), h.isEmpty() ? tk.translate("filter.hand.empty").withStyle(ChatFormatting.GRAY)
                : describe("i:" + h).copy().withStyle(ChatFormatting.AQUA), tk.translate("filter.hand.info").withStyle(ChatFormatting.GRAY));
    }

    private void addTyped() {
        if (!editable()) return;
        String e = SensorLogic.normalize(text, SensorView::isEntity, SensorView::isItem);
        if (e == null) {
            say(text.isBlank() ? "filter_type" : "filter_bad", text);
            return;
        }
        if (!addEntry(e)) return;
        text = "";
        JsonObject m = new JsonObject();
        m.addProperty("v", e);
        send("fadd", m);
    }

    private void addHand() {
        if (!editable()) return;
        String h = str("hand");
        if (h.isEmpty()) {
            say("hand_empty");
            return;
        }
        if (!addEntry("i:" + h)) return;
        send("fhand");
    }

    private boolean addEntry(String e) {
        JsonArray f = s.getAsJsonArray("filter");
        for (JsonElement x : f) if (x.getAsString().equals(e)) {
            say("filter_dup", describe(e));
            return false;
        }
        if (f.size() >= SensorLogic.FILTER_MAX) {
            say("filter_full", SensorLogic.FILTER_MAX);
            return false;
        }
        f.add(e);
        say("filter_added", describe(e));
        refreshList();
        return true;
    }

    private void removeEntry(int idx) {
        if (!editable()) return;
        JsonArray f = s.getAsJsonArray("filter");
        if (idx < 0 || idx >= f.size()) return;
        String e = f.remove(idx).getAsString();
        say("filter_removed", describe(e));
        refreshList();
        JsonObject m = new JsonObject();
        m.addProperty("i", idx);
        send("fdel", m);
    }

    private void clearFilter() {
        if (!editable()) return;
        if (s.getAsJsonArray("filter").isEmpty()) {
            say("filter_already_empty");
            return;
        }
        s.add("filter", new JsonArray());
        say("filter_cleared");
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

    /** "Player: Steve", "Mob: Zombie", "Item: Diamond". */
    private Component describe(String e) {
        String v = SensorLogic.value(e);
        Identifier id = Identifier.tryParse(v);
        return switch (SensorLogic.kind(e)) {
            case 'p' -> tk.translate("kind.player", v);
            case 'e' -> tk.translate("kind.mob", id == null ? Component.literal(v)
                    : BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(t -> (Component) Component.translatable(t.getDescriptionId())).orElse(Component.literal(v)));
            case 'i' -> tk.translate("kind.item", id == null ? Component.literal(v)
                    : BuiltInRegistries.ITEM.getOptional(id).map(t -> t.getDefaultInstance().getHoverName()).orElse(Component.literal(v)));
            default -> Component.literal(e);
        };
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
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            text = "";
            say("edit_cancelled");
            return true;
        }
        return false;
    }

    private static String fit(Font font, String t, int width) {
        if (font.width(t) <= width) return t;
        return font.plainSubstrByWidth(t, Math.max(0, width - font.width("..."))) + "...";
    }

    /** One filter row: what it is, and an "x" on the right that removes it. */
    private final class EntryRow extends GuiElement<EntryRow> implements BackgroundRender {
        private final int idx;
        private double mx;

        EntryRow(@NotNull GuiParent<?> parent, int idx) {
            super(parent);
            this.idx = idx;
            constrain(HEIGHT, literal(ROW));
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
            if (onX(mx)) return List.of(tk.translate("filter.remove"));
            return List.of(describe(e).copy().withStyle(ChatFormatting.AQUA), Component.literal(e).withStyle(ChatFormatting.GRAY),
                    tk.translate("filter.row." + SensorLogic.kind(e)).withStyle(ChatFormatting.GRAY),
                    tk.translate("filter.remove").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (entry() == null || !isMouseOver() || button != 0 || !onX(mouseX)) return false;
            removeEntry(idx);
            mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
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
            if (hover) render.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
            char k = SensorLogic.kind(e);
            int colour = k == 'p' ? 0xFF70D0FF : k == 'i' ? 0xFFE0A640 : LIST_TEXT;
            render.drawString(fit(font, describe(e).getString(), (int) (right - x - 16)), x + 3, y + 2, colour, false);
            boolean xHover = hover && onX(mouseX);
            render.drawString("×", right - 9, y + 2, xHover ? 0xFFFF5050 : 0xFFA03030, false);
        }
    }
}
