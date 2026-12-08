package dev.restjack.draconicascension.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Status box line (#101): a block's state ({@link StatusState}) and the lang key of the words that say it, with its
 * arguments. The words say the state first and the reason in brackets: "Buffer empty (nothing feeds it)",
 * "Stopped (redstone control)". A block's plain logic picks the line; the screen shows it with {@code StatusBox.paint}.
 * <p>
 * A server that knows the reason sends the whole line with {@link #write} ("ss", "sk", "sa"); the screen reads it back
 * with {@link #read}. Arguments are sent as text.
 * <p>
 * Plain Java (no Minecraft classes): the server, blocks and unit tests use it.
 */
public record StatusLine(StatusState state, String key, List<String> args) {
    /** JSON keys of the words and their arguments (the state uses {@link StatusState#JSON}). */
    public static final String KEY = "sk", ARGS = "sa";

    public StatusLine {
        args = List.copyOf(args);
    }

    /** A line with its arguments, each turned into text. */
    public static StatusLine of(StatusState state, String key, Object... args) {
        List<String> a = new ArrayList<>();
        for (Object o : args) a.add(String.valueOf(o));
        return new StatusLine(state, key, a);
    }

    /** The arguments as an array, for a translatable text. */
    public Object[] argArray() {
        return args.toArray();
    }

    /** Adds this line to a server message. */
    public void write(JsonObject o) {
        o.addProperty(StatusState.JSON, state.id);
        o.addProperty(KEY, key);
        JsonArray a = new JsonArray();
        for (String s : args) a.add(s);
        o.add(ARGS, a);
    }

    /** The line a server message holds, or null when it has none. */
    public static @Nullable StatusLine read(JsonObject o) {
        if (!o.has(KEY) || !o.get(KEY).isJsonPrimitive()) return null;
        StatusState state = StatusState.of(o.has(StatusState.JSON) ? o.get(StatusState.JSON).getAsString() : null, StatusState.WAITING);
        List<String> a = new ArrayList<>();
        if (o.has(ARGS) && o.get(ARGS).isJsonArray()) for (JsonElement e : o.getAsJsonArray(ARGS)) a.add(e.getAsString());
        return new StatusLine(state, o.get(KEY).getAsString(), a);
    }
}
