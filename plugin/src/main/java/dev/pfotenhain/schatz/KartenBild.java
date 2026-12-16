package dev.pfotenhain.schatz;

import dev.pfotenhain.obst.Sorte;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Feld;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.bukkit.map.MapFont;
import org.bukkit.map.MinecraftFont;

import java.util.List;
import java.util.Set;

/**
 * Zeichnet Zaras Skizze einer Stadt: altes Papier mit eingerissenem Rand, Fluss, Teiche und Meer
 * mit Wellen, Wald als kleine Bäume, Platz und Trampelpfade, Bahnhof, das eigene Haus und die Häuschen der Nachbarn,
 * eine gepunktete Spur von der Haustür zum roten Kreuz, eine Windrose und unten der Name der Stadt.
 *
 * <p>Rein rechnerisch (für Tests und die Vorschau ohne Server): Ergebnis sind 128 × 128 Farben als
 * ARGB, Alpha 0 = durchsichtig (dort sieht man das Kartenpapier von Minecraft). Auf dem Server sucht
 * Minecraft zu jeder Farbe den nächsten Ton der Kartenpalette.</p>
 */
public final class KartenBild {

    public static final int N = Schatz.PIXEL;

    static final int DURCHSICHTIG = 0;
    static final int PAPIER = 0xFFE6D3A3;
    static final int PAPIER_HELL = 0xFFF7E9A3;
    static final int PAPIER_FLECK = 0xFFAEA473;
    static final int VERGILBT = 0xFFC2A06A;
    static final int RAND = 0xFF8C6A40;
    static final int TINTE = 0xFF5A4128;
    static final int WASSER = 0xFF8DB4CF;
    static final int SEE = 0xFF6A97BD;
    static final int WELLE = 0xFF41709A;
    static final int UFER = 0xFF4B6A80;
    static final int SAND = 0xFFEEDCA5;
    static final int SAND_PUNKT = 0xFFC9AE74;
    static final int WALD_PUNKT = 0xFF58642D;
    static final int BAUM = 0xFF4E7A39;
    static final int BAUM_HELL = 0xFF79A253;
    static final int BAUM_DUNKEL = 0xFF345A2A;
    static final int KIRSCHE = 0xFFE59BB8;
    static final int STAMM = 0xFF6B4A2B;
    static final int PLATZ = 0xFFAEA473;
    static final int WEG = 0xFFB59E6E;
    static final int PLATZ_STEIN = 0xFF837B56;
    static final int GLEIS = 0xFF5E5A56;
    static final int BAHNSTEIG = 0xFFA8A39C;
    static final int BRETT = 0xFF9A6B3F;
    static final int DACH = 0xFFB0452F;
    static final int NACHBAR_DACH = 0xFF8C6A4A;
    static final int WAND = 0xFFF1E6CC;
    static final int TUER = 0xFF6B4A2B;
    static final int SPUR = 0xFF8A3B2A;
    static final int KREUZ = 0xFFC8322A;
    static final int KREUZ_RAND = 0xFF5A1E18;
    static final int KREUZ_BLASS = 0xFFC08A78;

    /**
     * Was auf die Karte kommt.
     *
     * @param bewohnt  Grundstücke (Index), auf denen Nachbarn wohnen
     * @param titel    Name der Stadt (Zeichen, die die Kartenschrift nicht kennt, fallen weg)
     * @param kreuzX   Kreuz relativ zur Stadtmitte
     * @param gefunden schon ausgegraben: Kreuz blass und eingekreist
     */
    public record Eingabe(StadtLayout layout, Set<Integer> bewohnt, String titel, int kreuzX, int kreuzZ,
                          boolean gefunden) {
    }

    private KartenBild() {
    }

    public static int[] malen(Eingabe e) {
        StadtLayout l = e.layout();
        int[] img = landschaft(l);
        for (int i : e.bewohnt()) {
            if (i >= 0 && i < l.grundstuecke().size()) {
                Punkt g = l.grundstuecke().get(i);
                haeuschen(img, mitte(g.x()), mitte(g.z()), false);
            }
        }
        Punkt h = l.haus();
        int hx = mitte(h.x());
        int hz = mitte(h.z());
        int kx = mitte(e.kreuzX());
        int kz = mitte(e.kreuzZ());
        Punkt tuer = l.hausTuer();
        spur(img, mitte(tuer.x()), mitte(tuer.z()) + 1, kx, kz, hx, hz);
        haeuschen(img, hx, hz, true);
        kreuz(img, kx, kz, e.gefunden());
        windrose(img, 112, 15);
        titel(img, e.titel());
        rand(img);
        return img;
    }

    /**
     * Der Stadtplan bei der Stadtwahl: dieselbe Skizze ohne Kreuz und Spur, dafür mit dem künftigen
     * Haus, den noch leeren Grundstücken der Nachbarn und dem Setzling mitten auf dem Dorfplatz.
     *
     * @param titel der vorgeschlagene Name (unten im Band)
     */
    public static int[] stadtplan(StadtLayout l, String titel) {
        int[] img = landschaft(l);
        obstwiese(img, l);
        for (Punkt g : l.grundstuecke()) grundstueck(img, mitte(g.x()), mitte(g.z()));
        Punkt baum = l.gruendungsbaum();
        if (baum != null) setzling(img, mitte(baum.x()), mitte(baum.z()));
        Punkt h = l.haus();
        haeuschen(img, mitte(h.x()), mitte(h.z()), true);
        windrose(img, 112, 15);
        titel(img, titel);
        rand(img);
        return img;
    }

    /** Gelände, Ufer, Bäume und Brücken: der Grund jeder Karte. */
    private static int[] landschaft(StadtLayout l) {
        int[] img = new int[N * N];
        Feld[] feld = new Feld[N * N];
        int[] hoehe = new int[N * N];
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                int bx = Schatz.block(x);
                int bz = Schatz.block(y);
                boolean drin = StadtLayout.imBereich(bx, bz);
                feld[y * N + x] = drin ? l.feld(bx, bz) : Feld.MEER;
                hoehe[y * N + x] = drin ? l.hoehe(bx, bz) : StadtLayout.WASSER - 4;
            }
        }
        gelaende(img, feld);
        linien(img, feld, hoehe);
        pfade(img, feld, l);
        baeume(img, l);
        bruecken(img, l);
        return img;
    }

    /** Ein noch leeres Grundstück: gestrichelter Zaun. */
    static void grundstueck(int[] img, int cx, int cy) {
        for (int d = -4; d <= 4; d++) {
            if (Math.floorMod(d, 2) != 0) continue;
            punkt(img, cx + d, cy - 4, BRETT);
            punkt(img, cx + d, cy + 4, BRETT);
            punkt(img, cx - 4, cy + d, BRETT);
            punkt(img, cx + 4, cy + d, BRETT);
        }
    }

    /** Ein kleiner Setzling mit zwei Blättern. */
    static void setzling(int[] img, int cx, int cy) {
        punkt(img, cx, cy, STAMM);
        punkt(img, cx, cy - 1, STAMM);
        punkt(img, cx - 1, cy - 2, BAUM_HELL);
        punkt(img, cx + 1, cy - 2, BAUM_HELL);
        punkt(img, cx, cy - 3, BAUM);
        punkt(img, cx - 2, cy - 1, BAUM);
        punkt(img, cx + 2, cy - 1, BAUM);
    }

    /** So sehen die Früchte auf der Karte aus. */
    static int fruchtfarbe(Sorte s) {
        return switch (s) {
            case APFEL -> 0xFFD8433B;
            case BIRNE -> 0xFFC9C84A;
            case PFLAUME -> 0xFF6B4A8C;
            case APRIKOSE -> 0xFFF0943A;
            case QUITTE -> 0xFFE8C83A;
        };
    }

    /** Die Obstwiese: kleine runde Bäume mit zwei Früchten in der Farbe der Heimatfrucht. */
    static void obstwiese(int[] img, StadtLayout l) {
        int frucht = fruchtfarbe(Sorte.heimat(l.seed()));
        List<Punkt> plaetze = l.obstwiese();
        for (int i = 0; i < Math.min(StadtLayout.OBSTBAEUME, plaetze.size()); i++) {
            int x = mitte(plaetze.get(i).x());
            int y = mitte(plaetze.get(i).z());
            if (x < 3 || y < 3 || x >= N - 3 || y >= N - 3) continue;
            punkt(img, x, y - 1, BAUM_HELL);
            punkt(img, x + 1, y - 1, frucht);
            punkt(img, x - 1, y, frucht);
            punkt(img, x, y, BAUM_HELL);
            punkt(img, x + 1, y, BAUM);
            punkt(img, x, y + 1, STAMM);
        }
    }

    /** Mitte eines Blocks als Pixel. */
    static int mitte(int block) {
        return (int) Math.floor(Schatz.pixel(block + 0.5));
    }

    // ---- Gelände ----------------------------------------------------------------------------------

    private static void gelaende(int[] img, Feld[] feld) {
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                int c = switch (feld[y * N + x]) {
                    case MEER -> welle(x, y) ? WELLE : SEE;
                    case FLUSS, TEICH -> WASSER;
                    case SAND -> hash(x, y) % 9 == 0 ? SAND_PUNKT : SAND;
                    case WALD -> hash(x, y) % 7 == 0 ? WALD_PUNKT : papier(x, y);
                    case PLATZ, RAMPE -> (x + 2 * y) % 5 == 0 && y % 2 == 0 ? PLATZ_STEIN : PLATZ;
                    case BAHNSTEIG -> BAHNSTEIG;
                    case GLEIS -> GLEIS;
                    case GRAS -> papier(x, y);
                };
                img[y * N + x] = c;
            }
        }
    }

    /** Kleine Wellenbögen im Meer, versetzt wie von Hand. */
    static boolean welle(int x, int y) {
        int reihe = Math.floorDiv(y, 7);
        int u = Math.floorMod(x + 4 * reihe, 10);
        int v = Math.floorMod(y, 7);
        return (v == 3 && (u == 0 || u == 3)) || (v == 2 && (u == 1 || u == 2));
    }

    /** Papier mit ein paar hellen Fasern und dunklen Sprenkeln. */
    private static int papier(int x, int y) {
        int h = hash(x, y) % 37;
        if (h == 0) return PAPIER_FLECK;
        if (h <= 2) return PAPIER_HELL;
        return PAPIER;
    }

    /** Ufer und Geländestufen als feine Tintenlinien. */
    private static void linien(int[] img, Feld[] feld, int[] hoehe) {
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                int i = y * N + x;
                Feld f = feld[i];
                if (f.nass()) continue;
                boolean ufer = false;
                boolean stufe = false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    if (nx < 0 || ny < 0 || nx >= N || ny >= N) continue;
                    int j = ny * N + nx;
                    if (feld[j].nass()) ufer = true;
                    else if (hoehe[j] - hoehe[i] >= 2 && f != Feld.RAMPE && feld[j] != Feld.RAMPE
                            && !(f == Feld.WALD && feld[j] == Feld.WALD)) {
                        stufe = true; // die untere Seite einer Stufe bekommt den Strich
                    }
                }
                if (ufer) img[i] = UFER;
                else if (stufe) img[i] = TINTE;
            }
        }
    }

    /** Trampelpfade (Städte ab Fassung 2): jedes Pixel, in das ein Block Pfad fällt. */
    private static void pfade(int[] img, Feld[] feld, StadtLayout l) {
        for (int bz = -Schatz.SICHT; bz < Schatz.SICHT; bz++) {
            for (int bx = -Schatz.SICHT; bx < Schatz.SICHT; bx++) {
                if (!StadtLayout.imBereich(bx, bz) || l.feld(bx, bz) != Feld.GRAS || l.oben(bx, bz) != StadtLayout.Boden.PFAD) continue;
                int x = (int) Math.floor(Schatz.pixel(bx + 0.5));
                int y = (int) Math.floor(Schatz.pixel(bz + 0.5));
                if (x < 0 || y < 0 || x >= N || y >= N || feld[y * N + x] != Feld.GRAS) continue;
                img[y * N + x] = WEG;
            }
        }
    }

    private static void baeume(int[] img, StadtLayout l) {
        boolean[] belegt = new boolean[N * N];
        for (StadtLayout.Baum b : l.baeume()) {
            int x = mitte(b.x());
            int y = mitte(b.z());
            if (x < 3 || y < 3 || x >= N - 3 || y >= N - 3) continue;
            boolean frei = true;
            for (int dy = -1; dy <= 2 && frei; dy++) {
                for (int dx = -1; dx <= 1 && frei; dx++) frei = !belegt[(y + dy) * N + x + dx];
            }
            if (!frei) continue;
            int krone = switch (b.art()) {
                case KIRSCHE -> KIRSCHE;
                case BIRKE, AZALEE -> BAUM_HELL;
                case DUNKELEICHE, FICHTE, HOHE_FICHTE -> BAUM_DUNKEL;
                default -> BAUM;
            };
            int hell = b.art() == StadtLayout.Baumart.KIRSCHE ? 0xFFF3C6D6 : BAUM_HELL;
            boolean spitz = b.art() == StadtLayout.Baumart.FICHTE || b.art() == StadtLayout.Baumart.HOHE_FICHTE;
            if (spitz) {
                setze(img, belegt, x, y - 1, krone);
                for (int dx = -1; dx <= 1; dx++) setze(img, belegt, x + dx, y, krone);
                for (int dx = -1; dx <= 1; dx++) setze(img, belegt, x + dx, y + 1, krone);
            } else {
                setze(img, belegt, x, y - 1, krone);
                setze(img, belegt, x - 1, y, krone);
                setze(img, belegt, x, y, krone);
                setze(img, belegt, x + 1, y, krone);
                setze(img, belegt, x, y + 1, krone);
                setze(img, belegt, x - 1, y - 1, hell);
            }
            setze(img, belegt, x, y + 2, STAMM);
        }
    }

    private static void setze(int[] img, boolean[] belegt, int x, int y, int c) {
        if (x < 0 || y < 0 || x >= N || y >= N) return;
        img[y * N + x] = c;
        belegt[y * N + x] = true;
    }

    private static void bruecken(int[] img, StadtLayout l) {
        for (StadtLayout.Bruecke b : l.bruecken()) {
            int x1 = mitte(Math.min(b.x1(), b.x2())) - 1;
            int x2 = mitte(Math.max(b.x1(), b.x2())) + 1;
            int y = mitte(b.z());
            for (int x = x1; x <= x2; x++) {
                punkt(img, x, y - 1, TINTE);
                punkt(img, x, y, BRETT);
                punkt(img, x, y + 1, TINTE);
            }
        }
    }

    // ---- Häuser, Spur, Kreuz ----------------------------------------------------------------------

    /** Ein Häuschen von vorn: Dach, Wand, Tür und Tintenrand. Das eigene Haus ist größer. */
    static void haeuschen(int[] img, int cx, int cy, boolean eigenes) {
        int b = eigenes ? 3 : 2;
        int dach = eigenes ? DACH : NACHBAR_DACH;
        int oben = cy - b - 1;
        // Dach als Treppe von der Spitze nach außen
        for (int r = 0; r <= b; r++) {
            for (int dx = -r; dx <= r; dx++) punkt(img, cx + dx, oben + r, dach);
            punkt(img, cx - r - 1, oben + r, TINTE);
            punkt(img, cx + r + 1, oben + r, TINTE);
        }
        punkt(img, cx, oben - 1, TINTE);
        for (int dx = -b - 1; dx <= b + 1; dx++) punkt(img, cx + dx, oben + b + 1, TINTE); // Traufe
        int wandOben = oben + b + 2;
        int wandUnten = cy + b;
        for (int y = wandOben; y <= wandUnten; y++) {
            for (int dx = -b; dx <= b; dx++) punkt(img, cx + dx, y, WAND);
            punkt(img, cx - b - 1, y, TINTE);
            punkt(img, cx + b + 1, y, TINTE);
        }
        for (int dx = -b - 1; dx <= b + 1; dx++) punkt(img, cx + dx, wandUnten + 1, TINTE);
        for (int y = wandUnten - (eigenes ? 2 : 1); y <= wandUnten; y++) punkt(img, cx, y, TUER);
        if (eigenes) {
            punkt(img, cx - 2, wandOben + 1, WASSER); // Fenster
            punkt(img, cx + 2, wandOben + 1, WASSER);
        }
    }

    /** Gepunktete Spur von der Haustür zum Kreuz (nicht über Haus und Kreuz). */
    static void spur(int[] img, int x0, int y0, int x1, int y1, int hx, int hy) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int x = x0;
        int y = y0;
        int schritt = 0;
        while (true) {
            boolean amKreuz = Math.abs(x - x1) <= 5 && Math.abs(y - y1) <= 5;
            boolean amHaus = Math.abs(x - hx) <= 5 && y >= hy - 6 && y <= hy + 4;
            if (!amKreuz && !amHaus && schritt % 4 < 2) punkt(img, x, y, SPUR);
            if (x == x1 && y == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y += sy;
            }
            schritt++;
        }
    }

    /** Das rote Kreuz, zwei Pixel breit mit dunklem Rand; ausgegraben blass und eingekreist. */
    static void kreuz(int[] img, int cx, int cy, boolean gefunden) {
        boolean[] teil = new boolean[N * N];
        for (int d = -3; d <= 3; d++) {
            for (int[] p : new int[][]{{cx + d, cy + d}, {cx + d + 1, cy + d}, {cx + d, cy - d}, {cx + d + 1, cy - d}}) {
                if (p[0] >= 0 && p[1] >= 0 && p[0] < N && p[1] < N) teil[p[1] * N + p[0]] = true;
            }
        }
        for (int y = Math.max(0, cy - 6); y <= Math.min(N - 1, cy + 6); y++) {
            for (int x = Math.max(0, cx - 6); x <= Math.min(N - 1, cx + 7); x++) {
                int i = y * N + x;
                if (teil[i]) {
                    img[i] = gefunden ? KREUZ_BLASS : KREUZ;
                    continue;
                }
                boolean nachbar = false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    if (nx >= 0 && ny >= 0 && nx < N && ny < N && teil[ny * N + nx]) nachbar = true;
                }
                if (nachbar && !gefunden) img[i] = KREUZ_RAND;
            }
        }
        if (gefunden) {
            for (int y = cy - 8; y <= cy + 8; y++) {
                for (int x = cx - 8; x <= cx + 9; x++) {
                    double r = Math.hypot(x - cx - 0.5, y - cy);
                    if (Math.abs(r - 6.5) < 0.6) punkt(img, x, y, TINTE);
                }
            }
        }
    }

    // ---- Windrose, Titel, Rand --------------------------------------------------------------------

    static void windrose(int[] img, int cx, int cy) {
        for (int d = 1; d <= 6; d++) punkt(img, cx, cy - d, d <= 4 ? TINTE : SPUR);   // Norden, Spitze rot
        punkt(img, cx - 1, cy - 4, TINTE);
        punkt(img, cx + 1, cy - 4, TINTE);
        for (int d = 1; d <= 4; d++) {
            punkt(img, cx, cy + d, TINTE);
            punkt(img, cx - d, cy, TINTE);
            punkt(img, cx + d, cy, TINTE);
        }
        for (int d = 1; d <= 2; d++) {                                                   // Zwischenrichtungen
            punkt(img, cx - d, cy - d, RAND);
            punkt(img, cx + d, cy - d, RAND);
            punkt(img, cx - d, cy + d, RAND);
            punkt(img, cx + d, cy + d, RAND);
        }
        punkt(img, cx, cy, SPUR);
        schreiben(img, cx - 2, cy - 15, "N", TINTE);
    }

    /** Ein Band unten mit dem Namen der Stadt (so viel, wie draufpasst). */
    static void titel(int[] img, String roh) {
        String t = lesbar(roh);
        MapFont f = MinecraftFont.Font;
        while (t.length() > 1 && f.getWidth(t) > 96) t = t.substring(0, t.length() - 1);
        t = t.strip();
        if (t.isEmpty()) return;
        int w = f.getWidth(t);
        int x1 = (N - w) / 2 - 5;
        int x2 = x1 + w + 9;
        int y1 = N - 16;
        int y2 = N - 5;
        for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
                boolean kante = y == y1 || y == y2 || x == x1 || x == x2;
                punkt(img, x, y, kante ? TINTE : PAPIER_HELL);
            }
        }
        // Bandenden, schräg eingeschnitten
        for (int y = y1 + 2; y <= y2 - 2; y++) {
            int tief = 2 - Math.abs(y - (y1 + y2) / 2) / 2;
            for (int d = 1; d <= 3; d++) {
                punkt(img, x1 - d, y, d <= tief ? PAPIER_FLECK : img[y * N + Math.max(0, x1 - d)]);
                punkt(img, x2 + d, y, d <= tief ? PAPIER_FLECK : img[y * N + Math.min(N - 1, x2 + d)]);
            }
        }
        schreiben(img, x1 + 5, y1 + 2, t, TINTE);
    }

    /** Nur Zeichen, die die Kartenschrift kennt ("ß" wird "ss"). */
    static String lesbar(String s) {
        if (s == null) return "";
        MapFont f = MinecraftFont.Font;
        StringBuilder out = new StringBuilder();
        for (char ch : s.replace("ß", "ss").toCharArray()) {
            if (f.getChar(ch) != null) out.append(ch);
        }
        return out.toString();
    }

    static void schreiben(int[] img, int x, int y, String text, int farbe) {
        MapFont f = MinecraftFont.Font;
        for (char ch : text.toCharArray()) {
            MapFont.CharacterSprite s = f.getChar(ch);
            if (s == null) continue;
            for (int r = 0; r < s.getHeight(); r++) {
                for (int c = 0; c < s.getWidth(); c++) {
                    if (s.get(r, c)) punkt(img, x + c, y + r, farbe);
                }
            }
            x += s.getWidth() + 1;
        }
    }

    /** Eingerissener Rand: außen durchsichtig, dann eine dunkle Kante und ein vergilbter Streifen. */
    private static void rand(int[] img) {
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                int d = Math.min(Math.min(x, y), Math.min(N - 1 - x, N - 1 - y));
                if (d > 9) continue;
                double riss = 1.2 + 2.3 * rauschen(x, y);
                int i = y * N + x;
                if (d < riss) img[i] = DURCHSICHTIG;
                else if (d < riss + 1) img[i] = RAND;
                else if (d < riss + 3.5 && img[i] != TINTE) img[i] = mischen(img[i], VERGILBT, d < riss + 2 ? 0.45 : 0.25);
            }
        }
    }

    /** Glattes Rauschen entlang des Rands (0 bis 1), damit der Riss nicht zufällig flimmert. */
    static double rauschen(int x, int y) {
        int d = Math.min(Math.min(x, y), Math.min(N - 1 - x, N - 1 - y));
        int t;
        int seite;
        if (d == y) {
            t = x;
            seite = 0;
        } else if (d == N - 1 - y) {
            t = x;
            seite = 1;
        } else if (d == x) {
            t = y;
            seite = 2;
        } else {
            t = y;
            seite = 3;
        }
        double u = t / 5.0;
        int a = (int) Math.floor(u);
        double f = u - a;
        f = f * f * (3 - 2 * f);
        double w0 = (hash(a, seite * 101) % 1000) / 1000.0;
        double w1 = (hash(a + 1, seite * 101) % 1000) / 1000.0;
        return w0 + (w1 - w0) * f;
    }

    // ---- Hilfen -----------------------------------------------------------------------------------

    private static void punkt(int[] img, int x, int y, int c) {
        if (x >= 0 && y >= 0 && x < N && y < N) img[y * N + x] = c;
    }

    static int hash(int x, int y) {
        int h = x * 0x45D9F3B ^ y * 0x119DE1F3;
        h = (h ^ (h >>> 16)) * 0x45D9F3B;
        h ^= h >>> 16;
        return h & 0x7FFFFFFF;
    }

    static int mischen(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
