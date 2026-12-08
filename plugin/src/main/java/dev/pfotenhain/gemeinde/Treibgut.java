package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Feld;
import dev.pfotenhain.stadt.StadtLayout.Punkt;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * Treibgut: Jeden Tag spülen Fluss und Meer ein bis drei Stücke an Strand und Ufer. Man sammelt sie
 * mit einem Klick ein. Was über Nacht liegen bleibt, drückt im Stadtbericht die Ordnung.
 *
 * @param x    relativ zur Stadtmitte
 * @param z    relativ zur Stadtmitte
 * @param item Gegenstand aus items.yml (Gruppe kram)
 * @param tag  Spieltag, an dem es angespült wurde
 */
public record Treibgut(int x, int z, String item, LocalDate tag) {

    /** Was angespült wird; Seetang doppelt so oft wie Stiefel und Dosen. */
    public static final List<String> SORTEN = List.of("seetang", "seetang", "stiefel", "dose");
    /** So weit liegen zwei Stücke mindestens auseinander. */
    static final int ABSTAND = 6;

    /**
     * Alle Stellen, an denen Treibgut liegen kann: trockener Strand und Wiese direkt am Fluss, nicht
     * auf Grundstücken, am Bahnhof, an Rampen oder auf dem Platz. Ob dort gerade etwas steht, prüft
     * der Aufrufer in der Welt.
     */
    public static List<Punkt> stellen(StadtLayout l) {
        List<Punkt> out = new ArrayList<>();
        for (int z = StadtLayout.NORD + 1; z < StadtLayout.GRENZE; z++) {
            for (int x = -StadtLayout.HALB + 1; x < StadtLayout.HALB; x++) {
                Feld f = l.feld(x, z);
                boolean passt = switch (f) {
                    case SAND -> l.hoehe(x, z) >= StadtLayout.WASSER && l.wasser(x, z) == 0;
                    case GRAS -> l.hoehe(x, z) == StadtLayout.BODEN && amFluss(l, x, z);
                    default -> false;
                };
                if (!passt || !l.stuecke(x, z).isEmpty() || l.reserviert(x, z)) continue;
                if (Bauplatz.lage(l, x, z, false) != Bauplatz.Grund.OK) continue;
                out.add(new Punkt(x, z));
            }
        }
        return out;
    }

    static boolean amFluss(StadtLayout l, int x, int z) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (StadtLayout.imBereich(x + d[0], z + d[1]) && l.feld(x + d[0], z + d[1]) == Feld.FLUSS) return true;
        }
        return false;
    }

    /**
     * Was heute angespült wird: gleich für alle, die an dem Tag in die Stadt kommen. Insgesamt liegen
     * höchstens {@code hoechstens} Stücke herum.
     *
     * @param frei ob an der Stelle (x, z) gerade Platz ist (in der Welt geprüft)
     */
    public static List<Treibgut> anspuelen(List<Punkt> stellen, long seed, LocalDate tag, List<Treibgut> liegend,
                                           int hoechstens, BiPredicate<Integer, Integer> frei) {
        SplittableRandom r = new SplittableRandom(seed * 31 + tag.toEpochDay() * 0x2545F4914F6CDD1DL);
        int anzahl = Math.min(1 + r.nextInt(3), hoechstens - liegend.size());
        List<Treibgut> neu = new ArrayList<>();
        if (stellen.isEmpty()) return neu;
        for (int versuch = 0; versuch < 60 && neu.size() < anzahl; versuch++) {
            Punkt p = stellen.get(r.nextInt(stellen.size()));
            String sorte = SORTEN.get(r.nextInt(SORTEN.size()));
            if (zuNah(p, liegend) || zuNah(p, neu) || !frei.test(p.x(), p.z())) continue;
            neu.add(new Treibgut(p.x(), p.z(), sorte, tag));
        }
        return neu;
    }

    private static boolean zuNah(Punkt p, List<Treibgut> liste) {
        for (Treibgut t : liste) {
            if (Math.abs(t.x() - p.x()) < ABSTAND && Math.abs(t.z() - p.z()) < ABSTAND) return true;
        }
        return false;
    }

    public Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", x);
        m.put("z", z);
        m.put("item", item);
        m.put("tag", tag.toString());
        return m;
    }

    /** Aus staedte.yml; null bei kaputtem Eintrag. */
    public static Treibgut ausMap(Map<?, ?> m) {
        if (!(m.get("x") instanceof Number x) || !(m.get("z") instanceof Number z) || !(m.get("item") instanceof String item)) {
            return null;
        }
        try {
            return new Treibgut(x.intValue(), z.intValue(), item, LocalDate.parse(String.valueOf(m.get("tag"))));
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
