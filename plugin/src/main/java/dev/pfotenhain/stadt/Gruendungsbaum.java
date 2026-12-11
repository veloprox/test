package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Der Gründungsbaum: ein Ableger der alten Linde aus der Lindengasse, den Mira bei der Gründung mitten
 * auf den Dorfplatz pflanzt (Städte ab Fassung 2). Gegossen wird einmal am Tag mit der Gießkanne; nach
 * genug Tagen wächst er eine Stufe weiter, vom Setzling bis zur prächtigen Linde.
 *
 * <p>Jede Stufe ist ein fester Bauplan, je Stadt ein wenig anders (die Krone franst nach dem Startwert
 * der Stadt aus). Eine neue Stufe ersetzt die alte: Was nur zur alten gehörte, verschwindet, was neu
 * ist, wächst dazu. Unten bleibt rund um den Stamm Platz: Bis zur Höhe der Laternen auf dem Dorfplatz
 * steht nichts weiter als einen Block vom Stamm entfernt.</p>
 */
public final class Gruendungsbaum {

    /** Ab so vielen Tagen mit Gießen hat der Baum die Stufe (Index). */
    static final int[] PFLEGE = {0, 1, 3, 6, 10, 15};
    public static final int STUFEN = PFLEGE.length;
    /** So weit reicht der Baum höchstens: waagrecht vom Stamm aus und nach oben. */
    public static final int RADIUS = 6;
    public static final int HOEHE = 16;

    static final String SETZLING = "minecraft:oak_sapling[stage=0]";
    static final String STAMM = "minecraft:oak_log[axis=y]";
    static final String AST_X = "minecraft:oak_log[axis=x]";
    static final String AST_Z = "minecraft:oak_log[axis=z]";
    static final String WURZEL = "minecraft:oak_wood[axis=y]";
    static final String LAUB = "minecraft:oak_leaves[persistent=true]";

    private static final String[] NAMEN = {T.k("ein Setzling"), T.k("ein Bäumchen"), T.k("ein junger Baum"), T.k("ein Baum"),
            T.k("ein großer Baum"), T.k("eine prächtige Linde")};

    /** Ein Block relativ zum Fuß des Stamms (y = 0 ist der erste Block über dem Boden). */
    public record Pos(int x, int y, int z) {
    }

    private Gruendungsbaum() {
    }

    /** Die Stufe nach so vielen Tagen mit Gießen. */
    public static int stufe(int pflege) {
        int s = 0;
        for (int i = 0; i < STUFEN; i++) {
            if (pflege >= PFLEGE[i]) s = i;
        }
        return s;
    }

    /** Wie viele Tage Gießen noch bis zur nächsten Stufe fehlen (0 = ausgewachsen). */
    public static int fehlt(int pflege) {
        int s = stufe(pflege);
        return s + 1 >= STUFEN ? 0 : PFLEGE[s + 1] - pflege;
    }

    /** Name der Stufe mit Artikel in der eingestellten Sprache („ein Bäumchen“). */
    public static String name(int stufe) {
        return T.t(NAMEN[Math.max(0, Math.min(STUFEN - 1, stufe))]);
    }

    /** Alle Blöcke einer Stufe; dieselbe Stufe mit demselben Startwert ergibt immer denselben Baum. */
    public static Map<Pos, String> bloecke(int stufe, long seed) {
        Map<Pos, String> b = new LinkedHashMap<>();
        switch (Math.max(0, Math.min(STUFEN - 1, stufe))) {
            case 0 -> b.put(new Pos(0, 0, 0), SETZLING);
            case 1 -> {
                stamm(b, 1);
                for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.put(new Pos(d[0], 2, d[1]), LAUB);
                b.put(new Pos(0, 3, 0), LAUB);
            }
            case 2 -> {
                stamm(b, 2);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.putIfAbsent(new Pos(d[0], 2, d[1]), LAUB);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) b.putIfAbsent(new Pos(dx, 3, dz), LAUB);
                }
                for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.putIfAbsent(new Pos(d[0], 4, d[1]), LAUB);
            }
            case 3 -> {
                stamm(b, 5);
                SplittableRandom r = zufall(seed, 3);
                kugel(b, 0, 5, 0, 2.5, 2.4, 1.8, 3, r);
            }
            case 4 -> {
                stamm(b, 7);
                for (int i = 1; i <= 2; i++) {
                    b.put(new Pos(i, 3 + i, 0), AST_X);
                    b.put(new Pos(-i, 4 + i, 0), AST_X);
                }
                SplittableRandom r = zufall(seed, 4);
                kugel(b, 0, 7, 0, 3.4, 3.2, 2.4, 4, r);
                kugel(b, 2, 6, 0, 2.1, 1.9, 1.6, 4, r);
                kugel(b, -2, 7, 0, 2.1, 1.9, 1.6, 4, r);
            }
            default -> {
                stamm(b, 11);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.put(new Pos(d[0], 0, d[1]), WURZEL);
                SplittableRandom r = zufall(seed, 5);
                // vier Äste, schräg nach oben und außen, an ihren Enden je ein Teil der Krone
                int[][] richtungen = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
                for (int i = 0; i < richtungen.length; i++) {
                    int[] d = richtungen[i];
                    int start = 5 + (i % 2);
                    for (int k = 1; k <= 3; k++) b.put(new Pos(d[0] * k, start + k - 1, d[1] * k), d[0] != 0 ? AST_X : AST_Z);
                    kugel(b, d[0] * 3, start + 4, d[1] * 3, 2.6, 2.2, 1.7, 6, r);
                }
                kugel(b, 0, 10, 0, 4.6, 4.2, 3.2, 6, r);
                kugel(b, 0, 13, 0, 2.6, 2.0, 2.0, 6, r);
                // ein paar Zweige hängen unter der Krone herab (nicht dort, wo man geht)
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        double d = Math.hypot(dx, dz);
                        if (d < 2.5 || r.nextDouble() > 0.35) continue;
                        for (int y = 6; y <= 8; y++) {
                            if (b.containsKey(new Pos(dx, y + 1, dz)) && !b.containsKey(new Pos(dx, y, dz))) {
                                b.put(new Pos(dx, y, dz), LAUB);
                                break;
                            }
                        }
                    }
                }
            }
        }
        return Collections.unmodifiableMap(b);
    }

    private static SplittableRandom zufall(long seed, int stufe) {
        return new SplittableRandom(seed * 0x9E3779B97F4A7C15L + stufe * 0x632BE59BD9B4E019L);
    }

    private static void stamm(Map<Pos, String> b, int oben) {
        for (int y = 0; y <= oben; y++) b.put(new Pos(0, y, 0), STAMM);
    }

    /**
     * Ein Teil der Krone: ein Ellipsoid um (cx, cy, cz) mit dem waagrechten Halbmesser rx, nach oben
     * gewölbter als nach unten (Linden tragen eine Kuppel). Am Rand fehlt hier und da ein Blatt, damit
     * die Krone nicht wie eine Kugel aus dem Baukasten aussieht. Unter {@code unten} wächst nichts.
     */
    private static void kugel(Map<Pos, String> b, int cx, int cy, int cz, double rx, double oben, double untenR, int unten,
                              SplittableRandom r) {
        int ix = (int) Math.ceil(rx);
        int iy = (int) Math.ceil(Math.max(oben, untenR));
        for (int y = cy - iy; y <= cy + iy; y++) {
            if (y < unten || y > HOEHE) continue;
            double ry = y >= cy ? oben : untenR;
            for (int x = cx - ix; x <= cx + ix; x++) {
                for (int z = cz - ix; z <= cz + ix; z++) {
                    if (Math.abs(x) > RADIUS || Math.abs(z) > RADIUS) continue;
                    int dx = x - cx;
                    int dz = z - cz;
                    double d = (dx * dx + dz * dz) / (rx * rx) + (double) (y - cy) * (y - cy) / (ry * ry);
                    if (d > 1.0) continue;
                    if (d > 0.7 && r.nextDouble() < 0.3) continue;
                    b.putIfAbsent(new Pos(x, y, z), LAUB);
                }
            }
        }
    }

    // ---- in der Welt --------------------------------------------------------------------------------

    /**
     * Setzt Stufe {@code neu} an die Stelle von Stufe {@code alt} (alt &lt; 0: nichts da). Ersetzt wird nur
     * Luft, Gras, Blumen, Schnee und Holz oder Laub des Baums selbst: Was Spieler gebaut haben, bleibt.
     * Nur im Hauptthread und mit geladenem Chunk.
     */
    public static void setzen(World w, int fx, int fy, int fz, int alt, int neu, long seed) {
        Map<Pos, String> vorher = alt < 0 ? Map.of() : bloecke(alt, seed);
        Map<Pos, String> nachher = bloecke(neu, seed);
        Map<String, BlockData> daten = new HashMap<>();
        for (Map.Entry<Pos, String> e : vorher.entrySet()) {
            if (nachher.containsKey(e.getKey())) continue;
            Block b = w.getBlockAt(fx + e.getKey().x(), fy + e.getKey().y(), fz + e.getKey().z());
            if (b.getType() == daten.computeIfAbsent(e.getValue(), Bukkit::createBlockData).getMaterial()) {
                b.setType(Material.AIR, false);
            }
        }
        for (Map.Entry<Pos, String> e : nachher.entrySet()) {
            Block b = w.getBlockAt(fx + e.getKey().x(), fy + e.getKey().y(), fz + e.getKey().z());
            if (ersetzbar(b)) b.setBlockData(daten.computeIfAbsent(e.getValue(), Bukkit::createBlockData), false);
        }
    }

    private static boolean ersetzbar(Block b) {
        Material m = b.getType();
        return m.isAir() || b.isReplaceable() || Tag.LEAVES.isTagged(m) || m == Material.OAK_LOG || m == Material.OAK_WOOD
                || m == Material.OAK_SAPLING;
    }
}
