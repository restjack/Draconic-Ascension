package dev.restjack.draconicascension.gadget.client;

/**
 * #324: Weave I/O screen places as plain numbers, so {@code WeaveIoTextFitTest} checks the texts drawn there in both fonts.
 * <ul>
 *     <li>The tab row: the tabs fill it from {@link #TABS_X} to {@link #TAB_GAP} before Links, each as wide as its label
 *     ({@code ui.TabWidths}); they were 51 and 64 px and cut "Items 1 on" and "Redstone 1 on".</li>
 *     <li>The side list: a side that can't take the open tab's type says why from {@link #LIST_STRIP_X}, in
 *     {@link #cantRoom} px.</li>
 *     <li>The direction rows under the list, left to right: "In" / "Out", the colour chip, Filter, Speed, More, then the
 *     rate ("32 items/10 ticks"). The rate used to start at 212 with 84 px and was cut in the pixel font; the chip and
 *     buttons now sit 2 px closer (they keep their widths), so the rate starts at {@link #RATE} and runs to the window's
 *     6 px margin. The Energy tab has no Filter: its Speed, More and rate move one Filter slot left ({@link #x}).</li>
 *     <li>#327: Speed (54 px) cut "Quarter", so its button shows the speed as a share of the tier's amount ("Max", "1/2",
 *     "1/4", "1/16"; the list and tooltip keep the names). More is 3 px wider for "More •" (the dot says something in it
 *     is changed), taken from the Filter, which needs no more than "Allow 9".</li>
 *     <li>#328: the rate's place on items and fluids (86 px) also shows the warnings, in short words ("Vault blocks it",
 *     "Nothing to pair"), and on Redstone the Out line; the tooltips say the rest.</li>
 * </ul>
 */
final class WeaveIoLayout {
    private WeaveIoLayout() {}

    /**
     * #491: the side column shows the Control tab (#487) for an I/O and a Tap (both send {@code "io": true}), never for a
     * Relay. Read from the screen's own state ({@code WeaveTile.screenState}), not the client world, so the screen export
     * shows it too; false before the first reply.
     */
    static boolean hasControl(@org.jetbrains.annotations.Nullable com.google.gson.JsonObject state) {
        return state != null && state.has("io") && state.get("io").getAsBoolean();
    }

    /** The window's width. */
    static final int W = 300;
    /** The Links button's width; the tabs' row: its left edge, the gap between tabs and its width. */
    static final int LINKS_W = 64, TABS_X = 6, TAB_GAP = 2, TABS_W = W - 6 - LINKS_W - TAB_GAP - TABS_X;
    /** The side list's left edge and width, and where a row's mode strip (or its "why" line) starts in it. */
    static final int LIST_X = 118, LIST_W = W - 6 - LIST_X, LIST_STRIP_X = 64;

    /** The room for a can't-take row's "why" line ("Grass Block · no items"). */
    static int cantRoom() {
        return LIST_W - LIST_STRIP_X - 2;
    }

    /** The direction label ("In" / "Out" after a 10 px arrow), then the colour chip. */
    static final int DIR_X = 8, DIR_TEXT = 10;
    static final int CHIP = 36;
    /** Filter (on Redstone: Normal / Inverted), Speed (on Redstone: the power level), More, the rate. */
    static final int FILTER = 50, FILTER_W = 50, SPEED = 102, SPEED_W = 54, MORE = 158, MORE_W = 47, RATE = 208;
    /** The space a Filter takes in the row (its width and the gap after it). */
    static final int FILTER_SLOT = SPEED - FILTER;
    /**
     * #327: what a button needs besides its label, as {@code ui.FlatButton} draws it: 3 px a side, plus the glyph in
     * front (10 px with its gap; Filter, More), plus on Speed (a menu) the caret after the label (9 px).
     */
    static final int PAD = 6, GLYPH_PAD = PAD + 10, MENU_PAD = GLYPH_PAD + 9;
    /** #352: a menu button with no glyph (Settings, Designs): the caret alone after the label. */
    static final int CARET_PAD = PAD + 9;
    /**
     * #352: the Settings window's Design buttons. The row is the window's body ({@code GadgetView.SETTINGS_W} less 10;
     * {@code WeaveIoTextFitTest} checks they match): Copy and Paste ({@link #DESIGN_BW} each, 2 px gaps), then Keep
     * colours to the row's end; under them the Designs menu, as wide as Copy and Paste.
     */
    static final int SETTINGS_ROW_W = 170, DESIGN_BW = 40, KEEP_W = SETTINGS_ROW_W - 2 * (DESIGN_BW + 2), SAVED_W = 2 * DESIGN_BW + 2;

    /** A part's left edge ({@link #SPEED}, {@link #MORE} or {@link #RATE}) on the Energy tab ({@code energy}) or the others. */
    static int x(int part, boolean energy) {
        return energy ? part - FILTER_SLOT : part;
    }

    /** The rate's width: to the window's 6 px margin. */
    static int rateW(boolean energy) {
        return W - 6 - x(RATE, energy);
    }
}
