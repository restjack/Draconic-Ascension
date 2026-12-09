package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * #75: the plain logic of {@code /da config} ({@link ConfigEdit}) on a small spec built here: paths, typed values,
 * ranges and tab-complete. A GameTest because unit tests don't see NeoForge's ModConfigSpec.
 */
public final class ConfigEditGameTests {
    private ConfigEditGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("config_edit_logic", DAGameTests.AIR_5x4x5, 20, ConfigEditGameTests::all));
    }

    static void all(GameTestHelper helper) {
        findsOptionsAndSections();
        readsEachType();
        refusesWrongTypeRangeAndChoice();
        saysWhatIsAllowed();
        suggestsOneLevelAtATime();
        countsSectionOptions();
        helper.succeed();
    }

    private static void assertEquals(Object expected, Object actual) {
        assertEquals(expected, actual, "");
    }

    private static void assertEquals(Object expected, Object actual, String what) {
        if (!java.util.Objects.equals(expected, actual))
            throw new IllegalStateException("expected " + expected + " but got " + actual + (what.isEmpty() ? "" : " (" + what + ")"));
    }

    private static void assertNull(Object actual) {
        assertEquals(null, actual, "");
    }

    private static void assertNull(Object actual, String what) {
        assertEquals(null, actual, what);
    }

    private static void assertSame(Object expected, Object actual) {
        if (expected != actual) throw new IllegalStateException("not the same object: " + actual);
    }

    private static void assertInstanceOf(Class<?> type, Object actual) {
        if (!type.isInstance(actual)) throw new IllegalStateException("expected a " + type.getSimpleName() + " but got " + actual);
    }

    enum Look { CLASSIC, CRYSTAL, HIDDEN }

    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("pedestal");
        b.define("enabled", true);
        b.push("costs");
        b.defineInRange("opening", 100L, 0L, 1_000_000L);
        b.defineInRange("multiplier", 2.0, 1.0, 1000.0);
        b.pop();
        b.defineInRange("width", 3, 1, 5);
        b.pop();
        b.push("look");
        b.defineEnum("style", Look.CRYSTAL, Look.CLASSIC, Look.CRYSTAL);
        b.define("name", "Portal");
        b.defineListAllowEmpty("recent", List.of(), () -> "", o -> o instanceof String);
        b.worldRestart().defineInRange("buffer", 10, 1, 100);
        b.pop();
        SPEC = b.build();
    }

    /** #176: "teams: section, 1 option", not "1 options". */
    private static void countsSectionOptions() {
        assertEquals(2, ConfigEdit.count((UnmodifiableConfig) ConfigEdit.find(SPEC.getSpec(), "pedestal.costs")));
        assertEquals("command.draconicascension.config.list.sub.one", ConfigEdit.sectionRowKey(1));
        assertEquals("command.draconicascension.config.list.sub", ConfigEdit.sectionRowKey(2));
        assertEquals("command.draconicascension.config.list.sub", ConfigEdit.sectionRowKey(0));
    }

    private static ModConfigSpec.ValueSpec vs(String path) {
        return (ModConfigSpec.ValueSpec) ConfigEdit.find(SPEC.getSpec(), path);
    }

    static void findsOptionsAndSections() {
        assertInstanceOf(ModConfigSpec.ValueSpec.class, ConfigEdit.find(SPEC.getSpec(), "pedestal.costs.opening"));
        assertInstanceOf(UnmodifiableConfig.class, ConfigEdit.find(SPEC.getSpec(), "pedestal.costs"));
        assertSame(SPEC.getSpec(), ConfigEdit.find(SPEC.getSpec(), ""));
        assertNull(ConfigEdit.find(SPEC.getSpec(), "pedestal.nothing"));
        assertNull(ConfigEdit.find(SPEC.getSpec(), "pedestal..width"));
        assertNull(ConfigEdit.find(SPEC.getSpec(), "pedestal.width.more"));
        assertEquals(4, ConfigEdit.count((UnmodifiableConfig) ConfigEdit.find(SPEC.getSpec(), "pedestal")));
    }

    static void readsEachType() {
        assertEquals(Boolean.FALSE, ConfigEdit.parse(vs("pedestal.enabled"), "false"));
        assertEquals(Boolean.TRUE, ConfigEdit.parse(vs("pedestal.enabled"), "ON"));
        assertNull(ConfigEdit.parse(vs("pedestal.enabled"), "yes"));
        assertEquals(4, ConfigEdit.parse(vs("pedestal.width"), "4"));
        assertEquals(250_000L, ConfigEdit.parse(vs("pedestal.costs.opening"), "250_000"));
        assertEquals(250_000L, ConfigEdit.parse(vs("pedestal.costs.opening"), "250,000"));
        assertEquals(2.5, ConfigEdit.parse(vs("pedestal.costs.multiplier"), "2.5"));
        assertEquals(Look.CLASSIC, ConfigEdit.parse(vs("look.style"), "classic"));
        assertEquals("Gate one", ConfigEdit.parse(vs("look.name"), "Gate one"));
    }

    static void refusesWrongTypeRangeAndChoice() {
        assertNull(ConfigEdit.parse(vs("pedestal.width"), "9"), "above the range");
        assertNull(ConfigEdit.parse(vs("pedestal.width"), "0"), "below the range");
        assertNull(ConfigEdit.parse(vs("pedestal.width"), "4.5"), "not a whole number");
        assertNull(ConfigEdit.parse(vs("pedestal.width"), "wide"));
        assertNull(ConfigEdit.parse(vs("pedestal.costs.multiplier"), "NaN"));
        assertNull(ConfigEdit.parse(vs("pedestal.costs.multiplier"), "0.5"));
        assertNull(ConfigEdit.parse(vs("look.style"), "hidden"), "a choice the option doesn't accept");
        assertNull(ConfigEdit.parse(vs("look.recent"), "a,b"), "lists are edited in the file");
    }

    static void saysWhatIsAllowed() {
        assertEquals(new ConfigEdit.Allowed("int", List.of("1", "5")), ConfigEdit.allowed(vs("pedestal.width")));
        assertEquals(new ConfigEdit.Allowed("number", List.of("1.0", "1000.0")), ConfigEdit.allowed(vs("pedestal.costs.multiplier")));
        assertEquals(new ConfigEdit.Allowed("bool", List.of()), ConfigEdit.allowed(vs("pedestal.enabled")));
        assertEquals(new ConfigEdit.Allowed("choice", List.of("classic, crystal")), ConfigEdit.allowed(vs("look.style")));
        assertEquals(ConfigEdit.Kind.LIST, ConfigEdit.kind(vs("look.recent")));
        assertEquals(ModConfigSpec.RestartType.WORLD, vs("look.buffer").restartType());
    }

    static void suggestsOneLevelAtATime() {
        assertEquals(List.of("look.", "pedestal."), ConfigEdit.suggest(SPEC.getSpec(), "", false));
        assertEquals(List.of("pedestal.costs.", "pedestal.enabled", "pedestal.width"), ConfigEdit.suggest(SPEC.getSpec(), "pedestal.", false));
        assertEquals(List.of("pedestal.costs."), ConfigEdit.suggest(SPEC.getSpec(), "pedestal.", true));
        assertEquals(List.of("pedestal.costs.multiplier", "pedestal.costs.opening"), ConfigEdit.suggest(SPEC.getSpec(), "pedestal.costs.", false));
        assertEquals(List.of("pedestal.width"), ConfigEdit.suggest(SPEC.getSpec(), "pedestal.W", false));
        assertEquals(List.of(), ConfigEdit.suggest(SPEC.getSpec(), "nothing.", false));
        assertEquals(List.of("true", "false"), ConfigEdit.suggestValues(vs("pedestal.enabled")));
        assertEquals(List.of("classic", "crystal"), ConfigEdit.suggestValues(vs("look.style")));
    }
}
