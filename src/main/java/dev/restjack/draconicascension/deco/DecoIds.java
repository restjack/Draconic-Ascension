package dev.restjack.draconicascension.deco;

import java.util.LinkedHashMap;
import java.util.Map;

/** The decorative block ids (plain Java, so tests can list them without the game). */
public final class DecoIds {
    private DecoIds() {}

    public static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};

    /** The rainbow crystal lights: only the light and the inverted light, whose colour fades through the hues. */
    public static final String RAINBOW = "rainbow";

    /** Every tier the crystal lights come in: the four tiers, then rainbow. */
    public static final String[] LIGHT_TIERS = {"drake", "wyvern", "draconic", "chaotic", RAINBOW};

    /** The rainbow block ids, by family ("light", "inv_light"). */
    public static Map<String, String> rainbowIds() {
        var m = new LinkedHashMap<String, String>();
        m.put("light", RAINBOW + "_crystal_light");
        m.put("inv_light", RAINBOW + "_inverted_crystal_light");
        return m;
    }

    /** The block ids of one tier, by family. Same names as tools/make_deco_blocks.py's ids(). */
    public static Map<String, String> ids(String t) {
        var m = new LinkedHashMap<String, String>();
        m.put("polished", "polished_" + t + "_stone");
        m.put("bricks", t + "_stone_bricks");
        m.put("tiles", t + "_stone_tiles");
        m.put("chiseled", "chiseled_" + t + "_stone");
        m.put("polished_stairs", "polished_" + t + "_stone_stairs");
        m.put("polished_slab", "polished_" + t + "_stone_slab");
        m.put("brick_stairs", t + "_stone_brick_stairs");
        m.put("brick_slab", t + "_stone_brick_slab");
        m.put("tile_stairs", t + "_stone_tile_stairs");
        m.put("tile_slab", t + "_stone_tile_slab");
        m.put("polished_wall", "polished_" + t + "_stone_wall"); // #354: a plain wall per building set
        m.put("brick_wall", t + "_stone_brick_wall");
        m.put("tile_wall", t + "_stone_tile_wall");
        m.put("chiseled_wall", "chiseled_" + t + "_stone_wall");
        m.put("pillar", t + "_stone_pillar"); // #355: any axis, stacked ones join
        m.put("capital", t + "_stone_capital"); // #355: the wide carved top piece
        m.put("base", t + "_stone_base"); // #364: the wide foot, the capital upside down
        m.put("glyph", t + "_stone_glyph_tile"); // #356: a rune floor tile that glows with a signal
        m.put("wall", t + "_crystal_wall");
        m.put("fence", t + "_crystal_fence");
        m.put("gate", t + "_crystal_fence_gate");
        m.put("rune", t + "_rift_rune_stone");
        m.put("trim", t + "_energy_trim");
        m.put("pipe", t + "_decorative_pipe"); // #373: looks like an energy pipe, carries nothing
        m.put("light", t + "_crystal_light");
        m.put("inv_light", t + "_inverted_crystal_light");
        m.put("lamp", t + "_rift_lamp");
        m.put("inv_lamp", t + "_inverted_rift_lamp");
        m.put("lantern", t + "_crystal_lantern");
        m.put("pedestal", t + "_trophy_pedestal");
        m.put("bust", t + "_dragon_bust"); // #372: a standing dragon bust
        m.put("head", t + "_dragon_head"); // #372: a wall-mounted dragon head
        m.put("door", t + "_crystal_door"); // #298
        m.put("trapdoor", t + "_crystal_trapdoor"); // #349
        m.put("glass", t + "_crystal_glass"); // #371: framed glass, joins the same glass
        m.put("tinted_glass", t + "_tinted_crystal_glass"); // #371: the same, see-through but stops light
        m.put("clear_glass", t + "_clear_crystal_glass"); // #378: the same frame, plain clear glass with no streaks
        return m;
    }
}
