package dev.restjack.draconicascension.laserdrill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The Laser Drill's Filter module on the item (#375 part 4): the rules ({@link LaserFilter}, plain Java) saved as the
 * drill's {@code laser_drill_filter} component, matched against real drops, changed by the filter screen's edits and
 * opened from the strip. Rules stay on the drill when the module comes out, and go through fusion.
 */
public final class LaserFilters {
    private LaserFilters() {}

    static final Codec<LaserFilter.Rule> RULE_CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.INT.fieldOf("slot").forGetter(LaserFilter.Rule::slot),
            Codec.STRING.fieldOf("item").forGetter(LaserFilter.Rule::item),
            Codec.STRING.optionalFieldOf("tag", "").forGetter(LaserFilter.Rule::tag),
            Codec.INT.optionalFieldOf("action", LaserFilter.VOID).forGetter(LaserFilter.Rule::action)
    ).apply(b, LaserFilter.Rule::new));
    /** Saved by name; a missing field takes its default, so later parts can add more. */
    public static final Codec<LaserFilter.Filter> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.BOOL.optionalFieldOf("on", LaserFilter.Filter.DEFAULT.on()).forGetter(LaserFilter.Filter::on),
            Codec.INT.optionalFieldOf("other", LaserFilter.Filter.DEFAULT.other()).forGetter(LaserFilter.Filter::other),
            RULE_CODEC.listOf().optionalFieldOf("rules", List.of()).forGetter(LaserFilter.Filter::rules)
    ).apply(b, (on, other, rules) -> new LaserFilter.Filter(on, other, rules).clamped()));
    static final StreamCodec<RegistryFriendlyByteBuf, LaserFilter.Rule> RULE_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LaserFilter.Rule::slot, ByteBufCodecs.stringUtf8(LaserFilter.MAX_ID), LaserFilter.Rule::item,
            ByteBufCodecs.stringUtf8(LaserFilter.MAX_ID), LaserFilter.Rule::tag, ByteBufCodecs.VAR_INT, LaserFilter.Rule::action, LaserFilter.Rule::new);
    static final StreamCodec<RegistryFriendlyByteBuf, LaserFilter.Filter> STREAM = StreamCodec.composite(
            ByteBufCodecs.BOOL, LaserFilter.Filter::on, ByteBufCodecs.VAR_INT, LaserFilter.Filter::other,
            RULE_STREAM.apply(ByteBufCodecs.list(LaserFilter.MAX_SLOTS)), LaserFilter.Filter::rules,
            (on, other, rules) -> new LaserFilter.Filter(on, other, rules).clamped());

    /** The drill's filter (the default on a new drill: on, everything else the usual way, no boxes). */
    public static LaserFilter.Filter filter(ItemStack drill) {
        return drill.getOrDefault(LaserDrills.FILTER.get(), LaserFilter.Filter.DEFAULT).clamped();
    }

    public static void setFilter(ItemStack drill, LaserFilter.Filter f) {
        drill.set(LaserDrills.FILTER.get(), f.clamped());
    }

    // ------------------------------------------------------------------ matching

    /** Does {@code rule} name {@code stack}: the same item, or the item has the rule's tag. */
    public static boolean matches(LaserFilter.Rule rule, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (rule.isTag()) {
            Identifier id = Identifier.tryParse(rule.tag());
            return id != null && stack.is(TagKey.create(Registries.ITEM, id));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(rule.item());
    }

    /** What happens to {@code stack} ({@link LaserFilter#KEEP}, {@code VOID} or {@code CHEST}) on a drill of {@code tier}. */
    public static int decide(LaserFilter.Filter f, int tier, ItemStack stack) {
        return LaserFilter.decide(f, LaserFilter.slots(tier), r -> matches(r, stack));
    }

    /** The drops split by the filter: Void ones gone, the rest into {@code keep} or {@code chest}. Returns the voided count. */
    static int split(LaserFilter.Filter f, int tier, List<ItemStack> items, List<ItemStack> keep, List<ItemStack> chest) {
        int voided = 0;
        for (ItemStack s : items) {
            switch (decide(f, tier, s)) {
                case LaserFilter.VOID -> voided += s.getCount();
                case LaserFilter.KEEP -> keep.add(s);
                default -> chest.add(s);
            }
        }
        return voided;
    }

    // ------------------------------------------------------------------ the item behind a rule

    /** The item a rule shows ({@link Items#AIR} when the id is gone). */
    public static Item item(LaserFilter.Rule r) {
        Identifier id = Identifier.tryParse(r.item());
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
    }

    /** An item's tags, as the box steps through them ({@link LaserFilter#sortTags}). */
    public static List<String> tags(Item item) {
        List<String> out = new ArrayList<>();
        Holder<Item> h = BuiltInRegistries.ITEM.wrapAsHolder(item);
        h.tags().forEach(t -> out.add(t.location().toString()));
        return LaserFilter.sortTags(out);
    }

    /** The rule's shown name: the item's name, or "Tag: c:ores". */
    public static Component name(LaserFilter.Rule r) {
        if (r.isTag()) return Component.translatable("ui.draconicascension.filter.kind.tag", r.tag());
        return new ItemStack(item(r)).getHoverName();
    }

    // ------------------------------------------------------------------ edits from the screen

    /** Edits (the first value of {@link LaserFilterMenu}'s packet). */
    public static final int E_SET = 0, E_CLEAR = 1, E_ACTION = 2, E_TAG = 3, E_ON = 4, E_PRESET = 5, E_CLEAR_ALL = 6, E_OTHER = 7;

    /**
     * One edit to a drill's filter (server; GameTests call it too). {@code slot} is the box, {@code value} the action, the
     * step for {@link #E_TAG} (1 or -1) or 0 / 1 for {@link #E_ON}, {@code id} the item for {@link #E_SET}. False when
     * nothing changed (no drill, a box the tier lacks, an empty box, an unknown item).
     */
    public static boolean edit(ItemStack drill, int edit, int slot, int value, String id) {
        if (!(drill.getItem() instanceof LaserDrillItem d)) return false;
        int slots = LaserFilter.slots(d.tier);
        LaserFilter.Filter f = filter(drill), next = null;
        LaserFilter.Rule r = slot >= 0 && slot < slots ? f.rule(slot) : null;
        switch (edit) {
            case E_SET -> {
                Identifier item = Identifier.tryParse(id == null ? "" : id);
                if (item != null && BuiltInRegistries.ITEM.getOptional(item).filter(i -> i != Items.AIR).isPresent())
                    next = LaserFilter.set(f, slots, slot, item.toString());
            }
            case E_CLEAR -> next = r == null ? null : f.without(slot);
            case E_ACTION -> next = r == null || value < 0 || value >= LaserFilter.ACTIONS ? null : f.with(new LaserFilter.Rule(slot, r.item(), r.tag(), value));
            case E_TAG -> {
                if (r != null) {
                    List<String> tags = tags(item(r));
                    String t = LaserFilter.nextTag(r.tag(), tags, value < 0 ? -1 : 1);
                    if (!t.equals(r.tag())) next = f.with(new LaserFilter.Rule(slot, r.item(), t, r.action()));
                }
            }
            case E_ON -> next = f.withOn(value != 0);
            case E_PRESET -> next = LaserFilter.preset(f, slots);
            case E_CLEAR_ALL -> next = f.rules().isEmpty() ? null : f.cleared();
            case E_OTHER -> next = value < 0 || value >= LaserFilter.ACTIONS ? null : f.withOther(value);
            default -> {}
        }
        if (next == null || next.equals(f)) return false;
        setFilter(drill, next);
        return true;
    }

    // ------------------------------------------------------------------ the screen

    /**
     * Opens the filter screen for the drill in {@code hand} (the strip's Filter tile, Shift + click). False without a
     * drill or a Filter module there.
     */
    public static boolean open(ServerPlayer p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (!(stack.getItem() instanceof LaserDrillItem) || !LaserModules.fitted(stack).filter()) return false;
        int h = hand == InteractionHand.MAIN_HAND ? 0 : 1;
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new LaserFilterMenu(id, inv, h),
                Component.translatable("screen.draconicascension.laser_filter.title", stack.getHoverName())), buf -> buf.writeByte(h));
        return true;
    }
}
