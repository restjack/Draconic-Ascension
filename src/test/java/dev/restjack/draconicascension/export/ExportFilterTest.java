package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class ExportFilterTest {
    private static final List<String> NAMES = List.of("rift_crystal", "compact_generator", "mob_grinder",
            "dislocator_pedestal_drake", "dislocator_pedestal_draconic", "dislocator_pedestal_draconic_active");

    @Test
    void emptyRequestTakesEverything() {
        assertEquals(List.of(), ExportFilter.prefixes(List.of()));
        assertEquals(List.of(), ExportFilter.prefixes(List.of("", "   ", "\t")));
        assertEquals(NAMES, ExportFilter.pick(NAMES, Function.identity(), ExportFilter.prefixes(List.of(" ", ""))));
    }

    @Test
    void linesAreTrimmedPrefixes() {
        assertEquals(List.of("rift", "mob_"), ExportFilter.prefixes(List.of("  rift ", "", "mob_\t")));
        List<String> only = ExportFilter.prefixes(List.of("rift", "mob_"));
        assertEquals(List.of("rift_crystal", "mob_grinder"), ExportFilter.pick(NAMES, Function.identity(), only));
    }

    @Test
    void aPrefixTakesEveryNameStartingWithIt() {
        List<String> only = List.of("dislocator_pedestal_draconic");
        assertEquals(List.of("dislocator_pedestal_draconic", "dislocator_pedestal_draconic_active"), ExportFilter.pick(NAMES, Function.identity(), only));
        assertTrue(ExportFilter.wanted(only, "dislocator_pedestal_draconic"));
        assertFalse(ExportFilter.wanted(only, "dislocator_pedestal"));
        assertFalse(ExportFilter.wanted(List.of("Rift"), "rift_crystal"), "case matters");
    }

    @Test
    void keepsTheListOrder() {
        assertEquals(List.of("mob_grinder", "dislocator_pedestal_drake"),
                ExportFilter.pick(NAMES, Function.identity(), List.of("dislocator_pedestal_drake", "mob")));
    }
}
