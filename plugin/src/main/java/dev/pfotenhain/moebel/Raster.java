package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
/**
 * Das Raster der Möbel: Drehungen in Vierteln, rein rechnerisch. Drehung 0 heißt „Vorderseite nach
 * Süden“ (+z), jede weitere Stufe dreht im Uhrzeigersinn (von oben gesehen): 1 Westen, 2 Norden,
 * 3 Osten. Modelle sind ungedreht gezeichnet; der Anker ist der Block (0, 0, 0).
 */
public final class Raster {

    /** Himmelsrichtung der Vorderseite je Drehung. */
    private static final String[] RICHTUNG = {T.k("Süden"), T.k("Westen"), T.k("Norden"), T.k("Osten")};

    private Raster() {
    }

    /** Ein Block im Raster. */
    public record Pos(int x, int y, int z) {
        public Pos plus(Pos o) {
            return new Pos(x + o.x, y + o.y, z + o.z);
        }

        public Pos plus(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }

        public Pos oben() {
            return new Pos(x, y + 1, z);
        }

        public Pos unten() {
            return new Pos(x, y - 1, z);
        }

        /** Für Maps: alle drei Koordinaten in einer Zahl (wie in der Welt, y von -2048 bis 2047). */
        public long schluessel() {
            return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
        }
    }

    /**
     * Drehung für jemanden, der mit Blick {@code yaw} etwas aufstellt: Die Vorderseite zeigt zu ihm.
     * (Minecraft: yaw 0 schaut nach Süden, 90 nach Westen.)
     */
    public static int drehung(float yaw) {
        return Math.floorMod(Math.round(yaw / 90f) + 2, 4);
    }

    /** Richtung der Vorderseite als (dx, dz). */
    public static int[] vorne(int drehung) {
        return switch (Math.floorMod(drehung, 4)) {
            case 0 -> new int[]{0, 1};
            case 1 -> new int[]{-1, 0};
            case 2 -> new int[]{0, -1};
            default -> new int[]{1, 0};
        };
    }

    /** "Süden", "Westen" … */
    public static String richtung(int drehung) {
        return T.t(RICHTUNG[Math.floorMod(drehung, 4)]);
    }

    /** Drehung, deren Vorderseite in diese Richtung zeigt (für Wandbilder: weg von der Wand), sonst -1. */
    public static int drehungZu(int dx, int dz) {
        for (int d = 0; d < 4; d++) {
            int[] v = vorne(d);
            if (v[0] == dx && v[1] == dz) return d;
        }
        return -1;
    }

    /** Eine Zelle relativ zum Anker, gedreht. */
    public static Pos zelle(Pos p, int drehung) {
        int x = p.x();
        int z = p.z();
        for (int i = 0; i < Math.floorMod(drehung, 4); i++) {
            int alt = x;
            x = -z;
            z = alt;
        }
        return new Pos(x, p.y(), z);
    }

    /** Ein Punkt in Pixeln relativ zur Ecke des Ankerblocks, gedreht um die Mitte des Ankers. */
    public static Moebel.Punkt punkt(Moebel.Punkt p, int drehung) {
        double x = p.x();
        double z = p.z();
        for (int i = 0; i < Math.floorMod(drehung, 4); i++) {
            double alt = x;
            x = 16 - z;
            z = alt;
        }
        return new Moebel.Punkt(x, p.y(), z);
    }

    /** Ein Quader in einer Zelle (Pixel 0 bis 16), gedreht um die Mitte der Zelle. */
    public static Moebel.Box box(Moebel.Box b, int drehung) {
        double x1 = b.x1();
        double z1 = b.z1();
        double x2 = b.x2();
        double z2 = b.z2();
        for (int i = 0; i < Math.floorMod(drehung, 4); i++) {
            double nx1 = 16 - z2;
            double nx2 = 16 - z1;
            z1 = x1;
            z2 = x2;
            x1 = nx1;
            x2 = nx2;
        }
        return new Moebel.Box(x1, b.y1(), z1, x2, b.y2(), z2);
    }

    /** Blickrichtung (yaw) von jemandem, der auf dem Möbel sitzt: nach vorn. */
    public static float sitzBlick(int drehung) {
        return switch (Math.floorMod(drehung, 4)) {
            case 0 -> 0f;
            case 1 -> 90f;
            case 2 -> 180f;
            default -> -90f;
        };
    }
}
