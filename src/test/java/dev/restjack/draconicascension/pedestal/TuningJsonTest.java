package dev.restjack.draconicascension.pedestal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.restjack.draconicascension.chaoscrop.CropLogic;
import dev.restjack.draconicascension.tablet.TabletLogic;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/** TuningSync's JSON: the server's numbers arrive unchanged, and a broken or partial packet never breaks the client. */
class TuningJsonTest {

    /** Records with arrays don't compare their contents in equals(), so compare field by field. */
    private static void assertSame(Record a, Record b) throws Exception {
        for (RecordComponent c : a.getClass().getRecordComponents()) {
            Object x = c.getAccessor().invoke(a), y = c.getAccessor().invoke(b);
            assertTrue(Objects.deepEquals(x, y), c.getName() + ": " + str(x) + " vs " + str(y));
        }
    }

    private static String str(Object o) {
        return o instanceof int[] a ? Arrays.toString(a) : o instanceof long[] a ? Arrays.toString(a)
                : o instanceof boolean[] a ? Arrays.toString(a) : String.valueOf(o);
    }

    private static <T extends Record> T roundTrip(T t, Class<T> type, T fallback) {
        String wire = PedestalLogic.tuningToJson(t).toString(); // as sent
        return PedestalLogic.tuningFromJson(JsonParser.parseString(wire).getAsJsonObject(), type, fallback);
    }

    private static final PedestalLogic.Tuning PED = new PedestalLogic.Tuning(
            new int[]{2, 5, 9, 12}, new int[]{1, 2, 3, 4}, 4, 5, new boolean[]{true, false, true, false}, new int[]{40, 60, 80, 100},
            123_456, 9_876_543_210L, 77, 2.5,
            Long.MAX_VALUE / 4, 1, 2,
            300, 5, 6, 2, 50,
            false, 3, 4, true, 10,
            false, false, PedestalLogic.PUBLIC, 42);

    private static final TabletLogic.Tuning TAB = new TabletLogic.Tuning(
            new int[]{3, 6, 0, 9}, new int[]{2, 2, 3, 4}, new long[]{1L, 2L, 3_000_000_000L, 4L},
            new boolean[]{true, true, false, false}, new boolean[]{true, false, true, false}, new boolean[]{false, true, false, true},
            false, 600, 100, 800, 3.5, 3, 4, 1, 2, 3, 40, 7, 80);

    private static final CropLogic.Tuning CROP = new CropLogic.Tuning(0.25, 1_000_000L, 5L, 6L, 27);

    @Test
    void pedestalRoundTrip() throws Exception {
        assertSame(PED, roundTrip(PED, PedestalLogic.Tuning.class, PedestalLogic.Tuning.DEFAULT));
    }

    @Test
    void tabletRoundTrip() throws Exception {
        assertSame(TAB, roundTrip(TAB, TabletLogic.Tuning.class, TabletLogic.Tuning.DEFAULT));
    }

    @Test
    void cropRoundTrip() throws Exception {
        assertSame(CROP, roundTrip(CROP, CropLogic.Tuning.class, CropLogic.Tuning.DEFAULT));
    }

    @Test
    void missingOrBadFieldsKeepTheFallback() throws Exception {
        JsonObject o = PedestalLogic.tuningToJson(PED);
        o.remove("spots");                               // an older server
        o.add("width", JsonParser.parseString("[1, 2]")); // wrong length: per-tier arrays must stay 4 long
        o.add("height", new JsonPrimitive("tall"));       // not a number
        o.add("somethingNew", new JsonPrimitive(1));      // a newer server
        PedestalLogic.Tuning got = PedestalLogic.tuningFromJson(o, PedestalLogic.Tuning.class, PedestalLogic.Tuning.DEFAULT);
        assertArrayEquals(PedestalLogic.Tuning.DEFAULT.spots(), got.spots());
        assertArrayEquals(PedestalLogic.Tuning.DEFAULT.width(), got.width());
        assertEquals(PedestalLogic.Tuning.DEFAULT.height(), got.height());
        assertEquals(PED.ringRadius(), got.ringRadius());
        assertEquals(PED.openingCost(), got.openingCost());
    }

    @Test
    void nothingSentGivesTheFallback() throws Exception {
        assertSame(CropLogic.Tuning.DEFAULT, PedestalLogic.tuningFromJson(null, CropLogic.Tuning.class, CropLogic.Tuning.DEFAULT));
        assertSame(TAB, PedestalLogic.tuningFromJson(new JsonObject(), TabletLogic.Tuning.class, TAB));
    }

    @Test
    void cropClampsStillApply() {
        JsonObject o = PedestalLogic.tuningToJson(CROP);
        o.add("essencePerHarvest", new JsonPrimitive(100_000));
        assertEquals(CropLogic.ESSENCE_PER_SHARD, PedestalLogic.tuningFromJson(o, CropLogic.Tuning.class, CropLogic.Tuning.DEFAULT).essencePerHarvest());
    }
}
