package dev.restjack.draconicascension.weave;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A Weave card (#80): the redstone card today. The settings live on the item ({@code weave_card} component), so a card
 * taken out of an I/O keeps them. Item, fluid and energy cards (#69 and later) become more items of this class with
 * their own {@code type}; the I/O asks the type what to do (only "redstone" exists in part 1).
 */
public class WeaveCard extends Item {
    public static final String REDSTONE = "redstone";
    public final String type;

    public WeaveCard(String type, Properties properties) {
        super(properties.stacksTo(16));
        this.type = type;
    }

    /**
     * One card's settings. target 0..5 = a side of the I/O (Direction ordinal), 6 + i = the I/O's remote target i;
     * colour = a dye id; Out only: threshold, toggle, pulse, delay.
     */
    public record Settings(int target, boolean out, int colour, boolean invert, int threshold, boolean toggle, int pulse, int delay) {
        public static final Settings DEFAULT = new Settings(0, false, DyeColor.RED.getId(), false, 0, false, 0, 0);

        public RedstoneChannels.Out outSettings() {
            return new RedstoneChannels.Out(invert, threshold, toggle, pulse, delay);
        }

        public boolean remote() {
            return target >= 6;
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
            return new Settings(Math.max(0, t.getIntOr("tg", 0)), t.getBooleanOr("out", false), Math.clamp(t.getIntOr("c", DEFAULT.colour), 0, 15),
                    t.getBooleanOr("inv", false), Math.clamp(t.getIntOr("th", 0), 0, 15), t.getBooleanOr("tog", false),
                    Math.clamp(t.getIntOr("pu", 0), 0, RedstoneChannels.MAX_PULSE), Math.clamp(t.getIntOr("de", 0), 0, RedstoneChannels.MAX_DELAY));
        }

        public Settings with(int target, boolean out, int colour) {
            return new Settings(target, out, colour, invert, threshold, toggle, pulse, delay);
        }
    }

    public static Settings settings(ItemStack stack) {
        CustomData d = stack.get(Weave.CARD_DATA.get());
        return d == null ? Settings.DEFAULT : Settings.load(d.copyTag());
    }

    public static void set(ItemStack stack, Settings s) {
        if (s.equals(Settings.DEFAULT)) stack.remove(Weave.CARD_DATA.get());
        else stack.set(Weave.CARD_DATA.get(), CustomData.of(s.save()));
    }

    /** "Side: North" / "Remote 2" for a target. */
    public static Component targetName(int target) {
        if (target < 6) return Component.translatable("weave.draconicascension.side." + Direction.values()[target].getSerializedName());
        return Component.translatable("weave.draconicascension.remote", target - 5);
    }

    public static Component colourName(int dye) {
        return Component.translatable("color.minecraft." + DyeColor.byId(dye).getName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.weave_card.";
        tooltip.accept(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        Settings s = settings(stack);
        tooltip.accept(Component.translatable(k + "settings", Component.translatable(k + (s.out() ? "out" : "in")), colourName(s.colour()),
                targetName(s.target())).withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable(k + "use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
