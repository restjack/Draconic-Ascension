package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A static ItemStack in client code is built when its class first loads. Logout listeners load classes when Join is
 * clicked on the title screen, before item components are bound: the class then fails to load and Join does nothing.
 * Keep Items in static fields and make the ItemStack where it is drawn. Screens (only loaded in a world) are allowed.
 */
class NoStaticItemStackTest {
    private static final Pattern STATIC_STACK = Pattern.compile("static\\s+(final\\s+)?ItemStack(\\[\\])?\\s+\\w+\\s*=\\s*(\\{\\s*)?new ItemStack");

    @Test
    void noStaticItemStacksInClientCode() throws Exception {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            List<String> hits = files.filter(p -> p.toString().replace('\\', '/').contains("/client/"))
                    .filter(p -> p.toString().endsWith(".java") && !p.getFileName().toString().endsWith("Screen.java"))
                    .filter(p -> {
                        try {
                            return STATIC_STACK.matcher(Files.readString(p)).find();
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    }).map(Path::toString).toList();
            assertTrue(hits.isEmpty(), "static ItemStack in client code (breaks Join on the title screen): " + hits);
        }
    }
}
