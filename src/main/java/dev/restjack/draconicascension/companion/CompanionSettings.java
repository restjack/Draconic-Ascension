package dev.restjack.draconicascension.companion;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * #671: a Crystal Companion's own settings, changed on its screen (sneak and right-click it). Kept on the creature and
 * on its item, core and seed like the rest of {@link CompanionData}, so they stay through pick-up, death, regrowth and
 * tier upgrades. Saved as a small map of key to text ({@link #CODEC}); every value is checked and kept in range when it
 * is set or loaded ({@link #with}), so a bad save or a bad packet never gives a value the screen could not.
 * <p>
 * Plain Java (the codec aside), so the rules are unit-tested ({@code CompanionSettingsTest}). Immutable: {@link #with}
 * returns a changed copy.
 */
public final class CompanionSettings {
    // ---- keys (the save map and the screen's packets) ----
    public static final String STAY = "stay", DEFEND = "defend", ASSIST = "assist", HOSTILES = "hostiles", RETREAT = "retreat",
            GUARD_RADIUS = "guard_r", WORK_RADIUS = "work_r", AREA = "area", CROPS_OFF = "crops_off", REPLANT = "replant",
            BONEMEAL = "meal", FILTER_MODE = "filter_mode", FILTER = "filter", XP = "xp", TELEPORT = "tp", TELEPORT_FROM = "tp_from",
            HURT = "hurt", RGB = "rgb", RAINBOW = "rainbow", GLOW = "glow", COLLAR = "collar", NAME_TAG = "tag", SOUND = "sound";

    /** Every key, in the screen's order. */
    public static final List<String> KEYS = List.of(STAY, DEFEND, ASSIST, HOSTILES, RETREAT, GUARD_RADIUS, WORK_RADIUS, AREA,
            CROPS_OFF, REPLANT, BONEMEAL, FILTER_MODE, FILTER, XP, TELEPORT, TELEPORT_FROM, HURT, RGB, RAINBOW, GLOW, COLLAR,
            NAME_TAG, SOUND);

    // ---- ranges ----
    /** Follow: it stays within this many blocks of its owner (the vanilla wolf: 2). */
    public static final int STAY_MIN = 2, STAY_MAX = 8, STAY_DEFAULT = 2;
    /** Follow and Fighter start walking to the owner this many blocks past {@link #stay}: 2 + 8 = 10, the old start. */
    public static final int FOLLOW_GAP = 8;
    /** A radius set on the screen: 0 means the server's own (the default); else at least this. */
    public static final int RADIUS_MIN = 2, RADIUS_MAX = 64;
    /** Teleport to the owner from this many blocks (vanilla: 12). */
    public static final int TELEPORT_MIN = 8, TELEPORT_MAX = 32, TELEPORT_DEFAULT = 12;
    /** Retreat at low health: below this share of max health a Fighter or guard stops fighting. */
    public static final float RETREAT_AT = 0.3F;
    /** Most crops left out, and most entries of the Collector's item filter. */
    public static final int CROPS_MAX = 32, FILTER_MAX = 18;
    /** An id in a list ("minecraft:wheat") is at most this long. */
    public static final int ID_MAX = 96;
    /** The item filter: off (collects everything), allow (only the listed items), deny (everything but them). */
    public static final int FILTER_OFF = 0, FILTER_ALLOW = 1, FILTER_DENY = 2;
    /** Glow steps: off, 50%, 100% (the default). */
    public static final float[] GLOWS = {0F, 0.5F, 1F};
    /** Sound volume steps: off, 20%, 50%, 100% (the default). */
    public static final float[] SOUNDS = {0F, 0.2F, 0.5F, 1F};
    /** No colour of its own picked ({@link #rgb}). */
    public static final int NO_RGB = -1;

    /** Who may hurt it (mobs always can). "Anyone" never goes past the server's own PvP setting. */
    public enum HurtBy {
        /** No player. */
        NOBODY("nobody"),
        /** Other players (when the server allows PvP), never its owner. */
        NOT_OWNER("not_owner"),
        /** Its owner, and other players when the server allows PvP (the default: as before #671). */
        ANYONE("anyone");

        public final String id;

        HurtBy(String id) {
            this.id = id;
        }

        public static HurtBy fromId(String id) {
            for (HurtBy h : values()) if (h.id.equals(id)) return h;
            return null;
        }
    }

    private final int stay, guardRadius, workRadius, filterMode, teleportFrom, rgb, glow, sound;
    private final boolean defend, assist, hostiles, retreat, area, replant, bonemeal, xp, teleport, rainbow, collar, nameTag;
    private final HurtBy hurt;
    private final List<String> cropsOff, filter;

    private CompanionSettings(int stay, boolean defend, boolean assist, boolean hostiles, boolean retreat, int guardRadius,
                              int workRadius, boolean area, List<String> cropsOff, boolean replant, boolean bonemeal, int filterMode,
                              List<String> filter, boolean xp, boolean teleport, int teleportFrom, HurtBy hurt, int rgb,
                              boolean rainbow, int glow, boolean collar, boolean nameTag, int sound) {
        this.stay = stay;
        this.defend = defend;
        this.assist = assist;
        this.hostiles = hostiles;
        this.retreat = retreat;
        this.guardRadius = guardRadius;
        this.workRadius = workRadius;
        this.area = area;
        this.cropsOff = List.copyOf(cropsOff);
        this.replant = replant;
        this.bonemeal = bonemeal;
        this.filterMode = filterMode;
        this.filter = List.copyOf(filter);
        this.xp = xp;
        this.teleport = teleport;
        this.teleportFrom = teleportFrom;
        this.hurt = hurt;
        this.rgb = rgb;
        this.rainbow = rainbow;
        this.glow = glow;
        this.collar = collar;
        this.nameTag = nameTag;
        this.sound = sound;
    }

    /**
     * The settings of a companion that never had any (a new one, or one from before #671): it acts as it did before.
     * Follow stays 2 blocks away, a Fighter defends its owner and attacks what they attack, the radii are the server's,
     * Farmers replant and use bone meal, Collectors take every item and XP, it teleports from 12 blocks, players can hurt
     * it as before, the tier's own colour, full glow, the collar, the name tag and full sound.
     */
    public static final CompanionSettings DEFAULT = new CompanionSettings(STAY_DEFAULT, true, true, false, false, 0, 0, false,
            List.of(), true, true, FILTER_OFF, List.of(), true, true, TELEPORT_DEFAULT, HurtBy.ANYONE, NO_RGB, false, 2, true, true, 3);

    // ---- getters ----

    public int stay() { return stay; }
    public boolean defend() { return defend; }
    public boolean assist() { return assist; }
    public boolean hostiles() { return hostiles; }
    public boolean retreat() { return retreat; }
    /** The guard radius picked on the screen, 0 for the server's own. */
    public int guardRadius() { return guardRadius; }
    /** The work radius picked on the screen, 0 for the server's own (with the tier's bonus). */
    public int workRadius() { return workRadius; }
    public boolean area() { return area; }
    public List<String> cropsOff() { return cropsOff; }
    public boolean replant() { return replant; }
    public boolean bonemeal() { return bonemeal; }
    public int filterMode() { return filterMode; }
    public List<String> filter() { return filter; }
    public boolean xp() { return xp; }
    public boolean teleport() { return teleport; }
    public int teleportFrom() { return teleportFrom; }
    public HurtBy hurt() { return hurt; }
    /** Its own crystal colour (RGB) picked on the screen, or {@link #NO_RGB}. */
    public int rgb() { return rgb; }
    public boolean rainbow() { return rainbow; }
    /** The glow step, an index into {@link #GLOWS}. */
    public int glow() { return glow; }
    public boolean collar() { return collar; }
    public boolean nameTag() { return nameTag; }
    /** The sound step, an index into {@link #SOUNDS}. */
    public int sound() { return sound; }

    // ---- the rules ----

    /** Follow and Fighter start walking to the owner from this many blocks... */
    public float followStart() {
        return stay + FOLLOW_GAP;
    }

    /** ...and stop this close. */
    public float followStop() {
        return stay;
    }

    /** True when a companion {@code distSqr} (squared blocks) from its owner teleports to them. */
    public boolean teleportsAt(double distSqr) {
        return teleport && distSqr >= (double) teleportFrom * teleportFrom;
    }

    /** The guard radius in use: the server's {@code serverMax}, or the picked one, never above the server's. */
    public int guardRadius(int serverMax) {
        return radius(guardRadius, serverMax);
    }

    /** The work radius in use: {@code max} (the server's with the tier's bonus), or the picked one, never above it. */
    public int workRadius(int max) {
        return radius(workRadius, max);
    }

    /** A picked radius ({@code picked}, 0 for none) kept at or under the server's {@code max}. */
    public static int radius(int picked, int max) {
        if (picked <= 0) return max;
        return Math.max(Math.min(RADIUS_MIN, max), Math.min(picked, max));
    }

    /** True when a Fighter or guard at {@code health} of {@code max} retreats: the option is on and its health is low. */
    public boolean retreats(float health, float max) {
        return retreat && max > 0 && health / max < RETREAT_AT;
    }

    /** True when a Collector takes the item {@code id} by its filter. */
    public boolean allowsItem(String id) {
        return switch (filterMode) {
            case FILTER_ALLOW -> filter.contains(id);
            case FILTER_DENY -> !filter.contains(id);
            default -> true;
        };
    }

    /** True when a Farmer works the crop block {@code id} (none is left out by default). */
    public boolean worksCrop(String id) {
        return !cropsOff.contains(id);
    }

    /** The sound volume factor, 0 to 1. */
    public float volume() {
        return SOUNDS[sound];
    }

    /** The glow factor, 0 to 1. */
    public float glowFactor() {
        return GLOWS[glow];
    }

    /**
     * True when a player may hurt it: {@code owner} is its owner, {@code pvp} the server's PvP setting. Nobody: never;
     * Not me: other players, with PvP on; Anyone: its owner, and other players with PvP on.
     */
    public static boolean mayHurt(HurtBy who, boolean owner, boolean pvp) {
        return switch (who) {
            case NOBODY -> false;
            case NOT_OWNER -> !owner && pvp;
            case ANYONE -> owner || pvp;
        };
    }

    // ---- the look, packed for the renderer (one synced int) ----

    /** The look bits: glow step (2 bits), collar, name tag, show area, rainbow, sound step (2 bits). */
    public int lookBits() {
        return glow | (collar ? 4 : 0) | (nameTag ? 8 : 0) | (area ? 16 : 0) | (rainbow ? 32 : 0) | (sound << 6);
    }

    /** The default settings' look bits (the synced value of a new creature). */
    public static final int DEFAULT_LOOK = DEFAULT.lookBits();

    public static float glowOf(int bits) {
        return GLOWS[Math.min(GLOWS.length - 1, bits & 3)];
    }

    public static boolean collarOf(int bits) {
        return (bits & 4) != 0;
    }

    public static boolean nameTagOf(int bits) {
        return (bits & 8) != 0;
    }

    public static boolean areaOf(int bits) {
        return (bits & 16) != 0;
    }

    public static boolean rainbowOf(int bits) {
        return (bits & 32) != 0;
    }

    public static float volumeOf(int bits) {
        return SOUNDS[(bits >> 6) & 3];
    }

    /** The rainbow colour (RGB) at {@code ticks}: the hue goes round about every 9 seconds. */
    public static int rainbowAt(float ticks) {
        float h = (ticks / 180F) % 1F;
        return hsv(h < 0 ? h + 1 : h, 0.8F, 1F);
    }

    /** An RGB colour from hue, saturation and value, each 0 to 1. */
    public static int hsv(float h, float s, float v) {
        float hh = (h % 1F + 1F) % 1F * 6F;
        int i = (int) Math.floor(hh);
        float f = hh - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    // ---- changing ----

    /**
     * A copy with {@code key} set to {@code value} (text, as the save and the screen send it), kept in range. An
     * unknown key or a value that can't be read changes nothing. Numbers are clamped; a list is cut to its most entries,
     * with bad and repeated ids dropped.
     */
    public CompanionSettings with(String key, String value) {
        if (key == null || value == null) return this;
        Builder b = new Builder(this);
        switch (key) {
            case STAY -> b.stay = clampInt(value, STAY_MIN, STAY_MAX, b.stay);
            case DEFEND -> b.defend = bool(value, b.defend);
            case ASSIST -> b.assist = bool(value, b.assist);
            case HOSTILES -> b.hostiles = bool(value, b.hostiles);
            case RETREAT -> b.retreat = bool(value, b.retreat);
            case GUARD_RADIUS -> b.guardRadius = radiusValue(value, b.guardRadius);
            case WORK_RADIUS -> b.workRadius = radiusValue(value, b.workRadius);
            case AREA -> b.area = bool(value, b.area);
            case CROPS_OFF -> b.cropsOff = ids(value, CROPS_MAX);
            case REPLANT -> b.replant = bool(value, b.replant);
            case BONEMEAL -> b.bonemeal = bool(value, b.bonemeal);
            case FILTER_MODE -> b.filterMode = clampInt(value, FILTER_OFF, FILTER_DENY, b.filterMode);
            case FILTER -> b.filter = ids(value, FILTER_MAX);
            case XP -> b.xp = bool(value, b.xp);
            case TELEPORT -> b.teleport = bool(value, b.teleport);
            case TELEPORT_FROM -> b.teleportFrom = clampInt(value, TELEPORT_MIN, TELEPORT_MAX, b.teleportFrom);
            case HURT -> {
                HurtBy h = HurtBy.fromId(value);
                if (h != null) b.hurt = h;
            }
            case RGB -> b.rgb = rgbValue(value, b.rgb);
            case RAINBOW -> b.rainbow = bool(value, b.rainbow);
            case GLOW -> b.glow = clampInt(value, 0, GLOWS.length - 1, b.glow);
            case COLLAR -> b.collar = bool(value, b.collar);
            case NAME_TAG -> b.nameTag = bool(value, b.nameTag);
            case SOUND -> b.sound = clampInt(value, 0, SOUNDS.length - 1, b.sound);
            default -> { }
        }
        return b.build();
    }

    /** A copy with the crystal colour picked: {@code rgb} (or {@link #NO_RGB}) and the rainbow off or on. */
    public CompanionSettings withColour(int rgb, boolean rainbow) {
        Builder b = new Builder(this);
        b.rgb = rgb < 0 ? NO_RGB : rgb & 0xFFFFFF;
        b.rainbow = rainbow;
        return b.build();
    }

    /** A copy with the list {@code key} ({@link #CROPS_OFF} or {@link #FILTER}) holding {@code ids}. */
    public CompanionSettings withList(String key, List<String> ids) {
        return with(key, String.join(",", ids));
    }

    /** {@code list} with {@code id} added when it is missing, or taken out when it is there. */
    public static List<String> toggled(List<String> list, String id) {
        List<String> out = new ArrayList<>(list);
        if (!out.remove(id)) out.add(id);
        return out;
    }

    /** Every value as text, by key (the save, the screen's state and copy / paste). */
    public Map<String, String> values() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(STAY, Integer.toString(stay));
        m.put(DEFEND, Boolean.toString(defend));
        m.put(ASSIST, Boolean.toString(assist));
        m.put(HOSTILES, Boolean.toString(hostiles));
        m.put(RETREAT, Boolean.toString(retreat));
        m.put(GUARD_RADIUS, Integer.toString(guardRadius));
        m.put(WORK_RADIUS, Integer.toString(workRadius));
        m.put(AREA, Boolean.toString(area));
        m.put(CROPS_OFF, String.join(",", cropsOff));
        m.put(REPLANT, Boolean.toString(replant));
        m.put(BONEMEAL, Boolean.toString(bonemeal));
        m.put(FILTER_MODE, Integer.toString(filterMode));
        m.put(FILTER, String.join(",", filter));
        m.put(XP, Boolean.toString(xp));
        m.put(TELEPORT, Boolean.toString(teleport));
        m.put(TELEPORT_FROM, Integer.toString(teleportFrom));
        m.put(HURT, hurt.id);
        m.put(RGB, Integer.toString(rgb));
        m.put(RAINBOW, Boolean.toString(rainbow));
        m.put(GLOW, Integer.toString(glow));
        m.put(COLLAR, Boolean.toString(collar));
        m.put(NAME_TAG, Boolean.toString(nameTag));
        m.put(SOUND, Integer.toString(sound));
        return m;
    }

    /** Only the values that differ from {@link #DEFAULT} (what is saved, so an untouched companion saves nothing). */
    public Map<String, String> save() {
        Map<String, String> all = values(), def = DEFAULT.values(), out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : all.entrySet())
            if (!e.getValue().equals(def.get(e.getKey()))) out.put(e.getKey(), e.getValue());
        return out;
    }

    /** Settings from a save or a paste: the defaults with each known key applied ({@link #with}, so kept in range). */
    public static CompanionSettings load(Map<String, String> values) {
        CompanionSettings s = DEFAULT;
        if (values == null) return s;
        for (String k : KEYS)
            if (values.containsKey(k)) s = s.with(k, values.get(k));
        return s;
    }

    /**
     * Saved as a map of key to text; missing keys read as the default, unknown ones are left out. In a class of its own
     * so the rules above load without the game's codec library (the unit tests).
     */
    public static final class Saved {
        private Saved() {}

        public static final Codec<CompanionSettings> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING)
                .xmap(CompanionSettings::load, CompanionSettings::save);
    }

    // ---- reading values ----

    static boolean bool(String v, boolean fallback) {
        if (v.equals("true") || v.equals("1")) return true;
        if (v.equals("false") || v.equals("0")) return false;
        return fallback;
    }

    static int clampInt(String v, int min, int max, int fallback) {
        try {
            long n = Long.parseLong(v.trim());
            return (int) Math.max(min, Math.min(max, n));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** A picked radius: 0 (the server's) or {@link #RADIUS_MIN} to {@link #RADIUS_MAX}. */
    static int radiusValue(String v, int fallback) {
        int n = clampInt(v, 0, RADIUS_MAX, fallback);
        return n <= 0 ? 0 : Math.max(RADIUS_MIN, n);
    }

    static int rgbValue(String v, int fallback) {
        try {
            long n = Long.parseLong(v.trim());
            return n < 0 ? NO_RGB : (int) (n & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** True for an id like "minecraft:wheat" or "mysticalagriculture:inferium_crop". */
    public static boolean validId(String id) {
        if (id == null || id.isEmpty() || id.length() > ID_MAX) return false;
        int colon = id.indexOf(':');
        if (colon <= 0 || colon == id.length() - 1 || id.indexOf(':', colon + 1) >= 0) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/' || c == ':')) return false;
        }
        return true;
    }

    /** A comma list of ids: bad and repeated ones dropped, at most {@code max}. */
    static List<String> ids(String v, int max) {
        List<String> out = new ArrayList<>();
        for (String part : v.split(",")) {
            String id = part.trim();
            if (validId(id) && !out.contains(id)) out.add(id);
            if (out.size() >= max) break;
        }
        return out;
    }

    // ---- equality ----

    @Override
    public boolean equals(Object o) {
        return o instanceof CompanionSettings s && values().equals(s.values());
    }

    @Override
    public int hashCode() {
        return Objects.hash(values());
    }

    @Override
    public String toString() {
        return "CompanionSettings" + save();
    }

    private static final class Builder {
        int stay, guardRadius, workRadius, filterMode, teleportFrom, rgb, glow, sound;
        boolean defend, assist, hostiles, retreat, area, replant, bonemeal, xp, teleport, rainbow, collar, nameTag;
        HurtBy hurt;
        List<String> cropsOff, filter;

        Builder(CompanionSettings s) {
            stay = s.stay;
            defend = s.defend;
            assist = s.assist;
            hostiles = s.hostiles;
            retreat = s.retreat;
            guardRadius = s.guardRadius;
            workRadius = s.workRadius;
            area = s.area;
            cropsOff = s.cropsOff;
            replant = s.replant;
            bonemeal = s.bonemeal;
            filterMode = s.filterMode;
            filter = s.filter;
            xp = s.xp;
            teleport = s.teleport;
            teleportFrom = s.teleportFrom;
            hurt = s.hurt;
            rgb = s.rgb;
            rainbow = s.rainbow;
            glow = s.glow;
            collar = s.collar;
            nameTag = s.nameTag;
            sound = s.sound;
        }

        CompanionSettings build() {
            return new CompanionSettings(stay, defend, assist, hostiles, retreat, guardRadius, workRadius, area, cropsOff, replant,
                    bonemeal, filterMode, filter, xp, teleport, teleportFrom, hurt, rgb, rainbow, glow, collar, nameTag, sound);
        }
    }
}
