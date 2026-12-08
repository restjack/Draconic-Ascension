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
        assertEquals("4,100 OP", NumberFormat.fullOp(4_100));
        assertEquals("4,100 OP/t", NumberFormat.fullOpt(4_100));
        assertEquals("1.2M OP", NumberFormat.op(1_200_000));
        assertEquals("4.1k OP/t", NumberFormat.opt(4_100));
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
}
