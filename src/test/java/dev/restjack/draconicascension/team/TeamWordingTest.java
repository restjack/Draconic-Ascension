package dev.restjack.draconicascension.team;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Issue #14: every "you can't" line and every scope name reads the same, whichever block it is on. */
class TeamWordingTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    @Test
    void theSharedLines() throws IOException {
        JsonObject l = lang();
        assertEquals("This belongs to %s's team.", l.get("msg.draconicascension.access.team").getAsString());
        assertEquals("This belongs to %s.", l.get("msg.draconicascension.access.personal").getAsString());
        assertEquals("Personal", l.get("access.draconicascension.scope.personal").getAsString());
        assertEquals("Team", l.get("access.draconicascension.scope.team").getAsString());
        assertEquals("Public", l.get("access.draconicascension.scope.public").getAsString());
    }

    /** Screen and older keys that still exist (built at run time or kept for other branches) say the same thing. */
    @Test
    void olderKeysUseTheSameWords() throws IOException {
        JsonObject l = lang();
        String team = l.get("msg.draconicascension.access.team").getAsString();
        for (String k : List.of("screen.draconicascension.rift_magnet.msg.locked", "screen.draconicascension.compact_core.msg.locked",
                "screen.draconicascension.field_crystal.msg.locked", "screen.draconicascension.sensor.msg.locked",
                "screen.draconicascension.dislocator_pedestal.msg.no_edit", "msg.draconicascension.dislocator_pedestal.not_owner",
                "msg.draconicascension.dislocator_tablet.sync_no_edit", "msg.draconicascension.sensor.not_owner"))
            assertEquals(team, l.get(k).getAsString(), k);
        String owners = String.format(team.replace("%s", "%1$s"), "the owner");
        for (String k : List.of("screen.draconicascension.crystal_catalyst.msg.locked", "screen.draconicascension.rift_charger.err.no_edit",
                "screen.draconicascension.dislocator_pedestal.err.no_edit", "screen.draconicascension.dislocator_tablet.err.sync_no_edit",
                "msg.draconicascension.rift.no_edit"))
            assertEquals(owners, l.get(k).getAsString(), k);
    }

    /** The scope pickers on every block use Personal / Team / Public (the pedestal's Jade line reads its screen keys, #105). */
    @Test
    void scopeNames() throws IOException {
        JsonObject l = lang();
        Map<String, String> want = Map.of(
                "screen.draconicascension.rift.vis.", "0 1 2",
                "screen.draconicascension.rift_charger.accept.", "0 1 2",
                "screen.draconicascension.dislocator_pedestal.access.", "private team public",
                "vault.draconicascension.scope.", "personal team public");
        String[] names = {"Personal", "Team", "Public"};
        want.forEach((prefix, codes) -> {
            String[] c = codes.split(" ");
            for (int i = 0; i < 3; i++) assertEquals(names[i], l.get(prefix + c[i]).getAsString(), prefix + c[i]);
        });
    }

    /**
     * #252: the Ward's picker is labelled Scope like the Rift Tank and vaults, and its words are the shared
     * {@code access.draconicascension.scope.*} keys (no Ward-only word list left, no "Sharing" or "Team views").
     */
    @Test
    void wardUsesTheSharedScopeKeys() throws IOException {
        JsonObject l = lang();
        assertEquals("Scope", l.get("screen.draconicascension.ward_crystal.scope").getAsString());
        assertEquals(l.get("screen.draconicascension.rift_tank.scope").getAsString(), l.get("screen.draconicascension.ward_crystal.scope").getAsString());
        for (String k : List.of("share", "share.0", "share.1", "share.2", "share.info1", "share.info2", "share.info3"))
            assertEquals(null, l.get("screen.draconicascension.ward_crystal." + k), "old Ward key still there: " + k);
        for (TeamRules.Scope sc : TeamRules.Scope.values()) {
            assertEquals(true, l.has(sc.key()), sc.key());
            assertEquals(true, l.has("screen.draconicascension.ward_crystal.scope." + sc.id() + ".info"), sc.id());
        }
        String all = Files.readString(LANG);
        assertEquals(false, all.contains("Team views"), "the old Ward word is gone");
        String screen = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ward/client/WardScreen.java"));
        assertEquals(true, screen.contains("Component.translatable(sc.key())"), "the Ward strip reads the shared scope keys");
        assertEquals(false, screen.contains("\"share.\""), "no Ward-only scope words");
    }
}
