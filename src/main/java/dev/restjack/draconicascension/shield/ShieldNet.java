package dev.restjack.draconicascension.shield;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Shield Gauntlet dome packet (#500), server to client: one player's shield mode, tier and radius, so every client near
 * them draws the dome ({@code ShieldDomes}). Sent only when one of them changes (a few times a minute at most), and to a
 * player who starts seeing the wearer. Step 3: the dome's flags (planted, broken) and a planted dome's middle; a planted
 * dome is sent again every {@code ShieldService.PLANT_RESEND} ticks so players who walk up to it see it. The ripple
 * packet marks a hit. The dome is only a look: the server does the blocking.
 */
public final class ShieldNet {
    private ShieldNet() {}

    /** Players further away than this don't get the dome. */
    static final double SEND_RANGE = 128;

    /**
     * One wearer's dome. Step 3: {@link #flags} ({@link #PLANTED}: the dome stays at {@code x, y, z}, its middle, with
     * the ground {@code drop} blocks under it (#506); {@link #BROKEN}: overloaded and coming back, drawn as a faint grey
     * dome of the tier's radius). #506: {@link #GROUND_OFF} (the gauntlet's ground ring is off: no ring, the dome fades
     * out toward the ground) and the wearer's own look for their dome ({@link #ownLook}, 2 bits at {@link #LOOK_SHIFT}).
     * #509: a planted dome's time: {@code left} ticks of {@code total} when it was sent (total 0: no time limit), for the
     * countdown ring.
     */
    public record Dome(int entity, int tier, int mode, float radius, int flags, double x, double y, double z, float drop, int left,
                       int total) implements CustomPacketPayload {
        public static final int PLANTED = 1, BROKEN = 2, GROUND_OFF = 4, LOOK_SHIFT = 3;
        public static final Type<Dome> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shield_dome"));
        static final StreamCodec<RegistryFriendlyByteBuf, Dome> CODEC = StreamCodec.of((buf, d) -> {
            buf.writeVarInt(d.entity);
            buf.writeByte(d.tier);
            buf.writeByte(d.mode);
            buf.writeFloat(d.radius);
            buf.writeByte(d.flags);
            if ((d.flags & PLANTED) != 0) {
                buf.writeDouble(d.x);
                buf.writeDouble(d.y);
                buf.writeDouble(d.z);
                buf.writeFloat(d.drop);
                buf.writeVarInt(d.left);
                buf.writeVarInt(d.total);
            }
        }, buf -> {
            int entity = buf.readVarInt(), tier = buf.readByte(), mode = buf.readByte();
            float radius = buf.readFloat();
            int flags = buf.readByte();
            if ((flags & PLANTED) == 0) return new Dome(entity, tier, mode, radius, flags, 0, 0, 0, 0, 0, 0);
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            float drop = buf.readFloat();
            int left = buf.readVarInt();
            return new Dome(entity, tier, mode, radius, flags, x, y, z, drop, left, buf.readVarInt());
        });

        public ShieldMath.Mode modeEnum() {
            return ShieldMath.Mode.of(mode);
        }

        public boolean planted() {
            return (flags & PLANTED) != 0;
        }

        public boolean broken() {
            return (flags & BROKEN) != 0;
        }

        /** #506: the gauntlet's ground ring is off. */
        public boolean groundOff() {
            return (flags & GROUND_OFF) != 0;
        }

        /** #506: how the wearer wants to see their own dome (Normal, Faint, Hidden). */
        public ShieldMath.DomeLook ownLook() {
            return ShieldMath.DomeLook.of(flags >> LOOK_SHIFT & 3);
        }

        @Override
        public Type<Dome> type() {
            return TYPE;
        }
    }

    /**
     * Step 3, server to client: something hit {@code entity}'s shield at {@code x, y, z} (a point on its edge). The client
     * draws a small ring there that fades in half a second. At most one a tick per shield.
     */
    public record Ripple(int entity, float x, float y, float z) implements CustomPacketPayload {
        public static final Type<Ripple> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shield_ripple"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ripple> CODEC = StreamCodec.of((buf, r) -> {
            buf.writeVarInt(r.entity);
            buf.writeFloat(r.x);
            buf.writeFloat(r.y);
            buf.writeFloat(r.z);
        }, buf -> new Ripple(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

        @Override
        public Type<Ripple> type() {
            return TYPE;
        }
    }

    /**
     * Step 2, client to server: a Shield Gauntlet key was pressed. {@link #PULSE}: the knockback pulse; {@link #FRIENDS}:
     * the next friends setting; {@link #REFLECT}: reflect on or off (#506: the client sends neither now, the settings
     * screen does it; kept for older clients); step 3 {@link #PLANT}: plant the dome or pick it up. The server checks everything (worn, tier, energy,
     * cooldown) and answers on the action bar.
     */
    public record Key(int action) implements CustomPacketPayload {
        public static final int PULSE = 0, FRIENDS = 1, REFLECT = 2, PLANT = 3;
        /** #513: the Chrono burst on the block the wearer looks at (a gauntlet with the Chrono Burst Module). */
        public static final int CHRONO = 4;
        public static final Type<Key> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shield_key"));
        static final StreamCodec<RegistryFriendlyByteBuf, Key> CODEC = StreamCodec.of((buf, k) -> buf.writeByte(k.action),
                buf -> new Key(buf.readByte()));

        @Override
        public Type<Key> type() {
            return TYPE;
        }
    }

    /**
     * #506, client to server: the settings screen's choices for one gauntlet: {@code target}
     * ({@link ShieldService#TARGET_WORN} the working worn one, {@link ShieldService#TARGET_MAIN_HAND} the one in the main
     * hand), its {@link ShieldOptions}, reflect and friends. Sent on every change; the server checks it all
     * ({@link ShieldService#applySettings}).
     */
    public record Settings(int target, ShieldOptions options, boolean reflect, int friends) implements CustomPacketPayload {
        public static final Type<Settings> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shield_settings"));
        static final StreamCodec<RegistryFriendlyByteBuf, Settings> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeByte(m.target);
            ShieldOptions.STREAM.encode(buf, m.options);
            buf.writeBoolean(m.reflect);
            buf.writeByte(m.friends);
        }, buf -> new Settings(buf.readByte(), ShieldOptions.STREAM.decode(buf), buf.readBoolean(), buf.readByte()));

        @Override
        public Type<Settings> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("4").optional(); // 2: step 3's dome flags and ripple; 3: #506's settings and dome look; 4: #509's timer and My shots pass
        registrar.playToClient(Dome.TYPE, Dome.CODEC); // client handler: ShieldClient
        registrar.playToClient(Ripple.TYPE, Ripple.CODEC);
        registrar.playToServer(Key.TYPE, Key.CODEC, (key, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) ShieldService.onKey(p, key.action());
        }));
        registrar.playToServer(Settings.TYPE, Settings.CODEC, (m, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) ShieldService.applySettings(p, m.target(), m.options(), m.reflect(), m.friends());
        }));
    }

    static Dome dome(Player wearer, ShieldService.State s) {
        int flags = ShieldService.lookFlags(s);
        float radius = s.radius > 0 ? s.radius : (flags & Dome.BROKEN) != 0 ? ShieldService.tierRadius(s) : 0;
        Vec3 c = s.planted;
        if (c == null) return new Dome(wearer.getId(), Math.max(0, s.tier), s.mode.ordinal(), radius, flags, 0, 0, 0, 0, 0, 0);
        int total = s.plantedTotal, left = total <= 0 ? 0 : (int) Math.max(0, Math.min(total, s.plantedUntil - wearer.level().getGameTime()));
        return new Dome(wearer.getId(), Math.max(0, s.tier), s.mode.ordinal(), radius, flags, c.x, c.y, c.z, s.plantedDrop, left, total);
    }

    /** Sends the wearer's dome to every real player near them, or near the planted dome, who has DA (the wearer too). */
    static void sendNear(Player wearer, ShieldService.State s) {
        if (!(wearer.level() instanceof ServerLevel level)) return;
        Dome dome = dome(wearer, s);
        double r2 = SEND_RANGE * SEND_RANGE;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(wearer) > r2 && (s.planted == null || p.distanceToSqr(s.planted) > r2)) continue;
            sendTo(p, dome);
        }
    }

    static void sendTo(ServerPlayer p, CustomPacketPayload packet) {
        if (p instanceof FakePlayer || p.connection == null) return;
        if (p.connection.hasChannel(packet.type())) PacketDistributor.sendToPlayer(p, packet);
    }

    /** Step 3: a ripple at {@code at} on the shield's edge, to every real player within {@value #RIPPLE_RANGE} blocks of it. */
    static void ripple(ServerLevel level, Player wearer, Vec3 at) {
        Ripple r = new Ripple(wearer.getId(), (float) at.x, (float) at.y, (float) at.z);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) <= RIPPLE_RANGE * RIPPLE_RANGE) sendTo(p, r);
    }

    /** Players further from a hit than this don't get its ripple (the client draws domes up to 96 blocks away). */
    static final double RIPPLE_RANGE = 64;
}
