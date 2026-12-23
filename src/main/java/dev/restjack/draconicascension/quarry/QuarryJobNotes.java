package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * A Crystal Quarry job's finds, ore report and chat alerts (#638: moved out of {@link QuarryTile}): each find put on
 * the Finds list once (#535), the structure pieces in a piece, the ores tallied for the report (#582), and the alerts and
 * notes the owner gets in chat.
 */
final class QuarryJobNotes {
    private final QuarryTile tile;

    QuarryJobNotes(QuarryTile tile) {
        this.tile = tile;
    }

    /** The key of a find: a spawner or storage by its block, a geode by its chunk (a structure's: {@link #keepBoxes}). */
    static String findKey(String kind, BlockPos pos, int cx, int cz) {
        return switch (kind) {
            case "geode" -> kind + ":" + ChunkPos.pack(cx, cz);
            default -> "b:" + pos.asLong();
        };
    }

    /**
     * #535: puts a find on the job's list once ({@code key}); past {@link QuarryTile#FINDS_MAX} it is only counted. With Alerts on,
     * the owner hears of it in chat, at most once every {@link QuarryInfo#FIND_GAP} ticks.
     */
    void addFind(ServerLevel sl, String kind, String key, String name, BlockPos at) {
        if (!tile.findKeys.add(key)) return;
        CompoundTag all = tile.finds.get().copy();
        ListTag l = all.getListOrEmpty("l");
        CompoundTag t = new CompoundTag();
        if (l.size() < QuarryTile.FINDS_MAX) {
            t.putString("kind", kind);
            t.putString("key", key);
            t.putString("name", name);
            t.putInt("x", at.getX());
            t.putInt("y", at.getY());
            t.putInt("z", at.getZ());
            l.add(t);
            all.put("l", l);
        } else all.putInt("more", all.getIntOr("more", 0) + 1);
        tile.finds.set(all);
        tile.setChanged();
        long now = sl.getGameTime();
        if (!QuarryInfo.problems(tile.alertMode.get()) || t.isEmpty()) return;
        if (tile.findAlerted != Long.MIN_VALUE && now >= tile.findAlerted && now - tile.findAlerted < QuarryInfo.FIND_GAP) return;
        tile.findAlerted = now;
        if (tile.testAlerts != null) tile.testFinds++;
        UUID o = tile.owner.get();
        if (o == null) return;
        Component watched = Component.translatable(QuarryInfoText.L + "alert.at", tile.getBlockPos().getX(), tile.getBlockPos().getY(), tile.getBlockPos().getZ());
        dev.restjack.draconicascension.ui.AlertSender.send(sl.getServer(), o, dev.restjack.draconicascension.ui.Alerts.Channel.CHAT.bit,
                tile.getBlockState().getBlock().getName(), watched, Component.translatable(QuarryInfoText.L + "alert.find", QuarryTile.findLine(t)),
                net.minecraft.ChatFormatting.GOLD);
    }

    /** #582: an ore block mined, by its block id. */
    void tallyOre(BlockState bs) {
        tile.tally.ore(BuiltInRegistries.BLOCK.getKey(bs.getBlock()).toString());
        tile.tallyDirty = true;
    }

    /** #582: a new job (or Cancel job) starts an empty report; the history stays. */
    void clearReport() {
        tile.tally.clear();
        tile.tallyDirty = false;
        if (!tile.report.get().isEmpty()) tile.report.set(new CompoundTag());
    }

    /** #582: the chat line at a job's end: the ores mined, most first ({@link QuarryReport#CHAT_ORES} named); null with none. */
    static @Nullable Component reportChat(CompoundTag r) {
        List<QuarryReport.Line> ores = QuarryReport.ores(r);
        if (ores.isEmpty()) return null;
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        int n = 0;
        for (QuarryReport.Line l : ores) {
            if (n == QuarryReport.CHAT_ORES) break;
            if (n++ > 0) list.append(", ");
            list.append(Component.translatable("msg.draconicascension.quarry.report.ore", QuarryTile.oreName(l.id()), NumberFormat.full(l.count())));
        }
        long rest = QuarryReport.oreTotal(r);
        for (int k = 0; k < n; k++) rest -= ores.get(k).count();
        if (rest > 0) list.append(Component.translatable("msg.draconicascension.quarry.report.more", NumberFormat.full(rest)));
        return Component.translatable("msg.draconicascension.quarry.report", list);
    }

    /** #535: a new job (or Cancel job) starts an empty Finds list. */
    void clearFinds() {
        tile.findKeys.clear();
        tile.keepBoxes.clear();
        Arrays.fill(tile.keepPiece, -1);
        tile.keepCache.clear();
        if (!tile.finds.get().isEmpty()) tile.finds.set(new CompoundTag());
    }

    /**
     * #535: the structure pieces in head {@code h}'s piece {@code i}, found once a piece; each structure goes on the
     * Finds list. With Keep structures and geodes off the list still gets them, and nothing is kept.
     */
    List<net.minecraft.world.level.levelgen.structure.BoundingBox> keepBoxes(ServerLevel sl, int h, int i, Part part) {
        int slot = Math.min(h, tile.keepPiece.length - 1);
        if (tile.keepPiece[slot] == i) return tile.keepBoxes.getOrDefault(slot, List.of());
        tile.keepPiece[slot] = i;
        if (tile.keepCache.size() > 4096) tile.keepCache.clear();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new ArrayList<>();
        for (QuarryWorld.Structure st : QuarryWorld.structures(sl, part.cx(), part.cz())) {
            boolean inPiece = false;
            for (var b : st.boxes())
                if (b.maxX() >= part.x0() && b.minX() <= part.x1() && b.maxZ() >= part.z0() && b.minZ() <= part.z1()) {
                    boxes.add(b);
                    inPiece = true;
                }
            if (inPiece) addFind(sl, "structure", "structure:" + st.id() + ":" + st.at().asLong(), "#" + st.id(), st.at());
        }
        tile.keepBoxes.put(slot, boxes);
        return boxes;
    }

    /** Feeds the state to the alert tracker; sends the alert it gives (chat to the owner, when online). */
    void alert(ServerLevel sl, State st) {
        QuarryInfo.Cause c = tile.alerts.feed(QuarryInfo.Cause.of(st), sl.getGameTime(), !QuarryInfo.problems(tile.alertMode.get()));
        if (c == null) return;
        if (tile.testAlerts != null) tile.testAlerts.add(c);
        UUID o = tile.owner.get();
        if (o == null) return;
        Component what = Component.translatable(QuarryInfoText.L + "alert." + c.key);
        Component watched = Component.translatable(QuarryInfoText.L + "alert.at", tile.getBlockPos().getX(), tile.getBlockPos().getY(), tile.getBlockPos().getZ());
        dev.restjack.draconicascension.ui.AlertSender.send(sl.getServer(), o, dev.restjack.draconicascension.ui.Alerts.Channel.CHAT.bit,
                tile.getBlockState().getBlock().getName(), watched, what, net.minecraft.ChatFormatting.RED);
    }

    /** #533: tells the owner (once, when online) that Ores only was removed and this quarry's job digs now. */
    void oresNote(ServerLevel sl) {
        UUID o = tile.owner.get();
        ServerPlayer p = o == null ? null : sl.getServer().getPlayerList().getPlayer(o);
        if (o != null && p == null) return; // wait until the owner is online
        tile.oresNote = false;
        tile.setChanged();
        if (p != null) dev.restjack.draconicascension.ui.Feedback.chat(p, tile.getBlockState().getBlock().getName(), dev.restjack.draconicascension.ui.Feedback.Kind.NOTICE,
                "msg.draconicascension.quarry.ores_removed", tile.getBlockPos().getX(), tile.getBlockPos().getY(), tile.getBlockPos().getZ());
    }
}
