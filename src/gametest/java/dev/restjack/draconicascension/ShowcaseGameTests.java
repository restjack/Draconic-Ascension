package dev.restjack.draconicascension;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #360: the showcase datapack (tools/capture/da_showcase) on the real command parser. ShowcaseCoverageTest checks that
 * all_showcase places every blockstate file's block; here the blockstate files must match the registered DA blocks, and
 * every command line of every showcase function must parse (block ids, block states, data) on this Minecraft version.
 * The functions are not run: the showcase is far bigger than a test plot. Files are read from the checkout, found by
 * walking up from the server's folder.
 */
public final class ShowcaseGameTests {
    private ShowcaseGameTests() {}

    private static final String FUNCTIONS = "tools/capture/da_showcase/data/da/function";
    private static final String BLOCKSTATES = "src/main/resources/assets/draconicascension/blockstates";

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("showcase_blockstates_match_registry", DAGameTests.AIR_5x4x5, 20, ShowcaseGameTests::matchRegistry),
                new DAGameTests.Test("showcase_commands_parse", DAGameTests.AIR_5x4x5, 20, ShowcaseGameTests::commandsParse));
    }

    /** The checkout root: the nearest folder up from the server's working folder that holds the showcase. */
    private static Path root(GameTestHelper helper) {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent())
            if (Files.isDirectory(p.resolve(FUNCTIONS))) return p;
        helper.assertTrue(false, "no " + FUNCTIONS + " above " + Path.of("").toAbsolutePath());
        return null;
    }

    static void matchRegistry(GameTestHelper helper) {
        Set<String> registered = new TreeSet<>();
        for (Identifier key : BuiltInRegistries.BLOCK.keySet())
            if (key.getNamespace().equals(MODID)) registered.add(key.getPath());
        Set<String> files = new TreeSet<>();
        try (Stream<Path> s = Files.list(root(helper).resolve(BLOCKSTATES))) {
            s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> files.add(n.substring(0, n.length() - ".json".length())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Set<String> noFile = new TreeSet<>(registered);
        noFile.removeAll(files);
        Set<String> noBlock = new TreeSet<>(files);
        noBlock.removeAll(registered);
        helper.assertTrue(noFile.isEmpty() && noBlock.isEmpty(), "registered DA blocks and blockstate files differ "
                + "(ShowcaseCoverageTest reads the files): registered without a file " + noFile + ", file without a block " + noBlock);
        helper.succeed();
    }

    static void commandsParse(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommandSourceStack src = server.createCommandSourceStack().withLevel(helper.getLevel()).withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        List<String> bad = new ArrayList<>();
        int count = 0;
        try (Stream<Path> s = Files.list(root(helper).resolve(FUNCTIONS))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".mcfunction")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).strip();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    count++;
                    ParseResults<CommandSourceStack> parse = dispatcher.parse(line, src);
                    var error = Commands.getParseException(parse);
                    if (error != null) bad.add(f.getFileName() + ":" + (i + 1) + ": " + error.getMessage());
                    else if (parse.getReader().canRead()) bad.add(f.getFileName() + ":" + (i + 1) + ": not parsed to the end");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.assertTrue(count > 300, "only " + count + " showcase command lines found");
        helper.assertTrue(bad.isEmpty(), bad.size() + " showcase line(s) don't parse:\n" + String.join("\n", bad));
        helper.succeed();
    }
}
