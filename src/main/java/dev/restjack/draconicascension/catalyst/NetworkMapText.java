package dev.restjack.draconicascension.catalyst;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * #246: the Network Map's words that are pure logic, so the unit test can check them. Plain Java.
 * <ul>
 *   <li>the problem / warning split: a map row and the status line both say "1 problem · 1 warning" (the snapshot's
 *   {@code nw} counts problems too);</li>
 *   <li>which state the status line gives when there is nothing to show (no tablet, no Monitors, none picked);</li>
 *   <li>a crystal's name with its tier only when the name does not say it already;</li>
 *   <li>a warning row's words starting with a capital (the alert lang lines are written to follow a crystal name).</li>
 * </ul>
 */
public final class NetworkMapText {
    private NetworkMapText() {}

    /** Problems first, then warnings that are not problems: {nb, nw - nb} (never below 0). */
    public static long[] split(long nw, long nb) {
        long bad = Math.max(0, nb);
        return new long[]{bad, Math.max(0, nw - bad)};
    }

    /**
     * The count parts as lang keys after {@code crystal_catalyst.} with their numbers, problems first:
     * {@code [["sum.problems_one", 1], ["sum.warnings_one", 1]]}; empty when there are none.
     */
    public static List<Object[]> countParts(long nw, long nb) {
        long[] s = split(nw, nb);
        List<Object[]> out = new ArrayList<>();
        if (s[0] > 0) out.add(new Object[]{CatalystLogic.countKey("problems", s[0]), s[0]});
        if (s[1] > 0) out.add(new Object[]{CatalystLogic.countKey("warnings", s[1]), s[1]});
        return out;
    }

    /** What the screen has to show (#246: the status line gives it; card and map stay blank unless {@link #PICKED}). */
    public enum Shown {
        /** Still waiting for the server's reply. */
        LOADING,
        /** The server said no (no Portal Tablet carried): {@code err.<code>}. */
        ERROR,
        /** No Monitor of the player or the team is loaded. */
        NO_MONITORS,
        /** Monitors listed, none picked. */
        NONE_PICKED,
        /** A Monitor is picked: its network. */
        PICKED
    }

    public static Shown shown(boolean loaded, String err, int monitors, boolean picked) {
        if (!loaded) return Shown.LOADING;
        if (err != null && !err.isEmpty()) return Shown.ERROR;
        if (monitors <= 0) return Shown.NO_MONITORS;
        return picked ? Shown.PICKED : Shown.NONE_PICKED;
    }

    /** "Draconic Energy Relay Crystal" stays as it is; "Relay Crystal" with tier "Wyvern" reads "Relay Crystal · Wyvern". */
    public static String withTier(String name, String tier) {
        if (tier == null || tier.isBlank()) return name;
        String n = " " + name.toLowerCase(Locale.ROOT) + " ", t = tier.toLowerCase(Locale.ROOT).trim();
        return n.contains(" " + t + " ") ? name : name + " · " + tier;
    }

    /** The first letter in upper case ("finds 70 machines..." to "Finds 70 machines..."). */
    public static String capitalise(String s) {
        if (s == null || s.isEmpty()) return s;
        int cp = s.codePointAt(0);
        return new StringBuilder().appendCodePoint(Character.toUpperCase(cp)).append(s.substring(Character.charCount(cp))).toString();
    }
}
