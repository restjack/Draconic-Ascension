package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.pedestal.WheelGeo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/** #398: {@link WheelLabels}, the radial wheel's name and value labels. */
class WheelLabelsTest {
    /** Every character 6 px, like most of the pixel font. */
    private static final ToIntFunction<String> SIX = s -> 6 * s.length();

    @Test
    void roomBoxesSitInsideTheirSegment() {
        for (int n = 1; n <= 20; n++)
            for (int i = 0; i < n; i++)
                for (int h : new int[]{9, 18, 35}) {
                    WheelLabels.Room room = WheelLabels.room(n, i, h);
                    if (room.width() == 0) continue;
                    double mid = WheelGeo.mid(i, n);
                    assertTrue(WheelLabels.fits(mid, n, room.radius(), room.width(), h), n + "/" + i + "/" + h);
                    assertFalse(fits(mid, n, room.width() + 1, h), n + "/" + i + "/" + h + ": room is the widest");
                    // the box's middle, and so the whole label, is on its own slice for the hit test
                    WheelGeo.Hit hit = WheelGeo.hit(WheelGeo.x(mid, room.radius()), WheelGeo.y(mid, room.radius()), n, 4, false);
                    assertEquals(new WheelGeo.Hit(WheelGeo.OUTER_RING, i), hit, n + "/" + i);
                }
    }

    private static boolean fits(double mid, int n, int w, int h) {
        for (double r = WheelGeo.INNER; r <= WheelGeo.OUTER; r += 0.5) if (WheelLabels.fits(mid, n, r, w, h)) return true;
        return false;
    }

    @Test
    void fewerSlicesHaveMoreRoom() {
        assertTrue(least(5) > least(9) && least(9) > least(13), least(5) + ", " + least(9) + ", " + least(13));
        assertTrue(least(13) >= 28, "13 slices still hold a 4-letter word in two lines: " + least(13));
    }

    /** The narrowest slice's room for two lines with {@code n} slices. */
    private static int least(int n) {
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) least = Math.min(least, WheelLabels.room(n, i, 18).width());
        return least;
    }

    private static List<WheelLabels.Text> texts(int n, List<String> name, List<String> value) {
        List<WheelLabels.Text> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new WheelLabels.Text(name, value));
        return out;
    }

    @Test
    void shortWordsWithIconsOnAFewSlices() {
        List<WheelLabels.Label> l = WheelLabels.layout(SIX, texts(5, List.of("Range"), List.of("44")));
        for (WheelLabels.Label x : l) {
            assertTrue(x.icon());
            assertEquals("Range", x.name());
            assertEquals("44", x.value());
            assertEquals(35, x.height());
            assertEquals((WheelGeo.INNER + WheelGeo.OUTER) / 2, x.radius(), 0.01, "on the ring's middle line when it fits there");
        }
    }

    @Test
    void manySlicesDropIconsAndTakeTheShortForm() {
        List<WheelLabels.Label> l = WheelLabels.layout(SIX, texts(13, List.of("Magnetic", "Mag"), List.of("not linked", "none")));
        for (WheelLabels.Label x : l) {
            assertFalse(x.icon(), "no room for icons");
            assertEquals("Mag", x.name());
            assertEquals("none", x.value());
        }
    }

    @Test
    void iconsNeverCostText() {
        // a word that fits some slices with an icon but not all: the wheel keeps the word and drops every icon
        int n = 9;
        List<WheelLabels.Label> l = WheelLabels.layout(SIX, texts(n, List.of("Volumes", "Vol"), List.of("60%")));
        boolean icons = l.get(0).icon();
        for (WheelLabels.Label x : l) {
            assertEquals(icons, x.icon(), "the whole wheel shows icons, or none");
            if (icons) assertEquals("Volumes", x.name());
        }
    }

    @Test
    void tooLongIsTrimmedAndANameAloneIsOneLine() {
        List<WheelLabels.Label> l = WheelLabels.layout(SIX, texts(13, List.of("Very long name"), List.of()));
        assertTrue(l.get(0).name().endsWith(TextTrim.ELLIPSIS));
        assertEquals(1, l.get(0).lines());
        assertFalse(WheelLabels.whole(new WheelLabels.Text(List.of("Very long name"), List.of()), l.get(0)));
        assertTrue(WheelLabels.layout(SIX, List.of()).isEmpty());
    }
}
