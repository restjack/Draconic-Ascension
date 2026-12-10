package dev.restjack.draconicascension.vault;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.TextTrim;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #250: Rift Vault texts fit in both text looks (Minecraft's pixel font and the smooth font).
 * <ul>
 *     <li>Every pop-up hint the screen shows (its {@code show(tr(...))} keys and the server's {@code msg.*} answers)
 *     fits in {@link VaultLayout#TOAST_LINES} lines of the narrowest pop-up. A longer one would end in "...".</li>
 *     <li>The Push / Pull card's values start 4-6 px after its widest label.</li>
 *     <li>The Void card's tag field hint fits the field on the narrowest settings page.</li>
 * </ul>
 */
class VaultTextFitTest {
    private static final Path DIR = Path.of("src/main/java/dev/restjack/draconicascension/vault/client");
    private static final String SCREEN = "screen.draconicascension.rift_vault.";
    private static final JsonObject LANG;
    /**
     * What %s stands for: most pop-up arguments are a tier, a count or a slot ("Draconic", "1,024", "12"); an item
     * name can be longer, and then the last line ends in "..." (the item is in the slot under the mouse anyway).
     */
    private static final String ARG = "Draconic";
    /** Server answers that go to chat only, never to the pop-up (VaultNetwork.lowerTierHint). */
    private static final java.util.Set<String> CHAT_ONLY = java.util.Set.of("vault.draconicascension.msg.lower_tier");

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(String key) {
        return LANG.get(key).getAsString().replaceAll("%(\\d+\\$)?[sd]", ARG);
    }

    /** The narrowest pop-up's text width: the smallest vault (no crafting grid) on the smallest screen. */
    private static int toastRoom() {
        VaultLogic.Grid g = VaultLogic.grid(VaultLogic.DEFAULT_SLOTS[0], VaultLayout.maxColumns(480), VaultLayout.maxRows(270, false, false));
        return VaultLayout.of(g, 0, false, false).toast().w() - VaultLayout.TOAST_PAD;
    }

    /** The lang keys the screen shows as pop-ups. */
    private static Map<String, String> toastKeys() throws IOException {
        Map<String, String> keys = new TreeMap<>();
        Pattern lit = Pattern.compile("\"([a-z0-9_.]+)\"");
        for (String file : List.of("VaultScreen.java", "VaultSettingsPage.java")) {
            for (String line : Files.readAllLines(DIR.resolve(file))) {
                if (!line.contains("show(")) continue;
                Matcher m = lit.matcher(line);
                while (m.find()) if (LANG.has(SCREEN + m.group(1))) keys.put(SCREEN + m.group(1), file);
            }
        }
        for (String k : LANG.keySet()) if (k.startsWith("vault.draconicascension.msg.") && !CHAT_ONLY.contains(k)) keys.put(k, "server");
        return keys;
    }

    @Test
    void popUpsFitInThreeLines() throws IOException {
        int room = toastRoom();
        assertTrue(room >= 140, "pop-up room " + room);
        Map<String, String> keys = toastKeys();
        assertTrue(keys.size() > 60, "found " + keys.size() + " pop-up keys");
        assertTrue(keys.containsKey(SCREEN + "pin.on"));
        List<String> bad = new ArrayList<>();
        for (var e : keys.entrySet()) {
            String t = text(e.getKey());
            for (ToIntFunction<String> f : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
                int n = TextTrim.lineCount(f, t, room);
                if (n > VaultLayout.TOAST_LINES) bad.add(e.getKey() + " (" + e.getValue() + "): " + n + " lines: " + t);
            }
        }
        // the pin hint of the screen export (#250): it lost its third line
        String pin = "Click vault slots to pin them: Sort and pipes leave them alone";
        assertTrue(TextTrim.lineCount(FontWidths::pixel, pin, room) <= VaultLayout.TOAST_LINES);
        assertEquals(List.of(), bad);
    }

    @Test
    void pushPullValuesClearTheLabels() {
        for (ToIntFunction<String> f : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            int works = f.applyAsInt(text(SCREEN + "push.works")), power = f.applyAsInt(text(SCREEN + "push.power")),
                    channel = f.applyAsInt(text(SCREEN + "push.channel"));
            int col = VaultLayout.valueColumn(works, power, channel);
            for (int w : new int[]{works, power, channel}) assertTrue(col - w >= 4, "label " + w + " px, values at " + col);
            assertTrue(col - Math.max(works, Math.max(power, channel)) <= 6);
        }
    }

    @Test
    void voidHintFitsItsField() {
        // the narrowest settings page: the 270 px zone; cards are the page less its 8 px scroll bar; the open card's
        // panel is 14 px narrower and its rows 10 px narrower again; the field's text has 4 px a side
        int iw = VaultLayout.MIN_ZONE - 8 - 14 - 10;
        String hint = text(SCREEN + "void.chip.hint");
        assertTrue(FontWidths.widest(hint) <= iw - 8, hint + ": " + FontWidths.widest(hint) + " px in " + (iw - 8));
    }
}
