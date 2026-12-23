package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.weave.WeaveBlock;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLinkChannels;
import dev.restjack.draconicascension.weave.WeaveStrands;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import java.util.List;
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
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Weave Relay, Weave I/O and Weave Tap (#80, #185; a side's item and fluid parts after its cards), in the shared line order of {@code docs/ui/JADE.md} (#138):
 * the screen's status line first; then the key values (links and crystal count, each wireless card, then each side
 * direction that is on with its colour, type and value or speed (#187): aqua while it carries a signal, grey at 0, red when it can't work, gold
 * while the clock guard holds it); then
 * the network name (grey, like a mode); with details the strength of each colour that is on and the owner last (dark
 * grey). The Weave uses no power, so there is no stored line; #487: an I/O's Control shows after the network name (not
 * for Always on). Names only for
 * the owner, their team or an op; strangers see counts and values.
 */
@WailaPlugin(DraconicAscension.MODID)
public class DAJadeWeave implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "weave_crystal");
    /** #189: the threads on a machine (any block with a block entity a Weave Thread goes to). */
    static final Identifier THREAD_UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "weave_thread");
    private static final String KEY = "da_weave", THREAD_KEY = "da_weave_thread";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, WeaveTile.class);
        registration.registerBlockDataProvider(ThreadData.INSTANCE, net.minecraft.world.level.block.entity.BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, WeaveBlock.class);
        registration.registerBlockComponent(ThreadTip.INSTANCE, net.minecraft.world.level.block.Block.class);
    }

    /** #189: each thread from a Weave I/O or Tap to this block: {crystal block id index, type, dir, colour, face, broken} and the crystal names. */
    enum ThreadData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof WeaveTile) return;
            List<int[]> rows = WeaveTile.threadsOnto(accessor.getLevel(), accessor.getPosition());
            CompoundTag tag = new CompoundTag();
            // #669: a block with a built-in crystal linked to a Relay: "Woven: linked to <Relay>"
            var b = dev.restjack.draconicascension.weave.WeaveBuiltIns.at(accessor.getLevel(), accessor.getPosition());
            if (b != null && b.weaveRelay() != null) {
                WeaveTile r = dev.restjack.draconicascension.weave.WeaveBuiltIns.relayOf(accessor.getLevel(), accessor.getPosition(), b);
                boolean all = r != null && accessor.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp && r.seesAll(sp);
                tag.putString("wv", r == null ? "" : r.getBlockState().getBlock().getDescriptionId());
                tag.putString("wvn", all ? r.networkName() : "");
                tag.putBoolean("wvoff", !dev.restjack.draconicascension.weave.WeaveBuiltIns.enabled());
            }
            if (rows.isEmpty() && !tag.contains("wv")) return;
            if (!rows.isEmpty()) tag.putIntArray("r", rows.stream().flatMapToInt(java.util.Arrays::stream).toArray());
            data.put(THREAD_KEY, tag);
        }

        @Override
        public Identifier getUid() { return THREAD_UID; }
    }

    /** #189: "Thread from Weave I/O: Red items in (top)", one line per thread end (up to four; the rest with details). */
    enum ThreadTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag f = accessor.getServerData().getCompoundOrEmpty(THREAD_KEY);
            int[] r = f.getIntArray("r").orElse(new int[0]);
            String k = "jade.draconicascension.weave.";
            if (f.contains("wv")) { // #669
                String relay = f.getStringOr("wv", ""), net = f.getStringOr("wvn", "");
                Component to = relay.isEmpty() ? Component.translatable(k + "woven.unloaded") : Component.translatable(relay);
                if (!net.isEmpty()) to = to.copy().append(" \"" + net + "\"");
                tooltip.add(Component.translatable(k + "woven", to).withStyle(f.getBooleanOr("wvoff", false) ? ChatFormatting.GRAY : JadeLines.FLOW_COLOUR));
                if (f.getBooleanOr("wvoff", false)) tooltip.add(Component.translatable(k + "woven.off").withStyle(ChatFormatting.GRAY));
            }
            int shown = 0, n = r.length / 6;
            for (int i = 0; i + 5 < r.length; i += 6) {
                if (shown >= 4 && !accessor.showDetails()) {
                    tooltip.add(Component.translatable(k + "threads.more", n - shown).withStyle(ChatFormatting.GRAY));
                    break;
                }
                shown++;
                Component from = Component.translatable(r[i] == 1 ? "jade.draconicascension.weave.from.tap" : "jade.draconicascension.weave.from.io");
                Component line = Component.translatable(k + "thread.on", from, WeaveCard.colourName(Math.clamp(r[i + 3], 0, 15)),
                        WeaveCard.typeName(Math.clamp(r[i + 1], 0, WeaveSides.TYPES - 1)), Component.translatable("screen.draconicascension.weave." + (r[i + 2] == WeaveSides.OUT ? "in" : "out")),
                        Component.translatable("weave.draconicascension.face." + Math.clamp(r[i + 4], 0, 5)));
                if (r[i + 5] != 0) line = Component.translatable(k + (r[i + 5] == 2 ? "protected" : "broken"), line); // #192: 2 protected
                tooltip.add(line.copy().withStyle(r[i + 5] != 0 ? ChatFormatting.RED : JadeLines.FLOW_COLOUR));
            }
        }

        @Override
        public Identifier getUid() { return THREAD_UID; }
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof WeaveTile t)) return;
            boolean all = accessor.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp && t.seesAll(sp);
            CompoundTag tag = new CompoundTag();
            tag.putString("st", JadeLines.pack(t.statusLine()));
            tag.putString("owner", t.ownerName());
            if (t.io()) tag.putInt("rs", t.redstone()); // #487: the Control
            if (all) tag.putString("name", t.networkName());
            tag.putInt("links", t.linkCount()); // #669: built-in blocks too
            tag.putInt("net", t.netSize());
            tag.putIntArray("ch", t.channels());
            tag.putInt("tier", t.tier());
            tag.putInt("epm", dev.restjack.draconicascension.weave.WeaveConfig.energyPerMove(t.tier(), t.creative())); // #81
            tag.putInt("efar", t.energyFarCount()); // #228: energy ends whose partner is over a link
            // #187: each side direction that is on: type, side, dir, colour, value, broken, held, speed
            tag.putIntArray("parts", t.sideParts().stream().flatMapToInt(java.util.Arrays::stream).toArray());
            // #189: each thread end that is on: type, thread, dir, colour, value, broken, speed, face, dx, dy, dz
            tag.putIntArray("th", t.threadParts().stream().flatMapToInt(java.util.Arrays::stream).toArray());
            List<String> tb = new ArrayList<>();
            for (int[] p : t.threadParts()) {
                net.minecraft.core.BlockPos at = t.getBlockPos().offset(p[8], p[9], p[10]);
                tb.add(accessor.getLevel().isLoaded(at) ? accessor.getLevel().getBlockState(at).getBlock().getDescriptionId() : "");
            }
            net.minecraft.nbt.ListTag names = new net.minecraft.nbt.ListTag();
            for (String b : tb) names.add(net.minecraft.nbt.StringTag.valueOf(b));
            tag.put("thb", names);
            if (t.logicSlots() > 0) { // #670: the logic cards: settings, what each reads, its output and state
                tag.putInt("lgs", t.logicSlots());
                tag.putIntArray("lg", t.logicParts());
            }
            // #188: each link: dx, dy, dz, the strand count, then type, colour, flags each (ab = from this crystal)
            List<Integer> lk = new ArrayList<>();
            net.minecraft.core.BlockPos me = t.getBlockPos();
            for (net.minecraft.core.BlockPos p : t.links()) {
                List<WeaveLinkChannels.Strand> s = WeaveStrands.on(accessor.getLevel(), me, p);
                lk.addAll(List.of(p.getX() - me.getX(), p.getY() - me.getY(), p.getZ() - me.getZ(), s.size()));
                for (int v : WeaveStrands.pack(s)) lk.add(v);
            }
            tag.putIntArray("lk", lk.stream().mapToInt(Integer::intValue).toArray());
            data.put(KEY, tag);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag f = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (f.isEmpty()) return;
            String k = "jade.draconicascension.weave.";
            // 1. state
            Component state = JadeLines.state(f.getStringOr("st", ""));
            if (state != null) tooltip.add(state);
            // 3. key values: links, then each side or card that is In or Out
            tooltip.add(Component.translatable(k + "links", f.getIntOr("links", 0), f.getIntOr("net", 1)).withStyle(ChatFormatting.GRAY));
            links(tooltip, accessor, f.getIntArray("lk").orElse(new int[0]));
            int tier = f.getIntOr("tier", 0);
            int epm = f.getIntOr("epm", dev.restjack.draconicascension.weave.WeaveConfig.energyPerMove(tier, false)); // #81
            // #187: each side direction that is on ("North: Red items In · 64 items/10 ticks"), in the same colours
            int[] pt = f.getIntArray("parts").orElse(new int[0]);
            for (int i = 0; i + 7 < pt.length; i += 8) {
                int type = Math.clamp(pt[i], 0, WeaveSides.TYPES - 1);
                boolean red = type == WeaveSides.REDSTONE;
                Component value = red ? Component.translatable(k + "power", pt[i + 4])
                        : type == WeaveSides.ENERGY ? WeaveCard.energyRate(epm, pt[i + 7]) : WeaveCard.rate(type == WeaveSides.FLUIDS, tier, pt[i + 7]);
                Component line = Component.translatable(k + "side", WeaveCard.targetName(Math.clamp(pt[i + 1], 0, 5)), WeaveCard.colourName(pt[i + 3]),
                        WeaveCard.typeName(type), Component.translatable("screen.draconicascension.weave." + (pt[i + 2] == WeaveSides.OUT ? "out" : "in")), value);
                if (pt[i + 5] == 1) line = Component.translatable(k + "broken", line);
                else if (pt[i + 6] == 1) line = Component.translatable(k + "held", line);
                boolean flowing = red ? pt[i + 4] > 0 : pt[i + 2] == WeaveSides.IN && pt[i + 4] > 0;
                tooltip.add(line.copy().withStyle(pt[i + 5] == 1 ? ChatFormatting.RED : pt[i + 6] == 1 ? ChatFormatting.GOLD
                        : flowing ? JadeLines.FLOW_COLOUR : ChatFormatting.GRAY));
            }
            // #189: each thread end that is on ("Thread · Furnace (top): Red Items Out · 32 items/10 ticks")
            int[] th = f.getIntArray("th").orElse(new int[0]);
            net.minecraft.nbt.ListTag thb = f.getListOrEmpty("thb");
            for (int i = 0, j = 0; i + 10 < th.length; i += 11, j++) {
                int type = Math.clamp(th[i], 0, WeaveSides.TYPES - 1);
                boolean red = type == WeaveSides.REDSTONE;
                String b = thb.getStringOr(j, "");
                Component where = Component.translatable("msg.draconicascension.weave.thread.where",
                        b.isEmpty() ? Component.translatable(k + "link.far") : Component.translatable(b), Component.translatable("weave.draconicascension.face." + Math.clamp(th[i + 7], 0, 5)));
                Component value = red ? Component.translatable(k + "power", th[i + 4])
                        : type == WeaveSides.ENERGY ? WeaveCard.energyRate(epm, th[i + 6]) : WeaveCard.rate(type == WeaveSides.FLUIDS, tier, th[i + 6]);
                Component line = Component.translatable(k + "thread", where, WeaveCard.colourName(th[i + 3]), WeaveCard.typeName(type),
                        Component.translatable("screen.draconicascension.weave." + (th[i + 2] == WeaveSides.OUT ? "out" : "in")), value);
                if (th[i + 5] != 0) line = Component.translatable(k + (th[i + 5] == 2 ? "protected" : "broken"), line); // #192: 2 protected
                boolean flowing = red ? th[i + 4] > 0 : th[i + 2] == WeaveSides.IN && th[i + 4] > 0;
                tooltip.add(line.copy().withStyle(th[i + 5] != 0 ? ChatFormatting.RED : flowing ? JadeLines.FLOW_COLOUR : ChatFormatting.GRAY));
            }
            logic(tooltip, accessor, f); // #670
            // #228: Weave energy is local; say so when an end's only partner is over a link
            int efar = f.getIntOr("efar", 0);
            if (efar > 0) tooltip.add(Component.translatable(k + "energy_local").withStyle(ChatFormatting.GOLD));
            // 4. modes: the network's name (not a Rift channel, so no channel colour)
            String name = f.getStringOr("name", "");
            if (!name.isEmpty()) tooltip.add(Component.translatable(k + "name", JadeText.fit(name, JadeText.NAME_CHARS)).withStyle(ChatFormatting.GRAY));
            // 5. #487: an I/O's Control (nothing for Always on)
            Component rs = dev.restjack.draconicascension.ui.RedstoneButton.jadeLine(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(f.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            // 6. details: each colour that is on, then the owner last
            int[] ch = f.getIntArray("ch").orElse(new int[0]);
            if (accessor.showDetails() && ch.length == WeaveLogic.COLOURS) {
                for (int dye : WeaveLogic.ORDER)
                    if (ch[dye] > 0) tooltip.add(Component.translatable(k + "channel", WeaveCard.colourName(dye), ch[dye]).withStyle(JadeLines.DETAIL_COLOUR));
            }
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), f.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }

        /**
         * #188: one line per link: the crystal at the other end, how far, and the channels crossing it ("Red Items →":
         * leaves this crystal, "←" comes in, "↔" both ways). Up to {@link #LINK_LINES} links; the rest with details.
         */
        private static void links(ITooltip tooltip, BlockAccessor accessor, int[] lk) {
            String k = "jade.draconicascension.weave.";
            int shown = 0, hidden = 0;
            for (int i = 0; i + 3 < lk.length; ) {
                int n = Math.max(0, lk[i + 3]);
                net.minecraft.core.BlockPos p = accessor.getPosition().offset(lk[i], lk[i + 1], lk[i + 2]);
                int dist = (int) Math.round(Math.sqrt(p.distSqr(accessor.getPosition())));
                List<Component> ch = new ArrayList<>();
                for (int j = 0; j < n && i + 6 + 3 * j < lk.length; j++) {
                    int type = Math.clamp(lk[i + 4 + 3 * j], 0, WeaveSides.TYPES - 1), dye = Math.clamp(lk[i + 5 + 3 * j], 0, 15), fl = lk[i + 6 + 3 * j];
                    if (j == LINK_CHANNELS) {
                        ch.add(Component.translatable(k + "link.more", n - j));
                        break;
                    }
                    ch.add(Component.translatable("screen.draconicascension.weave.st.part", WeaveCard.colourName(dye), WeaveCard.typeName(type),
                            Component.translatable(k + "link." + (fl == 3 ? "both" : fl == 2 ? "in" : "out"))));
                }
                i += 4 + 3 * n;
                if (shown >= LINK_LINES && !accessor.showDetails()) {
                    hidden++;
                    continue;
                }
                shown++;
                MutableComponent what = ch.isEmpty() ? Component.translatable(k + "link.none") : Component.empty();
                for (int j = 0; j < ch.size(); j++) what.append(j == 0 ? Component.empty() : Component.literal(", ")).append(ch.get(j));
                Component name = accessor.getLevel().isLoaded(p) ? accessor.getLevel().getBlockState(p).getBlock().getName()
                        : Component.translatable(k + "link.far");
                tooltip.add(Component.translatable(k + "link", name, dist, what).withStyle(ch.isEmpty() ? ChatFormatting.GRAY : JadeLines.FLOW_COLOUR));
            }
            if (hidden > 0) tooltip.add(Component.translatable(k + "links.more", hidden).withStyle(ChatFormatting.GRAY));
        }

        /**
         * #670: one line per logic card ("AND: Red and Blue to Green · reads 15 and 0 · off"): aqua while its output is
         * on, grey while off, gold while the clock guard holds it, red when it does not run (over the cap, or the
         * switch is off). Up to {@link #LINK_LINES} cards; the rest with details.
         */
        private static void logic(ITooltip tooltip, BlockAccessor accessor, CompoundTag f) {
            int[] g = f.getIntArray("lg").orElse(new int[0]);
            if (g.length == 0) return;
            dev.restjack.draconicascension.weave.WeaveGates.Gate[] gates = dev.restjack.draconicascension.weave.WeaveGates.Gate.values();
            int n = g.length / 11, shown = 0;
            tooltip.add(Component.translatable("jade.draconicascension.weave.logic.head", n, f.getIntOr("lgs", n)).withStyle(ChatFormatting.GRAY));
            for (int i = 0; i + 10 < g.length; i += 11) {
                if (shown >= LINK_LINES && !accessor.showDetails()) {
                    tooltip.add(Component.translatable("jade.draconicascension.weave.logic.more", n - shown).withStyle(ChatFormatting.GRAY));
                    break;
                }
                shown++;
                var s = new dev.restjack.draconicascension.weave.WeaveGates.Settings(gates[Math.clamp(g[i], 0, gates.length - 1)], g[i + 1], g[i + 2], g[i + 3], g[i + 4], g[i + 5]);
                int state = g[i + 10];
                MutableComponent line = dev.restjack.draconicascension.weave.WeaveLogicCardItem.describe(s).copy();
                if (state >= 2) line = Component.translatable(state == 3 ? "jade.draconicascension.weave.logic.switched_off" : "jade.draconicascension.weave.logic.capped", line);
                else {
                    // the screen's words for what it reads and gives (Logic view)
                    String w = "screen.draconicascension.weave.logic.st.";
                    Component reads = s.gate().usesB() && s.b() >= 0 ? Component.translatable(w + "reads2", g[i + 6], g[i + 7]) : Component.translatable(w + "reads", g[i + 6]);
                    Component onOff = Component.translatable(w + (g[i + 8] > 0 ? "on" : "off"));
                    line = Component.translatable("jade.draconicascension.weave.logic.line", line, reads, s.gate() == dev.restjack.draconicascension.weave.WeaveGates.Gate.COUNTER
                            ? Component.translatable("jade.draconicascension.weave.logic.count", g[i + 9], s.n(), onOff) : onOff);
                    if (state == 1) line = Component.translatable("jade.draconicascension.weave.held", line);
                }
                tooltip.add(line.withStyle(state >= 2 ? ChatFormatting.RED : state == 1 ? ChatFormatting.GOLD : g[i + 8] > 0 ? JadeLines.FLOW_COLOUR : ChatFormatting.GRAY));
            }
        }

        /** Links shown without details, and channels named per link (the rest as "+N"). */
        private static final int LINK_LINES = 4, LINK_CHANNELS = 3;
    }
}
