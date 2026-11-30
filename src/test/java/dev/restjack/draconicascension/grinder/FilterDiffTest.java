package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.grinder.FilterDiff.Change;
import dev.restjack.draconicascension.grinder.FilterDiff.Kind;
import dev.restjack.draconicascension.grinder.FilterDiff.Node;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FilterDiffTest {
    private static Node node(String type, String... kv) {
        Map<String, String> f = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) f.put(kv[i], kv[i + 1]);
        return new Node(type, f);
    }

    private static Map<Integer, Node> filter(Object... idNode) {
        Map<Integer, Node> m = new HashMap<>();
        m.put(0, node("filter_group", "and_group", "true"));
        for (int i = 0; i < idNode.length; i += 2) m.put((Integer) idNode[i], (Node) idNode[i + 1]);
        return m;
    }

    @Test
    void sameFilterIsNoChange() {
        assertEquals(Kind.NONE, FilterDiff.diff(filter(1, node("hostile", "include", "true")), filter(1, node("hostile", "include", "true"))).kind());
    }

    @Test
    void addedAndRemovedNodesAreNamed() {
        Change add = FilterDiff.diff(filter(), filter(1, node("hostile", "include", "true")));
        assertEquals(Kind.ADDED, add.kind());
        assertEquals("hostile", add.type());
        Change rm = FilterDiff.diff(filter(1, node("hostile", "include", "true"), 2, node("tamed", "include", "true")),
                filter(1, node("hostile", "include", "true")));
        assertEquals(Kind.REMOVED, rm.kind());
        assertEquals("tamed", rm.type());
        // a group goes with its children: the group (lowest id) is named
        Change group = FilterDiff.diff(filter(1, node("hostile", "include", "true"), 2, node("filter_group", "and_group", "false"), 3, node("adults", "include", "true")),
                filter(1, node("hostile", "include", "true")));
        assertEquals(Kind.REMOVED, group.kind());
        assertEquals("filter_group", group.type());
    }

    @Test
    void emptyingTheFilterIsCleared() {
        assertEquals(Kind.CLEARED, FilterDiff.diff(filter(1, node("hostile", "include", "true"), 2, node("tamed", "include", "true")), filter()).kind());
    }

    @Test
    void oneSettingNamesTheSettingAndValue() {
        Change c = FilterDiff.diff(filter(4, node("hostile", "include", "true")), filter(4, node("hostile", "include", "false")));
        assertEquals(new Change(Kind.CHANGED, "hostile", "include", "false"), c);
        Change name = FilterDiff.diff(filter(2, node("entity_type", "include", "true", "name", "")),
                filter(2, node("entity_type", "include", "true", "name", "minecraft:zombie")));
        assertEquals(new Change(Kind.CHANGED, "entity_type", "name", "minecraft:zombie"), name);
    }

    @Test
    void severalSettingsOrNodesAreGeneric() {
        Change two = FilterDiff.diff(filter(1, node("tamed", "include", "true", "tamable", "true")), filter(1, node("tamed", "include", "false", "tamable", "false")));
        assertEquals(new Change(Kind.CHANGED, "tamed", null, null), two);
        Change many = FilterDiff.diff(filter(1, node("hostile", "include", "true")), filter(1, node("hostile", "include", "false"), 2, node("tamed", "include", "true")));
        assertEquals(Kind.MANY, many.kind());
    }
}
