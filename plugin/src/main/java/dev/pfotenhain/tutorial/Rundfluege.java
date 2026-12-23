package dev.pfotenhain.tutorial;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.gasse.LindengasseService;
import dev.pfotenhain.gemeinde.Rathaus;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Die beiden Rundflüge des Tutorials: über die Lindengasse beim allerersten Besuch (er endet vor der
 * Figur am Bahnhof, die begrüßt) und über die eigene Stadt gleich nach der Gründung (er endet vor der
 * Haustür). Die Wege werden abseits des Hauptthreads berechnet; geht etwas schief, folgt einfach,
 * was danach kommen soll.
 */
public final class Rundfluege {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor HELL = TextColor.color(0xFFF4E0);

    private final Plugin plugin;
    private final Kamerafahrt kamera;
    private final StadtService staedte;
    private final LindengasseService gasse;
    /** Was in der Lindengasse steht (ändert sich nur mit lindengasse.yml, also einmal gerechnet). */
    private volatile Kamerawege.Hoehen gassenHoehen;
    private volatile Gassenplan gassenHoehenPlan;

    public Rundfluege(Plugin plugin, Kamerafahrt kamera, StadtService staedte, LindengasseService gasse) {
        this.plugin = plugin;
        this.kamera = kamera;
        this.staedte = staedte;
        this.gasse = gasse;
    }

    /**
     * Rundflug über die eigene, eben gegründete Stadt. Er endet vor der Haustür, auch wenn man mit dem Zug
     * gekommen ist; ohne Rundflug geht es gleich dorthin.
     */
    public void stadt(Player p, Stadt s, Runnable danach) {
        World w = staedte.welt();
        if (w == null || p.getWorld() != w) {
            danach.run();
            return;
        }
        Location ende = staedte.tuer(s);
        Component titel = Component.text(s.name(), AKZENT);
        Component untertitel = Component.text(T.t("Willkommen in deiner neuen Stadt!"), HELL);
        if (!kamera.an()) {
            Titel.zeigen(p, Title.title(titel, untertitel,
                    Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(3), Duration.ofMillis(800))));
            hin(p, ende, danach);
            return;
        }
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        int[] rathaus = s.gemeinde().rathaus();
        CompletableFuture.supplyAsync(() -> {
            StadtLayout l = staedte.layout(s);
            Kamerawege.Hoehen h = Kamerawege.hoehen(l);
            int[] k = rathaus != null ? rathaus : Rathaus.suchen(l, List.of());
            if (k != null) Kamerawege.rathaus(h, Rathaus.flaeche(k), Rathaus.plan(k[2]).hoehe());
            return Kamerawege.verschoben(Kamerawege.stadt(l, h, Kamerafahrt.ziel(ende, mx, mz)), mx, mz);
        }).whenCompleteAsync((weg, fehler) -> fliegen(p, w, weg, fehler, titel, untertitel, ende, danach),
                Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /**
     * Rundflug über die Lindengasse, der vor {@code figur} am Bahnhof endet ({@code name}: wie sie heißt).
     * Steht die Figur nicht am Bahnhof oder ist die Gasse aus, folgt gleich {@code danach}.
     */
    public void gasse(Player p, String figur, String name, Runnable danach) {
        World w = gasse.welt();
        Gassenplan plan = gasse.plan();
        boolean amBahnhof = plan != null && plan.haus("bahnhof").map(h -> figur.equals(h.figur())).orElse(false);
        if (!kamera.an() || !gasse.aktiv() || w == null || p.getWorld() != w || !amBahnhof) {
            danach.run();
            return;
        }
        Location ende = gasse.vorFigur(figur, 2.5);
        Component titel = Component.text(T.t("Willkommen!"), AKZENT);
        Component untertitel = Component.text(T.t("Das ist die Lindengasse, die Mitte für alle."), HELL);
        CompletableFuture.supplyAsync(() -> {
            Kamerawege.Hoehen h = gassenHoehen;
            if (h == null || gassenHoehenPlan != plan) {
                h = Kamerawege.hoehen(LindengasseLayout.get(), plan);
                gassenHoehen = h;
                gassenHoehenPlan = plan;
            }
            return Kamerawege.gasse(h, Kamerafahrt.ziel(ende, 0, 0), name);
        }).whenCompleteAsync((weg, fehler) -> fliegen(p, w, weg, fehler, titel, untertitel, ende, danach),
                Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    private void fliegen(Player p, World w, List<Bahn.Wegpunkt> weg, Throwable fehler, Component titel,
                         Component untertitel, Location ende, Runnable danach) {
        if (!p.isOnline()) return;
        if (fehler != null || weg == null) {
            plugin.getLogger().log(Level.WARNING, T.t("Rundflug für {0} ließ sich nicht berechnen", p.getName()), fehler);
            hin(p, ende, danach);
            return;
        }
        kamera.starten(p, w, weg, titel, untertitel, ende, danach);
    }

    /** Ohne Rundflug gleich dorthin, wo er geendet hätte, und dann weiter. */
    private static void hin(Player p, Location ende, Runnable danach) {
        if (ende == null || ende.getWorld() != p.getWorld()) {
            danach.run();
            return;
        }
        p.teleportAsync(ende).whenComplete((ok, fehler) -> danach.run());
    }
}
