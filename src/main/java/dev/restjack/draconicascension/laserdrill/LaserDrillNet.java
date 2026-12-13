package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.IntegerProperty;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Laser Drill settings packet (#375 part 2), client to server: one setting of the drill in a hand changed on the
 * settings strip (#473; the V wheel before). The server checks the hand holds a drill, clamps the value and saves it on
 * the item; the item syncs back, so the strip shows what the server kept.
 */
public final class LaserDrillNet {
    private LaserDrillNet() {}

    /**
     * @param hand  0 main hand, 1 off hand
     * @param key   a {@code LaserDrillMath.K_*} setting
     * @param value the new value: a mode number, a size radius, the tunnel length, 0 / 1 for Floor, Magnet, Chest and
     *              Light, the Fill block (0 off) or the Tank mode (part 3b), 0 / 1 for Filter (part 4); #403 the break
     *              sounds percent (Volume), the hum percent or 0 / 1 for Mute; #437 the Restore settings packed. #473:
     *              Depth is always 1 and Range always full, so there are no keys for them (the old Range key is refused)
     */
    public record Set(int hand, int key, int value) implements CustomPacketPayload {
        public static final Type<Set> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_set"));
        static final StreamCodec<RegistryFriendlyByteBuf, Set> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Set::hand, ByteBufCodecs.VAR_INT, Set::key, ByteBufCodecs.VAR_INT, Set::value, Set::new);

        @Override
        public Type<Set> type() {
            return TYPE;
        }
    }

    /**
     * Part 3b, server to client: an Ore Ping's ores (block positions as longs) to outline for {@code ticks}. Client
     * handler: {@code LaserDrillClient}.
     */
    public record Ping(List<Long> ores, int ticks) implements CustomPacketPayload {
        public static final Type<Ping> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_ping"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ping> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(LaserDrillMath.PING_MAX)), Ping::ores, ByteBufCodecs.VAR_INT, Ping::ticks, Ping::new);

        @Override
        public Type<Ping> type() {
            return TYPE;
        }
    }

    /**
     * #400, client to server: switch module kind {@code kind} (a Draconic module type name) on or off on the drill in
     * {@code hand} (0 main, 1 off). The strip's Modules tab.
     */
    public record Toggle(int hand, String kind, boolean on) implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_toggle"));
        static final StreamCodec<RegistryFriendlyByteBuf, Toggle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Toggle::hand, ByteBufCodecs.stringUtf8(64), Toggle::kind, ByteBufCodecs.BOOL, Toggle::on, Toggle::new);

        @Override
        public Type<Toggle> type() {
            return TYPE;
        }
    }

    /** Part 4, client to server: open the filter screen for the drill in {@code hand} (0 main, 1 off). The strip's Filter tile, Shift + click. */
    public record OpenFilter(int hand) implements CustomPacketPayload {
        public static final Type<OpenFilter> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_filter"));
        static final StreamCodec<RegistryFriendlyByteBuf, OpenFilter> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenFilter::hand, OpenFilter::new);

        @Override
        public Type<OpenFilter> type() {
            return TYPE;
        }
    }

    /**
     * #406, server to client (the player and everyone near): {@code player}'s dig is locked ({@code on}) to the box
     * {@code box} {min x, y, z, max x, y, z}, the beam ending at {@code x, y, z} on face {@code face} (a Direction
     * index); or unlocked ({@code on} false, the rest unused). Sent when it changes and once a second while locked.
     * Client handler: {@code LaserDrillClient}.
     */
    public record Lock(int player, boolean on, int[] box, double x, double y, double z, int face) implements CustomPacketPayload {
        public static final Type<Lock> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_lock"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Lock> CODEC = StreamCodec.of((buf, l) -> {
            buf.writeVarInt(l.player());
            buf.writeBoolean(l.on());
            if (!l.on()) return;
            for (int i = 0; i < 6; i++) buf.writeVarInt(l.box()[i]);
            buf.writeDouble(l.x());
            buf.writeDouble(l.y());
            buf.writeDouble(l.z());
            buf.writeByte(l.face());
        }, buf -> {
            int player = buf.readVarInt();
            if (!buf.readBoolean()) return new Lock(player, false, new int[6], 0, 0, 0, 0);
            int[] box = new int[6];
            for (int i = 0; i < 6; i++) box[i] = buf.readVarInt();
            return new Lock(player, true, box, buf.readDouble(), buf.readDouble(), buf.readDouble(), Math.floorMod(buf.readByte(), 6));
        });

        @Override
        public Type<Lock> type() {
            return TYPE;
        }
    }

    /**
     * #420, server to client: a Laser Drill sound (break sound, fizzle, ping) for the player to play, in place of
     * vanilla's sound packet, so each player's "Laser Drill sounds" client setting ({@code LookConfig}) can turn it down
     * or off, other players' drills too. {@code volume} already holds the holder's Volume or hum and the Muffler.
     * Client handler: {@code LaserDrillClient}. Sent by {@link LaserDrillItem#drillSound}.
     */
    public record Sound(Holder<SoundEvent> sound, SoundSource source, double x, double y, double z, float volume, float pitch, long seed)
            implements CustomPacketPayload {
        public static final Type<Sound> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_sound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sound> CODEC = StreamCodec.of((buf, s) -> {
            SoundEvent.STREAM_CODEC.encode(buf, s.sound());
            buf.writeEnum(s.source());
            buf.writeDouble(s.x());
            buf.writeDouble(s.y());
            buf.writeDouble(s.z());
            buf.writeFloat(s.volume());
            buf.writeFloat(s.pitch());
            buf.writeLong(s.seed());
        }, buf -> new Sound(SoundEvent.STREAM_CODEC.decode(buf), buf.readEnum(SoundSource.class), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readLong()));

        @Override
        public Type<Sound> type() {
            return TYPE;
        }
    }

    /**
     * #418, client to server: undo the last dig with the drill in {@code hand} (0 main, 1 off). The strip's Undo tile,
     * after its second click. The server checks everything ({@link LaserDrillUndo#request}): a drill in that hand, only the
     * player's own digs, near enough, not too often.
     */
    public record Undo(int hand) implements CustomPacketPayload {
        public static final Type<Undo> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_undo"));
        static final StreamCodec<RegistryFriendlyByteBuf, Undo> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Undo::hand, Undo::new);

        @Override
        public Type<Undo> type() {
            return TYPE;
        }
    }

    /**
     * #467, client to server: take the Restore store of the drill in {@code hand} (0 main, 1 off) out into the
     * inventory. A click on the strip's Take out tile (Restore tab). The server checks the hand holds a drill
     * ({@link LaserDrillRestore#takeOut(ServerPlayer, int)}); what doesn't fit stays in the store.
     */
    public record TakeOut(int hand) implements CustomPacketPayload {
        public static final Type<TakeOut> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_take_out"));
        static final StreamCodec<RegistryFriendlyByteBuf, TakeOut> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, TakeOut::hand, TakeOut::new);

        @Override
        public Type<TakeOut> type() {
            return TYPE;
        }
    }

    /**
     * #437 part 2 (437b), server to client (the player only): the Restore hole highlight, the spots the drill in hand
     * would fill where it aims (block positions as longs, at most {@link LaserDrillRestore#HOLE_MAX}); empty clears it.
     * Client handler: {@code LaserDrillClient}.
     */
    public record Holes(List<Long> spots) implements CustomPacketPayload {
        public static final Type<Holes> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_holes"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Holes> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(LaserDrillRestore.HOLE_MAX)), Holes::spots, Holes::new);

        @Override
        public Type<Holes> type() {
            return TYPE;
        }
    }

    /**
     * #478, server to client (the player only): Restore's preview for the strip, what the next fill would put down and
     * whether the player has the blocks ({@link RestorePlan.Result}). {@code area}: the marked area box's estimate
     * (else the grid where the drill aims); {@code percent}: how far the box's count is (100 when done, and always for
     * the grid). Sent with the hole highlight, every {@link LaserDrillRestore#HOLE_TICKS} ticks while the drill is held
     * with Restore on and there is something to show; an empty result clears it. Client handler: {@code LaserDrillClient}.
     */
    public record Plan(boolean area, int percent, RestorePlan.Result result) implements CustomPacketPayload {
        public static final Type<Plan> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_restore_plan"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Plan> CODEC = StreamCodec.of(Plan::write, Plan::read);

        private static void write(RegistryFriendlyByteBuf buf, Plan v) {
            RestorePlan.Result r = v.result();
            buf.writeBoolean(v.area());
            buf.writeVarInt(Math.max(0, Math.min(100, v.percent())));
            buf.writeVarInt(r.total());
            List<RestorePlan.Kind> kinds = RestorePlan.forWire(r.kinds());
            buf.writeVarInt(kinds.size());
            for (RestorePlan.Kind k : kinds) {
                buf.writeUtf(k.block(), 256);
                buf.writeVarInt(k.count());
            }
            buf.writeBoolean(r.free());
            buf.writeVarInt(r.shortBy());
            buf.writeVarInt(r.haveStore());
            buf.writeVarInt(r.haveInventory());
            buf.writeVarInt(r.haveVault());
            buf.writeBoolean(r.vault());
        }

        private static Plan read(RegistryFriendlyByteBuf buf) {
            boolean area = buf.readBoolean();
            int percent = buf.readVarInt(), total = buf.readVarInt(), n = buf.readVarInt();
            if (n < 0 || n > RestorePlan.MAX_KINDS) throw new io.netty.handler.codec.DecoderException("too many kinds: " + n);
            List<RestorePlan.Kind> kinds = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) kinds.add(new RestorePlan.Kind(buf.readUtf(256), buf.readVarInt()));
            boolean free = buf.readBoolean();
            int shortBy = buf.readVarInt(), store = buf.readVarInt(), inv = buf.readVarInt(), vault = buf.readVarInt();
            boolean hasVault = buf.readBoolean();
            return new Plan(area, percent, new RestorePlan.Result(total, kinds, free, shortBy, store, inv, vault, hasVault));
        }

        @Override
        public Type<Plan> type() {
            return TYPE;
        }
    }

    /**
     * #418, server to client (the player only): how many digs the undo can put back and how many blocks the newest one
     * holds, for the strip's Undo tile. Sent when it changes. Client handler: {@code LaserDrillClient}.
     */
    public record UndoInfo(int digs, int blocks) implements CustomPacketPayload {
        public static final Type<UndoInfo> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "laser_drill_undo_info"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UndoInfo> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, UndoInfo::digs, ByteBufCodecs.VAR_INT, UndoInfo::blocks, UndoInfo::new);

        @Override
        public Type<UndoInfo> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Set.TYPE, Set.CODEC, (p, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, p);
        });
        registrar.playToServer(Toggle.TYPE, Toggle.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) toggle(player, p);
        }));
        registrar.playToServer(OpenFilter.TYPE, OpenFilter.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && (p.hand() == 0 || p.hand() == 1))
                LaserFilters.open(player, p.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        }));
        registrar.playToServer(Undo.TYPE, Undo.CODEC, (p, context) -> context.enqueueWork(() -> { // #418
            if (context.player() instanceof ServerPlayer player) LaserDrillUndo.request(player, p.hand());
        }));
        registrar.playToServer(TakeOut.TYPE, TakeOut.CODEC, (p, context) -> context.enqueueWork(() -> { // #467
            if (context.player() instanceof ServerPlayer player) LaserDrillRestore.takeOut(player, p.hand());
        }));
        registrar.playToClient(UndoInfo.TYPE, UndoInfo.CODEC); // #418, client handler: LaserDrillClient
        registrar.playToClient(Holes.TYPE, Holes.CODEC); // #437 (437b), client handler: LaserDrillClient
        registrar.playToClient(Plan.TYPE, Plan.CODEC); // #478, client handler: LaserDrillClient
        registrar.playToClient(Ping.TYPE, Ping.CODEC); // client handler: LaserDrillClient
        registrar.playToClient(Lock.TYPE, Lock.CODEC); // #406, client handler: LaserDrillClient
        registrar.playToClient(Sound.TYPE, Sound.CODEC); // #420, client handler: LaserDrillClient
    }

    /** The server half: false when refused (no drill in that hand, a setting that comes in a later part). */
    public static boolean apply(ServerPlayer player, Set p) {
        if (p.hand() < 0 || p.hand() > 1) return false;
        ItemStack stack = player.getItemInHand(p.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return false;
        boolean done = set(stack, drill.tier, p.key(), p.value());
        if (done) {
            // a new shape starts over: the blocks in progress and the locked vein or tunnel go
            LaserDrills.State s = LaserDrills.of(player);
            LaserDrillItem.clear(player.level(), s);
            LaserDrillItem.release(player, s);
        }
        return done;
    }

    /** #400, the server half of {@link Toggle}: false when refused (no drill in that hand, a kind it can't switch or hasn't fitted). */
    public static boolean toggle(ServerPlayer player, Toggle p) {
        if (p.hand() < 0 || p.hand() > 1) return false;
        ItemStack stack = player.getItemInHand(p.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (!LaserModules.setOn(stack, p.kind(), p.on())) return false;
        // what the beam works on may change (AOE, Range): start over
        LaserDrills.State s = LaserDrills.of(player);
        LaserDrillItem.clear(player.level(), s);
        LaserDrillItem.release(player, s);
        return true;
    }

    /** Sets one setting on a drill stack (server; GameTests call it too). */
    public static boolean set(ItemStack stack, int tier, int key, int value) {
        if (key == LaserDrillMath.K_SIZE) return setSize(stack, value);
        // part 4: Filter on / off is kept with the filter's boxes, there only with a Filter module
        if (key == LaserDrillMath.K_FILTER) {
            if (!LaserModules.fitted(stack).filter()) return false;
            LaserFilters.setFilter(stack, LaserFilters.filter(stack).withOn(value != 0));
            return true;
        }
        // #437: the Restore tab's settings are kept apart ({@code laser_drill_restore}), there only with a Restore module
        if (key == LaserDrillMath.K_RESTORE) {
            if (!LaserModules.fitted(stack).restore()) return false;
            // 437b: every option in one number; 437c: an option the drill's tier may not use keeps what it had
            boolean creative = stack.getItem() instanceof LaserDrillItem d && d.everything;
            LaserDrillRestore.setSettings(stack, LaserRestore.keepLocked(LaserDrillRestore.settings(stack), LaserRestore.Settings.unpack(value), tier, creative));
            return true;
        }
        LaserDrillMath.Settings now = LaserDrills.settings(stack);
        LaserDrillMath.Settings next = switch (key) {
            case LaserDrillMath.K_MODE, LaserDrillMath.K_FLOOR, LaserDrillMath.K_VOLUME, LaserDrillMath.K_MAGNET, LaserDrillMath.K_CHEST,
                 LaserDrillMath.K_LIGHT, LaserDrillMath.K_FILL, LaserDrillMath.K_TANK, LaserDrillMath.K_HUM, LaserDrillMath.K_MUTE,
                 LaserDrillMath.K_LENGTH -> now.with(key, value);
            // #473: Range is retired (the beam always has its full reach): refused, like any key the server doesn't know
            default -> null;
        };
        if (next == null) return false;
        LaserDrills.setSettings(stack, next);
        return true;
    }

    /** The size is Draconic's "Mining AOE" grid setting, there only with an AOE module; clamped to its range. */
    static boolean setSize(ItemStack stack, int radius) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null || !host.hasInt(LaserDrillItem.SIZE_PROP)) return false;
            IntegerProperty prop = host.getInt(LaserDrillItem.SIZE_PROP);
            prop.setValue(radius);
            prop.onValueChanged(stack);
            return true;
        }
    }
}
