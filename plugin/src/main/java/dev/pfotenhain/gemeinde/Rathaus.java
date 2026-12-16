package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Das Rathaus jeder Stadt: der Bauplan aus {@code /stadt/rathaus.yml} und wo es am Dorfplatz Platz
 * findet. Die Vorderseite zeigt immer zur Platzmitte, Mira steht drinnen hinter dem Tresen. Am
 * liebsten steht es dicht am Platz und mittig; jeder Baum, den Bruno dafür fällen müsste, zählt wie ein
 * paar Schritte mehr. Rein rechnerisch; ob in der Welt etwas im Weg steht, prüft der
 * {@link RathausService}.
 */
public final class Rathaus {

    /** Miras Platz im Plan. */
    static final char FIGUR = '@';
    /** Die Schilder im Plan: über der Tür und die zwei Aushänge drinnen. */
    static final char[] SCHILDER = {'1', '2', '3'};
    /** Abstand der Vorderkante zur Platzmitte beim nächstmöglichen Platz. */
    static final int NAEHE = 10;
    /** So viele Blöcke darf das Rathaus darüber hinaus vom Platz abrücken. */
    static final int WEITESTE = 14;
    /** Seitlich versetzt um so viele Blöcke (Tür gegenüber der Platzachse). */
    static final int[] VERSATZ = {0, -3, 3, -6, 6, -9, 9, -12, 12};
    /** Abstand zu Bäumen, der Luft lässt; was näher steht, fällt Bruno beim Bau. */
    public static final int BAUMABSTAND = 2;
    /** Jeder Baum, der weichen muss, zählt wie so viele Blöcke mehr Weg zum Platz. */
    static final int BAUM_KOSTET = 3;

    /** Die vier Drehungen des Plans und wer im Rathaus arbeitet (einmal gelesen). */
    private record Daten(Bauplan[] plaene, String figur, int[][] innen) {
    }

    private static Daten daten;

    private Rathaus() {
    }

    /** Der ungedrehte Plan: Vorderseite nach Süden. */
    public static Bauplan bauplan() {
        return daten().plaene()[0];
    }

    /** Der Plan mit {@code drehung} Vierteldrehungen (1: Front nach Westen, 2: Norden, 3: Osten). */
    public static Bauplan plan(int drehung) {
        return daten().plaene()[Math.floorMod(drehung, 4)];
    }

    /** Die Figur, die im Rathaus arbeitet (NPC-ID, {@code figur} in der Datei). */
    public static String figurId() {
        return daten().figur();
    }

    private static synchronized Daten daten() {
        if (daten == null) {
            YamlConfiguration y = datei();
            Bauplan p = laden(y);
            Bauplan[] plaene = {p, p.gedreht(1), p.gedreht(2), p.gedreht(3)};
            int[][] innen = new int[4][];
            for (int v = 0; v < 4; v++) innen[v] = bodenFlaeche(plaene[v]);
            daten = new Daten(plaene, y.getString("figur", "mira").strip(), innen);
        }
        return daten;
    }

    private static YamlConfiguration datei() {
        try (InputStream in = Rathaus.class.getResourceAsStream("/stadt/rathaus.yml")) {
            if (in == null) throw new IllegalStateException("stadt/rathaus.yml fehlt im Plugin");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Liest den Plan ({@code @} wird Luft: dort steht Mira). */
    static Bauplan laden(YamlConfiguration y) {
        ConfigurationSection z = y.getConfigurationSection("zeichen");
        if (z == null) throw new IllegalStateException("stadt/rathaus.yml: zeichen fehlen");
        Map<Character, String> zeichen = new HashMap<>();
        for (String k : z.getKeys(false)) zeichen.put(k.charAt(0), z.getString(k, "minecraft:air"));
        zeichen.put(FIGUR, "minecraft:air");
        List<List<String>> schichten = new ArrayList<>();
        for (Object o : y.getList("schichten", List.of())) {
            if (!(o instanceof List<?> reihen)) throw new IllegalStateException("stadt/rathaus.yml: schichten kaputt");
            List<String> s = new ArrayList<>();
            for (Object r : reihen) s.add(String.valueOf(r));
            schichten.add(s);
        }
        return new Bauplan("rathaus", zeichen, schichten);
    }

    /** Der Boden drinnen [x1, z1, x2, z2] im Plan: alles mit dem Boden unter Mira. */
    private static int[] bodenFlaeche(Bauplan g) {
        int[] m = g.finde(FIGUR).getFirst();
        char boden = g.zeichen(m[0], 0, m[2]);
        int x1 = Integer.MAX_VALUE;
        int z1 = Integer.MAX_VALUE;
        int x2 = Integer.MIN_VALUE;
        int z2 = Integer.MIN_VALUE;
        for (int z = 0; z < g.tiefe(); z++) {
            for (int x = 0; x < g.breite(); x++) {
                if (g.zeichen(x, 0, z) != boden) continue;
                x1 = Math.min(x1, x);
                z1 = Math.min(z1, z);
                x2 = Math.max(x2, x);
                z2 = Math.max(z2, z);
            }
        }
        return new int[]{x1, z1, x2, z2};
    }

    // ---- Stellen im gedrehten Plan ------------------------------------------------------------------

    /** Wo ein Zeichen im gedrehten Plan steht [x, y, z] (das erste Vorkommen). */
    static int[] stelle(int drehung, char zeichen) {
        List<int[]> f = plan(drehung).finde(zeichen);
        if (f.isEmpty()) throw new IllegalStateException("Rathaus: Zeichen " + zeichen + " fehlt im Plan");
        return f.getFirst();
    }

    /** Die untere Türhälfte im gedrehten Plan [x, y, z]. */
    static int[] tuer(int drehung) {
        Bauplan p = plan(drehung);
        for (Map.Entry<Character, String> e : p.palette().entrySet()) {
            String id = e.getValue();
            if (id.contains("_door[") && id.contains("half=lower")) return p.finde(e.getKey()).getFirst();
        }
        throw new IllegalStateException("Rathaus ohne Tür");
    }

    /** Grundfläche [x1, z1, x2, z2] eines Rathauses an {x, z, drehung} (relativ zur Stadtmitte). */
    public static int[] flaeche(int[] k) {
        Bauplan g = plan(k[2]);
        return new int[]{k[0], k[1], k[0] + g.breite() - 1, k[1] + g.tiefe() - 1};
    }

    /** Der Boden drinnen [x1, z1, x2, z2] (relativ zur Stadtmitte): alles mit dem Boden unter Mira. */
    public static int[] innen(int[] k) {
        int[] b = daten().innen()[Math.floorMod(k[2], 4)];
        return new int[]{k[0] + b[0], k[1] + b[1], k[0] + b[2], k[1] + b[3]};
    }

    /** Die Schicht der Decke über Mira (dasselbe Brett wie der Boden), gezählt ab der Bodenschicht. */
    public static int decke() {
        Bauplan g = bauplan();
        int[] m = stelle(0, FIGUR);
        char boden = g.zeichen(m[0], 0, m[2]);
        for (int y = m[1] + 1; y < g.hoehe(); y++) {
            if (g.zeichen(m[0], y, m[2]) == boden) return y;
        }
        return g.hoehe();
    }

    /** Die Felder vor der Tür: zwei Reihen, fünf breit, als {x, z} relativ zur Stadtmitte. */
    static List<int[]> vorplatz(int[] k) {
        int[] t = tuer(k[2]);
        int[] r = Bauplatz.richtung(k[2]);
        List<int[]> out = new ArrayList<>();
        for (int vor = 2; vor <= 3; vor++) {
            for (int quer = -2; quer <= 2; quer++) {
                out.add(new int[]{k[0] + t[0] + r[0] * vor - r[1] * quer, k[1] + t[2] + r[1] * vor + r[0] * quer});
            }
        }
        return out;
    }

    /** Das Rechteck um den Vorplatz [x1, z1, x2, z2]. */
    static int[] vorplatzFlaeche(int[] k) {
        int[] f = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int[] v : vorplatz(k)) {
            f[0] = Math.min(f[0], v[0]);
            f[1] = Math.min(f[1], v[1]);
            f[2] = Math.max(f[2], v[0]);
            f[3] = Math.max(f[3], v[1]);
        }
        return f;
    }

    /** Was andere Bauten freilassen müssen: das Haus und der Platz vor der Tür. */
    public static List<int[]> belegung(int[] k) {
        return List.of(flaeche(k), vorplatzFlaeche(k));
    }

    /** Miras Platz relativ zur Stadtmitte: {x, y, z, blick} (Blockmitte, Blick zur Tür). */
    public static double[] figur(int[] k) {
        int[] m = stelle(k[2], FIGUR);
        int[] r = Bauplatz.richtung(k[2]);
        double blick = Math.toDegrees(Math.atan2(-r[0], r[1]));
        return new double[]{k[0] + m[0] + 0.5, StadtLayout.BODEN + m[1], k[1] + m[2] + 0.5, blick};
    }

    /** Wo man vor der Tür ankommt, mit Blick zur Tür: {x, y, z, blick} relativ zur Stadtmitte. */
    public static double[] vorDerTuer(int[] k) {
        int[] t = tuer(k[2]);
        int[] r = Bauplatz.richtung(k[2]);
        double blick = Math.toDegrees(Math.atan2(r[0], -r[1]));
        return new double[]{k[0] + t[0] + r[0] * 2 + 0.5, StadtLayout.BODEN + 1, k[1] + t[2] + r[1] * 2 + 0.5, blick};
    }

    /** Die Schilder 1 bis 3 relativ zur Stadtmitte: {x, y, z}. */
    public static List<int[]> schilder(int[] k) {
        List<int[]> out = new ArrayList<>();
        for (char c : SCHILDER) {
            int[] s = stelle(k[2], c);
            out.add(new int[]{k[0] + s[0], StadtLayout.BODEN + s[1], k[1] + s[2]});
        }
        return out;
    }

    // ---- Platzsuche ---------------------------------------------------------------------------------

    /**
     * Mögliche Plätze als {x, z, drehung, abstand} (Nordwest-Ecke relativ zur Stadtmitte, Abstand zum
     * nächstmöglichen Platz), die Tür zur Platzmitte. Zuerst der Süden (dorthin schaut, wer vom Bahnhof
     * kommt), dann Westen, Osten, Norden.
     */
    public static List<int[]> kandidaten(StadtLayout l) {
        Bauplan p = bauplan();
        int pz = l.platz().z();
        int[] t0 = tuer(0);
        List<int[]> k = new ArrayList<>();
        for (int d = 0; d <= WEITESTE; d++) {
            int r = NAEHE + d;
            for (int v : VERSATZ) {
                int weg = d + Math.abs(v) / 3;
                int[] s = Bauplan.drehen(t0[0], t0[2], p.breite(), p.tiefe(), 2);
                k.add(new int[]{v - s[0], pz + r, 2, weg});
                int[] w = Bauplan.drehen(t0[0], t0[2], p.breite(), p.tiefe(), 3);
                k.add(new int[]{-r - (p.tiefe() - 1), pz + v - w[1], 3, weg});
                int[] o = Bauplan.drehen(t0[0], t0[2], p.breite(), p.tiefe(), 1);
                k.add(new int[]{r, pz + v - o[1], 1, weg});
                k.add(new int[]{v - t0[0], pz - r - (p.tiefe() - 1), 0, weg});
            }
        }
        return k;
    }

    /**
     * Passt das Rathaus laut Stadtplan hierhin? Ebene Wiese oder Platz auf Bodenhöhe (Blumen dürfen
     * weichen), nichts Reserviertes, vor der Tür Platz zum Stehen, kein Baum näher als
     * {@code baumAbstand} und nichts von {@code belegt}. Mit {@code baumAbstand} unter 0 zählen
     * Bäume gar nicht (die fällt dann Bruno, siehe {@link #baeumeImWeg}).
     */
    public static boolean passt(StadtLayout l, int[] k, List<int[]> belegt, int baumAbstand) {
        int[] f = flaeche(k);
        for (int z = f[1]; z <= f[3]; z++) {
            for (int x = f[0]; x <= f[2]; x++) {
                if (!boden(l, x, z) || Bauplatz.lage(l, x, z, false) != Bauplatz.Grund.OK) return false;
            }
        }
        for (int[] v : vorplatz(k)) {
            // vor der Tür darf ein Weg entlangführen, aber kein Grundstück, Hang oder die Platzmitte liegen
            Bauplatz.Grund g = boden(l, v[0], v[1]) ? Bauplatz.lage(l, v[0], v[1], false) : Bauplatz.Grund.UNEBEN;
            if (g != Bauplatz.Grund.OK && g != Bauplatz.Grund.BELEGT) return false;
        }
        int[] vf = vorplatzFlaeche(k);
        for (int[] b : belegt) {
            if (ueberlappt(f, b) || ueberlappt(vf, b)) return false;
        }
        return baumAbstand < 0 || baeume(l, k, baumAbstand).isEmpty();
    }

    /** Bäume, deren Stamm näher als {@code abstand} am Haus oder direkt vor der Tür steht. */
    private static List<StadtLayout.Baum> baeume(StadtLayout l, int[] k, int abstand) {
        int[] f = flaeche(k);
        int[] vf = vorplatzFlaeche(k);
        List<StadtLayout.Baum> out = new ArrayList<>();
        for (StadtLayout.Baum b : l.baeume()) {
            boolean amHaus = b.x() >= f[0] - abstand && b.x() <= f[2] + abstand && b.z() >= f[1] - abstand && b.z() <= f[3] + abstand;
            boolean vorDerTuer = b.x() >= vf[0] - 1 && b.x() <= vf[2] + 1 && b.z() >= vf[1] - 1 && b.z() <= vf[3] + 1;
            if (amHaus || vorDerTuer) out.add(b);
        }
        return out;
    }

    /** Die Bäume, die Bruno für ein Rathaus an {@code k} fällt (zu nah am Haus oder vor der Tür). */
    public static List<StadtLayout.Baum> baeumeImWeg(StadtLayout l, int[] k) {
        return baeume(l, k, BAUMABSTAND);
    }

    /**
     * Alle Plätze, an die das Rathaus laut Stadtplan passt, die besten zuerst: dicht am Platz und mit
     * möglichst wenigen Bäumen, die weichen müssen. Jeder als {x, z, drehung}.
     */
    public static List<int[]> rangfolge(StadtLayout l, List<int[]> belegt) {
        record Platz(int[] k, int kosten, int nr) {
        }
        List<Platz> gut = new ArrayList<>();
        List<int[]> alle = kandidaten(l);
        for (int i = 0; i < alle.size(); i++) {
            int[] k = alle.get(i);
            if (!passt(l, k, belegt, -1)) continue;
            gut.add(new Platz(new int[]{k[0], k[1], k[2]}, k[3] + BAUM_KOSTET * baeumeImWeg(l, k).size(), i));
        }
        gut.sort(Comparator.comparingInt(Platz::kosten).thenComparingInt(Platz::nr));
        return gut.stream().map(Platz::k).toList();
    }

    /** Der beste Platz {x, z, drehung} oder null (nur nach dem Stadtplan, ohne Blick in die Welt). */
    public static int[] suchen(StadtLayout l, List<int[]> belegt) {
        List<int[]> r = rangfolge(l, belegt);
        return r.isEmpty() ? null : r.getFirst();
    }

    private static boolean boden(StadtLayout l, int x, int z) {
        if (Math.abs(x) > StadtLayout.HALB - 1 || z < StadtLayout.NORD + 1 || z > StadtLayout.GRENZE - 1 || !StadtLayout.imBereich(x, z)) {
            return false;
        }
        StadtLayout.Feld feld = l.feld(x, z);
        if (feld != StadtLayout.Feld.PLATZ && feld != StadtLayout.Feld.GRAS) return false;
        if (l.hoehe(x, z) != StadtLayout.BODEN) return false;
        for (StadtLayout.Stueck s : l.stuecke(x, z)) {
            if (!StadtLayout.istPflanze(s.block())) return false;
        }
        return true;
    }

    static boolean ueberlappt(int[] a, int[] b) {
        return a[0] <= b[2] && a[2] >= b[0] && a[1] <= b[3] && a[3] >= b[1];
    }
}
