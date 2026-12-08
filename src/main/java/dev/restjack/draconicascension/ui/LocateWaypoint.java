package dev.restjack.draconicascension.ui;

/**
 * The plain-Java side of Locate (#91): how long it lasts and the chat waypoint text. One time for every screen:
 * {@value #SECONDS} s, click again to stop (owner, #91). The waypoint is in the form JourneyMap turns into a clickable
 * "add waypoint" ({@code [name:"Core", x:1, y:64, z:-3, dim:minecraft:overworld]}); the Core Monitor used it first
 * (#123). Words: STYLE-GUIDE section 3, "Locate".
 */
public final class LocateWaypoint {
    private LocateWaypoint() {}

    /** How long a Locate shows the block. The lang lines say this number too ({@code LocateWaypointTest} checks). */
    public static final int SECONDS = 30;
    public static final int TICKS = 20 * SECONDS;

    /** The waypoint text for chat. Quotes and brackets in the name become ' and ( ) so the form stays readable. */
    public static String text(String name, int x, int y, int z, String dim) {
        String n = name == null || name.isBlank() ? "Locate" : name.replace('"', '\'').replace('[', '(').replace(']', ')');
        StringBuilder b = new StringBuilder("[name:\"").append(n).append("\", x:").append(x).append(", y:").append(y).append(", z:").append(z);
        if (dim != null && !dim.isEmpty()) b.append(", dim:").append(dim);
        return b.append(']').toString();
    }
}
