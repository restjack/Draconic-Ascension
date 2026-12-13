package dev.restjack.draconicascension.rift.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.compat.JadeLines;
import dev.restjack.draconicascension.compat.JadeText;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftCrystalBlock;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftDeviceBlock;
import dev.restjack.draconicascension.rift.RiftDeviceTile;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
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
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for every Rift block (#63): channel (in its colour), status, buffer / store, flow in and out, mode and
 * sides summary, redstone; with details (Shift): owner, fee, chunk loading, comparator. Lines the Rift screen also
 * shows use the screen's lang keys (#105). Jade loads this only
 * when installed. Text is sent as translation keys + values, so the player's language is used on a dedicated server.
 */
@WailaPlugin(DraconicAscension.MODID)
public class RiftJade implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift");
    static final String KEY = "da_rift";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, RiftCrystalTile.class);
        registration.registerBlockDataProvider(Data.INSTANCE, RiftDeviceTile.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, RiftCrystalBlock.class);
        registration.registerBlockComponent(Tip.INSTANCE, RiftDeviceBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            CompoundTag t = new CompoundTag();
            RiftChannel ch = null;
            if (accessor.getBlockEntity() instanceof RiftCrystalTile c) {
                ch = RiftEngine.INSTANCE.channel(c.channel());
                t.putString("st", c.status());
                t.putBoolean("on", c.online());
                t.putLong("e", c.storedOP());
                t.putLong("m", c.capOP());
                t.putLong("in", c.lastSent());
                t.putLong("out", c.lastGot());
                t.putLong("sin", c.faceIn());
                t.putLong("sout", c.faceOut());
                t.putInt("mode", c.mode());
                t.putLong("rate", c.rate());
                int push = 0, pull = 0;
                for (int i = 0; i < 6; i++) {
                    if (c.face(i) == RiftLogic.FACE_PUSH) push++;
                    if (c.face(i) == RiftLogic.FACE_PULL) pull++;
                }
                t.putInt("push", push);
                t.putInt("pull", pull);
                t.putString("owner", c.ownerName());
                t.putBoolean("load", c.chunkLoaded());
                t.putBoolean("up", c.upgrade());
                t.putInt("cmp", c.comparator());
                t.putInt("surge", c.surgeLeft());
                t.putInt("rs", c.redstone());
                if (c.isVoid()) {
                    t.putBoolean("void", true);
                    t.putLong("vcap", c.voidCap());
                    t.putLong("vlast", c.voidLast());
                    t.putLong("vavg", c.voidAvg());
                    t.putLong("vtotal", c.voidTotal());
                    t.remove("mode");
                    t.remove("m");
                }
            } else if (accessor.getBlockEntity() instanceof RiftDeviceTile d) {
                ch = RiftEngine.INSTANCE.channel(d.channel());
                t.putString("st", d.status());
                t.putBoolean("on", d.online());
                t.putInt("kind", d.kind());
                t.putBoolean("al", d.alarming());
                t.putString("owner", d.ownerName());
                t.putInt("cmp", d.comparator());
                t.putInt("rs", d.redstone());
            } else return;
            if (ch != null) {
                t.putString("ch", ch.name);
                t.putInt("col", ch.colour);
                t.putLong("cin", ch.flowIn);
                t.putLong("cout", ch.flowOut);
                t.putLong("fees", ch.feesPaid);
                long[] st = RiftEngine.INSTANCE.store(ch.id);
                t.putLong("cs", st[0]);
                t.putLong("cc", st[1]);
            }
            data.put(KEY, t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        private static final String P = "jade.draconicascension.rift.";
        /** The Rift screen's keys: Jade says the same as the screen (#105). */
        private static final String S = "screen.draconicascension.rift.";

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag f = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (f.isEmpty()) return;
            // Jade's generic energy bar reads the FE capability ("0 FE / 8.19k FE"); Rift shows its own OP lines instead
            tooltip.remove(snownee.jade.api.JadeIds.UNIVERSAL_ENERGY_STORAGE);
            if (f.contains("ch")) tooltip.add(JadeLines.channel(Component.literal(JadeText.fit(f.getStringOr("ch", ""), JadeText.MAX_CHARS)), f.getIntOr("col", -1)));
            else tooltip.add(JadeLines.noChannel(S + "no_channel"));
            // the HUD's wording for "forbidden" is too wide for a Jade row: Jade has its own shorter one
            String st = f.getStringOr("st", "no_channel");
            // the screen's status colours and icon (#101, #102)
            int rsCode = f.getIntOr("rs", 0); // #487: a redstone stop as the Control panel says it
            tooltip.add(StatusBox.paint(Component.translatable(st.equals("forbidden") ? S + "flow.forbidden" : RiftLogic.statusKey(st, rsCode)),
                    RiftLogic.statusState(st, rsCode)));
            if (f.contains("mode")) {
                tooltip.add(Component.translatable(P + "crystal", Component.translatable(S + "mode." + f.getIntOr("mode", 0)), s(f.getLongOr("rate", 0)))
                        .withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable(P + "crystal_sides", f.getIntOr("push", 0), f.getIntOr("pull", 0)).withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable(S + "flow.channel", opt(f.getLongOr("in", 0)), opt(f.getLongOr("out", 0))).withStyle(ChatFormatting.GRAY));
                if (f.getLongOr("sin", 0) > 0 || f.getLongOr("sout", 0) > 0)
                    tooltip.add(Component.translatable(S + "flow.faces", opt(f.getLongOr("sin", 0)), opt(f.getLongOr("sout", 0))).withStyle(ChatFormatting.GRAY));
            }
            if (f.contains("m") && f.getLongOr("m", 0) > 0)
                tooltip.add(Component.translatable(P + "buffer", s(f.getLongOr("e", 0)), s(f.getLongOr("m", 0))).withStyle(ChatFormatting.GOLD));
            if (f.getBooleanOr("al", false)) tooltip.add(Component.translatable("hud.draconicascension.rift.alarm").withStyle(ChatFormatting.RED));
            if (f.getBooleanOr("void", false)) {
                long cap = f.getLongOr("vcap", 0);
                tooltip.add(Component.translatable(P + "void", s(f.getLongOr("vlast", 0)), s(f.getLongOr("vavg", 0))).withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable(S + "void.cap", cap <= 0 ? Component.translatable(S + "void.unlimited") : Component.literal(opt(cap)))
                        .withStyle(ChatFormatting.DARK_PURPLE));
                if (accessor.showDetails()) tooltip.add(Component.translatable(S + "void.total", s(f.getLongOr("vtotal", 0))).withStyle(ChatFormatting.DARK_GRAY));
            }
            if (f.getIntOr("surge", 0) > 0) tooltip.add(Component.translatable(S + "surge.on", NumberFormat.duration(f.getIntOr("surge", 0))).withStyle(ChatFormatting.GREEN));
            // redstone last before the details (docs/ui/JADE.md, #162)
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(f.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails()) {
                if (f.contains("ch")) {
                    tooltip.add(Component.translatable(P + "channel", s(f.getLongOr("cin", 0)), s(f.getLongOr("cout", 0))).withStyle(ChatFormatting.DARK_GRAY));
                    if (f.getLongOr("fees", 0) > 0) tooltip.add(Component.translatable(P + "fees", s(f.getLongOr("fees", 0))).withStyle(ChatFormatting.DARK_GRAY));
                    if (f.getLongOr("cc", 0) > 0)
                        tooltip.add(Component.translatable(P + "store", s(f.getLongOr("cs", 0)), s(f.getLongOr("cc", 0))).withStyle(ChatFormatting.DARK_GRAY));
                }
                if (f.getBooleanOr("load", false)) tooltip.add(Component.translatable(S + "load.now").withStyle(ChatFormatting.DARK_GRAY));
                if (f.getBooleanOr("up", false)) tooltip.add(Component.translatable(S + "flow.upgrade").withStyle(ChatFormatting.DARK_GRAY));
                tooltip.add(Component.translatable(S + "msg.cmp", f.getIntOr("cmp", 0)).withStyle(ChatFormatting.DARK_GRAY));
                Component owner = JadeLines.ownerDetail(true, f.getStringOr("owner", ""));
                if (owner != null) tooltip.add(owner);
            }
        }

        private static String s(long v) {
            return NumberFormat.shortNum(v);
        }

        /** "4.1k OP/t": the screen's flow lines have no unit (their box header says "OP per tick"), Jade's need one. */
        private static String opt(long v) {
            return NumberFormat.opt(v);
        }

        @Override
        public Identifier getUid() { return UID; }

        /** After Jade's own energy line, so it can be taken out. */
        @Override
        public int getDefaultPriority() { return 10_000; }
    }
}
