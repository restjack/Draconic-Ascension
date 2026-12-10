package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #242 (and #259's Rift Tank items): screens that hard-coded dark-theme colours on panels and lists now take the
 * theme's: {@code ListColours}, {@code ScreenKit.panelHints}, {@code LocateButton.drawEye}. A source scan, so a hard-coded
 * colour does not come back.
 */
class LightThemeColoursTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    private static String src(String file) throws IOException {
        return Files.readString(SRC.resolve(file));
    }

    @Test
    void networkMonitorAndMap() throws IOException {
        String cat = src("catalyst/client/CatalystScreen.java");
        // the details box: the name and position in the list colours, not WHITE / GRAY made for the dark tooltip
        assertTrue(cat.contains("panel ? at.withColor(ListColours.dim()"), "details box position not in the list grey");
        assertFalse(cat.contains("Component.literal(name(n)).withStyle(ChatFormatting.WHITE)"), "details box name in WHITE");
        // the Info window's key hints in the panel grey
        assertTrue(cat.contains("ScreenKit.panelHints(CatalystBlock.USE_HINTS)"), "Info window hints in the tooltip grey");
        assertFalse(cat.contains("ScreenKit.hints(CatalystBlock.USE_HINTS)"), "Info window hints in the tooltip grey");
        // crystals in the graph and on the map: hollow in the box's own fill, never a fixed near-black
        assertFalse(cat.contains("0xFF15171A"), "Monitor graph crystal fill fixed near-black");
        assertFalse(src("catalyst/client/NetworkMapScreen.java").contains("0xFF15171A"), "Map crystal fill fixed near-black");
    }

    @Test
    void coreMonitorPylonEyeIsTinted() throws IOException {
        String mon = src("monitor/CoreMonitorGui.java");
        assertFalse(mon.contains("TEX.get(LocateButton.ICON_SMALL)"), "Pylons eye drawn untinted (white on the light button)");
        assertTrue(mon.contains("LocateButton.drawEye("), "Pylons eye not the shared one");
    }

    @Test
    void chargingPagePinsReadOnLight() throws IOException {
        String page = src("riftcharge/client/ChargePageScreen.java");
        assertFalse(page.contains("0xFFFFD77A"), "pinned frame fixed pale gold");
        assertFalse(page.contains("\"summary.pinned\", n).withStyle(ChatFormatting.GOLD)"), "N pinned in raw gold");
        // the light amber of the style guide (status colours: waiting on light) reads on the light list box
        assertTrue(ListColours.contrast(0xFFB06000, ListColours.LIGHT_BG) >= 3, "light amber too pale");
        assertTrue(src("riftcharge/client/RiftUi.java").contains("PIN_LIGHT = 0xFFB06000"), "pin colour on light is not the light amber");
    }

    @Test
    void riftTankFluidRowsAndInfo() throws IOException {
        String tank = src("tank/client/TankScreen.java");
        assertFalse(tank.contains("ry + 5, 0xFFFFFFFF, true)"), "fluid row words white with a shadow on the empty track");
        assertTrue(tank.contains("drawOnFill("), "fluid row words not split on the fill");
        assertFalse(tank.contains("withStyle(ChatFormatting.GOLD).append(\": \")"), "Info labels in raw gold");
    }

    @Test
    void panelHintsAreNotTheTooltipGrey() {
        assertNotEquals(0xAAAAAA, ListColours.dim(false) & 0xFFFFFF);
        assertNotEquals(0xAAAAAA, ListColours.dim(true) & 0xFFFFFF);
    }

    /**
     * #209: a Portal Tablet card that can open draws its cost and reason lines in the normal grey hint colour; only a card
     * that can't open takes the greyed text colour (about 2:1 on the light button), so usable cards don't look disabled.
     */
    @Test
    void tabletCardLinesUseTheHintGreyWhenTheCardCanOpen() throws IOException {
        String page = src("gadget/client/TabletPortalPage.java");
        assertTrue(page.contains("int grey = can ? ListColours.dim() : FlatButton.text(false);"), "card lines greyed on usable cards");
        // the light theme's hint grey on the light button fill (#EBEDF4) reads at 4.5:1 or more
        assertTrue(ListColours.contrast(ListColours.dim(false), 0xFFEBEDF4) >= 4.5);
    }

    /** #290: the Light Shape's "Redstone: Without signal" word in a gold that reads on the light button, not vanilla gold. */
    @Test
    void lightShapeModeWordReadsOnLight() throws IOException {
        String screen = src("deco/client/LightShapeScreen.java");
        assertTrue(screen.contains("Texts.trim(font, modeLine(mode), MODE_W - 23)"), "mode line drawn with LightMode.said() (plain gold)");
        int gold = ListColours.on(0xFFFFAA00, false);
        assertTrue(ListColours.contrast(gold, 0xFFEBEDF4) >= 4.5, "light-theme gold on the button fill");
        assertTrue(ListColours.contrast(gold, 0xFFFAFBFE) >= 4.5, "light-theme gold on the hovered button");
        assertEquals(0xFFFFAA00, ListColours.on(0xFFFFAA00, true), "dark theme keeps vanilla gold");
    }
}
