package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.entity.FishHook;
import org.bukkit.event.player.PlayerFishEvent;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Angeln in Pfotenhain: Statt Kabeljau beißen Fische passend zu Gewässer, Monat, Uhrzeit und Wetter. */
public final class AngelService implements Listener {

    private static final double KRAM_CHANCE = 0.06;

    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final TimeService time;
    private final Fang fang;
    private final Predicate<World> pfotenhainWelt;
    /** Die Welt der Wolkeninsel: Dort beißen nur ihre eigenen Fische an (und anderswo nie). */
    private Predicate<World> inselWelt = w -> false;
    private final Function<Location, Optional<Kreatur.Ort>> gewaesserHinweis;
    private final boolean sued;
    /**
     * Wie lange dieser Spieler an seinem Ort auf einen Biss wartet (1 = normal; mit der Charta
     * „Anglerglück“ oder Elios Geduldstee weniger).
     */
    private final ToDoubleFunction<Player> wartezeit;

    public AngelService(ItemCatalog catalog, ItemFactory items, TimeService time, Fang fang,
                        Predicate<World> pfotenhainWelt, Function<Location, Optional<Kreatur.Ort>> gewaesserHinweis,
                        boolean sued, ToDoubleFunction<Player> wartezeit) {
        this.catalog = catalog;
        this.items = items;
        this.time = time;
        this.fang = fang;
        this.pfotenhainWelt = pfotenhainWelt;
        this.gewaesserHinweis = gewaesserHinweis;
        this.sued = sued;
        this.wartezeit = wartezeit;
    }

    /** Beim Auswerfen: Mit der Regel „Anglerglück“ oder nach einem Geduldstee beißen die Fische schneller an. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onAuswerfen(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.FISHING || !pfotenhainWelt.test(e.getPlayer().getWorld())) return;
        double faktor = wartezeit.applyAsDouble(e.getPlayer());
        if (faktor >= 1.0 || faktor <= 0) return;
        FishHook haken = e.getHook();
        int min = Math.max(1, (int) Math.round(haken.getMinWaitTime() * faktor));
        int max = Math.max(min, (int) Math.round(haken.getMaxWaitTime() * faktor));
        haken.setWaitTime(min, max);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player p = e.getPlayer();
        if (!pfotenhainWelt.test(p.getWorld()) || !(e.getCaught() instanceof Item beute)) return;
        Location haken = e.getHook().getLocation();
        Kreatur.Ort ort = gewaesserHinweis.apply(haken).orElseGet(() -> gewaesser(haken));
        var r = ThreadLocalRandom.current();
        Moment m = time.moment(p);
        boolean insel = inselWelt.test(p.getWorld());
        List<Kreatur> moeglich = Verfuegbarkeit.verfuegbar(catalog.kreaturen(Kreatur.Art.FISCH), ort, m, sued, insel);
        if (r.nextDouble() < KRAM_CHANCE || moeglich.isEmpty()) {
            // über den Wolken wirft niemand Stiefel weg: dort hängt höchstens Seetang am Haken
            String id = insel || ort == Kreatur.Ort.MEER && r.nextBoolean() ? "seetang"
                    : List.of("stiefel", "dose", "seetang").get(r.nextInt(3));
            Optional<ItemDef> kram = catalog.item(id);
            if (kram.isEmpty()) return;
            beute.setItemStack(items.create(id, 1));
            fang.kram(p, kram.get());
            return;
        }
        Kreatur k = Verfuegbarkeit.gewichtet(moeglich, Kreatur::seltenheit, r);
        int cm = Verfuegbarkeit.groesse(k, r);
        beute.setItemStack(items.create(k.id(), 1));
        fang.gefangen(p, k, cm);
    }

    /** Welche Welt die Wolkeninsel ist (dort gibt es nur deren Fische). */
    public void wolkeninsel(Predicate<World> insel) {
        this.inselWelt = insel == null ? w -> false : insel;
    }

    /** Fluss, Teich oder Meer? Erst nach Biom, sonst nach der Größe der Wasserfläche. */
    public static Kreatur.Ort gewaesser(Location l) {
        World w = l.getWorld();
        Biome b = w.getBiome(l.getBlockX(), l.getBlockY(), l.getBlockZ());
        String key = b.key().value().toLowerCase(Locale.ROOT);
        if (key.contains("ocean") || key.contains("beach") || key.contains("shore")) return Kreatur.Ort.MEER;
        if (key.contains("river")) return Kreatur.Ort.FLUSS;
        if (key.contains("swamp")) return Kreatur.Ort.TEICH;
        int wasser = 0;
        int y = l.getBlockY();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                Material m = w.getBlockAt(l.getBlockX() + dx, y, l.getBlockZ() + dz).getType();
                Material unten = w.getBlockAt(l.getBlockX() + dx, y - 1, l.getBlockZ() + dz).getType();
                if (m == Material.WATER || unten == Material.WATER) wasser++;
            }
        }
        if (wasser < 60) return Kreatur.Ort.TEICH;
        return wasser > 250 ? Kreatur.Ort.MEER : Kreatur.Ort.FLUSS;
    }
}
