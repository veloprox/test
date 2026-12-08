package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.Bauplan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Das eigene Haus von außen, je nach Ausbaustufe: 7, 9 oder 11 Blöcke breit, ab dem Dachboden mit
 * zwei Stockwerken, Satteldach mit Schornstein, Tür nach Süden. Mit jeder Stufe kommt etwas dazu:
 * Laternen, Hecken, Vordach, Blumenkästen, Fensterläden, Steinsockel und Wetterfahne.
 *
 * <p>Innen ist das Haus hohl, hinter den Fenstern hängen Vorhänge: Die Haustür führt in die
 * {@link Raumplan Innenräume} tief unter dem Haus. Der Plan ist um einen Block Dachüberstand größer
 * als das Haus; die Tür liegt in der Mitte der Südwand.
 */
public final class Fassade {

    private Fassade() {
    }

    /** Größe des Plans (Haus plus Dachüberstand) für eine Stufe. */
    public static int planBreite(Hausstufe s) {
        return s.breite() + 2;
    }

    /** Tür relativ zur Hausmitte: x = 0, z = halbe Breite (Südwand), y = 1 über dem Boden. */
    public static int tuerZ(Hausstufe s) {
        return s.breite() / 2;
    }

    public static Bauplan plan(Hausstufe s) {
        int w = s.breite();
        int n = w + 2;
        int c = n / 2;
        boolean zwei = s.zweiStockwerke();
        int wandOben = zwei ? 7 : 3;
        int dachUnten = wandOben + 1;
        int first = dachUnten + c;
        int hoehe = first + 2;
        char[][][] g = new char[hoehe][n][n];
        for (char[][] schicht : g) {
            for (char[] reihe : schicht) java.util.Arrays.fill(reihe, ' ');
        }
        int stufe = s.nummer();

        // Fundament und Boden
        for (int z = 1; z <= n - 2; z++) {
            for (int x = 1; x <= n - 2; x++) g[0][z][x] = ring(x, z, n) ? 'F' : 'P';
        }
        // Wände, innen hohl
        for (int y = 1; y <= wandOben; y++) {
            for (int z = 1; z <= n - 2; z++) {
                for (int x = 1; x <= n - 2; x++) {
                    if (!ring(x, z, n)) {
                        g[y][z][x] = '.';
                    } else if (ecke(x, z, n)) {
                        g[y][z][x] = 'L';
                    } else if (zwei && y == 4) {
                        g[y][z][x] = 'B';
                    } else if (stufe >= Hausstufe.KELLER.nummer() && y == 1) {
                        g[y][z][x] = 'S';
                    } else {
                        g[y][z][x] = 'W';
                    }
                }
            }
        }
        // Tür
        g[1][n - 2][c] = 'D';
        g[2][n - 2][c] = 'd';

        // Fenster mit Vorhang dahinter
        int vorne = w == 11 ? 3 : 2;
        int sonst = w == 7 ? 1 : w == 9 ? 2 : 3;
        List<int[]> vorneFenster = new ArrayList<>();
        for (int y : zwei ? new int[]{2, 6} : new int[]{2}) {
            for (int o : new int[]{-vorne, vorne}) {
                fenster(g, c + o, y, n - 2, 'G', c + o, n - 3);
                vorneFenster.add(new int[]{c + o, y});
            }
            if (y == 6) {
                fenster(g, c, y, n - 2, 'G', c, n - 3);
                vorneFenster.add(new int[]{c, y});
            }
            for (int o : new int[]{-sonst, sonst}) {
                fenster(g, c + o, y, 1, 'G', c + o, 2);
                fenster(g, 1, y, c + o, 'I', 2, c + o);
                fenster(g, n - 2, y, c + o, 'I', n - 3, c + o);
            }
        }

        // Satteldach (First von Norden nach Süden), Giebel vorne und hinten
        for (int k = 0; k <= c; k++) {
            int y = dachUnten + k;
            for (int z = 0; z < n; z++) {
                if (k == c) {
                    g[y][z][c] = 'R';
                    continue;
                }
                boolean giebel = z == 1 || z == n - 2;
                g[y][z][k] = 'r';
                g[y][z][n - 1 - k] = 'l';
                for (int x = k + 1; x <= n - 2 - k; x++) {
                    boolean rand = x == k + 1 || x == n - 2 - k;
                    g[y][z][x] = giebel ? 'W' : rand ? 'Q' : '.';
                }
            }
        }
        // Giebelfenster vorne (ab dem Haus)
        if (stufe >= Hausstufe.HAUS.nummer()) fenster(g, c, dachUnten + 1, n - 2, 'G', c, n - 3);

        // Schornstein an der Ostwand, oben ein Lagerfeuer für den Rauch
        for (int y = 1; y <= first; y++) g[y][2][n - 2] = 'Z';
        g[first + 1][2][n - 2] = 'f';

        // Laternen neben der Tür
        if (stufe >= Hausstufe.HAUS.nummer()) {
            for (int x : new int[]{c - 1, c + 1}) {
                g[1][n - 1][x] = 'p';
                g[2][n - 1][x] = 't';
            }
        }
        // Hecken vor dem Haus
        if (stufe >= Hausstufe.GROSSES_HAUS.nummer()) {
            for (int x = 1; x <= n - 2; x++) {
                if (Math.abs(x - c) >= 2) g[1][n - 1][x] = 'h';
            }
        }
        // Vordach über der Tür
        if (stufe >= Hausstufe.HINTERZIMMER.nummer()) {
            for (int x = c - 1; x <= c + 1; x++) g[3][n - 1][x] = 'n';
        }
        // Blumenkästen unter den Seitenfenstern
        if (stufe >= Hausstufe.WESTZIMMER.nummer()) {
            for (int y : zwei ? new int[]{1, 5} : new int[]{1}) {
                for (int o : new int[]{-sonst, sonst}) {
                    g[y][c + o][0] = 'b';
                    g[y][c + o][n - 1] = 'b';
                }
            }
        }
        // Fensterläden an den Fenstern vorne
        if (stufe >= Hausstufe.OSTZIMMER.nummer()) {
            for (int[] f : vorneFenster) {
                for (int x : new int[]{f[0] - 1, f[0] + 1}) {
                    if (g[f[1]][n - 1][x] == ' ') g[f[1]][n - 1][x] = 'k';
                }
            }
        }
        // Wetterfahne auf dem First über dem Giebel
        if (stufe >= Hausstufe.KELLER.nummer()) g[first + 1][n - 2][c] = 'X';

        List<List<String>> schichten = new ArrayList<>();
        for (char[][] schicht : g) {
            List<String> reihen = new ArrayList<>();
            for (char[] reihe : schicht) reihen.add(new String(reihe));
            schichten.add(reihen);
        }
        return new Bauplan("haus-" + stufe, palette(), schichten);
    }

    private static boolean ring(int x, int z, int n) {
        return x == 1 || x == n - 2 || z == 1 || z == n - 2;
    }

    private static boolean ecke(int x, int z, int n) {
        return (x == 1 || x == n - 2) && (z == 1 || z == n - 2);
    }

    private static void fenster(char[][][] g, int x, int y, int z, char scheibe, int vx, int vz) {
        g[y][z][x] = scheibe;
        g[y][vz][vx] = 'V';
    }

    private static Map<Character, String> palette() {
        Map<Character, String> p = new HashMap<>();
        p.put('F', "minecraft:stone_bricks");
        p.put('P', "minecraft:spruce_planks");
        p.put('L', "minecraft:spruce_log");
        p.put('W', "minecraft:{wand}_planks");
        p.put('B', "minecraft:stripped_spruce_wood");
        p.put('S', "minecraft:mossy_stone_bricks");
        p.put('G', "minecraft:glass_pane[east=true,west=true]");
        p.put('I', "minecraft:glass_pane[north=true,south=true]");
        p.put('V', "minecraft:white_wool");
        p.put('D', "minecraft:spruce_door[half=lower,facing=north,hinge=left]");
        p.put('d', "minecraft:spruce_door[half=upper,facing=north,hinge=left]");
        p.put('r', "minecraft:{dach}_stairs[facing=east]");
        p.put('l', "minecraft:{dach}_stairs[facing=west]");
        p.put('Q', "minecraft:{dach}_planks");
        p.put('R', "minecraft:{dach}_slab[type=bottom]");
        p.put('n', "minecraft:{dach}_slab[type=top]");
        p.put('Z', "minecraft:bricks");
        p.put('f', "minecraft:campfire[lit=true,signal_fire=false]");
        p.put('p', "minecraft:spruce_fence");
        p.put('t', "minecraft:lantern[hanging=false]");
        p.put('h', "minecraft:azalea_leaves[persistent=true]");
        p.put('b', "minecraft:flowering_azalea_leaves[persistent=true]");
        p.put('k', "minecraft:{dach}_trapdoor[facing=south,half=bottom,open=true]");
        p.put('X', "minecraft:lightning_rod[facing=up]");
        return p;
    }

    /** Alle Pläne (für die Prüfung der Blöcke beim Serverstart). */
    public static List<Bauplan> alle() {
        List<Bauplan> alle = new ArrayList<>();
        for (Hausstufe s : Hausstufe.values()) alle.add(plan(s));
        return alle;
    }
}
