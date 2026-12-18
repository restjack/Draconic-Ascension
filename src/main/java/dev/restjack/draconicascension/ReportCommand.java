package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * {@code /da report} (#453): a short bug report for a GitHub issue, made by
 * {@link BugReport}. It goes to chat (a click-to-copy title, then the lines) and to the log; a player who ran it also
 * gets it on the clipboard through {@link Copy} (single player and dedicated server alike). No personal data:
 * versions, switches and DA's own config only, and log lines go through {@link BugReport#scrub}.
 * #550: any player may run it; a non-op gets {@link BugReport#formatShort} (versions and switches only).
 */
public final class ReportCommand {
    private ReportCommand() {}

    private static final String K = "command.draconicascension.report.";

    /** The mods named in the report, by mod id. */
    static final Map<String, String> NAMED = new LinkedHashMap<>();

    static {
        NAMED.put("minecraft", "Minecraft");
        NAMED.put("neoforge", "NeoForge");
        NAMED.put(MODID, "Draconic Ascension");
        NAMED.put("draconicevolution", "Draconic Evolution");
        NAMED.put("brandonscore", "Brandon's Core");
        NAMED.put("codechickenlib", "CodeChicken Lib");
    }

    /** Server to client: put this text on the clipboard. The client handler is in {@link DAClient}. */
    public record Copy(String text) implements CustomPacketPayload {
        public static final Type<Copy> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "report_copy"));
        static final StreamCodec<RegistryFriendlyByteBuf, Copy> CODEC = ByteBufCodecs.stringUtf8(32_000).map(Copy::new, Copy::text).cast();
        @Override public Type<Copy> type() { return TYPE; }
    }

    static void register(IEventBus modBus) {
        LogTailHook.install();
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(Copy.TYPE, Copy.CODEC));
    }

    /** The {@code report} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("report").executes(c -> run(c.getSource()));
    }

    static int run(CommandSourceStack src) {
        boolean full = CommandFeedback.isOp(src); // #550: players get the short version
        String text = full ? build(src.getServer()) : buildShort();
        if (full) DraconicAscension.LOG.info("/da report:\n{}", text);
        else DraconicAscension.LOG.info("/da report (short) by {}", src.getTextName());
        src.sendSuccess(() -> Component.translatable(K + "title").withStyle(s -> s.withColor(Feedback.Kind.INFO.colour)
                .withClickEvent(new ClickEvent.CopyToClipboard(text))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(K + "click")))), false);
        for (String line : text.split("\n")) if (!line.isBlank()) CommandFeedback.row(src, Component.literal(line));
        if (src.getEntity() instanceof ServerPlayer p && p.connection.hasChannel(Copy.TYPE))
            PacketDistributor.sendToPlayer(p, new Copy(text));
        return 1;
    }

    /** The mods named in the report and their versions ("not loaded" when missing). */
    private static Map<String, String> versions() {
        Map<String, String> versions = new LinkedHashMap<>();
        ModList ml = ModList.get();
        for (Map.Entry<String, String> e : NAMED.entrySet())
            versions.put(e.getValue(), ml.getModContainerById(e.getKey()).map(m -> m.getModInfo().getVersion().toString()).orElse("not loaded"));
        return versions;
    }

    /** #550: the short report for a player who is not an op: versions and feature switches only. */
    static String buildShort() {
        List<String> on = new ArrayList<>(), off = new ArrayList<>();
        for (Features.Feature f : Features.ALL) (Config.featureValue(f.key()).getAsBoolean() ? on : off).add(f.key());
        return BugReport.formatShort(versions(), on, off);
    }

    /** Default world and server names: common words, so they stay in log lines. */
    private static final List<String> DEFAULT_NAMES = List.of("world", "new world", "a minecraft server");

    /** The report for this server. Online players' names, the world's name and the server's message are hidden. */
    static String build(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) names.add(p.getGameProfile().name());
            names.add(server.getWorldData().getLevelName());
            names.add(server.getMotd());
        }
        names.removeIf(n -> n == null || DEFAULT_NAMES.contains(n.strip().toLowerCase(java.util.Locale.ROOT)));
        Map<String, String> versions = new LinkedHashMap<>();
        ModList ml = ModList.get();
        for (Map.Entry<String, String> e : NAMED.entrySet())
            versions.put(e.getValue(), ml.getModContainerById(e.getKey()).map(m -> m.getModInfo().getVersion().toString()).orElse("not loaded"));
        int other = 0;
        for (var info : ml.getMods()) if (!NAMED.containsKey(info.getModId())) other++;
        List<String> on = new ArrayList<>(), off = new ArrayList<>();
        for (Features.Feature f : Features.ALL) (Config.featureValue(f.key()).getAsBoolean() ? on : off).add(f.key());
        List<String> changed = new ArrayList<>();
        for (ConfigCommand.File f : ConfigCommand.File.values())
            if (f.spec().isLoaded()) changed(f.word(), "", f.spec().getValues(), names, changed);
        List<String> warnings = new ArrayList<>();
        for (String w : LogTail.recent()) warnings.add(BugReport.scrub(w, names));
        String side = server == null ? "none" : server.isDedicatedServer() ? "dedicated server" : "single player";
        return BugReport.format(new BugReport.Data(versions, side, other, on, off, changed, warnings));
    }

    /** Adds "file: path = value (default x)" for each option whose value is not its default. Feature switches are listed apart. */
    private static void changed(String file, String start, UnmodifiableConfig section, List<String> names, List<String> out) {
        for (Map.Entry<String, Object> e : section.valueMap().entrySet()) {
            String path = start + e.getKey();
            if (e.getValue() instanceof UnmodifiableConfig sub) {
                if (!(file.equals("common") && path.equals("features"))) changed(file, path + ".", sub, names, out);
            } else if (e.getValue() instanceof ModConfigSpec.ConfigValue<?> v) {
                String now = ConfigEdit.show(v.getRaw()), def = ConfigEdit.show(v.getDefault());
                if (!now.equals(def)) out.add(file + ": " + path + " = " + BugReport.scrub(now, names) + " (default " + BugReport.scrub(def, names) + ")");
            }
        }
    }

}
