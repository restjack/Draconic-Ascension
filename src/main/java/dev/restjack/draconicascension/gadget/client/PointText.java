package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.pedestal.WheelGeo;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Point helpers shared by the pedestal's views and the tablet's (job 07, moved out of {@link PedestalBase}): reading
 * the JSON rows, item icons, "x y z in Overworld", trimming names with "..." (`Texts`). Texts use the pedestal's lang keys, so
 * both screens say the same thing.
 */
final class PointText {
    private PointText() {}

    static final String PEDESTAL = "screen.draconicascension.dislocator_pedestal.";
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(PEDESTAL + key, args);
    }

    static List<JsonObject> objects(JsonArray a) {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : a) out.add(e.getAsJsonObject());
        return out;
    }

    static String js(JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsString() : "";
    }

    static long jl(JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsLong() : 0;
    }

    static int ji(JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsInt() : 0;
    }

    static boolean jb(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).getAsBoolean();
    }

    /** An item id as a stack to draw (an ender pearl for an unknown id). */
    static ItemStack stack(String id) {
        return STACKS.computeIfAbsent(id, k -> {
            Identifier rl = Identifier.tryParse(k);
            var item = rl == null ? null : BuiltInRegistries.ITEM.getValue(rl);
            return new ItemStack(item == null || item == Items.AIR ? Items.ENDER_PEARL : item);
        });
    }

    static ItemStack icon(JsonObject p) {
        return p == null ? ItemStack.EMPTY : stack(js(p, "ic"));
    }

    /** "x y z in Overworld". */
    static MutableComponent where(JsonObject p) {
        return tr("where", ji(p, "px"), ji(p, "py"), ji(p, "pz"), dimName(js(p, "d")));
    }

    /** "Overworld", "Nether", "End", else the dimension id. */
    static Component dimName(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> tr("dim.overworld");
            case "minecraft:the_nether" -> tr("dim.nether");
            case "minecraft:the_end" -> tr("dim.end");
            default -> Component.literal(dim);
        };
    }

    static String trim(Font font, String text, double w) {
        return Texts.trim(font, text, w);
    }

    static void drawTrim(GuiRender r, String text, double x, double y, double w, int colour) {
        r.drawString(trim(r.font(), text, w), x, y, colour, false);
    }

    /** #276: a trimmed component keeps its colour ({@link Texts#trim(Font, Component, int)}), so a state stays red. */
    static void drawTrim(GuiRender r, Component text, double x, double y, double w, int colour) {
        r.drawString(Texts.trim(r.font(), text, (int) Math.floor(w)), x, y, colour, false);
    }

    // ------------------------------------------------------------------ #214: the flat look (style guide 1b)

    /** A pedestal / tablet list row: 18 px (style guide 1b "Spacing"), its text 5 px down. */
    static final int ROW = 18, ROW_TEXT = 5;

    /**
     * #214: a list row's back in the flat look: the picked row lilac with the green bar on its left, a hovered one the
     * hover tint. Returns the row's text colour ({@link ListColours#pickedText} on the picked row).
     */
    static int row(GuiRender r, double x, double y, double w, double h, boolean picked, boolean hover) {
        if (picked) {
            r.rect(x, y, w, h, ListColours.picked());
            r.rect(x, y, 2, h, ListColours.pickedBar());
            return ListColours.pickedText();
        }
        if (hover) r.rect(x, y, w, h, ListColours.hover());
        return ListColours.text();
    }

    /** #214: grey text on a row ({@link ListColours#pickedDim} on the picked one). */
    static int dim(boolean picked) {
        return picked ? ListColours.pickedDim() : ListColours.dim();
    }

    /** #207: a two-line row's lines, 1 px from its top and its bottom (two 9 px lines in the 18 px row). */
    static final int ROW_LINE1 = 1, ROW_LINE2 = 10;

    /**
     * #207: a name in an 18 px list row: one line in the middle when it fits {@code w}; else split at a word gap over
     * two lines ({@link Texts#twoLines}), the second trimmed with "..." only if still too long. The row's tooltip has the
     * name in full.
     */
    static void drawRowName(GuiRender r, String text, double x, double ry, double w, int colour) {
        String[] lines = Texts.twoLines(r.font(), text, w);
        if (lines.length == 1) r.drawString(lines[0], x, ry + ROW_TEXT, colour, false);
        else {
            r.drawString(lines[0], x, ry + ROW_LINE1, colour, false);
            r.drawString(lines[1], x, ry + ROW_LINE2, colour, false);
        }
    }

    /** #214: a list's column heads' line. */
    static void headLine(GuiRender r, double x, double y, double w) {
        r.rect(x, y, w, 1, (ListColours.edge() & 0xFFFFFF) | 0x80000000);
    }

    /**
     * #209: accent text on a flat panel or list box: {@code f}'s colour on the dark theme, darkened until it reads on the
     * light one ({@link ListColours#on}). Grey becomes the list's grey text.
     */
    static MutableComponent on(MutableComponent c, ChatFormatting f) {
        Integer rgb = f.getColor();
        return rgb == null ? c : c.withColor(ListColours.on(0xFF000000 | rgb) & 0xFFFFFF);
    }

    /**
     * #214: a one-colour line (a ready / why word in its colour) made readable on the flat light theme
     * ({@link ListColours#on}); a line with no colour comes back as it is.
     */
    static Component onList(Component c) {
        var colour = c.getStyle().getColor();
        return colour == null ? c : c.copy().withColor(ListColours.on(0xFF000000 | colour.getValue()) & 0xFFFFFF);
    }

    /** #209: grey hint text on a flat panel, readable on both themes. */
    static MutableComponent dim(MutableComponent c) {
        return on(c, ChatFormatting.GRAY);
    }

    /** Job 08: the picture in the wheel's centre disc (radius 26), with one line under it. */
    static final int PIC_W = 40, PIC_H = 26;

    /**
     * #214: the wheel's centre, one layout for the pedestal's wheel and the tablet's: the point's picture with its line
     * under it; else its icon with the line under it; a line too long for one row (#207: "Needs Draconic+") takes two
     * rows and the icon makes room for it. {@code line} may be "".
     */
    static void centre(GuiRender r, double cx, double cy, @Nullable PointPicture.Pic pic, ItemStack icon, String line, int colour) {
        Font font = r.font();
        if (pic != null) {
            PointPicture.draw(r, pic, cx - PIC_W / 2.0, cy - 17, PIC_W, PIC_H);
            if (!line.isEmpty()) r.drawCenteredString(trim(font, line, PIC_W - 4), cx, cy + 10, colour, true);
            return;
        }
        String[] lines = line.isEmpty() ? new String[0] : Texts.twoLines(font, line, 2 * WheelGeo.HUB - 2);
        if (lines.length == 2) {
            r.drawCenteredString(lines[0], cx, cy - 9, colour, true);
            r.drawCenteredString(lines[1], cx, cy + 1, colour, true);
            return;
        }
        if (!icon.isEmpty()) dev.restjack.draconicascension.ui.LiveItemIcon.draw(r, icon, cx - 8, cy - 13); // #382: the Back / Recall compasses in the export
        if (lines.length == 1) r.drawCenteredString(lines[0], cx, icon.isEmpty() ? cy - 4 : cy + 5, colour, true);
    }
}
