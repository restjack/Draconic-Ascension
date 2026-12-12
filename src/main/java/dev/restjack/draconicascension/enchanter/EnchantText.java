package dev.restjack.draconicascension.enchanter;

/**
 * The words the Draconic Enchanter's picker shows about an enchantment (#433), plain Java so it can be unit-tested:
 * where its description comes from and its rarity word.
 * <p>
 * Descriptions: DA ships its own text for the vanilla enchantments ({@link #ownKey}); for any other the common key
 * other mods use, {@code enchantment.<namespace>.<id>.desc} ({@link #commonKey}), when a mod gives it; else the
 * screen says "No description". DA's own key is looked at first, so another mod's text for a vanilla enchantment does
 * not replace DA's.
 * <p>
 * Rarity follows the anvil cost in the registry, as vanilla's own enchantments set it: 1 Common, 2 Uncommon, 4 Rare,
 * 8 Very rare; a mod's other numbers go to the nearest word at or above.
 */
public final class EnchantText {
    private EnchantText() {}

    /** "minecraft:sharpness" to {"minecraft", "sharpness"}; no colon means minecraft. */
    public static String[] split(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? new String[]{"minecraft", id} : new String[]{id.substring(0, colon), id.substring(colon + 1)};
    }

    /** The namespace of an id (the mod it comes from). */
    public static String namespace(String id) {
        return split(id)[0];
    }

    /** DA's own description key: {@code screen.draconicascension.enchanter.desc.minecraft.sharpness}. */
    public static String ownKey(String id) {
        String[] p = split(id);
        return "screen.draconicascension.enchanter.desc." + p[0] + "." + p[1].replace('/', '.');
    }

    /** The common key other mods give: {@code enchantment.minecraft.sharpness.desc}. */
    public static String commonKey(String id) {
        String[] p = split(id);
        return "enchantment." + p[0] + "." + p[1].replace('/', '.') + ".desc";
    }

    /** The rarity word's code for an anvil cost: common, uncommon, rare, very_rare. */
    public static String rarity(int anvilCost) {
        if (anvilCost <= 1) return "common";
        if (anvilCost <= 2) return "uncommon";
        if (anvilCost <= 4) return "rare";
        return "very_rare";
    }
}
