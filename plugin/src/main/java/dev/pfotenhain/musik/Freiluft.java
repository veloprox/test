package dev.pfotenhain.musik;

/**
 * Ist jemand draußen unter freiem Himmel? Danach richten sich Wind, Vögel und Grillen. An einer Dachkante,
 * unter Bäumen oder mitten im Sprung schwankt das Himmelslicht um die Grenze; damit die Natur dabei nicht
 * ständig an- und ausgeht, zählt ein Wechsel erst, wenn er deutlich ist und einen Moment anhält.
 */
final class Freiluft {

    /** Ab so viel Himmelslicht ist man draußen … */
    static final int DRAUSSEN = 12;
    /** … und bis zu so viel wieder unter einem Dach. Dazwischen bleibt es, wie es war. */
    static final int DRINNEN = 9;
    /** So lange (ms) muss ein Wechsel halten, bevor er zählt. */
    static final long HALTEN = 1800;

    private Boolean draussen;
    /** Seit wann etwas anderes gemessen wird als das, was gilt (−1: gar nicht). */
    private long seit = -1;

    /** Neue Messung (Himmelslicht 0 bis 15). @return gilt man jetzt als draußen? */
    boolean messen(int himmel, long jetzt) {
        if (draussen == null) {
            draussen = himmel > (DRAUSSEN + DRINNEN) / 2;
            return draussen;
        }
        boolean anders = draussen ? himmel <= DRINNEN : himmel >= DRAUSSEN;
        if (!anders) {
            seit = -1;
        } else if (seit < 0) {
            seit = jetzt;
        } else if (jetzt - seit >= HALTEN) {
            draussen = !draussen;
            seit = -1;
        }
        return draussen;
    }

    /** Nach einem Sprung an einen anderen Ort: Die nächste Messung gilt sofort. */
    void vergessen() {
        draussen = null;
        seit = -1;
    }
}
