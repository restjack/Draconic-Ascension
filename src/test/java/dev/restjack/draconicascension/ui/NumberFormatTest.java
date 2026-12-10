package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #99: the shared number format follows STYLE-GUIDE section 3, "Numbers and units". */
class NumberFormatTest {
    @Test
    void shortFormGuideExamples() {
        assertEquals("999", NumberFormat.shortNum(999));
        assertEquals("1.2k", NumberFormat.shortNum(1_200));
        assertEquals("4.1k", NumberFormat.shortNum(4_100));
        assertEquals("12.5k", NumberFormat.shortNum(12_500));
        assertEquals("125k", NumberFormat.shortNum(125_000));
        assertEquals("1.25M", NumberFormat.shortNum(1_250_000));
        assertEquals("4M", NumberFormat.shortNum(4_000_000));
    }

    @Test
    void shortFormEdges() {
        assertEquals("0", NumberFormat.shortNum(0));
        assertEquals("1k", NumberFormat.shortNum(1_000));
        assertEquals("1.23k", NumberFormat.shortNum(1_234));
        assertEquals("10k", NumberFormat.shortNum(9_999));
        assertEquals("120k", NumberFormat.shortNum(120_000));
        assertEquals("1M", NumberFormat.shortNum(999_999));
        assertEquals("1M", NumberFormat.shortNum(999_500));
        assertEquals("999k", NumberFormat.shortNum(999_499));
        assertEquals("2.5G", NumberFormat.shortNum(2_500_000_000L));
        assertEquals("1T", NumberFormat.shortNum(1_000_000_000_000L));
        assertEquals("1P", NumberFormat.shortNum(1_000_000_000_000_000L));
        assertEquals("9.22E", NumberFormat.shortNum(Long.MAX_VALUE));
    }

    @Test
    void negatives() {
        assertEquals("-1", NumberFormat.shortNum(-1));
        assertEquals("-999", NumberFormat.shortNum(-999));
        assertEquals("-1k", NumberFormat.shortNum(-1_000));
        assertEquals("-4.1k", NumberFormat.shortNum(-4_100));
        assertEquals("-1.25M", NumberFormat.shortNum(-1_250_000));
        assertEquals("-9.22E", NumberFormat.shortNum(Long.MIN_VALUE));
        assertEquals("-4,100", NumberFormat.full(-4_100));
    }

    @Test
    void fullFormAndUnits() {
        assertEquals("0", NumberFormat.full(0));
        assertEquals("999", NumberFormat.full(999));
        assertEquals("4,100", NumberFormat.full(4_100));
        assertEquals("1,250,000", NumberFormat.full(1_250_000));
        assertEquals("4,100 RF", NumberFormat.fullOp(4_100)); // RF by default (#301)
        assertEquals("4,100 RF/t", NumberFormat.fullOpt(4_100));
        assertEquals("1.2M RF", NumberFormat.op(1_200_000));
        assertEquals("4.1k RF/t", NumberFormat.opt(4_100));
    }

    @Test
    void timeAndPercent() {
        assertEquals("0 s", NumberFormat.duration(0));
        assertEquals("30 s", NumberFormat.duration(30));
        assertEquals("5 min", NumberFormat.duration(300));
        assertEquals("2 h", NumberFormat.duration(7_200));
        assertEquals("3 h 5 min", NumberFormat.duration(3 * 3600 + 5 * 60));
        assertEquals("45%", NumberFormat.percent(45));
        assertEquals("46%", NumberFormat.percent(45.5));
    }

    /** #146: two units at most, a short one-unit form, ticks rounded up, setting times to the tick. */
    @Test
    void durationForms() {
        assertEquals("0 s", NumberFormat.duration(-5));
        assertEquals("59 s", NumberFormat.duration(59));
        assertEquals("1 min", NumberFormat.duration(60));
        assertEquals("1 min 30 s", NumberFormat.duration(90));
        assertEquals("59 min 59 s", NumberFormat.duration(3599));
        assertEquals("1 h", NumberFormat.duration(3600));
        assertEquals("1 h 4 min", NumberFormat.duration(3840 + 30));
        assertEquals("1 d", NumberFormat.duration(86_400));
        assertEquals("2 d 4 h", NumberFormat.duration(2 * 86_400 + 4 * 3600 + 59 * 60));

        assertEquals("45 s", NumberFormat.durationShort(45));
        assertEquals("1 min", NumberFormat.durationShort(119));
        assertEquals("59 min", NumberFormat.durationShort(3599));
        assertEquals("1 h", NumberFormat.durationShort(3840));
        assertEquals("5 h", NumberFormat.durationShort(19_200));
        assertEquals("3 d", NumberFormat.durationShort(3 * 86_400 + 5));
        assertEquals("0 s", NumberFormat.durationShort(-1));

        assertEquals("0 s", NumberFormat.durationTicks(0));
        assertEquals("1 s", NumberFormat.durationTicks(1));
        assertEquals("1 s", NumberFormat.durationTicks(20));
        assertEquals("2 s", NumberFormat.durationTicks(21));
        assertEquals("1 min 30 s", NumberFormat.durationTicks(1800));

        assertEquals("0 s", NumberFormat.seconds(0));
        assertEquals("0.05 s", NumberFormat.seconds(1));
        assertEquals("0.25 s", NumberFormat.seconds(5));
        assertEquals("1 s", NumberFormat.seconds(20));
        assertEquals("2.5 s", NumberFormat.seconds(50));
        assertEquals("59.95 s", NumberFormat.seconds(1199));
        assertEquals("1 min", NumberFormat.seconds(1200));
    }

    @Test
    void decimalHasAtMostOneDecimal() { // #176
        assertEquals("5", NumberFormat.decimal(5));
        assertEquals("13.3", NumberFormat.decimal(13.333));
        assertEquals("0.4", NumberFormat.decimal(0.4));
        assertEquals("2", NumberFormat.decimal(1.97));
        assertEquals("10", NumberFormat.decimal(10.0));
        assertEquals("-1.5", NumberFormat.decimal(-1.5));
        assertEquals("0", NumberFormat.decimal(-0.04));
        assertEquals("0.1", NumberFormat.decimal(0.05));
    }

    /** #205: Minecraft's font: digits and letters 6 px, the dot 2 px; a slot has 18 px. */
    private static int mcWidth(String s) {
        int w = 0;
        for (char c : s.toCharArray()) w += c == '.' ? 2 : 6;
        return w;
    }

    @Test
    void slotCountFitsTheSlot() {
        assertEquals("64", NumberFormat.slotCount(64, NumberFormatTest::mcWidth, 18));
        assertEquals("999", NumberFormat.slotCount(999, NumberFormatTest::mcWidth, 18));
        assertEquals("1M", NumberFormat.slotCount(1_022_160, NumberFormatTest::mcWidth, 18));
        assertEquals("85k", NumberFormat.slotCount(85_156, NumberFormatTest::mcWidth, 18));
        assertEquals("1k", NumberFormat.slotCount(1_500, NumberFormatTest::mcWidth, 18));
        assertEquals("999k", NumberFormat.slotCount(999_999, NumberFormatTest::mcWidth, 24)); // cut down, never up to 1M
        assertEquals("1.5k", NumberFormat.slotCount(1_599, NumberFormatTest::mcWidth, 20));
        assertEquals(".6M", NumberFormat.slotCount(654_321, NumberFormatTest::mcWidth, 18)); // #236: a part of the next step
        assertEquals("654k", NumberFormat.slotCount(654_321, NumberFormatTest::mcWidth, 24));
        // #277: a slot count with vanilla's shadow has a 17 px room, narrower than 3 digits: a part of the next step
        assertEquals("99", NumberFormat.slotCount(99, FontWidths::pixel, 17));
        assertEquals(".1k", NumberFormat.slotCount(100, FontWidths::pixel, 17));
        assertEquals(".2k", NumberFormat.slotCount(256, FontWidths::pixel, 17));
        assertEquals(".9k", NumberFormat.slotCount(999, FontWidths::pixel, 17)); // cut down, never up to 1k
        assertEquals("1k", NumberFormat.slotCount(1_999, FontWidths::pixel, 17)); // cut down, never up to 2k
        assertEquals("85k", NumberFormat.slotCount(85_156, FontWidths::pixel, 17));
        assertEquals("99k", NumberFormat.slotCount(99_999, FontWidths::pixel, 17)); // never up to .1M
        assertEquals(".6M", NumberFormat.slotCount(654_321, FontWidths::pixel, 17));
        assertEquals("1M", NumberFormat.slotCount(1_999_999, FontWidths::pixel, 17));
        assertEquals("-5", NumberFormat.slotCount(-5, FontWidths::pixel, 17));
        // a wider room (other callers): 3 digits fit as they are
        assertEquals("256", NumberFormat.slotCount(256, FontWidths::pixel, 18));
        assertEquals(".65M", NumberFormat.slotCount(650_000, FontWidths::pixel, 20));
        for (long v : new long[]{1_000, 12_345, 65_536, 7_000_000, 1_500_000_000L})
            assertEquals(true, mcWidth(NumberFormat.slotCount(v, NumberFormatTest::mcWidth, 18)) <= 18, "fits: " + v);
    }
}
