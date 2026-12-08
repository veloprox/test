package dev.pfotenhain.haus;

import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/** Pennys Bank, rein rechnerisch: Zinsen und Tilgung. */
public final class Bank {

    /** So viele Monate werden höchstens nachgeholt, wenn jemand lange nicht da war. */
    public static final int NACHHOLEN = 12;

    private Bank() {
    }

    /** Zinsen und bis zu welchem Monat sie jetzt gutgeschrieben sind. */
    public record Gutschrift(long zinsen, YearMonth stand) {
    }

    /**
     * Zinsen seit dem letzten Gutschreiben: für jeden angefangenen neuen Monat einmal, mit Zinseszins,
     * höchstens {@link #NACHHOLEN} Monate und höchstens {@code deckel} Eicheln pro Monat. Wer noch nie
     * Zinsen bekam (bisher = null), fängt jetzt an zu sparen und bekommt diesen Monat nichts.
     */
    public static Gutschrift zinsen(long konto, YearMonth bisher, YearMonth jetzt, double prozent, long deckel) {
        if (bisher == null || !jetzt.isAfter(bisher)) return new Gutschrift(0, bisher == null ? jetzt : bisher);
        long monate = Math.min(NACHHOLEN, ChronoUnit.MONTHS.between(bisher, jetzt));
        long stand = Math.max(0, konto);
        long summe = 0;
        for (int i = 0; i < monate; i++) {
            long z = (long) Math.floor(stand * Math.max(0, prozent) / 100.0);
            if (deckel > 0) z = Math.min(z, deckel);
            stand += z;
            summe += z;
        }
        return new Gutschrift(summe, jetzt);
    }

    /** Wie viel getilgt wird: nie mehr als der Kredit, das Verfügbare und der Wunsch (≤ 0 = so viel wie geht). */
    public static long tilgung(long kredit, long verfuegbar, long wunsch) {
        long t = Math.min(Math.max(0, kredit), Math.max(0, verfuegbar));
        return wunsch > 0 ? Math.min(t, wunsch) : t;
    }

    /** "2026-12" → YearMonth, kaputt oder leer → null. */
    public static YearMonth monat(String s) {
        try {
            return s == null ? null : YearMonth.parse(s);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
