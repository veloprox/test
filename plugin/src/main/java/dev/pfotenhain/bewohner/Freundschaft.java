package dev.pfotenhain.bewohner;

import dev.pfotenhain.sprache.T;
/** Freundschaftsstufen aus Punkten: fürs Plaudern, Geschenke und erfüllte Wünsche gibt es Punkte. */
public final class Freundschaft {

    /** Ab so vielen Punkten beginnt Stufe 0 … 4. */
    public static final int[] AB = {0, 10, 30, 60, 100};
    public static final String[] NAMEN = {T.k("Fremde"), T.k("Bekannte"), T.k("Freunde"), T.k("gute Freunde"), T.k("beste Freunde")};
    public static final int MAX = AB.length - 1;

    private Freundschaft() {
    }

    public static int stufe(int punkte) {
        int s = 0;
        for (int i = 0; i < AB.length; i++) {
            if (punkte >= AB[i]) s = i;
        }
        return s;
    }

    public static String name(int punkte) {
        return T.t(NAMEN[stufe(punkte)]);
    }

    /** "♥♥♡♡" – ein Herz pro Stufe über "Fremde". */
    public static String herzen(int punkte) {
        int s = stufe(punkte);
        return "♥".repeat(s) + "♡".repeat(MAX - s);
    }

    /** Punkte bis zur nächsten Stufe, 0 auf der höchsten. */
    public static int fehlend(int punkte) {
        int s = stufe(punkte);
        return s >= MAX ? 0 : AB[s + 1] - punkte;
    }
}
