package dev.pfotenhain.bewohner;

import dev.pfotenhain.stadt.Stadt;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Entscheidungen rund um die Nachbarschaft, ohne Welt und ohne Zeitgeber: wer weiterziehen möchte und
 * welche Lieblingswörter zur Wahl stehen.
 */
public final class Nachbarschaft {

    private Nachbarschaft() {
    }

    /**
     * Möchte heute jemand weiterziehen? Nur in einer vollen Stadt, nur wenn gerade niemand fragt oder
     * packt, nicht kurz nach dem letzten Ein- oder Auszug und nur mit etwas Glück ({@code chance} Prozent).
     * Infrage kommt, wer seit mindestens {@code abTagen} Tagen da ist und nicht gerade gebeten wurde zu bleiben.
     *
     * @param ausgenommen wer heute auf keinen Fall fragt (z. B. wer Geburtstag hat)
     */
    public static Optional<Stadt.Nachbar> umzugWaehlen(List<Stadt.Nachbar> alle, int platz, LocalDate letzterEinzug,
                                                       LocalDate letzterAuszug, LocalDate heute, int abTagen, int pause,
                                                       int chance, Predicate<String> ausgenommen, RandomGenerator r) {
        if (platz <= 0 || alle.size() < platz) return Optional.empty();
        if (alle.stream().anyMatch(n -> n.umzug() != null || n.auszug() != null)) return Optional.empty();
        if (letzterAuszug != null && ChronoUnit.DAYS.between(letzterAuszug, heute) < pause) return Optional.empty();
        if (letzterEinzug != null && ChronoUnit.DAYS.between(letzterEinzug, heute) < pause) return Optional.empty();
        if (r.nextInt(100) >= chance) return Optional.empty();
        List<Stadt.Nachbar> kandidaten = alle.stream()
                .filter(n -> ChronoUnit.DAYS.between(n.seit(), heute) >= abTagen)
                .filter(n -> n.bleibt() == null || n.bleibt().isBefore(heute))
                .filter(n -> !ausgenommen.test(n.id()))
                .toList();
        if (kandidaten.isEmpty()) return Optional.empty();
        return Optional.of(kandidaten.get(r.nextInt(kandidaten.size())));
    }

    /**
     * Drei Wörter zur Auswahl, ohne das aktuelle. Hat der Nachbar schon ein beigebrachtes Wort, ist das
     * eigene als drittes wieder dabei, damit man zurück kann.
     */
    public static List<String> vorschlaege(List<String> liste, String eigenes, String aktuell, RandomGenerator r) {
        List<String> pool = new ArrayList<>(liste);
        pool.remove(aktuell);
        pool.remove(eigenes);
        for (int i = pool.size() - 1; i > 0; i--) Collections.swap(pool, i, r.nextInt(i + 1));
        List<String> drei = new ArrayList<>(pool.subList(0, Math.min(3, pool.size())));
        if (!aktuell.equals(eigenes)) {
            if (drei.size() == 3) drei.set(2, eigenes);
            else drei.add(eigenes);
        }
        while (drei.size() < 3) drei.add(drei.isEmpty() ? eigenes : drei.getLast());
        return drei;
    }
}
