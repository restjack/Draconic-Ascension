package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.disenchanter.DisenchantLogic;
import dev.restjack.draconicascension.disenchanter.DisenchanterBlock;
import dev.restjack.draconicascension.disenchanter.DisenchanterConfig;
import dev.restjack.draconicascension.disenchanter.DisenchanterTile;
import dev.restjack.draconicascension.ui.StatusBox;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
 * Jade lines for the Disenchanter (#499): its state in the screen's words (a Control stop in the Control panel's words,
 * as #497), the mode (#499 step 2: Pull, Split level or Drop level), step 3 its liquid XP tank and Feed Enchanter, what it works on (All or one enchantment), the plain books it holds, and the stored energy while pulls cost
 * energy. Runs after Jade's own energy line, so it can take that bar out (as the Repair Station's).
 */
final class DAJadeDisenchanter {
    private DAJadeDisenchanter() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "disenchanter");
    static final String KEY = "da_disenchanter";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, DisenchanterTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, DisenchanterBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof DisenchanterTile t)) return;
            CompoundTag c = new CompoundTag();
            c.putInt("st", t.state.get());
            c.putInt("rs", t.getRSMode().index); // a Control stop in the Control panel's words (#497)
            c.putBoolean("on", DisenchanterConfig.enabled());
            c.putString("target", t.target.get());
            if (!DisenchantLogic.pullsAll(t.tuning(), t.tier())) c.putBoolean("one", true); // #602: Drake, one a press
            c.putInt("mode", t.mode.get());
            c.putBoolean("auto", t.auto.get());
            c.putInt("books", t.books());
            c.putBoolean("xp", t.tuning().cost() != DisenchantLogic.CostType.ENERGY);
            if (t.tuning().cost() == DisenchantLogic.CostType.LIQUID_XP || t.xp.get() > 0) { // #499 step 3: the XP tank
                c.putLong("lx", t.xp.get());
                c.putLong("lc", t.xpCapacity());
            }
            if (t.feed.get()) c.putBoolean("feed", true);
            c.putLong("e", t.energy.getOPStored());
            c.putLong("m", t.energy.getMaxOPStored());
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
            DisenchantLogic.State st = DisenchantLogic.State.of(t.getIntOr("st", 0));
            if (st == DisenchantLogic.State.OFF) {
                tooltip.add(StatusBox.text(DisenchantLogic.offLine(t.getBooleanOr("on", true), t.getIntOr("rs", 0))));
            } else {
                ChatFormatting colour = switch (DisenchantLogic.colour(st)) {
                    case WORKING -> ChatFormatting.GREEN;
                    case WAITING -> ChatFormatting.GOLD;
                    default -> ChatFormatting.RED;
                };
                tooltip.add(Component.translatable("screen.draconicascension.disenchanter.state." + st.key()).withStyle(colour));
            }
            String target = t.getStringOr("target", "");
            Component what = target.isEmpty() ? Component.translatable(t.getBooleanOr("one", false)
                    ? "screen.draconicascension.disenchanter.target.one" : "screen.draconicascension.disenchanter.target.all")
                    : Component.translatable(enchantKey(target));
            DisenchantLogic.Mode mode = DisenchantLogic.Mode.of(t.getIntOr("mode", 0));
            tooltip.add(Component.translatable("screen.draconicascension.disenchanter.mode.now",
                    Component.translatable("screen.draconicascension.disenchanter.mode." + mode.key())).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("jade.draconicascension.disenchanter.target", what).withStyle(ChatFormatting.AQUA));
            if (t.getBooleanOr("auto", false))
                tooltip.add(Component.translatable("jade.draconicascension.disenchanter.auto").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jade.draconicascension.disenchanter.books", t.getIntOr("books", 0)).withStyle(ChatFormatting.GRAY));
            if (!t.getBooleanOr("xp", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            if (t.contains("lx")) tooltip.add(JadeLines.xp(t.getLongOr("lx", 0), t.getLongOr("lc", 0)));
            if (t.getBooleanOr("feed", false))
                tooltip.add(Component.translatable("jade.draconicascension.disenchanter.feed").withStyle(ChatFormatting.GRAY));
        }

        /** "minecraft:sharpness" to "enchantment.minecraft.sharpness", the key every enchantment's name uses. */
        static String enchantKey(String id) {
            int c = id.indexOf(':');
            return c < 0 ? "enchantment.minecraft." + id : "enchantment." + id.substring(0, c) + "." + id.substring(c + 1).replace('/', '.');
        }

        @Override
        public Identifier getUid() { return UID; }

        /** After Jade's own energy line (priority 1000), so it can be taken out. */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
