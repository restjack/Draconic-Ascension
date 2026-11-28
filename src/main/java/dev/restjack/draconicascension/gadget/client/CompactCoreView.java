package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Compact Energy Core screen, 284 x 124: energy bar, numbers, the six faces laid out as a block net (Up above, Down below
 * the four sides), "all faces" buttons, redstone mode, status box.
 */
final class CompactCoreView extends GadgetView {
    private static final int W = 284, H = 124, NET_X = 176, NET_STEP = 26;
    private static final String[] SIDE_ICON = {"side_in", "side_out", "side_off"};
    /** Net cell (column, row) for each Direction ordinal: DOWN, UP, NORTH, SOUTH, WEST, EAST. */
    private static final int[][] NET = {{1, 2}, {1, 0}, {1, 1}, {3, 1}, {0, 1}, {2, 1}};

    CompactCoreView(BlockPos pos) {
        super(pos, "compact_core");
    }

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("t", 0);
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        JsonArray sides = new JsonArray(), near = new JsonArray();
        for (int i = 0; i < 6; i++) {
            sides.add(0);
            near.add("");
        }
        o.add("sides", sides);
        o.add("near", near);
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof CompactCoreTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    void build(GuiElement<?> root) {
        var bar = tk.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
        place(bar.container(), root, 5, 16, 14, 102);

        GuiRectangle stats = tk.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(() -> List.of(tk.translate("stats"),
                tk.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        place(stats, root, 24, 16, 146, 72);
        List<Supplier<Component>> lines = List.of(
                () -> tk.translate("stored", FieldLogic.shortNumber(l("e")), FieldLogic.shortNumber(l("m"))),
                () -> tk.translate("fill", (int) Math.round(100.0 * l("e") / Math.max(1, l("m")))),
                () -> tk.translate("in", FieldLogic.shortNumber(l("in"))),
                () -> tk.translate("out", FieldLogic.shortNumber(l("out"))),
                this::timeLine,
                () -> tk.translate("rate", FieldLogic.shortNumber(l("rate"))));
        for (int i = 0; i < lines.size(); i++)
            place(new GuiText(stats, lines.get(i)).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    stats, 3, 3 + i * 11, 140, 9);

        // faces as a net; each face letter sits to the right of its button, not on the icon
        for (Direction d : Direction.values()) {
            int face = d.ordinal(), x = NET_X + NET[face][0] * NET_STEP, y = 16 + NET[face][1] * 18;
            GuiButton b = cycleButton(root, () -> SIDE_ICON[side(face)], () -> cycleSide(face, 1), () -> cycleSide(face, -1), () -> sideTip(face));
            place(b, root, x, y, 16, 16);
            place(label(root, () -> Component.literal(letter(face)), Align.LEFT).setTooltip(() -> sideTip(face)), root, x + 18, y + 4, 8, 9);
        }
        String[] all = {"all_in", "all_out", "all_off"};
        for (int v = 0; v < 3; v++) {
            int mode = v;
            place(iconButton(root, all[v], () -> setAll(mode), () -> List.of(tk.translate("all." + mode),
                    tk.translate("all.info").withStyle(ChatFormatting.GRAY))), root, NET_X + v * 18, 72, 16, 16);
        }
        place(cycleButton(root, () -> "field_crystal/red_" + red(), () -> cycleRed(1), () -> cycleRed(-1), this::redTip), root, NET_X + 54, 72, 16, 16);

        statusBox(root, 24, 94, W - 29, this::summary, this::settingsLine);
    }

    // ------------------------------------------------------------------ text

    private int side(int face) {
        return Math.floorMod(s.getAsJsonArray("sides").get(face).getAsInt(), 3);
    }

    private int red() {
        return Math.floorMod(i("red"), 3);
    }

    private Component face(int face) {
        return tk.translate("face." + Direction.values()[face].getSerializedName());
    }

    private String letter(int face) {
        return tk.translate("face." + Direction.values()[face].getSerializedName() + ".short").getString();
    }

    private Component near(int face) {
        String k = s.getAsJsonArray("near").get(face).getAsString();
        return k.isEmpty() ? tk.translate("near.none") : Component.translatable(k);
    }

    private List<Component> sideTip(int face) {
        return List.of(face(face).copy().withStyle(ChatFormatting.GOLD),
                tk.translate("side." + side(face)).withStyle(value()),
                tk.translate("next_to", near(face)).withStyle(ChatFormatting.GRAY),
                tk.translate("side.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> redTip() {
        return List.of(tk.translate("toggle.red"), tk.translate("toggle.red." + red()).withStyle(ChatFormatting.GOLD),
                tk.translate("toggle.red.info").withStyle(ChatFormatting.GRAY));
    }

    private Component timeLine() {
        long net = l("in") - l("out");
        long t = CompactCoreLogic.ticksTo(l("e"), l("m"), net);
        if (t < 0) return tk.translate("time.steady");
        return tk.translate(net > 0 ? "time.full" : "time.empty", CompactCoreLogic.duration(t));
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.compact_core.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.faces").withStyle(ChatFormatting.GRAY),
                tk.translate("info.break").withStyle(ChatFormatting.GRAY)));
        if (i("t") < 2) tip.add(Component.translatable("tooltip.draconicascension.compact_core.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private Component summary() {
        boolean outsBlocked = !CompactCoreLogic.outputAllowed(red(), b("sig"));
        int outs = count(CompactCoreLogic.SIDE_OUT);
        if (outs > 0 && outsBlocked) return tk.translate("sum.redstone").withStyle(good(false));
        long net = l("in") - l("out");
        if (l("e") >= l("m") && l("m") > 0) return tk.translate("sum.full").withStyle(good(true));
        if (net > 0) return tk.translate("sum.charging", FieldLogic.shortNumber(net));
        if (net < 0) return tk.translate("sum.draining", FieldLogic.shortNumber(-net));
        if (count(CompactCoreLogic.SIDE_IN) == 0 && outs == 0) return tk.translate("sum.all_off").withStyle(good(false));
        return tk.translate("sum.idle");
    }

    private int count(int mode) {
        int n = 0;
        for (int f = 0; f < 6; f++) if (side(f) == mode) n++;
        return n;
    }

    private Component settingsLine() {
        return Component.empty()
                .append(tk.translate("summary.faces", count(0), count(1), count(2)).withStyle(value())).append("  ")
                .append(tk.translate("summary.rs", tk.translate("summary.rs." + red()).withStyle(value())));
    }

    // ------------------------------------------------------------------ actions

    private void cycleSide(int face, int step) {
        if (!loaded) return;
        int v = CompactCoreLogic.nextSide(side(face), step);
        s.getAsJsonArray("sides").set(face, new JsonPrimitive(v));
        say("side_" + v, face(face));
        JsonObject m = new JsonObject();
        m.addProperty("i", face);
        m.addProperty("d", step);
        send("side", m);
    }

    private void setAll(int mode) {
        if (!loaded) return;
        JsonArray a = s.getAsJsonArray("sides");
        for (int f = 0; f < 6; f++) a.set(f, new JsonPrimitive(mode));
        say("all_" + mode);
        JsonObject m = new JsonObject();
        m.addProperty("v", mode);
        send("all", m);
    }

    private void cycleRed(int step) {
        if (!loaded) return;
        int v = Math.floorMod(red() + step, 3);
        s.addProperty("red", v);
        say("red_" + v);
        JsonObject m = new JsonObject();
        m.addProperty("d", step);
        send("red", m);
    }
}
