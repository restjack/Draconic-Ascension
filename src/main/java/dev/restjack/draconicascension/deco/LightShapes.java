package dev.restjack.draconicascension.deco;

import java.util.List;

/**
 * The 36 crystal light shapes (plain Java, so tests can list them): the {@code shape} block state value is the index.
 * 0-7 are designs A-H (docs/mockups/deco-lights-v2.html), 8-35 the crystal forms 1-28 (docs/mockups/deco-light-forms.html).
 * Same keys and order as tools/make_deco_blocks.py's light_shapes(); a light without the property is the cube (form 14).
 */
public final class LightShapes {
    private LightShapes() {}

    public static final List<String> KEYS = List.of(
            "socket_spire", "caged_crystal", "flush_lens", "floating_crystal", "shard_ring", "io_octahedron", "io_prism", "io_cluster",
            "pedion", "pinacoid", "dome", "sphenoid", "ditrigonal_prism", "hexagonal_prism", "tetragonal_pyramid", "ditetragonal_pyramid",
            "hexagonal_dipyramid", "trigonal_trapezohedron", "hexagonal_scalenohedron", "rhombohedron", "tetragonal_disphenoid", "cube",
            "octahedron", "dodecahedron", "tetrahexahedron", "trapezohedron", "trisoctahedron", "hexoctahedron", "tetrahedron",
            "tristetrahedron", "deltahedron", "hextetrahedron", "gyroid", "pyritohedron", "diploid", "tetartoid");

    public static final int COUNT = KEYS.size();
    public static final int DESIGNS = 8;
    public static final int DEFAULT = KEYS.indexOf("cube");

    /** The lang key of a shape's name. */
    public static String nameKey(int shape) {
        return "shape.draconicascension.light." + KEYS.get(shape);
    }

    /** Its label in the mockups: A-H for the designs, 1-28 for the forms. */
    public static String label(int shape) {
        return shape < DESIGNS ? String.valueOf((char) ('A' + shape)) : String.valueOf(shape - DESIGNS + 1);
    }
}
