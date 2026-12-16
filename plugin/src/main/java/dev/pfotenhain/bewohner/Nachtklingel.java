package dev.pfotenhain.bewohner;

/**
 * Die Klingel eines Nachbarn, während er schläft: Beim ersten Klingeln bleibt es still. Wer gleich noch
 * mal klingelt, weckt ihn kurz auf. Danach bleibt es eine Weile still, egal wie oft es klingelt.
 * Reine Rechnung mit Ticks, ohne Bukkit.
 */
final class Nachtklingel {

    /** So lange (Ticks) weckt ein zweites Klingeln. */
    static final long NOCHMAL = 400;
    /** So lange (Ticks) bleibt es nach dem Wecken still. */
    static final long RUHE = 2400;

    enum Ergebnis {
        /** Drinnen bleibt es still (ein zweites Klingeln weckt). */
        STILL,
        /** Aufgewacht. */
        WACHT_AUF,
        /** Eben erst geweckt worden: schläft schon wieder. */
        SCHLAEFT_WIEDER
    }

    private long nochmalBis = Long.MIN_VALUE;
    private long ruheBis = Long.MIN_VALUE;

    Ergebnis klingeln(long tick) {
        if (tick < ruheBis) return Ergebnis.SCHLAEFT_WIEDER;
        if (tick >= nochmalBis) {
            nochmalBis = tick + NOCHMAL;
            return Ergebnis.STILL;
        }
        nochmalBis = Long.MIN_VALUE;
        ruheBis = tick + RUHE;
        return Ergebnis.WACHT_AUF;
    }
}
