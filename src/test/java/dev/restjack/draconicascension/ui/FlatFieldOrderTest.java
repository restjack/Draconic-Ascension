package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #229: a flat number box's back plate must draw before (under) its field, or the value is hidden. #233: the plate
 * sits inside the field's container, so hiding the container hides the plate.
 * <p>
 * Brandon's Core is not on the unit test classpath, so {@link Children} copies its child list rules (BC 3.2.1, read
 * from the jar): {@code addChild} queues a new child, {@code sendChildToIndex} only notes the wish, and the next
 * render applies the noted moves first (skipping children not in the list yet), then removes, then adds the queue at
 * the end. The source checks tie {@link FlatButton#flatten} and the rest of {@code src/main} to the safe pattern.
 */
class FlatFieldOrderTest {
    private static final Path FLAT = Path.of("src/main/java/dev/restjack/draconicascension/ui/FlatButton.java");
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");

    /** One element with BC's child queue. */
    static final class Children {
        final String name;
        Children parent;
        final List<Children> list = new ArrayList<>(), added = new ArrayList<>(), removed = new ArrayList<>();
        final Map<Children, Integer> moves = new LinkedHashMap<>();
        boolean enabled = true;

        Children(String name, Children parent) {
            this.name = name;
            this.parent = parent;
            if (parent != null) parent.addChild(this);
        }

        void addChild(Children c) {
            if (removed.remove(c)) {
                if (!list.contains(c)) added.add(c);
            } else if (!list.contains(c)) added.add(c);
        }

        void removeChild(Children c) {
            if (list.contains(c)) removed.add(c);
            added.remove(c);
        }

        void adoptChild(Children c) {
            c.parent.removeChild(c);
            c.parent = this;
            addChild(c);
        }

        void sendChildToBackground(Children c) {
            moves.put(c, 0);
        }

        void flush() {
            moves.forEach((c, i) -> {
                if (!list.contains(c)) return; // BC skips a child that is still queued
                list.remove(c);
                list.add(Math.min(i, list.size()), c);
            });
            moves.clear();
            list.removeAll(removed);
            removed.clear();
            list.addAll(added);
            added.clear();
        }

        /** Draw order: this element, then its children in list order (each flushed first, as BC's render does). */
        void draw(List<String> out) {
            flush();
            out.add(name);
            for (Children c : List.copyOf(list)) if (c.enabled) c.draw(out); // BC skips a hidden child and all under it
        }
    }

    private static List<String> drawn(Children root) {
        List<String> out = new ArrayList<>();
        root.draw(out);
        return out;
    }

    /** {@code createTextField}: a container with the field inside; {@code flushed}: a frame was drawn before flatten. */
    private static Children[] textField(boolean flushed) {
        Children root = new Children("root", null);
        Children box = new Children("box", root);
        Children field = new Children("field", box);
        if (flushed) drawn(root);
        return new Children[]{root, box, field};
    }

    private static void assertPlateFirst(List<String> order) {
        assertTrue(order.indexOf("plate") >= 0 && order.indexOf("plate") < order.indexOf("field"), "plate draws after the field: " + order);
    }

    @Test
    void oldFlattenDrewThePlateOverTheValue() {
        for (boolean flushed : new boolean[]{false, true}) {
            Children[] t = textField(flushed);
            Children plate = new Children("plate", t[1]);
            t[1].sendChildToBackground(plate); // the old flatten
            List<String> order = drawn(t[0]);
            assertTrue(order.indexOf("plate") > order.indexOf("field"), "the model should show the #229 bug: " + order);
        }
    }

    @Test
    void flattenDrawsThePlateFirst() {
        for (boolean flushed : new boolean[]{false, true}) {
            Children[] t = textField(flushed);
            Children plate = new Children("plate", t[1]);
            plate.adoptChild(t[2]); // the #229 flatten
            assertPlateFirst(drawn(t[0]));
            assertPlateFirst(drawn(t[0])); // and on every later frame
            assertSame(plate, t[2].parent);
        }
    }

    @Test
    void fieldDrawsThePlateFirst() {
        Children[] t = textField(false);
        Children plate = new Children("plate", t[1]);
        plate.adoptChild(t[2]); // #233: FlatButton.field uses flatten
        assertPlateFirst(drawn(t[0]));
    }

    /** #233: the old field put the plate beside the container, so hiding the container left an empty box. */
    @Test
    void hidingTheFieldHidesItsPlate() {
        Children root = new Children("root", null);
        new Children("plate", root); // the old FlatButton.field
        Children box = new Children("box", root);
        new Children("field", box);
        box.enabled = false;
        assertTrue(drawn(root).contains("plate"), "the model should show the #233 bug");

        Children[] t = textField(false);
        Children plate = new Children("plate", t[1]);
        plate.adoptChild(t[2]);
        t[1].enabled = false;
        List<String> order = drawn(t[0]);
        assertFalse(order.contains("plate") || order.contains("field"), "a hidden field must hide its plate: " + order);
    }

    @Test
    void fieldIsBuiltWithFlatten() throws IOException {
        String body = method(Files.readString(FLAT), "field");
        assertTrue(body.contains("flatten(tk.createTextField(parent))"), "FlatButton.field must put its plate inside the container (#233)");
        assertFalse(body.contains("new FieldBack(parent)"), "the plate must not be a sibling of the container (#233)");
    }

    private static String method(String src, String name) {
        Matcher m = Pattern.compile("static [^=;(]*\\s" + name + "\\(").matcher(src); // the declaration, not a call
        assertTrue(m.find(), name + " not found");
        int at = m.start();
        int open = src.indexOf('{', at), depth = 0;
        for (int i = open; i < src.length(); i++) {
            if (src.charAt(i) == '{') depth++;
            else if (src.charAt(i) == '}' && --depth == 0) return src.substring(open, i + 1);
        }
        throw new AssertionError(name + " not closed");
    }

    @Test
    void flattenPutsTheFieldInsideThePlate() throws IOException {
        String body = method(Files.readString(FLAT), "flatten");
        assertTrue(body.matches("(?s).*\\bback\\.adoptChild\\(tf\\.field\\(\\)\\).*"), "flatten must make the field a child of the plate");
        assertFalse(body.contains("sendChildTo"), "flatten must not reorder a just-made plate (lost in BC's queue)");
    }

    /** Only reorders that run while drawing (the child is in the list by then) are safe; a build-time one is lost. */
    @Test
    void noBuildTimeReorders() throws IOException {
        Pattern reorder = Pattern.compile("\\b(sendChildToBackground|sendChildToIndex|bringChildToForeground)\\(");
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String[] lines = Files.readString(p).split("\n");
                for (int i = 0; i < lines.length; i++) {
                    Matcher m = reorder.matcher(lines[i]);
                    if (!m.find()) continue;
                    // UiFont's hook moves itself from renderBackground, after the flush: allowed
                    boolean inRender = p.endsWith("UiFont.java") && i > 0 && lines[i - 1].contains("getChildren().getFirst() != this");
                    if (!inRender) bad.add(MAIN.relativize(p) + ":" + (i + 1));
                }
            }
        }
        assertEquals(List.of(), bad, "a reorder of a just-made child is skipped by Brandon's Core (#229); make the back part first or its parent");
    }
}
