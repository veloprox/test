package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.moebel.Moebel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Wie das Haus einem Nachbarn gefällt, der zu Besuch kommt. Jedes Zimmer bekommt in fünf Kategorien
 * 0 bis 5 Punkte: Menge (wie voll es ist, gemessen an seiner Größe), Vielfalt (verschiedene Möbel),
 * Stil (Möbel aus demselben Set, umgestaltete Wände, Böden und Decken), Licht (Lampen, Laternen,
 * Kerzen) und Pflanzen. Der Schnitt aller Zimmer ergibt 1 bis 5 Pfoten, wie bei Miras Stadtbericht;
 * leere Zimmer zählen mit. Steht das Lieblingsmöbel des Nachbarn im Haus oder viel aus einem seiner
 * Lieblingssets in einem Zimmer, gibt es eine Pfote dazu.
 *
 * <p>Reine Rechnung ohne Server: Was in den Zimmern steht, sammelt {@link Hausrundgang}.
 */
public final class Hausbewertung {

    public enum Kategorie { MENGE, VIELFALT, STIL, LICHT, PFLANZEN }

    public static final int MAX_PUNKTE = 5;
    public static final int MAX_PFOTEN = 5;
    /** Ab so vielen Punkten im Schnitt der Zimmer (von 25) gibt es 2, 3, 4, 5 Pfoten. */
    static final int[] PFOTEN_AB = {5, 10, 15, 20};
    /** Möbel pro zehn Felder Boden für 2, 3, 4, 5 Punkte Menge (1 Punkt gibt es für das erste Stück). */
    static final double[] DICHTE_AB = {0.6, 1.0, 1.5, 2.0};
    /** Größere Zimmer müssen nicht voller sein als eines mit 9 × 9 Feldern. */
    static final int FLAECHE_HOECHSTENS = 81;
    /** Verschiedene Möbel für 1 bis 5 Punkte Vielfalt. */
    static final int[] VIELFALT_AB = {1, 3, 5, 7, 9};
    /** Stücke aus demselben Set für 1 bis 4 Punkte Stil (5: das ganze Set steht im Zimmer). */
    static final int[] STIL_AB = {2, 3, 4, 5};
    /** Lampen oder Pflanzen für 3, 4, 5 Punkte. */
    static final int[] ZAHL_AB = {1, 2, 3};
    /** So viele Stücke eines Lieblingssets in einem Zimmer freuen einen Nachbarn besonders. */
    public static final int LIEBLINGSSET_AB = 3;
    /** Alles aus diesem Set zählt als Pflanze … */
    public static final String PFLANZEN_SET = "gruenzeug";
    /** … und diese Möbel auch. */
    public static final Set<String> PFLANZEN = Set.of("bluetenvase", "topfpalme");
    /** In dieser Reihenfolge sucht der Nachbar, was ihm am besten gefällt … */
    private static final List<Kategorie> LOB = List.of(Kategorie.STIL, Kategorie.LICHT, Kategorie.PFLANZEN,
            Kategorie.VIELFALT, Kategorie.MENGE);
    /** … und was noch fehlt. */
    private static final List<Kategorie> TIPP = List.of(Kategorie.LICHT, Kategorie.PFLANZEN, Kategorie.MENGE,
            Kategorie.VIELFALT, Kategorie.STIL);
    public static final String ALLES_DA = T.k("Ich wüsste nicht, was da noch fehlen sollte.");

    private Hausbewertung() {
    }

    /**
     * Was in einem Zimmer steht.
     *
     * @param flaeche   Felder Boden
     * @param moebel    die Möbel im Zimmer (Lieblingsmöbel der Nachbarn stehen nie im Haus)
     * @param pflanzen  Pflanzen aus Minecraft (Blumentöpfe, Blumen, Setzlinge …)
     * @param lichter   Lichtquellen aus Minecraft (Laternen, Kerzen, Lampen …)
     * @param gestaltet Tapete, Boden oder Decke sind umgestaltet
     */
    public record Zimmer(Raumplan.Raum raum, int flaeche, List<Moebel> moebel, int pflanzen, int lichter,
                         boolean gestaltet) {
        public Zimmer {
            moebel = List.copyOf(moebel);
        }
    }

    /** Ein Set mit Stil (nicht dabei: Grünzeug, Teppiche, Wand und Decke, die passen überall). */
    public record Stilset(String name, int groesse) {
    }

    /** Was einem Nachbarn besonders gefällt: sein Lieblingsmöbel (oder null) und seine Lieblingssets. */
    public record Geschmack(String lieblingsmoebel, List<String> lieblingssets) {
        public static final Geschmack KEINER = new Geschmack(null, List.of());

        public Geschmack {
            lieblingssets = lieblingssets == null ? List.of() : List.copyOf(lieblingssets);
        }
    }

    /**
     * Die Punkte eines Zimmers.
     *
     * @param set        das Set, aus dem hier am meisten steht (oder null)
     * @param imSet      so viele Stücke aus diesem Set
     * @param ganzesSet  jedes Stück dieses Sets steht im Zimmer
     * @param lampen     Lampen und andere Lichter zusammen
     * @param pflanzen   Pflanzen zusammen (Möbel und Minecraft)
     */
    public record Note(Zimmer zimmer, Map<Kategorie, Integer> punkte, String set, int imSet, boolean ganzesSet,
                       int lampen, int pflanzen) {
        public Note {
            punkte = Map.copyOf(punkte);
        }

        public int punkte(Kategorie k) {
            return punkte.getOrDefault(k, 0);
        }

        public int summe() {
            return punkte.values().stream().mapToInt(Integer::intValue).sum();
        }

        /** Gar nichts drin: keine Möbel, keine Pflanzen, keine Lichter. */
        public boolean leer() {
            return zimmer.moebel().isEmpty() && pflanzen == 0 && lampen == 0;
        }

        public Raumplan.Raum raum() {
            return zimmer.raum();
        }
    }

    /**
     * Das Urteil eines Nachbarn.
     *
     * @param pfoten          1 bis 5
     * @param geschmack       Lieblingsmöbel oder Lieblingsset gefunden (eine Pfote mehr)
     * @param lieblingsstueck das Lieblingsmöbel, wenn es im Haus steht, sonst null
     * @param lob             was am besten gefällt, im Akkusativ ("die vielen Pflanzen im Keller")
     * @param tipp            ein ganzer Satz, was noch fehlt
     */
    public record Ergebnis(List<Note> noten, int pfoten, boolean geschmack, Moebel lieblingsstueck, String lob,
                           String tipp) {
        public Ergebnis {
            noten = List.copyOf(noten);
        }

        /** Punkte im Schnitt der Zimmer (0 bis 25). */
        public double schnitt() {
            return noten.stream().mapToInt(Note::summe).average().orElse(0);
        }

        /** Wie es im Dialog weitergeht: "toll" (5 Pfoten), "gut" (3 bis 4) oder "wenig" (1 bis 2). */
        public String stufe() {
            return pfoten >= 5 ? "toll" : pfoten >= 3 ? "gut" : "wenig";
        }
    }

    // ---- Rechnen ------------------------------------------------------------------------------------

    public static Ergebnis bewerten(List<Zimmer> zimmer, Map<String, Stilset> sets, Geschmack g) {
        List<Note> noten = new ArrayList<>();
        for (Zimmer z : zimmer) noten.add(note(z, sets));
        double schnitt = noten.stream().mapToInt(Note::summe).average().orElse(0);
        int pfoten = 1;
        for (int ab : PFOTEN_AB) {
            if (schnitt >= ab - 1e-9) pfoten++;
        }
        Moebel liebling = null;
        Raumplan.Raum lieblingsRaum = null;
        if (g.lieblingsmoebel() != null) {
            for (Zimmer z : zimmer) {
                for (Moebel m : z.moebel()) {
                    if (liebling == null && m.id().equals(g.lieblingsmoebel())) {
                        liebling = m;
                        lieblingsRaum = z.raum();
                    }
                }
            }
        }
        boolean geschmack = liebling != null || zimmer.stream().anyMatch(z -> g.lieblingssets().stream()
                .anyMatch(set -> z.moebel().stream().filter(m -> set.equals(m.set())).count() >= LIEBLINGSSET_AB));
        if (geschmack) pfoten = Math.min(MAX_PFOTEN, pfoten + 1);
        String lob = liebling != null ? T.t("{0} {1}", liebling.genus().den(liebling.name()), lieblingsRaum.wo())
                : lob(noten, sets);
        return new Ergebnis(noten, pfoten, geschmack, liebling, lob, tipp(noten));
    }

    /** Die Punkte eines Zimmers. */
    static Note note(Zimmer z, Map<String, Stilset> sets) {
        Map<String, Integer> proSet = new HashMap<>();
        Map<String, Set<String>> verschiedenProSet = new HashMap<>();
        Set<String> verschieden = new HashSet<>();
        int lampen = z.lichter();
        int pflanzen = z.pflanzen();
        for (Moebel m : z.moebel()) {
            verschieden.add(m.id());
            if (m.lampe()) lampen++;
            if (pflanze(m)) pflanzen++;
            if (m.set() != null && sets.containsKey(m.set())) {
                proSet.merge(m.set(), 1, Integer::sum);
                verschiedenProSet.computeIfAbsent(m.set(), k -> new HashSet<>()).add(m.id());
            }
        }
        // Das Set, aus dem am meisten dasteht (bei Gleichstand das mit mehr verschiedenen Stücken, dann nach Namen)
        String set = proSet.keySet().stream()
                .max(Comparator.<String>comparingInt(proSet::get)
                        .thenComparingInt(s -> verschiedenProSet.get(s).size())
                        .thenComparing(Comparator.<String>reverseOrder()))
                .orElse(null);
        int imSet = set == null ? 0 : proSet.get(set);
        boolean ganz = set != null && verschiedenProSet.get(set).size() >= sets.get(set).groesse();
        Map<Kategorie, Integer> p = new EnumMap<>(Kategorie.class);
        p.put(Kategorie.MENGE, menge(z.moebel().size(), z.flaeche()));
        p.put(Kategorie.VIELFALT, stufe(verschieden.size(), VIELFALT_AB));
        p.put(Kategorie.STIL, stil(imSet, ganz, z.gestaltet()));
        p.put(Kategorie.LICHT, zahl(lampen));
        p.put(Kategorie.PFLANZEN, zahl(pflanzen));
        return new Note(z, p, set, imSet, ganz, lampen, pflanzen);
    }

    /** Zählt dieses Möbel als Pflanze? */
    public static boolean pflanze(Moebel m) {
        return PFLANZEN_SET.equals(m.set()) || PFLANZEN.contains(m.id());
    }

    static int menge(int stuecke, int flaeche) {
        if (stuecke <= 0) return 0;
        double dichte = stuecke * 10.0 / Math.max(1, Math.min(flaeche, FLAECHE_HOECHSTENS));
        int p = 1;
        for (double ab : DICHTE_AB) {
            if (dichte >= ab - 1e-9) p++;
        }
        return p;
    }

    static int stil(int imSet, boolean ganzesSet, boolean gestaltet) {
        int p = ganzesSet ? MAX_PUNKTE : stufe(imSet, STIL_AB);
        return Math.min(MAX_PUNKTE, p + (gestaltet ? 1 : 0));
    }

    /** Lampen oder Pflanzen: keine 0, eine 3, zwei 4, ab drei 5 Punkte. */
    static int zahl(int n) {
        return n <= 0 ? 0 : 2 + stufe(n, ZAHL_AB);
    }

    private static int stufe(int wert, int[] ab) {
        int p = 0;
        for (int a : ab) {
            if (wert >= a) p++;
        }
        return p;
    }

    // ---- Worte -------------------------------------------------------------------------------------

    /** Was am besten gefällt, im Akkusativ: "das gemütliche Licht im Westzimmer". */
    static String lob(List<Note> noten, Map<String, Stilset> sets) {
        Note beste = null;
        for (Note n : noten) {
            if (beste == null || n.summe() > beste.summe()) beste = n;
        }
        if (beste == null || beste.summe() == 0) return T.t("den vielen Platz");
        Kategorie k = LOB.getFirst();
        for (Kategorie c : LOB) {
            if (beste.punkte(c) > beste.punkte(k)) k = c;
        }
        String wo = beste.raum().wo();
        return switch (k) {
            case STIL -> beste.ganzesSet() ? T.t("das ganze Set „{0}“ {1}", sets.get(beste.set()).name(), wo)
                    : beste.imSet() >= STIL_AB[1] ? T.t("die passenden Möbel {0}", wo) : T.t("die hübsche Einrichtung {0}", wo);
            case LICHT -> T.t("das gemütliche Licht {0}", wo);
            case PFLANZEN -> (beste.pflanzen() >= 2 ? T.t("die vielen Pflanzen ") : T.t("die Pflanze ")) + wo;
            case VIELFALT -> T.t("die vielen verschiedenen Sachen {0}", wo);
            case MENGE -> (beste.zimmer().moebel().size() >= 3 ? T.t("die vielen Möbel ") : T.t("die hübsche Einrichtung ")) + wo;
        };
    }

    /** Was noch fehlt, als ganzer Satz: zuerst ein leeres Zimmer, sonst das Schwächste im schwächsten Zimmer. */
    static String tipp(List<Note> noten) {
        for (Note n : noten) {
            if (n.leer()) return T.t("{0} ist noch ganz leer.", gross(n.raum().mitArtikel()));
        }
        Note schwach = null;
        for (Note n : noten) {
            if (schwach == null || n.summe() < schwach.summe()) schwach = n;
        }
        if (schwach == null || schwach.summe() >= Kategorie.values().length * MAX_PUNKTE) return ALLES_DA;
        Kategorie k = TIPP.getFirst();
        for (Kategorie c : TIPP) {
            if (schwach.punkte(c) < schwach.punkte(k)) k = c;
        }
        // {0} = "Im Keller", {1} = "Der Keller": Jede Sprache nimmt, was in ihren Satz passt.
        String wo = gross(schwach.raum().wo());
        String der = gross(schwach.raum().mitArtikel());
        return switch (k) {
            case LICHT -> schwach.lampen() == 0 ? T.t("{0} fehlt noch eine Lampe.", wo, der)
                    : T.t("{0} dürfte es noch etwas heller sein.", wo, der);
            case PFLANZEN -> schwach.pflanzen() == 0 ? T.t("{0} fehlt noch etwas Grünes.", wo, der)
                    : T.t("{0} hätten noch ein paar Pflanzen Platz.", wo, der);
            case MENGE -> T.t("{0} könnte noch ein paar Möbel vertragen.", der);
            case VIELFALT -> T.t("{0} steht noch viel Gleiches. Etwas Abwechslung täte gut.", wo, der);
            case STIL -> T.t("{0} würden ein paar Möbel aus demselben Set schön zusammenpassen.", wo, der);
        };
    }

    /** Ein kurzer Gedanke beim Rundgang durch ein Zimmer. */
    public static String gedanke(Note n, Moebel liebling) {
        if (liebling != null && n.zimmer().moebel().contains(liebling)) return T.t("Mein Lieblingsstück!");
        if (n.leer()) return T.t("Hier ist ja noch nichts …");
        if (n.ganzesSet()) return T.t("Alles aus einem Guss!");
        if (n.summe() >= 20) return T.t("Wunderschön!");
        if (n.punkte(Kategorie.PFLANZEN) >= 4) return T.t("Oh, so viele Pflanzen!");
        if (n.punkte(Kategorie.LICHT) >= 4) return T.t("Schön hell hier.");
        if (n.summe() >= 10) return T.t("Gemütlich!");
        return T.t("Hmm …");
    }

    private static String gross(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
