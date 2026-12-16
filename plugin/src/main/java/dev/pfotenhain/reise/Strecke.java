package dev.pfotenhain.reise;

import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.StadtLayout;

/**
 * Ein Gleis an einem Bahnhof, rein rechnerisch (Weltkoordinaten): Hier hält der Sitzplatz im Wagen, in
 * diese Richtung fährt der Zug (genau entlang x oder z), so weit reicht das Gleis hinter und vor dem
 * Halt, und hier steigt man aus.
 *
 * @param haltX       Sitzplatz beim Halt (Mitte des Gleises)
 * @param haltZ       Sitzplatz beim Halt
 * @param schiene     Oberkante der Schienen (y)
 * @param richtungX   Fahrtrichtung: genau einer der beiden Werte ist 1 oder -1, der andere 0
 * @param richtungZ   Fahrtrichtung
 * @param zurueck     so viele Blöcke reicht das Gleis hinter dem Halt
 * @param voraus      so viele Blöcke reicht es vor dem Halt
 * @param ausstiegX   wo man aussteigt (Füße)
 * @param ausstiegY   wo man aussteigt
 * @param ausstiegZ   wo man aussteigt
 * @param ausstiegBlick wohin man nach dem Aussteigen schaut (Gierwinkel)
 * @param seitenblick beim Einsteigen um so viele Grad zur Seite schauen, zum Ort hin (positiv: rechts)
 */
public record Strecke(double haltX, double haltZ, double schiene, int richtungX, int richtungZ,
                      double zurueck, double voraus, double ausstiegX, double ausstiegY, double ausstiegZ,
                      float ausstiegBlick, float seitenblick) {

    /** Die Schiene ist ein Sechzehntel Block hoch: Darauf stehen die Räder. */
    public static final double SCHIENE = 1 / 16.0;
    /** Hier hält der Sitzplatz am Bahnhof einer Stadt (x relativ zur Mitte): neben dem Bahnhofsdach. */
    public static final int STADT_HALT_X = 4;

    public Strecke {
        if (Math.abs(richtungX) + Math.abs(richtungZ) != 1) {
            throw new IllegalArgumentException(T.t("Ein Gleis verläuft genau entlang x oder z: {0}, {1}", richtungX, richtungZ));
        }
    }

    /**
     * Das Gleis am Bahnhof einer Stadt: Es läuft am Nordrand von Westen nach Osten. Der Zug hält mit dem
     * Wagen östlich vom Bahnhofsdach; man steigt nach Süden auf den Bahnsteig aus und schaut in die Stadt.
     */
    public static Strecke stadt(int mitteX, int mitteZ) {
        double x = mitteX + STADT_HALT_X + 0.5;
        double z = mitteZ + StadtLayout.GLEIS + 0.5;
        return new Strecke(x, z, StadtLayout.OBEN + 1 + SCHIENE, 1, 0,
                x - (mitteX - StadtLayout.HALB), (mitteX + StadtLayout.HALB + 1) - x,
                x, StadtLayout.OBEN + 1, z + 2, 0f, 30f);
    }

    /**
     * Das Gleis der Lindengasse: Es läuft westlich vom Bahnsteig von Norden nach Süden. Der Wagen hält
     * auf Höhe der Bahnhofstür; man steigt nach Osten auf den Bahnsteig aus und schaut zum Bahnhof.
     */
    public static Strecke lindengasse() {
        double x = LindengasseLayout.GLEIS + 0.5;
        double z = 0.5;
        return new Strecke(x, z, LindengasseLayout.BODEN + 1 + SCHIENE, 0, 1,
                z + LindengasseLayout.R, LindengasseLayout.GRENZE - 2 - z,
                LindengasseLayout.GLEIS + 3.5, LindengasseLayout.BODEN + 1, z, -90f, -30f);
    }

    /** Gierwinkel der Fahrtrichtung (wie in Minecraft: 0 Süden, -90 Osten, 90 Westen, 180 Norden). */
    public float blick() {
        return (float) Math.toDegrees(Math.atan2(-richtungX, richtungZ));
    }

    /**
     * Ein Punkt im Zug in der Welt: {@code vomHalt} Blöcke vor (positiv) oder hinter (negativ) dem Halt,
     * dazu der Punkt im Zug ab dem Sitzplatz (links, oben, vorn) mit dem Sitz {@code sitz} Blöcke über
     * der Schiene. Ergebnis: {x, y, z}.
     */
    public double[] punkt(double vomHalt, double sitz, double links, double oben, double vorn) {
        double weit = vomHalt + vorn;
        return new double[]{haltX + richtungX * weit + richtungZ * links, schiene + sitz + oben,
                haltZ + richtungZ * weit - richtungX * links};
    }
}
