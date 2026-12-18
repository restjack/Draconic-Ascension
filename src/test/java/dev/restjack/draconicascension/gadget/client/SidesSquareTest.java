package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.SidesLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #564: the Compact Core and the Weave I/O and Tap show the shared square, and it fits their screens. */
class SidesSquareTest {
    @Test
    void theCoreViewFitsBesideTheNetList() {
        assertEquals(SidesLayout.INLINE, CompactCoreView.SQ);
        assertTrue(CompactCoreView.NET_X + CompactCoreView.SQ <= CompactCoreView.W - 5, "inside the window");
        assertTrue(16 + SidesLayout.drawingHeight(CompactCoreView.SQ, true) <= CompactCoreView.STATUS_Y, "legend above the status box");
    }

    @Test
    void theWeaveViewFitsBeforeItsList() throws java.io.IOException {
        // WeaveView is not on the test classpath: read its square from the source
        String src = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/dev/restjack/draconicascension/gadget/client/WeaveView.java"));
        assertTrue(src.contains("SQ = dev.restjack.draconicascension.ui.SidesLayout.INLINE"), "the Weave view uses the shared square");
        assertTrue(src.contains("VS = 126"), "the view's band");
        assertTrue(6 + SidesLayout.INLINE + 4 <= WeaveIoLayout.LIST_X, "a gap before the side list");
        assertTrue(SidesLayout.INLINE <= 126, "inside the view's band");
    }
}
