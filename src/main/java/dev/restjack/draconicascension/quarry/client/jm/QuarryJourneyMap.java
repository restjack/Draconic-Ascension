package dev.restjack.draconicascension.quarry.client.jm;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.quarry.QuarryMapMarks;
import dev.restjack.draconicascension.quarry.QuarryMapNet;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.JourneyMapPlugin;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.MapPolygon;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.model.TextProperties;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #583: the Crystal Quarry on JourneyMap. JourneyMap finds this class by its annotation and calls {@link #initialize};
 * no DA code names it, so without JourneyMap it is never loaded and DA runs as before (the chat waypoints of Locate stay
 * the way to mark a spot). While loaded it asks the server for the player's quarries every
 * {@value QuarryMapMarks#ASK_TICKS} ticks ({@link QuarryMapNet}) and shows each one as a waypoint at the controller
 * (not saved by JourneyMap) and an outline of its job area, both coloured by state ({@link QuarryMapMarks}). A quarry
 * is redrawn only when its state kind or area changes.
 */
@JourneyMapPlugin(apiVersion = IClientAPI.API_VERSION)
public final class QuarryJourneyMap implements IClientPlugin {
    private @Nullable IClientAPI api;
    private int ticks = QuarryMapMarks.ASK_TICKS - 40; // the first ask two seconds into a world

    private record Shown(String look, Waypoint waypoint, @Nullable PolygonOverlay outline) {}

    private final Map<String, Shown> shown = new HashMap<>();
    private boolean warned;

    @Override
    public String getModId() {
        return MODID;
    }

    @Override
    public void initialize(IClientAPI jm) {
        api = jm;
        QuarryMapNet.listener = marks -> Minecraft.getInstance().execute(() -> update(marks));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    private void tick() {
        if (Minecraft.getInstance().player == null) {
            ticks = QuarryMapMarks.ASK_TICKS - 40;
            return;
        }
        if (++ticks < QuarryMapMarks.ASK_TICKS) return;
        ticks = 0;
        QuarryMapNet.sender.run();
    }

    private void update(List<QuarryMapMarks.Mark> marks) {
        IClientAPI jm = api;
        if (jm == null) return;
        Set<String> keep = new HashSet<>();
        for (QuarryMapMarks.Mark m : marks) {
            ResourceKey<Level> dim = dimension(m.dim());
            if (dim == null) continue;
            keep.add(m.key());
            Shown old = shown.get(m.key());
            if (old != null && old.look().equals(m.look())) continue;
            if (old != null) hide(jm, old);
            try {
                shown.put(m.key(), show(jm, m, dim));
            } catch (Exception ex) {
                shown.remove(m.key());
                if (!warned) DraconicAscension.LOG.warn("JourneyMap would not show a Crystal Quarry: {}", ex.toString());
                warned = true;
            }
        }
        for (String k : new ArrayList<>(shown.keySet())) {
            if (!keep.contains(k)) hide(jm, shown.remove(k));
        }
    }

    private static Shown show(IClientAPI jm, QuarryMapMarks.Mark m, ResourceKey<Level> dim) throws Exception {
        QuarryMapMarks.Kind kind = m.kind();
        BlockPos pos = BlockPos.of(m.pos());
        String name = Component.translatable("screen.draconicascension.quarry.worldmap.name",
                Component.translatable("screen.draconicascension.quarry.worldmap." + kind.key())).getString();
        Waypoint wp = WaypointFactory.createClientWaypoint(MODID, pos, name, dim, false);
        wp.setName(name);
        wp.setColor(kind.rgb());
        wp.setPersistent(false);
        jm.addWaypoint(MODID, wp);
        PolygonOverlay outline = null;
        int[] area = m.area();
        if (area != null) {
            List<BlockPos> points = new ArrayList<>();
            for (int[] c : QuarryMapMarks.corners(area)) points.add(new BlockPos(c[0], pos.getY(), c[1]));
            ShapeProperties shape = new ShapeProperties().setStrokeColor(kind.rgb()).setStrokeOpacity(0.9F).setStrokeWidth(2F)
                    .setFillColor(kind.rgb()).setFillOpacity(0.15F);
            outline = new PolygonOverlay(MODID, dim, shape, new MapPolygon(points));
            outline.setOverlayGroupName("Crystal Quarry").setTitle(name)
                    .setTextProperties(new TextProperties().setColor(kind.rgb()).setOpacity(1F));
            jm.show(outline);
        }
        return new Shown(m.look(), wp, outline);
    }

    private static void hide(IClientAPI jm, Shown s) {
        jm.removeWaypoint(MODID, s.waypoint());
        if (s.outline() != null) jm.remove(s.outline());
    }

    private static @Nullable ResourceKey<Level> dimension(String dim) {
        Identifier id = Identifier.tryParse(dim);
        return id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
    }
}
