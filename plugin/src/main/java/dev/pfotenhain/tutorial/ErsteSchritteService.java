package dev.pfotenhain.tutorial;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Begleitet die {@link ErsteSchritte} in neuen Städten (ab Fassung 2, also mit Gründungsbaum). Nach
 * Rundflug und Miras Begrüßung stellt es die Liste vor ({@link #beginnen}); danach schaut es alle zwei
 * Sekunden nach, was geschafft ist, hakt es ab, zahlt den Lohn und sagt, was als Nächstes kommt. Wer
 * alles geschafft hat, bekommt den Bonus und einen Eintrag im Tagebuch. Solange ein Dialog oder eine
 * Kamerafahrt läuft, wartet es damit.
 */
public final class ErsteSchritteService implements Listener, Runnable {

    /** Notizen im Spielstand: "schritte.giessen" = Tag, an dem der Schritt geschafft war. */
    static final String NOTIZ = "schritte.";
    /** Die Liste wurde vorgestellt. */
    static final String BEGONNEN = "schritte.begonnen";
    /** Alles geschafft. */
    static final String FERTIG = "schritte.fertig";
    /** So viele ruhige Runden (zu zwei Sekunden) nach dem Betreten, bevor eine verpasste Vorstellung nachkommt. */
    static final int NACHHOLEN_NACH = 5;

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRUEN = TextColor.color(0x6FB04A);

    private final StadtService staedte;
    private final SpielstandService staende;
    private final ItemCatalog catalog;
    private final Geldbeutel beutel;
    private final Notiz tagebuch;
    private final Consumer<Player> buchAuffrischen;
    private final Supplier<LocalDate> spieltag;
    private final Predicate<Player> beschaeftigt;
    private final Function<Player, Optional<Stadt>> imRathaus;
    /** Beim Betreten gab es schon eine Stadt, aber die Liste wurde nie vorgestellt (z. B. weg während der Gründung). */
    private final Map<UUID, Integer> nachholen = new HashMap<>();
    /** Waren seit dem Betreten schon im eigenen Rathaus (auch mitten in einem Gespräch mit Mira). */
    private final Set<UUID> imRathausGewesen = new HashSet<>();

    /**
     * @param buchAuffrischen schreibt das Tagebuch im Inventar neu
     * @param beschaeftigt    gerade im Dialog oder auf einer Kamerafahrt (dann wird nichts angesagt)
     * @param imRathaus       die Stadt, in deren Rathaus jemand gerade steht
     */
    public ErsteSchritteService(StadtService staedte, SpielstandService staende, ItemCatalog catalog, Geldbeutel beutel,
                                Notiz tagebuch, Consumer<Player> buchAuffrischen, Supplier<LocalDate> spieltag,
                                Predicate<Player> beschaeftigt, Function<Player, Optional<Stadt>> imRathaus) {
        this.staedte = staedte;
        this.staende = staende;
        this.catalog = catalog;
        this.beutel = beutel;
        this.tagebuch = tagebuch;
        this.buchAuffrischen = buchAuffrischen;
        this.spieltag = spieltag;
        this.beschaeftigt = beschaeftigt;
        this.imRathaus = imRathaus;
    }

    /** Was schon abgehakt ist. */
    static Set<ErsteSchritte> erledigt(Spielstand s) {
        Set<ErsteSchritte> out = ErsteSchritte.keine();
        for (ErsteSchritte x : ErsteSchritte.values()) {
            if (s.notiz(NOTIZ + x.id()) != null) out.add(x);
        }
        return out;
    }

    /** Die Liste fürs Tagebuch, solange sie läuft (sonst leer). */
    public static List<String> zeilen(Spielstand s) {
        if (s.notiz(BEGONNEN) == null || s.notiz(FERTIG) != null) return List.of();
        Set<ErsteSchritte> erledigt = erledigt(s);
        List<String> z = new ArrayList<>(ErsteSchritte.zeilen(erledigt));
        ErsteSchritte weiter = ErsteSchritte.naechster(erledigt);
        if (weiter != null) {
            z.add("");
            z.add(T.t("Als Nächstes: {0}", weiter.aufgabe()));
        }
        z.add("");
        z.add(T.t("Je Schritt {0}, alle zusammen {1} extra.", Eicheln.text(ErsteSchritte.LOHN), Eicheln.text(ErsteSchritte.BONUS)));
        return z;
    }

    /** Die eigene Stadt, wenn sie erste Schritte hat (Fassung 2 mit Gründungsbaum, fertig gebaut). */
    private Optional<Stadt> eigene(Player p) {
        return staedte.stadt(p.getUniqueId()).filter(s -> s.hatGruendungsbaum() && s.gebaut());
    }

    /** Stellt die Liste vor (einmal, nach Rundflug und Miras Begrüßung). */
    public void beginnen(Player p) {
        nachholen.remove(p.getUniqueId());
        if (!p.isOnline()) return;
        Spielstand s = staende.get(p);
        if (s.notiz(BEGONNEN) != null || s.notiz(FERTIG) != null) return;
        Optional<Stadt> stadt = eigene(p);
        if (stadt.isEmpty()) return;
        s.notiz(BEGONNEN, spieltag.get().toString());
        p.sendMessage(Component.text(T.t("✿ Deine ersten Schritte in {0}:", stadt.get().name()), AKZENT));
        for (String z : ErsteSchritte.zeilen(erledigt(s))) p.sendMessage(Component.text("  " + z, SANFT));
        p.sendMessage(Component.text(T.t("Für jeden Schritt gibt es {0}, für alle zusammen noch {1} dazu. Die Liste steht auch in deinem Tagebuch.",
                Eicheln.text(ErsteSchritte.LOHN), Eicheln.text(ErsteSchritte.BONUS)), SANFT));
        ErsteSchritte weiter = ErsteSchritte.naechster(erledigt(s));
        if (weiter != null) p.sendMessage(Component.text(T.t("Als Nächstes: {0}", weiter.aufgabe()), SANFT));
        buchAuffrischen.accept(p);
    }

    @Override
    public void run() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Spielstand s = staende.get(p);
            if (s.notiz(FERTIG) != null) continue;
            Optional<Stadt> eigene = eigene(p);
            if (eigene.isEmpty()) continue;
            Stadt stadt = eigene.get();
            UUID id = p.getUniqueId();
            if (imRathaus.apply(p).map(r -> r.besitzer().equals(stadt.besitzer())).orElse(false)) imRathausGewesen.add(id);
            if (beschaeftigt.test(p)) {
                nachholen.computeIfPresent(id, (k, n) -> 0);
                continue;
            }
            if (s.notiz(BEGONNEN) == null) {
                if (nachholen.containsKey(id) && nachholen.merge(id, 1, Integer::sum) >= NACHHOLEN_NACH) beginnen(p);
                continue;
            }
            abhaken(p, s, stadt);
        }
    }

    /** Hakt ab, was neu geschafft ist, zahlt den Lohn und sagt, was als Nächstes kommt. */
    private void abhaken(Player p, Spielstand s, Stadt stadt) {
        Set<ErsteSchritte> erledigt = erledigt(s);
        List<ErsteSchritte> neu = ErsteSchritte.neu(lage(p, s, stadt), erledigt);
        if (neu.isEmpty()) return;
        LocalDate heute = spieltag.get();
        int alle = ErsteSchritte.values().length;
        for (ErsteSchritte x : neu) {
            s.notiz(NOTIZ + x.id(), heute.toString());
            erledigt.add(x);
            p.sendMessage(Component.text(T.t("✔ Erste Schritte: {0} ({1} von {2})", x.titel(), erledigt.size(), alle), GRUEN));
            beutel.geben(p, ErsteSchritte.LOHN);
        }
        ErsteSchritte weiter = ErsteSchritte.naechster(erledigt);
        if (weiter != null) {
            p.sendMessage(Component.text(T.t("Als Nächstes: {0}", weiter.aufgabe()), SANFT));
        } else {
            s.notiz(FERTIG, heute.toString());
            beutel.geben(p, ErsteSchritte.BONUS);
            Titel.danach(p, Title.title(Component.text(T.t("Erste Schritte geschafft!"), AKZENT),
                    Component.text(T.t("{0} fühlt sich schon nach Zuhause an.", stadt.name()), SANFT),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800))),
                    () -> beutel.klang(p, "jingle.erfolg"));
            tagebuch.erlebt(p, Erlebnis.SCHRITTE, T.t("Die ersten Schritte in {0} geschafft.", stadt.name()));
        }
        buchAuffrischen.accept(p);
    }

    /** Was jemand schon getan hat: aus Stadt, Sammlung, Freundschaften und den Rathausbesuchen. */
    private ErsteSchritte.Lage lage(Player p, Spielstand s, Stadt stadt) {
        boolean fisch = false;
        boolean insekt = false;
        boolean fund = false;
        for (String id : s.sammlung().keySet()) {
            Optional<Kreatur> k = catalog.kreatur(id);
            if (k.isPresent()) {
                if (k.get().art() == Kreatur.Art.FISCH) fisch = true;
                else insekt = true;
            } else if (catalog.item(id).map(d -> d.gruppe() == ItemDef.Gruppe.FOSSIL).orElse(false)) {
                fund = true;
            }
        }
        boolean hallo = s.beziehungen().values().stream().anyMatch(b -> b.punkte() > 0);
        return new ErsteSchritte.Lage(stadt.baumPflege() > 0, stadt.obstgarten().geerntet() > 0, hallo, fisch, insekt, fund,
                imRathausGewesen.contains(p.getUniqueId()));
    }

    // ---- Ereignisse ---------------------------------------------------------------------------------

    /** Wer mit einer Stadt hereinkommt, deren Liste nie vorgestellt wurde, bekommt sie gleich nachgereicht. */
    @EventHandler
    public void da(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Spielstand s = staende.get(p);
        if (s.notiz(BEGONNEN) == null && s.notiz(FERTIG) == null && eigene(p).isPresent()) nachholen.put(p.getUniqueId(), 0);
    }

    @EventHandler
    public void weg(PlayerQuitEvent e) {
        nachholen.remove(e.getPlayer().getUniqueId());
        imRathausGewesen.remove(e.getPlayer().getUniqueId());
    }
}
