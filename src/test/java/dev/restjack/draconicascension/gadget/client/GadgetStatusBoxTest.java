package dev.restjack.draconicascension.gadget.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #303: the Portal Pedestal's and Portal Tablet's status box keeps the state on a page change (as #286, #300). */
class GadgetStatusBoxTest {
    private static final Path DIR = Path.of("src/main/java/dev/restjack/draconicascension/gadget/client");

    private static String code(String file) throws IOException {
        return Files.readString(DIR.resolve(file)).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    @Test
    void aPageChangeLeavesTheStateInTheStatusBox() throws IOException {
        for (String file : new String[]{"PedestalView.java", "TabletView.java"}) {
            String code = code(file);
            // a tab or Settings click showed "Page: <name>" in the status box for 2 s, over the state
            assertFalse(code.contains("say(\"tab\""), file + ": a page change puts the page name in the status box again");
            assertTrue(code.contains("tab = t;"), file + ": the page tabs still change the page");
        }
    }
}
