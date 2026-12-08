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
 */
public record Charakter(String id, String name, int wachVon, int wachBis, Map<String, Integer> orte,
                        Set<Geschmack.Art> mag, Set<Geschmack.Art> magNicht, Map<String, Integer> wuensche,
                        String hobby, List<String> dankeschoen, List<String> gedanken) {

    public static final List<String> ORTE = List.of("platz", "ufer", "strand", "wiese", "bahnsteig", "nachbarn",
            "besuch", "zuhause");
    public static final List<String> WUNSCH_ARTEN = List.of("fisch", "insekt", "blume", "essen");

    /** Ist man zu dieser Stunde wach? */
    public boolean wach(int stunde) {
        if (wachVon == wachBis) return true;
        return wachVon < wachBis ? stunde >= wachVon && stunde < wachBis : stunde >= wachVon || stunde < wachBis;
    }
}
