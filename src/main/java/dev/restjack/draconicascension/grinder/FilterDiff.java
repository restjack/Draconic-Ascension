package dev.restjack.draconicascension.grinder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * What changed between two looks at an entity filter, for the screen's status line. No Minecraft classes, so the unit
 * tests can run it. A filter is a map of node id to {@link Node} (id 0 is the filter itself and is always there).
 */
public final class FilterDiff {
    private FilterDiff() {}

    /** One filter node: its type ("hostile", "tamed", "filter_group", ...) and its own settings (not its children). */
    public record Node(String type, Map<String, String> fields) {}

    public enum Kind {NONE, ADDED, REMOVED, CLEARED, CHANGED, MANY}

    /**
     * The change: kind, the node's type, and for {@link Kind#CHANGED} the one setting that changed and its new value
     * (both null when several settings of that node changed).
     */
    public record Change(Kind kind, String type, String field, String value) {
        static final Change NONE = new Change(Kind.NONE, null, null, null);
    }

    public static Change diff(Map<Integer, Node> before, Map<Integer, Node> after) {
        if (before.equals(after)) return Change.NONE;
        List<Integer> added = new ArrayList<>(), removed = new ArrayList<>(), changed = new ArrayList<>();
        for (int id : new TreeSet<>(after.keySet())) if (!before.containsKey(id)) added.add(id);
        for (int id : new TreeSet<>(before.keySet())) {
            if (!after.containsKey(id)) removed.add(id);
            else if (!before.get(id).equals(after.get(id))) changed.add(id);
        }
        boolean wasEmpty = nodes(before) == 0, isEmpty = nodes(after) == 0;
        if (isEmpty && !wasEmpty && added.isEmpty()) return new Change(Kind.CLEARED, null, null, null);
        if (changed.isEmpty() && removed.isEmpty() && added.size() == 1)
            return new Change(Kind.ADDED, after.get(added.get(0)).type(), null, null);
        // Removing a group removes its children too: name the first (the group itself has the lowest id).
        if (changed.isEmpty() && added.isEmpty() && !removed.isEmpty())
            return new Change(Kind.REMOVED, before.get(removed.get(0)).type(), null, null);
        if (added.isEmpty() && removed.isEmpty() && changed.size() == 1) {
            Node a = before.get(changed.get(0)), b = after.get(changed.get(0));
            List<String> keys = new ArrayList<>();
            for (String k : new TreeSet<>(b.fields().keySet())) if (!Objects.equals(a.fields().get(k), b.fields().get(k))) keys.add(k);
            for (String k : a.fields().keySet()) if (!b.fields().containsKey(k)) keys.add(k);
            if (keys.size() == 1) return new Change(Kind.CHANGED, b.type(), keys.get(0), b.fields().get(keys.get(0)));
            return new Change(Kind.CHANGED, b.type(), null, null);
        }
        return new Change(Kind.MANY, null, null, null);
    }

    /** Nodes the player added (all but the filter itself, id 0). */
    private static int nodes(Map<Integer, Node> m) {
        return (int) m.keySet().stream().filter(id -> id != 0).count();
    }
}
