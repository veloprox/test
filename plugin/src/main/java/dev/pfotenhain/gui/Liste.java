package dev.pfotenhain.gui;

/**
 * Aufbau eines Menüs mit einer Liste: oben die Überschrift, darunter die Einträge mittig in so vielen Reihen wie nötig,
 * ganz unten die Knöpfe. So bleibt bei wenigen Einträgen keine leere Fläche.
 *
 * @param anzahl  so viele Einträge stehen auf der Seite
 * @param kopf    ob die erste Reihe der Überschrift gehört ({@link #KOPF}); bei sehr vielen Einträgen nicht
 * @param jeReihe so viele Einträge stehen nebeneinander
 * @param zeilen  so viele Reihen brauchen die Einträge
 */
public record Liste(int anzahl, boolean kopf, int jeReihe, int zeilen) {

    /** So viele Einträge passen höchstens auf eine Seite … */
    public static final int JE_SEITE = 45;
    /** … und so viele, wenn die Überschrift dabei sein soll. */
    public static final int MIT_KOPF = 36;
    /** Das Feld der Überschrift. */
    public static final int KOPF = 4;
    /** Das Feld für einen Hinweis, wenn es keine Einträge gibt. */
    public static final int HINWEIS = 13;

    /**
     * @param gesamt alle Einträge, auch die auf anderen Seiten: Dann sehen alle Seiten gleich aus, und die Knöpfe zum
     *               Blättern bleiben an ihrem Platz
     */
    public static Liste von(int gesamt) {
        if (gesamt > MIT_KOPF) return new Liste(JE_SEITE, false, 9, 5);
        int schmal = Math.ceilDiv(gesamt, 7);
        int breit = Math.ceilDiv(gesamt, 9);
        return new Liste(gesamt, true, schmal > breit ? 9 : 7, Math.max(1, breit));
    }

    /** Reihen des ganzen Menüs. */
    public int reihen() {
        return (kopf ? 1 : 0) + zeilen + 1;
    }

    /** Das Feld eines Eintrags (ab 0). */
    public int feld(int i) {
        int zeile = i / jeReihe;
        return 9 * ((kopf ? 1 : 0) + zeile) + Menue.spalte(i % jeReihe, Math.min(jeReihe, anzahl - zeile * jeReihe));
    }

    /** Das erste Feld der untersten Reihe, in der die Knöpfe stehen. */
    public int unten() {
        return 9 * (reihen() - 1);
    }
}
