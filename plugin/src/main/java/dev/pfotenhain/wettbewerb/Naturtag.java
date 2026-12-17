package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.natur.Verfuegbarkeit;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Die Naturtage der Lindengasse: an einem festen Wochentag (Serverzeit, ein Spieltag von 5 Uhr bis 5 Uhr
 * am nächsten Morgen) ein Wettbewerb für alle, im Wechsel Angeltag und Krabbeltag. Es zählt alles, was
 * man an diesem Tag fängt, ganz ohne Anmeldung und ohne Stoppuhr:
 * <ul>
 *   <li><b>Angeltag:</b> Jeder Fisch bringt Punkte für seine Größe (50 bis 100, je nachdem, wo er zwischen
 *       dem kleinsten und dem größten Maß seiner Art liegt) mal Seltenheit (1 bis knapp 2). Gewertet
 *       werden die drei besten verschiedenen Arten, je mit dem besten Fang.</li>
 *   <li><b>Krabbeltag:</b> Jede verschiedene Art bringt einmal 10 Punkte mal Seltenheit. Vielfalt gewinnt,
 *       nicht Masse.</li>
 * </ul>
 * Sind in einem Monat zu wenige Insekten unterwegs (im Winter), wird auch am Krabbeltag geangelt. Bei
 * Gleichstand liegt vorn, wer die Punkte zuerst hatte. Reine Rechnungen, ohne Server.
 */
public final class Naturtag {

    /** Welcher Naturtag. */
    public enum Art {
        ANGELN(T.k("Angeltag"), Kreatur.Art.FISCH, "fishing"),
        KRABBELN(T.k("Krabbeltag"), Kreatur.Art.INSEKT, "bugs");

        private final String anzeige;
        private final Kreatur.Art fang;
        private final String englisch;

        Art(String anzeige, Kreatur.Art fang, String englisch) {
            this.anzeige = anzeige;
            this.fang = fang;
            this.englisch = englisch;
        }

        /** "Angeltag" oder "Krabbeltag" in der Sprache des Servers. */
        public String anzeige() {
            return T.t(anzeige);
        }

        /** Was an diesem Tag zählt: Fische oder Insekten. */
        public Kreatur.Art fang() {
            return fang;
        }

        /** "angeln" oder "krabbeln" (für Dateien, Befehle und Dialoge). */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Die Art zu "angeln"/"krabbeln" (auch "fishing"/"bugs"), null, wenn es keine solche gibt. */
        public static Art von(String id) {
            String s = id == null ? "" : id.trim();
            for (Art a : values()) {
                if (a.id().equalsIgnoreCase(s) || a.englisch.equalsIgnoreCase(s)) return a;
            }
            return null;
        }

        /** Das Wort im Befehl: "angeln"/"krabbeln", auf Englisch "fishing"/"bugs" ({@link #von} kennt beide). */
        public String wort() {
            return Sprache.englisch() ? englisch : id();
        }
    }

    /**
     * Weniger verschiedene Insekten im Monat (so ist es im Winter, Dezember bis Februar): Dann wird auch am
     * Krabbeltag geangelt.
     */
    public static final int MIN_INSEKTEN = 6;
    /** Am Angeltag zählen die besten so vielen verschiedenen Arten. */
    public static final int BESTE_FISCHE = 3;
    /** Ab dieser Seltenheit (Gewicht beim Auswürfeln) zählt eine Art als ganz gewöhnlich (Faktor 1). */
    static final int GEWOEHNLICH = 60;

    private Naturtag() {
    }

    // ---- Termine ----------------------------------------------------------------------------------

    /** Der nächste Naturtag ab diesem Spieltag (heute eingeschlossen). */
    public static LocalDate naechster(LocalDate ab, DayOfWeek wochentag) {
        return ab.with(TemporalAdjusters.nextOrSame(wochentag));
    }

    /**
     * Was an diesem Naturtag gefangen wird: Woche für Woche im Wechsel, aber nur dann Insekten, wenn
     * genug verschiedene unterwegs sind.
     *
     * @param sued Südhalbkugel (zeit.suedhalbkugel): Dort ist im Juli Winter
     */
    public static Art art(LocalDate tag, Collection<Kreatur> alle, boolean sued) {
        boolean krabbeln = Math.floorMod(Math.floorDiv(tag.toEpochDay(), 7), 2) == 1;
        if (krabbeln && insektenImMonat(alle, tag.getMonthValue(), sued) < MIN_INSEKTEN) return Art.ANGELN;
        return krabbeln ? Art.KRABBELN : Art.ANGELN;
    }

    /** Wie viele verschiedene Insekten in Pfotenhain in diesem Monat unterwegs sind (ohne die Wolkeninsel). */
    static int insektenImMonat(Collection<Kreatur> alle, int monat, boolean sued) {
        int n = 0;
        for (Kreatur k : alle) {
            if (k.art() == Kreatur.Art.INSEKT && !k.insel() && Verfuegbarkeit.imMonat(k, monat, sued)) n++;
        }
        return n;
    }

    // ---- Punkte -----------------------------------------------------------------------------------

    /** Faktor für die Seltenheit: 1 für gewöhnliche Arten, knapp 2 für die allerseltensten. */
    static double seltenheit(Kreatur k) {
        return 1.0 + (GEWOEHNLICH - Math.max(1, Math.min(k.seltenheit(), GEWOEHNLICH))) / (double) GEWOEHNLICH;
    }

    /** Punkte für einen Fisch: Größe (50 bis 100) mal Seltenheit. */
    public static int fischPunkte(Kreatur k, int cm) {
        double groesse;
        if (k.maxCm() <= k.minCm()) {
            groesse = 75;
        } else {
            double anteil = (cm - k.minCm()) / (double) (k.maxCm() - k.minCm());
            groesse = 50 + 50 * Math.max(0, Math.min(1, anteil));
        }
        return (int) Math.round(groesse * seltenheit(k));
    }

    /** Punkte für eine Insektenart: 10 mal Seltenheit. */
    public static int insektPunkte(Kreatur k) {
        return (int) Math.round(10 * seltenheit(k));
    }

    /** Punkte für diesen Fang an diesem Naturtag (0: zählt heute nicht). */
    public static int punkte(Art art, Kreatur k, int cm) {
        if (k.art() != art.fang()) return 0;
        return art == Art.ANGELN ? fischPunkte(k, cm) : insektPunkte(k);
    }

    /** Die Wertung aus den besten Punkten je Art: die drei besten Fische bzw. alle Insektenarten. */
    public static int wertung(Art art, Map<String, Integer> besteJeArt) {
        if (art == Art.KRABBELN) return besteJeArt.values().stream().mapToInt(Integer::intValue).sum();
        return besteJeArt.values().stream().sorted(Comparator.reverseOrder()).limit(BESTE_FISCHE)
                .mapToInt(Integer::intValue).sum();
    }

    // ---- Teilnahme und Rangliste ------------------------------------------------------------------

    /** Was eine Gründer:in an einem Naturtag gefangen hat. */
    public static final class Teilnahme {
        /** Der Name, wie er auf der Tafel steht. */
        public String name;
        /** Je Art die besten Punkte des Tages. */
        public final Map<String, Integer> arten = new LinkedHashMap<>();
        /** Je Art die Größe des besten Fangs in cm (nur Fische). */
        public final Map<String, Integer> cm = new LinkedHashMap<>();
        public int punkte;
        /** Seit wann (Millisekunden) die Wertung so hoch ist: Bei Gleichstand liegt vorn, wer früher dran war. */
        public long seit;

        public Teilnahme(String name) {
            this.name = name;
        }

        /**
         * Trägt einen Fang ein.
         *
         * @return true, wenn die Wertung dadurch gestiegen ist
         */
        public boolean fang(Art art, Kreatur k, int cm, long jetzt) {
            int p = punkte(art, k, cm);
            if (p <= 0) return false;
            Integer alt = arten.get(k.id());
            if (alt != null && alt >= p) return false;
            arten.put(k.id(), p);
            if (art == Art.ANGELN) this.cm.put(k.id(), cm);
            int neu = wertung(art, arten);
            if (neu <= punkte) return false;
            punkte = neu;
            seit = jetzt;
            return true;
        }

        /** Die Art mit den meisten Punkten (null: noch nichts gefangen). */
        public String bester() {
            String id = null;
            int best = -1;
            for (Map.Entry<String, Integer> e : arten.entrySet()) {
                if (e.getValue() > best) {
                    best = e.getValue();
                    id = e.getKey();
                }
            }
            return id;
        }
    }

    /** Ein Platz auf der Rangliste. */
    public record Platz(UUID spieler, String name, int punkte, long seit) {
    }

    /** Alle mit Punkten, die Besten zuerst; bei Gleichstand, wer die Punkte zuerst hatte. */
    public static List<Platz> rangliste(Map<UUID, Teilnahme> alle) {
        List<Platz> out = new ArrayList<>();
        alle.forEach((id, t) -> {
            if (t.punkte > 0) out.add(new Platz(id, t.name, t.punkte, t.seit));
        });
        out.sort(Comparator.comparingInt(Platz::punkte).reversed().thenComparingLong(Platz::seit)
                .thenComparing(Platz::name));
        return out;
    }

    /** Der Platz (ab 1) dieser Gründer:in, 0 ohne Punkte. */
    public static int platz(List<Platz> liste, UUID spieler) {
        for (int i = 0; i < liste.size(); i++) {
            if (liste.get(i).spieler().equals(spieler)) return i + 1;
        }
        return 0;
    }
}
