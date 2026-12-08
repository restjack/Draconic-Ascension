package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.XpMath;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * Lines that many DA Jade providers show, in one wording (#105): stored energy, live flow, owner and the XP tank (#154). Words and number
 * format from {@code docs/ui/STYLE-GUIDE.md} section 3; the redstone line is {@code RedstoneButton.jadeLine}. Uses the
 * shared {@code ui.draconicascension.*} lang keys, so Jade and screens can say the same thing from one key.
 * <p>
 * #138: each line carries its colour, so every block shows the same kind of info the same way (callers add no style).
 * The order of a block's lines is in {@code docs/ui/STYLE-GUIDE.md} ("Jade"): state, stored, key values, modes and
 * channel, redstone, then with details the extra numbers and the owner last.
 */
public final class JadeLines {
    private JadeLines() {}

    /** "Stored: %s / %s OP (%s)". */
    public static final String STORED = "ui.draconicascension.stored";
    /** "In %s · Out %s OP/t". */
    public static final String FLOW = "ui.draconicascension.flow";
    /** "Owner: %s". */
    public static final String OWNER = "ui.draconicascension.owner";
    /** "XP: %s / %s (Lv %s)": the XP tank of any block with one (Mob Grinder, Rift Magnet), next to the XP panel's keys. */
    public static final String XP = "ui.draconicascension.xp.short";

    /** Stored energy: gold. */
    public static final ChatFormatting STORED_COLOUR = ChatFormatting.GOLD;
    /** Live flow (In / Out): aqua. */
    public static final ChatFormatting FLOW_COLOUR = ChatFormatting.AQUA;
    /** Detail lines and the owner: dark grey. */
    public static final ChatFormatting DETAIL_COLOUR = ChatFormatting.DARK_GRAY;
    /** XP tank: green. */
    public static final ChatFormatting XP_COLOUR = ChatFormatting.GREEN;
    /** A channel line whose colour is not known (old server data): the Rift's violet, the first channel colour. */
    public static final int CHANNEL_FALLBACK = 0xA850FF;
    /** "No channel": grey, like other "nothing here" lines. */
    public static final ChatFormatting NO_CHANNEL_COLOUR = ChatFormatting.GRAY;

    /** "Stored: 1.23M / 4M OP (31%)", gold. */
    public static MutableComponent stored(long stored, long max) {
        long m = Math.max(1, max);
        return Component.translatable(STORED, NumberFormat.shortNum(stored), NumberFormat.shortNum(max), NumberFormat.percent(100.0 * stored / m))
                .withStyle(STORED_COLOUR);
    }

    /** "In 4.1k · Out 3.9k OP/t": live rates (#92), aqua. */
    public static MutableComponent flow(long in, long out) {
        return Component.translatable(FLOW, NumberFormat.shortNum(in), NumberFormat.shortNum(out)).withStyle(FLOW_COLOUR);
    }

    /** "Owner: name", the name cut to {@link JadeText#NAME_CHARS}, dark grey. Most blocks use {@link #ownerDetail}. */
    public static MutableComponent owner(String name) {
        return Component.translatable(OWNER, JadeText.fit(name, JadeText.NAME_CHARS)).withStyle(DETAIL_COLOUR);
    }

    /**
     * The owner line as most blocks show it (#138): only with Jade's details on, last, and only when the block has an
     * owner. Null when there is nothing to show.
     */
    public static @Nullable MutableComponent ownerDetail(boolean details, @Nullable String name) {
        return details && name != null && !name.isEmpty() ? owner(name) : null;
    }

    /** "XP: 1.4k / 50k (Lv 30)": points in the tank, tank size, and the whole levels the points are worth (#154). Green. */
    public static MutableComponent xp(long xp, long tank) {
        return Component.translatable(XP, NumberFormat.shortNum(xp), NumberFormat.shortNum(tank), NumberFormat.shortNum(XpMath.wholeLevels(xp)))
                .withStyle(XP_COLOUR);
    }

    /**
     * A Rift channel line in the channel's own colour (#162), the same colour as its sigil in the channel list, so a
     * channel looks the same on every block (Rift Crystal, Rift Meter, Rift Charger, Rift Magnet). {@code rgb} below 0
     * (not sent) uses {@link #CHANNEL_FALLBACK}. Detail lines that name a channel stay dark grey like other details.
     */
    public static MutableComponent channel(MutableComponent line, int rgb) {
        return line.withColor(rgb < 0 ? CHANNEL_FALLBACK : rgb & 0xFFFFFF);
    }

    /** "No channel" (the block's own key), grey (#162). */
    public static MutableComponent noChannel(String key) {
        return Component.translatable(key).withStyle(NO_CHANNEL_COLOUR);
    }

    /**
     * "Redstone output: Fill level" for a block that gives a signal from a shared {@link RedstoneOutput} list (#138), grey
     * like the redstone control line; null for Off (nothing to tell).
     */
    public static @Nullable MutableComponent redstoneOutput(RedstoneOutput list, int code) {
        if (list.isOff(code)) return null;
        return Component.translatable(RedstoneOutput.LINE, Component.translatable(list.option(code).key())).withStyle(ChatFormatting.GRAY);
    }

    /** Server side: a block's status line (#101) packed for Jade's server data (#138). Read back with {@link #state}. */
    public static String pack(StatusLine line) {
        JsonObject o = new JsonObject();
        line.write(o);
        return o.toString();
    }

    /** A packed status line, or null when the data is missing or bad. */
    public static @Nullable StatusLine unpack(@Nullable String packed) {
        if (packed == null || packed.isEmpty()) return null;
        try {
            return StatusLine.read(JsonParser.parseString(packed).getAsJsonObject());
        } catch (RuntimeException e) {
            return null; // bad data from the server: show nothing rather than throw
        }
    }

    /** The state line, first: the screen's status words in their colour and icon (#101, #102); null when there is none. */
    public static @Nullable MutableComponent state(@Nullable String packed) {
        StatusLine line = unpack(packed);
        return line == null ? null : StatusBox.text(line);
    }
}
