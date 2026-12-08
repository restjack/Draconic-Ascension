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

    /** Client-only sounds; loaded only when a screen calls them. */
    public static final class Client {
        private Client() {}

        /** The button click, for DA's own clickable parts. */
        public static void click() {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, CLICK_PITCH));
        }
    }
}
