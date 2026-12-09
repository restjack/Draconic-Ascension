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
 * grey). The Weave uses no power and has no redstone control, so there is no stored or redstone line. Names only for
 * the owner, their team or an op; strangers see counts and values.
 */
@WailaPlugin(DraconicAscension.MODID)
public class DAJadeWeave implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "weave_crystal");
    private static final String KEY = "da_weave";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, WeaveTile.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, WeaveBlock.class);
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
            if (all) tag.putString("name", t.networkName());
            tag.putInt("links", t.links().size());
            tag.putInt("net", t.netSize());
            tag.putIntArray("ch", t.channels());
            tag.putInt("tier", t.tier());
            List<Integer> cards = new ArrayList<>();
            for (int i = 6; i < t.rowCount(); i++) { // the wireless cards
                if (!t.rowOn(i)) continue;
                WeaveCard.Settings s = t.card(i);
                cards.addAll(List.of(s.out() ? 1 : 0, s.colour(), t.cardValue(i), t.cardBroken(i) ? 1 : t.cardHeld(i) ? 2 : 0, s.target()));
            }
            tag.putIntArray("cards", cards.stream().mapToInt(Integer::intValue).toArray());
            // #187: each side direction that is on: type, side, dir, colour, value, broken, held, speed
            tag.putIntArray("parts", t.sideParts().stream().flatMapToInt(java.util.Arrays::stream).toArray());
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
            int[] c = f.getIntArray("cards").orElse(new int[0]);
            for (int i = 0; i + 4 < c.length; i += 5) {
                Component line = Component.translatable(k + "card", Component.translatable("screen.draconicascension.weave." + (c[i] == 1 ? "out" : "in")),
                        WeaveCard.colourName(c[i + 1]), WeaveCard.targetName(Math.max(0, c[i + 4])), c[i + 2]);
                if (c[i + 3] == 1) line = Component.translatable(k + "broken", line);
                else if (c[i + 3] == 2) line = Component.translatable(k + "held", line);
                // can't work: red (stopped); held by the clock guard: gold (waiting), as in the state line
                tooltip.add(line.copy().withStyle(c[i + 3] == 1 ? ChatFormatting.RED : c[i + 3] == 2 ? ChatFormatting.GOLD
                        : c[i + 2] > 0 ? JadeLines.FLOW_COLOUR : ChatFormatting.GRAY));
            }
            // #187: each side direction that is on ("North: Red items In · 64 items/10 ticks"), in the same colours
            int[] pt = f.getIntArray("parts").orElse(new int[0]);
            int tier = f.getIntOr("tier", 0);
            for (int i = 0; i + 7 < pt.length; i += 8) {
                int type = Math.clamp(pt[i], 0, 2);
                boolean red = type == WeaveSides.REDSTONE;
                Component value = red ? Component.translatable(k + "power", pt[i + 4])
                        : WeaveCard.rate(type == WeaveSides.FLUIDS, tier, pt[i + 7]);
                Component line = Component.translatable(k + "side", WeaveCard.targetName(Math.clamp(pt[i + 1], 0, 5)), WeaveCard.colourName(pt[i + 3]),
                        WeaveCard.typeName(type), Component.translatable("screen.draconicascension.weave." + (pt[i + 2] == WeaveSides.OUT ? "out" : "in")), value);
                if (pt[i + 5] == 1) line = Component.translatable(k + "broken", line);
                else if (pt[i + 6] == 1) line = Component.translatable(k + "held", line);
                boolean flowing = red ? pt[i + 4] > 0 : pt[i + 2] == WeaveSides.IN && pt[i + 4] > 0;
                tooltip.add(line.copy().withStyle(pt[i + 5] == 1 ? ChatFormatting.RED : pt[i + 6] == 1 ? ChatFormatting.GOLD
                        : flowing ? JadeLines.FLOW_COLOUR : ChatFormatting.GRAY));
            }
            // 4. modes: the network's name (not a Rift channel, so no channel colour)
            String name = f.getStringOr("name", "");
            if (!name.isEmpty()) tooltip.add(Component.translatable(k + "name", JadeText.fit(name, JadeText.NAME_CHARS)).withStyle(ChatFormatting.GRAY));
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
                    int type = Math.clamp(lk[i + 4 + 3 * j], 0, 2), dye = Math.clamp(lk[i + 5 + 3 * j], 0, 15), fl = lk[i + 6 + 3 * j];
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

        /** Links shown without details, and channels named per link (the rest as "+N"). */
        private static final int LINK_LINES = 4, LINK_CHANNELS = 3;
    }
}
