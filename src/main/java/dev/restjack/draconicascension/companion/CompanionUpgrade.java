package dev.restjack.draconicascension.companion;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Companion tier upgrades (#613 part 5), shared by the Companion Charger and the crafting recipe
 * ({@link CompanionUpgradeRecipe}). The upgrade material of each tier is an item tag, so packs can change it:
 * {@code draconicascension:companion_upgrade/wyvern} (a Wyvern Core), {@code .../draconic} (an Awakened Core) and
 * {@code .../chaos} (a Chaotic Core). The crafting recipe asks for four tier ingots or fragments on top, since it needs
 * no power.
 * <p>
 * The id list ({@link CompanionIds}): an upgrade is a move like any other. In the charger the holder moves on when it
 * goes in; in a crafting grid the result moves on when it is taken ({@link #crafted}), so the item it was made from (or
 * a copy of it) is an old copy from then on and is refused everywhere, also for a second upgrade.
 */
public final class CompanionUpgrade {
    private CompanionUpgrade() {}

    /** The upgrade material tags, by the tier they upgrade to (index 0, Draconium, has none). */
    private static final TagKey<Item>[] MATERIALS = materials();

    @SuppressWarnings("unchecked")
    private static TagKey<Item>[] materials() {
        TagKey<Item>[] out = new TagKey[CompanionRules.TIER_NAMES.length];
        for (int t = 1; t < out.length; t++)
            out[t] = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "companion_upgrade/" + CompanionRules.TIER_NAMES[t]));
        return out;
    }

    /** The material tag that upgrades a companion to {@code targetTier} (1 Wyvern to 3 Chaos). */
    public static TagKey<Item> material(int targetTier) {
        return MATERIALS[Math.max(1, CompanionRules.clampTier(targetTier))];
    }

    /** The tier {@code stack} upgrades a companion to, or -1 when it is no upgrade material. */
    public static int materialTier(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        for (int t = 1; t < MATERIALS.length; t++) if (stack.is(MATERIALS[t])) return t;
        return -1;
    }

    /** The name of the first item in the material tag for {@code targetTier}, for the "it needs ..." lines. */
    public static Component materialName(int targetTier) {
        var tag = BuiltInRegistries.ITEM.get(material(targetTier));
        if (tag.isPresent())
            for (var h : tag.get()) return new ItemStack(h).getHoverName();
        return Component.literal("#" + material(targetTier).location());
    }

    /** The name of the crafting upgrade's extra item for {@code targetTier} (four of it go with the core, #627). */
    public static Component craftExtraName(int targetTier) {
        Identifier id = Identifier.parse(CompanionRules.CRAFT_EXTRA[Math.max(1, CompanionRules.clampTier(targetTier))]);
        var item = BuiltInRegistries.ITEM.getOptional(id);
        return item.isPresent() ? new ItemStack(item.get()).getHoverName() : Component.literal(id.toString());
    }

    /**
     * A crafted upgrade was taken from the grid ({@link CompanionItem#onCraftedBy}): the result moves on to the next
     * generation on the id list, so the item it was made from (and any copy) is an old copy from now on. When the list
     * already refuses the companion (a copy made into an upgrade in two grids at once), the result keeps its old
     * generation and is refused as the old copy it is.
     */
    public static void crafted(ItemStack stack, Player player) {
        CompanionData data = stack.get(Companions.DATA.get());
        if (data == null || !(player.level() instanceof ServerLevel sl)) return;
        CompanionIds ids = CompanionIds.get(sl.getServer());
        if (ids.check(sl.getServer(), data) != CompanionIdRules.Verdict.OK) return;
        long gen = ids.move(data, CompanionIdRules.State.ITEM, null);
        stack.set(Companions.DATA.get(), data.withGen(gen, data.health()));
        CompanionAdvancements.tier(sl.getServer(), player.getUUID(), data.tier()); // part 6
    }
}
