package dev.restjack.draconicascension.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * The one set of DA screen and alarm sounds (#140). Every sound is vanilla; no new files. The full list of what DA
 * plays, with volumes, is {@code docs/ui/SOUNDS.md}.
 * <ul>
 *     <li><b>Click</b>: the vanilla UI click at pitch 1, the same sound Brandon's Core's {@code GuiButton} plays. DA's
 *     own clickable parts (rows, cells, toggles) call {@link Client#click()} so every screen sounds the same.</li>
 *     <li><b>Alarm</b>: a low note-block bell. The Sound way of the shared alerts (#123: Core Monitor and the rest),
 *     its Test button, and the Rift Meter's alarm all ring this one bell.</li>
 *     <li><b>Weave chime</b>: the Crystal Weave's link and card sound ({@link #weave}), soft, at most once per
 *     {@link #WEAVE_GAP_TICKS} per crystal.</li>
 *     <li><b>Repeat gap</b>: a machine that works every few ticks plays its sound at most once per
 *     {@link #MACHINE_GAP_TICKS} ({@link #due}).</li>
 * </ul>
 * The numbers and {@link #due} are plain Java. The play methods are server or common code; {@link Client} is client
 * only and is never loaded on a server.
 */
public final class UiSounds {
    private UiSounds() {}

    /** Click pitch: 1, like Brandon's Core's buttons. */
    public static final float CLICK_PITCH = 1F;
    /** Alarm bell volume: 1 (vanilla full volume, heard to 16 blocks). */
    public static final float ALARM_VOLUME = 1F;
    /** Alarm bell pitch: low and calm, not shrill. */
    public static final float ALARM_PITCH = 0.6F;
    /** Shortest gap between two rings of a block alarm that keeps ringing (the Rift Meter): 2 s. */
    public static final int ALARM_GAP_TICKS = 40;
    /** Shortest gap between two work sounds of a fast machine (the Mob Grinder's strike): 0.5 s. */
    public static final int MACHINE_GAP_TICKS = 10;
    /** Teleport whoosh (#162): soft, so a busy pedestal is not loud. */
    public static final float TRAVEL_VOLUME = 0.4F;
    /** Teleport whoosh pitch: a little high, light. */
    public static final float TRAVEL_PITCH = 1.2F;
    /** Shortest gap between two whooshes for the same traveller (#162): 1 s, so a quick hop back is one sound. */
    public static final int TRAVEL_GAP_TICKS = 20;

    /** Crystal Weave chime (#80, #140): soft, a small click-like sound for a link or a card. */
    public static final float WEAVE_VOLUME = 0.5F;
    /** Crystal Weave chime pitch: high and light, apart from the Rift Vault's lower amethyst chime (0.6). */
    public static final float WEAVE_PITCH = 1.4F;
    /** Shortest gap between two Weave chimes of one crystal: 0.5 s, so a held right-click with the binder is one chime. */
    public static final int WEAVE_GAP_TICKS = 10;

    /** True when a sound last played at {@code last} (game time; negative = never) may play again at {@code now}. */
    public static boolean due(long now, long last, int gapTicks) {
        return last < 0 || now < last || now - last >= gapTicks;
    }

    /** The alarm bell at a block: everyone near it hears it. Server side. */
    public static void alarmAt(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, ALARM_VOLUME, ALARM_PITCH);
    }

    /** The alarm bell at a player: only they hear it (alerts and their Test). */
    public static void alarmTo(ServerPlayer p) {
        p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_BELL, SoundSource.BLOCKS, p.getX(), p.getY(), p.getZ(),
                ALARM_VOLUME, ALARM_PITCH, p.getRandom().nextLong()));
    }

    /**
     * The teleport whoosh (#162): vanilla's player teleport sound, soft. Pedestal and tablet trips play it where the
     * traveller leaves and where they land ({@code PedestalTravel.send}, with a {@link #TRAVEL_GAP_TICKS} repeat guard).
     */
    public static void whoosh(Level level, double x, double y, double z) {
        level.playSound(null, x, y, z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, TRAVEL_VOLUME, TRAVEL_PITCH);
    }

    /**
     * The Crystal Weave chime at a crystal (#80, #140): the amethyst chime when a link or a wireless card goes in
     * ({@code made}), the amethyst hit when a link comes out. Everyone near hears it. The caller keeps the
     * {@link #WEAVE_GAP_TICKS} repeat guard ({@code WeaveTile}).
     */
    public static void weave(Level level, BlockPos pos, boolean made) {
        level.playSound(null, pos, made ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, WEAVE_VOLUME, WEAVE_PITCH);
    }

    /**
     * #320: a Weave Upgrade Kit raised a crystal: {@code upgrade} (the Weave's {@code block.weave.upgrade}, the beacon
     * "power select" like the Vault kit's) at the Weave pitch, then the link chime. Once per kit use, so no repeat guard.
     */
    public static void weaveUpgrade(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent upgrade) {
        level.playSound(null, pos, upgrade, SoundSource.BLOCKS, 0.6F, WEAVE_PITCH);
        weave(level, pos, true);
    }

    /**
     * A repeat guard per thing (a player, a mob), for sounds that follow a thing rather than a block (#162). Plain Java:
     * remembers the last game time per key and forgets keys that are a full gap old, so it stays small.
     */
    public static final class Gaps<K> {
        private final int gapTicks;
        private final java.util.Map<K, Long> last = new java.util.HashMap<>();

        public Gaps(int gapTicks) {
            this.gapTicks = gapTicks;
        }

        /** True (and remembered) when {@code key} may play again at {@code now}. */
        public boolean due(K key, long now) {
            Long at = last.get(key);
            if (at != null && !UiSounds.due(now, at, gapTicks)) return false;
            if (last.size() > 64) last.values().removeIf(t -> UiSounds.due(now, t, gapTicks));
            last.put(key, now);
            return true;
        }

        public int size() {
            return last.size();
        }

        public void clear() {
            last.clear();
        }
    }

    /** Client-only sounds; loaded only when a screen calls them. */
    public static final class Client {
        private Client() {}

        /** The button click, for DA's own clickable parts. */
        public static void click() {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, CLICK_PITCH));
        }
    }
}
