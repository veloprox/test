package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Miras täglicher Stadtbericht: Bäume, Blumen, Ordnung (Treibgut, das seit gestern liegt) und
 * fertige Bauwerke. Jede Kategorie bekommt 0 bis 5 Punkte, zusammen ergibt das 1 bis 5 Pfoten.
 * Eine frisch gegründete Stadt (gut 180 Bäume, gut 120 Blumen, nichts gebaut) hat 3 Pfoten.
 *
 * @param tag      Spieltag des Berichts
 * @param treibgut wie viel Treibgut schon seit einem früheren Tag liegt
 */
public record Stadtbericht(LocalDate tag, int baeume, int blumen, int treibgut, int bauwerke) {

    public static final int MAX_PFOTEN = 5;
    public static final int MAX_PUNKTE = 5;

    public enum Kategorie {
        BAEUME("baeume", T.k("Bäume")),
        BLUMEN("blumen", T.k("Blumen")),
        ORDNUNG("ordnung", T.k("Ordnung")),
        BAUWERKE("bauwerke", T.k("Bauwerke"));

        private final String id;
        private final String anzeige;

        Kategorie(String id, String anzeige) {
            this.id = id;
            this.anzeige = anzeige;
        }

        public String id() {
            return id;
        }

        public String anzeige() {
            return T.t(anzeige);
        }
    }

    /** Ab so vielen Bäumen, Blumen, Bauwerken gibt es 0, 1, 2 … 5 Punkte. */
    static final int[] BAEUME_AB = {0, 40, 70, 100, 130, 160};
    static final int[] BLUMEN_AB = {0, 60, 120, 180, 240, 300};
    static final int[] BAUWERKE_AB = {0, 1, 2, 4, 6, 9};
    /** Punkte für Ordnung bei 0, 1, 2 … liegen gebliebenen Stücken Treibgut. */
    static final int[] ORDNUNG = {5, 4, 3, 2, 1, 1};
    /** Ab so vielen Punkten (von 20) gibt es 2, 3, 4, 5 Pfoten. */
    static final int[] PFOTEN_AB = {5, 9, 13, 17};

    public int punkte(Kategorie k) {
        return switch (k) {
            case BAEUME -> stufe(baeume, BAEUME_AB);
            case BLUMEN -> stufe(blumen, BLUMEN_AB);
            case ORDNUNG -> treibgut < ORDNUNG.length ? ORDNUNG[Math.max(0, treibgut)] : 0;
            case BAUWERKE -> stufe(bauwerke, BAUWERKE_AB);
        };
    }

    public int summe() {
        int s = 0;
        for (Kategorie k : Kategorie.values()) s += punkte(k);
        return s;
    }

    /** 1 bis 5 Pfoten. */
    public int pfoten() {
        int s = summe();
        int p = 1;
        for (int ab : PFOTEN_AB) {
            if (s >= ab) p++;
        }
        return p;
    }

    /** Wo es am meisten zu tun gibt (bei Gleichstand in der Reihenfolge Bauwerke, Blumen, Ordnung, Bäume). */
    public Kategorie schwaechste() {
        Kategorie beste = Kategorie.BAUWERKE;
        for (Kategorie k : new Kategorie[]{Kategorie.BLUMEN, Kategorie.ORDNUNG, Kategorie.BAEUME}) {
            if (punkte(k) < punkte(beste)) beste = k;
        }
        return beste;
    }

    /** Wie viel bis zum nächsten Punkt fehlt (0, wenn die Kategorie voll ist oder es nicht ums Zählen geht). */
    public int bisNaechsterPunkt(Kategorie k) {
        int[] ab = switch (k) {
            case BAEUME -> BAEUME_AB;
            case BLUMEN -> BLUMEN_AB;
            case BAUWERKE -> BAUWERKE_AB;
            case ORDNUNG -> null;
        };
        if (ab == null) return 0;
        int wert = k == Kategorie.BAEUME ? baeume : k == Kategorie.BLUMEN ? blumen : bauwerke;
        int p = stufe(wert, ab);
        return p >= MAX_PUNKTE ? 0 : ab[p + 1] - wert;
    }

    /** "✿✿✿··" als Pfoten-Anzeige für Menüs und Schilder. */
    public static String pfotenText(int pfoten) {
        return "✿".repeat(Math.max(0, pfoten)) + "·".repeat(Math.max(0, MAX_PFOTEN - pfoten));
    }

    private static int stufe(int wert, int[] ab) {
        int p = 0;
        for (int i = 1; i < ab.length; i++) {
            if (wert >= ab[i]) p = i;
        }
        return p;
    }

    public Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tag", tag.toString());
        m.put("baeume", baeume);
        m.put("blumen", blumen);
        m.put("treibgut", treibgut);
        m.put("bauwerke", bauwerke);
        return m;
    }

    /** Aus staedte.yml; null, wenn der Eintrag fehlt oder kaputt ist. */
    public static Stadtbericht ausMap(Map<?, ?> m) {
        if (m == null || m.get("tag") == null) return null;
        try {
            return new Stadtbericht(LocalDate.parse(m.get("tag").toString()), zahl(m.get("baeume")), zahl(m.get("blumen")),
                    zahl(m.get("treibgut")), zahl(m.get("bauwerke")));
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    private static int zahl(Object o) {
        return o instanceof Number n ? Math.max(0, n.intValue()) : 0;
    }
}
