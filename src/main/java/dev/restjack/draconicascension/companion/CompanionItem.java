package dev.restjack.draconicascension.companion;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.ShiftTooltip;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Crystal Companion item (#613): the creature while it is in an inventory. Right-click a block to place it. A new
 * (crafted) one has no data and becomes a new creature owned by whoever places it; a picked-up one holds its
 * creature's id, name, health, owner and role ({@link CompanionData}) and only its owner can place it. Placing always uses
 * the item up, so the creature and its item never both exist; the world's list of companions ({@link CompanionIds},
 * part 3) refuses an old copy of the item.
 */
public class CompanionItem extends Item {
    public CompanionItem(Properties properties) {
        super(properties);
    }

    /** The custom-data flag of a recipe viewer's example companion (#629). */
    static final String EXAMPLE_FLAG = "draconicascension_example";
    private static final UUID EXAMPLE_ID = UUID.nameUUIDFromBytes("draconicascension:companion_upgrade".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /**
     * #629: an example picked-up companion of {@code tier} for the recipe viewer. It is marked, so one taken out of JEI
     * (cheat mode) can't be let out, go in a charger or be upgraded: all examples share one id.
     */
    public static ItemStack example(int tier) {
        ItemStack s = new ItemStack(Companions.ITEM.get());
        s.set(Companions.DATA.get(), new CompanionData(EXAMPLE_ID, tier, 0F, "", Optional.empty(), "", CompanionRules.Role.FOLLOW));
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean(EXAMPLE_FLAG, true);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return s;
    }

    /** True for a recipe viewer's example companion ({@link #example}). */
    public static boolean isExample(ItemStack s) {
        var custom = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return custom != null && custom.copyTag().getBooleanOr(EXAMPLE_FLAG, false);
    }

    /** Why {@code player} may not place this creature now, or null when they may. Server side. */
    public static Component refusal(ServerLevel level, Player player, CompanionData data) {
        if (!data.ownedByOrFree(player.getUUID()))
            return Component.translatable("msg.draconicascension.crystal_companion.not_yours", data.ownerName());
        Component no = listRefusal(level.getServer(), data);
        if (no != null) return no;
        int limit = CompanionConfig.maxPerPlayer();
        if (!CompanionRules.mayPlace(Companions.outFor(level.getServer(), player.getUUID()), limit))
            return Component.translatable("msg.draconicascension.crystal_companion.limit", limit);
        return null;
    }

    /** Why the world's list of companions refuses a move by a holder of {@code data}, or null when it allows it (part 3). */
    public static Component listRefusal(net.minecraft.server.MinecraftServer server, CompanionData data) {
        return switch (CompanionIds.get(server).check(server, data)) {
            case OK -> null;
            case ALIVE_ELSEWHERE -> Component.translatable("msg.draconicascension.crystal_companion.already_out");
            case STALE_COPY -> Component.translatable("msg.draconicascension.crystal_companion.old_copy");
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        ItemStack stack = context.getItemInHand();
        if (isExample(stack)) { // #629: the recipe viewer's example is no real companion
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.example");
            return InteractionResult.FAIL;
        }
        CompanionData stored = stack.get(Companions.DATA.get());
        CompanionData data = stored != null ? stored : CompanionData.fresh();
        Component no = refusal(server, player, data);
        if (no != null) {
            Feedback.bar(player, Feedback.line(Feedback.Kind.FAIL, no));
            return InteractionResult.FAIL;
        }
        BlockPos clicked = context.getClickedPos();
        BlockPos at = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        CrystalCompanion creature = Companions.TYPE.get().create(server, EntitySpawnReason.SPAWN_ITEM_USE);
        if (creature == null) return InteractionResult.FAIL;
        creature.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot() + 180F, 0F);
        creature.yHeadRot = creature.getYRot();
        creature.yBodyRot = creature.getYRot();
        creature.place(data, player);
        if (!server.addFreshEntity(creature)) return InteractionResult.FAIL;
        creature.setGen(CompanionIds.get(server.getServer()).move(data, CompanionIdRules.State.ALIVE, player.getUUID()));
        CompanionIds.get(server.getServer()).seen(data.id(), server, at);
        stack.shrink(1); // always, also in creative: one creature, one item
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        // part 6: the milestones (the first companion, and its tier for one upgraded before)
        CompanionAdvancements.fire(server.getServer(), player.getUUID(), CompanionAdvancements.PLACED);
        CompanionAdvancements.tier(server.getServer(), player.getUUID(), data.tier());
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        // a picked-up companion on the ground: never despawns, back to its owner from the void (part 3)
        return CompanionLoop.guard(entity, CompanionLoop.ITEM);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, net.minecraft.world.damagesource.DamageSource source) {
        // a picked-up companion can't be burnt, blown up or cactus-ed; a new crafted one is a plain item
        return stack.get(Companions.DATA.get()) == null && super.canBeHurtBy(stack, source);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.crystal_companion.";
        CompanionData data = stack.get(Companions.DATA.get());
        int tierNo = data == null ? 0 : CompanionRules.clampTier(data.tier());
        String tier = CompanionRules.tierName(tierNo);
        float max = CompanionRules.stats(tierNo).health();
        float health = CompanionRules.placeHealth(data == null ? 0 : data.health(), max);
        var tips = new ShiftTooltip();
        if (isExample(stack)) tips.add(Component.translatable(k + "example").withStyle(ChatFormatting.YELLOW));
        // short: who it is and how it is; details: tier and how to let it out
        if (data != null && !data.name().isEmpty()) tips.add(Component.translatable(k + "name", data.name()).withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable(k + "health", Math.round(health), Math.round(max)).withStyle(ChatFormatting.GRAY));
        tips.add(data != null && data.owner().isPresent()
                ? Component.translatable(k + "owner", data.ownerName()).withStyle(ChatFormatting.GRAY)
                : Component.translatable(k + "new").withStyle(ChatFormatting.GRAY));
        CompanionRules.Role role = data == null ? CompanionRules.Role.FOLLOW : data.role();
        tips.add(Component.translatable(k + "role", Component.translatable(k + "role." + role.id)).withStyle(ChatFormatting.GRAY));
        if (data != null) chestLine(data).ifPresent(tips::add);
        if (data != null && data.dye() != CompanionData.NO_DYE) // part 6
            tips.add(Component.translatable(k + "dye", Component.translatable("color.minecraft." + net.minecraft.world.item.DyeColor.byId(data.dye()).getSerializedName()))
                    .withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "tier", Component.translatable(k + "tier." + tier)).withStyle(ChatFormatting.DARK_PURPLE));
        if (data != null) tierLines(data, context, true).forEach(tips::detail);
        tips.detail(Component.translatable(k + "place").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "roles").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "dye_how").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }

    /**
     * Part 5: the last stand (ready or how long until it is) and the pouch's items, for the tooltips; with
     * {@code crafting}, how to get the next tier: a picked-up companion goes in a charger or a crafting table (with four of
     * {@link CompanionRules#CRAFT_EXTRA}), a core or seed in a charger only (#627).
     */
    static java.util.List<Component> tierLines(CompanionData data, TooltipContext context, boolean crafting) {
        String k = "tooltip.draconicascension.crystal_companion.";
        var out = new java.util.ArrayList<Component>();
        if (CompanionRules.stats(data.tier()).lastStand()) {
            Level level = context.level();
            long now = level == null ? 0 : level.getGameTime();
            long left = level == null ? 0 : CompanionRules.lastStandLeft(now, data.lastStand());
            out.add((left <= 0 ? Component.translatable(k + "last_stand.ready")
                    : Component.translatable(k + "last_stand.wait", dev.restjack.draconicascension.ui.NumberFormat.duration((int) (left / 20))))
                    .withStyle(left <= 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        int items = 0;
        for (ItemStack s : data.pouchItems()) items += s.getCount();
        if (items > 0) out.add(Component.translatable(k + "pouch", items).withStyle(ChatFormatting.GRAY));
        int next = CompanionRules.upgradeTo(data.tier());
        if (next > 0) {
            Component tierName = Component.translatable(k + "tier." + CompanionRules.tierName(next));
            out.add((crafting ? Component.translatable(k + "upgrade", tierName, CompanionUpgrade.materialName(next), CompanionUpgrade.craftExtraName(next))
                    : Component.translatable(k + "upgrade_charger", tierName, CompanionUpgrade.materialName(next))).withStyle(ChatFormatting.DARK_GRAY));
        }
        return out;
    }

    /** Part 5: a crafted upgrade taken from the grid moves on on the id list ({@link CompanionUpgrade#crafted}). */
    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        super.onCraftedBy(stack, player);
        CompanionUpgrade.crafted(stack, player);
    }

    /** Part 4: the linked chest of a Farmer or Collector, for the tooltips. */
    static java.util.Optional<Component> chestLine(CompanionData data) {
        if (!data.role().works() || data.chest().isEmpty()) return java.util.Optional.empty();
        BlockPos p = data.chest().get().pos();
        return java.util.Optional.of(Component.translatable("tooltip.draconicascension.crystal_companion.chest", p.getX() + ", " + p.getY() + ", " + p.getZ())
                .withStyle(ChatFormatting.GRAY));
    }
}
