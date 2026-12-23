package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.Feedback;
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
 * <p>#189: Weave Threads replace the cards. The items stay registered (old stacks keep loading) but have no recipe
 * and no creative tab entry; a card clicked on an I/O, or found in an old save, becomes a thread
 * ({@link WeaveThreadOps#insert}, {@link WeaveThreads#cardEnd}). Its settings record ({@link Settings}) is still the side's.
 */
public class WeaveCard extends Item {
    public static final String REDSTONE = "redstone", ITEM = "item", FLUID = "fluid";
    /** #81: the energy type's kind (sides and threads only; there is no energy card item). */
    public static final String ENERGY = "energy";
    public final String type;

    /** Moves items or fluids (#69), not redstone power. */
    public boolean moves() {
        return !type.equals(REDSTONE);
    }

    public boolean fluid() {
        return type.equals(FLUID);
    }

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

    /**
     * What a card carries: the block it reads (null until set), its colour and Invert, the face of that block it works
     * on (the face that was clicked; item and fluid cards, #69 / #182) and their settings ({@link Flow}).
     */
    public record Remote(@Nullable GlobalPos at, int colour, boolean invert, int face, Flow flow) {
        public static final Remote EMPTY = new Remote(null, DyeColor.RED.getId(), false, 1, Flow.DEFAULT);

        public Remote(@Nullable GlobalPos at, int colour, boolean invert) {
            this(at, colour, invert, 1, Flow.DEFAULT);
        }

        public Remote with(@Nullable GlobalPos at, int colour, boolean invert) {
            return new Remote(at, colour, invert, face, flow);
        }
    }

    /**
     * An item or fluid card's settings (#69): mode ({@link WeaveLogic#IN}, OUT or STOCK), priority, round-robin, how
     * much Stock keeps (items, or mB), and its filter (shared syntax, {@code ui.FilterList}: ids, @mod, #tag).
     */
    public record Flow(int mode, int priority, boolean roundRobin, int stock, int filterMode, java.util.List<String> filter) {
        public static final Flow DEFAULT = new Flow(WeaveLogic.IN, 0, false, 64, 0, java.util.List.of());
        public static final int STOCK_MAX = 1_000_000;

        public Flow {
            mode = Math.clamp(mode, 0, 2);
            priority = Math.clamp(priority, -WeaveLogic.PRIORITY_MAX, WeaveLogic.PRIORITY_MAX);
            stock = Math.clamp(stock, 1, STOCK_MAX);
            filterMode = Math.clamp(filterMode, 0, 2);
            filter = java.util.List.copyOf(filter.size() > WeaveLogic.CARD_FILTER_MAX ? filter.subList(0, WeaveLogic.CARD_FILTER_MAX) : filter);
        }

        public Flow withMode(int m) { return new Flow(m, priority, roundRobin, stock, filterMode, filter); }
        public Flow withPriority(int p) { return new Flow(mode, p, roundRobin, stock, filterMode, filter); }
        public Flow withRoundRobin(boolean r) { return new Flow(mode, priority, r, stock, filterMode, filter); }
        public Flow withStock(int n) { return new Flow(mode, priority, roundRobin, n, filterMode, filter); }
        public Flow withFilterMode(int m) { return new Flow(mode, priority, roundRobin, stock, m, filter); }
        public Flow withFilter(java.util.List<String> f) { return new Flow(mode, priority, roundRobin, stock, filterMode, f); }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("m", mode);
            t.putInt("p", priority);
            t.putBoolean("rr", roundRobin);
            t.putInt("n", stock);
            t.putInt("fm", filterMode);
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (String e : filter) l.add(net.minecraft.nbt.StringTag.valueOf(e));
            t.put("f", l);
            return t;
        }

        public static Flow load(CompoundTag t) {
            java.util.List<String> f = new java.util.ArrayList<>();
            t.getList("f").ifPresent(l -> { for (int i = 0; i < l.size(); i++) l.getString(i).ifPresent(f::add); });
            return new Flow(t.getIntOr("m", DEFAULT.mode), t.getIntOr("p", 0), t.getBooleanOr("rr", false), t.getIntOr("n", DEFAULT.stock),
                    t.getIntOr("fm", 0), f);
        }
    }

    public static Remote remote(ItemStack stack) {
        CustomData d = stack.get(Weave.CARD_DATA.get());
        if (d == null) return Remote.EMPTY;
        CompoundTag t = d.copyTag();
        GlobalPos at = null;
        Identifier dim = Identifier.tryParse(t.getStringOr("dim", ""));
        if (dim != null && t.contains("at")) at = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLongOr("at", 0)));
        return new Remote(at, Math.clamp(t.getIntOr("c", Remote.EMPTY.colour()), 0, 15), t.getBooleanOr("inv", false),
                Math.clamp(t.getIntOr("face", 1), 0, 5), Flow.load(t.getCompoundOrEmpty("fl")));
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
        t.putInt("face", r.face());
        if (!r.flow().equals(Flow.DEFAULT)) t.put("fl", r.flow().save());
        stack.set(Weave.CARD_DATA.get(), CustomData.of(t));
    }

    /** Right-click a block: the card reads it. A Weave crystal is left to its own click (the card goes in). */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.getBlockEntity(ctx.getClickedPos()) instanceof WeaveTile) return InteractionResult.PASS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) {
            Remote r = remote(stack);
            // item and fluid cards work on the face that was clicked (#182: changed later in the I/O's screen)
            setRemote(stack, new Remote(GlobalPos.of(level.dimension(), ctx.getClickedPos().immutable()), r.colour(), r.invert(),
                    ctx.getClickedFace().ordinal(), r.flow()));
            if (moves()) Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.card_set_face", level.getBlockState(ctx.getClickedPos()).getBlock().getName(),
                    Component.translatable("weave.draconicascension.side." + ctx.getClickedFace().getSerializedName()), colourName(r.colour()));
            else Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.card_set", level.getBlockState(ctx.getClickedPos()).getBlock().getName(),
                    colourName(r.colour()));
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
        setRemote(stack, r.with(r.at(), c, r.invert()));
        Feedback.bar(sp, Feedback.Kind.ROW, "msg.draconicascension.weave.card_colour", colourName(c));
        return InteractionResult.SUCCESS;
    }

    /** "North" / "Wireless" for a target. */
    public static Component targetName(int target) {
        if (target < 6) return Component.translatable("weave.draconicascension.side." + Direction.values()[target].getSerializedName());
        return Component.translatable("weave.draconicascension.wireless");
    }

    /** #187: "64 items", "4 B", "250 mB": an amount as the screen, Jade and the guide say it. */
    public static Component amount(boolean fluid, int n) {
        String k = "screen.draconicascension.weave.unit.";
        if (!fluid) return Component.translatable(k + "items", n);
        return WeaveSides.buckets(n) ? Component.translatable(k + "b", n / 1000) : Component.translatable(k + "mb", n);
    }

    /** #187: "64 items/10 ticks" for one end at {@code speed} on a crystal of {@code tier}. */
    public static Component rate(boolean fluid, int tier, int speed) {
        return Component.translatable("screen.draconicascension.weave.rate", amount(fluid, WeaveSides.perMove(fluid, tier, speed)));
    }

    /** #187: "64 items / 10 ticks · 128 items/s" (the Speed window and Jade). */
    public static Component rateFull(boolean fluid, int tier, int speed) {
        return Component.translatable("screen.draconicascension.weave.rate.full", amount(fluid, WeaveSides.perMove(fluid, tier, speed)),
                amount(fluid, WeaveSides.perSecond(fluid, tier, speed)));
    }

    /** #187: "Items", "Fluids", "Redstone" (#81: "Energy") for a type. */
    public static Component typeName(int type) {
        return Component.translatable("screen.draconicascension.weave.tab." + (type == WeaveSides.ITEMS ? "items" : type == WeaveSides.FLUIDS ? "fluids"
                : type == WeaveSides.ENERGY ? "energy" : "redstone"));
    }

    /** #81: "20,000 RF" per move (the unit from the lang token, #301). */
    public static Component energyAmount(long n) {
        return Component.translatable("screen.draconicascension.weave.unit.energy", dev.restjack.draconicascension.ui.NumberFormat.full(n));
    }

    /** #81: "20,000 RF/10 ticks" for an energy end ({@code base}: the crystal's energy per move at Max). */
    public static Component energyRate(int base, int speed) {
        return Component.translatable("screen.draconicascension.weave.rate", energyAmount(WeaveSides.perMoveEnergy(base, speed)));
    }

    /** #81: "20,000 RF / 10 ticks · 40,000 RF/s". */
    public static Component energyRateFull(int base, int speed) {
        int n = WeaveSides.perMoveEnergy(base, speed);
        return Component.translatable("screen.draconicascension.weave.rate.full", energyAmount(n), energyAmount((long) n * WeaveSides.MOVES_PER_SECOND));
    }

    public static Component colourName(int dye) {
        return Component.translatable("color.minecraft." + DyeColor.byId(dye).getName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = fluid() ? "tooltip.draconicascension.weave_fluid_card." : moves() ? "tooltip.draconicascension.weave_item_card."
                : "tooltip.draconicascension.weave_card.";
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        Remote r = remote(stack);
        tips.add(r.at() == null ? Component.translatable(k + "unset", colourName(r.colour())).withStyle(ChatFormatting.GOLD)
                : moves() ? Component.translatable(k + "reads", r.at().pos().toShortString(),
                        Component.translatable("weave.draconicascension.side." + Direction.values()[r.face()].getSerializedName()), colourName(r.colour())).withStyle(ChatFormatting.AQUA)
                : Component.translatable(k + "reads", r.at().pos().toShortString(), colourName(r.colour())).withStyle(ChatFormatting.AQUA));
        tips.detail(Component.translatable(k + "use1").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable(k + "use2").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tooltip);
    }
}
