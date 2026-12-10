package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.NumberFormat;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.catalyst.CatalystLogic.*;

/**
 * #271: the words of a node's tooltip and details lines (lines 1 to 3; line 0, the name, needs the lang and stays in the
 * screen). Plain Java so the unit test can build them for every node kind. Every field read is guarded: a missing
 * number shows "?", and a line with nothing to show is left out, so a node with missing fields never crashes the client.
 */
public final class CatalystTip {
    private CatalystTip() {}

    /** Shown for a number the node did not send. */
    public static final String UNKNOWN = "?";

    /** One lang line: its key after {@code crystal_catalyst.} and its arguments (Strings, numbers or {@link Lang}). */
    public record Part(String key, Object... args) {}

    /** An argument that is a lang key itself (a block name), turned into words by the screen. */
    public record Lang(String key) {}

    /** The lines after the name; each line is one or more parts shown side by side. Empty lines are left out. */
    public static List<List<Part>> lines(JsonObject s, int i) {
        List<List<Part>> out = new ArrayList<>();
        for (int line = 1; line <= 3; line++) {
            List<Part> l = line(s, i, line);
            if (!l.isEmpty()) out.add(l);
        }
        return out;
    }

    /** Line 1 charge and links, 2 flow (or the core's tier), 3 what the kind does; empty when there is nothing to show. */
    public static List<Part> line(JsonObject s, int i, int line) {
        if (i < 0 || i >= nodes(s).size()) return List.of();
        JsonElement el = nodes(s).get(i);
        JsonObject n = el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
        String k = kind(n);
        List<Part> out = new ArrayList<>();
        switch (line) {
            case 1 -> {
                if (k.equals(UNLOADED)) return List.of(new Part("node.unloaded"));
                if (k.equals(CAT)) return List.of(new Part("node.cat"));
                boolean e = has(n, "e"), m = has(n, "m");
                if (e || m) {
                    Object pct = e && m && num(n, "m") > 0 ? (Object) (int) Math.round(fill(n) * 100) : UNKNOWN;
                    out.add(new Part("node.charge", pct, e ? amount(num(n, "e")) : UNKNOWN, m ? amount(num(n, "m")) : UNKNOWN));
                }
                if (has(n, "links")) out.add(new Part("node.links", num(n, "links"), or(n, "max"), or(n, "range")));
            }
            case 2 -> {
                if (k.equals(UNLOADED) || k.equals(CAT)) return List.of();
                if (k.equals(CORE)) out.add(new Part("node.core", or(n, "tier")));
                else out.add(new Part("node.flow", flow(linkIn(s, i)), flow(linkOut(s, i))));
            }
            case 3 -> {
                if (k.equals(IO) && has(n, "ext")) {
                    long ext = num(n, "ext");
                    Object on = n.get("on") instanceof JsonElement o && o.isJsonPrimitive() ? new Lang(o.getAsString()) : UNKNOWN;
                    out.add(new Part(ext >= 0 ? "node.from_block" : "node.to_block", flow(Math.abs(ext)), on));
                } else if (k.equals(FIELD)) {
                    out.add(new Part("node.field", or(n, "powered"), or(n, "found"), or(n, "limit"), has(n, "per") ? flow(num(n, "per")) : UNKNOWN));
                } else if (k.equals(WARD)) {
                    out.add(new Part("node.ward", or(n, "chunks"), has(n, "draw") ? flow(num(n, "draw")) : UNKNOWN));
                } else if (k.equals(WIRELESS)) {
                    long count = 0;
                    for (JsonElement e : machines(s)) if (e.isJsonObject() && via(e.getAsJsonObject()) == i) count++;
                    out.add(new Part("node.wireless", count));
                }
            }
            default -> {
            }
        }
        return out;
    }

    /** A rate, OP/t only (#99, #113). */
    public static String flow(long opt) {
        return (opt < 0 ? "-" : "") + NumberFormat.opt(Math.abs(opt));
    }

    /** A stored amount, short ("1.2M"). */
    public static String amount(long op) {
        return NumberFormat.shortNum(Math.max(0, op));
    }

    /** The number, or "?" when it is missing. */
    private static Object or(JsonObject n, String key) {
        return has(n, key) ? (Object) num(n, key) : UNKNOWN;
    }
}
