package dev.pfotenhain.stadt;

import java.util.List;

/**
 * Das Zimmer eines Nachbarn, rein rechnerisch. Von außen ist das Häuschen klein (innen 3 × 3 Blöcke),
 * hinter der Haustür liegt ein Zimmer mit 7 × 7 Blöcken: tief unter dem Grundstück im Stein, wie die
 * Innenräume des eigenen Hauses. Alle Lagen sind relativ zur Mitte des Grundstücks; y = 0 ist der Boden
 * des Zimmers (in der Welt {@link #Y}), die Luft reicht von y = 1 bis 4. Den Plan zum Bauen gibt es in
 * {@link Bauplan#nachbarZimmer()}, das Häuschen darüber in {@link Bauplan#bewohnerHaus()}.
 *
 * <pre>
 *   Norden        x: -3 -2 -1  0  1  2  3
 *   z = -3          Bk Lm  .  .  .  .  Hb      Bk/Bf Bett (Kopf, Fuß), Lm Lieblingsmöbel, Hb Hobby
 *   z = -2          Bf  .  .  .  .  .  .
 *   z = -1          Bk' .  .  .  .  .  .      Bk' Bettkante (hier steigt man ins Bett)
 *   z =  0          .  .  .  St  .  .  .      St Stehplatz, darüber das Licht
 *   z =  3          .  .  .  E   .  .  .      E Eingang, südlich davon die Tür
 * </pre>
 */
public final class Nachbarzimmer {

    /** Höhe des Zimmerbodens in der Welt: tief im Stein, unter den Innenräumen der Häuser (die ab y = 17 liegen). */
    public static final int Y = 6;
    /**
     * Fassung der Zimmer. Häuschen mit einer älteren Fassung (0 = noch ganz ohne Zimmer, Version 1.0)
     * baut Bruno beim nächsten Besuch in der Stadt um.
     */
    public static final int FASSUNG = 1;
    /** Halbe Innenbreite: Das Zimmer ist 7 × 7 Blöcke groß. */
    public static final int HALB = 3;
    /** Innenhöhe in Blöcken. */
    public static final int HOEHE = 4;
    /** Halbe Breite des Plans samt Wänden und Ausblick. */
    public static final int RAND = HALB + 2;

    /** Eine Lage relativ zur Mitte des Grundstücks und zum Zimmerboden. */
    public record Pos(int x, int y, int z) {
        public Pos plus(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }
    }

    /** Wo man nach dem Hereinkommen steht: vor der Tür, mit Blick ins Zimmer (nach Norden). */
    public static final Pos EINGANG = new Pos(0, 1, 3);
    /** Die Tür nach draußen (unterer Teil). */
    public static final Pos TUER = new Pos(0, 1, 4);
    /** Kopfende des Betts (das Bett zeigt nach Norden). */
    public static final Pos BETT_KOPF = new Pos(-3, 1, -3);
    /** Fußende des Betts. */
    public static final Pos BETT_FUSS = new Pos(-3, 1, -2);
    /** Hier steigt der Nachbar ins Bett (südlich vom Fußende). */
    public static final Pos BETTKANTE = new Pos(-3, 1, -1);
    /** Der Hobby-Block des Charakters (Werkbank, Plattenspieler …) in der Nordostecke. */
    public static final Pos HOBBY = new Pos(3, 1, -3);
    /** Der Platz fürs Lieblingsmöbel: neben dem Kopfende an der Nordwand, Vorderseite ins Zimmer. */
    public static final Pos LIEBLINGSPLATZ = new Pos(-2, 1, -3);
    /** Drehung des Lieblingsmöbels (0 = Vorderseite nach Süden, siehe {@code Raster}). */
    public static final int LIEBLINGSDREHUNG = 0;
    /** Hier steht der Nachbar, wenn er wach zu Hause ist. */
    public static final Pos STEHPLATZ = new Pos(0, 1, 0);
    /** Hier empfängt der Nachbar Besuch: zwei Schritte vor der Tür, Blick zur Tür. */
    public static final Pos EMPFANG = new Pos(0, 1, 1);
    /** Das Licht unter der Decke: hell, solange jemand wach ist, nachts nur ein Schimmer. */
    public static final Pos LICHT = new Pos(0, HOEHE, 0);
    /** Die Fenster (jeweils der untere von zwei Blöcken): Nord-, West- und Ostwand. */
    public static final List<Pos> FENSTER = List.of(new Pos(0, 2, -HALB - 1), new Pos(-HALB - 1, 2, 0), new Pos(HALB + 1, 2, 0));
    /** Felder, die zum Gehen frei bleiben müssen (Eingang, Empfang, Stehplatz, Bettkante). */
    public static final List<Pos> FREI = List.of(EINGANG, EMPFANG, STEHPLATZ, BETTKANTE);

    /** Lichtstärke unter der Decke, solange der Nachbar wach zu Hause ist. */
    public static final int LICHT_WACH = 12;
    /** … und während er schläft oder unterwegs ist: ein Schimmer wie Mondlicht. */
    public static final int LICHT_NACHT = 4;

    private Nachbarzimmer() {
    }

    /** Liegt die Lage in der Luft des Zimmers (dort, wo man herumlaufen und Möbel stellen kann)? */
    public static boolean innen(int x, int y, int z) {
        return Math.abs(x) <= HALB && Math.abs(z) <= HALB && y >= 1 && y <= HOEHE;
    }

    /** Gehört die Lage zum Zimmer samt Wänden, Boden, Decke und Ausblick? */
    public static boolean imBereich(int x, int y, int z) {
        return Math.abs(x) <= RAND && Math.abs(z) <= RAND && y >= 0 && y <= HOEHE + 1;
    }

    /** Kann man auf diesem Feld (Boden des Zimmers) stehen, wenn keine Möbel im Weg sind? Bett und Hobby-Block nicht. */
    public static boolean begehbar(int x, int z) {
        if (!innen(x, 1, z)) return false;
        if (x == BETT_KOPF.x() && (z == BETT_KOPF.z() || z == BETT_FUSS.z())) return false;
        return x != HOBBY.x() || z != HOBBY.z();
    }

    /** Liegt eine Weltposition (Block-y) im Bereich eines Nachbarzimmers (unabhängig von x und z)? */
    public static boolean inZimmerHoehe(int weltY) {
        return weltY >= Y && weltY <= Y + HOEHE + 1;
    }

    /** Die Nordwest-Ecke des Plans relativ zur Mitte des Grundstücks. */
    public static int ecke() {
        return -RAND;
    }

    /**
     * Blickrichtung (yaw) eines Liegenden im Bett: so, wie Minecraft Schlafende in einem Bett mit
     * Kopfende im Norden zeigt (ohne Bett nimmt es die Körperdrehung).
     */
    public static final float SCHLAF_YAW = 270f;
    /** So weit liegen die Füße eines Schlafenden von der Mitte des Kopfendes entfernt (Richtung Fußende). */
    public static final double SCHLAF_VERSATZ = 1.52;
    /** So hoch liegt man im Bett über dem Zimmerboden (wie in Minecraft: 0,6875 über dem Bettblock). */
    public static final double SCHLAF_HOEHE = 1.6875;
}
