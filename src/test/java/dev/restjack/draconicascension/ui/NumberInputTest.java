package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

/** #88: the shared number steps and typed values (STYLE-GUIDE section 4). */
class NumberInputTest {
    private static final boolean NO = false, YES = true;

    @Test
    void numberStepsAre1_10_100_1000() {
        NumberInput n = NumberInput.numbers(-1_000_000, 1_000_000);
        assertEquals(1, n.step(NO, NO));
        assertEquals(10, n.step(YES, NO));
        assertEquals(100, n.step(NO, YES));
        assertEquals(1000, n.step(YES, YES));
        assertEquals(1, n.next(0L, 1, NO, NO));
        assertEquals(-10, n.next(0L, -1, YES, NO));
        assertEquals(100, n.next(0L, 1, NO, YES));
        assertEquals(-1000, n.next(0L, -1, YES, YES));
    }

    @Test
    void stepsClampToTheSettingsLimits() {
        NumberInput prio = NumberInput.numbers(-99, 99);
        assertEquals(99, prio.next(95, 1, YES, NO));
        assertEquals(-99, prio.next(-50, -1, NO, YES));
        assertEquals(99, prio.next(0, 1, YES, YES));
        assertEquals(5, prio.next(5, 0, NO, NO));
        assertEquals(99, prio.next(500, 0, NO, NO), "an out-of-range value comes back in range");
    }

    @Test
    void itemCountsStep1_16_64AndCtrlShiftJumpsToTheLimit() {
        NumberInput batch = NumberInput.items(0, 9999);
        assertEquals(1, batch.step(NO, NO));
        assertEquals(16, batch.step(YES, NO));
        assertEquals(64, batch.step(NO, YES));
        assertEquals(9999, batch.next(5, 1, YES, YES), "Ctrl+Shift on plus: the max");
        assertEquals(0, batch.next(5000, -1, YES, YES), "Ctrl+Shift on minus: the min");
        assertEquals(80, batch.next(16, 1, NO, YES));
        assertEquals(0, batch.next(10, -1, YES, NO));
    }

    @Test
    void unitAwareStepsForRates() {
        NumberInput rate = NumberInput.numbers(1_000, 1L << 40).unit(1_000).suffix(" OP/t");
        assertEquals(1_000, rate.step(NO, NO));
        assertEquals(1_000_000, rate.step(YES, YES));
        assertEquals(1_000, rate.next(1_000, -1, NO, NO), "never below the min");
        assertEquals("1k OP/t", rate.stepText(rate.step(NO, NO)));
        assertEquals("1M OP/t", rate.stepText(rate.step(YES, YES)));
    }

    @Test
    void nothingWrapsAtTheEndsOfLong() {
        NumberInput all = NumberInput.numbers(Long.MIN_VALUE, Long.MAX_VALUE).unit(Long.MAX_VALUE / 2);
        assertEquals(Long.MAX_VALUE, all.step(YES, YES));
        assertEquals(Long.MAX_VALUE, all.next(Long.MAX_VALUE - 5, 1, YES, YES));
        assertEquals(Long.MIN_VALUE, all.next(Long.MIN_VALUE + 5, -1, YES, YES));
    }

    @Test
    void readsTypedNumbers() {
        assertEquals(OptionalLong.of(64), NumberInput.parse("64"));
        assertEquals(OptionalLong.of(1_000), NumberInput.parse("1,000"));
        assertEquals(OptionalLong.of(2_500_000), NumberInput.parse("2.5M"));
        assertEquals(OptionalLong.of(2_500_000), NumberInput.parse("2.5m"));
        assertEquals(OptionalLong.of(10_000), NumberInput.parse(" 10 K "));
        assertEquals(OptionalLong.of(1_000_000_000), NumberInput.parse("1g"));
        assertEquals(OptionalLong.of(3_000_000_000_000L), NumberInput.parse("3T"));
        assertEquals(OptionalLong.of(1_000_000_000_000_000L), NumberInput.parse("1p"));
        assertEquals(OptionalLong.of(-5), NumberInput.parse("-5"));
        assertEquals(OptionalLong.of(1_500), NumberInput.parse("1.5k"));
        assertEquals(OptionalLong.of(3), NumberInput.parse("2.5"), "rounded half up");
        assertEquals(OptionalLong.of(500), NumberInput.parse(".5k"));
        assertEquals(OptionalLong.of(1_234_567), NumberInput.parse("1_234_567"));
        assertEquals(OptionalLong.of(Long.MAX_VALUE), NumberInput.parse("999999e"), "past the long range stops at the end");
        for (String bad : List.of("", "  ", "k", "lots", "1.2.3", "1kk", "--5", "5-", "0x10", "1e3"))
            assertEquals(OptionalLong.empty(), NumberInput.parse(bad), bad);
        assertEquals(OptionalLong.empty(), NumberInput.parse(null));
    }

    @Test
    void typedValuesSetSnapOrFail() {
        NumberInput area = NumberInput.numbers(-32, 32);
        assertEquals(new NumberInput.Typed(NumberInput.Result.SET, 12, 12, "12"), area.typed("12"));
        NumberInput.Typed snapped = area.typed("1k");
        assertEquals(NumberInput.Result.SNAPPED, snapped.result());
        assertEquals(32, snapped.value());
        assertEquals(1_000, snapped.asked());
        assertEquals(-32, area.typed("-100").value());
        assertEquals(32, area.typed("MAX").value());
        assertEquals(-32, area.typed("min").value());
        assertFalse(area.typed("abc").ok());
        assertFalse(area.typed("unlimited").ok(), "no Unlimited unless the setting has one");
    }

    @Test
    void unlimitedTypesTheSettingsOwnCode() {
        NumberInput rate = NumberInput.numbers(1_000, 4_096).unit(1_000).unlimited(0);
        for (String w : List.of("Unlimited", "inf", "∞", "INFINITE")) {
            NumberInput.Typed t = rate.typed(w);
            assertEquals(NumberInput.Result.SET, t.result(), w);
            assertEquals(0, t.value(), w);
        }
        assertEquals(1_000, rate.typed("1").value(), "below the min snaps up");
    }

    @Test
    void hintsFollowTheKeyOrderAndTheGuidesSteps() {
        assertEquals(List.of(KeyHints.Key.CLICK, KeyHints.Key.SHIFT_CLICK, KeyHints.Key.CTRL_CLICK, KeyHints.Key.CTRL_SHIFT_CLICK),
                NumberInput.numbers(0, 100).hints(0).keys());
        List<String> plain = NumberInput.numbers(0, 100).hints(1).lines((k, a) -> k + (a.length > 0 ? "=" + a[0] : ""));
        assertEquals(List.of(KeyHints.Key.CLICK.template() + "=" + KeyHints.STEPS + "=1",
                KeyHints.Key.SHIFT_CLICK.template() + "=" + KeyHints.STEPS + "=10",
                KeyHints.Key.CTRL_CLICK.template() + "=" + KeyHints.STEPS + "=100",
                KeyHints.Key.CTRL_SHIFT_CLICK.template() + "=" + KeyHints.STEPS + "=1k"), plain);
        List<String> plus = NumberInput.items(0, 9999).hints(1).lines((k, a) -> k + (a.length > 0 ? "=" + a[0] : ""));
        assertEquals(KeyHints.Key.CTRL_SHIFT_CLICK.template() + "=" + NumberInput.TO_MAX, plus.get(3));
        assertEquals(KeyHints.STEPS + "=16", plus.get(1).substring(plus.get(1).indexOf('=') + 1));
        List<String> minus = NumberInput.items(0, 9999).hints(-1).lines((k, a) -> k + (a.length > 0 ? "=" + a[0] : ""));
        assertEquals(KeyHints.Key.CTRL_SHIFT_CLICK.template() + "=" + NumberInput.TO_MIN, minus.get(3));
        assertEquals(List.of(KeyHints.Key.CLICK), NumberInput.typeHints().keys());
    }

    @Test
    void badLimitsAndUnitsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> NumberInput.numbers(5, 1));
        assertThrows(IllegalArgumentException.class, () -> NumberInput.numbers(0, 1).unit(0));
    }
}
