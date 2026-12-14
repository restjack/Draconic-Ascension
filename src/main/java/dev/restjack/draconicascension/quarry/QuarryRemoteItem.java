package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.api.hud.IHudItem;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.LocateWaypoint;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * #511 part 5: the Quarry Remote. Sneak and use it on a Quarry Controller (or any of its parts) to link it; while it is
 * held, Brandon's Core's item HUD shows the linked quarry's state, job %, time left, power per tick and storage fill
 * ({@link QuarryInfoText#lines}), asked from the server once a second ({@link QuarryNet}). It reads from any distance and any
 * dimension, for free: it only looks. A quarry whose chunk is not loaded shows the last reading the server has, with its
 * age. Use it in the air: a map waypoint of the working chunk in chat (the form JourneyMap turns into a waypoint, as
 * Locate does). Only the owner, their team and ops see the details; others see the state.
 * <p>
 * Held (or a Shield Gauntlet held) while looking at the quarry, the multiblock's own HUD shows the same lines
 * ({@link QuarryControllerBlock}, {@link QuarryPartBlock}).
 */
public class QuarryRemoteItem extends Item implements IHudItem {
    public QuarryRemoteItem(Properties properties) {
        super(properties);
    }

    /** The linked quarry: its dimension id and the controller's position. */
    public record Link(String dim, BlockPos pos) {}

    public static @Nullable Link link(ItemStack stack) {
        CustomData d = stack.get(Quarries.REMOTE_LINK.get());
        if (d == null) return null;
        CompoundTag t = d.copyTag();
        String dim = t.getStringOr("dim", "");
        if (dim.isEmpty()) return null;
        return new Link(dim, new BlockPos(t.getIntOr("x", 0), t.getIntOr("y", 0), t.getIntOr("z", 0)));
    }

    public static void setLink(ItemStack stack, @Nullable Link link) {
        if (link == null) {
            stack.remove(Quarries.REMOTE_LINK.get());
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putString("dim", link.dim());
        t.putInt("x", link.pos().getX());
        t.putInt("y", link.pos().getY());
        t.putInt("z", link.pos().getZ());
        stack.set(Quarries.REMOTE_LINK.get(), CustomData.of(t));
    }

    /** Sneak + use on a quarry's controller or part: links (the owner, their team or an op). */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        QuarryTile t = level.getBlockEntity(ctx.getClickedPos()) instanceof QuarryTile q ? q : Quarries.controllerNear(level, ctx.getClickedPos());
        if (t == null) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        String k = "msg.draconicascension.quarry.remote.";
        if (t.owner.get() != null && !TeamAccess.mayEdit(t.owner.get(), sp)) {
            Feedback.bar(sp, TeamAccess.blocked(t.owner.name()));
            return InteractionResult.CONSUME;
        }
        BlockPos p = t.getBlockPos();
        setLink(ctx.getItemInHand(), new Link(level.dimension().identifier().toString(), p.immutable()));
        Feedback.bar(sp, Feedback.Kind.DONE, k + "linked", p.getX(), p.getY(), p.getZ());
        return InteractionResult.CONSUME;
    }

    /** Use in the air: the working chunk (or the quarry with no job) as a map waypoint in chat. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        Link link = link(stack);
        String k = "msg.draconicascension.quarry.remote.";
        if (link == null) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "not_linked");
            return InteractionResult.CONSUME;
        }
        QuarryInfo.Readout r = QuarryNet.remoteReadout(sp, link).orElse(null);
        BlockPos at = link.pos();
        if (r != null && r.full() && r.job() && r.percent() < 100) at = new BlockPos((r.cx() << 4) + 8, link.pos().getY(), (r.cz() << 4) + 8);
        Component name = Component.translatable(k + (at.equals(link.pos()) ? "point.quarry" : "point.chunk"));
        Feedback.chat(sp, stack.getHoverName(), Component.translatable(k + "waypoint", name)
                .append(" ").append(Component.literal(LocateWaypoint.text(name.getString(), at.getX(), at.getY(), at.getZ(), link.dim()))
                        .withStyle(ChatFormatting.AQUA)));
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.quarry_remote.";
        Link l = link(stack);
        tips.add((l == null ? Component.translatable(k + "none")
                : Component.translatable(k + "linked", l.pos().getX(), l.pos().getY(), l.pos().getZ(), l.dim())).withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable(k + "info").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "link").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "waypoint").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "overlay").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }

    // ------------------------------------------------------------------ item HUD (client)

    @Override
    public void generateHudText(ItemStack stack, Player player, List<Component> lines) {
        String k = "info.draconicascension.quarry.";
        lines.add(stack.getHoverName().copy().withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        Link l = link(stack);
        if (l == null) {
            lines.add(Component.translatable(k + "remote.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(Component.translatable(k + "remote.at", l.pos().getX(), l.pos().getY(), l.pos().getZ()).withStyle(ChatFormatting.GRAY));
        QuarryNet.askIfDue(l.dim(), l.pos(), true);
        hudLines(QuarryNet.heard(l.dim(), l.pos()), lines);
    }

    /** The lines for what the client heard: "Reading...", "No news", or the state and the details. */
    static void hudLines(QuarryNet.@Nullable Heard heard, List<Component> lines) {
        String k = "info.draconicascension.quarry.";
        if (heard == null) {
            lines.add(Component.translatable(k + "reading").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        QuarryInfo.Readout r = heard.readout();
        if (r == null) {
            lines.add(Component.translatable(k + "no_news").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(QuarryInfoText.stateLine(r));
        lines.addAll(QuarryInfoText.lines(r, r.opPerTick() == 0 && r.job()));
    }
}
