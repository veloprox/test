package dev.pfotenhain.natur;

import dev.pfotenhain.item.Genus;

import java.util.List;
import java.util.Locale;

/**
 * Ein Fisch oder Insekt aus kreaturen.yml.
 *
 * @param monate     Bitmaske der Monate auf der Nordhalbkugel (Bit 1 = Januar … Bit 12 = Dezember)
 * @param zeiten     Zeitfenster [von, bis) in Stunden, über Mitternacht erlaubt; leer = ganztags
 * @param seltenheit Gewicht beim Auswürfeln (größer = häufiger)
 * @param fliegt     Insekt flattert herum (sonst sitzt es still)
 * @param insel      lebt nur auf der Wolkeninsel (und nur dort): in der Lagune ({@link Ort#MEER}), im
 *                   Quellteich ({@link Ort#TEICH}) oder an Land
 */
public record Kreatur(String id, String name, Genus genus, Art art, Ort ort, int monate, List<int[]> zeiten,
                      Wetter wetter, int minCm, int maxCm, int preis, int seltenheit, String satz, boolean fliegt,
                      boolean insel) {

    /** Ohne Angabe lebt eine Kreatur in Pfotenhain, nicht auf der Wolkeninsel. */
    public Kreatur(String id, String name, Genus genus, Art art, Ort ort, int monate, List<int[]> zeiten,
                   Wetter wetter, int minCm, int maxCm, int preis, int seltenheit, String satz, boolean fliegt) {
        this(id, name, genus, art, ort, monate, zeiten, wetter, minCm, maxCm, preis, seltenheit, satz, fliegt, false);
    }

    public enum Art {
        FISCH, INSEKT
    }

    public enum Ort {
        FLUSS("Fluss", Art.FISCH), TEICH("Teich", Art.FISCH), MEER("Meer", Art.FISCH),
        BLUMEN("an Blumen", Art.INSEKT), BAUM("an Bäumen", Art.INSEKT), BODEN("am Boden", Art.INSEKT),
        WASSER("am Wasser", Art.INSEKT), LUFT("in der Luft", Art.INSEKT), LICHT("an Laternen", Art.INSEKT);

        private final String anzeige;
        private final Art art;

        Ort(String anzeige, Art art) {
            this.anzeige = anzeige;
            this.art = art;
        }

        public String anzeige() {
            return anzeige;
        }

        public Art art() {
            return art;
        }

        public static Ort of(String s) {
            return valueOf(s.trim().toUpperCase(Locale.ROOT));
        }

        /** Insekten an diesem Ort fliegen normalerweise. */
        public boolean fliegend() {
            return this == BLUMEN || this == LUFT || this == WASSER || this == LICHT;
        }
    }

    public enum Wetter {
        ALLE, REGEN, TROCKEN;

        public static Wetter of(String s) {
            return s == null ? ALLE : valueOf(s.trim().toUpperCase(Locale.ROOT));
        }
    }

    public boolean ganztags() {
        return zeiten.isEmpty();
    }

    /** Wo man sie findet, für Sammelbuch und Museum: "Meer" oder "Wolkeninsel, Lagune". */
    public String ortText() {
        if (!insel) return ort.anzeige();
        return "Wolkeninsel, " + switch (ort) {
            case MEER -> "Lagune";
            case TEICH -> "Quellteich";
            case FLUSS -> "Bach";
            default -> ort.anzeige();
        };
    }

    /** "einen Hecht" */
    public String mitArtikelAkk() {
        return genus.einen() + " " + name;
    }
}
