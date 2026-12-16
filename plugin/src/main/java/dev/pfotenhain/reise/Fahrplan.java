package dev.pfotenhain.reise;

import dev.pfotenhain.sprache.T;

/**
 * Wie der Dampfzug fährt, rein rechnerisch (Weg in Blöcken über die Zeit in Ticks). Die Werte stehen in
 * zug-modelle.json, gesetzt in tools/pack/zug.py (FAHRT).
 *
 * <p>Einfahrt: Der Sitzplatz rollt {@code strecke} Blöcke bis zum Halt, erst {@code gleichmaessig} Ticks
 * lang mit {@code tempo} Blöcken je Tick, dann bremst er sanft aus: Der restliche Weg folgt
 * 1 - (1 - u)^{@code auslauf}. Die Bremsdauer ist so gewählt, dass das Tempo am Übergang gleich bleibt,
 * und am Ende steht der Zug ohne Ruck. Am Bahnsteig wartet er {@code halt} Ticks. Abfahrt: Er fährt an
 * (Weg wie u^{@code anfahren}) und erreicht am Ende seiner Strecke wieder {@code tempo}.
 */
public record Fahrplan(double strecke, double tempo, int gleichmaessig, double auslauf, int halt, double anfahren) {

    public Fahrplan {
        if (strecke <= 0 || tempo <= 0 || gleichmaessig < 0 || auslauf <= 1 || halt < 0 || anfahren <= 1
                || tempo * gleichmaessig >= strecke) {
            throw new IllegalArgumentException(T.t("Fahrplan des Zugs passt nicht zusammen: {0}",
                    strecke + ", " + tempo + ", " + gleichmaessig + ", " + auslauf + ", " + halt + ", " + anfahren));
        }
    }

    /** Ticks vom Bremsbeginn bis zum Halt. */
    double bremsdauer() {
        return auslauf * (strecke - tempo * gleichmaessig) / tempo;
    }

    /** Ticks vom Einsteigen bis zum Halt. */
    public int einfahrt() {
        return gleichmaessig + (int) Math.ceil(bremsdauer());
    }

    /** Zurückgelegter Weg nach {@code t} Ticks der Einfahrt (0 bis {@code strecke}). */
    public double weg(double t) {
        if (t <= 0) return 0;
        if (t <= gleichmaessig) return tempo * t;
        double s1 = tempo * gleichmaessig;
        double u = Math.min(1, (t - gleichmaessig) / bremsdauer());
        return s1 + (strecke - s1) * (1 - Math.pow(1 - u, auslauf));
    }

    /** Ticks, bis der Zug nach dem Halt {@code weit} Blöcke gefahren ist. */
    public int abfahrt(double weit) {
        return Math.max(1, (int) Math.ceil(anfahren * Math.max(0, weit) / tempo));
    }

    /** Weg nach {@code t} Ticks der Abfahrt über {@code weit} Blöcke. */
    public double abfahrtWeg(double t, double weit) {
        double u = Math.min(1, Math.max(0, t / abfahrt(weit)));
        return Math.max(0, weit) * Math.pow(u, anfahren);
    }
}
