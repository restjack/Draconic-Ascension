package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.weave.WeaveDesignCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #296: the Weave I/O export shots' sample is a state the real tile could send. */
class WeaveIoShotDataTest {
    private static final JsonObject S = WeaveIoShotData.state();

    private static JsonObject side(int i) {
        return S.getAsJsonArray("sd").get(i).getAsJsonObject();
    }

    private static JsonObject type(int i, int t) {
        return side(i).getAsJsonArray("t").get(t).getAsJsonObject();
    }

    @Test
    void anIoWithSixSidesOfEveryType() {
        assertTrue(S.get("io").getAsBoolean());
        assertEquals(6, S.getAsJsonArray("sd").size(), "no threads: rows 6 and up would be threads");
        for (int i = 0; i < 6; i++) {
            assertEquals(WeaveSides.TYPES, side(i).getAsJsonArray("t").size());
            for (int t = 0; t < WeaveSides.TYPES; t++) {
                assertTrue(type(i, t).has("in") && type(i, t).has("out"));
                assertEquals(i ^ 1, type(i, t).get("face").getAsInt(), "the face the side touches");
            }
        }
        assertEquals(16, S.getAsJsonArray("ch").size());
        assertEquals(16, S.getAsJsonArray("cn").size());
    }

    @Test
    void eachShotsPickedSideHasABlockAndUsesItsTab() {
        int[][] shots = {{WeaveSides.ITEMS, WeaveIoShotData.NORTH}, {WeaveSides.REDSTONE, WeaveIoShotData.UP},
                {WeaveSides.ENERGY, WeaveIoShotData.SOUTH}};
        for (int[] shot : shots) {
            int tab = shot[0], row = shot[1];
            assertFalse(side(row).get("b").getAsString().isEmpty(), "a block on the picked side");
            assertTrue((side(row).get("can").getAsInt() >> tab & 1) != 0, "the block can take part in the tab's type");
            assertNotEquals(WeaveSides.OFF, type(row, tab).get("m").getAsInt(), "the picked side is on in the tab");
        }
        assertEquals(WeaveIoShotData.CHEST, side(WeaveIoShotData.NORTH).get("b").getAsString());
        assertEquals(0, side(WeaveIoShotData.NORTH).get("can").getAsInt() >> WeaveSides.REDSTONE & 1, "a Chest takes no redstone: greyed there");
        int blocks = 0;
        for (int i = 0; i < 6; i++) if (!side(i).get("b").getAsString().isEmpty()) blocks++;
        assertEquals(3, blocks, "the Chest, the lamp and the energy core; the rest is air");
    }

    @Test
    void sidesThatAreOnUseTheCrystalsColours() {
        int cols = S.get("cols").getAsInt();
        assertEquals(WeaveLogic.DEFAULT.colours()[WeaveIoShotData.TIER], cols);
        for (int i = 0; i < 6; i++) for (int t = 0; t < WeaveSides.TYPES; t++) {
            int m = type(i, t).get("m").getAsInt();
            for (String d : new String[]{"in", "out"}) {
                JsonObject dir = type(i, t).getAsJsonObject(d);
                boolean on = dir.get("on").getAsBoolean();
                assertEquals(WeaveSides.has(m, d.equals("in") ? WeaveSides.IN : WeaveSides.OUT), on, "a direction is on when the mode has it");
                if (on) {
                    int slot = WeaveLogic.slotOf(dir.get("c").getAsInt());
                    assertTrue(slot >= 0 && slot < cols, "a colour the tier has");
                }
                assertEquals(t != WeaveSides.REDSTONE, dir.has("fl"), "items, fluids and energy have flow settings");
            }
        }
    }

    @Test
    void theNetworkListHasBothEndsOfEachColour() {
        int here = 0;
        for (JsonElement e : S.getAsJsonArray("use")) if (e.getAsJsonObject().get("h").getAsBoolean()) here++;
        assertEquals(3, here, "the three sides that are on");
        for (int c : new int[]{WeaveIoShotData.RED, WeaveIoShotData.BLUE, WeaveIoShotData.MAGENTA}) {
            boolean in = false, out = false;
            for (JsonElement e : S.getAsJsonArray("use")) {
                JsonObject u = e.getAsJsonObject();
                if (u.get("c").getAsInt() != c) continue;
                if (u.get("o").getAsBoolean()) out = true;
                else in = true;
            }
            assertTrue(in && out, "colour " + c + " has a sender and a taker");
        }
        assertEquals(WeaveIoShotData.POWER, S.getAsJsonArray("ch").get(WeaveIoShotData.BLUE).getAsInt());
    }

    /** #327: the Energy shot shows the long Draconic rate on the core side's In row, at Max. */
    @Test
    void theEnergyShotShowsTheLongRate() {
        assertEquals(WeaveLogic.ENERGY_PER_MOVE[WeaveIoShotData.TIER], S.get("epm").getAsInt());
        assertEquals(1_280_000, S.get("epm").getAsInt(), "\"1,280,000 RF/10 ticks\"");
        JsonObject in = type(WeaveIoShotData.SOUTH, WeaveSides.ENERGY).getAsJsonObject("in");
        assertTrue(in.get("on").getAsBoolean());
        assertEquals(WeaveSides.MAX, in.get("sp").getAsInt());
        assertEquals(WeaveIoShotData.MAGENTA, in.get("c").getAsInt());
    }

    /** #351: the Saved designs sample is a list the Binder could hold, and the Design row reads its first design. */
    @Test
    void theSavedDesignsAreAListTheBinderCouldHold() {
        JsonObject d = WeaveIoShotData.designState();
        assertTrue(d.get("bind").getAsBoolean(), "a Binder, so the row shows the count, not \"no Binder\"");
        var dl = d.getAsJsonArray("dl");
        assertTrue(dl.size() >= 3 && dl.size() < WeaveDesignCard.LIST_MAX, "a few designs, room for more");
        Set<String> names = new HashSet<>();
        int longest = 0;
        for (JsonElement e : dl) {
            JsonObject r = e.getAsJsonObject();
            String n = r.get("dn").getAsString();
            assertEquals(WeaveDesignCard.cleanName(n), n, "a name Save would keep as it is");
            assertTrue(names.add(n.toLowerCase(Locale.ROOT)), "names are not repeated: " + n);
            assertTrue(r.get("b").getAsString().startsWith("block.draconicascension."), "a Weave block");
            assertTrue(r.get("ns").getAsInt() >= 1 && r.get("ns").getAsInt() <= 6);
            assertTrue(r.get("nt").getAsInt() >= 0 && r.get("nt").getAsInt() <= 8);
            longest = Math.max(longest, n.length());
        }
        String picked = dl.get(WeaveIoShotData.PICKED).getAsJsonObject().get("dn").getAsString();
        assertEquals(WeaveDesignCard.NAME_MAX, picked.length(), "the picked row has the longest name a design may have");
        assertEquals(longest, picked.length());
        JsonObject dz = d.getAsJsonObject("dz");
        JsonObject first = dl.get(0).getAsJsonObject();
        assertEquals(first.get("dn").getAsString(), dz.get("n").getAsString(), "the Binder holds a copy of the first design");
        assertEquals(first.get("ns").getAsInt(), dz.get("ns").getAsInt());
        assertTrue(d.get("cw").getAsBoolean() && d.get("cb").getAsBoolean(), "a written and a blank card: To card and From card work");
        assertFalse(WeaveIoShotData.state().has("dl"), "the other I/O shots keep their state");
    }

    /** #491: the I/O and Tap screens get the Control tab from their own state, the Relay (and the screen before its first reply) doesn't. */
    @Test
    void theControlTabComesFromTheScreensOwnState() {
        assertTrue(WeaveIoLayout.hasControl(WeaveIoShotData.state()), "an I/O");
        assertTrue(WeaveIoLayout.hasControl(WeaveIoShotData.tapState()), "a Tap");
        JsonObject relay = dev.restjack.draconicascension.ScreenPlaceholders.weave(0);
        assertFalse(WeaveIoLayout.hasControl(relay), "before the first reply");
        relay.addProperty("io", false);
        relay.addProperty("tap", -1);
        assertFalse(WeaveIoLayout.hasControl(relay), "a Relay");
        assertFalse(WeaveIoLayout.hasControl(null));
    }

    /** #491: the Tap shot's sample is a Tap facing the Chest: only that side set, the network's red ends kept. */
    @Test
    void theTapShotIsATapFacingTheChest() {
        JsonObject tap = WeaveIoShotData.tapState();
        assertEquals(WeaveIoShotData.NORTH, tap.get("tap").getAsInt());
        var sd = tap.getAsJsonArray("sd");
        for (int i = 0; i < 6; i++) {
            JsonObject side = sd.get(i).getAsJsonObject();
            for (JsonElement e : side.getAsJsonArray("t")) {
                boolean set = e.getAsJsonObject().get("set").getAsBoolean();
                if (i != WeaveIoShotData.NORTH) assertFalse(set, "a Tap sets only its facing side");
            }
            if (i != WeaveIoShotData.NORTH) assertTrue(side.get("b").getAsString().isEmpty());
        }
        assertEquals(WeaveIoShotData.CHEST, sd.get(WeaveIoShotData.NORTH).getAsJsonObject().get("b").getAsString());
        for (JsonElement e : tap.getAsJsonArray("use"))
            assertEquals(WeaveIoShotData.RED, e.getAsJsonObject().get("c").getAsInt(), "only the Chest's colour is in use");
        assertEquals(-1, WeaveIoShotData.state().get("tap").getAsInt(), "the I/O shots keep their state");
    }
}
