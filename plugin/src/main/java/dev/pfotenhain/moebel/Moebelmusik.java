package dev.pfotenhain.moebel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Kleine Stücke für Möbel, die Musik machen: ein Walzer fürs Grammophon, ein Wirbel fürs Schlagzeug.
 * Beide sind für Pfotenhain geschrieben und klingen über Notenblock-Töne, also auch auf Bedrock. Welcher
 * Minecraft-Klang zu einem Instrument gehört, legt {@link MoebelService} beim Abspielen fest (die Klänge
 * selbst gibt es erst mit laufendem Server).
 */
public final class Moebelmusik {

    /** Notenblock-Instrumente, die hier vorkommen. */
    public enum Instrument { HARFE, BASS, GROSSE_TROMMEL, KLEINE_TROMMEL, KLICK, GLOCKENSPIEL }

    /** Ein Ton: wann (Ticks nach dem Start), welches Instrument, welche Note (0–24 wie am Notenblock), wie laut. */
    public record Ton(int tick, Instrument klang, int note, float laut) {
        /** Tonhöhe wie am Notenblock: Note 12 klingt unverändert, zwölf Noten sind eine Oktave. */
        public float tonhoehe() {
            return (float) Math.pow(2, (note - 12) / 12.0);
        }
    }

    /** Acht Takte im Dreivierteltakt, G-Dur. Ein Schlag dauert sechs Ticks. */
    public static final List<Ton> WALZER = walzer();
    /** Zwei Takte Groove, ein Wirbel auf der kleinen Trommel und zum Schluss das Becken. */
    public static final List<Ton> WIRBEL = wirbel();

    private Moebelmusik() {
    }

    /** Wie lange ein Stück dauert, in Ticks (bis zum letzten Ton). */
    public static int dauer(List<Ton> stueck) {
        return stueck.isEmpty() ? 0 : stueck.get(stueck.size() - 1).tick();
    }

    private static List<Ton> walzer() {
        int schlag = 6;
        // Melodie: {Schlag ab Beginn, Note}. Notenblock-Noten: 12 = Fis4, 13 = G4, 15 = A4, 17 = H4, 18 = C5, 20 = D5
        int[][] melodie = {{0, 17}, {2, 20}, {3, 18}, {4, 17}, {5, 15}, {6, 13}, {8, 17}, {9, 15},
                {12, 15}, {14, 18}, {15, 17}, {16, 15}, {17, 13}, {18, 12}, {20, 15}, {21, 13}};
        // Begleitung je Takt: Bass auf eins, zwei leise Akkordtöne auf zwei und drei (G- und D-Dur im Wechsel)
        int[] g = {13, 5, 8};
        int[] d = {8, 3, 12};
        int[][] takte = {g, d, g, d, d, g, d, g};
        List<Ton> out = new ArrayList<>();
        for (int[] m : melodie) out.add(new Ton(m[0] * schlag, Instrument.HARFE, m[1], 0.9f));
        for (int t = 0; t < takte.length; t++) {
            int start = t * 3 * schlag;
            out.add(new Ton(start, Instrument.BASS, takte[t][0], 0.7f));
            for (int s = 1; s <= 2; s++) {
                out.add(new Ton(start + s * schlag, Instrument.HARFE, takte[t][1], 0.3f));
                out.add(new Ton(start + s * schlag, Instrument.HARFE, takte[t][2], 0.3f));
            }
        }
        out.sort(Comparator.comparingInt(Ton::tick));
        return List.copyOf(out);
    }

    private static List<Ton> wirbel() {
        Instrument bumm = Instrument.GROSSE_TROMMEL;
        Instrument tschak = Instrument.KLEINE_TROMMEL;
        Instrument tick = Instrument.KLICK;
        List<Ton> out = new ArrayList<>();
        for (int takt = 0; takt < 2; takt++) {                       // Bumm, bumm, ba-dumm!
            int s = takt * 16;
            for (int i = 0; i < 16; i += 4) out.add(new Ton(s + i, tick, 14, 0.4f));
            out.add(new Ton(s, bumm, 12, 0.9f));
            out.add(new Ton(s + 4, bumm, 12, 0.9f));
            out.add(new Ton(s + 8, tschak, 12, 0.8f));
            out.add(new Ton(s + 12, bumm, 12, 0.9f));
            out.add(new Ton(s + 14, bumm, 12, 0.9f));
        }
        for (int i = 0; i < 6; i++) out.add(new Ton(32 + i, tschak, 10 + i * 2, 0.7f));  // Wirbel, immer höher
        out.add(new Ton(40, bumm, 12, 1f));                          // und zum Schluss das Becken
        out.add(new Ton(40, tick, 3, 1f));
        out.add(new Ton(40, Instrument.GLOCKENSPIEL, 24, 0.3f));
        out.sort(Comparator.comparingInt(Ton::tick));
        return List.copyOf(out);
    }
}
