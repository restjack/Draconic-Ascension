package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Companion Whistle (#613 part 6): calls its user's Crystal Companions back to them. Use it: every companion of
 * yours that follows you (Follow or Fighter, standing, not on a lead) in your dimension jumps to you, wherever it is in
 * a loaded chunk ({@link CompanionRules#whistle}). Companions that sit, guard or work stay where you put them;
 * companions in another dimension or in unloaded chunks are not called (the whistle never loads chunks or moves a
 * creature between dimensions), and the action bar says how many. Sneak and use it: a list of your companions and
 * where they are, in chat. Anyone's whistle calls only their own companions, so it needs no linking.
 */
public class CompanionWhistleItem extends Item {
    public CompanionWhistleItem(Properties properties) {
        super(properties);
    }

    /** What one call did. */
    public record Calls(int called, int stays, int otherDimension, int unloaded, int noRoom) {}

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            list(sl.getServer(), player);
            return InteractionResult.SUCCESS_SERVER;
        }
        Calls c = call(sl.getServer(), player);
        player.getCooldowns().addCooldown(stack, CompanionRules.WHISTLE_COOLDOWN);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.8F);
        String k = "msg.draconicascension.companion_whistle.";
        if (c.called() + c.stays() + c.otherDimension() + c.unloaded() + c.noRoom() == 0) {
            Feedback.bar(player, Feedback.Kind.INFO, k + "none");
        } else {
            Component line = Component.translatable(k + "called", c.called());
            if (c.stays() > 0) line = line.copy().append(" ").append(Component.translatable(k + "stays", c.stays()));
            if (c.otherDimension() > 0) line = line.copy().append(" ").append(Component.translatable(k + "other_dimension", c.otherDimension()));
            if (c.unloaded() > 0) line = line.copy().append(" ").append(Component.translatable(k + "unloaded", c.unloaded()));
            if (c.noRoom() > 0) line = line.copy().append(" ").append(Component.translatable(k + "no_room", c.noRoom()));
            Feedback.bar(player, Feedback.line(c.called() > 0 ? Feedback.Kind.DONE : Feedback.Kind.INFO, line));
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * Calls {@code player}'s companions to them (server side). A companion already within {@link CompanionRules#WHISTLE_NEAR}
     * blocks counts as called and stays where it is. The list's companions out in unloaded chunks are counted, never
     * loaded.
     */
    public static Calls call(MinecraftServer server, Player player) {
        int called = 0, stays = 0, other = 0, noRoom = 0, loaded = 0;
        for (CrystalCompanion c : owned(server, player.getUUID())) {
            loaded++;
            CompanionRules.Call rule = CompanionRules.whistle(c.role(), c.isOrderedToSit(), c.isLeashed(), c.level() == player.level(), true);
            switch (rule) {
                case CALL -> {
                    if (c.distanceTo(player) <= CompanionRules.WHISTLE_NEAR || c.callTo(player)) called++;
                    else noRoom++;
                }
                case STAYS -> stays++;
                case OTHER_DIMENSION -> other++;
                case UNLOADED -> { }
            }
        }
        int unloaded = Math.max(0, CompanionIds.get(server).aliveOwned(player.getUUID()) - loaded);
        return new Calls(called, stays, other, unloaded, noRoom);
    }

    /** {@code owner}'s companions out in loaded chunks, every dimension (old copies left out). */
    static List<CrystalCompanion> owned(MinecraftServer server, UUID owner) {
        List<CrystalCompanion> out = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels())
            out.addAll(level.getEntities(Companions.TYPE.get(), c -> c.isAlive() && !c.stale() && c.getOwnerReference() != null
                    && owner.equals(c.getOwnerReference().getUUID())));
        return out;
    }

    /** Sneak-use: each companion out with its role and where it is, then how many are in unloaded chunks. */
    static void list(MinecraftServer server, Player player) {
        String k = "msg.draconicascension.companion_whistle.";
        List<CrystalCompanion> all = owned(server, player.getUUID());
        Component name = new ItemStack(Companions.WHISTLE.get()).getHoverName();
        int unloaded = Math.max(0, CompanionIds.get(server).aliveOwned(player.getUUID()) - all.size());
        if (all.isEmpty() && unloaded == 0) {
            Feedback.chat(player, name, Feedback.Kind.INFO, k + "list.none");
            return;
        }
        for (CrystalCompanion c : all) {
            BlockPos p = c.blockPosition();
            Component role = Component.translatable("tooltip.draconicascension.crystal_companion.role." + c.role().id);
            Component where = c.level() == player.level()
                    ? Component.translatable(k + "list.here", p.getX(), p.getY(), p.getZ(), Math.round(c.distanceTo(player)))
                    : Component.translatable(k + "list.there", p.getX(), p.getY(), p.getZ(), c.level().dimension().identifier().toString());
            Feedback.chat(player, name, Component.translatable(k + "list.row", c.getDisplayName(), role, where));
        }
        if (unloaded > 0) Feedback.chat(player, name, Feedback.Kind.INFO, k + "list.unloaded", unloaded);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.companion_whistle.";
        var tips = new ShiftTooltip();
        tips.add(Component.translatable(k + "use").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "who").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "list").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
