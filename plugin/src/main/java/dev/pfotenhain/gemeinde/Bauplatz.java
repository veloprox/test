package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Darf ein Bauwerk hier stehen? Prüft nur den Stadtplan (rein und testbar): Gelände, Grundstücke,
 * Bahnhof, Rampen, Platzmitte, andere Bauwerke und bei Brücken den Fluss. Ob dort inzwischen etwas
 * gebaut wurde, prüft der Aufrufer in der Welt.
 */
public final class Bauplatz {

    /** Warum es hier nicht geht (oder OK). Der Text passt hinter „Hier geht es nicht: “. */
    public enum Grund {
        OK(""),
        AUSSERHALB(T.k("Das liegt zu nah am Stadtrand.")),
        WASSER(T.k("Da ist Wasser im Weg.")),
        UNEBEN(T.k("Der Boden ist dort nicht eben.")),
        GRUNDSTUECK(T.k("Das ist das Grundstück eines Nachbarn.")),
        HAUS(T.k("Das ist dein Hausgrundstück.")),
        BAHNHOF(T.k("Da sind Bahnhof und Gleise.")),
        RAMPE(T.k("Da ist eine Treppe am Hang.")),
        PLATZMITTE(T.k("Die Mitte des Stadtplatzes gehört dem großen Baum.")),
        BELEGT(T.k("Da steht schon ein anderes Bauwerk oder eine Brücke.")),
        KEIN_STRAND(T.k("Das passt nur an den Strand.")),
        KEIN_FLUSS(T.k("Eine Brücke gehört über den Fluss.")),
        KEIN_UFER(T.k("Beide Enden der Brücke müssen an Land liegen.")),
        WASSERFALL(T.k("So nah am Wasserfall hält keine Brücke."));

        private final String text;

        Grund(String text) {
            this.text = text;
        }

        public String text() {
            return T.t(text);
        }
    }

    /**
     * Ergebnis: bei OK die Nordwest-Ecke (x, z) relativ zur Stadtmitte, die Bodenhöhe y und der
     * gedrehte Plan.
     */
    public record Ergebnis(Grund grund, int x, int y, int z, int drehung, Bauplan plan) {
        public boolean ok() {
            return grund == Grund.OK;
        }

        /** [x1, z1, x2, z2] der Grundfläche (relativ zur Stadtmitte). */
        public int[] flaeche() {
            return new int[]{x, z, x + plan.breite() - 1, z + plan.tiefe() - 1};
        }
    }

    /** Freiraum zur Platzmitte (großer Baum). */
    static final double PLATZMITTE = 3.5;
    /** Radius des Stadtplatzes (wie im Stadtplan reserviert). */
    static final double PLATZ = 10.5;

    private Bauplatz() {
    }

    /** Grundfläche eines gebauten oder abgesteckten Bauwerks [x1, z1, x2, z2]. */
    public static int[] flaeche(Bauwerk b, Projekt p) {
        Bauplan g = p.plan().gedreht(b.drehung());
        return new int[]{b.x(), b.z(), b.x() + g.breite() - 1, b.z() + g.tiefe() - 1};
    }

    /**
     * Sucht einen Platz: Man zeigt mit dem Blick auf (ankerX, ankerZ). Brücken dürfen dabei ein paar
     * Blöcke längs verrutschen, bis beide Enden an Land liegen.
     *
     * @param belegt Grundflächen anderer Bauwerke [x1, z1, x2, z2]
     */
    public static Ergebnis suchen(StadtLayout l, Projekt p, int ankerX, int ankerZ, int drehung, List<int[]> belegt) {
        Ergebnis erstes = pruefen(l, p, ankerX, ankerZ, drehung, belegt);
        if (erstes.ok() || p.platz() != Projekt.Platz.BRUECKE) return erstes;
        int[] laengs = richtung(drehung);
        for (int d = 1; d <= 5; d++) {
            for (int s : new int[]{d, -d}) {
                Ergebnis e = pruefen(l, p, ankerX + laengs[0] * s, ankerZ + laengs[1] * s, drehung, belegt);
                if (e.ok()) return e;
            }
        }
        return erstes;
    }

    /** Wohin „nach vorne“ (Süden im ungedrehten Plan) nach der Drehung zeigt: (dx, dz). */
    static int[] richtung(int drehung) {
        int dx = 0;
        int dz = 1;
        for (int i = 0; i < Math.floorMod(drehung, 4); i++) {
            int n = -dz;
            dz = dx;
            dx = n;
        }
        return new int[]{dx, dz};
    }

    public static Ergebnis pruefen(StadtLayout l, Projekt p, int ankerX, int ankerZ, int drehung, List<int[]> belegt) {
        Bauplan plan = p.plan();
        int[] a = Bauplan.drehen(p.anker()[0], p.anker()[1], plan.breite(), plan.tiefe(), drehung);
        Bauplan g = plan.gedreht(drehung);
        int x0 = ankerX - a[0];
        int z0 = ankerZ - a[1];
        // Belegte Säulen (in irgendeiner Schicht ein Zeichen) im ungedrehten Plan, mit Weltlage
        List<int[]> saeulen = new ArrayList<>();
        for (int pz = 0; pz < plan.tiefe(); pz++) {
            for (int px = 0; px < plan.breite(); px++) {
                boolean belegtePlanSaeule = false;
                for (int y = 0; y < plan.hoehe() && !belegtePlanSaeule; y++) belegtePlanSaeule = plan.zeichen(px, y, pz) != ' ';
                if (!belegtePlanSaeule) continue;
                int[] d = Bauplan.drehen(px, pz, plan.breite(), plan.tiefe(), drehung);
                saeulen.add(new int[]{x0 + d[0], z0 + d[1], pz, px});
            }
        }
        int y = Integer.MIN_VALUE;
        int nass = 0;
        for (int[] s : saeulen) {
            int x = s[0];
            int z = s[1];
            if (Math.abs(x) > StadtLayout.HALB - 1 || z < StadtLayout.NORD + 1 || z > StadtLayout.GRENZE - 1
                    || !StadtLayout.imBereich(x, z)) {
                return nein(Grund.AUSSERHALB, x0, z0, drehung, g);
            }
            Grund lage = lage(l, x, z, p.platz() == Projekt.Platz.BRUECKE);
            if (lage != Grund.OK) return nein(lage, x0, z0, drehung, g);
            StadtLayout.Feld f = l.feld(x, z);
            if (p.platz() == Projekt.Platz.BRUECKE) {
                boolean ende = s[2] == 0 || s[2] == plan.tiefe() - 1;
                if (f == StadtLayout.Feld.FLUSS) {
                    if (ende) return nein(Grund.KEIN_UFER, x0, z0, drehung, g);
                    if (l.wasser(x, z) != StadtLayout.BODEN - 1) return nein(Grund.WASSERFALL, x0, z0, drehung, g);
                    if (l.stuecke(x, z).stream().anyMatch(st -> st.block().contains("water"))) {
                        return nein(Grund.WASSERFALL, x0, z0, drehung, g);
                    }
                    if (s[3] == plan.breite() / 2) nass++;
                    continue;
                }
                if (f.nass()) return nein(Grund.WASSER, x0, z0, drehung, g);
                if (f != StadtLayout.Feld.GRAS && f != StadtLayout.Feld.SAND) return nein(Grund.KEIN_UFER, x0, z0, drehung, g);
                if (l.hoehe(x, z) != StadtLayout.BODEN) return nein(Grund.UNEBEN, x0, z0, drehung, g);
                y = StadtLayout.BODEN;
                continue;
            }
            if (f.nass()) return nein(Grund.WASSER, x0, z0, drehung, g);
            if (p.platz() == Projekt.Platz.STRAND && f != StadtLayout.Feld.SAND) return nein(Grund.KEIN_STRAND, x0, z0, drehung, g);
            if (f != StadtLayout.Feld.GRAS && f != StadtLayout.Feld.PLATZ && f != StadtLayout.Feld.SAND) {
                return nein(Grund.UNEBEN, x0, z0, drehung, g);
            }
            int h = l.hoehe(x, z);
            if (h <= StadtLayout.WASSER) return nein(Grund.WASSER, x0, z0, drehung, g);
            if (y == Integer.MIN_VALUE) y = h;
            else if (y != h) return nein(Grund.UNEBEN, x0, z0, drehung, g);
        }
        if (p.platz() == Projekt.Platz.BRUECKE && nass < 2) return nein(Grund.KEIN_FLUSS, x0, z0, drehung, g);
        int x2 = x0 + g.breite() - 1;
        int z2 = z0 + g.tiefe() - 1;
        for (int[] b : belegt) {
            if (x0 <= b[2] && x2 >= b[0] && z0 <= b[3] && z2 >= b[1]) return nein(Grund.BELEGT, x0, z0, drehung, g);
        }
        return new Ergebnis(Grund.OK, x0, y, z0, drehung, g);
    }

    /** Was im Stadtplan an dieser Stelle schon vorgesehen ist (Haus, Grundstücke, Bahnhof …). */
    static Grund lage(StadtLayout l, int x, int z, boolean bruecke) {
        if (l.grundstueckBei(x, z) >= 0) return Grund.GRUNDSTUECK;
        StadtLayout.Punkt h = l.haus();
        if (Math.abs(x - h.x()) <= StadtLayout.HAUS_RAND + 1 && Math.abs(z - h.z()) <= StadtLayout.HAUS_RAND + 1) return Grund.HAUS;
        if (z <= StadtLayout.GLEIS + 9 && (z <= StadtLayout.GLEIS || Math.abs(x) <= 8)) return Grund.BAHNHOF;
        if (l.feld(x, z) == StadtLayout.Feld.RAMPE) return Grund.RAMPE;
        for (StadtLayout.Rampe r : l.rampen()) {
            if (Math.abs(x - r.x()) <= 2 && z >= r.z() - 2 && z <= r.z() + 5) return Grund.RAMPE;
        }
        StadtLayout.Punkt platz = l.platz();
        double d = platz.abstand(x, z);
        if (d <= PLATZMITTE) return Grund.PLATZMITTE;
        if (d <= PLATZ) return bruecke ? Grund.BELEGT : Grund.OK;
        if (l.reserviert(x, z)) return Grund.BELEGT;
        return Grund.OK;
    }

    private static Ergebnis nein(Grund g, int x, int z, int drehung, Bauplan plan) {
        return new Ergebnis(g, x, 0, z, drehung, plan);
    }
}
