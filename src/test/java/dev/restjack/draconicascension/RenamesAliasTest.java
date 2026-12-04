package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audit L34: every id in {@link Renames} lives in a block, item, block entity or data component register whose file
 * calls {@code aliasRenamed} for that register, so old saves still load. A source scan (no Minecraft needed): it reads
 * {@code src/main/java} as text, finds each {@code DeferredRegister} field and each {@code FIELD.register(name, ...)},
 * with the name as a literal or a tier family ({@code TIER_NAMES[t] + "_family"}, directly, through a local variable or
 * through a one-line helper method). Regex-based, so a very different registration style may need this test updated.
 */
class RenamesAliasTest {
    private static final Set<String> TIERS = Set.of("drake", "wyvern", "draconic", "chaotic");
    private static final Pattern REGISTER_FIELD = Pattern.compile(
            "DeferredRegister<\\s*(Block|Item|BlockEntityType<\\?>|DataComponentType<\\?>)\\s*>\\s+(\\w+)\\s*=");
    private static final Pattern FAMILY_VAR = Pattern.compile("String\\s+(\\w+)\\s*=\\s*[\\w.]+\\[\\w+]\\s*\\+\\s*\"(_\\w+)\"");
    private static final Pattern FAMILY_METHOD = Pattern.compile(
            "String\\s+(\\w+)\\s*\\(\\s*int\\s+\\w+\\s*\\)\\s*\\{\\s*return\\s+[\\w.]+\\[\\w+]\\s*\\+\\s*\"(_\\w+)\"\\s*;");
    private static final Pattern VAR_FROM_METHOD = Pattern.compile("String\\s+(\\w+)\\s*=\\s*(\\w+)\\(\\s*\\w+\\s*\\)\\s*;");
    private static final Pattern REGISTER_CALL = Pattern.compile(
            "\\b(\\w+)\\.register\\(\\s*(?:\"(\\w+)\"|([\\w.]+\\[\\w+]\\s*\\+\\s*\"(_\\w+)\")|(\\w+)\\(\\s*\\w+\\s*\\)|(\\w+))\\s*,");

    /** One registration: in which file, through which register field, under which literal path or family suffix. */
    record Reg(Path file, String field, String literal, String family) {
        boolean makes(String path) {
            if (literal != null) return literal.equals(path);
            int cut = path.indexOf('_');
            return cut > 0 && path.substring(cut).equals(family) && TIERS.contains(path.substring(0, cut));
        }
    }

    private static List<Reg> scan(Map<Path, String> sources) {
        List<Reg> out = new ArrayList<>();
        for (var src : sources.entrySet()) {
            String text = src.getValue();
            Set<String> fields = new LinkedHashSet<>();
            for (Matcher m = REGISTER_FIELD.matcher(text); m.find(); ) fields.add(m.group(2));
            if (fields.isEmpty()) continue;
            Map<String, String> methods = new HashMap<>(), vars = new HashMap<>();
            for (Matcher m = FAMILY_METHOD.matcher(text); m.find(); ) methods.put(m.group(1), m.group(2));
            for (Matcher m = FAMILY_VAR.matcher(text); m.find(); ) vars.put(m.group(1), m.group(2));
            for (Matcher m = VAR_FROM_METHOD.matcher(text); m.find(); )
                if (methods.containsKey(m.group(2))) vars.put(m.group(1), methods.get(m.group(2)));
            for (Matcher m = REGISTER_CALL.matcher(text); m.find(); ) {
                String field = m.group(1);
                if (!fields.contains(field)) continue;
                if (m.group(2) != null) out.add(new Reg(src.getKey(), field, m.group(2), null));
                else if (m.group(4) != null) out.add(new Reg(src.getKey(), field, null, m.group(4)));
                else if (m.group(5) != null && methods.containsKey(m.group(5))) out.add(new Reg(src.getKey(), field, null, methods.get(m.group(5))));
                else if (m.group(6) != null && vars.containsKey(m.group(6))) out.add(new Reg(src.getKey(), field, null, vars.get(m.group(6))));
            }
        }
        return out;
    }

    private static Map<Path, String> sources() throws IOException {
        Map<Path, String> out = new HashMap<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator)
                out.put(f, Files.readString(f, StandardCharsets.UTF_8));
        }
        return out;
    }

    private static boolean aliases(String text, String field) {
        return Pattern.compile("aliasRenamed\\(\\s*" + Pattern.quote(field) + "\\s*\\)").matcher(text).find();
    }

    @Test
    void everyRenameTargetIsAliased() throws IOException {
        Map<Path, String> sources = sources();
        List<Reg> regs = scan(sources);
        assertFalse(regs.isEmpty(), "the scan found no registrations at all: the patterns need updating");
        Set<String> targets = new LinkedHashSet<>();
        for (String old : Renames.table().keySet()) targets.add(Renames.current(old));
        for (String target : targets) {
            List<Reg> found = regs.stream().filter(r -> r.makes(target)).toList();
            assertFalse(found.isEmpty(), "rename target " + target + " is not registered in any block, item, block entity or data component register");
            for (Reg r : found)
                assertTrue(aliases(sources.get(r.file()), r.field()),
                        r.file().getFileName() + " registers " + target + " through " + r.field() + " but never calls aliasRenamed(" + r.field() + ")");
        }
    }

    @Test
    void theScanSeesTheShapesWeUse() {
        Path f = Path.of("Fake.java");
        String text = """
                private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
                private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
                private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
                private static String crystalName(int tier) {
                    return Logic.TIER_NAMES[tier] + "_thing_crystal";
                }
                String name = crystalName(tier);
                var b = BLOCKS.register(name, id -> null);
                String other = Logic.TIER_NAMES[t] + "_other";
                ITEMS.register(other, id -> null);
                ITEMS.register("plain_card", id -> null);
                DATA.register("some_data", b -> b);
                TABS.register("tab", () -> null);
                """;
        List<Reg> regs = scan(Map.of(f, text));
        assertTrue(regs.stream().anyMatch(r -> r.field().equals("BLOCKS") && r.makes("drake_thing_crystal")));
        assertTrue(regs.stream().anyMatch(r -> r.field().equals("ITEMS") && r.makes("chaotic_other")));
        assertTrue(regs.stream().anyMatch(r -> r.field().equals("ITEMS") && r.makes("plain_card")));
        assertTrue(regs.stream().anyMatch(r -> r.field().equals("DATA") && r.makes("some_data")));
        assertFalse(regs.stream().anyMatch(r -> r.makes("tab")), "only block, item, block entity and component registers");
        assertFalse(regs.stream().anyMatch(r -> r.makes("basic_thing_crystal")), "only real tier words");
        assertFalse(aliases(text, "BLOCKS"));
        assertTrue(aliases("DraconicAscension.aliasRenamed(BLOCKS); // old ids", "BLOCKS"));
    }
}
