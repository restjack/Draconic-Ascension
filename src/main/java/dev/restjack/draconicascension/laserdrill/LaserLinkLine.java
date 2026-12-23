package dev.restjack.draconicascension.laserdrill;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** #608: the Rift Link's reach line for the drill's tooltip and the strip's Chest tile ({@link LaserLinkInfo} decides). */
public final class LaserLinkLine {
    private LaserLinkLine() {}

    /**
     * "Reach: this dimension. Now: reachable, 12 blocks away." for {@code link} on a drill of {@code tier} held by {@code p}
     * (null: the reach alone, e.g. a tooltip on the title screen).
     */
    public static Component line(LaserDrillMath.Extras x, int tier, LaserDrillLink.Link link, @Nullable Player p) {
        Component range = Component.translatable(LaserLinkInfo.rangeKey(x, tier, link.isVault()), LaserDrillMath.limit(x, tier));
        if (p == null) return Component.translatable(LaserLinkInfo.REACH + "only", range);
        boolean same = p.level().dimension().identifier().toString().equals(link.dimension());
        double d2 = same ? p.position().distanceToSqr(link.blockPos().getCenter()) : Double.MAX_VALUE;
        boolean loaded = same && p.level().hasChunkAt(link.blockPos());
        LaserLinkInfo.Now n = LaserLinkInfo.now(x, tier, link.isVault(), same, d2, loaded);
        long away = same ? Math.round(Math.sqrt(d2)) : 0;
        Component now = Component.translatable(LaserLinkInfo.REACH + "now." + n.name().toLowerCase(Locale.ROOT), away);
        return Component.translatable(LaserLinkInfo.REACH + "line", range, now);
    }

    // ------------------------------------------------------------------ #645: the module's own text from the server's rules

    static final String RULES = "msg.draconicascension.laser_drill.rules.";

    /** The Rift Link module's tooltip line, from the server's rules (synced to the client with the server config). */
    public static Component tooltip(LaserDrillMath.Extras x) {
        return Component.translatable("tooltip.draconicascension.laser_rift_link", reach(x, true), vault(x, "vault."));
    }

    /** The Rift Link module's JEI page, from the server's rules and power numbers. */
    public static Component jeiRiftLink(LaserDrillMath.Extras x, LaserDrillMath.ModuleCosts c) {
        return Component.translatable("jei.draconicascension.info.laser_rift_link", reach(x, true), power(c.riftLink()), vault(x, "jei_vault."));
    }

    /** The Tank Link module's JEI page: its reach is the Rift Link's, with no fee. */
    public static Component jeiTankLink(LaserDrillMath.Extras x) {
        return Component.translatable("jei.draconicascension.info.laser_tank_link", reach(x, false));
    }

    /** "No distance limit. Drake and Wyvern: this dimension; Draconic: any dimension (fee per item); Chaotic: any dimension" */
    static Component reach(LaserDrillMath.Extras x, boolean fee) {
        Component all = null;
        for (LaserLinkInfo.Group g : LaserLinkInfo.groups(x, fee)) {
            Component one = Component.translatable(RULES + "group", tiers(g.tiers()), Component.translatable(g.key(), g.limit()));
            all = all == null ? one : Component.translatable(RULES + "then", all, one);
        }
        return LaserLinkInfo.noLimit(x) ? Component.translatable(RULES + "unlimited", all) : all;
    }

    /** Which drills reach a Rift Vault from anywhere: all, none, or the ones named. */
    static Component vault(LaserDrillMath.Extras x, String style) {
        var tiers = LaserLinkInfo.vaultAnywhereTiers(x);
        if (tiers.size() == LaserDrillMath.TIERS) return Component.translatable(RULES + style + "all");
        if (tiers.isEmpty()) return Component.translatable(RULES + style + "none");
        return Component.translatable(RULES + style + "some", tiers(tiers));
    }

    /** "+20% on Drake, +10% on Wyvern, +5% on Draconic, none on Chaotic" (tiers with the same number together). */
    static Component power(int[] pct) {
        java.util.Map<Integer, java.util.List<Integer>> by = new java.util.LinkedHashMap<>();
        for (int t = 0; t < LaserDrillMath.TIERS; t++) by.computeIfAbsent(t < pct.length ? Math.max(0, pct[t]) : 0, k -> new java.util.ArrayList<>()).add(t);
        java.util.List<Component> parts = new java.util.ArrayList<>();
        by.forEach((v, tiers) -> parts.add(v == 0 ? Component.translatable(RULES + "power.none", tiers(tiers))
                : Component.translatable(RULES + "power.pct", v, tiers(tiers))));
        return list(parts);
    }

    /** "Drake", "Drake and Wyvern", "Drake, Wyvern and Draconic", or "every drill". */
    static Component tiers(java.util.List<Integer> tiers) {
        if (tiers.size() == LaserDrillMath.TIERS) return Component.translatable(RULES + "every");
        java.util.List<Component> names = new java.util.ArrayList<>();
        for (int t : tiers) names.add(Component.translatable(RULES + "tier." + LaserDrillMath.TIER_NAMES[LaserDrillMath.tier(t)]));
        return list(names);
    }

    /** "a", "a and b", "a, b and c". */
    static Component list(java.util.List<Component> parts) {
        if (parts.isEmpty()) return Component.empty();
        Component out = parts.get(parts.size() - 1);
        if (parts.size() == 1) return out;
        out = Component.translatable(RULES + "and", parts.get(parts.size() - 2), out);
        for (int i = parts.size() - 3; i >= 0; i--) out = Component.translatable(RULES + "comma", parts.get(i), out);
        return out;
    }
}
