package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.quarry.QuarryAccess;
import dev.restjack.draconicascension.quarry.QuarryControllerBlock;
import dev.restjack.draconicascension.quarry.QuarryInfo;
import dev.restjack.draconicascension.quarry.QuarryInfoText;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryPartBlock;
import dev.restjack.draconicascension.quarry.QuarryPartTile;
import dev.restjack.draconicascension.quarry.QuarryTierText;
import dev.restjack.draconicascension.quarry.QuarryTile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Crystal Quarry (#511): the controller's state in the screen's words, the job's chunk ("chunk 3 / 12")
 * and the layer it mines, items held for want of room, and the stored energy (after Jade's own energy line, which it
 * takes out). A casing or the crystal says whether it is part of a formed quarry, and (#637) a formed one shows the
 * controller's lines too, since the controller is hidden inside the build. Part 5: the same lines as the Quarry
 * Remote and the overlay ({@link QuarryInfoText#lines}): what it stopped at, job %, time left, power per tick and storage
 * fill, for the owner, their team and ops.
 */
final class DAJadeQuarry {
    private DAJadeQuarry() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_quarry");
    static final Identifier PART_UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_quarry_part");
    static final String KEY = "da_quarry";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, QuarryTile.class);
        r.registerBlockDataProvider(Data.INSTANCE, QuarryPartTile.class); // #637: the formed controller's, on its casings and crystal
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, QuarryControllerBlock.class);
        r.registerBlockComponent(Part.INSTANCE, QuarryPartBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            QuarryTile t = accessor.getBlockEntity() instanceof QuarryTile q ? q
                    : accessor.getBlockEntity() instanceof QuarryPartTile ? Quarries.formedOf(accessor.getLevel(), accessor.getPosition()) : null; // #637
            if (t == null) return;
            CompoundTag c = new CompoundTag();
            c.putInt("st", t.state.get());
            if (t.jobOn.get()) {
                c.putInt("i", Math.min(t.index.get() + 1, t.total.get()));
                c.putInt("n", t.total.get());
                c.putInt("y", t.layer.get());
            }
            c.putInt("held", t.held.get());
            c.putLong("e", t.energy.getOPStored());
            c.putLong("m", t.energy.getMaxOPStored());
            c.putBoolean("free", QuarryMath.creative(t.tier()));
            if (t.redstone.get() != 0) c.putInt("rs", t.redstone.get()); // #515
            if (t.comparatorMode.get() != dev.restjack.draconicascension.quarry.QuarryComparator.JOB) c.putByte("cmp", (byte) t.comparatorMode.get()); // #520 option 8
            if (t.xp() > 0) c.putInt("xp", t.xp()); // #581
            boolean may = !(accessor.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp)
                    || t.mayUse(sp); // #584: as the access level allows
            if (may) c.put("r", t.screen.readout(true).save()); // part 5
            c.putByte("acc", (byte) t.access.get()); // #584: who may use it, and the owner (with Jade's details)
            c.putString("owner", t.owner.get() == null ? "" : t.owner.name());
            data.put(KEY, c);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // the stored line below says it
            if (accessor.getBlock() instanceof QuarryControllerBlock b) // #603: the tier, from the block (no server data)
                tooltip.add(Component.translatable("jade.draconicascension.quarry.controller.tier", tierWord(b.tier)).withStyle(ChatFormatting.GRAY));
            lines(tooltip, t, accessor);
        }

        /** The controller's lines from its server data {@code t}: on the controller, and (#637) on a formed casing or crystal. */
        static void lines(ITooltip tooltip, CompoundTag t, BlockAccessor accessor) {
            QuarryMath.State st = QuarryMath.State.of(t.getIntOr("st", 0));
            ChatFormatting colour = switch (QuarryMath.colour(st)) {
                case 0 -> ChatFormatting.GREEN;
                case 1 -> ChatFormatting.GOLD;
                default -> ChatFormatting.RED;
            };
            tooltip.add(Component.translatable("screen.draconicascension.quarry.state." + st.key()).withStyle(colour));
            if (t.contains("n")) {
                tooltip.add(Component.translatable("jade.draconicascension.quarry.chunk", t.getIntOr("i", 0), t.getIntOr("n", 0)).withStyle(ChatFormatting.AQUA));
                if (t.getIntOr("y", 0) != 0)
                    tooltip.add(Component.translatable("jade.draconicascension.quarry.layer", t.getIntOr("y", 0)).withStyle(ChatFormatting.GRAY));
            }
            CompoundTag r = t.getCompoundOrEmpty("r");
            if (!r.isEmpty()) QuarryInfoText.lines(QuarryInfo.Readout.load(r), t.getBooleanOr("free", false)).forEach(tooltip::add); // part 5
            else {
                int held = t.getIntOr("held", 0);
                if (held > 0) tooltip.add(Component.translatable("jade.draconicascension.quarry.held", held).withStyle(ChatFormatting.GOLD));
            }
            if (!t.getBooleanOr("free", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            Component xp = QuarryInfoText.xpLine(t.getIntOr("xp", 0)); // #581
            if (xp != null) tooltip.add(xp);
            if (t.contains("cmp")) // #520 option 8: only when it is not the default (Job progress)
                tooltip.add(Component.translatable("jade.draconicascension.quarry.comparator", Component.translatable("screen.draconicascension.quarry.comparator."
                        + dev.restjack.draconicascension.quarry.QuarryComparator.KEYS[dev.restjack.draconicascension.quarry.QuarryComparator.load(t.getByteOr("cmp", (byte) 0))]))
                        .withStyle(ChatFormatting.GRAY));
            Component rs = dev.restjack.draconicascension.ui.RedstoneButton.jadeLine( // #515: the Control mode (none when Always on)
                    dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails() && t.contains("acc")) // #584
                tooltip.add(Component.translatable("screen.draconicascension.quarry.access.line", Component.translatable("screen.draconicascension.quarry.access."
                        + QuarryAccess.KEYS[QuarryAccess.load(t.getByteOr("acc", (byte) QuarryAccess.DEFAULT))])).withStyle(ChatFormatting.DARK_GRAY));
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }

        /** After Jade's own energy line (priority 1000), so it can be taken out. */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }

    /** #603: the tier word ("Draconic") in the tier's colour. */
    static MutableComponent tierWord(int tier) {
        return Component.translatable("jade.draconicascension.quarry.tier." + QuarryTierText.name(tier)).withColor(QuarryTierText.colour(tier));
    }

    /** A casing or the crystal: part of a formed quarry (and its tier, #603) or not (the controller's synced state, read client side). */
    enum Part implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            QuarryTile c = Quarries.controllerNear(accessor.getLevel(), accessor.getPosition());
            boolean formed = c != null && c.isFormed();
            if (formed) { // #603: the tier in its colour (the controller is hidden inside the build)
                tooltip.add(Component.translatable("jade.draconicascension.quarry.part.formed_tier", tierWord(c.tier())).withStyle(ChatFormatting.GREEN));
                CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY); // #637: the controller's status, power and progress
                if (!t.isEmpty()) {
                    tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // the stored line says it
                    Tip.lines(tooltip, t, accessor);
                }
            } else tooltip.add(Component.translatable("jade.draconicascension.quarry.part.loose").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return PART_UID; }

        /** Late like the controller's tip (JadeWordsTest checks every tip in a file that takes out the energy bar). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
