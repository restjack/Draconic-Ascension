package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Shared icons (#115, tab icons #94): one sprite per action and per tab type, so the same action shows the same icon
 * on every screen. The sprites are in one sheet, {@code textures/gui/ui/} (made by {@code tools/make_ui_icon_sheet.py}
 * from DA's own art), except Info, which is Brandon's Core's "i". Names and the table: STYLE-GUIDE section 2 and
 * {@code docs/ui/ICONS.md}.
 * <p>
 * A screen names an icon only through this enum ({@link #sprite()}, or {@link Client#material} on Brandon's Core
 * screens); {@code UiIconsTest} fails when a screen names one of the {@link #replaces() old sprites} or a
 * {@code ui/} sprite itself. On / off is drawn the same way everywhere by {@link Client#toggleLook} (green fill when
 * on; dimmed with a red corner when off), so a toggle needs one sprite, not two. The old sprite files stay (owner
 * rule 4).
 */
public enum UiIcons {
    // ------------------------------------------------------------------ actions
    /** Info side button: Brandon's Core's "i" (owner checked the side column, #86). */
    INFO(Kind.ACTION, "bc:info_panel"),
    /** Open the guide book (the Info page's Guide button). */
    GUIDE(Kind.ACTION, "ui/guide", "rift/help"),
    /** Settings: the Rift Vault's gear (side button, Settings pages and tabs). */
    SETTINGS(Kind.ACTION, "ui/settings", "rift_vault/icon_settings", "gadget/settings"),
    PERMISSIONS(Kind.ACTION, "ui/permissions", "rift/key"),
    LOCK(Kind.ACTION, "ui/lock", "ward_crystal/lock"),
    /** A button that opens a redstone page or picker (the mode buttons use {@link RedstoneControl}'s icons). */
    REDSTONE(Kind.ACTION, "ui/redstone", "gadget/redstone"),
    REDSTONE_PULSE(Kind.ACTION, "ui/redstone_pulse"),
    /**
     * #482: the Control's icon per mode (power sign, lit torch, unlit torch, crossed power sign). #488: the owner's pick,
     * so the mode rows use them too and they replace the first set ({@code ui/redstone_always}, {@code _high},
     * {@code _low}, {@code _never}: red dot, sun, crossed red torch, grey disc; the files stay, owner rule 4).
     */
    CONTROL_ON(Kind.ACTION, "ui/control_on", "ui/redstone_always", "field_crystal/red_0", "ward_crystal/red_0"),
    CONTROL_WITH(Kind.ACTION, "ui/control_with", "ui/redstone_high", "field_crystal/red_1", "ward_crystal/red_1"),
    CONTROL_WITHOUT(Kind.ACTION, "ui/control_without", "ui/redstone_low", "field_crystal/red_2", "ward_crystal/red_2"),
    CONTROL_OFF(Kind.ACTION, "ui/control_off", "ui/redstone_never"),
    /** Opens or steps a redstone output ({@code catalyst/red_0..2} stay the Network Monitor's own output-mode icons). */
    REDSTONE_OUTPUT(Kind.ACTION, "ui/redstone_output", "rift/alarm_redstone"),
    LOCATE(Kind.ACTION, "ui/locate", "gadget/locate", "ward_crystal/locate", "rift_charge/locate", "rift_charge/highlight", "rift_vault/icon_ping"),
    /** Locate in a list row (8 px). */
    LOCATE_SMALL(Kind.ACTION, "ui/locate_small", "field_crystal/locate_small"),
    POWER(Kind.ACTION, "ui/power", "gadget/power"),
    AUTO(Kind.ACTION, "ui/auto"),
    PAUSE(Kind.ACTION, "ui/pause", "rift_charge/pause"),
    PUSH(Kind.ACTION, "ui/push", "gadget/push", "rift/face_push"),
    PULL(Kind.ACTION, "ui/pull", "rift/face_pull"),
    COPY(Kind.ACTION, "ui/copy", "ward_crystal/copy", "rift_vault/icon_copy"),
    PASTE(Kind.ACTION, "ui/paste", "ward_crystal/paste", "rift_vault/icon_paste"),
    RESET(Kind.ACTION, "ui/reset", "rift_charge/reset", "ward_crystal/reset_all", "rift_vault/icon_reset"),
    /** Looks only: the beams of a Rift or Solar Crystal ({@code rift/meter_flow} stays the Rift meter's own icon). */
    BEAMS(Kind.ACTION, "ui/beams"),
    /** 3D sides view: zoom so the block and its neighbours fit; follow the pointed row. */
    FIT(Kind.ACTION, "ui/fit"),
    FOLLOW(Kind.ACTION, "ui/follow"),
    OVERLAY(Kind.ACTION, "ui/overlay", "catalyst/overlay"),
    /** Show area (looks only, in Settings). */
    AREA(Kind.ACTION, "ui/area", "gadget/area", "field_crystal/area"),
    STACK(Kind.ACTION, "ui/stack"),
    SIDES(Kind.ACTION, "ui/sides"),
    SIDE_OFF(Kind.ACTION, "ui/side_off", "gadget/side_off", "rift/face_off"),
    SIDE_IN(Kind.ACTION, "ui/side_in", "gadget/side_in"),
    SIDE_OUT(Kind.ACTION, "ui/side_out", "gadget/side_out"),
    SIDE_BOTH(Kind.ACTION, "ui/side_both"),
    MINUS(Kind.ACTION, "ui/minus", "rift/minus"),
    PLUS(Kind.ACTION, "ui/plus", "rift/plus"),
    ADD(Kind.ACTION, "ui/add", "gadget/add"),
    CLEAR(Kind.ACTION, "ui/clear", "gadget/clear", "ward_crystal/clear"),
    INVERT(Kind.ACTION, "ui/invert", "gadget/invert"),
    SEARCH(Kind.ACTION, "ui/search", "rift_vault/icon_search"),
    SORT(Kind.ACTION, "ui/sort", "rift_vault/icon_sort"),
    PIN(Kind.ACTION, "ui/pin", "rift_charge/pin"),
    UNPIN(Kind.ACTION, "ui/unpin", "rift_charge/unpin"),
    FAV(Kind.ACTION, "ui/fav", "gadget/fav"),
    BACK(Kind.ACTION, "ui/back", "gadget/back"),
    PREV(Kind.ACTION, "ui/prev", "rift_charge/prev"),
    NEXT(Kind.ACTION, "ui/next", "rift_charge/next"),
    REFRESH(Kind.ACTION, "ui/refresh", "gadget/sync"),
    /** Pick a Rift channel (a block that uses a channel); {@link #NO_CHANNEL} while it has none. */
    CHANNEL(Kind.ACTION, "ui/channel", "rift_charge/channel"),
    NO_CHANNEL(Kind.ACTION, "ui/no_channel", "rift_charge/no_channel"),
    NEW(Kind.ACTION, "ui/new", "rift/ch_new"),
    RENAME(Kind.ACTION, "ui/rename", "rift/ch_rename"),
    DELETE(Kind.ACTION, "ui/delete", "rift/ch_delete"),
    LEAVE(Kind.ACTION, "ui/leave", "rift/ch_leave"),
    COLOUR(Kind.ACTION, "ui/colour", "rift/ch_colour"),
    /** Chat waypoint (part of Locate, #91); the Ward's JourneyMap option keeps its own {@code ward_crystal/jm}. */
    WAYPOINT(Kind.ACTION, "ui/waypoint"),
    XP(Kind.ACTION, "ui/xp", "gadget/take_xp"),
    XP_LEVEL(Kind.ACTION, "ui/xp_level", "gadget/take_level"),
    /** A chart over time (Rift network, Pedestal power, Ward). */
    GRAPH(Kind.ACTION, "ui/graph", "rift/graph"),
    SCOPE_PERSONAL(Kind.ACTION, "ui/scope_personal", "rift/vis_private", "rift_charge/accept_0", "ward_crystal/share_0"),
    SCOPE_TEAM(Kind.ACTION, "ui/scope_team", "rift/vis_team", "rift_charge/accept_1", "ward_crystal/share_1"),
    SCOPE_PUBLIC(Kind.ACTION, "ui/scope_public", "rift/vis_public", "rift_charge/accept_2"),
    SLOT_BATTERY(Kind.ACTION, "ui/slot_battery"),
    SLOT_UPGRADE(Kind.ACTION, "ui/slot_upgrade"),
    /** Celestial Manipulator weather and time actions (#174, DA's own art in place of Draconic Evolution's icons). */
    WEATHER_CLEAR(Kind.ACTION, "ui/weather_clear"),
    WEATHER_RAIN(Kind.ACTION, "ui/weather_rain"),
    WEATHER_STORM(Kind.ACTION, "ui/weather_storm"),
    TIME_SUNRISE(Kind.ACTION, "ui/time_sunrise"),
    TIME_NOON(Kind.ACTION, "ui/time_noon"),
    TIME_SUNSET(Kind.ACTION, "ui/time_sunset"),
    TIME_MOONRISE(Kind.ACTION, "ui/time_moonrise"),
    TIME_MIDNIGHT(Kind.ACTION, "ui/time_midnight"),
    TIME_MOONSET(Kind.ACTION, "ui/time_moonset"),
    SKIP_DAYS(Kind.ACTION, "ui/skip_days"),

    // ------------------------------------------------------------------ tab types (#94)
    TAB_POWER(Kind.TAB, "ui/tab_power", "ward_crystal/tab_power"),
    TAB_CHANNEL(Kind.TAB, "ui/tab_channel", "rift/tab_channel"),
    /** The Rift Crystal's Flow page (rate, priority); it had the Sides art, which the Sides button now uses. */
    TAB_FLOW(Kind.TAB, "ui/tab_flow", "rift/tab_sides"),
    TAB_NETWORK(Kind.TAB, "ui/tab_network", "rift/tab_network", "catalyst/graph"),
    TAB_MACHINES(Kind.TAB, "ui/tab_machines", "catalyst/machines"),
    TAB_ALERTS(Kind.TAB, "ui/tab_alerts", "catalyst/alerts"),
    TAB_STATS(Kind.TAB, "ui/tab_stats", "ward_crystal/tab_stats"),
    TAB_MAP(Kind.TAB, "ui/tab_map", "ward_crystal/tab_map"),
    TAB_RULES(Kind.TAB, "ui/tab_rules", "ward_crystal/tab_rules"),
    TAB_POINTS(Kind.TAB, "ui/tab_points", "gadget/points"),
    TAB_PORTALS(Kind.TAB, "ui/tab_portals", "gadget/portals");

    /** An action button or a tab type. Tabs use {@link #nameKey()} as their tooltip's first line (#94). */
    public enum Kind { ACTION, TAB }

    /** House toggle look (STYLE-GUIDE "Toggles"): green fill behind the icon when on. */
    public static final int ON_FILL = 0xB040C040;
    /** The same green, lighter, for a worded button whose word lies under the fill. */
    public static final int ON_FILL_WORD = 0x7040C040;
    /** Off: the icon dimmed by this over it ... */
    public static final int OFF_DIM = 0x90202020;
    /** ... plus a red corner of {@link #CORNER} px, bottom right. */
    public static final int OFF_CORNER = 0xFFD03030, CORNER = 4;
    /** Prefix of Brandon's Core sprites ({@link #INFO}). */
    public static final String BC = "bc:";

    private final Kind kind;
    private final String sprite;
    private final List<String> replaces;

    UiIcons(Kind kind, String sprite, String... replaces) {
        this.kind = kind;
        this.sprite = sprite;
        this.replaces = List.of(replaces);
    }

    public Kind kind() {
        return kind;
    }

    /** The sprite: a path under {@code textures/gui/} ("ui/copy"), or {@code bc:<name>} for Brandon's Core's. */
    public String sprite() {
        return sprite;
    }

    /** Older per-block sprites this icon replaces on screens (their files stay, owner rule 4). */
    public List<String> replaces() {
        return replaces;
    }

    /** The shared name: lang {@code ui.draconicascension.icon.<name>} (a tab's tooltip title, #94). */
    public String nameKey() {
        return "ui.draconicascension.icon." + name().toLowerCase(Locale.ROOT);
    }

    /** Scope icon by the 0 / 1 / 2 order of Personal / Team / Public. */
    public static UiIcons scope(int i) {
        return switch (Math.floorMod(i, 3)) {
            case 0 -> SCOPE_PERSONAL;
            case 1 -> SCOPE_TEAM;
            default -> SCOPE_PUBLIC;
        };
    }

    /** The Celestial Manipulator's action icons, in the order of {@code CelestialLogic.KEYS} (#174). */
    private static final List<UiIcons> CELESTIAL = List.of(WEATHER_CLEAR, WEATHER_RAIN, WEATHER_STORM, TIME_SUNRISE, TIME_NOON,
            TIME_SUNSET, TIME_MOONRISE, TIME_MIDNIGHT, TIME_MOONSET, SKIP_DAYS);

    /** Celestial Manipulator action icon by its action number (clear, rain, storm, sunrise ... skip days), #174. */
    public static UiIcons celestial(int action) {
        return CELESTIAL.get(Math.floorMod(action, CELESTIAL.size()));
    }

    /** How many Celestial Manipulator action icons there are (one per action). */
    public static int celestialCount() {
        return CELESTIAL.size();
    }

    /** Client side: the sprite from the GUI atlas, and the house on / off look. Brandon's Core screens only. */
    public static final class Client {
        private Client() {}

        /** The icon's sprite in DA's GUI atlas (or Brandon's Core's for {@code bc:} icons). */
        public static Material material(UiIcons icon) {
            return material(icon.sprite);
        }

        /** A sprite by path: a shared icon's {@link #sprite()} or a block's own sprite under {@code textures/gui/}. */
        public static Material material(String sprite) {
            return sprite.startsWith(BC) ? BCGuiTextures.get(sprite.substring(BC.length()))
                    : FieldCrystalClient.TEX.get(sprite);
        }

        /** Supplier form for {@code GuiTexture}. */
        public static Supplier<Material> getter(UiIcons icon) {
            return () -> material(icon);
        }

        /**
         * The house toggle around a button's content: green fill under it when on; a dim cover and the red corner
         * over it when off. {@code content} adds the icon (or a short word) between the two layers.
         */
        public static void toggleLook(GuiElement<?> b, Supplier<Boolean> on,
                                      Runnable content) {
            inset(new GuiRectangle(b).fill(ON_FILL).setEnabled(on), b);
            content.run();
            offLook(b, () -> !on.get());
        }

        /** Only the "off" layers (dim cover and red corner) while {@code off} holds; for a button whose fill is its own. */
        public static void offLook(GuiElement<?> b, Supplier<Boolean> off) {
            inset(new GuiRectangle(b).fill(OFF_DIM).setEnabled(off), b);
            corner(b, off);
        }

        /**
         * The look for a worded button (its word is drawn before these layers): the lighter green when on, the red
         * corner when off, no dim (the word stays readable).
         */
        public static void wordLook(GuiElement<?> b, Supplier<Boolean> on) {
            inset(new GuiRectangle(b).fill(ON_FILL_WORD).setEnabled(on), b);
            corner(b, () -> !on.get());
        }

        /** Only the red corner, while {@code off} holds. */
        public static void corner(GuiElement<?> b, Supplier<Boolean> off) {
            new GuiRectangle(b).fill(OFF_CORNER).setEnabled(off)
                    .constrain(RIGHT, relative(b.get(RIGHT), -1))
                    .constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                    .constrain(WIDTH, literal(CORNER))
                    .constrain(HEIGHT, literal(CORNER));
        }

        /** The same look for hand-drawn buttons: call before the icon with {@code before = true}, after it with false. */
        public static void paint(GuiRender r, double x, double y, double w, double h, boolean on, boolean before) {
            if (before) {
                if (on) r.rect(x + 1, y + 1, w - 2, h - 2, ON_FILL);
            } else if (!on) {
                r.rect(x + 1, y + 1, w - 2, h - 2, OFF_DIM);
                r.rect(x + w - 1 - CORNER, y + h - 1 - CORNER, CORNER, CORNER, OFF_CORNER);
            }
        }

        private static void inset(GuiRectangle r, GuiElement<?> b) {
            r.constrain(LEFT, relative(b.get(LEFT), 1))
                    .constrain(TOP, relative(b.get(TOP), 1))
                    .constrain(RIGHT, relative(b.get(RIGHT), -1))
                    .constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        }
    }
}
