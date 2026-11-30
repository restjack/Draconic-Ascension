package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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

/**
 * Point helpers shared by the pedestal's views and the tablet's (job 07, moved out of {@link PedestalBase}): reading
 * the JSON rows, item icons, "x y z in Overworld", trimming names with "…". Texts use the pedestal's lang keys, so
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
        if (font.width(text) <= w) return text;
        return font.plainSubstrByWidth(text, Math.max(0, (int) w - font.width("…"))) + "…";
    }

    static void drawTrim(GuiRender r, String text, double x, double y, double w, int colour) {
        r.drawString(trim(r.font(), text, w), x, y, colour, false);
    }

    static void drawTrim(GuiRender r, Component text, double x, double y, double w, int colour) {
        Font font = r.font();
        if (font.width(text) <= w) r.drawString(text, x, y, colour, false);
        else drawTrim(r, text.getString(), x, y, w, colour);
    }
}
