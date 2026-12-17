package dev.pfotenhain.tutorial;

import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.haus.Fassade;
import dev.pfotenhain.obst.Obstplan;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Gruendungsbaum;
import dev.pfotenhain.stadt.StadtLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Wege der Kamerafahrten: über die eigene Stadt gleich nach der Gründung und über die Lindengasse
 * beim allerersten Besuch. Die Wegpunkte stehen grob fest. Damit die Kamera nirgends durch Laub oder
 * Dächer fliegt, hebt {@link #anheben} sie so weit an, dass die ganze Kurve über allem bleibt, was der
 * Plan dort kennt. Zum Schluss landet die Kamera sanft im Kopf der Spielerin oder des Spielers.
 * Rein rechnerisch; die Stadt rechnet relativ zur Stadtmitte, die Lindengasse in Weltkoordinaten.
 */
public final class Kamerawege {

    /** So viele Blöcke bleibt die Kamera mindestens über allem in ihrer Nähe … */
    public static final double ABSTAND = 4;
    /** … und so weit schaut die Prüfung waagerecht um sie herum. */
    public static final int UMKREIS = 3;
    /** Feinheit der Prüfung: Proben je Abschnitt zwischen zwei Wegpunkten. */
    static final int PROBEN = 48;

    private Kamerawege() {
    }

    /** Wo die Fahrt endet: Augenhöhe der Spielerin oder des Spielers und der Punkt, auf den sie dann schauen. */
    public record Ziel(double x, double y, double z, double blickX, double blickY, double blickZ) {
    }

    /** Höhenkarte: y des höchsten Blocks je Säule (Boden, Wasser, Laub, Dach), eher zu hoch als zu niedrig. */
    public static final class Hoehen {
        private final int x0;
        private final int z0;
        private final int breite;
        private final int tiefe;
        private final int[] oben;
        private final int sonst;

        /** Bereich ab (x0, z0) mit {@code breite} × {@code tiefe} Säulen; außerhalb gilt {@code sonst}. */
        public Hoehen(int x0, int z0, int breite, int tiefe, int sonst) {
            this.x0 = x0;
            this.z0 = z0;
            this.breite = breite;
            this.tiefe = tiefe;
            this.sonst = sonst;
            this.oben = new int[breite * tiefe];
            java.util.Arrays.fill(oben, sonst);
        }

        public int oben(int x, int z) {
            int dx = x - x0;
            int dz = z - z0;
            if (dx < 0 || dz < 0 || dx >= breite || dz >= tiefe) return sonst;
            return oben[dz * breite + dx];
        }

        /** In dieser Säule steht etwas bis mindestens y. */
        public void mindestens(int x, int z, int y) {
            int dx = x - x0;
            int dz = z - z0;
            if (dx < 0 || dz < 0 || dx >= breite || dz >= tiefe) return;
            int i = dz * breite + dx;
            if (y > oben[i]) oben[i] = y;
        }

        /** Ein Kasten von (x1, z1) bis (x2, z2) (einschließlich), oben bei y. */
        public void kasten(int x1, int z1, int x2, int z2, int y) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) mindestens(x, z, y);
            }
        }

        /** Ein Baum: rundliche Krone mit Radius r, oben bei y. */
        public void baum(int x, int z, int r, int y) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (dx * dx + dz * dz <= r * r + r) mindestens(x + dx, z + dz, y);
                }
            }
        }

        /** Das Höchste im Quadrat mit Radius r um (x, z). */
        public int umkreis(double x, double z, int r) {
            int cx = (int) Math.floor(x);
            int cz = (int) Math.floor(z);
            int max = Integer.MIN_VALUE;
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) max = Math.max(max, oben(cx + dx, cz + dz));
            }
            return max;
        }
    }

    // ---- Hindernisse ------------------------------------------------------------------------------

    /**
     * Grobe Höhe über dem Boden und Kronenradius der Bäume aus dem Generator (Namen der Bukkit-TreeTypes),
     * eher zu groß als zu klein.
     */
    static int[] baumMass(String art) {
        return switch (art) {
            case "BIG_TREE" -> new int[]{16, 6};
            case "TALL_REDWOOD" -> new int[]{20, 4};
            case "REDWOOD" -> new int[]{12, 3};
            case "CHERRY" -> new int[]{11, 5};
            case "DARK_OAK" -> new int[]{10, 4};
            case "BIRCH" -> new int[]{9, 3};
            case "AZALEA" -> new int[]{6, 3};
            default -> new int[]{8, 3};
        };
    }

    /**
     * Was in einer frisch gegründeten Stadt steht: Gelände, Wasser und alles aus dem Plan, die Bäume,
     * das Haus (so groß, wie es je werden kann), die Häuschen der Nachbarn, der Bahnhof und der
     * ausgewachsene Gründungsbaum. Das Rathaus kommt mit {@link #rathaus} dazu.
     */
    public static Hoehen hoehen(StadtLayout l) {
        int r = StadtLayout.R;
        Hoehen h = new Hoehen(-r, -r, 2 * r, 2 * r, StadtLayout.WASSER);
        for (int z = -r; z < r; z++) {
            for (int x = -r; x < r; x++) {
                int y = l.oberflaeche(x, z);
                for (StadtLayout.Stueck s : l.stuecke(x, z)) y = Math.max(y, s.y());
                h.mindestens(x, z, y);
            }
        }
        for (StadtLayout.Baum b : l.baeume()) {
            int[] m = baumMass(b.art().treeType);
            h.baum(b.x(), b.z(), m[1], l.hoehe(b.x(), b.z()) + m[0]);
        }
        StadtLayout.Punkt g = l.gruendungsbaum();
        if (g != null) {
            h.baum(g.x(), g.z(), Gruendungsbaum.RADIUS + 1, l.hoehe(g.x(), g.z()) + Gruendungsbaum.HOEHE + 1);
        }
        // die Obstwiese (in neuen Städten gleich bei der Gründung, in alten mit Version 1.1)
        List<StadtLayout.Punkt> obst = l.obstwiese();
        for (int i = 0; i < Math.min(obst.size(), StadtLayout.OBSTBAEUME); i++) {
            StadtLayout.Punkt o = obst.get(i);
            h.baum(o.x(), o.z(), Obstplan.RADIUS + 1, l.hoehe(o.x(), o.z()) + Obstplan.HOEHE + 1);
        }
        int haus = 0;
        for (Bauplan p : Fassade.alle()) haus = Math.max(haus, p.hoehe());
        StadtLayout.Punkt hp = l.haus();
        int rand = StadtLayout.HAUS_RAND;
        h.kasten(hp.x() - rand, hp.z() - rand, hp.x() + rand, hp.z() + rand, StadtLayout.BODEN + haus);
        Bauplan nachbar = Bauplan.bewohnerHaus();
        for (StadtLayout.Punkt p : l.grundstuecke()) {
            h.kasten(p.x() - 3, p.z() - 3, p.x() + 3, p.z() + 3, l.hoehe(p.x(), p.z()) + nachbar.hoehe());
        }
        Bauplan bahnhof = Bauplan.bahnhof();
        h.kasten(-3, StadtLayout.GLEIS + 1, -3 + bahnhof.breite() - 1, StadtLayout.GLEIS + bahnhof.tiefe(),
                StadtLayout.OBEN + bahnhof.hoehe());
        return h;
    }

    /** Das Rathaus: Grundfläche [x1, z1, x2, z2] (relativ zur Stadtmitte) und seine Höhe in Schichten. */
    public static void rathaus(Hoehen h, int[] flaeche, int schichten) {
        h.kasten(flaeche[0], flaeche[1], flaeche[2], flaeche[3], StadtLayout.BODEN + schichten);
    }

    /** Was in der Lindengasse steht: Gelände, Linden, Laternen, die Häuser aus lindengasse.yml und der Wald. */
    public static Hoehen hoehen(LindengasseLayout l, Gassenplan plaene) {
        int r = LindengasseLayout.R;
        Hoehen h = new Hoehen(-r, -r, 2 * r, 2 * r, LindengasseLayout.BODEN);
        for (int z = -r; z < r; z++) {
            for (int x = -r; x < r; x++) {
                int y = Math.max(l.hoehe(x, z), l.wasser(x, z));
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) y = Math.max(y, s.y());
                h.mindestens(x, z, y);
            }
        }
        for (LindengasseLayout.Baum b : l.baeume()) {
            int[] m = baumMass(b.art());
            h.baum(b.x(), b.z(), m[1], l.hoehe(b.x(), b.z()) + m[0]);
        }
        for (Gassenplan.Haus haus : plaene.alle()) {
            if (Gassenplan.platz(haus).keller()) continue; // liegt unter der Erde
            int[] f = Gassenplan.flaeche(haus);
            h.kasten(f[0], f[1], f[2], f[3], LindengasseLayout.BODEN + haus.plan().hoehe());
        }
        return h;
    }

    // ---- Wege -------------------------------------------------------------------------------------

    /**
     * Wo die Kamera vor dem Haus schweben darf, bevor sie landet: {seitlich (vom Fluss weg), vor der
     * Hausmitte, Höhe über dem Boden}. Vorn, schräg, seitlich neben der Tür und zuletzt genau darüber.
     */
    private static final int[][] VOR_DEM_HAUS = {{6, 16, 9}, {-6, 16, 9}, {0, 14, 9}, {10, 13, 9}, {-10, 13, 9},
            {0, 20, 11}, {4, 24, 13}, {-4, 24, 13}, {10, 5, 8}, {-10, 5, 8}, {0, 6, 16}};
    /** Höher als so viele Blöcke über dem Boden soll die Kamera nicht steigen müssen. */
    static final int HOECHSTENS = 56;

    /**
     * Rundflug über die eigene Stadt (relativ zur Stadtmitte): vom Meer im Süden über den Dorfplatz,
     * am Fluss entlang zur Anhöhe mit dem Bahnhof, dann im Bogen zum eigenen Haus und hinab vor die
     * Haustür, wo {@code ziel} liegt. Von den Stellen vor dem Haus gewinnt die, bei der die Kamera am
     * tiefsten bleibt. Steht vor der Tür etwas so im Weg, dass keine Landung gelingt (eine große Eiche
     * etwa), endet die Fahrt mit dem Blick aufs Haus; dann kehrt die Kamera ohne Flug zurück.
     */
    public static List<Bahn.Wegpunkt> stadt(StadtLayout l, Hoehen h, Ziel ziel) {
        Landeplatz grundstueck = grundstueck(l);
        List<Bahn.Wegpunkt> beste = null;
        double wenigste = Double.MAX_VALUE;
        for (int[] vor : VOR_DEM_HAUS) {
            List<Bahn.Wegpunkt> roh = stadtRoh(l, ziel, vor);
            List<Bahn.Wegpunkt> w = anheben(roh, h, StadtLayout.GRENZE - 2, grundstueck);
            if (!gelandet(w, h, grundstueck)) continue;
            double kosten = 0;
            for (int i = 0; i < w.size(); i++) kosten += w.get(i).y() - roh.get(i).y();
            kosten += w.get(w.size() - 2).y() - StadtLayout.BODEN;
            if (kosten < wenigste - 1e-9) {
                beste = w;
                wenigste = kosten;
            }
        }
        if (beste != null) return beste;
        List<Bahn.Wegpunkt> roh = stadtRoh(l, ziel, VOR_DEM_HAUS[0]);
        return anheben(roh.subList(0, roh.size() - 1), h, StadtLayout.GRENZE - 2, null);
    }

    /** Ist die Kamera sanft gelandet, ohne unterwegs unnötig hoch zu steigen? */
    static boolean gelandet(List<Bahn.Wegpunkt> w, Hoehen h, Landeplatz frei) {
        for (Bahn.Wegpunkt p : w) {
            if (p.y() > StadtLayout.BODEN + HOECHSTENS) return false;
        }
        return landungFehlt(new Bahn(w), h, w.size() - 2, frei) <= 0.02;
    }

    /** Das eigene Grundstück: Dort darf die Landung tief kommen (sein Kasten in den Höhen ist zu grob). */
    static Landeplatz grundstueck(StadtLayout l) {
        StadtLayout.Punkt haus = l.haus();
        int rand = StadtLayout.HAUS_RAND;
        return (x, z) -> Math.abs(x - haus.x()) <= rand && Math.abs(z - haus.z()) <= rand;
    }

    /** Die Wegpunkte über der Stadt, bevor sie angehoben werden; {@code vor} aus {@link #VOR_DEM_HAUS}. */
    static List<Bahn.Wegpunkt> stadtRoh(StadtLayout l, Ziel ziel, int[] vor) {
        int seite = l.seite();
        int pz = l.platz().z();
        StadtLayout.Punkt haus = l.haus();
        int boden = StadtLayout.BODEN;
        String platz = l.gruendungsbaum() != null
                ? T.t("Der Dorfplatz: Hier wächst dein Gründungsbaum.")
                : T.t("Der Dorfplatz, die Mitte deiner Stadt.");
        List<Bahn.Wegpunkt> roh = new ArrayList<>();
        roh.add(new Bahn.Wegpunkt(-seite * 6, boden + 30, 84, 0.5, boden + 2, pz + 0.5, null));
        roh.add(new Bahn.Wegpunkt(seite * 12, boden + 20, pz + 30, 0.5, boden + 2, pz + 0.5, platz));
        roh.add(new Bahn.Wegpunkt(seite * 16, boden + 26, -40, 0.5, StadtLayout.OBEN + 3, StadtLayout.GLEIS + 3.5,
                T.t("Oben auf der Anhöhe: dein Bahnhof.")));
        roh.add(new Bahn.Wegpunkt(haus.x() + 0.5 - seite * vor[0], boden + vor[2], haus.z() + vor[1], haus.x() + 0.5,
                boden + 4, haus.z() + 0.5, T.t("Und hier wohnst du!")));
        roh.add(new Bahn.Wegpunkt(ziel.x(), ziel.y(), ziel.z(), ziel.blickX(), ziel.blickY(), ziel.blickZ(), null));
        return roh;
    }

    /**
     * Rundflug über die Lindengasse (Weltkoordinaten): von der Ballonwiese im Osten über den Lindenplatz
     * mit der alten Linde, am Museum vorbei die Gasse entlang nach Westen bis vor den Bahnhof, wo
     * {@code ziel} liegt (vor {@code figur}, die dort wartet).
     */
    public static List<Bahn.Wegpunkt> gasse(Hoehen h, Ziel ziel, String figur) {
        return anheben(gasseRoh(ziel, figur), h, LindengasseLayout.GRENZE - 2, (x, z) -> false);
    }

    /** Die Wegpunkte über der Lindengasse, bevor sie angehoben werden ({@code figur}: wer am Bahnhof wartet). */
    static List<Bahn.Wegpunkt> gasseRoh(Ziel ziel, String figur) {
        int boden = LindengasseLayout.BODEN;
        List<Bahn.Wegpunkt> roh = new ArrayList<>();
        roh.add(new Bahn.Wegpunkt(92, boden + 32, 30, 10, boden + 6, 0.5, null));
        roh.add(new Bahn.Wegpunkt(40, boden + 22, 16, 0, boden + 12, 0, T.t("Der Lindenplatz mit der alten Linde.")));
        roh.add(new Bahn.Wegpunkt(-14, boden + 20, 16, 0.5, boden + 12, -22, T.t("Das Museum: Hier landen deine schönsten Funde.")));
        roh.add(new Bahn.Wegpunkt(-36, boden + 16, 2, -60, boden + 6, 0.5, T.t("Laden, Atelier, Gärtnerei und vieles mehr.")));
        roh.add(new Bahn.Wegpunkt(-62, boden + 10, 0.5, -84, boden + 4, 0.5, T.t("Und am Bahnhof wartet {0} auf dich.", figur)));
        roh.add(new Bahn.Wegpunkt(ziel.x(), ziel.y(), ziel.z(), ziel.blickX(), ziel.blickY(), ziel.blickZ(), null));
        return roh;
    }

    /** Säulen, über die die Landung so tief kommen darf, wie sie will. */
    @FunctionalInterface
    interface Landeplatz {
        boolean frei(int x, int z);
    }

    /**
     * Hebt die Wegpunkte, bis die Kurve überall mindestens {@link #ABSTAND} Blöcke über allem im
     * {@link #UMKREIS} bleibt. Mit {@code frei} landet die Kamera: Der letzte Punkt bleibt, wo er ist,
     * und für den letzten Abschnitt genügt etwas Luft über dem, was direkt darunter steht
     * ({@link #landungFehlt}); reicht sie nicht, wird der vorletzte Punkt angehoben. Ohne ({@code null})
     * gilt der Abstand bis zum Schluss. Die Wegpunkte müssen waagerecht innerhalb von {@code grenze} liegen.
     */
    static List<Bahn.Wegpunkt> anheben(List<Bahn.Wegpunkt> roh, Hoehen h, int grenze, Landeplatz frei) {
        for (Bahn.Wegpunkt p : roh) {
            if (Math.abs(p.x()) > grenze || Math.abs(p.z()) > grenze) {
                throw new IllegalArgumentException("Wegpunkt außerhalb der Grenze: " + p);
            }
        }
        int n = roh.size();
        int pruefen = frei == null ? n - 1 : n - 2;
        double[] y = new double[n];
        for (int i = 0; i < n; i++) y[i] = roh.get(i).y();
        for (int runde = 0; runde < 200; runde++) {
            Bahn b = new Bahn(mit(roh, y));
            boolean gut = true;
            for (int i = 0; i < pruefen; i++) {
                double fehlt = fehlt(b, h, i);
                if (fehlt <= 0.01) continue;
                gut = false;
                y[i] += fehlt + 0.25;
                y[i + 1] += fehlt + 0.25;
            }
            if (frei != null) {
                double landung = landungFehlt(b, h, n - 2, frei);
                if (landung > 0.01) {
                    gut = false;
                    y[n - 2] += landung + 0.25;
                }
            }
            if (gut || y[n - 2] > StadtLayout.BODEN + 2 * HOECHSTENS) break;
        }
        return mit(roh, y);
    }

    /** Wie viele Blöcke der Kamera im Abschnitt i höchstens an Abstand fehlen (≤ 0: genug). */
    static double fehlt(Bahn b, Hoehen h, int i) {
        double fehlt = Double.NEGATIVE_INFINITY;
        for (int k = 0; k <= PROBEN; k++) {
            double[] p = b.ort(i + k / (double) PROBEN);
            double soll = h.umkreis(p[0], p[2], UMKREIS) + 1 + ABSTAND;
            fehlt = Math.max(fehlt, soll - p[1]);
        }
        return fehlt;
    }

    /**
     * Die Landung (Abschnitt i bis zum letzten Punkt) braucht nur etwas Luft über dem, was direkt unter
     * der Kamera steht; über freien Säulen gar keine. Wie viele Blöcke fehlen höchstens?
     */
    static double landungFehlt(Bahn b, Hoehen h, int i, Landeplatz frei) {
        double fehlt = Double.NEGATIVE_INFINITY;
        for (int k = 0; k <= PROBEN; k++) {
            double[] p = b.ort(i + k / (double) PROBEN);
            int x = (int) Math.floor(p[0]);
            int z = (int) Math.floor(p[2]);
            if (frei.frei(x, z)) continue;
            fehlt = Math.max(fehlt, h.oben(x, z) + 1.3 - p[1]);
        }
        return fehlt;
    }

    /** Die Wegpunkte um (dx, dz) verschoben, etwa von der Stadtmitte in Weltkoordinaten. */
    public static List<Bahn.Wegpunkt> verschoben(List<Bahn.Wegpunkt> w, double dx, double dz) {
        List<Bahn.Wegpunkt> out = new ArrayList<>(w.size());
        for (Bahn.Wegpunkt p : w) {
            out.add(new Bahn.Wegpunkt(p.x() + dx, p.y(), p.z() + dz, p.blickX() + dx, p.blickY(), p.blickZ() + dz, p.text()));
        }
        return out;
    }

    private static List<Bahn.Wegpunkt> mit(List<Bahn.Wegpunkt> roh, double[] y) {
        List<Bahn.Wegpunkt> out = new ArrayList<>(roh.size());
        for (int i = 0; i < roh.size(); i++) {
            Bahn.Wegpunkt p = roh.get(i);
            out.add(new Bahn.Wegpunkt(p.x(), y[i], p.z(), p.blickX(), p.blickY(), p.blickZ(), p.text()));
        }
        return out;
    }
}
