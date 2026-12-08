package dev.restjack.draconicascension.weave;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The Weave Card: wireless In for a Weave I/O. Right-click a block (a lever, a daylight sensor) to have the card read
 * it, right-click the air to pick its colour, then right-click a Weave I/O to put it in. Blocks touching the I/O need
 * no card: each of its six sides has its own In / Out and colour in the screen. Later card types (#69 item, fluid,
 * energy) become more items of this class with their own {@code type}.
 */
public class WeaveCard extends Item {
    public static final String REDSTONE = "redstone";
    public final String type;

    public WeaveCard(String type, Properties properties) {
        super(properties.stacksTo(16));
        this.type = type;
    }

    /**
     * One side's (or wireless card's) settings. target 0..5 = a side of the I/O (Direction ordinal), 6 = wireless;
     * colour = a dye id; Out only: threshold, toggle, pulse, delay.
     */
    public record Settings(int target, boolean out, int colour, boolean invert, int threshold, boolean toggle, int pulse, int delay) {
        public static final int WIRELESS = 6;
        public static final Settings DEFAULT = new Settings(0, false, DyeColor.RED.getId(), false, 0, false, 0, 0);

        public RedstoneChannels.Out outSettings() {
            return new RedstoneChannels.Out(invert, threshold, toggle, pulse, delay);
        }

        public boolean remote() {
            return target >= WIRELESS;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("tg", target);
            t.putBoolean("out", out);
            t.putInt("c", colour);
            t.putBoolean("inv", invert);
            t.putInt("th", threshold);
            t.putBoolean("tog", toggle);
            t.putInt("pu", pulse);
            t.putInt("de", delay);
            return t;
        }

        public static Settings load(CompoundTag t) {
            return new Settings(Math.clamp(t.getIntOr("tg", 0), 0, WIRELESS), t.getBooleanOr("out", false), Math.clamp(t.getIntOr("c", DEFAULT.colour), 0, 15),
                    t.getBooleanOr("inv", false), Math.clamp(t.getIntOr("th", 0), 0, 15), t.getBooleanOr("tog", false),
                    Math.clamp(t.getIntOr("pu", 0), 0, RedstoneChannels.MAX_PULSE), Math.clamp(t.getIntOr("de", 0), 0, RedstoneChannels.MAX_DELAY));
        }

        public Settings with(int target, boolean out, int colour) {
            return new Settings(target, out, colour, invert, threshold, toggle, pulse, delay);
        }
    }

    /** What a card carries: the block it reads (null until set), its colour and Invert. */
    public record Remote(@Nullable GlobalPos at, int colour, boolean invert) {
        public static final Remote EMPTY = new Remote(null, DyeColor.RED.getId(), false);
    }

    public static Remote remote(ItemStack stack) {
        CustomData d = stack.get(Weave.CARD_DATA.get());
        if (d == null) return Remote.EMPTY;
        CompoundTag t = d.copyTag();
        GlobalPos at = null;
        Identifier dim = Identifier.tryParse(t.getStringOr("dim", ""));
        if (dim != null && t.contains("at")) at = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLongOr("at", 0)));
        return new Remote(at, Math.clamp(t.getIntOr("c", Remote.EMPTY.colour()), 0, 15), t.getBooleanOr("inv", false));
    }

    public static void setRemote(ItemStack stack, Remote r) {
        if (r.equals(Remote.EMPTY)) {
            stack.remove(Weave.CARD_DATA.get());
            return;
        }
        CompoundTag t = new CompoundTag();
        if (r.at() != null) {
            t.putString("dim", r.at().dimension().identifier().toString());
            t.putLong("at", r.at().pos().asLong());
        }
        t.putInt("c", r.colour());
        t.putBoolean("inv", r.invert());
        stack.set(Weave.CARD_DATA.get(), CustomData.of(t));
    }

    /** Right-click a block: the card reads it. A Weave crystal is left to its own click (the card goes in). */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.getBlockEntity(ctx.getClickedPos()) instanceof WeaveTile) return InteractionResult.PASS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) {
            Remote r = remote(stack);
            setRemote(stack, new Remote(GlobalPos.of(level.dimension(), ctx.getClickedPos().immutable()), r.colour(), r.invert()));
            sp.sendOverlayMessage(Component.translatable("msg.draconicascension.weave.card_set", level.getBlockState(ctx.getClickedPos()).getBlock().getName(),
                    colourName(r.colour())).withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    /** Right-click the air: next colour (sneak: previous), in channel order. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        Remote r = remote(stack);
        int at = Math.max(0, WeaveLogic.slotOf(r.colour()));
        int c = WeaveLogic.ORDER[Math.floorMod(at + (player.isShiftKeyDown() ? -1 : 1), WeaveLogic.COLOURS)];
        setRemote(stack, new Remote(r.at(), c, r.invert()));
        sp.sendOverlayMessage(Component.translatable("msg.draconicascension.weave.card_colour", colourName(c)).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }

    /** "North" / "Wireless" for a target. */
    public static Component targetName(int target) {
        if (target < 6) return Component.translatable("weave.draconicascension.side." + Direction.values()[target].getSerializedName());
        return Component.translatable("weave.draconicascension.wireless");
    }

    public static Component colourName(int dye) {
        return Component.translatable("color.minecraft." + DyeColor.byId(dye).getName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.weave_card.";
        tooltip.accept(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        Remote r = remote(stack);
        tooltip.accept(r.at() == null ? Component.translatable(k + "unset", colourName(r.colour())).withStyle(ChatFormatting.GOLD)
                : Component.translatable(k + "reads", r.at().pos().toShortString(), colourName(r.colour())).withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable(k + "use1").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(k + "use2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
