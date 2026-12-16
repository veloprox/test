package dev.pfotenhain.bewohner;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Wie ein Nachbar tickt: wann er wach ist, wo er gern spazieren geht, worüber er sich freut.
 *
 * @param wachVon     Stunde des Aufstehens
 * @param wachBis     Stunde des Schlafengehens (zählt nicht mehr mit; kleiner als wachVon = nach Mitternacht)
 * @param orte        Gewichte für Spaziergänge (siehe {@link #ORTE})
 * @param wuensche    Gewichte für Wünsche: fisch, insekt, blume, essen
 * @param dankeschoen Geschenke beim Aufstieg der Freundschaft, z. B. "CAKE" oder "COOKIE 8"
 * @param gehen       Schrittweite pro Tick in Blöcken (0,1 = gemütliches Spaziertempo)
 * @param regenScheu  bleibt bei Regen und Schnee oft zu Hause
 * @param zeichen     kleines Zeichen über dem Kopf, wenn ein Gedanke erscheint (siehe {@link #ZEICHEN})
 * @param einrichtung Lieblingssets aus moebel.yml: Stehen davon drei Stücke in einem Zimmer, gibt es beim
 *                    Hausbesuch eine Pfote mehr
 * @param zimmer      so ist das eigene Zimmer eingerichtet (dazu kommt das Lieblingsmöbel jedes Nachbarn)
 */
public record Charakter(String id, String name, int wachVon, int wachBis, Map<String, Integer> orte,
                        Set<Geschmack.Art> mag, Set<Geschmack.Art> magNicht, Map<String, Integer> wuensche,
                        String hobby, List<String> dankeschoen, List<String> gedanken, double gehen,
                        boolean regenScheu, String zeichen, List<String> einrichtung, List<Zimmerstueck> zimmer) {

    public static final List<String> ORTE = List.of("platz", "ufer", "strand", "wiese", "bahnsteig", "nachbarn",
            "besuch", "zuhause");
    public static final List<String> WUNSCH_ARTEN = List.of("fisch", "insekt", "blume", "essen");
    /** Zeichen bei Gedanken: keins, Noten, Glitzer oder schwebende Buchstaben. */
    public static final List<String> ZEICHEN = List.of("keins", "noten", "glitzer", "buchstaben");
    public static final double GEHEN_MIN = 0.05;
    public static final double GEHEN_MAX = 0.2;
    public static final double GEHEN_STANDARD = 0.1;

    public Charakter {
        gehen = Math.max(GEHEN_MIN, Math.min(GEHEN_MAX, gehen));
        if (zeichen == null || !ZEICHEN.contains(zeichen)) zeichen = "keins";
        einrichtung = einrichtung == null ? List.of() : List.copyOf(einrichtung);
        zimmer = zimmer == null ? List.of() : List.copyOf(zimmer);
    }

    /** Ohne besondere Eigenheiten: Spaziertempo, Regen egal, kein Zeichen. */
    public Charakter(String id, String name, int wachVon, int wachBis, Map<String, Integer> orte,
                     Set<Geschmack.Art> mag, Set<Geschmack.Art> magNicht, Map<String, Integer> wuensche,
                     String hobby, List<String> dankeschoen, List<String> gedanken) {
        this(id, name, wachVon, wachBis, orte, mag, magNicht, wuensche, hobby, dankeschoen, gedanken,
                GEHEN_STANDARD, false, "keins", List.of(), List.of());
    }

    /** Ist man zu dieser Stunde wach? */
    public boolean wach(int stunde) {
        if (wachVon == wachBis) return true;
        return wachVon < wachBis ? stunde >= wachVon && stunde < wachBis : stunde >= wachVon || stunde < wachBis;
    }
}
