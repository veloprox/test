package dev.pfotenhain.schatz;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.StadtLayout.Punkt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Predicate;

/**
 * Zaras Schatzkarten, reine Logik ohne Server: wohin das Kreuz kommt, was die Karte in der Hand
 * verrät (kalt … warm … heiß), wie Stadt und Kartenbild zueinander liegen und was in der Truhe ist.
 *
 * <p>Die Karte zeigt die eigene Stadt von oben: 176 × 176 Blöcke um die Stadtmitte auf 128 × 128
 * Pixeln, Norden oben. Koordinaten sind wie im {@link dev.pfotenhain.stadt.StadtLayout} relativ zur
 * Stadtmitte.</p>
 */
public final class Schatz {

    /** Preis einer Karte in Eicheln. */
    public static final int PREIS = 1000;
    /** So viele Karten mit ungehobenem Schatz darf man gleichzeitig haben. */
    public static final int OFFEN_HOECHSTENS = 3;
    /** Nach so vielen Truhen ohne Möbel kommt sicher ein Fernweh-Stück (solange eins fehlt). */
    public static final int OHNE_MOEBEL_HOECHSTENS = 2;
    /** So weit (in x und z) neben dem Kreuz darf man graben und trifft trotzdem. */
    public static final int TREFFER = 1;
    /** Eicheln im Beutel: von … bis, in Schritten von 50. */
    public static final int EICHELN_VON = 800;
    public static final int EICHELN_BIS = 2000;
    /** Die Karte zeigt die Stadt von -SICHT bis SICHT, in x und in z. */
    public static final int SICHT = 88;
    /** Kantenlänge des Kartenbilds in Pixeln. */
    public static final int PIXEL = 128;

    private Schatz() {
    }

    // ---- Das Kreuz --------------------------------------------------------------------------------

    /**
     * Wählt die Stelle für das Kreuz, gleich verteilt über die Kandidaten, die gut auf der Karte zu
     * sehen sind ({@link #sichtbar}), fest für einen Startwert.
     */
    public static Optional<Punkt> stelle(List<Punkt> kandidaten, long seed) {
        List<Punkt> gut = kandidaten.stream().filter(Schatz::sichtbar).toList();
        if (gut.isEmpty()) gut = kandidaten;
        if (gut.isEmpty()) return Optional.empty();
        return Optional.of(gut.get(new SplittableRandom(seed).nextInt(gut.size())));
    }

    /** Liegt das Kreuz gut sichtbar: nicht am Rand, nicht unter dem Namensband, nicht auf der Windrose? */
    public static boolean sichtbar(Punkt p) {
        double x = pixel(p.x() + 0.5);
        double z = pixel(p.z() + 0.5);
        if (x < 11 || x > PIXEL - 12 || z < 11 || z > PIXEL - 22) return false;
        return !(x > PIXEL - 30 && z < 28);
    }

    /**
     * Eine neue Stelle in der Nähe, wenn auf dem Kreuz inzwischen etwas gebaut ist: die nächste
     * Kandidatin, die {@code frei} ist, höchstens {@code radius} Blöcke entfernt.
     */
    public static Optional<Punkt> ausweichen(List<Punkt> kandidaten, Punkt alt, double radius, Predicate<Punkt> frei) {
        List<Punkt> nah = new ArrayList<>();
        for (Punkt p : kandidaten) {
            if (!p.equals(alt) && p.abstand(alt.x(), alt.z()) <= radius) nah.add(p);
        }
        nah.sort((a, b) -> Double.compare(a.abstand(alt.x(), alt.z()), b.abstand(alt.x(), alt.z())));
        for (Punkt p : nah) {
            if (frei.test(p)) return Optional.of(p);
        }
        return Optional.empty();
    }

    /** Trifft ein Spatenstich bei (x, z) das Kreuz bei (kx, kz)? */
    public static boolean trifft(int x, int z, int kx, int kz) {
        return Math.abs(x - kx) <= TREFFER && Math.abs(z - kz) <= TREFFER;
    }

    // ---- kalt … warm … heiß -----------------------------------------------------------------------

    /** Was die Karte in der Hand verrät, je nach Abstand zum Kreuz (in Blöcken, waagerecht). */
    public enum Temperatur {
        EISKALT(T.k("Eiskalt"), 0x7FB8E8), KALT(T.k("Kalt"), 0x8FC6E0), KUEHL(T.k("Kühl"), 0xA8D5C8),
        LAUWARM(T.k("Lauwarm"), 0xE8D58A), WARM(T.k("Warm"), 0xF0B060), HEISS(T.k("Heiß!"), 0xF08A4A),
        GANZ_HEISS(T.k("Ganz heiß!"), 0xEE6A3A), GLUEHEND(T.k("Glühend heiß! Hier mit der Schaufel graben!"), 0xFF5A32);

        private final String text;
        private final int farbe;

        Temperatur(String text, int farbe) {
            this.text = text;
            this.farbe = farbe;
        }

        public String text() {
            return T.t(text);
        }

        public int farbe() {
            return farbe;
        }
    }

    /** Obergrenzen der Stufen in Blöcken: bis 1,5 glühend, bis 3 ganz heiß, bis 6 heiß … */
    static final double[] GRENZEN = {1.5, 3, 6, 12, 20, 32, 48};

    public static Temperatur temperatur(double abstand) {
        Temperatur[] t = Temperatur.values();
        for (int i = 0; i < GRENZEN.length; i++) {
            if (abstand <= GRENZEN[i]) return t[t.length - 1 - i];
        }
        return Temperatur.EISKALT;
    }

    public enum Tendenz { GLEICH, WAERMER, KAELTER }

    /** Kommt man näher oder entfernt man sich (mit etwas Spielraum gegen Zappeln)? */
    public static Tendenz tendenz(double vorher, double jetzt) {
        if (jetzt < vorher - 0.75) return Tendenz.WAERMER;
        if (jetzt > vorher + 0.75) return Tendenz.KAELTER;
        return Tendenz.GLEICH;
    }

    /** Die Zeile über der Schnellleiste: "Lauwarm · es wird wärmer". */
    public static String anzeige(Temperatur t, Tendenz d) {
        if (t == Temperatur.GLUEHEND || d == Tendenz.GLEICH) return t.text();
        String basis = t.text().endsWith("!") ? t.text().substring(0, t.text().length() - 1) : t.text();
        return basis + (d == Tendenz.WAERMER ? T.t(" · es wird wärmer") : T.t(" · es wird kälter"));
    }

    // ---- Stadt ↔ Kartenbild -----------------------------------------------------------------------

    /** Blockkoordinate (relativ zur Stadtmitte) → Pixelkoordinate im Bild (0 bis 128). */
    public static double pixel(double block) {
        return (block + SICHT) * PIXEL / (2.0 * SICHT);
    }

    /** Pixel → Block, der in der Mitte dieses Pixels liegt. */
    public static int block(int pixel) {
        return (int) Math.floor(-SICHT + (pixel + 0.5) * 2.0 * SICHT / PIXEL);
    }

    /**
     * Koordinate einer Markierung auf der Karte, wie Minecraft sie rechnet: {@code rel} in Pixeln ab
     * der Bildmitte (−64 bis 64), Ergebnis −128 bis 127.
     */
    public static byte marke(double rel) {
        if (rel <= -63) return -128;
        if (rel >= 63) return 127;
        return (byte) (int) (rel * 2.0 + 0.5);
    }

    /** Liegt die Pixelkoordinate (ab Bildmitte) noch auf der Karte? */
    public static boolean aufKarte(double relX, double relZ) {
        return Math.abs(relX) < 63 && Math.abs(relZ) < 63;
    }

    /** Blickrichtung des Pfeils (0 bis 15) aus dem Gierwinkel, wie bei Minecraft-Karten. */
    public static byte richtung(float yaw) {
        double d = yaw < 0 ? yaw - 8.0 : yaw + 8.0;
        return (byte) (((int) (d * 16.0 / 360.0)) & 15);
    }

    // ---- Die Truhe --------------------------------------------------------------------------------

    public enum Art { MOEBEL, EICHELN, KURIOS }

    /** Was in der Truhe liegt: ein Möbel oder Fundstück ({@code id}) oder Eicheln. */
    public record Beute(Art art, String id, int eicheln) {

        /** "moebel:kofferstapel", "kurios:papierkrone", "eicheln:1250" (so steht es in der Datei). */
        public String kurz() {
            return switch (art) {
                case MOEBEL -> "moebel:" + id;
                case KURIOS -> "kurios:" + id;
                case EICHELN -> "eicheln:" + eicheln;
            };
        }
    }

    /**
     * Was in der Truhe liegt. Fehlen noch Fernweh-Möbel, ist es meist eins davon (45 %), sonst
     * Eicheln (30 %) oder ein Fundstück (25 %). Nach {@link #OHNE_MOEBEL_HOECHSTENS} Truhen ohne Möbel
     * kommt sicher eins. Hat man alle, gibt es selten noch ein Möbel doppelt (15 %, zum Verschenken),
     * sonst Eicheln (40 %) oder ein Fundstück (45 %).
     *
     * @param fernweh    alle Möbel des Sets „Fernweh“
     * @param hatSchon   welche man schon hatte (Möbelkatalog)
     * @param kurios     alle Fundstücke
     * @param ohneMoebel wie viele Truhen in Folge kein Möbel hatten
     */
    public static Beute beute(long seed, List<String> fernweh, Predicate<String> hatSchon, List<String> kurios,
                              int ohneMoebel) {
        SplittableRandom r = new SplittableRandom(seed);
        List<String> fehlt = fernweh.stream().filter(hatSchon.negate()).toList();
        int wurf = r.nextInt(100);
        Art art;
        if (!fehlt.isEmpty()) {
            art = ohneMoebel >= OHNE_MOEBEL_HOECHSTENS || wurf < 45 ? Art.MOEBEL : wurf < 75 ? Art.EICHELN : Art.KURIOS;
        } else {
            art = wurf < 15 ? Art.MOEBEL : wurf < 55 ? Art.EICHELN : Art.KURIOS;
        }
        if (art == Art.MOEBEL && fernweh.isEmpty()) art = Art.EICHELN;
        if (art == Art.KURIOS && kurios.isEmpty()) art = Art.EICHELN;
        return switch (art) {
            case MOEBEL -> {
                List<String> aus = fehlt.isEmpty() ? fernweh : fehlt;
                yield new Beute(Art.MOEBEL, aus.get(r.nextInt(aus.size())), 0);
            }
            case KURIOS -> new Beute(Art.KURIOS, kurios.get(r.nextInt(kurios.size())), 0);
            case EICHELN -> new Beute(Art.EICHELN, "", EICHELN_VON + 50 * r.nextInt((EICHELN_BIS - EICHELN_VON) / 50 + 1));
        };
    }

    /** Liest {@link Beute#kurz()} zurück (leer bei Unbekanntem). */
    public static Optional<Beute> beute(String kurz) {
        if (kurz == null) return Optional.empty();
        String[] t = kurz.split(":", 2);
        if (t.length != 2 || t[1].isBlank()) return Optional.empty();
        try {
            return switch (t[0]) {
                case "moebel" -> Optional.of(new Beute(Art.MOEBEL, t[1], 0));
                case "kurios" -> Optional.of(new Beute(Art.KURIOS, t[1], 0));
                case "eicheln" -> Optional.of(new Beute(Art.EICHELN, "", Integer.parseInt(t[1])));
                default -> Optional.empty();
            };
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** Startwerte mischen (SplitMix64), damit nahe Zahlen ganz verschiedene Würfe ergeben. */
    public static long mischen(long... teile) {
        long h = 0x5A617261L;
        for (long t : teile) {
            h += 0x9E3779B97F4A7C15L + t;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
        }
        return h;
    }
}
