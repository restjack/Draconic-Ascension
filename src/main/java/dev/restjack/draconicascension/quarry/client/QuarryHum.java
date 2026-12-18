package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryRing;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.quarry.QuarryVolume;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/**
 * #585: the Crystal Quarry's running sounds on the client ({@link QuarryRing}): a soft loop (vanilla's beacon hum, DA
 * ships no sound files) at the controller while it mines or restores (restoring a little lower), at the quarry's Sound
 * volume and only within {@value QuarryRing#HUM_RANGE} blocks; a start sound when it starts working and a stop sound when
 * it stops (not when it finishes: the server's done chime plays then). Nothing on the first tick a quarry is seen, so
 * walking up to a running quarry does not play its start sound.
 */
final class QuarryHum extends AbstractTickableSoundInstance {
    private static final Map<BlockPos, State> ALL = new HashMap<>();

    private static final class State {
        boolean working, known;
        long seen;
        QuarryHum hum;
    }

    private final QuarryTile tile;

    private QuarryHum(QuarryTile t) {
        super(SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.tile = t;
        this.looping = true;
        this.delay = 0;
        BlockPos c = t.getBlockPos();
        this.x = c.getX() + 0.5;
        this.y = c.getY() + 1.5;
        this.z = c.getZ() + 0.5;
        update();
    }

    private boolean update() {
        volume = QuarryRing.humVolume(tile.volume.get());
        pitch = QuarryRing.humPitch(tile.stateNow() == QuarryMath.State.RESTORING);
        return volume > 0;
    }

    @Override
    public void tick() {
        if (tile.isRemoved() || !QuarryFrame.working(tile.stateNow()) || !near(tile) || !update()) stop();
    }

    private static boolean near(QuarryTile t) {
        var p = Minecraft.getInstance().player;
        return p != null && p.distanceToSqr(t.getBlockPos().getCenter()) <= QuarryRing.HUM_RANGE * QuarryRing.HUM_RANGE;
    }

    /** Once a client tick for each quarry the client has (from {@link QuarryFrameFx}). */
    static void tick(QuarryTile t, ClientLevel level) {
        long now = dev.restjack.draconicascension.ui.ScreenClock.ticks(level.getGameTime());
        if (now % 100 == 0) ALL.entrySet().removeIf(e -> { // quarries no longer ticking here
            boolean gone = now - e.getValue().seen > 40 || now < e.getValue().seen;
            if (gone && e.getValue().hum != null) e.getValue().hum.stop();
            return gone;
        });
        State s = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new State());
        s.seen = now;
        boolean working = QuarryFrame.working(t.stateNow());
        if (s.known && working != s.working && near(t)) {
            float v = QuarryVolume.scale(0.5F, t.volume.get());
            if (v > 0 && working) level.playLocalSound(t.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, v, 1.4F, false);
            else if (v > 0 && t.stateNow() != QuarryMath.State.FINISHED)
                level.playLocalSound(t.getBlockPos(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, v * 0.8F, 1.5F, false);
        }
        s.known = true;
        s.working = working;
        if (working && near(t) && QuarryRing.humVolume(t.volume.get()) > 0 && (s.hum == null || s.hum.isStopped())) {
            s.hum = new QuarryHum(t);
            Minecraft.getInstance().getSoundManager().play(s.hum);
        }
    }

    /** Logout or a level change. */
    static void clear() {
        for (State s : ALL.values()) if (s.hum != null) s.hum.stop();
        ALL.clear();
    }
}
