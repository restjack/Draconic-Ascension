package dev.restjack.draconicascension.chaoscrop;

import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** 1.8.1: a recipe whose data refers back to itself must not stop the datapack load. */
class ChaosRecipeEncodeTest {
    /** Writes forever, like a registry value that contains itself when written inline. */
    static final Supplier<String> ENDLESS = new Supplier<>() {
        @Override
        public String get() {
            return get() + "x";
        }
    };

    @Test
    void endlessWriteIsCaughtAndNamed() {
        String[] error = new String[1];
        assertNull(ChaosRecipeFilter.guarded(ENDLESS, error));
        assertTrue(error[0].contains("StackOverflowError"), error[0]);
    }

    @Test
    void normalWriteAndRuntimeErrors() {
        assertEquals("abc", ChaosRecipeFilter.guarded(() -> "abc", null));
        String[] error = new String[1];
        assertNull(ChaosRecipeFilter.guarded(() -> { throw new IllegalStateException("no codec"); }, error));
        assertTrue(error[0].contains("no codec"), error[0]);
    }
}
