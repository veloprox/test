package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.item.Genus;
import dev.pfotenhain.stadt.Bauplan;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Ein Bauwerk aus {@code projekte.yml}: Name, Preis, wo es stehen darf, ab welcher Stadtnote es
 * angeboten wird und der Bauplan (vorne = Süden, unterste Schicht = Bodenhöhe).
 *
 * @param symbol Minecraft-Material fürs Menü
 * @param vorne  true: Man klickt auf das vordere Ende (Brücken); sonst auf die Mitte
 */
public record Projekt(String id, String name, Genus genus, long preis, Platz platz, int note, String symbol,
                      String text, Bauplan plan, boolean vorne) {

    /** Wo ein Bauwerk stehen darf. */
    public enum Platz {
        /** Auf Wiese, Platz oder Strand, eben und frei. */
        LAND("land", T.k("auf ebenem Boden")),
        /** Nur am Strand (Sand am Meer). */
        STRAND("strand", T.k("am Strand")),
        /** Über den Fluss: beide Enden an Land, dazwischen Wasser. */
        BRUECKE("bruecke", T.k("über dem Fluss"));

        private final String id;
        private final String anzeige;

        Platz(String id, String anzeige) {
            this.id = id;
            this.anzeige = anzeige;
        }

        public String id() {
            return id;
        }

        public String anzeige() {
            return T.t(anzeige);
        }

        public static Optional<Platz> von(String s) {
            if (s == null) return Optional.of(LAND);
            String t = s.trim().toLowerCase(Locale.ROOT);
            for (Platz p : values()) {
                if (p.id.equals(t)) return Optional.of(p);
            }
            return Optional.empty();
        }
    }

    /** "einen Ziehbrunnen" (Akkusativ: "ein Bauschild für einen Ziehbrunnen") */
    public String mitArtikelAkk() {
        return genus.einen(name);
    }

    /** "der Ziehbrunnen" */
    public String bestimmt() {
        return genus.der(name);
    }

    /** "den Ziehbrunnen" (Akkusativ: "Für den Ziehbrunnen fehlen …") */
    public String bestimmtAkk() {
        return genus.den(name);
    }

    /** Gehören Schilder zum Bauwerk (Stiftertafel, Wegweiser)? */
    public boolean hatSchilder() {
        for (int[] c : plan.zellen()) {
            char z = plan.zeichen(c);
            if (z != '.' && plan.block(z, Map.of()).contains("_sign")) return true;
        }
        return false;
    }

    /** Wo man klickt, als Stelle im ungedrehten Plan: Mitte oder Mitte des vorderen Endes. */
    public int[] anker() {
        return new int[]{plan.breite() / 2, vorne ? plan.tiefe() - 1 : plan.tiefe() / 2};
    }
}
